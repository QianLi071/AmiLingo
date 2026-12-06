import { useEffect, useState } from "react";
import { careerApi } from "../api";
import { loadPlanning, planningId, savePlanning } from "../planningStore";
import { Empty, Field, PageHeader } from "../ui";

const windows = [
  { id: "spring", title: "Spring recruitment", period: "February–April", months: [2,3,4], filter: { region: "MAINLAND_CHINA", recruitBatch: "Spring campus recruitment" }, tasks: ["Refresh the target-company list", "Prepare for rolling written tests", "Check remaining headcount weekly"] },
  { id: "summer", title: "Summer internship", period: "Apply March–May · Intern June–August", months: [3,4,5,6,7,8], filter: { region: "MAINLAND_CHINA", internshipKind: "SUMMER" }, tasks: ["Apply in focused weekly batches", "Track interviews and offer dates", "Define internship goals before day one"] },
  { id: "early", title: "Early batch", period: "June–August", months: [6,7,8], filter: { region: "MAINLAND_CHINA", recruitBatch: "Early autumn batch" }, tasks: ["Finish the master CV and project stories", "Attend employer talks", "Book written-test practice blocks"] },
  { id: "autumn", title: "Autumn recruitment", period: "August–November", months: [8,9,10,11], filter: { region: "MAINLAND_CHINA", recruitBatch: "Autumn campus recruitment" }, tasks: ["Prioritise deadlines by fit", "Review progress every Sunday", "Prepare role-specific interview examples"] },
  { id: "supplementary", title: "Supplementary round", period: "November–January", months: [11,12,1], filter: { region: "MAINLAND_CHINA", recruitBatch: "Autumn supplementary round" }, tasks: ["Recheck employer career pages", "Diagnose gaps from earlier applications", "Keep availability and documents current"] }
];

export default function RecruitmentTimelinePage() {
  const [plan, setPlan] = useState(() => loadPlanning(localStorage));
  const [counts, setCounts] = useState({});
  const [draft, setDraft] = useState({ title: "", date: "", window: "summer" });
  const month = new Date().getMonth() + 1;
  const persist = next => { const saved = savePlanning(localStorage, next); setPlan(saved); };
  useEffect(() => { let live = true; Promise.all(windows.map(item => careerApi.jobs(item.filter).then(rows => [item.id, rows.length]).catch(() => [item.id, null]))).then(entries => { if (live) setCounts(Object.fromEntries(entries)); }); return () => { live = false; }; }, []);
  const toggle = key => persist({ ...plan, timelineChecks: { ...plan.timelineChecks, [key]: !plan.timelineChecks[key] } });
  const addMilestone = event => { event.preventDefault(); persist({ ...plan, milestones: [...plan.milestones, { ...draft, id: planningId("milestone"), done: false }] }); setDraft({ title: "", date: "", window: draft.window }); };

  return <>
    <PageHeader eyebrow="RECRUITMENT TIMELINE" title="Know which recruiting window comes next"
      description="Use the common Mainland recruiting rhythm as a planning guide, then verify every deadline on the employer's official website." />
    <div className="timeline-list">{windows.map(item => <section className={`panel timeline-window ${item.months.includes(month) ? "current" : ""}`} key={item.id}>
      <div className="timeline-period"><span>{item.months.includes(month) ? "CURRENT WINDOW" : item.period}</span><strong>{counts[item.id] === undefined ? "…" : counts[item.id] === null ? "—" : counts[item.id]}</strong><small>matching opportunities</small></div>
      <div><h2>{item.title}</h2><p className="muted">{item.period}</p><div className="timeline-checks">{item.tasks.map((task, index) => { const key = `${item.id}-${index}`; return <label key={key}><input type="checkbox" checked={Boolean(plan.timelineChecks[key])} onChange={() => toggle(key)} /><span>{task}</span></label>; })}</div></div>
    </section>)}</div>

    <div className="planner-section"><div className="section-title"><div><span className="eyebrow">PERSONAL MILESTONES</span><h2>Add dates that matter to your own search</h2></div></div>
      <div className="planner-layout"><form className="panel form-grid single" onSubmit={addMilestone}>
        <Field label="Milestone"><input required value={draft.title} onChange={e => setDraft({ ...draft, title: e.target.value })} placeholder="e.g. Finish consulting case practice" /></Field>
        <Field label="Date"><input type="date" required value={draft.date} onChange={e => setDraft({ ...draft, date: e.target.value })} /></Field>
        <Field label="Recruiting window"><select value={draft.window} onChange={e => setDraft({ ...draft, window: e.target.value })}>{windows.map(item => <option value={item.id} key={item.id}>{item.title}</option>)}</select></Field>
        <button className="button" type="submit">Add milestone</button>
      </form><section className="stack">{[...plan.milestones].sort((a,b) => a.date.localeCompare(b.date)).map(item => <article className={`panel milestone-card ${item.done ? "done" : ""}`} key={item.id}><input aria-label={`Complete ${item.title}`} type="checkbox" checked={Boolean(item.done)} onChange={() => persist({ ...plan, milestones: plan.milestones.map(value => value.id === item.id ? { ...value, done: !value.done } : value) })} /><div><h3>{item.title}</h3><span>{item.date} · {windows.find(value => value.id === item.window)?.title}</span></div><button className="icon-button" aria-label={`Delete ${item.title}`} onClick={() => persist({ ...plan, milestones: plan.milestones.filter(value => value.id !== item.id) })}>×</button></article>)}{!plan.milestones.length && <Empty title="No personal milestones yet">Add preparation or application dates that are not already in your tracker.</Empty>}</section></div>
    </div>
  </>;
}
