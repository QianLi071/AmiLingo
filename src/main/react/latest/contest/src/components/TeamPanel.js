import { useCallback, useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatDateTime, formatError } from "../utils/formatError";

const STATUS_LABELS = {
  FORMING: "Forming",
  PENDING: "Pending approval",
  APPROVED: "Approved",
  REJECTED: "Rejected",
  CANCELLED: "Cancelled",
};

function statusClass(status) {
  if (status === "APPROVED") return "";
  if (status === "REJECTED" || status === "CANCELLED") return "off";
  return "warn";
}

export default function TeamPanel({ profile, item, onRefresh }) {
  const isTeacher = profile?.role === "TEACHER";
  const [team, setTeam] = useState(null);
  const [teams, setTeams] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);
  const [name, setName] = useState("");
  const [invite, setInvite] = useState("");

  const load = useCallback(() => {
    setLoading(true);
    setError("");
    const action = isTeacher
      ? contestApi.teams(item.id).then((data) => setTeams(data || []))
      : contestApi.myTeam(item.id).then((data) => setTeam(data));
    action
      .catch((err) => setError(formatError(err, "Unable to load team information.")))
      .finally(() => setLoading(false));
  }, [isTeacher, item.id]);

  useEffect(() => {
    load();
  }, [load]);

  const run = (action, successMessage) => {
    if (busy) return;
    setBusy(true);
    setError("");
    setNotice("");
    action
      .then(() => {
        setNotice(successMessage);
        load();
        if (onRefresh) onRefresh();
      })
      .catch((err) => setError(formatError(err, "Team action failed.")))
      .finally(() => setBusy(false));
  };

  const createTeam = (event) => {
    event.preventDefault();
    if (!name.trim()) {
      setError("Please enter a team name.");
      return;
    }
    run(contestApi.createTeam(item.id, name.trim()), "Team created. Share the invite code with your teammates.");
  };

  const joinTeam = (event) => {
    event.preventDefault();
    if (!invite.trim()) {
      setError("Please enter an invite code.");
      return;
    }
    run(contestApi.joinTeam(invite.trim()), "You joined the team.");
  };

  const leaveTeam = () => {
    if (!team) return;
    const confirmed = window.confirm(`Leave team “${team.name}”? Your registration will be cancelled.`);
    if (!confirmed) return;
    run(contestApi.leaveTeam(team.id), "You left the team.");
  };

  const reviewTeam = (entry, approve) => {
    const action = approve ? contestApi.approveTeam(entry.id) : contestApi.rejectTeam(entry.id);
    run(action, approve ? `Approved “${entry.name}”.` : `Rejected “${entry.name}”.`);
  };

  const removeMember = (member) => {
    if (!team) return;
    const confirmed = window.confirm(`Remove ${member.displayName} from the team?`);
    if (!confirmed) return;
    run(contestApi.removeTeamMember(team.id, member.userId), `Removed ${member.displayName}.`);
  };

  return (
    <section className="detail-section">
      <h2>Team registration</h2>
      <p className="section-hint">
        Each team can have up to {item.maxTeamSize || 4} members. The team captain manages the roster
        and is the only member who can submit the team&apos;s work.
      </p>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      {loading ? (
        <p className="count">Loading teams…</p>
      ) : isTeacher ? (
        teams.length === 0 ? (
          <p className="count">No teams have been formed yet.</p>
        ) : (
          teams.map((entry) => (
            <article className="judging-card" key={entry.id}>
              <div className="judging-head">
                <div>
                  <b>{entry.name}</b>
                  <span className={`pill ${statusClass(entry.status)}`}>
                    {STATUS_LABELS[entry.status] || entry.status}
                  </span>
                  <p className="count">
                    {entry.memberCount}/{entry.maxTeamSize} members · Captain {entry.captainName}
                  </p>
                </div>
                {entry.status !== "REJECTED" && entry.status !== "CANCELLED" && (
                  <div className="card-actions">
                    <button
                      type="button"
                      className="button small"
                      onClick={() => reviewTeam(entry, true)}
                      disabled={busy}
                    >
                      {entry.status === "APPROVED" ? "Approve new members" : "Approve team"}
                    </button>
                    <button
                      type="button"
                      className="button ghost small"
                      onClick={() => reviewTeam(entry, false)}
                      disabled={busy}
                    >
                      Reject team
                    </button>
                  </div>
                )}
              </div>
              <ul className="member-list">
                {entry.members.map((member) => (
                  <li key={member.userId}>
                    <span>
                      <b>{member.displayName}</b>
                      {member.captain ? " · Captain" : ""}
                      {member.username ? ` · ${member.username}` : ""}
                    </span>
                    <span className="count">{formatDateTime(member.joinedAt)}</span>
                  </li>
                ))}
              </ul>
            </article>
          ))
        )
      ) : team ? (
        <div className="team-card">
          <div className="team-head">
            <div>
              <b>{team.name}</b>
              <span className={`pill ${statusClass(team.status)}`}>
                {STATUS_LABELS[team.status] || team.status}
              </span>
            </div>
            <div className="card-actions">
              <span className="invite-code" title="Share this code with teammates">{team.inviteCode}</span>
              <button type="button" className="button ghost small" onClick={leaveTeam} disabled={busy}>
                Leave team
              </button>
            </div>
          </div>
          <p className="count">
            {team.memberCount}/{team.maxTeamSize} members · Captain {team.captainName}
          </p>
          <ul className="member-list">
            {team.members.map((member) => (
              <li key={member.userId}>
                <span>
                  <b>{member.displayName}</b>
                  {member.captain ? " · Captain" : ""}
                </span>
                <span className="card-actions">
                  <span className="count">{formatDateTime(member.joinedAt)}</span>
                  {profile?.userId === team.captainUserId && !member.captain && (
                    <button
                      type="button"
                      className="button ghost small"
                      onClick={() => removeMember(member)}
                      disabled={busy}
                    >
                      Remove
                    </button>
                  )}
                </span>
              </li>
            ))}
          </ul>
          {team.status === "PENDING" && (
            <p className="count">Your team is awaiting organizer approval.</p>
          )}
          {team.status === "APPROVED" && (
            <p className="count">Your team is approved. The captain can submit the team&apos;s work below.</p>
          )}
        </div>
      ) : (
        <div className="sub-grid">
          <form className="team-card" onSubmit={createTeam}>
            <b>Create a team</b>
            <span className="count">You become the captain and are registered automatically.</span>
            <div className="inline-form">
              <input
                value={name}
                onChange={(event) => setName(event.target.value)}
                placeholder="Team name"
                maxLength={100}
                disabled={busy}
              />
              <button className="button small" type="submit" disabled={busy}>
                {busy ? "Working…" : "Create team"}
              </button>
            </div>
          </form>
          <form className="team-card" onSubmit={joinTeam}>
            <b>Join with an invite code</b>
            <span className="count">Ask your captain for the 8-character team code.</span>
            <div className="inline-form">
              <input
                value={invite}
                onChange={(event) => setInvite(event.target.value.toUpperCase())}
                placeholder="Invite code"
                maxLength={16}
                disabled={busy}
              />
              <button className="button ghost small" type="submit" disabled={busy}>
                {busy ? "Working…" : "Join team"}
              </button>
            </div>
          </form>
        </div>
      )}
    </section>
  );
}