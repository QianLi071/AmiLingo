import { useEffect, useState } from "react";
import { careerApi } from "../api";
import { Field, Notice, PageHeader, regionLabels } from "../ui";

const CONSENT_KEY = "amilingo.career.interview-check-consent.v1";
const empty = {
  companyName: "", targetJobId: "", region: "",
  headcount: "", address: "", residentialAddress: "", logoBlackAndWhite: "", hasCompanyDescription: "",
  registeredCapitalCny: "", paidInCapitalCny: "", insuredEmployees: "", foundedDate: "", lawsuitCount: "",
  businessAbnormality: "", frequentOwnershipChanges: "",
  jobTitle: "", salary: "", jobDescription: "",
  companyPhotos: "", hrReviews: "", hrMessages: "", onlineReviews: "", otherNotes: ""
};
const booleanFields = ["residentialAddress", "logoBlackAndWhite", "hasCompanyDescription", "businessAbnormality", "frequentOwnershipChanges"];
const numberFields = ["headcount", "registeredCapitalCny", "paidInCapitalCny", "insuredEmployees", "lawsuitCount"];

const verdictStyle = {
  RISK_DETECTED: { tone: "high", label: "Risk detected" },
  NO_RISK_FOUND: { tone: "low", label: "No risk found" }
};
const MAX_IMAGES = 6;
const MAX_EDGE = 1600;

/** Shrink large screenshots before upload so they stay well under the size limit. */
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

const lookups = [
  ["Tianyancha", name => `https://www.tianyancha.com/search?key=${encodeURIComponent(name)}`],
  ["Qichacha", name => `https://www.qcc.com/web/search?key=${encodeURIComponent(name)}`],
  ["Xiaohongshu", name => `https://www.xiaohongshu.com/search_result?keyword=${encodeURIComponent(`${name} 靠谱吗`)}`],
  ["Zhihu", name => `https://www.zhihu.com/search?type=content&q=${encodeURIComponent(`${name} 靠谱吗`)}`],
  ["Weibo", name => `https://s.weibo.com/weibo?q=${encodeURIComponent(name)}`]
];

