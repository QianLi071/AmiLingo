#!/usr/bin/env python3
"""Import job spreadsheets into the Career seed file, in English only.

Reads the Hong Kong graduate-programme sheet, the Macao multi-platform sheet and
the mainland campus / internship tracker, classifies every row (internship kind,
graduate programme, recruitment round), translates Chinese text to English with
DeepSeek, and writes ``job-postings.imported.json``.

The importer never writes Chinese into a user-visible field: a batch whose
translation still contains Chinese is retried and, if it keeps failing, dropped.
The Chinese original is kept in ``originalFields`` for audit only.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
import tempfile
import threading
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import date, datetime, timezone
from pathlib import Path
from typing import Callable
from urllib.request import Request, urlopen

CJK = re.compile(r"[\u3400-\u9fff\uf900-\ufaff]")
FULLWIDTH = {
    "，": ", ", "。": ". ", "；": "; ", "：": ": ", "（": " (", "）": ") ", "、": ", ",
    "！": "! ", "？": "? ", "“": '"', "”": '"', "‘": "'", "’": "'", "【": "[", "】": "]",
    "《": '"', "》": '"', "～": "~", "—": "-", "–": "-", "\u3000": " ",
}
TODAY = date(2026, 12, 6)
USER_AGENT = "AmiLingoCareerImport/0.1"

COMPANY_TYPE = {
    "民企": "Private company", "央国企": "Central state-owned enterprise", "外企": "Foreign-owned company",
    "银行": "Bank", "事业单位": "Public institution", "社会组织": "Social organisation", "合资": "Joint venture",
    "政府机关": "Government agency", "集体所有制": "Collective-owned enterprise", "其他": "Other",
}
EDUCATION = {"专科": "Associate degree", "大专": "Associate degree", "本科": "Bachelor's", "硕士": "Master's",
             "博士": "PhD", "不限": "Any level"}
PAY_PERIOD = {"月薪": "per month", "時薪": "per hour", "时薪": "per hour", "日薪": "per day", "年薪": "per year",
              "周薪": "per week", "週薪": "per week"}
MACAO_PLATFORM = {
    "澳業人力資源": "Macau OY HR (oyjob.cn)", "GoGoJobs": "GoGoJobs Macau", "Job853": "Job853",
    "Hello Jobs": "Hello Jobs Macau", "澳門人力資源網": "Macau HR Network",
    "澳門勞工事務局": "Macao Labour Affairs Bureau (DSAL)",
}
TRAINEE = re.compile(r"管培|管理培训|管理培訓|trainee|management associate|graduate (programme|program|development)", re.I)


# ---------------------------------------------------------------- pure helpers

def has_cjk(value: object) -> bool:
    return isinstance(value, str) and bool(CJK.search(value))


def ascii_punct(value: str) -> str:
    for src, dst in FULLWIDTH.items():
        value = value.replace(src, dst)
    value = re.sub(r"\s+", " ", value).strip()
    value = re.sub(r"\s+([,.;:!?)\]])", r"\1", value)
    return re.sub(r"([(\[])\s+", r"\1", value)


def cell(value: object) -> str:
    if value is None:
        return ""
    if isinstance(value, datetime):
        return value.date().isoformat()
    return re.sub(r"\s+", " ", str(value)).strip()


def parse_deadline(value: object) -> str | None:
    """Return an ISO date from many spreadsheet spellings, or None for 'as soon as possible'."""
    text = cell(value)
    match = re.search(r"(20\d\d)[-/.年](\d{1,2})[-/.月](\d{1,2})", text)
    if not match:
        return None
    try:
        return date(int(match.group(1)), int(match.group(2)), int(match.group(3))).isoformat()
    except ValueError:
        return None


def is_expired(deadline: str | None) -> bool:
    return bool(deadline) and date.fromisoformat(deadline) < TODAY


def first_url(*values: object) -> str | None:
    for value in values:
        text = cell(value)
        match = re.search(r"https?://[^\s,;，；]+", text)
        if match and len(match.group(0)) <= 700:
            return match.group(0)
    return None


def classify_mainland(batch: str, roles: str, company: str) -> dict[str, str | None]:
    """Map the tracker's 'batch' column to job type, internship kind and a round label."""
    tokens = [t.strip() for t in re.split(r"[,，、]", batch) if t.strip()]
    trainee = bool(TRAINEE.search(f"{roles} {company}"))
    if any("暑期" in t for t in tokens):
        return {"jobType": "INTERNSHIP", "internshipKind": "SUMMER", "recruitBatch": "Summer internship"}
    if any("寒假" in t for t in tokens):
        return {"jobType": "INTERNSHIP", "internshipKind": "WINTER", "recruitBatch": "Winter internship"}
    if any(t == "实习" for t in tokens):
        return {"jobType": "INTERNSHIP", "internshipKind": "REGULAR", "recruitBatch": "Regular internship"}
    job_type = "GRADUATE_PROGRAM" if trainee else "FULL_TIME"
    if any("春招" in t for t in tokens):
        label = "Spring campus recruitment"
    elif any("提前批" in t for t in tokens):
        label = "Early autumn batch"
    elif any("补" in t for t in tokens):
        label = "Autumn supplementary round"
    elif any("社招" in t for t in tokens):
        label = "Experienced hire"
        job_type = "FULL_TIME"
    else:
        label = "Autumn campus recruitment"
    return {"jobType": job_type, "internshipKind": None, "recruitBatch": label}


