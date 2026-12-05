import { useEffect, useRef, useState } from "react";
import { careerApi } from "../api";
import { Field, Notice, PageHeader } from "../ui";

const STORAGE_KEY = "amilingo.career.mock-interview.v1";
const CONSENT_KEY = "amilingo.career.mock-interview-consent.v1";
const MAX_REPORTS = 10;
const emptySetup = { jobTitle: "", level: "INTERN", interviewType: "MIXED", durationMinutes: "15", style: "NEUTRAL", company: "", targetJobId: "", jobPosting: "", cv: "" };
const levels = [["INTERN", "Intern"], ["JUNIOR", "Junior"], ["MID", "Mid"], ["SENIOR", "Senior"], ["LEAD", "Lead / manager"], ["EXECUTIVE", "Executive"]];
const types = [["MIXED", "Mixed"], ["HR", "HR screen"], ["BEHAVIORAL", "Behavioral"], ["TECHNICAL", "Technical"], ["FINAL", "Manager / final"]];
const styles = [["NEUTRAL", "Neutral"], ["FRIENDLY", "Friendly"], ["TOUGH", "Tough"]];

function loadState() {
  try {
    const payload = JSON.parse(localStorage.getItem(STORAGE_KEY));
    if (payload && payload.version === 1) return { session: payload.session || null, reports: Array.isArray(payload.reports) ? payload.reports.slice(0, MAX_REPORTS) : [] };
  } catch (_e) { /* ignore broken data */ }
  return { session: null, reports: [] };
}
function saveState(state) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify({ version: 1, session: state.session, reports: state.reports.slice(0, MAX_REPORTS) }));
}

