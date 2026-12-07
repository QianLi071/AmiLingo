import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatDate, formatDateTime, formatError } from "../utils/formatError";

export default function MyContestsPage() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [expandedId, setExpandedId] = useState(null);
  const [contestants, setContestants] = useState({});
  const [contestantErrors, setContestantErrors] = useState({});
  const [pendingId, setPendingId] = useState(null);

  useEffect(() => {
    let cancelled = false;
    contestApi.myCompetitions()
      .then((data) => {
        if (!cancelled) setItems(data || []);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "Unable to load your competitions."));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const loadContestants = (item, force = false) => {
    if (!force && contestants[item.id]) return;
    setPendingId(item.id);
    setContestantErrors((map) => ({ ...map, [item.id]: "" }));
    contestApi.contestants(item.id)
      .then((list) => setContestants((map) => ({ ...map, [item.id]: list || [] })))
      .catch((err) => setContestantErrors((map) => ({
        ...map,
        [item.id]: formatError(err, "Unable to load the registrant list."),
      })))
      .finally(() => setPendingId(null));
  };

  const toggleContestants = (item) => {
    if (expandedId === item.id) {
      setExpandedId(null);
      return;
    }
    setExpandedId(item.id);
    loadContestants(item);
  };

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">MY COMPETITIONS</span>
          <h1>My competitions</h1>
          <p>See how many students registered for each competition and expand to view the list.</p>
        </div>
        <a className="button ghost" href="#/publish">Publish new competition</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}

      {loading ? (
        <div className="empty"><strong>Loading competitions…</strong></div>
      ) : items.length === 0 ? (
        <div className="empty">
          <strong>No competitions published yet</strong>
          <p>Use “Publish new competition” in the top right to create your first one.</p>
        </div>
      ) : (
        <div className="sub-list">
          {items.map((item) => {
            const expanded = expandedId === item.id;
            const list = contestants[item.id];
            return (
              <article className="sub-card column" key={item.id}>
                <div className="sub-main">
                  <div>
                    <h3>
                      {item.title}
                      <span className="tag inline">{item.category || "General"}</span>
                    </h3>
                    <p>
                      {`Date ${formatDate(item.contestDate)}`}
                      {` · Deadline ${formatDate(item.registrationDeadline)}`}
                      {` · Registered ${item.registeredCount}${item.capacity == null ? "" : ` / ${item.capacity}`}`}
                    </p>
                  </div>
                  <button className="button ghost" onClick={() => toggleContestants(item)} disabled={pendingId === item.id}>
                    {pendingId === item.id
                      ? "Loading…"
                      : expanded
                        ? "Hide list"
                        : `View registrants (${item.registeredCount})`}
                  </button>
                </div>

                {expanded && (
                  <div className="contestant-list">
                    <div className="contestant-head">
                      <span className="count">Registrants</span>
                      <button
                        type="button"
                        className="button ghost small"
                        onClick={() => loadContestants(item, true)}
                        disabled={pendingId === item.id}
                      >
                        {pendingId === item.id ? "Loading…" : "Refresh list"}
                      </button>
                    </div>
                    {pendingId === item.id && !list && <p className="count">Loading registrants…</p>}
                    {contestantErrors[item.id] && (
                      <p className="danger-text" role="alert">{contestantErrors[item.id]}</p>
                    )}
                    {list && list.length === 0 && <p className="count">No students have registered yet.</p>}
                    {list && list.map((student) => (
                      <div className="contestant" key={student.userId}>
                        <span>
                          <b>{student.displayName}</b>
                          {student.username ? ` · ${student.username}` : ""}
                        </span>
                        <span className="count">{formatDateTime(student.registeredAt)}</span>
                      </div>
                    ))}
                  </div>
                )}
              </article>
            );
          })}
        </div>
      )}
    </>
  );
}