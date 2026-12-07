import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatError } from "../utils/formatError";

const AWARD_LABELS = {
  GOLD: "Gold Award",
  SILVER: "Silver Award",
  BRONZE: "Bronze Award",
  HONORABLE: "Honorable Mention",
  PARTICIPATION: "Participation",
};

export default function LeaderboardPanel({ item }) {
  const [entries, setEntries] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError("");
    contestApi.leaderboard(item.id)
      .then((data) => {
        if (!cancelled) setEntries(data || []);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "Unable to load the leaderboard."));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [item.id, item.resultsPublished]);

  return (
    <section className="detail-section">
      <h2>Leaderboard</h2>
      <p className="section-hint">Ranked by the average score from all judges.</p>
      {error && <div className="notice danger" role="alert">{error}</div>}
      {loading ? (
        <p className="count">Loading leaderboard…</p>
      ) : entries.length === 0 ? (
        <p className="count">
          {item.resultsPublished
            ? "No submissions have been ranked yet."
            : "Results will appear here after the organizer publishes them."}
        </p>
      ) : (
        <div className="leaderboard-list">
          {entries.map((entry) => (
            <div className="leaderboard-row" key={entry.submissionId}>
              <span className="rank">#{entry.rank}</span>
              <div>
                <b>{entry.title}</b>
                <small>{entry.teamName ? `Team ${entry.teamName}` : entry.ownerName}</small>
              </div>
              <span className="score">
                {entry.award && (
                  <span className="pill">{AWARD_LABELS[entry.award] || entry.award}</span>
                )}
                {entry.scoreCount === 0 ? "Not scored" : `${entry.averageScore}/100`}
                {entry.scoreCount > 0 && (
                  <small>{entry.scoreCount} judge{entry.scoreCount === 1 ? "" : "s"}</small>
                )}
              </span>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}