import { useCallback, useEffect, useState } from "react";
import { careerApi } from "../../api";
import { Empty, Notice, PageHeader } from "../../ui";
import CompareView from "./CompareView";
import OfferEditor, { emptyOffer } from "./OfferEditor";
import { REGION_LABELS, money, offerApi } from "./offerApi";

const TABS = [["offers", "Offers"], ["import", "Add from a file"], ["compare", "Compare"], ["reports", "Saved reports"], ["rules", "Rules and sources"]];

export default function OfferComparePage({ query }) {
  const [tab, setTab] = useState(query.get("tab") || "offers");
  const [offers, setOffers] = useState([]);
  const [selected, setSelected] = useState([]);
  const [editing, setEditing] = useState(null);
  const [message, setMessage] = useState("");
  const [report, setReport] = useState(null);

  const load = useCallback(() => offerApi.offers().then(list => { setOffers(list); return list; }).catch(e => setMessage(e.message)), []);
  useEffect(() => { load(); }, [load]);

  const toggle = id => setSelected(s => s.includes(id) ? s.filter(x => x !== id) : s.length >= 5 ? s : [...s, id]);
  const save = async offer => {
    const savedOffer = editing.id ? await offerApi.update(editing.id, offer) : await offerApi.create(offer);
    setEditing(null); await load(); setMessage(`Saved ${savedOffer.company}.`);
  };
  const remove = async o => {
    if (!window.confirm(`Delete the offer from ${o.company}?`)) return;
    await offerApi.remove(o.id); setSelected(s => s.filter(x => x !== o.id)); load();
  };
  const samples = async () => {
    try { const list = await offerApi.samples(); await load(); setSelected(list.map(o => o.id)); setMessage("Loaded 3 fictional sample offers (Shanghai, Hong Kong, Macao)."); } catch (e) { setMessage(e.message); }
  };

  return <>
    <PageHeader eyebrow="OFFER COMPARE" title="Compare offers across Mainland China, Hong Kong and Macao"
      description="One engine with Mainland, Hong Kong and Macao rules: tax, social insurance, MPF, hours, living costs and work permits, all calculated by code with the rule versions shown. AI only reads documents and explains the results." />
    <nav className="tabs">{TABS.map(([k, l]) => <button key={k} type="button" className={tab === k ? "active" : ""} onClick={() => { setTab(k); setReport(null); }}>{l}</button>)}</nav>
    <Notice tone={/fail|error|invalid/i.test(message) ? "danger" : "info"}>{message}</Notice>

    {tab === "offers" && (editing ? <OfferEditor initial={editing} onSave={save} onCancel={() => setEditing(null)} />
      : <OfferList offers={offers} selected={selected} onToggle={toggle} onEdit={setEditing} onDelete={remove} onSamples={samples}
          onNew={region => setEditing(emptyOffer(region))} onCompare={() => setTab("compare")}
          onImported={async o => { await load(); setEditing(o); }} onReload={load} setMessage={setMessage} />)}
    {tab === "import" && <ImportView onSaved={async o => { await load(); setSelected(s => s.length < 5 ? [...s, o.id] : s); setTab("offers"); setMessage(`Saved ${o.company} from the AI extraction.`); }} />}
    {tab === "compare" && (selected.length >= 2
      ? <CompareView offers={offers} selectedIds={selected} />
      : <Empty title="Choose 2 to 5 offers">Tick offers on the Offers tab, or load the sample offers.</Empty>)}
    {tab === "reports" && (report ? <><button className="button ghost small" type="button" onClick={() => setReport(null)}>← All reports</button><CompareView offers={offers} selectedIds={[]} initialComparison={report} /></>
      : <Reports onOpen={setReport} />)}
    {tab === "rules" && <RulesView />}
  </>;
}

