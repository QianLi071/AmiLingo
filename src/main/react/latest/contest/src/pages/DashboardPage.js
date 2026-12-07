import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatDate, formatError } from "../utils/formatError";

const STATUS_LABELS = {
  REGISTERED: "Registered",
  PENDING: "Pending approval",
  WAITLIST: "Waitlist",
  CANCELLED: "Cancelled",
};

function StatCard({ label, value, hint }) {
  return (
    <article className="stat-card">
      <span>{label}</span>
      <b>{value}</b>
      {hint && <em>{hint}</em>}
    </article>
  );
}

function UpcomingList({ items }) {
  return (
    <section className="panel">
      <h2>Upcoming dates</h2>
      {items.length === 0 ? (
        <p className="count">No upcoming dates.</p>
      ) : (
        <ul className="deadline-list">
          {items.map((entry) => (
            <li key={`${entry.type}-${entry.contestId}-${entry.date}`}>
              <a href={`#/competition?id=${entry.contestId}`}>
                <time>{formatDate(entry.date)}</time>
                <b>{entry.title}</b>
                <span>{entry.type === "CONTEST" ? "Competition date" : "Registration deadline"}</span>
              </a>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

export default function DashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    contestApi.dashboard()
      .then((result) => {
        if (!cancelled) setData(result);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "Unable to load the contest dashboard."));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  if (loading) {
    return <div className="empty"><strong>Loading dashboard…</strong></div>;
  }

  if (!data) {
    return (
      <>
        <div className="notice danger" role="alert">{error || "Dashboard unavailable."}</div>
        <a className="button ghost" href="#/competitions">Back to competitions</a>
      </>
    );
  }

  const isTeacher = data.role === "TEACHER";

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">CONTEST DASHBOARD</span>
          <h1>{isTeacher ? "Organizer dashboard" : "My contest overview"}</h1>
          <p>
            {isTeacher
              ? "Registration funnel, capacity usage and submission activity across your competitions."
              : "Your registrations, deadlines and submissions at a glance."}
          </p>
        </div>
        <a className="button ghost" href={isTeacher ? "#/mine" : "#/competitions"}>
          {isTeacher ? "Manage competitions" : "Browse competitions"}
        </a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}

      <section className="stats-grid">
        {isTeacher ? (
          <>
            <StatCard label="Competitions" value={data.totalCompetitions} hint="Published by you" />
            <StatCard label="Contestants" value={data.totalContestants} hint="Registered + pending + waitlist" />
            <StatCard label="Confirmed" value={data.activeRegistrations} hint="Registered" />
            <StatCard label="Submissions" value={data.totalSubmissions} hint="Work submitted" />
          </>
        ) : (
          <>
            <StatCard label="Active" value={data.activeRegistrations} hint="Confirmed registrations" />
            <StatCard label="Pending" value={data.pendingRegistrations} hint="Awaiting approval" />
            <StatCard label="Waitlist" value={data.waitlistRegistrations} hint="Waiting for a spot" />
            <StatCard label="Submissions" value={data.totalSubmissions} hint="Work submitted" />
          </>
        )}
      </section>

      {isTeacher ? (
        <section className="panel">
          <h2>Registration funnel</h2>
          {data.competitions.length === 0 ? (
            <p className="count">You have not published any competitions yet.</p>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Competition</th>
                    <th>Date</th>
                    <th>Registered</th>
                    <th>Pending</th>
                    <th>Waitlist</th>
                    <th>Capacity</th>
                  </tr>
                </thead>
                <tbody>
                  {data.competitions.map((row) => (
                    <tr key={row.id}>
                      <td>
                        <a href={`#/competition?id=${row.id}`}>{row.title}</a>
                        <span className={`pill ${row.status === "PUBLISHED" ? "" : "warn"}`}>{row.status}</span>
                      </td>
                      <td>{formatDate(row.contestDate)}</td>
                      <td>{row.registered}</td>
                      <td>{row.pending}</td>
                      <td>{row.waitlist}</td>
                      <td className="capacity-cell">
                        {row.capacity == null ? "Unlimited" : `${row.registered} / ${row.capacity}`}
                        {row.capacity != null && (
                          <span className="capacity-bar">
                            <span style={{ width: `${row.fillPercent}%` }} />
                          </span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      ) : (
        <section className="panel">
          <h2>My registrations</h2>
          {data.registrations.length === 0 ? (
            <p className="count">No registrations yet. Pick a competition from the board.</p>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Competition</th>
                    <th>Category</th>
                    <th>Competition date</th>
                    <th>Deadline</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {data.registrations.map((row) => (
                    <tr key={row.contestId}>
                      <td><a href={`#/competition?id=${row.contestId}`}>{row.title}</a></td>
                      <td>{row.category || "General"}</td>
                      <td>{formatDate(row.contestDate)}</td>
                      <td>{formatDate(row.registrationDeadline)}</td>
                      <td>
                        <span className={`pill ${
                          row.status === "REGISTERED" ? "" : row.status === "CANCELLED" ? "off" : "warn"
                        }`}>
                          {STATUS_LABELS[row.status] || row.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}

      <UpcomingList items={data.upcoming} />
    </>
  );
}