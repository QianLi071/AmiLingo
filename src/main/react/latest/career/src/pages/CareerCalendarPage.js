import { useMemo, useState } from "react";
import { addCalendarEvent, calendarTypes, loadCalendar, removeCalendarEvent } from "../calendarStore";
import { loadPlanning, planningId, savePlanning } from "../planningStore";
import { Empty, Field, Notice, PageHeader } from "../ui";

const today = isoDate(new Date());
const emptyDraft = { date: today, type: "CAREER_TALK", title: "", company: "", notes: "" };
const emptyDestination = { company: "", role: "", status: "CONSIDERING", date: today, notes: "" };

export default function CareerCalendarPage() {
  const [month, setMonth] = useState(() => startOfMonth(new Date()));
  const [selectedDate, setSelectedDate] = useState(today);
  const [manual, setManual] = useState(() => loadCalendar(localStorage));
  const [draft, setDraft] = useState(emptyDraft);
  const [plan, setPlan] = useState(() => loadPlanning(localStorage));
  const [destination, setDestination] = useState(emptyDestination);
  const [message, setMessage] = useState("");
  const imported = useMemo(() => importedDeadlineEvents(plan.destinations), [plan.destinations]);
  const events = useMemo(() => [...manual, ...imported].sort(eventOrder), [manual, imported]);
  const reminders = useMemo(() => reminderSummary(events), [events]);
  const cells = useMemo(() => monthCells(month), [month]);
  const selectedEvents = events.filter(event => event.date === selectedDate);
  const monthKey = month.toISOString().slice(0, 7);
  const monthCount = events.filter(event => event.date.startsWith(monthKey)).length;

  const chooseDate = date => {
    setSelectedDate(date);
    setDraft(value => ({ ...value, date }));
    const parsed = parseIso(date);
    if (parsed.getMonth() !== month.getMonth() || parsed.getFullYear() !== month.getFullYear()) setMonth(startOfMonth(parsed));
  };
  const add = event => {
    event.preventDefault();
    try {
      setManual(addCalendarEvent(localStorage, draft));
      setSelectedDate(draft.date);
      setMonth(startOfMonth(parseIso(draft.date)));
      setDraft(value => ({ ...emptyDraft, date: value.date }));
      setMessage("Event saved in this browser.");
    } catch (error) {
      setMessage(error.message);
    }
  };
  const remove = id => {
    if (!window.confirm("Delete this calendar event?")) return;
    setManual(removeCalendarEvent(localStorage, id));
    setMessage("Event deleted.");
  };
  const persistPlan = next => { const saved = savePlanning(localStorage, next); setPlan(saved); };
  const addDestination = event => {
    event.preventDefault();
    persistPlan({ ...plan, destinations: [...plan.destinations, { ...destination, id: planningId("destination"), createdAt: new Date().toISOString() }] });
    setDestination({ ...emptyDestination, date: destination.date });
    setMessage("Final destination status saved.");
  };

  return <>
    <PageHeader eyebrow="CAREER CALENDAR" title="See every important date at a glance"
      description="Plan career talks, written tests and interviews. Application and signing deadlines from your trackers appear automatically." />
    <Notice>{message}</Notice>
    <section className="calendar-reminders" aria-label="Upcoming reminders">
      <Reminder label="Overdue" count={reminders.overdue.length} tone="late" items={reminders.overdue} />
      <Reminder label="Today" count={reminders.today.length} tone="today" items={reminders.today} />
      <Reminder label="Next 7 days" count={reminders.upcoming.length} tone="soon" items={reminders.upcoming} />
    </section>
    <div className="calendar-layout">
      <section className="panel calendar-panel">
        <div className="calendar-toolbar">
          <div><span>{monthCount} events this month</span><h2>{month.toLocaleDateString("en-GB", { month: "long", year: "numeric" })}</h2></div>
          <div><button className="button ghost small" onClick={() => setMonth(addMonths(month, -1))}>← Previous</button><button className="button ghost small" onClick={() => { setMonth(startOfMonth(new Date())); chooseDate(today); }}>Today</button><button className="button ghost small" onClick={() => setMonth(addMonths(month, 1))}>Next →</button></div>
        </div>
        <div className="calendar-weekdays">{["Sun","Mon","Tue","Wed","Thu","Fri","Sat"].map(day => <span key={day}>{day}</span>)}</div>
        <div className="calendar-grid">{cells.map(cell => {
          const dayEvents = events.filter(event => event.date === cell.iso);
          return <button type="button" key={cell.iso} onClick={() => chooseDate(cell.iso)}
            className={["calendar-day", cell.current ? "" : "outside", cell.iso === today ? "today" : "", cell.iso === selectedDate ? "selected" : ""].filter(Boolean).join(" ")}
            aria-label={`${cell.iso}, ${dayEvents.length} events`}>
            <span>{cell.date.getDate()}</span>
            <div className="calendar-day-events">{dayEvents.slice(0, 3).map(event => <i className={`calendar-dot ${event.type.toLowerCase()}`} key={event.id} title={`${calendarTypes[event.type]}: ${event.title}`}/>)}</div>
            {dayEvents.length > 3 && <small>+{dayEvents.length - 3}</small>}
          </button>;
        })}</div>
      </section>

      <aside className="calendar-side stack">
        <section className="panel"><div className="section-title"><div><span className="eyebrow">SELECTED DATE</span><h2>{formatSelected(selectedDate)}</h2></div><span>{selectedEvents.length} events</span></div>
          <div className="calendar-agenda">{selectedEvents.map(event => <article key={event.id} className={`calendar-event ${event.type.toLowerCase()}`}>
            <div><i>{calendarTypes[event.type]}</i><b>{event.title}</b>{event.company && <span>{event.company}</span>}{event.notes && <p>{event.notes}</p>}</div>
            {!event.readOnly && <button className="icon-button" aria-label={`Delete ${event.title}`} onClick={() => remove(event.id)}>×</button>}
          </article>)}{!selectedEvents.length && <Empty title="No events on this date">Select another day or add an event.</Empty>}</div>
        </section>
        <form className="panel form-grid single" onSubmit={add}><h2>Add an event</h2>
          <Field label="Date"><input type="date" required value={draft.date} onChange={e => setDraft({ ...draft, date: e.target.value })}/></Field>
          <Field label="Event type"><select value={draft.type} onChange={e => setDraft({ ...draft, type: e.target.value })}>{Object.entries(calendarTypes).map(([value, label]) => <option value={value} key={value}>{label}</option>)}</select></Field>
          <Field label="Event title"><input required maxLength="160" value={draft.title} onChange={e => setDraft({ ...draft, title: e.target.value })} placeholder="e.g. Product case interview"/></Field>
          <Field label="Company (optional)"><input maxLength="128" value={draft.company} onChange={e => setDraft({ ...draft, company: e.target.value })}/></Field>
          <Field label="Notes (optional)"><textarea rows="3" maxLength="1000" value={draft.notes} onChange={e => setDraft({ ...draft, notes: e.target.value })}/></Field>
          <button className="button" type="submit">Add to calendar</button>
        </form>
      </aside>
    </div>
    <div className="planner-section"><div className="section-title"><div><span className="eyebrow">FINAL DESTINATION</span><h2>Keep your decision and signing status visible</h2></div></div>
      <div className="planner-layout"><form className="panel form-grid single" onSubmit={addDestination}>
        <Field label="Company"><input required value={destination.company} onChange={e => setDestination({ ...destination, company: e.target.value })}/></Field>
        <Field label="Role"><input required value={destination.role} onChange={e => setDestination({ ...destination, role: e.target.value })}/></Field>
        <Field label="Status"><select value={destination.status} onChange={e => setDestination({ ...destination, status: e.target.value })}>{["CONSIDERING","OFFER_RECEIVED","SIGNED","DECLINED","WITHDRAWN","STARTED"].map(value => <option value={value} key={value}>{statusLabel(value)}</option>)}</select></Field>
        <Field label="Decision or start date"><input type="date" required value={destination.date} onChange={e => setDestination({ ...destination, date: e.target.value })}/></Field>
        <Field label="Notes"><textarea rows="3" value={destination.notes} onChange={e => setDestination({ ...destination, notes: e.target.value })}/></Field>
        <button className="button" type="submit">Save destination status</button>
      </form><section className="stack">{plan.destinations.map(item => <article className="panel destination-card" key={item.id}><div><span>{statusLabel(item.status)}</span><h3>{item.company} · {item.role}</h3><time>{item.date}</time>{item.notes && <p>{item.notes}</p>}</div><button className="icon-button" aria-label={`Delete ${item.company} destination`} onClick={() => persistPlan({ ...plan, destinations: plan.destinations.filter(value => value.id !== item.id) })}>×</button></article>)}{!plan.destinations.length && <Empty title="No destination status yet">Record an offer decision, signing date or confirmed start.</Empty>}</section></div>
    </div>
  </>;
}

