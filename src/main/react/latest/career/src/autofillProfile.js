export function buildAutofillExport(profile, now = new Date()) {
  return {
    format: "amilingo-career-autofill-profile",
    version: 1,
    exportedAt: now.toISOString(),
    profile: { ...(profile || {}) }
  };
}
