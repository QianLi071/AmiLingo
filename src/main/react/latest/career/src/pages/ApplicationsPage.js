import { useState } from "react";
import { Empty, Field, PageHeader, regionLabels, typeLabels } from "../ui";

const store = () => window.CareerApplicationStore;
const statusLabels = { SAVED:"Saved", APPLIED:"Applied", WRITTEN_TEST:"Assessment", INTERVIEW:"Interview", OFFER:"Offer", HIRED:"Hired", REJECTED:"Rejected", WITHDRAWN:"Withdrawn" };
const emptyDraft = { companyName:"", positionTitle:"", officialUrl:"", status:"SAVED", deadline:"", notes:"" };

export default function ApplicationsPage() {
  const [items, setItems] = useState(() => store().load(localStorage));
  const [filter, setFilter] = useState("");
  const [draft, setDraft] = useState(emptyDraft);
  const refresh = () => setItems(store().load(localStorage));
  const update = (id, changes) => { store().update(localStorage, id, changes); refresh(); };
  const remove = item => { if (window.confirm(`Delete “${item.companyName} · ${item.positionTitle}”?`)) { store().remove(localStorage, item.id); refresh(); } };
  const add = event => {
    event.preventDefault(); store().addManual(localStorage, draft); setDraft(emptyDraft); refresh();
  };
  const visible = filter ? items.filter(item => item.status === filter) : items;

  return <>
    <PageHeader eyebrow="APPLICATION TRACKER" title="Keep every application in view" description="Record real progress and next steps. AmiLingo never monitors employer websites or submits applications for you." />
    <div className="metric-row"><Metric value={items.length} label="All records"/><Metric value={items.filter(i=>i.status==="APPLIED").length} label="Applied"/><Metric value={items.filter(i=>["WRITTEN_TEST","INTERVIEW"].includes(i.status)).length} label="In progress"/><Metric value={items.filter(i=>i.status==="OFFER").length} label="Offers"/></div>
    <section className="panel compact"><div className="section-title"><h2>Filter records</h2><select value={filter} onChange={e=>setFilter(e.target.value)}><option value="">All statuses</option>{store().STATUSES.map(value=><option value={value} key={value}>{statusLabels[value]}</option>)}</select></div></section>
    <div className="application-grid">
      <section className="stack">
        {!visible.length && <Empty title="No applications yet">Add one from Opportunities or create a record manually.</Empty>}
        {visible.map(item => <article className="application-card" key={item.id}>
          <div className="card-title"><div><span>{item.companyName}</span><h3>{item.positionTitle}</h3></div><button className="icon-button" onClick={()=>remove(item)} aria-label="Delete">×</button></div>
          <div className="tags">{item.region && <i>{regionLabels[item.region] || item.region}</i>}{item.jobType && <i>{typeLabels[item.jobType] || item.jobType}</i>}</div>
          <div className="form-grid small">
            <Field label="Status"><select value={item.status} onChange={e=>update(item.id,{status:e.target.value})}>{store().STATUSES.map(value=><option value={value} key={value}>{statusLabels[value]}</option>)}</select></Field>
            <Field label="Application date"><input type="date" value={item.applicationDate} onChange={e=>update(item.id,{applicationDate:e.target.value})}/></Field>
            <Field label="Deadline"><input type="date" value={item.deadline} onChange={e=>update(item.id,{deadline:e.target.value})}/></Field>
            <Field label="Notes" wide><textarea value={item.notes} onChange={e=>update(item.id,{notes:e.target.value})} placeholder="Next step, contact, or points to verify"/></Field>
          </div>
          {item.officialUrl && <a className="text-link" href={item.officialUrl} target="_blank" rel="noreferrer">Open employer website ↗</a>}
        </article>)}
      </section>
      <aside className="panel sticky"><h2>Add manually</h2><p className="muted">For opportunities that are not in the platform's directory.</p>
        <form className="form-grid single" onSubmit={add}>
          <Field label="Company"><input required value={draft.companyName} onChange={e=>setDraft({...draft,companyName:e.target.value})}/></Field>
          <Field label="Role"><input required value={draft.positionTitle} onChange={e=>setDraft({...draft,positionTitle:e.target.value})}/></Field>
          <Field label="Official URL"><input type="url" placeholder="https://" value={draft.officialUrl} onChange={e=>setDraft({...draft,officialUrl:e.target.value})}/></Field>
          <Field label="Deadline"><input type="date" value={draft.deadline} onChange={e=>setDraft({...draft,deadline:e.target.value})}/></Field>
          <button className="button" type="submit">Add record</button>
        </form>
      </aside>
    </div>
  </>;
}
function Metric({value,label}) { return <div className="metric"><strong>{value}</strong><span>{label}</span></div>; }
