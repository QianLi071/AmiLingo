import { useMemo, useState } from "react";
import { contestApi } from "../api";
import useContests from "../hooks/useContests";
import { formatDate, formatError } from "../utils/formatError";

export default function CompetitionsPage({ profile }) {
  const { items, loading, error, setError, refresh } = useContests();
  const [notice, setNotice] = useState("");
  const [keyword, setKeyword] = useState("");
  const [category, setCategory] = useState("ALL");
  const [pendingId, setPendingId] = useState(null);

  const categories = useMemo(
    () => Array.from(new Set(items.map((item) => item.category).filter(Boolean))),
    [items]
  );

  const visible = useMemo(() => {
    const text = keyword.trim().toLowerCase();
    return items.filter((item) => {
      if (category !== "ALL" && item.category !== category) return false;
      if (!text) return true;
      return [item.title, item.organizer, item.location, item.category]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(text));
    });
  }, [items, keyword, category]);

  const isStudent = profile?.role !== "TEACHER";

  const toggleRegistration = (item) => {
    setPendingId(item.id);
    setError("");
    setNotice("");
    const cancelling = item.registeredByMe;
    const action = cancelling
      ? contestApi.cancelRegistration(item.id)
      : contestApi.register(item.id);
    action
      .then(() => {
        setNotice(
          cancelling
            ? `Registration cancelled for “${item.title}”.`
            : `Registered for “${item.title}”. Please note the schedule.`
        );
        // Refresh from the server so counts and flags stay authoritative.
        return refresh({ silent: true });
      })
      .catch((err) => setError(formatError(err, "Action failed. Please try again.")))
      .finally(() => setPendingId(null));
  };

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">CONTEST · COMPETITIONS</span>
          <h1>{isStudent ? "Discover competitions and sign up" : "Competition updates and registrations"}</h1>
          <p>
            {isStudent
              ? "Browse competitions posted by schools and organizations, register for the ones you like, and cancel anytime."
              : "See published competitions and live registration counts. Open “My competitions” to manage the ones you posted."}
          </p>
        </div>
        <button className="button ghost" onClick={() => refresh()} disabled={loading}>
          Refresh
        </button>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      <div className="toolbar">
        <input
          type="search"
          placeholder="Search by title, organizer, or location"
          value={keyword}
          onChange={(event) => setKeyword(event.target.value)}
        />
        <select value={category} onChange={(event) => setCategory(event.target.value)}>
          <option value="ALL">All categories</option>
          {categories.map((value) => (
            <option key={value} value={value}>{value}</option>
          ))}
        </select>
        <span className="count">{visible.length} competition{visible.length === 1 ? "" : "s"}</span>
      </div>

      {loading ? (
        <div className="empty"><strong>Loading competitions…</strong></div>
      ) : visible.length === 0 ? (
        <div className="empty">
          <strong>No matching competitions</strong>
          <p>{items.length === 0 ? "Check back later, or ask a teacher to publish one." : "Try a different keyword or category."}</p>
        </div>
      ) : (
        <div className="card-grid">
          {visible.map((item) => {
            const status = statusOf(item);
            const pending = pendingId === item.id;
            return (
              <article className="event-card" key={item.id}>
                <div className="event-top">
                  <span className="tag">{item.category || "General"}</span>
                  <span className={`pill ${status.cls}`}>{status.text}</span>
                </div>
                <h2>{item.title}</h2>
                <p className="desc">{item.description || "No description provided."}</p>
                <dl>
                  <div><dt>Organizer</dt><dd>{item.organizer || "—"}</dd></div>
                  <div><dt>Location</dt><dd>{item.location || "—"}</dd></div>
                  <div><dt>Date</dt><dd>{formatDate(item.contestDate)}</dd></div>
                  <div><dt>Deadline</dt><dd>{formatDate(item.registrationDeadline)}</dd></div>
                  <div>
                    <dt>Registered</dt>
                    <dd>{item.capacity == null ? `${item.registeredCount}` : `${item.registeredCount} / ${item.capacity}`}</dd>
                  </div>
                  <div><dt>Contact</dt><dd>{item.contact || "—"}</dd></div>
                </dl>
                <a className="detail-link" href={`#/competition?id=${item.id}`}>Read full report →</a>
                <div className="card-foot">
                  <span className="count">
                    Hosted by: {item.createdByName}
                    {item.mine ? " (you)" : ""}
                  </span>
                  {isStudent ? (
                    item.registeredByMe ? (
                      <button className="button ghost" onClick={() => toggleRegistration(item)} disabled={pending}>
                        {pending ? "Working…" : "Cancel registration"}
                      </button>
                    ) : (
                      <button
                        className="button"
                        onClick={() => toggleRegistration(item)}
                        disabled={pending || item.deadlinePassed || item.full}
                      >
                        {pending
                          ? "Registering…"
                          : item.deadlinePassed
                            ? "Registration closed"
                            : item.full
                              ? "Full"
                              : "Register now"}
                      </button>
                    )
                  ) : (
                    <a className="button ghost" href="#/mine">Manage my competitions</a>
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

function statusOf(item) {
  if (item.deadlinePassed) return { text: "Registration closed", cls: "off" };
  if (item.full) return { text: "Full", cls: "warn" };
  return { text: "Open", cls: "" };
}