import { useMemo, useState } from "react";
import { Empty, Field, Notice, PageHeader } from "../ui";

const dimensionLabels={roleFit:"Role fit",growth:"Growth",compensation:"Compensation",location:"Location & commute",workLife:"Work–life balance",stability:"Stability"};
const dataLabels={
  "amilingo.career.profile.v1":"Career profile","amilingo.career.applications.v1":"Application records",
  "amilingo.career.offers.v1":"Offer comparison","amilingo.career.interviews.v1":"Interview practice",
  "amilingo.career.written-practice.v1":"Assessment practice","amilingo.club.profile.v1":"Campus preferences",
  "amilingo.club.saved.v1":"Saved campus items","amilingo.club.experiences.v1":"Campus experiences"
};
export function OffersPage(){
  const api=window.CareerOfferStore, applicationsApi=window.CareerApplicationStore;
  const [state,setState]=useState(()=>api.load(localStorage));const [message,setMessage]=useState("");
  const [draft,setDraft]=useState({companyName:"",positionTitle:"",deadline:"",notes:""});
  const refresh=()=>setState(api.load(localStorage));
  const offerApplications=applicationsApi.load(localStorage).filter(i=>i.status==="OFFER"&&!state.offers.some(o=>o.applicationId===i.id));
  const add=e=>{e.preventDefault();try{api.add(localStorage,draft);setDraft({companyName:"",positionTitle:"",deadline:"",notes:""});refresh();}catch(err){setMessage(err.message)}};
  const addApplication=item=>{api.add(localStorage,{applicationId:item.id,companyName:item.companyName,positionTitle:item.positionTitle});refresh();};
  const sorted=useMemo(()=>[...state.offers].sort((a,b)=>(api.calculateScore(b,state.weights)??-1)-(api.calculateScore(a,state.weights)??-1)),[state,api]);
  return <><PageHeader eyebrow="OFFER COMPARISON" title="Compare real options using your priorities" description="The reference score reflects only the weights and ratings you enter. It never makes the signing decision for you."/>
    <section className="panel"><div className="section-title"><h2>My priorities</h2><span>Set a weight to 0 to exclude it</span></div><div className="weight-grid">{api.DIMENSIONS.map(key=><Field key={key} label={`${dimensionLabels[key]} · ${state.weights[key]}`}><input type="range" min="0" max="5" value={state.weights[key]} onChange={e=>{api.setWeights(localStorage,{...state.weights,[key]:Number(e.target.value)});refresh();}}/></Field>)}</div></section>
    {offerApplications.length>0&&<section className="import-strip"><span>{offerApplications.length} offer records are available in your tracker</span>{offerApplications.map(i=><button key={i.id} onClick={()=>addApplication(i)}>Import {i.companyName}</button>)}</section>}
    <div className="application-grid"><section className="stack">{!sorted.length&&<Empty title="No offers yet">Add one manually or import an application with Offer status.</Empty>}{sorted.map(offer=><article className="offer-card" key={offer.id}>
      <div className="offer-score"><strong>{api.calculateScore(offer,state.weights)??"—"}</strong><span>Reference score</span></div><div className="offer-content"><div className="card-title"><div><span>{offer.companyName}</span><h3>{offer.positionTitle}</h3></div><button className="icon-button" onClick={()=>{if(window.confirm("Remove this offer?")){api.remove(localStorage,offer.id);refresh();}}}>×</button></div>
      <div className="score-grid">{api.DIMENSIONS.map(key=><Field key={key} label={dimensionLabels[key]}><select value={offer.scores[key]??""} onChange={e=>{api.update(localStorage,offer.id,{scores:{...offer.scores,[key]:e.target.value?Number(e.target.value):null}});refresh();}}><option value="">Not rated</option>{[1,2,3,4,5].map(v=><option value={v} key={v}>{v} / 5</option>)}</select></Field>)}</div>
      <Field label="Decision deadline"><input type="date" value={offer.deadline} onChange={e=>{api.update(localStorage,offer.id,{deadline:e.target.value});refresh();}}/></Field><Field label="Facts and open questions"><textarea value={offer.notes} onChange={e=>{api.update(localStorage,offer.id,{notes:e.target.value});refresh();}}/></Field></div>
    </article>)}</section><aside className="panel sticky"><h2>Add an offer</h2><form className="form-grid single" onSubmit={add}><Field label="Company"><input required value={draft.companyName} onChange={e=>setDraft({...draft,companyName:e.target.value})}/></Field><Field label="Role"><input required value={draft.positionTitle} onChange={e=>setDraft({...draft,positionTitle:e.target.value})}/></Field><Field label="Decision deadline"><input type="date" value={draft.deadline} onChange={e=>setDraft({...draft,deadline:e.target.value})}/></Field><button className="button">Add offer</button><Notice tone="danger">{message}</Notice></form></aside></div>
  </>;
}