export function convertLegacyOffer(legacy) {
  const combined = `${legacy.companyName || ""} ${legacy.positionTitle || ""} ${legacy.notes || ""}`;
  let region = "MAINLAND_CHINA";
  if (/\b(macao|macau|mop)\b/i.test(combined)) region = "MACAO";
  else if (/\b(hong\s*kong|hkd)\b/i.test(combined)) region = "HONG_KONG";

  const ratings = {};
  if (legacy.scores?.growth) ratings.GROWTH = legacy.scores.growth;
  if (legacy.scores?.roleFit) ratings.ROLE_FIT = legacy.scores.roleFit;

  const extra = [];
  if (legacy.deadline) extra.push(`Decision deadline: ${legacy.deadline}`);
  const unmapped = [
    ["compensation", "Compensation"],
    ["location", "Location & commute"],
    ["workLife", "Work-life balance"],
    ["stability", "Stability"]
  ].filter(([k]) => legacy.scores?.[k]).map(([k, l]) => `${l} ${legacy.scores[k]}/5`);
  if (unmapped.length) extra.push(`Previous Offer Scorecard ratings: ${unmapped.join(", ")}`);

  const notes = [legacy.notes, extra.join(". "), "Imported from the old Offer Scorecard. Confirm region, currency, pay items and terms."]
    .filter(Boolean).join("\n").slice(0, 3000);

  return {
    ...emptyOffer(region),
    company: legacy.companyName,
    title: legacy.positionTitle,
    contractType: "UNKNOWN",
    source: "LOCAL",
    sourceRef: `legacy:${legacy.id}`.slice(0, 200),
    verificationStatus: "UNVERIFIED",
    ratings,
    payItems: [],
    notes
  };
}

function OfferList({ offers, selected, onToggle, onEdit, onDelete, onSamples, onNew, onCompare, onImported, onReload, setMessage }) {
  const [jobs, setJobs] = useState([]);
  const [jobId, setJobId] = useState("");
  const [importingLegacy, setImportingLegacy] = useState(false);
  useEffect(() => { careerApi.jobs().then(setJobs).catch(() => {}); }, []);

  const legacyOffers = window.CareerOfferStore ? window.CareerOfferStore.load(localStorage).offers : [];
  const pendingLegacy = legacyOffers.filter(item => !offers.some(o => o.source === "LOCAL" && o.sourceRef === `legacy:${item.id}`));

  const importJob = async () => {
    try { const o = await offerApi.fromJob(jobId); setJobId(""); setMessage(`Created a draft for ${o.company}. Add the pay and terms from your written offer.`); onImported(o); } catch (e) { setMessage(e.message); }
  };
  const importLegacy = async () => {
    if (!legacyOffers.length) {
      setMessage("No local offers are saved in the old Offer Scorecard on this browser.");
      return;
    }
    if (!pendingLegacy.length) {
      setMessage("All local offers from the old Offer Scorecard have already been imported.");
      return;
    }
    setImportingLegacy(true);
    try {
      const created = [];
      for (const item of pendingLegacy) {
        created.push(await offerApi.create(convertLegacyOffer(item)));
      }
      if (created.length === 1) {
        setMessage(`Imported ${created[0].company} from the old Offer Scorecard. Confirm region, currency and pay details.`);
        onImported(created[0]);
      } else {
        await onReload();
        setMessage(`Imported ${created.length} local offers from the old Offer Scorecard. Open each offer to confirm region, currency and pay details.`);
      }
    } catch (e) {
      setMessage(e.message);
    } finally {
      setImportingLegacy(false);
    }
  };
  return <section className="panel">
    <div className="form-actions">
      <button className="button" type="button" onClick={() => onNew("MAINLAND_CHINA")}>+ Mainland offer</button>
      <button className="button" type="button" onClick={() => onNew("HONG_KONG")}>+ Hong Kong offer</button>
      <button className="button" type="button" onClick={() => onNew("MACAO")}>+ Macao offer</button>
      <select aria-label="Import from job library" value={jobId} onChange={e => setJobId(e.target.value)}><option value="">Start from a job in Opportunities…</option>
        {jobs.map(j => <option key={j.id} value={j.id}>{j.companyName} · {j.positionTitle}</option>)}</select>
      <button className="button secondary small" type="button" disabled={!jobId} onClick={importJob}>Import</button>
      <button className="button secondary small" type="button" disabled={importingLegacy} onClick={importLegacy}>
        {importingLegacy ? "Importing…" : pendingLegacy.length ? `Import old local offers (${pendingLegacy.length})` : "Import old local offers"}
      </button>
      <button className="button ghost small" type="button" onClick={onSamples}>Load sample offers</button>
    </div>
    {!offers.length ? <Empty title="No offers yet">Add an offer by hand, from a document, from the job library, or load the samples.</Empty>
      : <div className="offer-list">{offers.map(o => {
        const base = o.payItems.find(p => p.kind === "BASE");
        return <article key={o.id} className={`offer-row ${selected.includes(o.id) ? "selected" : ""}`}>
          <label className="check"><input type="checkbox" checked={selected.includes(o.id)} onChange={() => onToggle(o.id)} aria-label={`Select ${o.company}`} /></label>
          <div><b>{o.company}</b><span>{o.title}</span><small className="muted">{REGION_LABELS[o.region]}{o.city ? ` · ${o.city}` : ""} · {o.source === "AI" ? "from AI extraction" : o.source === "SAMPLE" ? "sample" : o.source === "JOB" ? "from job library" : o.source === "LOCAL" ? "from Offer Scorecard" : "entered by you"} · {o.verificationStatus === "VERIFIED" ? "checked" : "not yet checked"}</small></div>
          <div className="muted">{base ? `${money(base.guaranteedAmount ?? base.targetAmount, o.currency)} ${base.unit === "HOURLY" ? "/ hour" : base.unit === "ANNUAL" ? "/ year" : `/ month${base.monthsPerYear && base.monthsPerYear !== 12 ? ` × ${base.monthsPerYear}` : ""}`}` : "Base pay to confirm"}</div>
          <div>{o.missingFields?.length ? <span className="pill low" title={o.missingFields.join(", ")}>{o.missingFields.length} to confirm</span> : <span className="pill high">complete</span>}</div>
          <div className="row-actions"><button type="button" className="button ghost small" onClick={() => onEdit(o)}>Edit</button><button type="button" className="icon-button" aria-label="Delete offer" onClick={() => onDelete(o)}>×</button></div>
        </article>;
      })}</div>}
    <div className="form-actions"><span className="muted">{selected.length} selected (2 to 5)</span><button className="button" type="button" disabled={selected.length < 2} onClick={onCompare}>Compare selected</button></div>
  </section>;
}

