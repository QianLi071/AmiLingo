import { useEffect, useMemo, useState } from "react";
import { contestApi } from "../api";
import { formatDate, formatError } from "../utils/formatError";

const WEEKDAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

const TYPE_LABELS = {
  CONTEST: "Competition",
  REGISTRATION: "Registration deadline",
  CANCELLATION: "Cancellation deadline",
  EXAM: "Exam session",
  EXAM_DEADLINE: "Exam registration deadline",
};

function pad(value) {
  return String(value).padStart(2, "0");
}

function isoDate(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

function todayIso() {
  return isoDate(new Date());
}

function buildEntries(competitions, events) {
  const entries = [];
  (competitions || []).forEach((item) => {
    if (item.contestDate) {
      entries.push({
        key: `contest-${item.id}`,
        date: item.contestDate,
        type: "CONTEST",
        title: item.title,
        meta: [item.category, item.location].filter(Boolean).join(" · "),
        contestId: item.id,
      });
    }
    if (item.registrationDeadline) {
      entries.push({
        key: `reg-${item.id}`,
        date: item.registrationDeadline,
        type: "REGISTRATION",
        title: `Registration closes: ${item.title}`,
        meta: item.organizer || "",
        contestId: item.id,
      });
    }
    if (item.cancellationDeadline) {
      entries.push({
        key: `cancel-${item.id}`,
        date: item.cancellationDeadline,
        type: "CANCELLATION",
        title: `Cancellation deadline: ${item.title}`,
        meta: item.organizer || "",
        contestId: item.id,
      });
    }
  });
  (events || []).forEach((event) => {
    if (event.testDate) {
      entries.push({
        key: `exam-${event.id}`,
        date: event.testDate,
        type: "EXAM",
        title: event.name,
        meta: [event.examType, event.region].filter(Boolean).join(" · "),
      });
    }
    if (event.registrationDeadline) {
      entries.push({
        key: `exam-reg-${event.id}`,
        date: event.registrationDeadline,
        type: "EXAM_DEADLINE",
        title: `Exam registration closes: ${event.name}`,
        meta: event.examType || "",
      });
    }
  });
  return entries.sort((a, b) => a.date.localeCompare(b.date));
}

function icsText(value) {
  return String(value || "").replace(/[\\;,]/g, (match) => `\\${match}`).replace(/[\r\n]+/g, " ");
}

function buildCalendarFile(entries) {
  const stamp = new Date().toISOString().replace(/[-:]/g, "").split(".")[0] + "Z";
  const lines = [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//AmiLingo//Contest Calendar//EN",
    "CALSCALE:GREGORIAN",
  ];
  entries.forEach((entry) => {
    lines.push(
      "BEGIN:VEVENT",
      `UID:${entry.key}@amilingo`,
      `DTSTAMP:${stamp}`,
      `DTSTART;VALUE=DATE:${entry.date.replaceAll("-", "")}`,
      `SUMMARY:${icsText(entry.title)}`,
      `DESCRIPTION:${icsText(TYPE_LABELS[entry.type] || entry.type)} ${icsText(entry.meta)}`,
      "END:VEVENT",
    );
  });
  lines.push("END:VCALENDAR");
  return lines.join("\r\n");
}

export default function CalendarPage() {
  const [competitions, setCompetitions] = useState([]);
  const [events, setEvents] = useState([]);
  const [cursor, setCursor] = useState(() => {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), 1);
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    Promise.all([contestApi.competitions(), contestApi.events()])
      .then(([competitionData, eventData]) => {
        if (cancelled) return;
        setCompetitions(competitionData || []);
        setEvents(eventData || []);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "Unable to load the contest calendar."));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const entries = useMemo(() => buildEntries(competitions, events), [competitions, events]);
  const byDate = useMemo(() => {
    const map = new Map();
    entries.forEach((entry) => {
      const list = map.get(entry.date) || [];
      list.push(entry);
      map.set(entry.date, list);
    });
    return map;
  }, [entries]);

  const cells = useMemo(() => {
    const first = new Date(cursor.getFullYear(), cursor.getMonth(), 1);
    const offset = (first.getDay() + 6) % 7;
    const days = new Date(cursor.getFullYear(), cursor.getMonth() + 1, 0).getDate();
    const result = [];
    for (let index = 0; index < offset; index += 1) result.push(null);
    for (let day = 1; day <= days; day += 1) {
      result.push(new Date(cursor.getFullYear(), cursor.getMonth(), day));
    }
    while (result.length % 7 !== 0) result.push(null);
    return result;
  }, [cursor]);

  const upcoming = useMemo(
    () => entries.filter((entry) => entry.date >= todayIso()).slice(0, 8),
    [entries],
  );

  const shiftMonth = (delta) => {
    setCursor((current) => new Date(current.getFullYear(), current.getMonth() + delta, 1));
  };

  const downloadCalendar = () => {
    if (entries.length === 0) return;
    const blob = new Blob([buildCalendarFile(entries)], { type: "text/calendar;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = "amiligo-contest-calendar.ics";
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  };

  const monthLabel = new Intl.DateTimeFormat("en-US", {
    year: "numeric",
    month: "long",
  }).format(cursor);

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">CONTEST CALENDAR</span>
          <h1>Competition calendar</h1>
          <p>Competition dates, registration deadlines and exam sessions in one schedule.</p>
        </div>
        <button className="button ghost" type="button" onClick={downloadCalendar} disabled={entries.length === 0}>
          Export all (.ics)
        </button>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}

      {loading ? (
        <div className="empty"><strong>Loading calendar…</strong></div>
      ) : (
        <div className="calendar-layout">
          <section className="calendar-card">
            <div className="calendar-head">
              <div className="calendar-nav">
                <button type="button" className="button ghost small" onClick={() => shiftMonth(-1)}>←</button>
                <b>{monthLabel}</b>
                <button type="button" className="button ghost small" onClick={() => shiftMonth(1)}>→</button>
              </div>
              <button
                type="button"
                className="button ghost small"
                onClick={() => {
                  const now = new Date();
                  setCursor(new Date(now.getFullYear(), now.getMonth(), 1));
                }}
              >
                Today
              </button>
            </div>

            <div className="calendar-grid" role="grid" aria-label={`${monthLabel} contest calendar`}>
              {WEEKDAYS.map((day) => (
                <div className="calendar-weekday" key={day} role="columnheader">{day}</div>
              ))}
              {cells.map((date, index) => {
                if (!date) return <div className="calendar-cell empty-cell" key={`empty-${index}`} />;
                const iso = isoDate(date);
                const list = byDate.get(iso) || [];
                const isToday = iso === todayIso();
                return (
                  <div className={`calendar-cell ${isToday ? "today" : ""}`} key={iso}>
                    <span className="calendar-day">{date.getDate()}</span>
                    <div className="calendar-events">
                      {list.slice(0, 3).map((entry) => (
                        <a
                          key={entry.key}
                          className={`cal-chip ${entry.type.toLowerCase()}`}
                          href={entry.contestId ? `#/competition?id=${entry.contestId}` : undefined}
                          title={`${TYPE_LABELS[entry.type]}: ${entry.title}`}
                        >
                          {entry.title}
                        </a>
                      ))}
                      {list.length > 3 && <span className="cal-more">+{list.length - 3} more</span>}
                    </div>
                  </div>
                );
              })}
            </div>

            <div className="calendar-legend">
              <span><i className="dot contest" /> Competition</span>
              <span><i className="dot registration" /> Registration deadline</span>
              <span><i className="dot cancellation" /> Cancellation</span>
              <span><i className="dot exam" /> Exam session</span>
            </div>
          </section>

          <aside className="calendar-side">
            <h2>Upcoming</h2>
            {upcoming.length === 0 ? (
              <p className="count">No upcoming dates. Check back after new competitions are published.</p>
            ) : (
              <ul className="deadline-list">
                {upcoming.map((entry) => (
                  <li key={entry.key}>
                    {entry.contestId ? (
                      <a href={`#/competition?id=${entry.contestId}`}>
                        <time>{formatDate(entry.date)}</time>
                        <b>{entry.title}</b>
                        <span>{TYPE_LABELS[entry.type]}{entry.meta ? ` · ${entry.meta}` : ""}</span>
                      </a>
                    ) : (
                      <div>
                        <time>{formatDate(entry.date)}</time>
                        <b>{entry.title}</b>
                        <span>{TYPE_LABELS[entry.type]}{entry.meta ? ` · ${entry.meta}` : ""}</span>
                      </div>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </aside>
        </div>
      )}
    </>
  );
}