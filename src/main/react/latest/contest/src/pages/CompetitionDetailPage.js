import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatDate, formatError } from "../utils/formatError";

export default function CompetitionDetailPage({ profile, contestId }) {
  const [item, setItem] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [pending, setPending] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError("");
    contestApi.competition(contestId)
      .then((data) => {
        if (!cancelled) setItem(data);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "Unable to load this competition."));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [contestId]);

  const isStudent = profile?.role !== "TEACHER";

  const toggleRegistration = () => {
    if (!item || pending) return;
    const cancelling = item.registeredByMe;
    setPending(true);
    setError("");
    setNotice("");
    const action = cancelling
      ? contestApi.cancelRegistration(item.id)
      : contestApi.register(item.id);
    action
      .then(() => contestApi.competition(contestId))
      .then((data) => {
        setItem(data);
        setNotice(
          cancelling
            ? "Registration cancelled."
            : "Registered successfully. Please note the schedule."
        );
      })
      .catch((err) => setError(formatError(err, "Action failed. Please try again.")))
      .finally(() => setPending(false));
  };

  if (loading) {
    return <div className="empty"><strong>Loading competition…</strong></div>;
  }

  if (!item) {
    return (
      <>
        <a className="back-link" href="#/competitions">← Back to competitions</a>
        <div className="notice danger" role="alert">{error || "Competition not found."}</div>
      </>
    );
  }

  const closed = item.deadlinePassed;
  const full = item.full;
  const body = item.article || item.description || "No report has been published for this competition yet.";
  const paragraphs = body.split(/\n{2,}/).filter((text) => text.trim());

  return (
    <>
      <a className="back-link" href="#/competitions">← Back to competitions</a>

      <header className="detail-hero">
        <span className="tag">{item.category || "General"}</span>
        <h1>{item.title}</h1>
        <p className="detail-summary">{item.description || "No summary provided."}</p>

        <div className="detail-meta">
          <div><span>Organizer</span><b>{item.organizer || "—"}</b></div>
          <div><span>Location</span><b>{item.location || "—"}</b></div>
          <div><span>Competition date</span><b>{formatDate(item.contestDate)}</b></div>
          <div><span>Registration deadline</span><b>{formatDate(item.registrationDeadline)}</b></div>
          <div>
            <span>Registered</span>
            <b>{item.capacity == null ? item.registeredCount : `${item.registeredCount} / ${item.capacity}`}</b>
          </div>
          <div><span>Contact</span><b>{item.contact || "—"}</b></div>
        </div>

        {error && <div className="notice danger" role="alert">{error}</div>}
        {notice && <div className="notice" role="status">{notice}</div>}

        <div className="detail-actions">
          <span className="count">Hosted by: {item.createdByName}</span>
          {isStudent ? (
            item.registeredByMe ? (
              <button className="button ghost" onClick={toggleRegistration} disabled={pending}>
                {pending ? "Working…" : "Cancel registration"}
              </button>
            ) : (
              <button
                className="button"
                onClick={toggleRegistration}
                disabled={pending || closed || full}
              >
                {pending ? "Registering…" : closed ? "Registration closed" : full ? "Full" : "Register now"}
              </button>
            )
          ) : (
            <a className="button ghost" href="#/mine">Manage my competitions</a>
          )}
        </div>
      </header>

      <article className="detail-card">
        <span className="eyebrow">FULL REPORT</span>
        <div className="detail-article">
          {paragraphs.map((text, index) => (
            <p key={index}>{text}</p>
          ))}
        </div>
      </article>
    </>
  );
}