export default function MockInterviewPage({ query }) {
  const [state, setState] = useState(loadState);
  const [setup, setSetup] = useState(() => ({ ...emptySetup, targetJobId: query.get("job") || "" }));
  const [jobs, setJobs] = useState([]);
  const [consent, setConsent] = useState(() => localStorage.getItem(CONSENT_KEY) === "yes");
  const [answer, setAnswer] = useState("");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [viewReport, setViewReport] = useState(null);
  const bottomRef = useRef(null);
  const session = state.session;

  useEffect(() => { careerApi.jobs().then(data => setJobs(data || [])).catch(() => {}); }, []);
  useEffect(() => {
    const id = query.get("job");
    if (!id) return;
    careerApi.job(id).then(job => setSetup(value => ({ ...value, jobTitle: value.jobTitle || job.positionTitle, company: value.company || job.companyName }))).catch(() => {});
  }, [query]);
  useEffect(() => { bottomRef.current?.scrollIntoView({ behavior: "smooth", block: "end" }); }, [session?.messages?.length, busy]);

  const update = event => setSetup(value => ({ ...value, [event.target.name]: event.target.value }));
  const commit = next => { setState(next); saveState(next); };
  const body = (s, action, messages) => ({
    action, ...Object.fromEntries(Object.entries(s.setup).map(([k, v]) => [k, String(v).trim() ? String(v).trim() : null])),
    plan: s.plan, messages: messages.map(({ role, content, questionNumber, followUp }) => ({ role, content, questionNumber, followUp }))
  });

  const start = async event => {
    event.preventDefault();
    if (!consent) { setMessage("Please confirm that your answers will be sent to an AI service."); return; }
    localStorage.setItem(CONSENT_KEY, "yes");
    setBusy(true); setMessage("Your interviewer is reading the job and your CV…"); setViewReport(null);
    try {
      const draft = { setup: { ...setup }, plan: null };
      const turn = await careerApi.mockInterviewTurn(body(draft, "START", []));
      commit({ ...state, session: {
        setup: { ...setup }, plan: turn.plan, persona: turn.persona, prepNotes: turn.prepNotes || [], startedAt: new Date().toISOString(),
        totalQuestions: turn.totalQuestions, paused: false,
        messages: [{ role: "INTERVIEWER", content: turn.message, questionNumber: turn.questionNumber, followUp: false }]
      } });
      setMessage("");
    } catch (error) { setMessage(error.message); } finally { setBusy(false); }
  };

  const send = async action => {
    if (!session) return;
    const text = answer.trim();
    if (action === "ANSWER" && !text) return;
    const messages = action === "ANSWER" ? [...session.messages, { role: "CANDIDATE", content: text }] : session.messages;
    const pending = { ...state, session: { ...session, messages } };
    commit(pending); setAnswer(""); setBusy(true);
    setMessage(action === "STOP" ? "Writing your report…" : "");
    try {
      const turn = await careerApi.mockInterviewTurn(body(session, action === "ANSWER" ? "ANSWER" : "STOP", messages));
      const withReply = turn.message ? [...messages, { role: "INTERVIEWER", content: turn.message, questionNumber: turn.questionNumber, followUp: turn.followUp }] : messages;
      if (turn.phase === "REPORT" && turn.report) {
        const saved = { id: `${Date.now()}`, createdAt: new Date().toISOString(), setup: session.setup, persona: session.persona, report: turn.report, messages: withReply };
        commit({ session: null, reports: [saved, ...state.reports].slice(0, MAX_REPORTS) });
        setViewReport(saved);
      } else {
        commit({ ...state, session: { ...session, messages: withReply } });
      }
      setMessage("");
    } catch (error) {
      setMessage(`${error.message} Your answer is kept; you can try again.`);
      if (action === "ANSWER") { setAnswer(text); commit({ ...state, session }); }
    } finally { setBusy(false); }
  };

  const discard = () => { if (window.confirm("Discard this interview without a report?")) commit({ ...state, session: null }); };
  const removeReport = id => commit({ ...state, reports: state.reports.filter(r => r.id !== id) });
  const lastQuestion = session && [...session.messages].reverse().find(m => m.role === "INTERVIEWER");

  return <>
    <PageHeader eyebrow="AI MOCK INTERVIEW" title="Rehearse with a realistic interviewer"
      description="One question at a time, real follow-ups, no hints until the end, then an honest report scored out of 10. Rules come from the open-source mock-interview skill (georgesmomo/mock-interview, MIT)." />
    <div className="privacy-banner">Your CV and answers are sent to an AI service. Email addresses and phone numbers are masked first. The transcript and reports are stored only in this browser.</div>
    <Notice tone={message && !busy ? "danger" : "info"}>{message}</Notice>

    {viewReport ? <ReportView saved={viewReport} onClose={() => setViewReport(null)} onRetry={() => { setSetup(viewReport.setup); setViewReport(null); }} />
      : session ? <section className="panel mock-chat">
        <div className="mock-chat-head">
          <div><b>{session.persona?.name || "Interviewer"}</b><span>{session.persona?.title}{session.persona?.style ? ` · ${session.persona.style}` : ""}</span></div>
          <div className="mock-chat-meta">
            {lastQuestion && <span className="tags"><i>Question {lastQuestion.questionNumber}/{session.totalQuestions}{lastQuestion.followUp ? " · follow-up" : ""}</i></span>}
            <button type="button" className="button ghost small" onClick={() => commit({ ...state, session: { ...session, paused: !session.paused } })}>{session.paused ? "Resume" : "Pause"}</button>
            <button type="button" className="button secondary small" disabled={busy} onClick={() => send("STOP")}>Stop and get report</button>
            <button type="button" className="button ghost small" disabled={busy} onClick={discard}>Discard</button>
          </div>
        </div>
        {session.prepNotes?.length > 0 && <details className="mock-prep"><summary>Interview plan</summary>
          <p className="muted">{session.plan?.format}</p>
          <ul>{session.plan?.competencies?.map(c => <li key={c.name}>{c.name} ({c.weight}%)</li>)}</ul>
          <ul>{session.prepNotes.map((n, i) => <li key={i} className="muted">✓ {n}</li>)}</ul>
        </details>}
        <div className="mock-rules muted">Answer as you would in the real interview. No hints or feedback until the end.</div>
        <div className="mock-messages">
          {session.messages.map((m, i) => <div key={i} className={`mock-bubble ${m.role === "CANDIDATE" ? "me" : "them"}`}>
            {m.role === "INTERVIEWER" && <small>{session.persona?.name || "Interviewer"}{m.questionNumber ? ` · [${m.questionNumber}/${session.totalQuestions}]` : ""}</small>}
            <p>{m.content}</p>
          </div>)}
          {busy && <div className="mock-bubble them"><p className="muted">…</p></div>}
          <div ref={bottomRef} />
        </div>
        {session.paused ? <div className="empty"><strong>Interview paused</strong><p>Press Resume when you are ready.</p></div>
          : <form className="mock-input" onSubmit={e => { e.preventDefault(); send("ANSWER"); }}>
            <textarea rows="4" maxLength={4000} value={answer} disabled={busy} onChange={e => setAnswer(e.target.value)}
              onKeyDown={e => { if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) { e.preventDefault(); send("ANSWER"); } }}
              placeholder="Type your answer as you would say it. Ctrl + Enter to send." aria-label="Your answer" />
            <button className="button" type="submit" disabled={busy || !answer.trim()}>Send answer</button>
          </form>}
      </section>
      : <div className="split-layout">
        <form className="panel form-grid" onSubmit={start}>
          <Field label="Job title"><input name="jobTitle" required maxLength={128} value={setup.jobTitle} onChange={update} placeholder="e.g. Backend Engineering Intern" /></Field>
          <Field label="Level"><select name="level" value={setup.level} onChange={update}>{levels.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
          <Field label="Interview type"><select name="interviewType" value={setup.interviewType} onChange={update}>{types.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
          <Field label="Duration"><select name="durationMinutes" value={setup.durationMinutes} onChange={update}><option value="15">15 min · 5 questions</option><option value="30">30 min · 8 questions</option><option value="45">45 min · 12 questions</option></select></Field>
          <Field label="Interviewer style"><select name="style" value={setup.style} onChange={update}>{styles.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></Field>
          <Field label="Company (optional)"><input name="company" maxLength={128} value={setup.company} onChange={update} /></Field>
          <Field label="Job on AmiLingo (optional)" wide><select name="targetJobId" value={setup.targetJobId} onChange={update}><option value="">None</option>{jobs.map(job => <option key={job.id} value={job.id}>{job.companyName} · {job.positionTitle}</option>)}</select></Field>
          <Field label="Job posting (optional)" wide hint="Paste the job description for sharper questions"><textarea name="jobPosting" rows="4" maxLength={10000} value={setup.jobPosting} onChange={update} /></Field>
          <Field label="Your CV (optional)" wide hint="Paste your CV so the interviewer can probe your real experience"><textarea name="cv" rows="6" maxLength={12000} value={setup.cv} onChange={update} /></Field>
          <label className="field-wide"><input type="checkbox" checked={consent} onChange={e => setConsent(e.target.checked)} /> I understand my CV and answers will be sent to an AI service</label>
          <button className="button field-wide" type="submit" disabled={busy}>{busy ? "Preparing…" : "Start interview"}</button>
        </form>
        <section className="panel result-panel">
          <div className="section-title"><h2>Past reports</h2><span>Last {MAX_REPORTS}, stored in this browser</span></div>
          {state.reports.length ? <ul className="browser-list">{state.reports.map(r => <li key={r.id}>
            <button type="button" onClick={() => setViewReport(r)}><b>{r.report.score ?? "—"}/10 · {r.report.verdict}</b><span>{r.setup.jobTitle} · {new Date(r.createdAt).toLocaleDateString("en-GB", { day: "numeric", month: "short" })}</span></button>
            <button type="button" className="text-link" onClick={() => removeReport(r.id)}>Delete</button>
          </li>)}</ul> : <div className="result-placeholder"><span>Score · Verdict · Action plan</span><h2>No reports yet</h2><p>Finish an interview to get a scored report with quoted evidence and two answers rewritten.</p></div>}
        </section>
      </div>}
  </>;
}

function ReportView({ saved, onClose, onRetry }) {
  const r = saved.report;
  const tone = r.verdict === "Strong hire" || r.verdict === "Hire" ? "low" : r.verdict === "Borderline" ? "medium" : "high";
  const [showTranscript, setShowTranscript] = useState(false);
  return <section className="panel">
    <div className="page-actions"><button type="button" className="button ghost small" onClick={onClose}>← Back</button><button type="button" className="button secondary small" onClick={onRetry}>Retry with the same setup</button></div>
    <h2>{r.title}</h2>
    <p className="muted">{saved.setup.company || "No company given"} · {saved.setup.interviewType?.toLowerCase()} · {new Date(saved.createdAt).toLocaleDateString("en-GB")}</p>
    <div className={`risk-level ${tone}`}><strong>{r.score ?? "—"}/10</strong><span>{r.verdict}</span></div>
    <p>{r.verdictNote}</p>
    {r.competencyScores?.length > 0 && <section className="result-list"><h3>Scores</h3><div className="criteria">
      {r.competencyScores.map(c => <div key={c.name}><span><b>{c.name} · {c.weight}%</b><small>{c.note}</small></span><strong>{c.score ?? "n/a"}/10</strong></div>)}
    </div></section>}
    <Points title="What worked" items={r.strengths} />
    <Points title="What hurt you" items={r.weaknesses} />
    <section className="result-list"><h3>Red flags</h3>{r.redFlags?.length ? <ul>{r.redFlags.map((f, i) => <li key={i}>{f}</li>)}</ul> : <p className="muted">None.</p>}</section>
    {r.redoAnswers?.length > 0 && <section className="result-list"><h3>Two answers to redo</h3>{r.redoAnswers.map((a, i) => <article className="signal" key={i}>
      <b>{a.question}</b><p className="muted">You said: {a.youSaid}</p><p className="muted">Problem: {a.problem}</p><p><b>Stronger answer: </b>{a.strongerAnswer}</p>
    </article>)}</section>}
    {r.priorities?.length > 0 && <section className="result-list"><h3>Your 3 priorities before the real interview</h3><ol>{r.priorities.map((p, i) => <li key={i}>{p}</li>)}</ol></section>}
    {r.rematch && <p><b>{r.rematch}</b></p>}
    <button type="button" className="text-link" onClick={() => setShowTranscript(v => !v)}>{showTranscript ? "Hide transcript" : "Show transcript"}</button>
    {showTranscript && <div className="mock-messages">{saved.messages.map((m, i) => <div key={i} className={`mock-bubble ${m.role === "CANDIDATE" ? "me" : "them"}`}><p>{m.content}</p></div>)}</div>}
    <p className="disclaimer">{r.disclaimer}</p>
  </section>;
}

function Points({ title, items }) {
  return items?.length ? <section className="result-list"><h3>{title}</h3><ul>{items.map((p, i) => <li key={i}><b>{p.title}.</b> {p.evidence}{p.fix ? ` → ${p.fix}` : ""}</li>)}</ul></section> : null;
}
