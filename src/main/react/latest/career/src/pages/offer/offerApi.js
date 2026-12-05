// API client for the Offer Compare module. Data is scoped by an anonymous workspace id kept in this browser.
const API_BASE = process.env.REACT_APP_API_BASE || "";
const WORKSPACE_KEY = "amilingo.career.offer-compare.workspace.v1";
const BASE = "/api/v1/career/offer-compare";

export function workspaceId() {
  let id = localStorage.getItem(WORKSPACE_KEY);
  if (!id || !/^[0-9a-f-]{36}$/i.test(id)) {
    id = crypto.randomUUID ? crypto.randomUUID() : "10000000-1000-4000-8000-100000000000".replace(/[018]/g, c =>
      (c ^ (crypto.getRandomValues(new Uint8Array(1))[0] & (15 >> (c / 4)))).toString(16));
    localStorage.setItem(WORKSPACE_KEY, id);
  }
  return id;
}

async function call(method, path, body) {
  const response = await fetch(`${API_BASE}${BASE}${path}`, {
    method,
    headers: { "Content-Type": "application/json", "X-Career-Workspace": workspaceId() },
    body: body === undefined ? undefined : JSON.stringify(body)
  });
  let payload;
  try { payload = await response.json(); } catch (_e) { throw new Error("The server returned an unreadable response."); }
  if (!response.ok || payload.success === false) throw new Error(payload.message || `Request failed (${response.status}).`);
  return payload.data;
}

export const offerApi = {
  offers: () => call("GET", "/offers"),
  create: offer => call("POST", "/offers", offer),
  update: (id, offer) => call("PUT", `/offers/${id}`, offer),
  remove: id => call("DELETE", `/offers/${id}`),
  fromJob: jobId => call("POST", `/offers/from-job/${jobId}`),
  samples: () => call("POST", "/offers/samples"),
  extract: body => call("POST", "/extractions", body),
  applyExtraction: (id, offer) => call("POST", `/extractions/${id}/apply`, offer),
  scenarios: () => call("GET", "/scenarios"),
  saveScenario: (id, s) => call(id ? "PUT" : "POST", id ? `/scenarios/${id}` : "/scenarios", s),
  deleteScenario: id => call("DELETE", `/scenarios/${id}`),
  weightProfiles: () => call("GET", "/weight-profiles"),
  saveWeights: (id, w) => call(id ? "PUT" : "POST", id ? `/weight-profiles/${id}` : "/weight-profiles", w),
  deleteWeights: id => call("DELETE", `/weight-profiles/${id}`),
  fx: () => call("GET", "/fx"),
  saveFx: fx => call("POST", "/fx", fx),
  rules: () => call("GET", "/rules"),
  compare: req => call("POST", "/comparisons", req),
  comparisons: () => call("GET", "/comparisons"),
  comparison: id => call("GET", `/comparisons/${id}`),
  deleteComparison: id => call("DELETE", `/comparisons/${id}`),
  recompute: id => call("POST", `/comparisons/${id}/recompute`),
  advice: id => call("POST", `/comparisons/${id}/advice`),
  exportUrl: id => `${API_BASE}${BASE}/comparisons/${id}/export.xlsx?workspace=${encodeURIComponent(workspaceId())}`
};

export const REGION_LABELS = { MAINLAND_CHINA: "Mainland China", HONG_KONG: "Hong Kong", MACAO: "Macao" };
export const REGION_CURRENCY = { MAINLAND_CHINA: "CNY", HONG_KONG: "HKD", MACAO: "MOP" };
export const FACTORS = ["INCOME", "STABILITY", "GROWTH", "WORK_LIFE", "COMMUTE", "BRAND", "INDUSTRY", "VISA", "REMOTE", "BENEFITS", "FAMILY"];
export const FACTOR_LABELS = {
  INCOME: "Income", STABILITY: "Stability", GROWTH: "Career growth", WORK_LIFE: "Work-life balance", COMMUTE: "Commute",
  BRAND: "Employer brand", INDUSTRY: "Industry", VISA: "Visa / work permit", REMOTE: "Remote work", BENEFITS: "Benefits",
  FAMILY: "Family factors", ROLE_FIT: "Role fit (not weighted)", CONTRACT: "Contract terms (not weighted)"
};
export const DEFAULT_WEIGHTS = { INCOME: 30, STABILITY: 10, GROWTH: 15, WORK_LIFE: 10, COMMUTE: 5, BRAND: 5, INDUSTRY: 5, VISA: 10, REMOTE: 0, BENEFITS: 5, FAMILY: 5 };

export function money(value, currency) {
  if (value === null || value === undefined) return "To confirm";
  return `${currency} ${Math.round(value).toLocaleString("en-US")}`;
}

/** Converts with the rates saved in a comparison (never live rates). */
export function convert(value, from, to, valueInCny) {
  if (value === null || value === undefined) return null;
  return value * valueInCny[from] / valueInCny[to];
}
