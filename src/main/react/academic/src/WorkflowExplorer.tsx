import { useState } from 'react';
import type { Workspace } from './models';

export default function WorkflowExplorer({ model, open }: { model: Workspace; open: (page: string) => void }) {
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState('');
  const entries = Object.entries(model.features).filter(([name, value]) => `${name} ${value[0]}`.toLowerCase().includes(query.toLowerCase()));
  const active = entries.find(([name]) => name === selected) || entries[0];
  return <section className="workflow-explorer" aria-label="Explore workflows">
    <div className="explorer-filter"><label htmlFor="workflow-search">Find a workflow</label><input id="workflow-search" placeholder="Search workflows, materials or actions" value={query} onChange={e => setQuery(e.target.value)} /><span>{entries.length} workflows</span></div>
    <div className="explorer-columns"><div className="workflow-list" aria-label="Workflow list">{entries.map(([name, value]) => <button key={name} className={`workflow-card ${active?.[0] === name ? 'selected' : ''}`} aria-pressed={active?.[0] === name} onClick={() => setSelected(name)}><small>{model.english} WORKSPACE</small><strong>{name}</strong><p>{value[0]}</p><span>Explore workflow →</span></button>)}{!entries.length && <p className="block">No matching workflows.</p>}</div>
    {active && <article className="workflow-detail"><small>{model.english} WORKFLOW</small><h2>{active[0]}</h2><span className="tag">Local preview</span><div className="detail-section"><h3>Overview</h3><p>{active[1][0]}</p></div><div className="detail-section"><h3>What you can manage</h3><div className="detail-fields">{active[1][2].split(' / ').map(item => <div key={item}>{item}</div>)}</div></div><div className="actions"><button className="button primary" onClick={() => open(active[0])}>{active[1][1]} →</button></div><p className="detail-note">Explore this workflow with local preview records. The live ledger connects supported records and attachments to your account.</p></article>}</div>
  </section>;
}
