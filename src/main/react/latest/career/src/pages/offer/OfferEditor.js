import { useState } from "react";
import { Field, Notice } from "../../ui";
import { REGION_CURRENCY, REGION_LABELS } from "./offerApi";

const PAY_KINDS = ["BASE", "GUARANTEED_BONUS", "PERFORMANCE_BONUS", "COMMISSION", "ALLOWANCE", "HOUSING", "MEAL", "SERVICE_CHARGE", "TIPS", "SIGN_ON", "RELOCATION", "EQUITY", "OTHER"];
const PAY_UNITS = [["MONTHLY", "per month"], ["ANNUAL", "per year"], ["HOURLY", "per hour"], ["ONE_TIME", "one-time"], ["MONTHS_OF_BASE", "months of base"]];
const BENEFIT_TYPES = ["MEDICAL", "HOUSING", "MEALS", "ACCOMMODATION", "TRANSPORT", "RETIREMENT_EXTRA", "TRAINING", "OTHER"];
const label = v => v.toLowerCase().replace(/_/g, " ").replace(/^\w/, c => c.toUpperCase());

export function emptyOffer(region = "MAINLAND_CHINA") {
  return {
    company: "", title: "", industry: "", region, city: region === "MAINLAND_CHINA" ? "Shanghai" : REGION_LABELS[region], currency: REGION_CURRENCY[region],
    contractType: "PERMANENT", source: "MANUAL", verificationStatus: "UNVERIFIED", probationMonths: null, probationPayRate: null,
    noticeMonths: null, nonCompeteMonths: null, nonCompetePaid: null, terminationNotes: "", notes: "", ratings: {},
    payItems: [{ kind: "BASE", label: "Base salary", unit: "MONTHLY", guaranteedAmount: null, monthsPerYear: 12, guaranteed: true, taxable: true, cash: true, status: "CONFIRMED" }],
    benefits: [], work: { weeklyHours: null, daysPerWeek: 5, schedule: "STANDARD", overtimePaid: null, nightShift: false, remoteDaysPerWeek: 0, commuteMinutesOneWay: null, crossBorder: false, annualLeaveDays: null },
    regionProfile: { ruleCity: region === "MAINLAND_CHINA" ? "SHANGHAI" : null, workPermitType: "NONE", workPermitStatus: region === "MAINLAND_CHINA" ? "NOT_REQUIRED" : "UNKNOWN", residency: null }
  };
}

const num = v => (v === "" || v === null || v === undefined ? null : Number(v));
const bool = v => (v === "" ? null : v === "true");

