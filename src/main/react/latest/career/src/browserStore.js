// Local data for the built-in browser: favorite sites and recently opened pages, stored in this browser only.
const FAVORITES_KEY = "amilingo.career.browser.favorites.v1";
const RECENT_KEY = "amilingo.career.browser.recent.v1";
const VERSION = 1;
const MAX_FAVORITES = 50;
const MAX_RECENT = 30;
const RECENT_DAYS = 7;

export function safeHttpsUrl(value) {
  try {
    const url = new URL(String(value || "").trim());
    return url.protocol === "https:" ? url.href : "";
  } catch (_error) {
    return "";
  }
}

export function hostOf(url) {
  try { return new URL(url).hostname.replace(/^www\./, ""); } catch (_error) { return ""; }
}

function text(value, limit) {
  return typeof value === "string" ? value.trim().slice(0, limit) : "";
}

function read(key) {
  try {
    const payload = JSON.parse(localStorage.getItem(key));
    return payload && payload.version === VERSION && Array.isArray(payload.items) ? payload.items : [];
  } catch (_error) {
    return [];
  }
}

function write(key, items) {
  localStorage.setItem(key, JSON.stringify({ version: VERSION, items }));
  return items;
}

function normalize(item, dateField) {
  const url = safeHttpsUrl(item && item.url);
  return url ? { url, title: text(item.title, 200) || hostOf(url), [dateField]: text(item[dateField], 40) } : null;
}

export function loadFavorites() {
  return read(FAVORITES_KEY).map(item => normalize(item, "addedAt")).filter(Boolean).slice(0, MAX_FAVORITES);
}

export function isFavorite(url) {
  return loadFavorites().some(item => item.url === url);
}

export function toggleFavorite(url, title) {
  const safe = safeHttpsUrl(url);
  if (!safe) return loadFavorites();
  const items = loadFavorites();
  if (items.some(item => item.url === safe)) return write(FAVORITES_KEY, items.filter(item => item.url !== safe));
  return write(FAVORITES_KEY, [{ url: safe, title: text(title, 200) || hostOf(safe), addedAt: new Date().toISOString() }, ...items].slice(0, MAX_FAVORITES));
}

export function removeFavorite(url) {
  return write(FAVORITES_KEY, loadFavorites().filter(item => item.url !== url));
}

export function loadRecent() {
  const cutoff = Date.now() - RECENT_DAYS * 24 * 60 * 60 * 1000;
  return read(RECENT_KEY).map(item => normalize(item, "openedAt")).filter(Boolean)
    .filter(item => Date.parse(item.openedAt) >= cutoff).slice(0, MAX_RECENT);
}

export function recordRecent(url, title) {
  const safe = safeHttpsUrl(url);
  if (!safe) return loadRecent();
  const rest = loadRecent().filter(item => item.url !== safe);
  return write(RECENT_KEY, [{ url: safe, title: text(title, 200) || hostOf(safe), openedAt: new Date().toISOString() }, ...rest].slice(0, MAX_RECENT));
}

export function clearRecent() {
  return write(RECENT_KEY, []);
}

const SEARCH_ENGINES = {
  bing: { label: "Bing", url: q => `https://cn.bing.com/search?q=${encodeURIComponent(q)}` },
  baidu: { label: "Baidu", url: q => `https://www.baidu.com/s?wd=${encodeURIComponent(q)}` }
};
export const searchEngines = Object.entries(SEARCH_ENGINES).map(([key, value]) => ({ key, label: value.label }));

/** Turn address-bar input into a URL: open anything that looks like a URL (always https), otherwise search. */
export function resolveInput(input, engine = "bing") {
  const value = String(input || "").trim();
  if (!value) return "";
  if (/^https?:\/\//i.test(value)) return safeHttpsUrl(value.replace(/^http:\/\//i, "https://"));
  if (!/\s/.test(value) && /^[\w-]+(\.[\w-]+)+(:\d+)?(\/.*)?$/.test(value)) return safeHttpsUrl(`https://${value}`);
  return (SEARCH_ENGINES[engine] || SEARCH_ENGINES.bing).url(value);
}

/** Guess role and company from the page title; the user can edit both before saving. */
export function guessJobFromTitle(title, url) {
  const parts = String(title || "").split(/\s+[-|｜_–—]\s+|\s*[|｜]\s*/).map(part => part.trim()).filter(Boolean);
  return {
    positionTitle: parts[0] || "",
    companyName: parts.length > 1 ? parts[parts.length - 1] : hostOf(url)
  };
}

/** Career links: the same official employer career pages used by the job crawler. */
export const careerNavigation = [
  { region: "Mainland", name: "ByteDance Campus Careers", url: "https://jobs.bytedance.com/campus" },
  { region: "Mainland", name: "Baidu Talent · Internships", url: "https://talent.baidu.com/jobs/list?recruitType=INTERN" },
  { region: "Mainland", name: "Baidu Talent · Graduates", url: "https://talent.baidu.com/jobs/list?recruitType=GRADUATE" },
  { region: "Hong Kong", name: "MTR Careers", url: "https://careers.mtr.com.hk/careersection/mtr_external/joblist.ftl?lang=en" },
  { region: "Hong Kong", name: "HKJC Careers", url: "https://careers.hkjc.com/go/Apply-Now/7951310/" },
  { region: "Macao", name: "Sands China Careers", url: "https://en.sandsresortsmacao.com/sands-lifestyle/about-us/job-list.html" },
  { region: "Macao", name: "Wynn Careers Macau", url: "https://www.wynncareersmacau.com/open-roles/" }
];
