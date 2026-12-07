import { useState } from 'react';
import App from './App';
import Ledger from './Ledger';
import models from './models.en';
import { type Domain } from './models';
export default function Workspace() {
  const [live, setLive] = useState(false);
  const [domain, setDomain] = useState<Domain>('paper');
  return <><div className="mode-bar"><span>{live?'Live ledger · Changes are sent to the backend':'Interface preview · Stored in this browser'}</span><button onClick={()=>setLive(!live)}>{live?'Back to preview':'Open live ledger'}</button></div>{live?<div id="academic-app"><div className="app"><header className="top"><div className="brand">AmiLingo<small>ACADEMIC WORKSPACE</small></div><nav className="modules" aria-label="Business modules">{(['paper','patent','research'] as Domain[]).map(d=><button key={d} className={d===domain?'on':''} aria-pressed={d===domain} onClick={()=>setDomain(d)}>{models[d].name}</button>)}</nav></header><main className="ledger-main"><Ledger key={domain} domain={domain}/></main></div></div>:<App/>}</>;
}
