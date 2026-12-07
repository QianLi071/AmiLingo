import {useState} from 'react';
import {request} from './api';
import {initialAnswers,type Answers,type AssistantAnswer,type Recommendation} from './academicGuidance';
import type {Domain} from './models';
import './guidance.css';

const prompts = [
  {title:'What feels right for you now?', detail:'There is no pressure to start a formal project.'},
  {title:'What are you curious about?', detail:'A question, subject or problem is enough.'},
  {title:'What have you tried so far?', detail:'Starting from zero is completely fine.'},
  {title:'How much time can you spare?', detail:'Think about classes, rest and other commitments.'},
  {title:'Which path would you like to explore?', detail:'You can change your mind at any time.'},
];
const choices = [
  [['UNSURE','I am not sure yet'],['EXPLORE','I want to explore'],['LEARN','I want to learn first'],['PAUSE','I need a pause']],
  [],
  [['NONE','I am new to this'],['SOME','I have tried a small activity'],['PROJECT','I have joined a project']],
  [['UNSURE','I do not know yet'],['NONE','No time right now'],['ONE_TO_THREE','1–3 hours a week'],['FOUR_PLUS','4+ hours a week']],
  [['GENERAL','Help me decide'],['RESEARCH','Research project'],['PAPER','Paper'],['PATENT','Patent']],
] as const;
const fields = ['goal','interest','experience','weeklyTime','focus'] as const;

function Companion({mood='calm'}:{mood?:'calm'|'happy'}){
  return <svg className="guide-companion" viewBox="0 0 168 168" role="img" aria-label="A friendly lavender companion"><ellipse cx="84" cy="145" rx="56" ry="9" fill="#e9e1f2"/><path d="M39 72C39 43 58 28 84 28s45 15 45 44v31c0 28-20 47-45 47s-45-19-45-47Z" fill="#e9dff3" stroke="#cdbcdc" strokeWidth="2"/><path d="M50 47 41 19l27 19M118 47l9-28-27 19" fill="#e9dff3" stroke="#cdbcdc" strokeWidth="2" strokeLinejoin="round"/><ellipse cx="69" cy="85" rx="4" ry="5" fill="#625071"/><ellipse cx="99" cy="85" rx="4" ry="5" fill="#625071"/><path d={mood==='happy'?'M75 101q9 13 18 0':'M76 101q8 7 16 0'} fill="none" stroke="#625071" strokeWidth="3" strokeLinecap="round"/><ellipse cx="57" cy="96" rx="9" ry="5" fill="#f7dfe6"/><ellipse cx="111" cy="96" rx="9" ry="5" fill="#f7dfe6"/><path d="M54 128q30-17 60 0" fill="none" stroke="#c4aed8" strokeWidth="5" strokeLinecap="round"/></svg>;
}