def graduating_classes(value: str) -> str:
    years = re.findall(r"20\d\d", value)
    if "不限" in value and not years:
        return "any graduating class"
    if not years:
        return "see employer page"
    return "Class of " + ", ".join(sorted(set(years)))


def education_text(value: str) -> str:
    found = [en for zh, en in EDUCATION.items() if zh in value]
    return ", ".join(dict.fromkeys(found)) if found else "see employer page"


WATERMARK = re.compile("小红书|婉清|冲冲冲|唯一正版")


def usable_note(value: str) -> str:
    """Drop placeholders and seller watermarks that the tracker puts in its note column."""
    value = value.strip()
    return "" if value in ("", "/", "-") or WATERMARK.search(value) else value


def compose_title(roles: list[str], limit: int = 110) -> str:
    """Join as many whole role names as fit, then say there are more."""
    picked: list[str] = []
    for role in roles:
        trial = ", ".join(picked + [role])
        if len(trial) + (len(" and more") if len(picked) + 1 < len(roles) else 0) > limit:
            break
        picked.append(role)
    if not picked:
        return clip(roles[0], limit)
    return ", ".join(picked) + (" and more" if len(picked) < len(roles) else "")


def clip(value: str, limit: int) -> str:
    value = ascii_punct(value)
    if len(value) <= limit:
        return value
    return value[: limit - 1].rsplit(" ", 1)[0].rstrip(",;:- ") + "…"


# ---------------------------------------------------------------- spreadsheet readers

def read_hong_kong(path: Path) -> list[dict]:
    import openpyxl
    ws = openpyxl.load_workbook(path, data_only=True).worksheets[0]
    rows = list(ws.iter_rows(values_only=True))
    header = next(i for i, r in enumerate(rows) if r and r[2] == "公司名称")
    out = []
    for r in rows[header + 1:]:
        if not r[2] or not cell(r[5]):
            continue
        url = first_url(r[7])
        if not url:
            continue
        out.append({
            "id": f"hk-{cell(r[12]) or cell(r[0])}", "url": url, "deadline": parse_deadline(r[9]),
            "salary": cell(r[8]), "updated": cell(r[1]),
            "tr": {"company": cell(r[2]), "industry": cell(r[4]), "direction": cell(r[5]), "salary": cell(r[8]),
                   "verification": cell(r[10]) + ("; " + cell(r[11]) if cell(r[11]) else "")},
        })
    return out


