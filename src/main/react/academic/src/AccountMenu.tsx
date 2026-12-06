import { useEffect, useRef, useState } from 'react';
import { accountCenterUrl } from './studioConfig';
export default function AccountMenu({onDemoEnter,demo=false}:{onDemoEnter?:()=>void;demo?:boolean}){
 const [open,setOpen]=useState(false);const root=useRef<HTMLDivElement>(null);const button=useRef<HTMLButtonElement>(null);
 function enterDemo(){setOpen(false);onDemoEnter?.()}
 useEffect(()=>{function outside(e:PointerEvent){if(!root.current?.contains(e.target as Node))setOpen(false)}document.addEventListener('pointerdown',outside);return()=>document.removeEventListener('pointerdown',outside)},[]);
 const url=accountCenterUrl();
 return <div className="account-control" ref={root} onKeyDown={e=>{if(e.key==='Escape'){setOpen(false);button.current?.focus()}}}><button ref={button} className="account-trigger" aria-label="Account" aria-expanded={open} aria-controls="account-panel" onClick={()=>setOpen(!open)}><span className="avatar">A</span><span>{demo?'Demo account':'Account'}</span><span aria-hidden="true">⌄</span></button>{open&&<section id="account-panel" className="account-panel" aria-label="Account management"><strong>{demo?'Academic Demo · CS Year 3':window.academicIntegration?.accountName||'Your account'}</strong><p>{demo?'Local presentation mode · no platform login required.':'Manage your profile and account preferences in the shared account center.'}</p>{import.meta.env.DEV&&!demo&&<button className="button primary" onClick={enterDemo}>Enter demo account</button>}{url?<a className="button" href={url}>Open account center ↗</a>:!demo&&<small>The shared account center has not been connected yet.</small>}</section>}</div>;
}