export default function InterviewCheckPage({ query }) {
  const [form, setForm] = useState(() => ({ ...empty, companyName: query.get("company") || "", targetJobId: query.get("job") || "" }));
  const [consent, setConsent] = useState(() => localStorage.getItem(CONSENT_KEY) === "yes");
  const [result, setResult] = useState(null);
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(false);
  const [images, setImages] = useState([]);
  const [reading, setReading] = useState(false);
  const [readResult, setReadResult] = useState(null);
  const [filled, setFilled] = useState(() => new Set());

  const addImages = async fileList => {
    const files = [...fileList].slice(0, MAX_IMAGES - images.length);
    if (!files.length) { setMessage(`You can add up to ${MAX_IMAGES} screenshots.`); return; }
    try {
      const urls = await Promise.all(files.map(toDataUrl));
      setImages(list => [...list, ...urls.map((url, i) => ({ url, name: files[i].name }))].slice(0, MAX_IMAGES));
      setMessage("");
    } catch (error) { setMessage(error.message); }
  };

  const readImages = async () => {
    if (!images.length) return;
    if (!consent) { setMessage("Please confirm below that the information will be sent to an AI service."); return; }
    localStorage.setItem(CONSENT_KEY, "yes");
    setReading(true); setReadResult(null); setMessage("Reading your screenshots. This usually takes 10–30 seconds…");
    try {
      const data = await careerApi.extractScreening(images.map(i => i.url));
      const changed = new Set();
      setForm(value => {
        const next = { ...value };
        Object.keys(empty).forEach(key => {
          const v = data[key];
          if (v === null || v === undefined || v === "") return;
          const asText = typeof v === "boolean" ? String(v) : String(v);
          if (!String(value[key]).trim()) { next[key] = asText; changed.add(key); }
          else if (["jobDescription", "hrMessages", "onlineReviews", "hrReviews", "companyPhotos", "otherNotes"].includes(key) && !value[key].includes(asText)) {
            next[key] = `${value[key]}\n${asText}`; changed.add(key);
          }
        });
        return next;
      });
      setFilled(changed);
      setReadResult({ count: changed.size, notes: data.images || [] });
      setMessage(changed.size ? "" : "The screenshots did not add anything new. Type any missing details below.");
    } catch (error) {
      setMessage(`${error.message}`);
    } finally { setReading(false); }
  };

  useEffect(() => {
    const id = query.get("job");
    if (!id) return;
    careerApi.job(id).then(job => setForm(value => ({
      ...value, companyName: value.companyName || job.companyName, jobTitle: value.jobTitle || job.positionTitle, region: value.region || job.region
    }))).catch(() => {});
  }, [query]);

  const update = event => setForm(value => ({ ...value, [event.target.name]: event.target.value }));
  const open = url => window.open(url, "_blank", "noopener,noreferrer");

  const body = () => Object.fromEntries(Object.entries(form).map(([key, value]) => {
    const v = String(value).trim();
    if (!v) return [key, null];
    if (booleanFields.includes(key)) return [key, v === "true"];
    if (numberFields.includes(key)) return [key, Number(v)];
    return [key, v];
  }));

  const submit = async event => {
    event.preventDefault();
    if (!consent) { setMessage("Please confirm that the information will be sent to an AI service."); return; }
    if (Object.values(body()).every(v => v === null)) { setMessage("Upload a screenshot or enter at least one detail to check."); return; }
    localStorage.setItem(CONSENT_KEY, "yes");
    setLoading(true); setResult(null); setMessage("Screening the company and job. This usually takes 10–40 seconds…");
    try {
      setResult(await careerApi.screenInterview(body()));
      setMessage("");
    } catch (error) {
      setMessage(error.message);
    } finally {
      setLoading(false);
    }
  };

  const name = form.companyName.trim();
  return <>
    <PageHeader eyebrow="INTERVIEW CHECK" title="Is this interview worth your time?"
      description="Upload screenshots of the job posting, company page, Tianyancha or Qichacha record, or your chat with HR. AI reads them and checks them against our rules. Fill in only what you know: one conflict with our rules is enough to flag a risk." />
    <div className="privacy-banner">Screenshots and answers are sent to an AI service for analysis and are not stored on the server. Phone numbers and email addresses in typed messages are masked first; screenshots are sent as they are, so crop out anything private.</div>
    <div className="split-layout">
      <form className="panel form-grid" onSubmit={submit}>
        <section className="field-wide shot-drop"
          onDragOver={e => e.preventDefault()} onDrop={e => { e.preventDefault(); addImages(e.dataTransfer.files); }}
          onPaste={e => { const files = [...e.clipboardData.items].filter(i => i.kind === "file").map(i => i.getAsFile()); if (files.length) addImages(files); }}
          tabIndex={0}>
          <h3>1. Screenshots (recommended)</h3>
          <p className="muted">Drag and drop, paste with Ctrl + V, or choose files. Up to {MAX_IMAGES} images.</p>
          <div className="shot-list">
            {images.map((img, i) => <figure key={i} className="shot"><img src={img.url} alt={img.name} />
              <button type="button" aria-label="Remove screenshot" onClick={() => setImages(list => list.filter((_, j) => j !== i))}>×</button></figure>)}
            {images.length < MAX_IMAGES && <label className="shot shot-add">+<input type="file" accept="image/png,image/jpeg,image/webp,image/gif" multiple hidden onChange={e => { addImages(e.target.files); e.target.value = ""; }} /></label>}
          </div>
          <button type="button" className="button secondary" disabled={!images.length || reading} onClick={readImages}>{reading ? "Reading…" : "Read screenshots and fill the form"}</button>
          {readResult && <div className="muted shot-notes">
            <p>{readResult.count ? `Filled ${readResult.count} field(s) below, marked "from screenshot". Check them before running the check.` : "Nothing new was filled."}</p>
            {readResult.notes.filter(n => n.readable === false || n.note).map(n => <p key={n.index}>Screenshot {n.index}{n.kind ? ` (${n.kind})` : ""}: {n.readable === false ? "could not be read. " : ""}{n.note}</p>)}
          </div>}
        </section>

        <h3 className="field-wide">2. Details (fill in only what you know)</h3>
        <F filled={filled} name="companyName" label="Company name" wide><input name="companyName" maxLength={128} value={form.companyName} onChange={update} /></F>
        <F filled={filled} name="region" label="Region"><select name="region" value={form.region} onChange={update}><option value="">Not sure</option>{Object.entries(regionLabels).map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></F>
        <F filled={filled} name="jobTitle" label="Job title"><input name="jobTitle" maxLength={128} value={form.jobTitle} onChange={update} /></F>
        <div className="field-wide tool-links">
          <span className="muted">Look up the company (opens in a new tab):</span>
          {lookups.map(([label, url]) => <button type="button" key={label} disabled={!name} onClick={() => open(url(name))}>{label} ↗</button>)}
          <button type="button" disabled={!form.address.trim()} onClick={() => open(`https://www.amap.com/search?query=${encodeURIComponent(form.address.trim())}`)}>Map ↗</button>
        </div>

        <h3 className="field-wide">Company profile</h3>
        <F filled={filled} name="headcount" label="Headcount"><input name="headcount" type="number" min="0" value={form.headcount} onChange={update} /></F>
        <F filled={filled} name="address" label="Address"><input name="address" maxLength={300} value={form.address} onChange={update} /></F>
        <Tri filled={filled} form={form} onChange={update} name="residentialAddress" label="Office is in a residential building" />
        <Tri filled={filled} form={form} onChange={update} name="logoBlackAndWhite" label="Logo is plain black and white" />
        <Tri filled={filled} form={form} onChange={update} name="hasCompanyDescription" label="Profile has a company description" />
        <F filled={filled} name="companyPhotos" label="Company photos" wide hint="Describe what the photos show, e.g. cash, snacks, team outings with a banner"><textarea name="companyPhotos" rows="2" maxLength={2000} value={form.companyPhotos} onChange={update} /></F>

        <h3 className="field-wide">Registry and social insurance (Tianyancha / Qichacha)</h3>
        <F filled={filled} name="registeredCapitalCny" label="Registered capital (CNY)"><input name="registeredCapitalCny" type="number" min="0" value={form.registeredCapitalCny} onChange={update} /></F>
        <F filled={filled} name="paidInCapitalCny" label="Paid-in capital (CNY)"><input name="paidInCapitalCny" type="number" min="0" value={form.paidInCapitalCny} onChange={update} /></F>
        <F filled={filled} name="insuredEmployees" label="Insured employees"><input name="insuredEmployees" type="number" min="0" value={form.insuredEmployees} onChange={update} /></F>
        <F filled={filled} name="foundedDate" label="Founded"><input name="foundedDate" type="date" value={form.foundedDate} onChange={update} /></F>
        <F filled={filled} name="lawsuitCount" label="Lawsuits on record"><input name="lawsuitCount" type="number" min="0" value={form.lawsuitCount} onChange={update} /></F>
        <Tri filled={filled} form={form} onChange={update} name="businessAbnormality" label="Business abnormality or penalty" />
        <Tri filled={filled} form={form} onChange={update} name="frequentOwnershipChanges" label="Frequent changes of legal rep or shareholders" />

        <h3 className="field-wide">Job posting</h3>
        <F filled={filled} name="salary" label="Salary"><input name="salary" maxLength={64} value={form.salary} onChange={update} placeholder="e.g. 15K–30K" /></F>
        <F filled={filled} name="jobDescription" label="Job description" wide><textarea name="jobDescription" rows="5" maxLength={10000} value={form.jobDescription} onChange={update} /></F>

        <h3 className="field-wide">Reviews and communication</h3>
        <F filled={filled} name="hrReviews" label="HR reviews on the job platform" wide><textarea name="hrReviews" rows="2" maxLength={3000} value={form.hrReviews} onChange={update} /></F>
        <F filled={filled} name="hrMessages" label="Messages with HR" wide><textarea name="hrMessages" rows="4" maxLength={6000} value={form.hrMessages} onChange={update} /></F>
        <F filled={filled} name="onlineReviews" label="Online reviews (Xiaohongshu, Weibo, Zhihu)" wide><textarea name="onlineReviews" rows="3" maxLength={6000} value={form.onlineReviews} onChange={update} /></F>
        <F filled={filled} name="otherNotes" label="Other notes" wide><textarea name="otherNotes" rows="2" maxLength={3000} value={form.otherNotes} onChange={update} /></F>

        <label className="field-wide"><input type="checkbox" checked={consent} onChange={e => setConsent(e.target.checked)} /> I understand this information will be sent to an AI service</label>
        <button className="button field-wide" type="submit" disabled={loading}>{loading ? "Screening…" : "Run interview check"}</button>
        <Notice tone={message && !loading && !result ? "danger" : "info"}>{message}</Notice>
      </form>
      <section className="panel result-panel sticky">
        {result ? <ScreeningResult result={result} /> : <div className="result-placeholder"><span>Risk detected · No risk found</span><h2>Your result will appear here</h2><p>If anything you provide breaks one of our rules, the check flags a risk and shows the evidence, questions to ask HR and what to check next.</p></div>}
      </section>
    </div>
  </>;
}

/** Field wrapper that marks values filled in from screenshots. */
function F({ filled, name, label, children, ...rest }) {
  return <Field label={<>{label}{filled.has(name) && <span className="shot-tag">from screenshot</span>}</>} {...rest}>{children}</Field>;
}

function Tri({ filled, form, onChange, name, label }) {
  return <F filled={filled} name={name} label={label}><select name={name} value={form[name]} onChange={onChange}><option value="">Not sure</option><option value="true">Yes</option><option value="false">No</option></select></F>;
}

function ScreeningResult({ result }) {
  const style = verdictStyle[result.verdict] || verdictStyle.NO_RISK_FOUND;
  return <>
    <div className={`risk-level ${style.tone}`}><strong>{style.label}</strong><span>{result.companyName}</span></div>
    <h2>{result.headline}</h2>
    <p>{result.summary}</p>
    {result.signals?.length > 0 && <section className="result-list"><h3>Warning signs</h3>
      {result.signals.map(s => <article className="signal" key={s.id}>
        <b>{s.id} · {s.severity === "DEALBREAKER" ? "Dealbreaker" : s.severity === "MAJOR" ? "Major" : "Watch"} · {s.category}</b>
        <p>{s.evidence}</p>
        {s.explanation && <p className="muted">{s.explanation}</p>}
      </article>)}
    </section>}
    <List title="Still to check" items={result.unknowns} />
    <List title="Questions to ask HR" items={result.hrQuestions} />
    <List title="If you still decide to go" items={result.safetyTips} />
    <p className="disclaimer">{result.disclaimer}</p>
  </>;
}

function List({ title, items }) {
  return items?.length ? <section className="result-list"><h3>{title}</h3><ul>{items.map((item, i) => <li key={i}>{item}</li>)}</ul></section> : null;
}
