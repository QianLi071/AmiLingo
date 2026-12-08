import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { categoryArt } from "../utils/categoryArt";
import { formatDate, formatDateTime, formatError } from "../utils/formatError";

export default function MyContestsPage() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [expandedId, setExpandedId] = useState(null);
  const [contestants, setContestants] = useState({});
  const [contestantErrors, setContestantErrors] = useState({});
  const [pendingId, setPendingId] = useState(null);
  const [busyId, setBusyId] = useState(null);
  const [actingOn, setActingOn] = useState("");
  const [notice, setNotice] = useState("");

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

  const toggleOpen = (item) => {
    if (busyId) return;
    setBusyId(item.id);
    setError("");
    setNotice("");
    const action = item.status === "CLOSED"
      ? contestApi.reopenCompetition(item.id)
      : contestApi.closeCompetition(item.id);
    action
      .then((updated) => {
        setItems((list) => list.map((entry) => (entry.id === updated.id ? updated : entry)));
        setNotice(item.status === "CLOSED" ? "Registration reopened." : "Registration closed.");
      })
      .catch((err) => setError(formatError(err, "Unable to update registration status.")))
      .finally(() => setBusyId(null));
  };

  const remove = (item) => {
    if (busyId) return;
    const confirmed = window.confirm(`Remove “${item.title}”? Students will no longer see it.`);
    if (!confirmed) return;
    setBusyId(item.id);
    setError("");
    setNotice("");
    contestApi.removeCompetition(item.id)
      .then(() => {
        setItems((list) => list.map((entry) => (
          entry.id === item.id ? { ...entry, status: "CANCELLED" } : entry
        )));
        setNotice("Competition removed.");
      })
      .catch((err) => setError(formatError(err, "Unable to remove the competition.")))
      .finally(() => setBusyId(null));
  };

  const exportCsv = (item) => {
    if (busyId) return;
    setBusyId(item.id);
    setError("");
    setNotice("");
    contestApi.exportRegistrants(item.id)
      .then((blob) => {
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = `registrants-${item.id}.csv`;
        document.body.appendChild(link);
        link.click();
        link.remove();
        URL.revokeObjectURL(url);
        setNotice("Registrants exported.");
      })
      .catch((err) => setError(formatError(err, "Unable to export registrants.")))
      .finally(() => setBusyId(null));
  };

  const publish = (item) => {
    if (busyId) return;
    setBusyId(item.id);
    setError("");
    setNotice("");
    contestApi.publishCompetition(item.id)
      .then((updated) => {
        setItems((list) => list.map((entry) => (entry.id === updated.id ? updated : entry)));
        setNotice("Competition published. Students can now register.");
      })
      .catch((err) => setError(formatError(err, "Unable to publish the competition.")))
      .finally(() => setBusyId(null));
  };

  const reviewRegistration = (item, student, approve) => {
    if (actingOn) return;
    const key = `${item.id}:${student.userId}`;
    setActingOn(key);
    setError("");
    setNotice("");
    const action = approve
      ? contestApi.approveRegistration(item.id, student.userId)
      : contestApi.rejectRegistration(item.id, student.userId);
    action
      .then((updated) => {
        setContestants((map) => ({
          ...map,
          [item.id]: (map[item.id] || [])
            .filter((entry) => !(entry.userId === updated.userId && updated.status === "CANCELLED"))
            .map((entry) => (entry.userId === updated.userId ? updated : entry)),
        }));
        setItems((list) => list.map((entry) => {
          if (entry.id !== item.id) return entry;
          if (student.status !== "PENDING") return entry;
          if (updated.status === "REGISTERED") {
            return { ...entry, registeredCount: entry.registeredCount + 1 };
          }
          if (updated.status === "WAITLIST") {
            return { ...entry, waitlistCount: entry.waitlistCount + 1 };
          }
          return entry;
        }));
        setNotice(approve
          ? `Approved ${student.displayName}.`
          : `Declined ${student.displayName}.`);
      })
      .catch((err) => setError(formatError(err, "Unable to update the registration request.")))
      .finally(() => setActingOn(""));
  };

  const statusLabel = (item) => {
    if (item.status === "CANCELLED") return { text: "Removed", cls: "off" };
    if (item.status === "DRAFT") return { text: "Draft", cls: "warn" };
    if (item.ended) return { text: "Ended", cls: "off" };
    if (item.status === "CLOSED") return { text: "Registration closed", cls: "warn" };
    return { text: "Open", cls: "" };
  };

  return (
    <>
      <header className="page-header" data-tour="my-competitions-header">
        <div>
          <span className="eyebrow">MY COMPETITIONS</span>
          <h1>My competitions</h1>
          <p>See how many students registered for each competition and expand to view the list.</p>
        </div>
        <a className="button ghost" href="#/publish">Publish new competition</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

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
                <img className="card-art" src={categoryArt(item.category)} alt="" aria-hidden="true" />
                <div className="sub-main">
                  <div>
                    <h3>
                      {item.title}
                      <span className="tag inline">{item.category || "General"}</span>
                      <span className={`pill ${statusLabel(item).cls}`}>{statusLabel(item).text}</span>
                    </h3>
                    <p>
                      {`Date ${formatDate(item.contestDate)}`}
                      {` · Deadline ${formatDate(item.registrationDeadline)}`}
                      {` · Registered ${item.registeredCount}${item.capacity == null ? "" : ` / ${item.capacity}`}`}
                      {item.waitlistCount > 0 ? ` · Waitlist ${item.waitlistCount}` : ""}
                    </p>
                  </div>
                  <div className="sub-actions">
                    <a className="button ghost small" href={`#/publish?id=${item.id}`}>Edit</a>
                    {item.status === "DRAFT" && (
                      <button className="button small" onClick={() => publish(item)} disabled={busyId === item.id}>
                        {busyId === item.id ? "Working…" : "Publish"}
                      </button>
                    )}
                    {(item.status === "PUBLISHED" || item.status === "CLOSED") && (
                      <button className="button ghost small" onClick={() => toggleOpen(item)} disabled={busyId === item.id}>
                        {busyId === item.id ? "Working…" : item.status === "CLOSED" ? "Reopen" : "Close registration"}
                      </button>
                    )}
                    {item.status !== "CANCELLED" && (
                      <button className="button ghost small" onClick={() => remove(item)} disabled={busyId === item.id}>
                        Remove
                      </button>
                    )}
                    <button className="button ghost small" onClick={() => toggleContestants(item)} disabled={pendingId === item.id}>
                      {pendingId === item.id
                        ? "Loading…"
                        : expanded
                          ? "Hide list"
                          : `View registrants (${item.registeredCount})`}
                    </button>
                    <button className="button ghost small" onClick={() => exportCsv(item)} disabled={busyId === item.id}>
                      Export CSV
                    </button>
                  </div>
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
                    {list && list.map((student) => {
                      const key = `${item.id}:${student.userId}`;
                      const label = student.status === "PENDING"
                        ? "Pending approval"
                        : student.status === "WAITLIST"
                          ? "Waitlist"
                          : "Registered";
                      return (
                        <div className="contestant" key={student.userId}>
                          <span>
                            <b>{student.displayName}</b>
                            {student.username ? ` · ${student.username}` : ""}
                            <span className={`pill ${student.status === "REGISTERED" ? "" : "warn"}`}>
                              {label}
                            </span>
                          </span>
                          <span className="card-actions">
                            {student.status === "PENDING" && (
                              <>
                                <button
                                  type="button"
                                  className="button small"
                                  onClick={() => reviewRegistration(item, student, true)}
                                  disabled={Boolean(actingOn)}
                                >
                                  {actingOn === key ? "Working…" : "Approve"}
                                </button>
                                <button
                                  type="button"
                                  className="button ghost small"
                                  onClick={() => reviewRegistration(item, student, false)}
                                  disabled={Boolean(actingOn)}
                                >
                                  Decline
                                </button>
                              </>
                            )}
                            <span className="count">{formatDateTime(student.registeredAt)}</span>
                          </span>
                        </div>
                      );
                    })}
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