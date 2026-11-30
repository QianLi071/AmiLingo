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
  if(!jobId) return <><PageHeader eyebrow="FIT ASSESSMENT" title="Role fit assessment" description="Select an opportunity first."/><Notice tone="danger">Missing opportunity ID.</Notice></>;
  return <>
    <PageHeader eyebrow="FIT ASSESSMENT" title={job ? `${job.companyName} · ${job.positionTitle}` : "Role fit assessment"} description="The rules compare only the facts you provide with the role text. They do not predict your chance of receiving an offer." />
    <div className="split-layout"><form className="panel form-grid" onSubmit={submit}>
      <Field label="Major"><input required value={form.major} onChange={e=>setForm({...form,major:e.target.value})}/></Field>
      <Field label="Skills" hint="Separate skills with commas, semicolons, or line breaks"><textarea value={form.skills} onChange={e=>setForm({...form,skills:e.target.value})}/></Field>
      <Field label="Preferred region"><select value={form.preferredRegion} onChange={e=>setForm({...form,preferredRegion:e.target.value})}><option value="">No preference</option>{Object.entries(regionLabels).map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></Field>
      <Field label="Preferred job type"><select value={form.preferredJobType} onChange={e=>setForm({...form,preferredJobType:e.target.value})}><option value="">No preference</option>{Object.entries(typeLabels).map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></Field>
      <Field label="Experience summary" wide><textarea rows="5" value={form.experienceSummary} onChange={e=>setForm({...form,experienceSummary:e.target.value})} placeholder="Include only real projects, internships, coursework, or campus experience"/></Field>
      <Field label="Full official job description (optional)" wide><textarea rows="7" value={form.fullJobDescription} onChange={e=>setForm({...form,fullJobDescription:e.target.value})}/></Field>
      <button className="button field-wide" type="submit">Assess fit</button><Notice>{message}</Notice>
    </form><section className="panel result-panel">{result ? <FitResult result={result}/> : <div className="result-placeholder"><span>0—100</span><h2>Ready when you are</h2><p>The assessment will show evidence, points to verify, and practical next steps.</p></div>}</section></div>
  </>;
}

function FitResult({result}) { return <><div className="score-ring"><strong>{result.referenceScore}</strong><span>Reference score</span></div><h2>{result.summary}</h2><p className="muted">Information quality: {result.informationQuality}</p>
  <div className="criteria">{result.criteria?.map(item=><div key={item.name}><span><b>{item.name}</b><small>{item.explanation}</small></span><strong>{item.score}/{item.maxScore}</strong></div>)}</div>
  <ResultList title="Matching evidence" items={result.evidence}/><ResultList title="Points to verify" items={result.toVerify}/><ResultList title="Next steps" items={result.nextActions}/><p className="disclaimer">{result.disclaimer}</p></>; }

function ResultList({title,items}) { return items?.length ? <section className="result-list"><h3>{title}</h3><ul>{items.map((item,i)=><li key={i}>{item}</li>)}</ul></section>:null; }

const triOptions = <><option value="">Not sure</option><option value="true">Yes</option><option value="false">No</option></>;
export function RiskPage({query}) {
  const [form,setForm]=useState({companyName:query.get("company")||"",registrationDate:"",registeredCapitalAmount:"",registeredCapitalCurrency:"",employeeCount:"",verifiedBusinessAddress:"",officialWebsite:"",salaryUnusuallyHigh:"",chargesApplicantFees:"",requestsSensitiveDataBeforeOffer:"",usesOnlyPersonalMessaging:"",jobDescriptionClear:"",providesWrittenTerms:""});
  const [result,setResult]=useState(null),[message,setMessage]=useState("");
  const update=e=>setForm({...form,[e.target.name]:e.target.value});
  const body=()=>Object.fromEntries(Object.entries(form).map(([k,v])=>{if(v==="")return[k,null];if(["registeredCapitalAmount","employeeCount"].includes(k))return[k,Number(v)];if(["companyName","registrationDate","registeredCapitalCurrency"].includes(k))return[k,v];return[k,v==="true"];}));
  const submit=async e=>{e.preventDefault();setMessage("Preparing verification signals…");try{setResult(await careerApi.risk(body()));setMessage("");}catch(error){setMessage(error.message);}};
  const booleanFields=[["verifiedBusinessAddress","Business address verified"],["officialWebsite","Official website found"],["jobDescriptionClear","Job description is clear"],["providesWrittenTerms","Written terms provided"],["salaryUnusuallyHigh","Salary is unusually high"],["chargesApplicantFees","Applicant is asked to pay fees"],["requestsSensitiveDataBeforeOffer","Sensitive data requested before an offer"],["usesOnlyPersonalMessaging","Contact only through personal accounts"]];
  return <><PageHeader eyebrow="RISK CHECK" title="Recruitment verification checklist" description="Turn known facts into practical checks without making legal or credit judgements about an employer."/><div className="split-layout">
    <form className="panel form-grid" onSubmit={submit}><Field label="Company name" wide><input name="companyName" required value={form.companyName} onChange={update}/></Field>
      <Field label="Registration date"><input name="registrationDate" type="date" value={form.registrationDate} onChange={update}/></Field><Field label="Published employee count"><input name="employeeCount" type="number" min="0" value={form.employeeCount} onChange={update}/></Field>
      <Field label="Registered capital"><input name="registeredCapitalAmount" type="number" min="0" step="0.01" value={form.registeredCapitalAmount} onChange={update}/></Field><Field label="Currency"><input name="registeredCapitalCurrency" value={form.registeredCapitalCurrency} onChange={update} placeholder="CNY / HKD / MOP"/></Field>
      {booleanFields.map(([name,label])=><Field key={name} label={label}><select name={name} value={form[name]} onChange={update}>{triOptions}</select></Field>)}
      <button className="button field-wide" type="submit">Build checklist</button><Notice>{message}</Notice>
    </form><section className="panel result-panel">{result?<><div className={`risk-level ${result.level?.toLowerCase()}`}><strong>{result.score}</strong><span>{result.level} risk signals</span></div><h2>{result.companyName}</h2>{result.signals?.map(s=><article className="signal" key={s.code}><b>{s.title}</b><p>{s.explanation}</p></article>)}<ResultList title="Recommended checks" items={result.checklist}/><p className="disclaimer">{result.disclaimer}</p></>:<div className="result-placeholder"><span>Verify step by step</span><h2>Start with what you know</h2><p>“Not sure” is not automatically treated as a risk; it simply creates a point to verify.</p></div>}</section>
  </div></>;
}
