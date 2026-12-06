#!/usr/bin/env python3
"""Collect a small set of public job postings from official career sites.

The crawler deliberately uses a low request rate, does not log in, and does not
bypass anti-bot controls. It only follows the configured public career pages.
"""

from __future__ import annotations

import argparse
import html as html_module
import json
import os
import re
import time
from dataclasses import dataclass
from datetime import datetime, timezone
from html.parser import HTMLParser
from pathlib import Path
from typing import Callable, Iterable
from urllib.parse import unquote, urljoin
from urllib.request import Request, urlopen


USER_AGENT = "AmiLingoCareerResearch/0.1 (+student software-engineering project)"
REQUEST_INTERVAL_SECONDS = 1.0

BYTEDANCE_JOBS = (
    "https://jobs.bytedance.com/campus/position/7595142586517293365/detail",
    "https://jobs.bytedance.com/campus/position/7602148466978244917/detail",
)
WYNN_LISTING_URL = "https://www.wynncareersmacau.com/open-roles/"
HKJC_LISTING_URL = "https://careers.hkjc.com/go/Apply-Now/7951310/"
MTR_LISTING_URL = "https://careers.mtr.com.hk/careersection/mtr_external/joblist.ftl?lang=en"
SANDS_CHINA_LISTING_URL = (
    "https://en.sandsresortsmacao.com/sands-lifestyle/about-us/job-list.html"
)
BAIDU_INTERNSHIP_LISTING_URL = "https://talent.baidu.com/jobs/list?recruitType=INTERN"
BAIDU_CAMPUS_LISTING_URL = "https://talent.baidu.com/jobs/list?recruitType=GRADUATE"

PostingParser = Callable[[str, str], list[dict[str, object]]]


@dataclass(frozen=True)
class CareerSource:
    """One independently fetchable official career source."""

    key: str
    display_name: str
    region: str
    urls: tuple[str, ...]
    parser: PostingParser
    listing_page: bool