/** Offer form. `confidence` (optional) highlights AI-extracted fields that need review. */
export default function OfferEditor({ initial, onSave, onCancel, saveLabel = "Save offer", confidence, hint }) {
  const [o, setO] = useState(() => ({ ...emptyOffer(initial?.region), ...initial, work: { ...emptyOffer().work, ...(initial?.work || {}) }, regionProfile: { ...emptyOffer(initial?.region).regionProfile, ...(initial?.regionProfile || {}) } }));
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const set = (k, v) => setO(x => ({ ...x, [k]: v }));
  const setWork = (k, v) => setO(x => ({ ...x, work: { ...x.work, [k]: v } }));
  const setProfile = (k, v) => setO(x => ({ ...x, regionProfile: { ...x.regionProfile, [k]: v } }));
  const setPay = (i, k, v) => setO(x => ({ ...x, payItems: x.payItems.map((p, j) => j === i ? { ...p, [k]: v } : p) }));
  const setBenefit = (i, k, v) => setO(x => ({ ...x, benefits: x.benefits.map((b, j) => j === i ? { ...b, [k]: v } : b) }));
  const setRating = (k, v) => setO(x => ({ ...x, ratings: { ...x.ratings, [k]: v === "" ? undefined : Number(v) } }));
  const conf = key => confidence && confidence[key] !== undefined ? <span className={`conf ${confidence[key] < 0.7 ? "low" : ""}`}>AI {Math.round(confidence[key] * 100)}%</span> : null;

  const changeRegion = region => setO(x => ({ ...x, region, currency: REGION_CURRENCY[region],
    regionProfile: { ...x.regionProfile, ruleCity: region === "MAINLAND_CHINA" ? (x.regionProfile.ruleCity || "SHANGHAI") : null } }));

  const submit = async e => {
    e.preventDefault();
    setBusy(true); setError("");
    try {
      const clean = {
        ...o, ratings: Object.fromEntries(Object.entries(o.ratings || {}).filter(([, v]) => v)),
        payItems: o.payItems.map(p => ({ ...p, guaranteedAmount: num(p.guaranteedAmount), targetAmount: num(p.targetAmount), maxAmount: num(p.maxAmount), monthsPerYear: num(p.monthsPerYear), vestingYears: num(p.vestingYears) })),
        benefits: o.benefits.map(b => ({ ...b, annualValue: num(b.annualValue) }))
      };
      await onSave(clean);
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  };

  const p = o.regionProfile, w = o.work;
  return <form className="panel form-grid offer-editor" onSubmit={submit}>
    {hint && <Notice>{hint}</Notice>}
    <h3 className="field-wide">Employer and role</h3>
    <Field label={<>Company {conf("company")}</>}><input required maxLength={128} value={o.company || ""} onChange={e => set("company", e.target.value)} /></Field>
    <Field label={<>Job title {conf("title")}</>}><input required maxLength={128} value={o.title || ""} onChange={e => set("title", e.target.value)} /></Field>
    <Field label="Industry"><input maxLength={64} value={o.industry || ""} onChange={e => set("industry", e.target.value)} /></Field>
    <Field label="Region"><select value={o.region} onChange={e => changeRegion(e.target.value)}>{Object.entries(REGION_LABELS).map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
    <Field label="City"><input maxLength={64} value={o.city || ""} onChange={e => set("city", e.target.value)} /></Field>
    <Field label="Currency"><select value={o.currency} onChange={e => set("currency", e.target.value)}>{["CNY", "HKD", "MOP"].map(c => <option key={c}>{c}</option>)}</select></Field>
    <Field label="Contract type"><select value={o.contractType || "UNKNOWN"} onChange={e => set("contractType", e.target.value)}>{["PERMANENT", "FIXED_TERM", "INTERNSHIP", "PART_TIME", "UNKNOWN"].map(v => <option key={v} value={v}>{label(v)}</option>)}</select></Field>
    <Field label="Verification"><select value={o.verificationStatus || "UNVERIFIED"} onChange={e => set("verificationStatus", e.target.value)}><option value="UNVERIFIED">Not yet checked against the written offer</option><option value="VERIFIED">Checked against the written offer</option></select></Field>

    <h3 className="field-wide">Pay <small className="muted">Leave an amount empty if you do not know it: it is shown as "to confirm", never counted as 0.</small></h3>
    <div className="field-wide pay-table">
      {o.payItems.map((it, i) => <div className="pay-row" key={i}>
        <select aria-label="Kind" value={it.kind} onChange={e => setPay(i, "kind", e.target.value)}>{PAY_KINDS.map(k => <option key={k} value={k}>{label(k)}</option>)}</select>
        <input aria-label="Label" placeholder="Label" value={it.label || ""} onChange={e => setPay(i, "label", e.target.value)} />
        <select aria-label="Unit" value={it.unit} onChange={e => setPay(i, "unit", e.target.value)}>{PAY_UNITS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select>
        <input aria-label="Guaranteed amount" type="number" min="0" step="any" placeholder="Guaranteed" value={it.guaranteedAmount ?? ""} onChange={e => setPay(i, "guaranteedAmount", e.target.value)} />
        <input aria-label="Target amount" type="number" min="0" step="any" placeholder="Target" value={it.targetAmount ?? ""} onChange={e => setPay(i, "targetAmount", e.target.value)} />
        <input aria-label="Maximum amount" type="number" min="0" step="any" placeholder="Max" value={it.maxAmount ?? ""} onChange={e => setPay(i, "maxAmount", e.target.value)} />
        {(it.unit === "MONTHLY" || it.unit === "ANNUAL") && <input aria-label="Months per year" type="number" min="1" max="24" step="0.5" title="Months paid per year, e.g. 13 for a 13th month or double pay" placeholder="Months/yr" value={it.monthsPerYear ?? ""} onChange={e => setPay(i, "monthsPerYear", e.target.value)} />}
        {it.kind === "EQUITY" && <input aria-label="Vesting years" type="number" min="1" max="10" placeholder="Vesting yrs" value={it.vestingYears ?? ""} onChange={e => setPay(i, "vestingYears", e.target.value)} />}
        <label className="check"><input type="checkbox" checked={it.guaranteed !== false} onChange={e => setPay(i, "guaranteed", e.target.checked)} /> Guaranteed</label>
        <label className="check"><input type="checkbox" checked={it.taxable !== false} onChange={e => setPay(i, "taxable", e.target.checked)} /> Taxable</label>
        <label className="check"><input type="checkbox" checked={it.cash !== false} onChange={e => setPay(i, "cash", e.target.checked)} /> Cash</label>
        {it.status === "AI_EXTRACTED" && <span className="conf">AI</span>}
        {it.evidence && <small className="muted evidence" title={it.evidence}>“{it.evidence}”</small>}
        <button type="button" className="icon-button" aria-label="Remove pay item" onClick={() => set("payItems", o.payItems.filter((_, j) => j !== i))}>×</button>
      </div>)}
      <button type="button" className="button ghost small" onClick={() => set("payItems", [...o.payItems, { kind: "PERFORMANCE_BONUS", unit: "MONTHS_OF_BASE", guaranteed: false, taxable: true, cash: true, status: "CONFIRMED" }])}>+ Add pay item</button>
    </div>

    <h3 className="field-wide">Benefits</h3>
    <div className="field-wide pay-table">
      {o.benefits.map((b, i) => <div className="pay-row" key={i}>
        <select aria-label="Benefit type" value={b.type} onChange={e => setBenefit(i, "type", e.target.value)}>{BENEFIT_TYPES.map(k => <option key={k} value={k}>{label(k)}</option>)}</select>
        <input aria-label="Benefit label" placeholder="Label" value={b.label || ""} onChange={e => setBenefit(i, "label", e.target.value)} />
        <input aria-label="Annual value" type="number" min="0" step="any" placeholder="Value per year" value={b.annualValue ?? ""} onChange={e => setBenefit(i, "annualValue", e.target.value)} />
        <button type="button" className="icon-button" aria-label="Remove benefit" onClick={() => set("benefits", o.benefits.filter((_, j) => j !== i))}>×</button>
      </div>)}
      <button type="button" className="button ghost small" onClick={() => set("benefits", [...o.benefits, { type: "MEDICAL", status: "CONFIRMED" }])}>+ Add benefit</button>
    </div>

    <h3 className="field-wide">Hours and commute</h3>
    <Field label="Weekly hours"><input type="number" min="1" max="100" step="0.5" value={w.weeklyHours ?? ""} onChange={e => setWork("weeklyHours", num(e.target.value))} /></Field>
    <Field label="Days per week"><input type="number" min="1" max="7" step="0.5" value={w.daysPerWeek ?? ""} onChange={e => setWork("daysPerWeek", num(e.target.value))} /></Field>
    <Field label="Schedule"><select value={w.schedule || "STANDARD"} onChange={e => setWork("schedule", e.target.value)}>
      <option value="STANDARD">Standard</option><option value="NINE_NINE_SIX">996 (9am–9pm, 6 days)</option><option value="BIG_SMALL_WEEK">Alternating 5/6-day weeks</option><option value="SHIFT">Shifts</option><option value="FLEXIBLE">Flexible</option></select></Field>
    <Field label="Overtime paid"><select value={w.overtimePaid === null || w.overtimePaid === undefined ? "" : String(w.overtimePaid)} onChange={e => setWork("overtimePaid", bool(e.target.value))}><option value="">Not stated</option><option value="true">Yes</option><option value="false">No</option></select></Field>
    <Field label="Annual leave (days)"><input type="number" min="0" max="60" value={w.annualLeaveDays ?? ""} onChange={e => setWork("annualLeaveDays", num(e.target.value))} /></Field>
    <Field label="Remote days per week"><input type="number" min="0" max="7" step="0.5" value={w.remoteDaysPerWeek ?? ""} onChange={e => setWork("remoteDaysPerWeek", num(e.target.value))} /></Field>
    <Field label="Commute, one way (minutes)"><input type="number" min="0" max="300" value={w.commuteMinutesOneWay ?? ""} onChange={e => setWork("commuteMinutesOneWay", num(e.target.value))} /></Field>
    <label className="check"><input type="checkbox" checked={!!w.crossBorder} onChange={e => setWork("crossBorder", e.target.checked)} /> Cross-border commute</label>
    <label className="check"><input type="checkbox" checked={!!w.nightShift} onChange={e => setWork("nightShift", e.target.checked)} /> Night shifts</label>

    <h3 className="field-wide">Contract</h3>
    <Field label="Probation (months)"><input type="number" min="0" max="24" value={o.probationMonths ?? ""} onChange={e => set("probationMonths", num(e.target.value))} /></Field>
    <Field label="Probation pay (% of salary)"><input type="number" min="1" max="100" value={o.probationPayRate == null ? "" : Math.round(o.probationPayRate * 100)} onChange={e => set("probationPayRate", e.target.value === "" ? null : Number(e.target.value) / 100)} /></Field>
    <Field label="Notice period (months)"><input type="number" min="0" max="12" value={o.noticeMonths ?? ""} onChange={e => set("noticeMonths", num(e.target.value))} /></Field>
    <Field label="Non-compete (months)"><input type="number" min="0" max="36" value={o.nonCompeteMonths ?? ""} onChange={e => set("nonCompeteMonths", num(e.target.value))} /></Field>
    <Field label="Non-compete paid"><select value={o.nonCompetePaid == null ? "" : String(o.nonCompetePaid)} onChange={e => set("nonCompetePaid", bool(e.target.value))}><option value="">Not stated</option><option value="true">Yes</option><option value="false">No</option></select></Field>
    <Field label="Termination terms" wide><textarea rows="2" maxLength={2000} value={o.terminationNotes || ""} onChange={e => set("terminationNotes", e.target.value)} /></Field>

    <h3 className="field-wide">{REGION_LABELS[o.region]} details</h3>
    {o.region === "MAINLAND_CHINA" && <>
      <Field label="Social insurance rules" hint="Rates differ by city; there is no national default">
        <select value={p.ruleCity || "CUSTOM"} onChange={e => setProfile("ruleCity", e.target.value)}><option value="SHANGHAI">Shanghai (2026 rules)</option><option value="BEIJING">Beijing (2026 rules)</option><option value="CUSTOM">Other city: enter limits</option></select></Field>
      {p.ruleCity === "CUSTOM" && <>
        <Field label="Base minimum (monthly)"><input type="number" min="0" value={p.customBaseMin ?? ""} onChange={e => setProfile("customBaseMin", num(e.target.value))} /></Field>
        <Field label="Base maximum (monthly)"><input type="number" min="0" value={p.customBaseMax ?? ""} onChange={e => setProfile("customBaseMax", num(e.target.value))} /></Field>
      </>}
      <Field label="Contribution base (if different)"><input type="number" min="0" value={p.socialBaseOverride ?? ""} onChange={e => setProfile("socialBaseOverride", num(e.target.value))} /></Field>
      <Field label="Housing fund rate (%)"><input type="number" min="5" max="12" value={p.housingFundRate == null ? "" : Math.round(p.housingFundRate * 100)} onChange={e => setProfile("housingFundRate", e.target.value === "" ? null : Number(e.target.value) / 100)} /></Field>
      <Field label="Special additional deductions (per year)" hint="Children, rent or housing loan, elderly care, continuing education…"><input type="number" min="0" value={p.specialDeductionsAnnual ?? ""} onChange={e => setProfile("specialDeductionsAnnual", num(e.target.value))} /></Field>
    </>}
    {o.region === "HONG_KONG" && <>
      <Field label="Total allowances you can claim" hint="Leave empty to use the basic allowance only"><input type="number" min="0" value={p.hkAllowances ?? ""} onChange={e => setProfile("hkAllowances", num(e.target.value))} /></Field>
      <Field label="Other deductions (per year)"><input type="number" min="0" value={p.hkOtherDeductions ?? ""} onChange={e => setProfile("hkOtherDeductions", num(e.target.value))} /></Field>
    </>}
    {o.region === "MACAO" && <Field label="Residency"><select value={p.residency || ""} onChange={e => setProfile("residency", e.target.value || null)}><option value="">Not stated</option><option value="RESIDENT">Macao resident</option><option value="NON_RESIDENT">Non-resident worker (blue card)</option></select></Field>}
    <Field label="Work permit"><select value={p.workPermitType || "NONE"} onChange={e => setProfile("workPermitType", e.target.value)}>
      {[["NONE", "Not needed"], ["IANG", "HK IANG"], ["ASMTP", "HK ASMTP"], ["TTPS", "HK Top Talent Pass"], ["GEP", "HK General Employment Policy"], ["QMAS", "HK QMAS"], ["BLUE_CARD", "Macao blue card"], ["OTHER", "Other"]].map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
    <Field label="Work permit status"><select value={p.workPermitStatus || "UNKNOWN"} onChange={e => setProfile("workPermitStatus", e.target.value)}>
      {[["NOT_REQUIRED", "Not required"], ["HELD", "Already held"], ["APPROVED", "Approved"], ["EMPLOYER_SPONSORING", "Employer will apply"], ["APPLICATION_PENDING", "Application submitted"], ["NOT_STARTED", "Not started"], ["UNKNOWN", "Unknown"]].map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
    {o.region === "MACAO" && p.residency === "NON_RESIDENT" && <label className="check"><input type="checkbox" checked={!!p.employerQuotaConfirmed} onChange={e => setProfile("employerQuotaConfirmed", e.target.checked)} /> Employer confirmed in writing that it holds a non-resident worker quota</label>}

    <h3 className="field-wide">Your ratings (1–5, your own judgement)</h3>
    {["GROWTH", "BRAND", "INDUSTRY", "FAMILY", "ROLE_FIT"].map(k => <Field key={k} label={{ GROWTH: "Career growth", BRAND: "Employer brand", INDUSTRY: "Industry", FAMILY: "Fit with family plans", ROLE_FIT: "Role fit" }[k]}>
      <select value={o.ratings?.[k] ?? ""} onChange={e => setRating(k, e.target.value)}><option value="">Not rated</option>{[1, 2, 3, 4, 5].map(n => <option key={n} value={n}>{n}</option>)}</select></Field>)}
    <Field label="Notes" wide><textarea rows="2" maxLength={3000} value={o.notes || ""} onChange={e => set("notes", e.target.value)} /></Field>

    <div className="field-wide form-actions">
      <button className="button" type="submit" disabled={busy}>{busy ? "Saving…" : saveLabel}</button>
      {onCancel && <button className="button ghost" type="button" onClick={onCancel}>Cancel</button>}
    </div>
    <Notice tone="danger">{error}</Notice>
  </form>;
}
