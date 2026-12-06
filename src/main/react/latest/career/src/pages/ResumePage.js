import { useEffect, useState } from "react";
import { careerApi } from "../api";
import { Field, Notice, PageHeader } from "../ui";
import { campusTitle, formatCampusExperience, loadCampusExperiences, rankCampusExperiences } from "../campusResumeMatcher";

const CONSENT_KEY = "amilingo.career.resume-ai-consent.v1";
const emptyForm = { resumeText: "", targetJobId: "", targetRole: "", channel: "", focus: "", targetJobDescription: "" };

export default function ResumePage({ query }) {
  const [form, setForm] = useState(() => ({ ...emptyForm, targetJobId: query.get("job") || "" }));
  const [jobs, setJobs] = useState([]);
  const [consent, setConsent] = useState(() => localStorage.getItem(CONSENT_KEY) === "yes");
  const [result, setResult] = useState(null);
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(false);
  const [campusMatches, setCampusMatches] = useState([]);
  const [selectedCampus, setSelectedCampus] = useState([]);

  useEffect(() => { careerApi.jobs().then(data => setJobs(data || [])).catch(() => {}); }, []);
  const update = event => setForm(value => ({ ...value, [event.target.name]: event.target.value }));

  const importProfile = () => {
    const p = window.CareerProfileStore.load(localStorage);
    const lines = [
      [p.school, p.major, p.degree, p.graduationMonth].filter(Boolean).join(" · "),
      p.keySkills && `Skills: ${p.keySkills}`,
      p.languageAbility && `Languages: ${p.languageAbility}`,
      p.projectHighlight && `Projects and experience:\n${p.projectHighlight}`,
      p.selfIntroduction && `About me:\n${p.selfIntroduction}`
    ].filter(Boolean);
    if (!lines.length) { setMessage("Your career profile is empty. Fill it in on the Profile page, or paste your resume."); return; }
    setForm(value => ({ ...value, resumeText: lines.join("\n\n") }));
    setMessage("Imported from your local career profile. Please review it before submitting.");
  };

  const matchCampusExperience = () => {
    const experiences = loadCampusExperiences(localStorage);
    if (!experiences.length) { setCampusMatches([]); setSelectedCampus([]); setMessage("No campus experiences are saved in this browser yet."); return; }
    const job = jobs.find(item => String(item.id) === String(form.targetJobId));
    const target = [job?.companyName,job?.positionTitle,job?.industry,job?.description,job?.requirements,form.targetRole,form.focus,form.targetJobDescription].filter(Boolean).join(" ");
    if (!target.trim()) { setMessage("Select a target job, enter a target role, or paste a job description before matching campus experience."); return; }
    const ranked = rankCampusExperiences(experiences,target);
    setCampusMatches(ranked);
    setSelectedCampus(ranked.filter(item => item.matchScore > 0).slice(0,3).map(item => item.id));
    setMessage(`Ranked ${ranked.length} saved campus ${ranked.length === 1 ? "experience" : "experiences"}. Review the evidence before importing it.`);
  };
  const toggleCampus = id => setSelectedCampus(value => value.includes(id) ? value.filter(item => item !== id) : [...value,id]);
  const importCampusExperience = () => {
    const selected = campusMatches.filter(item => selectedCampus.includes(item.id));
    if (!selected.length) { setMessage("Select at least one campus experience to import."); return; }
    setForm(value => {
      const additions = selected.map(formatCampusExperience).filter(text => text && !value.resumeText.includes(text.split("\n")[0]));
      const block = additions.length ? `Campus experience\n\n${additions.join("\n\n")}` : "";
      return { ...value, resumeText: [value.resumeText.trim(),block].filter(Boolean).join("\n\n").slice(0,12000) };
    });
    setMessage("Selected campus experience was added to your resume draft. Review every fact before AI improvement.");
  };

  const submit = async event => {
    event.preventDefault();
    if (!consent) { setMessage("Please confirm that your resume will be sent to an AI service."); return; }
    localStorage.setItem(CONSENT_KEY, "yes");
    setLoading(true); setResult(null); setMessage("Improving your resume with the great-resume rules. This usually takes 20–60 seconds…");
    try {
      const body = Object.fromEntries(Object.entries(form).map(([k, v]) => [k, v.trim() ? v.trim() : null]));
      setResult(await careerApi.improveResume(body));
      setMessage("");
    } catch (error) {
      setMessage(error.message);
    } finally {
      setLoading(false);
    }
  };

  return <>
    <PageHeader eyebrow="AI RESUME" title="Tailor your resume to a target role"
      description="Turn real experience into wording recruiters understand, can ask about, and that your evidence supports. Rules come from the open-source great-resume skill (Hisn00w/ASu-skills, MIT)." />
    <div className="privacy-banner">Your resume is sent to an AI service. Email addresses and phone numbers are replaced with placeholders first, and nothing is stored on the server. Do not paste ID numbers, bank details or other sensitive data.</div>
    <div className="split-layout">
      <form className="panel form-grid" onSubmit={submit}>
        <Field label="Resume or experience" wide hint="Paste your full resume, or just your projects and experience">
          <textarea name="resumeText" rows="12" required maxLength={12000} value={form.resumeText} onChange={update} />
        </Field>
        <div className="field-wide form-actions"><button type="button" className="button secondary small" onClick={importProfile}>Import from profile</button></div>
        <Field label="Target job on AmiLingo (optional)" wide>
          <select name="targetJobId" value={form.targetJobId} onChange={update}>
            <option value="">None</option>
            {jobs.map(job => <option key={job.id} value={job.id}>{job.companyName} · {job.positionTitle}</option>)}
          </select>
        </Field>
        <Field label="Target role (optional)"><input name="targetRole" maxLength={128} value={form.targetRole} onChange={update} placeholder="e.g. Backend Engineering Intern" /></Field>
        <Field label="Application channel (optional)"><input name="channel" maxLength={64} value={form.channel} onChange={update} placeholder="Campus recruiting / company website / LinkedIn" /></Field>
        <Field label="What to highlight (optional)" wide><input name="focus" maxLength={500} value={form.focus} onChange={update} placeholder="e.g. backend engineering, data analysis" /></Field>
        <Field label="Job description (optional)" wide hint="For jobs outside AmiLingo, paste the job description here">
          <textarea name="targetJobDescription" rows="5" maxLength={10000} value={form.targetJobDescription} onChange={update} />
        </Field>
        <section className="field-wide campus-resume-match"><div className="section-title"><div><span className="eyebrow">CAMPUS EXPERIENCE MATCH</span><h2>Find evidence relevant to this role</h2></div><button type="button" className="button secondary small" onClick={matchCampusExperience}>Match saved experiences</button></div>
          {campusMatches.length > 0 && <><div className="campus-match-list">{campusMatches.map(item => <label key={item.id} className={selectedCampus.includes(item.id)?"selected":""}><input type="checkbox" checked={selectedCampus.includes(item.id)} onChange={()=>toggleCampus(item.id)}/><span><b>{campusTitle(item)}</b><small>{item.relevance}{item.matchedKeywords.length ? ` · Matched: ${item.matchedKeywords.join(", ")}` : " · No direct keyword match"}</small>{item.outcome && <em>{item.outcome}</em>}</span></label>)}</div><button type="button" className="button ghost small" onClick={importCampusExperience}>Add selected experience to resume</button></>}
        </section>
        <label className="field-wide"><input type="checkbox" checked={consent} onChange={e => setConsent(e.target.checked)} /> I understand my resume will be sent to an AI service</label>
        <button className="button field-wide" type="submit" disabled={loading}>{loading ? "Improving…" : "Improve my resume"}</button>
        <Notice tone={message && !loading && !result ? "danger" : "info"}>{message}</Notice>
      </form>
      <section className="panel result-panel">
        {result ? <ResumeResult result={result} /> : <div className="result-placeholder"><span>Positioning · Summary · Rewrites · Opener</span><h2>Your results will appear here</h2><p>Every rewrite shows the original wording, the suggested wording, the supporting facts and what still needs confirming.</p></div>}
      </section>
    </div>
  </>;
}