def read_macao(path: Path) -> list[dict]:
    import openpyxl
    ws = openpyxl.load_workbook(path, data_only=True).worksheets[0]
    rows = list(ws.iter_rows(values_only=True))
    header = next(i for i, r in enumerate(rows) if r and r[0] == "編號")
    out = []
    for r in rows[header + 1:]:
        if not r[0] or not cell(r[2]):
            continue
        url = first_url(r[22])
        if not url:
            continue
        validity = cell(r[21]) + " " + cell(r[20])
        deadline_match = re.search(r"截止[^\d]*(20\d\d-\d\d-\d\d)", validity)
        out.append({
            "id": f"mo-{cell(r[0])}", "url": url, "deadline": parse_deadline(deadline_match.group(1)) if deadline_match else None,
            "platform": MACAO_PLATFORM.get(cell(r[1]), cell(r[1])), "workType": cell(r[5]),
            "pay": (cell(r[6]), cell(r[7]), cell(r[8]), cell(r[9])), "headcount": cell(r[19]),
            "tr": {"title": cell(r[2]), "company": cell(r[3]), "education": cell(r[10]), "experience": cell(r[11]),
                   "keyRequirements": cell(r[12]), "residency": cell(r[13]), "permit": cell(r[14]),
                   "language": cell(r[15]), "shift": cell(r[16]), "industry": cell(r[17]),
                   "district": cell(r[18]), "note": cell(r[24])},
        })
    return out


def read_mainland(path: Path) -> list[dict]:
    import openpyxl
    wb = openpyxl.load_workbook(path, data_only=True)
    out: list[dict] = []
    for sheet_index, ws in enumerate(wb.worksheets[:2]):
        rows = list(ws.iter_rows(values_only=True))
        header = {h: i for i, h in enumerate(rows[0]) if h}
        get = lambda r, name: cell(r[header[name]]) if name in header and header[name] < len(r) else ""
        for r in rows[1:]:
            company, roles = get(r, "公司名称"), get(r, "招聘岗位")
            if not company or not roles or "使用说明" in company:
                continue
            url = first_url(get(r, "投递链接") if sheet_index == 0 else get(r, "投递方式"),
                            get(r, "公告链接"))
            if not url:
                continue
            deadline = parse_deadline(get(r, "截止时间"))
            if is_expired(deadline):
                continue
            batch = get(r, "批次")
            if not batch:
                continue
            info = classify_mainland(batch, roles, company)
            out.append({
                "id": f"cn-{hashlib.sha1((company + roles + url).encode()).hexdigest()[:12]}", "url": url,
                "deadline": deadline, "updated": get(r, "更新时间"), "sheet": sheet_index, **info,
                "companyType": get(r, "企业性质"), "classes": get(r, "届次"), "education": get(r, "学历要求"),
                "writtenTest": get(r, "是否笔试"),
                "tr": {"company": company, "industry": get(r, "行业分类"),
                       "roles": " | ".join(x.strip() for x in re.split(r"[,，;；、\n]", roles) if x.strip())[:900],
                       "location": get(r, "工作地点"), "major": get(r, "专业要求") if get(r, "专业要求") != "/" else "",
                       "note": usable_note(get(r, "备注"))[:300]},
            })
    return out