function ImportView({ onSaved }) {
  const [text, setText] = useState("");
  const [file, setFile] = useState(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [result, setResult] = useState(null);
  const pick = f => {
    if (!f) return;
    if (f.size > 10 * 1024 * 1024) { setMessage("The file must be smaller than 10 MB."); return; }
    const reader = new FileReader();
    reader.onload = () => setFile({ name: f.name, dataUrl: reader.result });
    reader.readAsDataURL(f);
  };
  const run = async () => {
    setBusy(true); setResult(null); setMessage("Reading the offer. Documents can take up to a minute…");
    try {
      setResult(await offerApi.extract(file ? { fileName: file.name, fileDataUrl: file.dataUrl } : { text }));
      setMessage("");
    } catch (e) { setMessage(e.message); } finally { setBusy(false); }
  };
  if (result) {
    const d = result.draft;
    return <>
      <section className="panel">
        <h3>Review what the AI read</h3>
        <p className="muted">Fields marked AI came from {result.fileName}. Overall confidence {result.overallConfidence == null ? "not given" : `${Math.round(result.overallConfidence * 100)}%`}. Nothing is saved until you check it and press Save.</p>
        {d.missing?.length > 0 && <><b>Not stated in the document</b><ul>{d.missing.map((m, i) => <li key={i}>{m}</li>)}</ul></>}
        {d.contractRisks?.length > 0 && <><b>Clauses to question</b><ul className="risk-list">{d.contractRisks.map((m, i) => <li key={i} className="medium">{m}</li>)}</ul></>}
      </section>
      <OfferEditor initial={{ ...d.offer, payItems: d.offer.payItems?.length ? d.offer.payItems : emptyOffer(d.offer.region || undefined).payItems }}
        confidence={d.confidence} hint="Check every amount against the written offer." saveLabel="Save reviewed offer"
        onSave={async reviewed => onSaved(await offerApi.applyExtraction(result.id, reviewed))} onCancel={() => setResult(null)} />
    </>;
  }
  return <section className="panel form-grid">
    <p className="field-wide muted">Paste the offer letter or HR message, or upload a PDF, Word document or screenshot. The AI only extracts fields; you review and correct them before anything is saved. Remove ID numbers and bank details first.</p>
    <label className="field field-wide"><span>Paste offer text</span><textarea rows="8" maxLength={30000} value={text} disabled={!!file} onChange={e => setText(e.target.value)} /></label>
    <label className="field field-wide"><span>Or upload a file (PDF, DOC, DOCX, PNG, JPEG, WebP)</span>
      <input type="file" accept=".pdf,.doc,.docx,image/png,image/jpeg,image/webp,image/gif" onChange={e => pick(e.target.files[0])} /></label>
    {file && <p className="field-wide">Selected: {file.name} <button type="button" className="text-link" onClick={() => setFile(null)}>remove</button></p>}
    <button className="button field-wide" type="button" disabled={busy || (!file && !text.trim())} onClick={run}>{busy ? "Reading…" : "Extract offer details"}</button>
    <Notice tone={message && !busy ? "danger" : "info"}>{message}</Notice>
  </section>;
}

function Reports({ onOpen }) {
  const [list, setList] = useState(null);
  const [error, setError] = useState("");
  useEffect(() => { offerApi.comparisons().then(setList).catch(e => setError(e.message)); }, []);
  if (error) return <Notice tone="danger">{error}</Notice>;
  if (!list) return <p className="muted">Loading…</p>;
  if (!list.length) return <Empty title="No saved reports">Every comparison you run is saved here with its exchange rates and rule versions.</Empty>;
  return <section className="panel"><ul className="browser-list">{list.map(r => <li key={r.id}>
    <button type="button" onClick={() => onOpen(r)}><b>{r.title}</b><span>{new Date(r.createdAt).toLocaleString("en-GB")} · rates {r.result.fxAsOf} · {r.result.ruleCodes.length} rule versions</span></button>
  </li>)}</ul></section>;
}

function RulesView() {
  const [rules, setRules] = useState([]);
  const [error, setError] = useState("");
  useEffect(() => { offerApi.rules().then(setRules).catch(e => setError(e.message)); }, []);
  return <section className="panel">
    <p className="muted">Taxes and contributions are calculated by code from these versioned rules. A saved report always keeps the versions it used. Values listed under "to verify" were not confirmed in an official source and should be checked.</p>
    <Notice tone="danger">{error}</Notice>
    {rules.map(r => <details key={r.code} className="calc">
      <summary><b>{r.name}</b> · {REGION_LABELS[r.region]}{r.city ? ` · ${r.city}` : ""} · effective {r.effectiveFrom}{r.effectiveTo ? ` to ${r.effectiveTo}` : " (until replaced)"} · <code>{r.code}</code>
        {r.toVerify.length > 0 && <span className="pill low">to verify: {r.toVerify.join(", ")}</span>}</summary>
      <pre className="rule-params">{JSON.stringify(r.params, null, 2)}</pre>
      <ul>{r.sources.map((s, i) => <li key={i}><a href={s.url} target="_blank" rel="noreferrer">{s.title}</a> · {s.publisher}{s.published ? ` · ${s.published}` : ""}</li>)}</ul>
    </details>)}
    <h3>Known limits</h3>
    <ul className="muted">
      <li>Mainland: only Shanghai and Beijing 2026 rules are built in; other cities need their base limits entered. Employer rates are indicative. Social insurance base is assumed to equal monthly base salary unless you enter one.</li>
      <li>Hong Kong: one year of salaries tax is shown; provisional tax timing, housing benefit rental value and non-basic allowances you do not enter are not modelled. A 2026/27 one-off reduction has not been announced.</li>
      <li>Macao: professional tax uses the 2026 table, 25% standard deduction and 30% reduction; complementary and other taxes are not modelled.</li>
      <li>Equity is shown at the value you enter, spread over vesting; tax at vesting is not estimated. Cross-border tax residence is not assessed.</li>
      <li>All after-tax figures are estimates, not tax, legal or immigration advice.</li>
    </ul>
  </section>;
}