function ResumeResult({ result }) {
  return <>
    {result.positioning?.length > 0 && <section className="result-list"><h3>Role positioning</h3>
      {result.positioning.map((p, i) => <article className="signal" key={i}><b>{p.variant || "Positioning"}</b><p>{p.statement}</p>{p.evidenceNeeded && <p className="muted">Evidence still needed: {p.evidenceNeeded}</p>}</article>)}
    </section>}
    {result.summary && <CopyBlock title="Resume summary" text={result.summary} />}
    {result.rewrites?.length > 0 && <section className="result-list"><h3>Experience rewrites</h3>
      {result.rewrites.map((r, i) => <article className="signal" key={i}>
        {r.original && <p className="muted">Original: {r.original}</p>}
        <p><b>Suggested: </b>{r.suggested}</p>
        {r.unverifiedTerms?.length > 0 && <Notice tone="danger">Please verify: {r.unverifiedTerms.join(", ")} does not appear in your original resume. Use it only if it is true.</Notice>}
        {r.evidence && <p className="muted">Supporting facts: {r.evidence}</p>}
        {r.personalBoundary && <p className="muted">Your part: {r.personalBoundary}</p>}
        {r.riskOrToConfirm && <p className="muted">To confirm: {r.riskOrToConfirm}</p>}
        <CopyButton text={r.suggested} />
      </article>)}
    </section>}
    {result.hrIntroShort && <CopyBlock title="Recruiter opener (short)" text={result.hrIntroShort} />}
    {result.hrIntroFull && <CopyBlock title="Self-introduction" text={result.hrIntroFull} />}
    <List title="Evidence to add" items={result.evidenceGaps} />
    <List title="Likely interview questions" items={result.likelyQuestions} />
    <p className="disclaimer">{result.disclaimer}</p>
  </>;
}

function CopyBlock({ title, text }) {
  return <section className="detail-block"><h3>{title}</h3><p>{text}</p><CopyButton text={text} /></section>;
}

function CopyButton({ text }) {
  const [done, setDone] = useState(false);
  const copy = async () => {
    try { await navigator.clipboard.writeText(text); setDone(true); setTimeout(() => setDone(false), 1500); } catch (_e) { setDone(false); }
  };
  return <button type="button" className="button ghost small" onClick={copy}>{done ? "Copied" : "Copy"}</button>;
}

function List({ title, items }) {
  return items?.length ? <section className="result-list"><h3>{title}</h3><ul>{items.map((item, i) => <li key={i}>{item}</li>)}</ul></section> : null;
}