class _TextExtractor(HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self.parts: list[str] = []

    def handle_data(self, data: str) -> None:
        self.parts.append(data)


def clean_text(fragment: str) -> str:
    parser = _TextExtractor()
    parser.feed(fragment)
    return re.sub(r"\s+", " ", html_module.unescape(" ".join(parser.parts))).strip()


def fetch_text(url: str) -> str:
    request = Request(
        url,
        headers={
            "User-Agent": USER_AGENT,
            "Accept": "text/html,application/xhtml+xml",
            "Accept-Language": "zh-CN,zh;q=0.9,en;q=0.8",
        },
    )
    with urlopen(request, timeout=20) as response:
        content_type = response.headers.get_content_charset() or "utf-8"
        return response.read(2_500_000).decode(content_type, errors="replace")


def infer_job_type(title: str, detail: str = "") -> str:
    text = f"{title} {detail}".lower()
    if any(word in text for word in ("intern", "internship", "实习")):
        return "INTERNSHIP"
    if any(word in text for word in ("graduate", "trainee", "management associate", "管培")):
        return "GRADUATE_PROGRAM"
    return "FULL_TIME"


def make_posting(
    *,
    company: str,
    title: str,
    region: str,
    industry: str,
    location: str,
    official_url: str,
    source: str,
    detail: str = "",
    application_deadline: str | None = None,
    job_type: str | None = None,
) -> dict[str, object]:
    return {
        "companyName": company,
        "positionTitle": title,
        "region": region,
        "jobType": job_type or infer_job_type(title, detail),
        "industry": industry,
        "location": location,
        "description": detail or "See the employer's official career page for role details.",
        "requirements": "See the employer's official career page for eligibility and application requirements.",
        "applicationDeadline": application_deadline,
        "officialUrl": official_url,
        "sourceName": source,
        "active": True,
    }


def parse_bytedance_detail(page_html: str, url: str) -> list[dict[str, object]]:
    match = re.search(r"<title[^>]*>(.*?)</title>", page_html, flags=re.I | re.S)
    if not match:
        return []
    title = clean_text(match.group(1))
    title = re.sub(r"\s*[-–—]\s*加入字节跳动\s*$", "", title).strip()
    if not title:
        return []
    return [
        make_posting(
            company="ByteDance",
            title=title,
            region="MAINLAND_CHINA",
            industry="Internet / Technology",
            location="Mainland China (see official website)",
            official_url=url,
            source="ByteDance Campus Careers",
            detail="Public ByteDance campus recruitment role. See the official page for duties, work locations, and requirements.",
        )
    ]


def parse_wynn_listing(page_html: str, base_url: str = WYNN_LISTING_URL) -> list[dict[str, object]]:
    postings: list[dict[str, object]] = []
    rows = re.findall(
        r"<tr\b[^>]*data-testid=[\"']table-row[\"'][^>]*>(.*?)</tr>",
        page_html,
        flags=re.I | re.S,
    )
    for row in rows:
        cells = re.findall(r"<td\b[^>]*>(.*?)</td>", row, flags=re.I | re.S)
        link_match = re.search(r"href=[\"']([^\"']*/open-roles/\d+/)[\"']", row, flags=re.I)
        if len(cells) < 3 or not link_match:
            continue
        title, category, location = (clean_text(cell) for cell in cells[:3])
        if not title:
            continue
        postings.append(
            make_posting(
                company="Wynn Macau",
                title=title,
                region="MACAO",
                industry=category or "Hospitality",
                location=location or "Macao",
                official_url=urljoin(base_url, link_match.group(1)),
                source="Wynn Careers Macau",
                detail=f"Public Wynn Careers Macau role. Category: {category or 'See official website'}.",
            )
        )
    return postings


def _class_value(row: str, class_name: str) -> str:
    match = re.search(
        rf"<span\b[^>]*class=[\"'][^\"']*\b{re.escape(class_name)}\b[^\"']*[\"'][^>]*>(.*?)</span>",
        row,
        flags=re.I | re.S,
    )
    return clean_text(match.group(1)) if match else ""


def parse_hkjc_listing(page_html: str, base_url: str = HKJC_LISTING_URL) -> list[dict[str, object]]:
    postings: list[dict[str, object]] = []
    rows = re.findall(
        r"<tr\b[^>]*class=[\"'][^\"']*\bdata-row\b[^\"']*[\"'][^>]*>(.*?)</tr>",
        page_html,
        flags=re.I | re.S,
    )
    for row in rows:
        title_match = re.search(
            r"<a\b[^>]*class=[\"'][^\"']*\bjobTitle-link\b[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>",
            row,
            flags=re.I | re.S,
        )
        if not title_match:
            title_match = re.search(
                r"<a\b[^>]*href=[\"']([^\"']+)[\"'][^>]*class=[\"'][^\"']*\bjobTitle-link\b[^\"']*[\"'][^>]*>(.*?)</a>",
                row,
                flags=re.I | re.S,
            )
        if not title_match:
            continue
        title = clean_text(title_match.group(2))
        facility = _class_value(row, "jobFacility")
        location = _class_value(row, "jobLocation")
        shift_type = _class_value(row, "jobShifttype")
        postings.append(
            make_posting(
                company="The Hong Kong Jockey Club",
                title=title,
                region="HONG_KONG",
                industry=facility or "Various",
                location=location or "Hong Kong",
                official_url=urljoin(base_url, html_module.unescape(title_match.group(1))),
                source="HKJC Careers",
                detail=f"Public role at The Hong Kong Jockey Club. Work arrangement: {shift_type or 'See official website'}.",
            )
        )
    return postings


def _taleo_date(value: str) -> str | None:
    match = re.fullmatch(r"(\d{2})/([A-Za-z]{3})/(\d{2})", value.strip())
    if not match:
        return None
    months = {
        "jan": 1, "feb": 2, "mar": 3, "apr": 4, "may": 5, "jun": 6,
        "jul": 7, "aug": 8, "sep": 9, "oct": 10, "nov": 11, "dec": 12,
    }
    month = months.get(match.group(2).lower())
    if month is None:
        return None
    try:
        return datetime(2000 + int(match.group(3)), month, int(match.group(1))).date().isoformat()
    except ValueError:
        return None


def parse_mtr_listing(page_html: str, base_url: str = MTR_LISTING_URL) -> list[dict[str, object]]:
    """Parse the public Taleo list embedded in MTR's official careers page."""
    list_match = re.search(
        r"api\.fillList\(\s*['\"]requisitionListInterface['\"]\s*,\s*"
        r"['\"]listRequisition['\"]\s*,\s*\[(.*?)\]\s*\);",
        page_html,
        flags=re.I | re.S,
    )
    if not list_match:
        return []
    values = [unquote(item) for item in re.findall(r"'((?:\\.|[^'])*)'", list_match.group(1))]
    postings: list[dict[str, object]] = []
    for index in range(0, max(0, len(values) - 18)):
        internal_id = values[index]
        title = values[index + 1].strip()
        job_number = values[index + 9].strip()
        location = values[index + 10].strip()
        schedule = values[index + 16].strip()
        posted_at = values[index + 17].strip()
        deadline = _taleo_date(values[index + 18])
        is_record = (
            internal_id.isdigit()
            and values[index + 2] == internal_id
            and values[index + 3].strip() == title
            and bool(re.fullmatch(r"[A-Za-z0-9]+", job_number))
            and _taleo_date(posted_at) is not None
            and deadline is not None
        )
        if not is_record:
            continue
        detail_url = (
            "https://careers.mtr.com.hk/careersection/mtr_external/jobdetail.ftl"
            f"?job={job_number}&lang=en"
        )
        postings.append(
            make_posting(
                company="MTR Corporation",
                title=clean_text(title),
                region="HONG_KONG",
                industry="Transport / Infrastructure",
                location=clean_text(location) or "Hong Kong",
                official_url=detail_url,
                source="MTR Careers",
                detail=f"Public role at MTR Corporation. Work schedule: {clean_text(schedule) or 'See official website'}.",
                application_deadline=deadline,
            )
        )
    return postings


def parse_sands_china_listing(
    page_html: str, base_url: str = SANDS_CHINA_LISTING_URL
) -> list[dict[str, object]]:
    """Create one transparent entry per department-level official vacancy PDF."""
    active_html = re.sub(r"<!--.*?-->", "", page_html, flags=re.S)
    section_pattern = re.compile(
        r"<p\b[^>]*class=[\"'][^\"']*\bhr_sec-title\b[^\"']*[\"'][^>]*>"
        r"(.*?)</p>(.*?)(?=<p\b[^>]*class=[\"'][^\"']*\bhr_sec-title\b|$)",
        flags=re.I | re.S,
    )
    postings: list[dict[str, object]] = []
    for heading, section in section_pattern.findall(active_html):
        document_match = re.search(
            r"href=[\"'](https://assets\.sandsresortsmacao\.cn/"
            r"content/HR/career/poster/[^\"']+\.pdf)[\"']",
            section,
            flags=re.I,
        )
        roles_match = re.search(
            r"<p\b[^>]*class=[\"'][^\"']*\bhr_main-text\b[^\"']*[\"'][^>]*>"
            r"(.*?)</p>",
            section,
            flags=re.I | re.S,
        )
        department = clean_text(heading)
        if not document_match or not roles_match or not department:
            continue
        roles = clean_text(roles_match.group(1)).replace("•", " · ").strip(" ·")
        document_url = urljoin(base_url, html_module.unescape(document_match.group(1)))
        postings.append(
            make_posting(
                company="Sands China",
                title=f"{department} Opportunities",
                region="MACAO",
                industry=department,
                location="Macao",
                official_url=document_url,
                source="Sands China Careers",
                detail=(
                    f"Current {department} openings on Sands China's official career page: {roles[:500]}. "
                    "See the official job poster for duties and how to apply."
                ),
            )
        )
    return postings


def _embedded_object_property(
    page_html: str, variable_name: str, property_name: str
) -> dict[str, object] | None:
    """Read one object property even when its surrounding JS object is not strict JSON."""
    marker_match = re.search(
        rf"(?:window\.)?{re.escape(variable_name)}\s*=\s*", page_html
    )
    if not marker_match:
        return None
    property_match = re.search(
        rf"[\"']{re.escape(property_name)}[\"']\s*:\s*",
        page_html[marker_match.end():],
    )
    if not property_match:
        return None
    value_start = marker_match.end() + property_match.end()
    try:
        value, _ = json.JSONDecoder().raw_decode(page_html[value_start:])
    except json.JSONDecodeError:
        return None
    return value if isinstance(value, dict) else None


def parse_baidu_listing(
    page_html: str, base_url: str = BAIDU_INTERNSHIP_LISTING_URL
) -> list[dict[str, object]]:
    """Parse jobs embedded in Baidu's public server-rendered job list."""
    list_data = _embedded_object_property(page_html, "__INITIAL_DATA__", "listData")
    if not list_data:
        return []
    records = list_data.get("listDetailData")
    if not isinstance(records, list):
        return []
    recruit_type = str(list_data.get("recruitType") or "").strip().upper()
    if recruit_type not in {"INTERN", "GRADUATE"}:
        return []

    postings: list[dict[str, object]] = []
    for record in records:
        if not isinstance(record, dict):
            continue
        title = str(record.get("name") or "").strip()
        post_id = str(record.get("postId") or "").strip()
        if not title or not re.fullmatch(r"[0-9a-fA-F-]{36}", post_id):
            continue
        category = str(record.get("postType") or "Technology").strip()
        location = str(record.get("workPlace") or "Mainland China (see official website)").strip()
        duties = str(record.get("workContent") or "").strip()
        requirements = str(record.get("serviceCondition") or "").strip()
        default_project = "Internship Program" if recruit_type == "INTERN" else "Campus Recruitment"
        project = str(record.get("projectType") or default_project).strip()
        detail_parts = [f"Official Baidu {project}; Category: {category}."]
        if duties:
            detail_parts.append(f"Responsibilities: {duties[:600]}")
        if requirements:
            detail_parts.append(f"Requirements: {requirements[:600]}")
        postings.append(
            make_posting(
                company="Baidu",
                title=title,
                region="MAINLAND_CHINA",
                industry=category,
                location=location,
                official_url=f"https://talent.baidu.com/jobs/detail/{recruit_type}/{post_id}",
                source="Baidu Talent",
                detail="\n".join(detail_parts),
                job_type=(
                    "INTERNSHIP" if recruit_type == "INTERN" else "GRADUATE_PROGRAM"
                ),
            )
        )
    return postings


SOURCE_REGISTRY: dict[str, CareerSource] = {
    source.key: source
    for source in (
        CareerSource(
            key="bytedance",
            display_name="ByteDance Campus Careers",
            region="MAINLAND_CHINA",
            urls=BYTEDANCE_JOBS,
            parser=parse_bytedance_detail,
            listing_page=False,
        ),
        CareerSource(
            key="wynn-macau",
            display_name="Wynn Careers Macau",
            region="MACAO",
            urls=(WYNN_LISTING_URL,),
            parser=parse_wynn_listing,
            listing_page=True,
        ),
        CareerSource(
            key="hkjc",
            display_name="HKJC Careers",
            region="HONG_KONG",
            urls=(HKJC_LISTING_URL,),
            parser=parse_hkjc_listing,
            listing_page=True,
        ),
        CareerSource(
            key="mtr",
            display_name="MTR Careers",
            region="HONG_KONG",
            urls=(MTR_LISTING_URL,),
            parser=parse_mtr_listing,
            listing_page=True,
        ),
        CareerSource(
            key="sands-china",
            display_name="Sands China Careers",
            region="MACAO",
            urls=(SANDS_CHINA_LISTING_URL,),
            parser=parse_sands_china_listing,
            listing_page=True,
        ),
        CareerSource(
            key="baidu-internship",
            display_name="Baidu Talent Internships",
            region="MAINLAND_CHINA",
            urls=(BAIDU_INTERNSHIP_LISTING_URL,),
            parser=parse_baidu_listing,
            listing_page=True,
        ),
        CareerSource(
            key="baidu-campus",
            display_name="Baidu Campus Careers",
            region="MAINLAND_CHINA",
            urls=(BAIDU_CAMPUS_LISTING_URL,),
            parser=parse_baidu_listing,
            listing_page=True,
        ),
    )
}


def choose_relevant(postings: Iterable[dict[str, object]], limit: int) -> list[dict[str, object]]:
    values = list(postings)
    keywords = ("intern", "graduate", "trainee", "assistant", "engineer", "实习", "毕业")
    preferred = [
        item for item in values
        if any(
            keyword in f"{item.get('positionTitle', '')} {item.get('description', '')}".lower()
            for keyword in keywords
        )
    ]
    remaining = [item for item in values if item not in preferred]
    return (preferred + remaining)[:limit]


def resolve_sources(selected_keys: Iterable[str] | None = None) -> list[CareerSource]:
    keys = list(dict.fromkeys(selected_keys or SOURCE_REGISTRY.keys()))
    unknown = [key for key in keys if key not in SOURCE_REGISTRY]
    if unknown:
        available = ", ".join(SOURCE_REGISTRY)
        raise ValueError(f"Unknown source(s): {', '.join(unknown)}. Available: {available}")
    return [SOURCE_REGISTRY[key] for key in keys]


def crawl_source(
    source: CareerSource,
    limit: int,
    *,
    fetcher: Callable[[str], str] = fetch_text,
    sleeper: Callable[[float], None] = time.sleep,
) -> tuple[list[dict[str, object]], list[str]]:
    postings: list[dict[str, object]] = []
    warnings: list[str] = []
    urls = source.urls[:1] if source.listing_page else source.urls[:limit]
    for url in urls:
        try:
            parsed = source.parser(fetcher(url), url)
            for posting in parsed:
                posting["sourceKey"] = source.key
            postings.extend(choose_relevant(parsed, limit) if source.listing_page else parsed)
        except Exception as exc:  # One broken page must not discard another source.
            warnings.append(f"{source.display_name} fetch failed for {url}: {exc}")
        sleeper(REQUEST_INTERVAL_SECONDS)
    return postings[:limit], warnings


def crawl(
    limit_per_source: int,
    selected_sources: Iterable[str] | None = None,
    *,
    fetcher: Callable[[str], str] = fetch_text,
    sleeper: Callable[[float], None] = time.sleep,
) -> tuple[list[dict[str, object]], list[str]]:
    postings, warnings, _results = crawl_detailed(
        limit_per_source,
        selected_sources,
        fetcher=fetcher,
        sleeper=sleeper,
    )
    return postings, warnings


def crawl_detailed(
    limit_per_source: int,
    selected_sources: Iterable[str] | None = None,
    *,
    fetcher: Callable[[str], str] = fetch_text,
    sleeper: Callable[[float], None] = time.sleep,
) -> tuple[list[dict[str, object]], list[str], list[dict[str, object]]]:
    postings: list[dict[str, object]] = []
    warnings: list[str] = []
    results: list[dict[str, object]] = []

    for source in resolve_sources(selected_sources):
        source_postings, source_warnings = crawl_source(
            source, limit_per_source, fetcher=fetcher, sleeper=sleeper
        )
        if source_warnings and source_postings:
            status = "PARTIAL"
        elif source_warnings:
            status = "FAILED"
        elif source_postings:
            status = "SUCCESS"
        else:
            status = "EMPTY"
            source_warnings = [
                f"{source.display_name} returned no parseable postings; previous data should be kept."
            ]
        postings.extend(source_postings)
        warnings.extend(source_warnings)
        results.append(
            {
                "key": source.key,
                "name": source.display_name,
                "status": status,
                "count": len(source_postings),
                "warnings": source_warnings,
            }
        )

    unique: dict[str, dict[str, object]] = {}
    for posting in postings:
        unique[str(posting["officialUrl"])] = posting
    return list(unique.values()), warnings, results


CHINESE_RE = re.compile(r"[\u4e00-\u9fff]")
TRANSLATABLE_FIELDS = ("positionTitle", "industry", "location", "description", "requirements")


def _has_chinese(text: object) -> bool:
    return isinstance(text, str) and bool(CHINESE_RE.search(text))


def _deepseek_translate_fields(fields: dict[str, str], api_key: str) -> dict[str, str]:
    body = json.dumps(
        {
            "model": "deepseek-chat",
            "temperature": 0.1,
            "response_format": {"type": "json_object"},
            "messages": [
                {
                    "role": "system",
                    "content": (
                        "Translate every string value in the provided JSON object from Chinese to clear, "
                        "natural English for a job board. Preserve job codes (e.g. J106535), numbers, "
                        "company names, and English technical terms. Return ONLY a JSON object with the exact same keys."
                    ),
                },
                {"role": "user", "content": json.dumps(fields, ensure_ascii=False)},
            ],
        },
        ensure_ascii=False,
    ).encode("utf-8")
    request = Request(
        "https://api.deepseek.com/chat/completions",
        data=body,
        headers={
            "Authorization": f"Bearer {api_key}",
            "Content-Type": "application/json",
            "User-Agent": USER_AGENT,
        },
        method="POST",
    )
    with urlopen(request, timeout=60) as response:
        payload = json.loads(response.read(500_000).decode("utf-8"))
    content = payload["choices"][0]["message"]["content"]
    translated = json.loads(content)
    return {k: str(translated[k]).strip() for k in fields if isinstance(translated.get(k), str) and translated[k].strip()}


def translate_chinese_postings(
    postings: list[dict[str, object]],
    *,
    api_key: str | None = None,
    translator: Callable[[dict[str, str], str], dict[str, str]] = _deepseek_translate_fields,
) -> list[str]:
    """Translate Chinese fields to English while preserving the original text in `originalFields`."""
    key = api_key if api_key is not None else os.environ.get("DEEPSEEK_API_KEY", "").strip()
    warnings: list[str] = []
    for posting in postings:
        chinese_fields = {
            field: str(posting[field])
            for field in TRANSLATABLE_FIELDS
            if _has_chinese(posting.get(field))
        }
        if not chinese_fields:
            continue
        if not key:
            warnings.append(
                f"Skipped English translation for {posting.get('officialUrl')} because DEEPSEEK_API_KEY is not set."
            )
            continue
        try:
            translated = translator(chinese_fields, key)
            original = dict(posting.get("originalFields") or {}) if isinstance(posting.get("originalFields"), dict) else {}
            for field, raw_value in chinese_fields.items():
                if field in translated and translated[field]:
                    original.setdefault(field, raw_value)
                    posting[field] = translated[field]
            if original:
                posting["originalFields"] = original
        except Exception as exc:
            warnings.append(f"English translation failed for {posting.get('officialUrl')}: {exc}")
    return warnings


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--limit-per-source", type=int, default=2)
    parser.add_argument(
        "--source",
        action="append",
        choices=tuple(SOURCE_REGISTRY),
        help="Only crawl this registered source. Repeat to select multiple sources.",
    )
    parser.add_argument("--list-sources", action="store_true", help="List registered sources and exit.")
    parser.add_argument("--skip-translate", action="store_true", help="Do not translate Chinese employer text to English.")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    if args.list_sources:
        for source in SOURCE_REGISTRY.values():
            print(f"{source.key}\t{source.region}\t{source.display_name}\t{source.urls[0]}")
        return 0
    if args.output is None:
        parser.error("--output is required unless --list-sources is used")
    if args.limit_per_source < 1 or args.limit_per_source > 10:
        parser.error("--limit-per-source must be between 1 and 10")

    selected = resolve_sources(args.source)
    postings, warnings, source_results = crawl_detailed(
        args.limit_per_source, [source.key for source in selected]
    )
    if not args.skip_translate:
        warnings.extend(translate_chinese_postings(postings))
    payload = {
        "crawledAt": datetime.now(timezone.utc).isoformat(),
        "notice": "Public career-page data for demonstration. Verify availability on the official page before applying.",
        "selectedSources": [
            {"key": source.key, "name": source.display_name, "region": source.region}
            for source in selected
        ],
        "sourceResults": source_results,
        "count": len(postings),
        "warnings": warnings,
        "postings": postings,
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Saved {len(postings)} postings to {args.output}")
    for warning in warnings:
        print(f"WARNING: {warning}")
    return 0 if postings else 1


if __name__ == "__main__":
    raise SystemExit(main())
