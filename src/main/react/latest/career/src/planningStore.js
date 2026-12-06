export const PLANNING_STORAGE_KEY = "amilingo.career.planner.v1";

const emptyPlan = {
  version: 1,
  assessment: { interest: "", workStyle: "", priority: "", industry: "", skills: "" },
  goals: [],
  reviews: [],
  timelineChecks: {},
  milestones: [],
  destinations: []
};

export function loadPlanning(storage = localStorage) {
  try {
    const value = JSON.parse(storage.getItem(PLANNING_STORAGE_KEY) || "{}");
    return {
      ...emptyPlan,
      assessment: { ...emptyPlan.assessment, ...(value.assessment || {}) },
      goals: Array.isArray(value.goals) ? value.goals : [],
      reviews: Array.isArray(value.reviews) ? value.reviews : [],
      timelineChecks: value.timelineChecks && typeof value.timelineChecks === "object" ? value.timelineChecks : {},
      milestones: Array.isArray(value.milestones) ? value.milestones : [],
      destinations: Array.isArray(value.destinations) ? value.destinations : []
    };
  } catch (_error) {
    return { ...emptyPlan, assessment: { ...emptyPlan.assessment } };
  }
}

export function savePlanning(storage, value) {
  const next = { ...emptyPlan, ...value, version: 1 };
  storage.setItem(PLANNING_STORAGE_KEY, JSON.stringify(next));
  return next;
}

export function planningId(prefix) {
  return window.crypto?.randomUUID?.() || `${prefix}-${Date.now()}-${Math.random().toString(16).slice(2)}`;
}