function importedDeadlineEvents(destinations) {
  const applications = window.CareerApplicationStore?.load(localStorage) || [];
  const offers = window.CareerOfferStore?.load(localStorage)?.offers || [];
  return [
    ...applications.filter(item => item.deadline).map(item => ({ id: `application-${item.id}`, date: item.deadline, type: "APPLICATION_DEADLINE", title: item.positionTitle || "Application deadline", company: item.companyName || "", notes: "Imported from Application Tracker", readOnly: true })),
    ...offers.filter(item => item.deadline).map(item => ({ id: `offer-${item.id}`, date: item.deadline, type: "SIGNING_DEADLINE", title: item.positionTitle || "Signing deadline", company: item.companyName || "", notes: "Imported from Offer Scorecard", readOnly: true })),
    ...(destinations || []).filter(item => item.date).map(item => ({ id: `destination-${item.id}`, date: item.date, type: "DESTINATION", title: `${statusLabel(item.status)} · ${item.role}`, company: item.company, notes: item.notes || "Saved final destination status", readOnly: true }))
  ];
}

function Reminder({ label, count, tone, items }) {
  return <article className={`reminder-card ${tone}`}><span>{label}</span><strong>{count}</strong>{items.slice(0, 2).map(item => <small key={item.id}>{item.date} · {item.title}</small>)}</article>;
}
function reminderSummary(events) {
  const base = parseIso(today);
  const groups = { overdue: [], today: [], upcoming: [] };
  events.forEach(event => {
    const days = Math.round((parseIso(event.date) - base) / 86400000);
    if (days < 0) groups.overdue.push(event);
    else if (days === 0) groups.today.push(event);
    else if (days <= 7) groups.upcoming.push(event);
  });
  return groups;
}
function statusLabel(value) { return String(value || "").toLowerCase().replaceAll("_", " ").replace(/^./, character => character.toUpperCase()); }

function monthCells(month) {
  const first = startOfMonth(month);
  const start = new Date(first.getFullYear(), first.getMonth(), 1 - first.getDay());
  return Array.from({ length: 42 }, (_, index) => {
    const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + index);
    return { date, iso: isoDate(date), current: date.getMonth() === first.getMonth() };
  });
}
function startOfMonth(date) { return new Date(date.getFullYear(), date.getMonth(), 1); }
function addMonths(date, amount) { return new Date(date.getFullYear(), date.getMonth() + amount, 1); }
function isoDate(date) { return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2,"0")}-${String(date.getDate()).padStart(2,"0")}`; }
function parseIso(value) { const [year, month, day] = value.split("-").map(Number); return new Date(year, month - 1, day); }
function formatSelected(value) { return parseIso(value).toLocaleDateString("en-GB", { weekday: "long", day: "numeric", month: "long", year: "numeric" }); }
function eventOrder(a, b) { return a.date.localeCompare(b.date) || a.title.localeCompare(b.title); }