def select_mainland(rows: list[dict], limit: int) -> list[dict]:
    """Keep every graduate programme, then fill balanced quotas per category (max 2 rows per company)."""
    quotas = {"Summer internship": 0.28, "Winter internship": 0.14, "Regular internship": 0.22,
              "Spring campus recruitment": 0.08,
              "Early autumn batch": 0.08, "Autumn campus recruitment": 0.20, "Autumn supplementary round": 0.06,
              "Experienced hire": 0.02}
    seen_urls: set[str] = set()
    unique = []
    for row in sorted(rows, key=lambda x: x["updated"], reverse=True):
        if row["url"] in seen_urls:
            continue
        seen_urls.add(row["url"])
        unique.append(row)
    chosen = [r for r in unique if r["jobType"] == "GRADUATE_PROGRAM"][: max(40, limit // 6)]
    taken = {r["id"] for r in chosen}
    per_company: dict[str, int] = {}
    for r in chosen:
        per_company[r["tr"]["company"]] = per_company.get(r["tr"]["company"], 0) + 1
    # State-owned, foreign and bank employers first inside each quota, then private companies.
    priority = {"央国企": 0, "外企": 0, "银行": 0, "合资": 1, "事业单位": 1}
    for label, share in quotas.items():
        pool = [r for r in unique if r["recruitBatch"] == label and r["id"] not in taken]
        pool.sort(key=lambda r: (priority.get(r["companyType"], 2), -(1 if r["deadline"] else 0)))
        count = 0
        for r in pool:
            if count >= int(limit * share):
                break
            company = r["tr"]["company"]
            if per_company.get(company, 0) >= 2:
                continue
            per_company[company] = per_company.get(company, 0) + 1
            chosen.append(r)
            taken.add(r["id"])
            count += 1
    return chosen


# ---------------------------------------------------------------- translation

_cache_lock = threading.Lock()


def deepseek_translate(items: list[dict], api_key: str) -> dict[str, dict[str, str]]:
    system = (
        "You translate Chinese job-board data into English for an English-only website. "
        "You receive JSON {\"items\":[{\"id\":..., \"fields\":{key: text}}]}. Return JSON "
        "{\"items\":[{\"id\":..., \"fields\":{same keys: English text}}]}. Rules: every value must contain only "
        "English/ASCII text, never any Chinese characters, pinyin-only phrases or Chinese punctuation. Empty values stay "
        "empty. Keep job codes, numbers, URLs and English brand names unchanged. For 'company' use the commonly used "
        "official English name; otherwise translate its meaning (e.g. a city state-owned holding group -> 'Shaoxing "
        "State-owned Capital Holding Group Co., Ltd.'). Keep ' | ' separators between roles exactly. Cities in English "
        "(Beijing, Shanghai). Be concise and faithful; do not invent facts."
    )
    body = json.dumps({
        "model": "deepseek-chat", "temperature": 0.1, "response_format": {"type": "json_object"},
        "messages": [{"role": "system", "content": system},
                     {"role": "user", "content": json.dumps({"items": items}, ensure_ascii=False)}],
    }, ensure_ascii=False).encode("utf-8")
    request = Request("https://api.deepseek.com/chat/completions", data=body, method="POST", headers={
        "Authorization": f"Bearer {api_key}", "Content-Type": "application/json", "User-Agent": USER_AGENT})
    with urlopen(request, timeout=180) as response:
        payload = json.loads(response.read(2_000_000).decode("utf-8"))
    data = json.loads(payload["choices"][0]["message"]["content"])
    return {str(x["id"]): {k: str(v) for k, v in x["fields"].items()} for x in data["items"]}


def translate_all(rows: list[dict], api_key: str, cache_path: Path, workers: int = 4, batch: int = 8,
                  translator: Callable[[list[dict], str], dict[str, dict[str, str]]] = deepseek_translate) -> list[str]:
    """Fill row['en'] for every row. Rows that cannot be translated cleanly are dropped (en stays unset)."""
    cache: dict[str, dict[str, str]] = {}
    if cache_path.exists():
        cache = json.loads(cache_path.read_text(encoding="utf-8"))

    def key(row: dict) -> str:
        return hashlib.sha1(json.dumps(row["tr"], ensure_ascii=False, sort_keys=True).encode()).hexdigest()

    todo = []
    for row in rows:
        cached = cache.get(key(row))
        if cached and not any(has_cjk(v) for v in cached.values()):
            row["en"] = cached
        else:
            todo.append(row)
    warnings: list[str] = []

    def run(group: list[dict], size: int) -> None:
        for start in range(0, len(group), size):
            part = group[start:start + size]
            payload = [{"id": r["id"], "fields": {k: v for k, v in r["tr"].items() if v}} for r in part]
            try:
                result = translator(payload, api_key)
            except Exception as exc:  # network / JSON error: retry smaller below
                if size > 1:
                    run(part, max(1, size // 2))
                else:
                    warnings.append(f"Translation failed for {part[0]['id']}: {exc}")
                continue
            for r in part:
                fields = result.get(r["id"])
                clean = fields and all(not has_cjk(v) for v in fields.values())
                if clean:
                    r["en"] = {k: ascii_punct(fields.get(k, "")) for k in r["tr"]}
                    with _cache_lock:
                        cache[key(r)] = r["en"]
                elif size > 1:
                    run([r], 1)
                else:
                    warnings.append(f"Dropped {r['id']}: translation still contained Chinese or was missing")

    chunks = [todo[i::workers] for i in range(workers)]
    with ThreadPoolExecutor(max_workers=workers) as pool:
        for future in as_completed([pool.submit(run, chunk, batch) for chunk in chunks if chunk]):
            future.result()
    cache_path.write_text(json.dumps(cache, ensure_ascii=False), encoding="utf-8")
    return warnings


# ---------------------------------------------------------------- posting builders

def build_hk(row: dict) -> dict:
    en = row["en"]
    salary_text = f"Estimated pay in the source sheet: {en['salary']}. " if en["salary"] else ""
    title = clip(en["direction"] or en["company"], 120)
    return {
        "companyName": clip(en["company"], 128), "positionTitle": title, "region": "HONG_KONG",
        "jobType": "GRADUATE_PROGRAM", "internshipKind": None, "recruitBatch": "Graduate / trainee listing",
        "industry": clip(en["industry"], 64), "location": "Hong Kong",
        "description": clip(f"{title} at {en['company']}. {salary_text}Listed as a graduate or trainee opportunity in the "
                            f"source sheet. Verify that this is a trainee programme on the employer page.", 1500),
        "requirements": clip(f"Source check: {en['verification']}. Confirm eligibility and the application route on the "
                             f"employer website.", 1000),
        "applicationDeadline": row["deadline"], "officialUrl": row["url"],
        "sourceName": "Hong Kong graduate programme list (checked 5 Dec 2026)", "sourceKey": "import-hk-graduate-2026-12",
        "active": True,
    }


def build_macao(row: dict) -> dict:
    en = row["en"]
    low, high, currency, period = row["pay"]
    pay = ""
    if low:
        amount = f"{currency or 'MOP'} {int(float(low)):,}" + (f"-{int(float(high)):,}" if high and high != low else "")
        pay = f"Pay: {amount} {PAY_PERIOD.get(period, '')}".strip() + ". "
    extras = [f"Experience: {en['experience']}" if en["experience"] else "",
              f"Key requirements: {en['keyRequirements']}" if en["keyRequirements"] else "",
              f"Language: {en['language']}" if en["language"] else "",
              f"Shift: {en['shift']}" if en["shift"] and en["shift"].lower() not in ("not disclosed", "undisclosed") else "",
              f"Notes: {en['note']}" if en["note"] else ""]
    work = {"全職": "Full-time", "兼職": "Part-time"}.get(row["workType"], "Work type not stated")
    reqs = [f"Education: {en['education']}" if en["education"] else "",
            f"Residency: {en['residency']}" if en["residency"] else "",
            f"Work permit: {en['permit']}" if en["permit"] else ""]
    return {
        "companyName": clip(en["company"], 128), "positionTitle": clip(en["title"], 120), "region": "MACAO",
        "jobType": "FULL_TIME", "internshipKind": None, "recruitBatch": work,
        "industry": clip(en["industry"], 64), "location": clip(en["district"] or "Macao", 128),
        "description": clip(f"{en['title']} at {en['company']}. {work}. {pay}" + ". ".join(x for x in extras if x), 3000),
        "requirements": clip("; ".join(x for x in reqs if x) or "See the original listing for requirements.", 1500),
        "applicationDeadline": row["deadline"], "officialUrl": row["url"],
        "sourceName": row["platform"], "sourceKey": "import-macau-2026-12", "active": True,
    }


def build_mainland(row: dict) -> dict:
    en = row["en"]
    roles = [x.strip() for x in en["roles"].split("|") if x.strip()] or [en["roles"]]
    title = compose_title([ascii_punct(r) for r in roles])
    company_type = COMPANY_TYPE.get(row["companyType"], "")
    desc = [f"{row['recruitBatch']} at {en['company']}.", f"Roles: {clip('; '.join(roles), 700)}."]
    if company_type:
        desc.append(f"Employer type: {company_type}.")
    if en["note"]:
        desc.append(f"Notes: {en['note']}")
    reqs = [f"Open to: {graduating_classes(row['classes'])}", f"Education: {education_text(row['education'])}"]
    if en["major"]:
        reqs.append(f"Major: {en['major']}")
    if "有笔试" in row["writtenTest"]:
        reqs.append("Written test required")
    kind = "internship" if row["jobType"] == "INTERNSHIP" else "campus"
    return {
        "companyName": clip(en["company"], 128), "positionTitle": title, "region": "MAINLAND_CHINA",
        "jobType": row["jobType"], "internshipKind": row["internshipKind"], "recruitBatch": row["recruitBatch"],
        "industry": clip(en["industry"], 64), "location": clip(en["location"] or "Mainland China", 128),
        "description": clip(" ".join(desc), 3000), "requirements": clip("; ".join(reqs) + ".", 1500),
        "applicationDeadline": row["deadline"], "officialUrl": row["url"],
        "sourceName": "Campus recruitment tracker spreadsheet (4 Dec 2026)",
        "sourceKey": f"import-mainland-{kind}-2026-12", "active": True,
    }


def finalize(rows: list[dict], builder: Callable[[dict], dict]) -> list[dict]:
    postings, seen = [], set()
    for row in rows:
        if "en" not in row:
            continue
        posting = builder(row)
        if any(has_cjk(v) for v in posting.values() if isinstance(v, str)):
            print(f"Dropped {row['id']}: Chinese text left after building", file=sys.stderr)
            continue
        url = posting["officialUrl"]
        if url in seen:
            url = f"{url}#amilingo-{row['id']}"
            posting["officialUrl"] = url
        seen.add(url)
        posting["originalFields"] = row["tr"]
        postings.append(posting)
    return postings


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--hong-kong", type=Path, required=True)
    parser.add_argument("--macao", type=Path, required=True)
    parser.add_argument("--mainland", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--mainland-limit", type=int, default=450)
    parser.add_argument("--workers", type=int, default=4)
    parser.add_argument("--cache", type=Path, default=Path(tempfile.gettempdir()) / "amilingo-job-import-cache.json")
    args = parser.parse_args()
    api_key = os.environ.get("DEEPSEEK_API_KEY", "").strip()
    if not api_key:
        print("DEEPSEEK_API_KEY is required to translate the spreadsheets.", file=sys.stderr)
        return 2

    hk, mo, cn_all = read_hong_kong(args.hong_kong), read_macao(args.macao), read_mainland(args.mainland)
    cn = select_mainland(cn_all, args.mainland_limit)
    print(f"Read: HK {len(hk)}, Macao {len(mo)}, mainland {len(cn_all)} usable -> {len(cn)} selected")
    warnings = translate_all(hk + mo + cn, api_key, args.cache, workers=args.workers)
    postings = finalize(hk, build_hk) + finalize(mo, build_macao) + finalize(cn, build_mainland)
    payload = {
        "crawledAt": datetime.now(timezone.utc).isoformat(),
        "notice": "Imported from spreadsheets supplied by the project team. Verify every posting on the employer page.",
        "count": len(postings), "warnings": warnings[:20], "postings": postings,
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(payload, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"Wrote {len(postings)} postings to {args.output}; {len(warnings)} warning(s)")
    for warning in warnings[:10]:
        print("WARNING:", warning)
    return 0 if postings else 1


if __name__ == "__main__":
    raise SystemExit(main())
