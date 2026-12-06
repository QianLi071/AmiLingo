import { useMemo, useState } from "react";
import { loadPlanning, planningId, savePlanning } from "../planningStore";
import { Empty, Field, Notice, PageHeader } from "../ui";

const interestDirections = {
  TECHNOLOGY: ["Software and data", "Product technology", "Digital transformation"],
  BUSINESS: ["Business analysis", "Commercial strategy", "Management programmes"],
  CREATIVE: ["Brand and content", "Product design", "Customer experience"],
  PEOPLE: ["Human resources", "Client service", "Learning and development"],
  RESEARCH: ["Research and insights", "Policy analysis", "Risk and due diligence"],
  OPERATIONS: ["Operations management", "Supply chain", "Project coordination"]
};

export default function CareerPlannerPage() {
  const [plan, setPlan] = useState(() => loadPlanning(localStorage));
  const [assessment, setAssessment] = useState(plan.assessment);
  const [goal, setGoal] = useState({ title: "", targetDate: "", successMeasure: "" });
  const [review, setReview] = useState({ period: "", wins: "", evidence: "", challenges: "", nextStep: "" });
  const [message, setMessage] = useState("");
  const ready = assessment.interest && assessment.workStyle && assessment.priority;
  const suggestions = useMemo(() => ready ? buildSuggestions(assessment) : [], [assessment, ready]);
  const persist = next => { const saved = savePlanning(localStorage, next); setPlan(saved); return saved; };

  const saveAssessment = event => {
    event.preventDefault();
    persist({ ...plan, assessment });
    setMessage("Your career preferences were saved in this browser.");
  };
  const addGoal = event => {
    event.preventDefault();
    const next = { ...plan, goals: [...plan.goals, { ...goal, id: planningId("goal"), status: "NOT_STARTED", createdAt: new Date().toISOString() }] };
    persist(next); setGoal({ title: "", targetDate: "", successMeasure: "" }); setMessage("Internship goal added.");
  };
  const updateGoal = (id, status) => persist({ ...plan, goals: plan.goals.map(item => item.id === id ? { ...item, status } : item) });
  const removeGoal = id => persist({ ...plan, goals: plan.goals.filter(item => item.id !== id) });
  const addReview = event => {
    event.preventDefault();
    const next = { ...plan, reviews: [{ ...review, id: planningId("review"), createdAt: new Date().toISOString() }, ...plan.reviews] };
    persist(next); setReview({ period: "", wins: "", evidence: "", challenges: "", nextStep: "" }); setMessage("Review saved.");
  };

  return <>
    <PageHeader eyebrow="CAREER PLANNER" title="Turn preferences into a practical career plan"
      description="Explore direction options, set measurable internship goals and keep short evidence-based reviews." />
    <Notice>{message}</Notice>
    <div className="planner-layout">
      <form className="panel form-grid" onSubmit={saveAssessment}>
        <div className="field-wide"><span className="eyebrow">PREFERENCE CHECK</span><h2>What kind of work fits you?</h2><p className="muted">This is a planning aid, not a hiring prediction or a formal psychological assessment.</p></div>
        <Field label="Main interest"><select required value={assessment.interest} onChange={e => setAssessment({ ...assessment, interest: e.target.value })}><option value="">Choose one</option>{Object.keys(interestDirections).map(value => <option key={value} value={value}>{title(value)}</option>)}</select></Field>
        <Field label="Preferred work style"><select required value={assessment.workStyle} onChange={e => setAssessment({ ...assessment, workStyle: e.target.value })}><option value="">Choose one</option>{["ANALYTICAL","COLLABORATIVE","INDEPENDENT","FAST_PACED","STRUCTURED"].map(value => <option key={value} value={value}>{title(value)}</option>)}</select></Field>
        <Field label="Top career priority"><select required value={assessment.priority} onChange={e => setAssessment({ ...assessment, priority: e.target.value })}><option value="">Choose one</option>{["GROWTH","STABILITY","IMPACT","COMPENSATION","FLEXIBILITY"].map(value => <option key={value} value={value}>{title(value)}</option>)}</select></Field>
        <Field label="Preferred industry (optional)"><input value={assessment.industry} onChange={e => setAssessment({ ...assessment, industry: e.target.value })} placeholder="e.g. Financial services" /></Field>
        <Field label="Skills you want to use" wide><textarea rows="3" value={assessment.skills} onChange={e => setAssessment({ ...assessment, skills: e.target.value })} placeholder="e.g. Python, writing, research, public speaking" /></Field>
        <button className="button" type="submit">Save and view directions</button>
      </form>
      <section className="panel direction-panel"><span className="eyebrow">DIRECTION STARTING POINTS</span><h2>{ready ? "Paths worth exploring" : "Complete the preference check"}</h2>
        {ready ? <div className="direction-list">{suggestions.map((item, index) => <article key={item.title}><span>0{index + 1}</span><div><h3>{item.title}</h3><p>{item.reason}</p><small>{item.action}</small></div></article>)}</div> : <Empty title="No direction suggestions yet">Choose your interest, work style and priority to generate three starting points.</Empty>}
      </section>
    </div>

    <div className="planner-section"><div className="section-title"><div><span className="eyebrow">INTERNSHIP GOALS</span><h2>Define success before the internship starts</h2></div></div>
      <div className="planner-layout"><form className="panel form-grid single" onSubmit={addGoal}>
        <Field label="Goal"><input required value={goal.title} onChange={e => setGoal({ ...goal, title: e.target.value })} placeholder="e.g. Ship one analysis used by the team" /></Field>
        <Field label="Target date"><input type="date" required value={goal.targetDate} onChange={e => setGoal({ ...goal, targetDate: e.target.value })} /></Field>
        <Field label="Success evidence"><textarea required rows="3" value={goal.successMeasure} onChange={e => setGoal({ ...goal, successMeasure: e.target.value })} placeholder="What will prove that this goal is complete?" /></Field>
        <button className="button" type="submit">Add internship goal</button>
      </form><section className="stack">{plan.goals.map(item => <article className="panel goal-card" key={item.id}><div><h3>{item.title}</h3><time>{item.targetDate}</time><p>{item.successMeasure}</p></div><select aria-label={`Status for ${item.title}`} value={item.status} onChange={e => updateGoal(item.id, e.target.value)}>{["NOT_STARTED","IN_PROGRESS","ACHIEVED","PAUSED"].map(value => <option value={value} key={value}>{title(value)}</option>)}</select><button className="icon-button" aria-label={`Delete ${item.title}`} onClick={() => removeGoal(item.id)}>×</button></article>)}{!plan.goals.length && <Empty title="No internship goals yet">Add a goal with a deadline and visible evidence.</Empty>}</section></div>
    </div>

    <div className="planner-section"><div className="section-title"><div><span className="eyebrow">REVIEW TEMPLATE</span><h2>Capture evidence and decide the next step</h2></div></div>
      <div className="planner-layout"><form className="panel form-grid single" onSubmit={addReview}>
        <Field label="Review period"><input required value={review.period} onChange={e => setReview({ ...review, period: e.target.value })} placeholder="e.g. Week 2 · 3–9 July" /></Field>
        <Field label="Wins"><textarea required rows="2" value={review.wins} onChange={e => setReview({ ...review, wins: e.target.value })} /></Field>
        <Field label="Evidence"><textarea rows="2" value={review.evidence} onChange={e => setReview({ ...review, evidence: e.target.value })} placeholder="Feedback, numbers or deliverables" /></Field>
        <Field label="Challenges"><textarea rows="2" value={review.challenges} onChange={e => setReview({ ...review, challenges: e.target.value })} /></Field>
        <Field label="Next step"><textarea required rows="2" value={review.nextStep} onChange={e => setReview({ ...review, nextStep: e.target.value })} /></Field>
        <button className="button" type="submit">Save review</button>
      </form><section className="stack">{plan.reviews.map(item => <article className="panel review-card" key={item.id}><div className="card-title"><h3>{item.period}</h3><button className="icon-button" aria-label={`Delete review ${item.period}`} onClick={() => persist({ ...plan, reviews: plan.reviews.filter(value => value.id !== item.id) })}>×</button></div><b>Wins</b><p>{item.wins}</p>{item.evidence && <><b>Evidence</b><p>{item.evidence}</p></>}{item.challenges && <><b>Challenges</b><p>{item.challenges}</p></>}<b>Next step</b><p>{item.nextStep}</p></article>)}{!plan.reviews.length && <Empty title="No reviews yet">A short weekly review makes internship progress easier to explain later.</Empty>}</section></div>
    </div>
  </>;
}

function buildSuggestions(value) {
  const paths = interestDirections[value.interest] || [];
  return paths.map((path, index) => ({
    title: path,
    reason: `${title(value.workStyle)} work with an emphasis on ${title(value.priority).toLowerCase()}${value.industry ? ` in ${value.industry}` : ""}.`,
    action: index === 0 ? "Read five job descriptions and record the recurring skills." : index === 1 ? "Speak with one student, alumnus or practitioner in this area." : "Try a small project, case or internship task before committing."
  }));
}
function title(value) { return String(value || "").toLowerCase().replaceAll("_", " ").replace(/^./, character => character.toUpperCase()); }
