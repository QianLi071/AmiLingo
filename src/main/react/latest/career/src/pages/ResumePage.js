import { useEffect, useState } from "react";
import { careerApi } from "../api";
import { Field, Notice, PageHeader } from "../ui";
import { campusTitle, formatCampusExperience, loadCampusExperiences, rankCampusExperiences } from "../campusResumeMatcher";

const CONSENT_KEY = "amilingo.career.resume-ai-consent.v1";
const emptyForm = { resumeText: "", targetJobId: "", targetRole: "", channel: "", focus: "", targetJobDescription: "" };
const MAX_IMAGES = 4;
const MAX_EDGE = 1600;

function toDataUrl(file) {
  return new Promise((resolve, reject) => {
    if (!/^image\/(png|jpeg|webp|gif)$/.test(file.type)) { reject(new Error(`${file.name} is not a PNG, JPEG, WebP or GIF image.`)); return; }
    const reader = new FileReader();
    reader.onerror = () => reject(new Error(`${file.name} could not be read.`));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error(`${file.name} could not be opened.`));
      img.onload = () => {
        const scale = Math.min(1, MAX_EDGE / Math.max(img.width, img.height));
        if (scale === 1 && file.size < 3_000_000) { resolve(reader.result); return; }
        const canvas = document.createElement("canvas");
        canvas.width = Math.round(img.width * scale); canvas.height = Math.round(img.height * scale);
        canvas.getContext("2d").drawImage(img, 0, 0, canvas.width, canvas.height);
        resolve(canvas.toDataURL("image/jpeg", 0.85));
      };
      img.src = reader.result;
    };
    reader.readAsDataURL(file);
  });
}

export default function ResumePage({ query }) {
  const [form, setForm] = useState(() => ({ ...emptyForm, targetJobId: query.get("job") || "" }));
  const [consent, setConsent] = useState(() => localStorage.getItem(CONSENT_KEY) === "yes");
  const [result, setResult] = useState(null);
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(false);
  const [campusMatches, setCampusMatches] = useState([]);
  const [selectedCampus, setSelectedCampus] = useState([]);
  const [images, setImages] = useState([]);
  const [reading, setReading] = useState(false);

  useEffect(() => {
    const id = query.get("job");
    if (!id) return;
    careerApi.job(id).then(job => setForm(value => ({
      ...value,
      targetJobId: id,
      targetRole: value.targetRole || job.positionTitle || "",
      targetJobDescription: value.targetJobDescription || [job.description, job.requirements].filter(Boolean).join("\n\n")
    }))).catch(() => setMessage("That AmiLingo job could not be loaded. Paste its job description below."));
  }, [query]);
  const update = event => setForm(value => ({ ...value, [event.target.name]: event.target.value }));

  const addImages = async fileList => {
    const files = [...fileList].slice(0, MAX_IMAGES - images.length);
    if (!files.length) { setMessage(`You can add up to ${MAX_IMAGES} screenshots.`); return; }
    try {
      const urls = await Promise.all(files.map(toDataUrl));
      setImages(list => [...list, ...urls.map((url, i) => ({ url, name: files[i].name }))].slice(0, MAX_IMAGES));
      setMessage("");
    } catch (error) { setMessage(error.message); }
  };

  const readJobImages = async () => {
    if (!images.length) return;
    if (!consent) { setMessage("Please confirm below that the screenshots may be sent to an AI service."); return; }
    localStorage.setItem(CONSENT_KEY, "yes");
    setReading(true); setMessage("Reading the job screenshots…");
    try {
      const data = await careerApi.extractJobDescription(images.map(image => image.url));
      setForm(value => ({
        ...value,
        targetRole: data.jobTitle || value.targetRole,
        targetJobDescription: data.jobDescription || value.targetJobDescription
      }));
      setMessage("Job details were extracted. Check the text before improving your resume.");
    } catch (error) { setMessage(error.message); }
    finally { setReading(false); }
  };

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
    const target = [form.targetRole,form.focus,form.targetJobDescription].filter(Boolean).join(" ");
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
    if (!form.targetJobDescription.trim()) { setMessage("Paste a job description or read it from screenshots first."); return; }
    if (!consent) { setMessage("Please confirm that your resume will be sent to an AI service."); return; }
    localStorage.setItem(CONSENT_KEY, "yes");
    setLoading(true); setResult(null); setMessage("Matching your resume to the job description. The compact AI analysis is running…");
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
        <section className="field-wide resume-target-intro">
          <span className="eyebrow">STEP 1 · TARGET JOB</span>
          <h2>Paste any job description</h2>
          <p className="muted">The role does not need to come from Opportunities. Paste the full posting, or upload screenshots and let AI read it.</p>
        </section>
        <Field label="Target role"><input name="targetRole" maxLength={128} value={form.targetRole} onChange={update} placeholder="e.g. Backend Engineering Intern" /></Field>
        <Field label="Application channel (optional)"><input name="channel" maxLength={64} value={form.channel} onChange={update} placeholder="Company website / LinkedIn" /></Field>
        <Field label="Job description" wide hint="Required. Include duties, skills and qualifications.">
          <textarea name="targetJobDescription" rows="8" required maxLength={10000} value={form.targetJobDescription} onChange={update} placeholder="Paste the full job description here…" />
        </Field>
        <section className="field-wide shot-drop" onDragOver={e => e.preventDefault()}
          onDrop={e => { e.preventDefault(); addImages(e.dataTransfer.files); }}
          onPaste={e => { const files = [...e.clipboardData.items].filter(i => i.kind === "file").map(i => i.getAsFile()); if (files.length) addImages(files); }} tabIndex={0}>
          <h3>Or read job screenshots</h3>
          <p className="muted">Paste with Ctrl + V, drag images here, or choose up to {MAX_IMAGES} files.</p>
          <div className="shot-list">
            {images.map((image, index) => <figure key={index} className="shot"><img src={image.url} alt={image.name} />
              <button type="button" aria-label="Remove screenshot" onClick={() => setImages(list => list.filter((_, i) => i !== index))}>×</button></figure>)}
            {images.length < MAX_IMAGES && <label className="shot shot-add">+<input type="file" accept="image/png,image/jpeg,image/webp,image/gif" multiple hidden onChange={e => { addImages(e.target.files); e.target.value = ""; }} /></label>}
          </div>
          <button type="button" className="button secondary" disabled={!images.length || reading} onClick={readJobImages}>{reading ? "Reading…" : "Read job description"}</button>
        </section>
        <h3 className="field-wide resume-step-title">Step 2 · Your resume</h3>
        <Field label="Resume or experience" wide hint="Paste your full resume, or just your projects and experience">
          <textarea name="resumeText" rows="12" required maxLength={12000} value={form.resumeText} onChange={update} />
        </Field>
        <div className="field-wide form-actions"><button type="button" className="button secondary small" onClick={importProfile}>Import from profile</button></div>
        <Field label="What to highlight (optional)" wide><input name="focus" maxLength={500} value={form.focus} onChange={update} placeholder="e.g. backend engineering, data analysis" /></Field>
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
