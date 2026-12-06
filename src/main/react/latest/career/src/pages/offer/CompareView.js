import { useEffect, useMemo, useState } from "react";
import { Field, Notice } from "../../ui";
import { DEFAULT_WEIGHTS, FACTORS, FACTOR_LABELS, REGION_LABELS, convert, money, offerApi } from "./offerApi";

const COST_FIELDS = [["rent", "Rent"], ["transport", "Transport"], ["food", "Food"], ["medical", "Medical"], ["other", "Other fixed costs"]];
const num = v => (v === "" ? null : Number(v));

/** Comparison settings (weights, living costs, exchange rates) and the side-by-side result. */
export default function CompareView({ offers, selectedIds, initialComparison, onSaved }) {
  const selected = offers.filter(o => selectedIds.includes(o.id));
  const [weights, setWeights] = useState(DEFAULT_WEIGHTS);
  const [profiles, setProfiles] = useState([]);
  const [profileName, setProfileName] = useState("");
  const [costs, setCosts] = useState({});
  const [scenarios, setScenarios] = useState([]);
  const [scenarioName, setScenarioName] = useState("");
  const [fxList, setFxList] = useState([]);
  const [fxId, setFxId] = useState("");
  const [manualFx, setManualFx] = useState({ HKD: "", MOP: "", source: "" });
  const [opts, setOpts] = useState({ baseCurrency: "CNY", scoreBasis: "TARGET", scorePeriod: "LONG_TERM", afterTax: true, includeEquity: false });
  const [saved, setSaved] = useState(initialComparison || null);
  const [advice, setAdvice] = useState(initialComparison?.advice || null);
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState("");

  useEffect(() => {
    offerApi.weightProfiles().then(setProfiles).catch(() => {});
    offerApi.scenarios().then(setScenarios).catch(() => {});
    offerApi.fx().then(list => { setFxList(list); if (list[0]) setFxId(list[0].id); }).catch(e => setMessage(e.message));
  }, []);

  const total = FACTORS.reduce((s, f) => s + (Number(weights[f]) || 0), 0);
  const setCost = (id, k, v) => setCosts(c => ({ ...c, [id]: { housingMode: "LOCAL", ...(c[id] || {}), [k]: k === "housingMode" ? v : num(v) } }));
  const run = async () => {
    if (total !== 100) { setMessage(`Weights must add up to 100% (now ${total}%).`); return; }
    setBusy("compare"); setMessage(""); setAdvice(null);
    try {
      const result = await offerApi.compare({ offerIds: selected.map(o => o.id), costs: Object.keys(costs).length ? costs : null, weights, fxSnapshotId: fxId || null, ...opts });
      setSaved(result); onSaved?.(result);
    } catch (e) { setMessage(e.message); } finally { setBusy(""); }
  };
  const saveProfile = async () => {
    if (!profileName.trim()) { setMessage("Name the weight profile first."); return; }
    try { const p = await offerApi.saveWeights(null, { name: profileName.trim(), weights }); setProfiles([p, ...profiles]); setProfileName(""); setMessage("Weight profile saved."); } catch (e) { setMessage(e.message); }
  };
  const saveScenario = async () => {
    if (!scenarioName.trim()) { setMessage("Name the scenario first."); return; }
    try { const s = await offerApi.saveScenario(null, { name: scenarioName.trim(), baseCurrency: opts.baseCurrency, costs }); setScenarios([s, ...scenarios]); setScenarioName(""); setMessage("Scenario saved."); } catch (e) { setMessage(e.message); }
  };
  const addFx = async () => {
    try {
      const f = await offerApi.saveFx({ valueInCny: { HKD: Number(manualFx.HKD), MOP: Number(manualFx.MOP) }, source: manualFx.source || "Entered by you" });
      setFxList([f, ...fxList]); setFxId(f.id); setManualFx({ HKD: "", MOP: "", source: "" }); setMessage("Your exchange rates were saved as a new snapshot.");
    } catch (e) { setMessage(e.message); }
  };
  const getAdvice = async () => {
    setBusy("advice"); setMessage("The AI is reading the calculated comparison…");
    try { setAdvice(await offerApi.advice(saved.id)); setMessage(""); } catch (e) { setMessage(e.message); } finally { setBusy(""); }
  };
  const verify = async () => {
    try { const r = await offerApi.recompute(saved.id); setMessage(r.identical ? "Recomputed with the saved rule versions and exchange rates: identical result." : "Recomputed result differs from the saved report."); } catch (e) { setMessage(e.message); }
  };

  return <>
    {!initialComparison && <section className="panel compare-settings">
      <div className="section-title"><h2>Your priorities</h2><span className={total === 100 ? "" : "danger-text"}>Total {total}% {total === 100 ? "✓" : "(must be 100%)"}</span></div>
      <div className="weight-grid">{FACTORS.map(f => <Field key={f} label={`${FACTOR_LABELS[f]} · ${weights[f] || 0}%`}>
        <input type="range" min="0" max="60" step="5" value={weights[f] || 0} onChange={e => setWeights({ ...weights, [f]: Number(e.target.value) })} /></Field>)}</div>
      <div className="form-actions">
        <select aria-label="Saved weight profiles" value="" onChange={e => { const p = profiles.find(x => x.id === e.target.value); if (p) setWeights({ ...DEFAULT_WEIGHTS, ...p.weights }); }}>
          <option value="">Load a saved profile…</option>{profiles.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}</select>
        <input placeholder="Profile name" value={profileName} onChange={e => setProfileName(e.target.value)} aria-label="Profile name" />
        <button type="button" className="button ghost small" onClick={saveProfile}>Save weights</button>
        <button type="button" className="button ghost small" onClick={() => setWeights(DEFAULT_WEIGHTS)}>Reset</button>
      </div>

      <div className="section-title"><h2>Living costs (monthly, in each offer's currency)</h2><span>Your own scenario; leave empty to skip</span></div>
      <div className="cost-grid">{selected.map(o => <div key={o.id} className="cost-card">
        <b>{o.company}</b><small className="muted">{REGION_LABELS[o.region]} · {o.currency}</small>
        <select aria-label="Housing" value={costs[o.id]?.housingMode || "LOCAL"} onChange={e => setCost(o.id, "housingMode", e.target.value)}><option value="LOCAL">Live locally</option><option value="CROSS_BORDER">Live across the border</option></select>
        {COST_FIELDS.map(([k, l]) => <label key={k} className="cost-field">{l}<input type="number" min="0" value={costs[o.id]?.[k] ?? ""} onChange={e => setCost(o.id, k, e.target.value)} /></label>)}
      </div>)}</div>
      <div className="form-actions">
        <select aria-label="Saved scenarios" value="" onChange={e => { const s = scenarios.find(x => x.id === e.target.value); if (s) setCosts(s.costs || {}); }}>
          <option value="">Load a saved scenario…</option>{scenarios.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}</select>
        <input placeholder="Scenario name" value={scenarioName} onChange={e => setScenarioName(e.target.value)} aria-label="Scenario name" />
        <button type="button" className="button ghost small" onClick={saveScenario}>Save scenario</button>
      </div>

      <div className="section-title"><h2>Exchange rates and view</h2><span>The report keeps the rates it used</span></div>
      <div className="form-grid">
        <Field label="Exchange-rate snapshot"><select value={fxId} onChange={e => setFxId(e.target.value)}>{fxList.map(f => <option key={f.id} value={f.id}>
          {f.asOf} · 1 HKD = {f.valueInCny.HKD} CNY · 1 MOP = {f.valueInCny.MOP} CNY{f.manual ? " (yours)" : ""}</option>)}</select></Field>
        <Field label="Or enter today's rates" hint="CNY value of 1 HKD and 1 MOP"><div className="inline-inputs">
          <input placeholder="HKD" type="number" step="0.0001" value={manualFx.HKD} onChange={e => setManualFx({ ...manualFx, HKD: e.target.value })} />
          <input placeholder="MOP" type="number" step="0.0001" value={manualFx.MOP} onChange={e => setManualFx({ ...manualFx, MOP: e.target.value })} />
          <input placeholder="Source" value={manualFx.source} onChange={e => setManualFx({ ...manualFx, source: e.target.value })} />
          <button type="button" className="button ghost small" disabled={!manualFx.HKD || !manualFx.MOP} onClick={addFx}>Save</button></div></Field>
        <Field label="Compare in"><select value={opts.baseCurrency} onChange={e => setOpts({ ...opts, baseCurrency: e.target.value })}>{["CNY", "HKD", "MOP"].map(c => <option key={c}>{c}</option>)}</select></Field>
        <Field label="Income used for scoring"><select value={opts.scoreBasis} onChange={e => setOpts({ ...opts, scoreBasis: e.target.value })}><option value="GUARANTEED">Guaranteed</option><option value="TARGET">Target</option><option value="MAX">Maximum</option></select></Field>
        <Field label="Period"><select value={opts.scorePeriod} onChange={e => setOpts({ ...opts, scorePeriod: e.target.value })}><option value="LONG_TERM">Long-term normal year</option><option value="FIRST_YEAR">First year</option></select></Field>
        <Field label="Tax"><select value={String(opts.afterTax)} onChange={e => setOpts({ ...opts, afterTax: e.target.value === "true" })}><option value="true">After tax and living costs</option><option value="false">Before tax</option></select></Field>
        <label className="check"><input type="checkbox" checked={opts.includeEquity} onChange={e => setOpts({ ...opts, includeEquity: e.target.checked })} /> Include equity in income score</label>
      </div>
      <button className="button" type="button" disabled={busy === "compare" || selected.length < 2} onClick={run}>{busy === "compare" ? "Comparing…" : `Compare ${selected.length} offers`}</button>
    </section>}
    <Notice tone={/must|invalid|missing|failed|error|not found/i.test(message) ? "danger" : "info"}>{message}</Notice>
    {saved && <Result saved={saved} offers={offers} advice={advice} busy={busy} onAdvice={getAdvice} onVerify={verify} />}
  </>;
}

function Result({ saved, offers, advice, busy, onAdvice, onVerify }) {
  const c = saved.result;
  const [view, setView] = useState({ basis: c.scoreBasis, period: c.scorePeriod, currency: c.baseCurrency, tax: "after", equity: c.includeEquity, original: false });
  const [open, setOpen] = useState(null);
  const ordered = useMemo(() => [...c.offers].sort((a, b) => (c.ranking.indexOf(a.offerId) + 1 || 99) - (c.ranking.indexOf(b.offerId) + 1 || 99)), [c]);
  const show = (v, o) => view.original ? money(v, o.currency) : money(convert(v, o.currency, view.currency, c.valueInCny), view.currency);
  const p = o => o.periods[`${view.basis}_${view.period}`];
  const rows = [
    ["Gross cash", o => p(o).grossCash == null ? null : p(o).grossCash + (view.equity ? p(o).equity : 0)],
    ["  Fixed", o => p(o).fixedCash], ["  Variable (bonus, commission…)", o => p(o).variableCash], ["  One-time", o => p(o).oneTimeCash],
    ["Equity (non-cash, per year)", o => p(o).equity],
    ...(view.tax === "after" ? [
      ["Employee social insurance / MPF", o => p(o).employeeSocial], ["Housing fund (employee)", o => p(o).housingFundEmployee],
      ["Tax (estimate)", o => p(o).tax], ["Take-home cash (estimate)", o => p(o).netCash],
      ["Living costs per year", o => p(o).annualLivingCost], ["Cost-adjusted take-home (estimate)", o => p(o).costAdjustedNet]] : []),
    ["Benefit value per year", o => p(o).benefitValue], ["Employer pension / social security", o => p(o).employerRetirement]
  ];
  return <section className="panel compare-result">
    <div className="section-title"><h2>{saved.title}</h2><span>Saved {new Date(saved.createdAt).toLocaleString("en-GB")}</span></div>
    <div className="recommendation"><b>Recommendation under your weights</b><p>{c.recommendation}</p></div>
    <div className="view-toggles">
      <select aria-label="Amount view" value={view.basis} onChange={e => setView({ ...view, basis: e.target.value })}><option value="GUARANTEED">Guaranteed</option><option value="TARGET">Target</option><option value="MAX">Maximum</option></select>
      <select aria-label="Period" value={view.period} onChange={e => setView({ ...view, period: e.target.value })}><option value="LONG_TERM">Long-term</option><option value="FIRST_YEAR">First year</option></select>
      <select aria-label="Tax" value={view.tax} onChange={e => setView({ ...view, tax: e.target.value })}><option value="after">After tax</option><option value="before">Before tax</option></select>
      <select aria-label="Currency" value={view.original ? "ORIGINAL" : view.currency} onChange={e => setView({ ...view, original: e.target.value === "ORIGINAL", currency: e.target.value === "ORIGINAL" ? view.currency : e.target.value })}>
        {["CNY", "HKD", "MOP"].map(x => <option key={x} value={x}>{x}</option>)}<option value="ORIGINAL">Each offer's own currency</option></select>
      <label className="check"><input type="checkbox" checked={view.equity} onChange={e => setView({ ...view, equity: e.target.checked })} /> Add equity to gross</label>
      <span className="muted">Rates {c.fxAsOf}: 1 HKD = {c.valueInCny.HKD} CNY, 1 MOP = {c.valueInCny.MOP} CNY{c.fxManual ? " (entered by you)" : ""}</span>
    </div>
    <div className="compare-scroll"><table className="compare-table">
      <thead><tr><th>Annual figures</th>{ordered.map(o => <th key={o.offerId}><b>{o.company}</b><small>{o.title}</small><small>{REGION_LABELS[o.region]}{o.city ? ` · ${o.city}` : ""}</small></th>)}</tr></thead>
      <tbody>
        <tr className="score-row"><td>Composite score (0–100)</td>{ordered.map(o => <td key={o.offerId}><strong>{o.composite ?? "Not enough data"}</strong><small>{o.coverage}% of your weights scored</small></td>)}</tr>
        {rows.map(([label, fn]) => <tr key={label}><td>{label}</td>{ordered.map(o => { const v = fn(o); return <td key={o.offerId} className={v == null || Number.isNaN(v) ? "to-confirm" : ""}>{show(Number.isNaN(v) ? null : v, o)}</td>; })}</tr>)}
        <tr><td>Fixed share of cash</td>{ordered.map(o => <td key={o.offerId}>{p(o).fixedShare == null ? "To confirm" : `${Math.round(p(o).fixedShare * 100)}%`}</td>)}</tr>
        <tr><td>Weekly hours</td>{ordered.map(o => <td key={o.offerId}>{o.hours.weeklyHours ?? "To confirm"}</td>)}</tr>
        <tr><td>Effective hourly take-home</td>{ordered.map(o => <td key={o.offerId}>{show(o.hours.effectiveHourly, o)}</td>)}</tr>
        <tr><td>Hourly incl. commute</td>{ordered.map(o => <td key={o.offerId}>{show(o.hours.commuteAdjustedHourly, o)}</td>)}</tr>
        <tr><td>Work permit certainty</td>{ordered.map(o => <td key={o.offerId}><span className={`pill ${o.visaCertainty.toLowerCase()}`}>{o.visaCertainty.toLowerCase()}</span></td>)}</tr>
        {[...FACTORS, "ROLE_FIT", "CONTRACT"].map(f => <tr key={f}><td>{FACTOR_LABELS[f]}{c.weights[f] ? ` · ${c.weights[f]}%` : ""}</td>{ordered.map(o => {
          const s = o.scores.find(x => x.factor === f);
          return <td key={o.offerId} title={s?.basis}>{s?.score == null ? <span className="to-confirm">Not scored</span> : <>{s.score}/10 {s.kind === "SUBJECTIVE" && <em className="muted">yours</em>}</>}<small>{s?.basis}</small></td>;
        })}</tr>)}
        <tr><td>Risks</td>{ordered.map(o => <td key={o.offerId}><ul className="risk-list">{o.risks.map(r => <li key={r.code} className={r.level.toLowerCase()}>{r.message}</li>)}</ul></td>)}</tr>
        <tr><td>To confirm</td>{ordered.map(o => <td key={o.offerId}>{o.missing.length ? <ul className="risk-list">{o.missing.map(m => <li key={m}>{m}</li>)}</ul> : "Nothing missing"}</td>)}</tr>
        <tr><td>Evidence from the offer</td>{ordered.map(o => { const src = offers.find(x => x.id === o.offerId); const ev = (src?.payItems || []).filter(i => i.evidence).map(i => `${i.label || i.kind}: “${i.evidence}”`);
          return <td key={o.offerId}>{ev.length ? <ul className="risk-list">{ev.map(e => <li key={e}>{e}</li>)}</ul> : <span className="muted">No quotes recorded</span>}</td>; })}</tr>
      </tbody>
    </table></div>

    <h3>How each number was calculated</h3>
    {ordered.map(o => <details key={o.offerId} open={open === o.offerId} onToggle={e => e.target.open && setOpen(o.offerId)} className="calc">
      <summary>{o.company} · {view.basis.toLowerCase()} {view.period.replace("_", " ").toLowerCase()} · rules: {o.ruleCodes.join(", ")}</summary>
      <table className="calc-table"><tbody>{p(o).steps.map((s, i) => <tr key={i}><td>{s.label}</td><td className="muted">{s.formula}</td><td>{s.value == null ? "" : money(s.value, o.currency)}</td></tr>)}
        {o.compositeSteps.map((s, i) => <tr key={`c${i}`}><td>{s.label}</td><td className="muted">{s.formula}</td><td>{s.value == null ? "" : s.value.toFixed(2)}</td></tr>)}</tbody></table>
      <ul className="muted">{[...p(o).taxNotes, ...o.hours.assumptions].map((n, i) => <li key={i}>{n}</li>)}</ul>
    </details>)}
    <ul className="muted">{c.notes.map((n, i) => <li key={i}>{n}</li>)}</ul>

    <div className="form-actions no-print">
      <button className="button" type="button" disabled={busy === "advice"} onClick={onAdvice}>{busy === "advice" ? "Thinking…" : "AI: HR questions and negotiation tips"}</button>
      <a className="button secondary" href={offerApi.exportUrl(saved.id)}>Export Excel</a>
      <button className="button secondary" type="button" onClick={() => window.print()}>Save as PDF</button>
      <button className="button ghost" type="button" onClick={onVerify}>Verify by recomputing</button>
    </div>
    {advice && <Advice advice={advice} />}
  </section>;
}

function Advice({ advice }) {
  const kindLabel = { FACT: "Fact", CALCULATION: "Calculation", ESTIMATE: "Estimate", OPINION: "AI judgement" };
  return <section className="advice">
    <h3>AI explanation</h3>
    <p>{advice.summary}</p>
    <p><b>Under your weights: </b>{advice.recommendation}</p>
    {advice.unverifiedNumbers?.length > 0 && <Notice tone="danger">Not in the calculation, check before relying on it: {advice.unverifiedNumbers.join(", ")}</Notice>}
    {advice.statements?.length > 0 && <ul className="statements">{advice.statements.map((s, i) => <li key={i}><span className={`pill ${s.kind.toLowerCase()}`}>{kindLabel[s.kind] || s.kind}</span> {s.text}</li>)}</ul>}
    <div className="advice-grid">{(advice.offers || []).map(o => <article key={o.offerId || o.company} className="signal">
      <b>{o.company}</b>
      {o.gives?.length > 0 && <><small>You gain</small><ul>{o.gives.map((x, i) => <li key={i}>{x}</li>)}</ul></>}
      {o.givesUp?.length > 0 && <><small>You give up</small><ul>{o.givesUp.map((x, i) => <li key={i}>{x}</li>)}</ul></>}
      {o.hrQuestions?.length > 0 && <><small>Ask HR</small><ul>{o.hrQuestions.map((x, i) => <li key={i}>{x}</li>)}</ul></>}
      {o.negotiation?.length > 0 && <><small>Negotiation</small><ul>{o.negotiation.map((x, i) => <li key={i}>{x}</li>)}</ul></>}
      {o.contractRisks?.length > 0 && <><small>Clarify in the contract</small><ul>{o.contractRisks.map((x, i) => <li key={i}>{x}</li>)}</ul></>}
    </article>)}</div>
    {advice.uncertainties?.length > 0 && <><h4>Uncertain until you join</h4><ul>{advice.uncertainties.map((u, i) => <li key={i}>{u}</li>)}</ul></>}
    <p className="disclaimer">{advice.disclaimer}</p>
  </section>;
}
