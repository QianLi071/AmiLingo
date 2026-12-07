import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { categoryArt } from "../utils/categoryArt";
import { formatDate, formatError } from "../utils/formatError";

export default function MyRegistrationsPage() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [pendingId, setPendingId] = useState(null);

  useEffect(() => {
    let cancelled = false;
    contestApi.registrations()
      .then((data) => {
        if (!cancelled) setItems(data || []);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const cancel = (item) => {
    setPendingId(item.contestId);
    setError("");
    setNotice("");
    contestApi.cancelRegistration(item.contestId)
      .then(() => {
        setNotice(item.status === "PENDING"
          ? `Registration request cancelled for “${item.contestTitle}”.`
          : item.status === "WAITLIST"
            ? `You left the waitlist for “${item.contestTitle}”.`
            : `Registration cancelled for “${item.contestTitle}”.`);
        // Refresh from the server so the status list stays authoritative.
        return contestApi.registrations()
          .then((data) => setItems(data || []))
          .catch(() => setError("Cancelled successfully, but the list could not refresh. Please refresh manually."));
      })
      .catch((err) => setError(formatError(err, "Unable to cancel registration.")))
      .finally(() => setPendingId(null));
  };

  const activeCount = items.filter((item) => item.status === "REGISTERED").length;
  const waitlistCount = items.filter((item) => item.status === "WAITLIST").length;
  const pendingCount = items.filter((item) => item.status === "PENDING").length;

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">MY REGISTRATIONS</span>
          <h1>My registrations</h1>
          <p>
            All competitions you signed up for. Active registrations: {activeCount}
            {waitlistCount > 0 ? ` · Waitlisted: ${waitlistCount}` : ""}
            {pendingCount > 0 ? ` · Awaiting approval: ${pendingCount}` : ""}.
          </p>
        </div>
        <a className="button ghost" href="#/competitions">Browse competitions</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      {loading ? (
        <div className="empty"><strong>Loading registrations…</strong></div>
      ) : items.length === 0 ? (
        <div className="empty">
          <strong>No registrations yet</strong>
          <p>Pick a competition you like from the competition board.</p>
        </div>
      ) : (
        <div className="sub-list">
          {items.map((item) => {
            const active = item.status === "REGISTERED";
            const waitlisted = item.status === "WAITLIST";
            const awaiting = item.status === "PENDING";
            return (
              <article className="sub-card" key={item.id}>
                <img className="card-art" src={categoryArt(item.category)} alt="" aria-hidden="true" />
                <div>
                  <h3>{item.contestTitle}</h3>
                  <p>
                    {[item.category, item.organizer].filter(Boolean).join(" · ") || "Competition details unavailable"}
                    {` · Date ${formatDate(item.contestDate)}`}
                    {` · Deadline ${formatDate(item.registrationDeadline)}`}
                    {item.cancellationDeadline ? ` · Cancel by ${formatDate(item.cancellationDeadline)}` : ""}
                  </p>
                </div>
                <div className="sub-actions">
                  <span className={`pill ${active ? "" : awaiting || waitlisted ? "warn" : "off"}`}>
                    {active ? "Registered" : awaiting ? "Pending approval" : waitlisted ? "Waitlist" : "Cancelled"}
                  </span>
                  {(active || waitlisted || awaiting) && (
                    <button
                      className="button ghost"
                      onClick={() => cancel(item)}
                      disabled={pendingId === item.contestId}
                    >
                      {pendingId === item.contestId
                        ? "Working…"
                        : awaiting
                          ? "Cancel request"
                          : waitlisted ? "Leave waitlist" : "Cancel registration"}
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}
    </>
  );
}