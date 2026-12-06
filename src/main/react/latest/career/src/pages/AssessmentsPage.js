import { useEffect, useState } from "react";
import { careerApi } from "../api";
import { Field, Notice, PageHeader, regionLabels, typeLabels } from "../ui";

export function FitPage({ query }) {
  const jobId = query.get("job") || "";
  const profile = window.CareerProfileStore.load(localStorage);
  const [job,setJob] = useState(null), [result,setResult]=useState(null), [message,setMessage]=useState("");
  const [form,setForm] = useState({ major:profile.major||"",skills:profile.keySkills||"",experienceSummary:profile.projectHighlight||"",preferredRegion:"",preferredJobType:"",fullJobDescription:"" });
  useEffect(()=>{ if(jobId) careerApi.job(jobId).then(setJob).catch(e=>setMessage(e.message)); },[jobId]);
  const submit = async e => { e.preventDefault();setMessage("Building an explainable assessment…");setResult(null);try{setResult(await careerApi.fit(jobId,{...form,skills:form.skills.split(/[，,、;；\n]/).map(v=>v.trim()).filter(Boolean)}));setMessage("");}catch(error){setMessage(error.message);} };
  const importCampusExperience = () => {
    const drafts = campusExperienceDrafts(localStorage);
    if (!drafts.length) { setMessage("No campus experiences are saved in this browser yet."); return; }
    setForm(value => ({ ...value, experienceSummary: mergeExperience(value.experienceSummary, drafts) }));
    setMessage(`Imported ${drafts.length} campus experience ${drafts.length === 1 ? "draft" : "drafts"}. Remove anything that is not relevant to this role.`);
  };
  if(!jobId) return <><PageHeader eyebrow="FIT ASSESSMENT" title="Role fit assessment" description="Select an opportunity first."/><Notice tone="danger">Missing opportunity ID.</Notice></>;
  return <>
    <PageHeader eyebrow="FIT ASSESSMENT" title={job ? `${job.companyName} · ${job.positionTitle}` : "Role fit assessment"} description="The rules compare only the facts you provide with the role text. They do not predict your chance of receiving an offer." />
    <div className="split-layout"><form className="panel form-grid" onSubmit={submit}>
      <Field label="Major"><input required value={form.major} onChange={e=>setForm({...form,major:e.target.value})}/></Field>
      <Field label="Skills" hint="Separate skills with commas, semicolons, or line breaks"><textarea value={form.skills} onChange={e=>setForm({...form,skills:e.target.value})}/></Field>
      <Field label="Preferred region"><select value={form.preferredRegion} onChange={e=>setForm({...form,preferredRegion:e.target.value})}><option value="">No preference</option>{Object.entries(regionLabels).map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></Field>
      <Field label="Preferred job type"><select value={form.preferredJobType} onChange={e=>setForm({...form,preferredJobType:e.target.value})}><option value="">No preference</option>{Object.entries(typeLabels).map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></Field>
      <Field label="Experience summary" wide><textarea rows="5" value={form.experienceSummary} onChange={e=>setForm({...form,experienceSummary:e.target.value})} placeholder="Include only real projects, internships, coursework, or campus experience"/><button className="text-link import-experience" type="button" onClick={importCampusExperience}>Import saved campus experience</button></Field>
      <Field label="Full official job description (optional)" wide><textarea rows="7" value={form.fullJobDescription} onChange={e=>setForm({...form,fullJobDescription:e.target.value})}/></Field>
      <button className="button field-wide" type="submit">Assess fit</button><Notice>{message}</Notice>
    </form><section className="panel result-panel">{result ? <FitResult result={result}/> : <div className="result-placeholder"><span>Checklist, not a hiring score</span><h2>Ready when you are</h2><p>The assessment will show evidence, points to verify, and practical next steps.</p></div>}</section></div>
  </>;
}

function FitResult({result}) {
  const overall = fitLabel(result.fitLevel);
  return <><div className={`fit-outcome ${overall.tone}`}><span>Overall assessment</span><strong>{overall.label}</strong></div><h2>{result.summary}</h2><p className="muted">Information quality: {formatLabel(result.informationQuality)}</p>
    <div className="criteria fit-checklist">{result.criteria?.map((item,index)=>{const status=criterionLabel(item);return <article key={item.name}><div><span className={`fit-status ${status.tone}`}>{status.label}</span><b>{item.name}</b><p>{item.explanation}</p></div><small><b>Next step:</b> {result.nextActions?.[index] || "Review the official role requirements and record one piece of evidence."}</small></article>;})}</div>
    <ResultList title="Matching evidence" items={result.matchedEvidence}/><ResultList title="Points to verify" items={result.itemsToVerify}/><ResultList title="Next steps" items={result.nextActions}/><p className="disclaimer">{result.disclaimer}</p></>;
}

function fitLabel(level) {
  if (level === "STRONG_MATCH") return { label: "Strong match", tone: "strong" };
  if (level === "POSSIBLE_MATCH") return { label: "Possible match", tone: "possible" };
  return { label: "Worth a closer look", tone: "review" };
}

function criterionLabel(item) {
  const ratio = item.maxScore > 0 ? item.score / item.maxScore : 0;
  if (ratio >= 0.75) return { label: "Strong match", tone: "strong" };
  if (ratio >= 0.4) return { label: "Possible match", tone: "possible" };
  return { label: "Worth a closer look", tone: "review" };
}

function formatLabel(value) { return value ? value.toLowerCase().replaceAll("_", " ") : "unknown"; }

function campusExperienceDrafts(storage) {
  try {
    const payload = JSON.parse(storage.getItem("amilingo.club.experiences.v1") || "{}");
    return (Array.isArray(payload.items) ? payload.items : []).slice(0, 8).map(item => {
      const heading = [item.groupName, item.activityName].filter(Boolean).join(" · ");
      if (!heading) return "";
      const details = [["Role",item.role],["Actions",item.actions],["Outcome",item.outcome],["Skills",item.skills]]
        .filter(([,value])=>typeof value === "string" && value.trim()).map(([label,value])=>`${label}: ${value.trim()}`);
      return `${heading}${details.length ? ` — ${details.join("; ")}` : ""}`.slice(0,1000);
    }).filter(Boolean);
  } catch (_error) { return []; }
}

function mergeExperience(current, drafts) {
  const existing = (current || "").trim();
  return [existing, ...drafts.filter(item => !existing.includes(item))].filter(Boolean).join("\n").slice(0, 2000);
}

function ResultList({title,items}) { return items?.length ? <section className="result-list"><h3>{title}</h3><ul>{items.map((item,i)=><li key={i}>{item}</li>)}</ul></section>:null; }