export default function AcademicOnboarding({onNavigate,onComplete,demoMode=false}:{onNavigate:(domain:Domain,page?:string)=>void;onComplete?:()=>void;demoMode?:boolean}){
  const [step,setStep]=useState(0);
  const [answers,setAnswers]=useState<Answers>(initialAnswers);
  const [result,setResult]=useState<Recommendation|null>(null);
  const [saved,setSaved]=useState(false);
  const [busy,setBusy]=useState(false);
  const [message,setMessage]=useState('');
  const [question,setQuestion]=useState('');
  const [conversation,setConversation]=useState<{question:string;answer:string;source:string}[]>([]);
  function choose(value:string){setAnswers(a=>({...a,[fields[step]]:value}));}
  async function finish(){
    setBusy(true);setMessage('');
    try{
      if(demoMode){sessionStorage.setItem('academic.demo.answers',JSON.stringify(answers));onComplete?.();return}
      await request('/api/research/exploration/onboarding/complete',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({goal:answers.goal,interest:answers.interest,experience:answers.experience,weeklyTime:answers.weeklyTime,focus:answers.focus})});
      setSaved(true);
      if(onComplete){onComplete();return}
      const next=await request<Recommendation>('/api/research/assistant/recommendation');
      setResult(next);
    }catch(e){setMessage(e instanceof Error?e.message:'Unable to save your check-in. Please try again.')}
    finally{setBusy(false)}
  }
  async function ask(){
    if(!question.trim()||!saved)return;
    setBusy(true);setMessage('');
    try{const response=await request<AssistantAnswer>('/api/research/assistant/ask',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({text:question.trim()})});setConversation(items=>[...items,{question:question.trim(),answer:response.text,source:response.source}]);setQuestion('')}
    catch(e){setMessage(e instanceof Error?e.message:'The assistant is unavailable.')}
    finally{setBusy(false)}
  }
  async function resume(){setBusy(true);setMessage('');try{const next=await request<Recommendation>('/api/research/assistant/recommendation');if(next.code==='START'){setMessage('No saved check-in yet. Answer the questions below to begin.');return}setResult(next);setSaved(true)}catch(e){setMessage(e instanceof Error?e.message:'Unable to load saved guidance.')}finally{setBusy(false)}}
  return <div className="guidance-page"><div className="guidance-intro"><div><span className="eyebrow">YOUR ACADEMIC STARTING POINT</span><h1>Find your next step</h1><p>Explore research, papers and patents at a pace that fits your life. This check-in is guidance, not a test.</p>{!result&&<button className="button text guidance-resume" disabled={busy} onClick={()=>void resume()}>View saved guidance →</button>}</div><Companion mood={result?'happy':'calm'}/></div>
  {!result?<section className="panel guidance-card"><div className="guidance-progress"><span>Question {step+1} of {prompts.length}</span><progress value={step+1} max={prompts.length}/></div><h2>{prompts[step].title}</h2><p>{prompts[step].detail}</p>{step===1?<label className="guidance-interest">Your interest (optional)<input maxLength={200} value={answers.interest} onChange={e=>setAnswers(a=>({...a,interest:e.target.value}))} placeholder="For example: how people learn languages"/></label>:<div className="guidance-choices">{choices[step].map(([value,label])=><button key={value} type="button" aria-pressed={answers[fields[step]]===value} onClick={()=>choose(value)}>{label}<span aria-hidden="true">↗</span></button>)}</div>}{step===4&&<label className="guidance-interest">Anything on your mind? (optional, stays on this page)<textarea maxLength={300} value={answers.concerns} onChange={e=>setAnswers(a=>({...a,concerns:e.target.value}))} placeholder="For example: I am unsure how to approach a supervisor"/></label>}<div className="guidance-actions"><button className="button" disabled={step===0||busy} onClick={()=>setStep(s=>s-1)}>Back</button>{step<4?<button className="button primary" onClick={()=>setStep(s=>s+1)}>Continue</button>:<button className="button primary" disabled={busy} onClick={()=>void finish()}>{busy?'Preparing your guidance…':'See my next step'}</button>}</div></section>:<div className="guidance-result"><section className="panel guidance-card"><span className="eyebrow">A SUGGESTED NEXT STEP · {saved?'SAVED':'PREVIEW ONLY'}</span><h2>{result.title}</h2><p>{result.reason}</p><div className="guidance-next"><strong>Start here</strong><p>{result.nextStep}</p></div><ul>{result.actions.map(action=><li key={action}>{action}</li>)}</ul><div className="guidance-actions"><button className="button" onClick={()=>{setResult(null);setStep(0);setConversation([])}}>Retake check-in</button>{result.destination!=='onboarding'&&<button className="button primary" onClick={()=>onNavigate(result.destination as Domain,result.destination==='research'?'opportunities':'records')}>Explore {result.destination} ↗</button>}</div></section><section className="panel guidance-chat"><h2>Ask your academic companion</h2><p>Ask about a first step, a supervisor conversation or balancing study time. Advice does not replace professional guidance.</p>{conversation.map((turn,i)=><div className="guidance-turn" key={i}><strong>You: {turn.question}</strong><p>{turn.answer}</p><small>{turn.source==='AI'?'AI-assisted guidance':'Guided response'}</small></div>)}<form onSubmit={e=>{e.preventDefault();void ask()}}><label htmlFor="guide-question">Your question</label><textarea id="guide-question" maxLength={500} value={question} onChange={e=>setQuestion(e.target.value)} placeholder="What if I have never done research before?" disabled={!saved||busy}/><button className="button primary" disabled={!saved||busy||!question.trim()}>Ask assistant</button></form>{!saved&&<small>Sign in and save the check-in to ask the assistant.</small>}</section></div>}{message&&<div role="alert" className="message error guidance-message">{message}</div>}</div>;
}
