import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { categoryArt } from "../utils/categoryArt";
import { formatDate, formatError } from "../utils/formatError";
import TeamPanel from "../components/TeamPanel";
import SubmissionPanel from "../components/SubmissionPanel";
import LeaderboardPanel from "../components/LeaderboardPanel";

function isJoined(item) {
  return Boolean(item.registeredByMe || item.waitlistedByMe || item.myRegistrationStatus === "PENDING");
}

function icsDate(value) {
  return value.replaceAll("-", "");
}

function buildCalendarFile(item) {
  const stamp = new Date().toISOString().replace(/[-:]/g, "").split(".")[0] + "Z";
  const details = [item.organizer, item.location, item.contact].filter(Boolean).join(" · ");
  return [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//AmiLingo//Contest//EN",
    "BEGIN:VEVENT",
    `UID:contest-${item.id}@amilingo`,
    `DTSTAMP:${stamp}`,
    `DTSTART;VALUE=DATE:${icsDate(item.contestDate)}`,
    `SUMMARY:${item.title.replace(/[\r\n]+/g, " ")}`,
    `LOCATION:${(item.location || "").replace(/[\r\n]+/g, " ")}`,
    `DESCRIPTION:${details.replace(/[\r\n]+/g, " ")}`,
    "END:VEVENT",
    "END:VCALENDAR",
  ].join("\r\n");
}

