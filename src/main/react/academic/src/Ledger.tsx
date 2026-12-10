import { useEffect, useState, type FormEvent } from 'react';
import { ledgerApi, downloadFile, type RecordData, type FileData } from './api';
import { fields, statuses, titleKeys } from './ledgerFields';
import models from './models.en';
import { type Domain } from './models';

export default function Ledger({ domain }: { domain: Domain }) {
  const [user, setUser] = useState(window.academicIntegration?.userId || '');
  const [connected, setConnected] = useState('');
  const [records, setRecords] = useState<RecordData[]>([]);
  const [editor, setEditor] = useState<RecordData | null>(null);
  const [selected, setSelected] = useState<RecordData | null>(null);
  const [files, setFiles] = useState<FileData[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const name = models[domain].name;
  // Parent keys this component by module: no cross-module records or pending state survive navigation.
  useEffect(() => { setError(''); }, [editor]);
  async function run(action: () => Promise<void>) {
    setBusy(true); setError(''); setMessage('');
    try { await action(); } catch (e) { setError(e instanceof Error ? e.message : 'Action failed. Please retry.'); }
    finally { setBusy(false); }
  }
  async function refresh() { setRecords(await ledgerApi.list(domain, connected)); }
  function connect(e: FormEvent) {
    e.preventDefault();
    void run(async () => {
      setConnected(''); setRecords([]); setSelected(null); setEditor(null); setFiles([]);
      const rows = await ledgerApi.list(domain, user);
      if (!Array.isArray(rows)) throw new Error('Invalid ledger response.');
      setRecords(rows); setConnected(user);
    });
  }
  function save(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const form = new FormData(e.currentTarget);
    // Preserve DTO fields not exposed in this form, including existing attachment metadata.
    const payload: RecordData = { ...editor, userId: connected };
    for (const field of fields[domain]) {
      const value = String(form.get(field.key) || '').trim();
      payload[field.key] = !value ? null : field.type === 'number' ? Number(value) : value;
    }
    const pairs = domain === 'paper' ? [['submissionDate','acceptanceDate'],['acceptanceDate','publicationDate']] : domain === 'research' ? [['startDate','endDate']] : [];
    for (const [start, end] of pairs) if (payload[start] && payload[end] && String(payload[end]) < String(payload[start])) {
      setError('Invalid date order: the later date cannot precede the earlier date.'); return;
    }
    void run(async () => {
      const saved = await ledgerApi.save(domain, payload);
      setRecords(old => [saved, ...old.filter(r => r.id !== saved.id)]);
      setEditor(null); setSelected(null); setMessage('Record saved.');
    });
  }
  async function showFiles(record: RecordData) {
    setSelected(record); setFiles([]);
    await run(async () => { setFiles(await ledgerApi.files(domain, String(record.id), connected)); });
  }
  const filtered = records.filter(r => (!status || r.status === status) && String(r[titleKeys[domain]] || '').toLowerCase().includes(search.toLowerCase()));
  return <section className="live-ledger" aria-label={`${name} live ledger`}>
    <div className="head"><div><span className="eyebrow">YOUR WORKSPACE</span><h1>{domain==='research'?'Research projects':`${name}s`}</h1><p>{domain==='paper'?'Keep manuscripts, publication details and supporting files together.':domain==='patent'?'Track applications, technical details and supporting documents.':'Organize projects, timelines and research outputs.'}</p></div><span className="tag">{connected?'Account connected':'Account not connected'}</span></div>
    <section className="box block"><h2>Connect an existing account</h2><p className="secondary-text">Sign in to the platform first, then enter your user ID. Your login cookie is reused and the backend checks identity and access.</p>
      <form className="connection" onSubmit={connect}><label htmlFor="account-id">Current account user ID</label><input id="account-id" required pattern="[1-9][0-9]*" inputMode="numeric" value={user} onChange={e=>setUser(e.target.value)} disabled={busy}/><button className="button primary" disabled={busy}>{busy?'Working…':'Connect / switch account'}</button></form>
    </section>
    {error && <div className="message error" role="alert">{error}</div>}
    {message && <div className="message" role="status">{message}</div>}
    {busy && <div className="message" role="status" aria-live="polite">Loading — please wait…</div>}
    {!connected && !busy && <section className="box"><div className="box-head"><h2>Your {domain==='research'?'projects':`${name.toLowerCase()}s`}</h2><span className="badge">Not loaded</span></div><div className="state"><span className="empty-symbol" aria-hidden="true">▤</span><h3>Bring your work into focus</h3><p>Connect your existing account to load records, create new entries and manage attachments.</p><p>Use the sidebar to inspect each stage of your workflow.</p></div></section>}
    {connected && <>
      <section className="box"><div className="box-head"><h2>My {name} · {records.length} records</h2><div><button className="button" disabled={busy} onClick={()=>void run(refresh)}>Refresh</button> <button className="button primary" disabled={busy} onClick={()=>{setEditor({status:statuses[domain][0][0], ...(domain==='patent'?{type:'INVENTION'}:{})});setSelected(null)}}>Create {name}</button></div></div>
        <div className="ledger-filters"><label>Search name<input value={search} onChange={e=>setSearch(e.target.value)} placeholder={`Search ${name} name`}/></label><label>Filter status<select value={status} onChange={e=>setStatus(e.target.value)}><option value="">All statuses</option>{statuses[domain].map(([v,l])=><option key={v} value={v}>{l}</option>)}</select></label></div>
        <div className="tablewrap"><table><thead><tr><th>Name</th><th>Status</th><th>Details</th><th>Actions</th></tr></thead><tbody>{filtered.map(r=><tr key={String(r.id)}><td>{r[titleKeys[domain]]}<small className="record-id">ID: {r.id}</small></td><td>{statuses[domain].find(([v])=>v===r.status)?.[1]||r.status||'Not set'}</td><td>{domain==='paper'?r.journal||'Venue undecided':domain==='patent'?r.applicationNumber||'No application number':`${r.progress??0}% · ${r.laboratory||'No laboratory'}`}</td><td><button className="button text" disabled={busy} onClick={()=>{setEditor(r);setSelected(null)}}>View / edit</button><button className="button text" disabled={busy} onClick={()=>void showFiles(r)}>Files</button><button className="button text" disabled={busy} onClick={()=>{if(window.confirm(`Delete “${r[titleKeys[domain]]}”? This will be sent to the backend.`))void run(async()=>{await ledgerApi.remove(domain,String(r.id),connected);setRecords(old=>old.filter(x=>x.id!==r.id));setSelected(null);setEditor(null);setMessage('Record deleted.')})}}>Delete</button></td></tr>)}</tbody></table>{!filtered.length&&<p className="block">{records.length?'No matching records.':'No records yet. Create the first one.'}</p>}</div>
      </section>
      {editor && <section key={String(editor.id || 'new')} className="box block"><div className="head"><h2>{editor.id?'Edit ':'Create '}{name}</h2><button className="button" disabled={busy} onClick={()=>setEditor(null)}>Close form</button></div>
        {domain==='research'&&editor.id&&<p>Approval status: {editor.applicationStatus||'Not submitted'}(managed by the approval workflow)</p>}
        <form onSubmit={save}><div className="field-grid">{fields[domain].map(f=><label key={f.key} className={f.type==='textarea'?'wide':''} htmlFor={`live-${f.key}`}>{f.label}{f.required?' *':''}{f.options?<select id={`live-${f.key}`} name={f.key} defaultValue={String(editor[f.key]||f.options[0][0])} disabled={busy}>{editor[f.key]&&!f.options.some(([v])=>v===editor[f.key])&&<option value={String(editor[f.key])}>{editor[f.key]}</option>}{f.options.map(([v,l])=><option key={v} value={v}>{l}</option>)}</select>:f.type==='textarea'?<textarea id={`live-${f.key}`} name={f.key} defaultValue={String(editor[f.key]||'')} disabled={busy}/>:<input id={`live-${f.key}`} name={f.key} type={f.type||'text'} required={f.required} min={f.min} max={f.max} step={f.type==='number'?1:undefined} defaultValue={String(editor[f.key]??'')} disabled={busy}/>}</label>)}</div><div className="actions"><button type="button" className="button" disabled={busy} onClick={()=>setEditor(null)}>Cancel</button><button className="button primary" disabled={busy}>Save to backend</button></div></form>
      </section>}
      {selected && <section className="box block"><div className="head"><h2>Files · {selected[titleKeys[domain]]}</h2><button className="button" disabled={busy} onClick={()=>setSelected(null)}>Close Files</button></div><p>Maximum file size: 1 MiB. An upload creates a {domain==='research'?'project deliverable':'file record'}.</p><label>Choose and upload file<input aria-label="Choose and upload file" type="file" disabled={busy} onChange={e=>{const file=e.target.files?.[0];e.target.value='';if(file)void run(async()=>{await ledgerApi.upload(domain,String(selected.id),file);setMessage('File uploaded.');setFiles(await ledgerApi.files(domain,String(selected.id),connected))})}}/></label>{files.filter(f=>f.status!=='DELETED').map(f=><div className="record" key={f.id}><div><h3>{f.fileName||'Untitled file'}</h3><p>{f.fileSize??0} bytes</p></div><button className="button" disabled={busy||!f.storageKey} onClick={()=>void run(()=>downloadFile(domain,String(selected.id),f))}>{f.storageKey?'Download':'File unavailable'}</button></div>)}{!busy&&!files.length&&<p>No files yet.</p>}</section>}
    </>}
  </section>;
}
