import { useCallback, useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatDate, formatError } from "../utils/formatError";

function seatsLabel(event) {
  if (event.seatsTotal == null && event.seatsLeft == null) return "Seats not published";
  if (event.seatsLeft == null) return `${event.seatsTotal} seats`;
  if (event.seatsTotal == null) return `${event.seatsLeft} seats left`;
  return `${event.seatsLeft} / ${event.seatsTotal} seats left`;
}

export default function ExamEventsPage() {
  const [events, setEvents] = useState([]);
  const [subscriptions, setSubscriptions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busyId, setBusyId] = useState(null);

  const load = useCallback(() => {
    setLoading(true);
    setError("");
    Promise.all([contestApi.events(), contestApi.subscriptions()])
      .then(([eventData, subscriptionData]) => {
        setEvents(eventData || []);
        setSubscriptions(subscriptionData || []);
      })
      .catch((err) => setError(formatError(err, "Unable to load exam sessions.")))
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const activeByEvent = new Map(
    subscriptions.filter((item) => item.active).map((item) => [String(item.eventId), item]),
  );

  const subscribe = (event) => {
    if (busyId) return;
    setBusyId(event.id);
    setError("");
    setNotice("");
    contestApi.subscribeEvent(event.id)
      .then(() => {
        setNotice(`Watching “${event.name}”. We will remind you when seats run low.`);
        load();
      })
      .catch((err) => setError(formatError(err, "Unable to subscribe to this session.")))
      .finally(() => setBusyId(null));
  };

  const unsubscribe = (subscription) => {
    if (busyId) return;
    setBusyId(subscription.id);
    setError("");
    setNotice("");
    contestApi.unsubscribeEvent(subscription.id)
      .then(() => {
        setNotice("Seat reminder removed.");
        load();
      })
      .catch((err) => setError(formatError(err, "Unable to remove the reminder.")))
      .finally(() => setBusyId(null));
  };

  const watched = subscriptions.filter((item) => item.active);
  const eventById = new Map(events.map((event) => [String(event.id), event]));

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">EXAM SEATS</span>
          <h1>Exam sessions & seat alerts</h1>
          <p>Track test dates, registration deadlines and remaining seats. We will remind you when seats run low.</p>
        </div>
        <a className="button ghost" href="#/calendar">View calendar</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      {watched.length > 0 && (
        <section className="panel">
          <h2>My seat alerts</h2>
          <div className="sub-list">
            {watched.map((subscription) => {
              const event = eventById.get(String(subscription.eventId));
              return (
                <article className="sub-card" key={subscription.id}>
                  <div>
                    <h3>{event ? event.name : `Session #${subscription.eventId}`}</h3>
                    <p>
                      {event
                        ? [event.examType, event.region].filter(Boolean).join(" · ")
                        : "Session details unavailable"}
                      {event ? ` · Test date ${formatDate(event.testDate)}` : ""}
                      {event ? ` · ${seatsLabel(event)}` : ""}
                    </p>
                  </div>
                  <button
                    type="button"
                    className="button ghost small"
                    onClick={() => unsubscribe(subscription)}
                    disabled={busyId === subscription.id}
                  >
                    {busyId === subscription.id ? "Working…" : "Stop watching"}
                  </button>
                </article>
              );
            })}
          </div>
        </section>
      )}

      {loading ? (
        <div className="empty"><strong>Loading exam sessions…</strong></div>
      ) : events.length === 0 ? (
        <div className="empty">
          <strong>No exam sessions published</strong>
          <p>New test dates will appear here once they are added.</p>
        </div>
      ) : (
        <div className="card-grid">
          {events.map((event) => {
            const subscription = activeByEvent.get(String(event.id));
            const lowSeats = event.seatsLeft != null && event.seatsLeft > 0
              && (event.seatsLeft <= 5 || (event.seatsTotal && event.seatsLeft <= event.seatsTotal * 0.1));
            return (
              <article className="event-card" key={event.id}>
                <div className="event-top">
                  <span className="tag">{event.examType || "Exam"}</span>
                  {lowSeats && <span className="pill warn">Few seats left</span>}
                </div>
                <h2>{event.name}</h2>
                <dl>
                  <div><dt>Region</dt><dd>{event.region || "—"}</dd></div>
                  <div><dt>Test date</dt><dd>{formatDate(event.testDate)}</dd></div>
                  <div><dt>Registration deadline</dt><dd>{formatDate(event.registrationDeadline)}</dd></div>
                  <div><dt>Seats</dt><dd>{seatsLabel(event)}</dd></div>
                </dl>
                {subscription ? (
                  <button
                    type="button"
                    className="button ghost"
                    onClick={() => unsubscribe(subscription)}
                    disabled={busyId === subscription.id}
                  >
                    {busyId === subscription.id ? "Working…" : "Watching · Stop alerts"}
                  </button>
                ) : (
                  <button
                    type="button"
                    className="button"
                    onClick={() => subscribe(event)}
                    disabled={busyId === event.id || (event.seatsLeft != null && event.seatsLeft <= 0)}
                  >
                    {busyId === event.id
                      ? "Working…"
                      : event.seatsLeft === 0
                        ? "No seats left"
                        : "Watch seat availability"}
                  </button>
                )}
              </article>
            );
          })}
        </div>
      )}
    </>
  );
}