export default function CompetitionDetailPage({ profile, contestId }) {
  const [item, setItem] = useState(null);
  const [related, setRelated] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [pending, setPending] = useState(false);
  const [now, setNow] = useState(Date.now());

  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 60_000);
    return () => clearInterval(timer);
  }, []);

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

  const itemId = item?.id;
  useEffect(() => {
    if (!itemId) return undefined;
    let cancelled = false;
    contestApi.relatedCompetitions(itemId)
      .then((list) => {
        if (!cancelled) setRelated(list || []);
      })
      .catch(() => {
        // Related competitions are optional.
      });
    return () => {
      cancelled = true;
    };
  }, [itemId]);

  const isStudent = profile?.role !== "TEACHER";

  const refresh = () => {
    contestApi.competition(contestId)
      .then((data) => setItem(data))
      .catch(() => {
        // Keep the current view if a background refresh fails.
      });
  };

  const toggleRegistration = () => {
    if (!item || pending) return;
    const cancelling = isJoined(item);
    const wasPending = item.myRegistrationStatus === "PENDING";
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
            ? wasPending
              ? "Registration request cancelled."
              : item.waitlistedByMe
                ? "You left the waitlist."
                : "Registration cancelled."
            : data.myRegistrationStatus === "PENDING"
              ? "Request submitted. The organizer will review your registration."
              : data.waitlistedByMe
                ? "The competition is full. You are on the waitlist."
                : "Registered successfully. Please note the schedule."
        );
      })
      .catch((err) => setError(formatError(err, "Action failed. Please try again.")))
      .finally(() => setPending(false));
  };

  const share = async () => {
    if (!item) return;
    const url = window.location.href;
    if (navigator.share) {
      try {
        await navigator.share({ title: item.title, url });
        return;
      } catch (_error) {
        // Fall back to copying the link.
      }
    }
    try {
      await navigator.clipboard.writeText(url);
      setNotice("Link copied to clipboard.");
    } catch (_error) {
      window.prompt("Copy this link", url);
    }
  };

  const downloadCalendar = () => {
    if (!item?.contestDate) return;
    const blob = new Blob([buildCalendarFile(item)], { type: "text/calendar;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `${item.title.replace(/[^a-z0-9]+/gi, "-").toLowerCase()}.ics`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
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

  const closed = item.ended || item.deadlinePassed || item.status !== "PUBLISHED";
  const remainingDays = item.registrationDeadline
    ? Math.ceil((new Date(`${item.registrationDeadline}T23:59:59`) - now) / 86_400_000)
    : null;
  const countdown = item.ended
    ? "Competition ended"
    : item.status !== "PUBLISHED"
      ? "Registration closed"
      : remainingDays == null
        ? "Open until full"
        : remainingDays < 0
          ? "Registration closed"
          : remainingDays === 0
            ? "Closes today"
            : `Closes in ${remainingDays} day${remainingDays === 1 ? "" : "s"}`;
  const body = item.article || item.description || "No report has been published for this competition yet.";
  const paragraphs = body.split(/\n{2,}/).filter((text) => text.trim());
  const fillPercent = item.capacity
    ? Math.min(100, Math.round((item.registeredCount / item.capacity) * 100))
    : null;

  return (
    <>
      <a className="back-link" href="#/competitions">← Back to competitions</a>

      <header className="detail-hero">
        <img className="card-art detail-art" src={categoryArt(item.category)} alt="" aria-hidden="true" />
        <div className="detail-topline">
          <span className="tag">{item.category || "General"}</span>
          <span className={`countdown ${closed ? "off" : ""}`} role="status" aria-live="polite">{countdown}</span>
        </div>
        <h1>{item.title}</h1>
        <p className="detail-summary">{item.description || "No summary provided."}</p>

        <div className="detail-meta">
          <div><span>Organizer</span><b>{item.organizer || "—"}</b></div>
          <div><span>Location</span><b>{item.location || "—"}</b></div>
          <div><span>Competition date</span><b>{formatDate(item.contestDate)}</b></div>
          <div><span>Registration deadline</span><b>{formatDate(item.registrationDeadline)}</b></div>
          <div><span>Cancellation deadline</span><b>{formatDate(item.cancellationDeadline || item.registrationDeadline)}</b></div>
          <div><span>Registration mode</span><b>{item.registrationMode === "TEAM" ? `Team (up to ${item.maxTeamSize || 4})` : "Individual"}</b></div>
          <div><span>Submission deadline</span><b>{formatDate(item.submissionDeadline)}</b></div>
          <div><span>Contact</span><b>{item.contact || "—"}</b></div>
        </div>

        <div className="capacity">
          <div className="capacity-bar">
            <span style={{ width: `${fillPercent == null ? 0 : fillPercent}%` }} />
          </div>
          <span className="count">
            {item.capacity == null
              ? `${item.registeredCount} registered · no capacity limit`
              : `${item.registeredCount} / ${item.capacity} registered`}
            {item.waitlistCount > 0 ? ` · ${item.waitlistCount} on waitlist` : ""}
          </span>
        </div>

        {item.status === "CANCELLED" && (
          <div className="notice danger" role="alert">This competition has been removed by the organizer.</div>
        )}
        {item.status === "DRAFT" && item.mine && (
          <div className="notice" role="status">
            Draft preview: students cannot see this competition until you publish it.
          </div>
        )}
        {item.status === "CLOSED" && (
          <div className="notice" role="status">Registration for this competition is closed.</div>
        )}
        {item.ended && (
          <div className="notice" role="status">This competition has ended.</div>
        )}
        {item.myRegistrationStatus === "PENDING" && (
          <div className="notice" role="status">
            Your registration request is awaiting organizer approval.
          </div>
        )}
        {error && <div className="notice danger" role="alert">{error}</div>}
        {notice && <div className="notice" role="status">{notice}</div>}

        <div className="detail-actions" data-tour="detail-actions">
          <span className="count">Hosted by: {item.createdByName}</span>
          <div className="detail-buttons" data-tour="register-action">
            <button className="button ghost small" type="button" onClick={share}>Share</button>
            <button
              className="button ghost small"
              type="button"
              onClick={downloadCalendar}
              disabled={!item.contestDate}
            >
              Add to calendar
            </button>
            {isStudent ? (
              item.registrationMode === "TEAM" ? (
                <span className="count">
                  {isJoined(item)
                    ? "You are registered with a team. Manage your team below."
                    : "Team registration — create or join a team below."}
                </span>
              ) : isJoined(item) ? (
                <button className="button ghost" onClick={toggleRegistration} disabled={pending}>
                  {pending
                    ? "Working…"
                    : item.myRegistrationStatus === "PENDING"
                      ? "Cancel request"
                      : item.waitlistedByMe
                        ? "Leave waitlist"
                        : "Cancel registration"}
                </button>
              ) : (
                <button
                  className="button"
                  onClick={toggleRegistration}
                  disabled={pending || closed}
                >
                  {pending
                    ? "Registering…"
                    : item.ended
                      ? "Competition ended"
                      : closed
                        ? "Registration closed"
                        : item.full
                          ? "Join waitlist"
                          : item.requiresApproval
                            ? "Request to join"
                            : "Register now"}
                </button>
              )
            ) : (
              <a className="button ghost" href="#/mine">Manage my competitions</a>
            )}
          </div>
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

      {item.registrationMode === "TEAM" && (
        <TeamPanel profile={profile} item={item} onRefresh={refresh} />
      )}

      <SubmissionPanel profile={profile} item={item} onRefresh={refresh} />

      <LeaderboardPanel item={item} />

      {related.length > 0 && (
        <section className="related">
          <h2>Related competitions</h2>
          <div className="related-grid">
            {related.map((entry) => (
              <a className="related-card" key={entry.id} href={`#/competition?id=${entry.id}`}>
                <img className="card-art" src={categoryArt(entry.category)} alt="" aria-hidden="true" />
                <span className="tag">{entry.category || "General"}</span>
                <b>{entry.title}</b>
                <span className="count">{formatDate(entry.contestDate)} · {entry.organizer || "—"}</span>
              </a>
            ))}
          </div>
        </section>
      )}
    </>
  );
}