export function DeadlinesPage(){
  const items=window.CareerDeadlineUtils.collect(window.CareerApplicationStore.load(localStorage),window.CareerOfferStore.load(localStorage).offers);
  const groups=["OVERDUE","TODAY","URGENT","UPCOMING","LATER"], labels={OVERDUE:"Overdue",TODAY:"Today",URGENT:"Within 7 days",UPCOMING:"Within 30 days",LATER:"Later"};
  return <><PageHeader eyebrow="DEADLINE CENTER" title="Keep important dates together" description="See the application and offer deadlines you entered. This page does not send background notifications after it is closed."/>
    {!items.length&&<Empty title="No deadlines yet">Add a deadline to an application or offer and it will appear here.</Empty>}
    <div className="deadline-board">{groups.map(group=><section className="deadline-column" key={group}><div className="section-title"><h2>{labels[group]}</h2><span>{items.filter(i=>i.category===group).length}</span></div>{items.filter(i=>i.category===group).map(item=><article key={item.id}><b>{item.companyName}</b><span>{item.positionTitle}</span><time>{item.deadline}</time><em>{item.days<0?`${Math.abs(item.days)} days overdue`:item.days===0?"Due today":`Due in ${item.days} days`}</em></article>)}</section>)}</div>
  </>;
}

export function DataCenterPage(){
  const api=window.AmiLingoLocalDataBackup;const [items,setItems]=useState(()=>api.inspectStorage(localStorage));const [selected,setSelected]=useState(()=>new Set(api.DEFINITIONS.map(i=>i.key)));const [pending,setPending]=useState(null);const [message,setMessage]=useState("");
  const toggle=key=>setSelected(prev=>{const next=new Set(prev);next.has(key)?next.delete(key):next.add(key);return next;});
  const exportData=()=>{try{const data=api.createBackup(localStorage,[...selected]);const blob=new Blob([JSON.stringify(data,null,2)],{type:"application/json"});const link=document.createElement("a");link.href=URL.createObjectURL(blob);link.download=`amilingo-backup-${new Date().toISOString().slice(0,10)}.json`;link.click();URL.revokeObjectURL(link.href);setMessage("Backup created in your browser.");}catch(e){setMessage(e.message)}};
  const readFile=async e=>{try{setPending(api.parseBackup(await e.target.files[0].text()));setMessage("Backup verified. Select the categories to restore.");}catch(err){setMessage(err.message)}};
  const restore=()=>{if(!pending)return;if(window.confirm("Restoring will overwrite the selected local data. Continue?")){api.restoreBackup(localStorage,pending,[...selected]);setItems(api.inspectStorage(localStorage));setMessage("Restore complete.");}};
  const clear=()=>{if(window.confirm("Cleared data can only be recovered from a downloaded backup. Continue?")){api.clearSelected(localStorage,[...selected]);setItems(api.inspectStorage(localStorage));setMessage("Selected local data cleared.");}};
  return <><PageHeader eyebrow="LOCAL DATA" title="Local data centre" description="Export, restore, or clear career data stored in this browser. Backups are never uploaded."/><Notice>{message}</Notice><section className="panel"><div className="data-list">{items.map(item=><label key={item.key}><input type="checkbox" checked={selected.has(item.key)} onChange={()=>toggle(item.key)}/><span><b>{dataLabels[item.key] || item.label || item.key}</b><small>{item.available?`${item.count} items · ${Math.ceil(item.bytes/1024)} KB`:"No data"}</small></span><em>{item.key.includes(".career.")?"Career":"Campus"}</em></label>)}</div><div className="form-actions"><button className="button" onClick={exportData}>Export selected</button><label className="button secondary file-button">Choose backup<input type="file" accept="application/json" onChange={readFile}/></label><button className="button secondary" disabled={!pending} onClick={restore}>Restore selected</button><button className="button danger" onClick={clear}>Clear selected</button></div></section></>;
}
