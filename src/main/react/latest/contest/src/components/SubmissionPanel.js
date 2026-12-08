import { useCallback, useEffect, useRef, useState } from "react";
import { contestApi } from "../api";
import { formatDateTime, formatError } from "../utils/formatError";
import {
  isAttachmentsLocked,
  isDeadlinePassed,
  isScoringLocked,
} from "../utils/contestLocks";

const AWARD_LABELS = {
  GOLD: "Gold Award",
  SILVER: "Silver Award",
  BRONZE: "Bronze Award",
  HONORABLE: "Honorable Mention",
  PARTICIPATION: "Participation",
};

const AWARD_OPTIONS = ["", "GOLD", "SILVER", "BRONZE", "HONORABLE", "PARTICIPATION"];

function formatFileSize(size) {
  if (size == null) return "";
  if (size < 1024) return `${size} B`;
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`;
  return `${(size / (1024 * 1024)).toFixed(1)} MB`;
}

export default function SubmissionPanel({ profile, item, onRefresh }) {
  const isTeacher = profile?.role === "TEACHER";
  const [submission, setSubmission] = useState(null);
  const [submissions, setSubmissions] = useState([]);
  const [form, setForm] = useState({ title: "", content: "", link: "" });
  const [scores, setScores] = useState({});
  const [awards, setAwards] = useState({});
  const [teacherJudges, setTeacherJudges] = useState({});
  const [judgeInputs, setJudgeInputs] = useState({});
  const [files, setFiles] = useState([]);
  const [teacherFiles, setTeacherFiles] = useState({});
  const [uploading, setUploading] = useState(false);
  const fileInputRef = useRef(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);

  const deadlinePassed = isDeadlinePassed(item.submissionDeadline);
  const scoringLocked = isScoringLocked(item);
  const attachmentsLocked = isAttachmentsLocked(item);

  const load = useCallback(() => {
    setLoading(true);
    setError("");
    if (isTeacher) {
      contestApi.submissions(item.id)
        .then((data) => {
          const list = data || [];
          setSubmissions(list);
          const initial = {};
          const initialAwards = {};
          list.forEach((entry) => {
            initial[entry.id] = {
              contentScore: entry.myContentScore ?? "",
              creativityScore: entry.myCreativityScore ?? "",
              expressionScore: entry.myExpressionScore ?? "",
              comment: entry.myComment || "",
            };
            initialAwards[entry.id] = entry.award || "";
          });
          setScores(initial);
          setAwards(initialAwards);
          Promise.all(list.map((entry) => contestApi.submissionFiles(entry.id)
            .then((items) => [entry.id, items || []])
            .catch(() => [entry.id, []])))
            .then((pairs) => setTeacherFiles(Object.fromEntries(pairs)));
          if (item.mine) {
            Promise.all(list.map((entry) => contestApi.submissionJudges(entry.id)
              .then((items) => [entry.id, items || []])
              .catch(() => [entry.id, []])))
              .then((pairs) => setTeacherJudges(Object.fromEntries(pairs)));
          }
        })
        .catch((err) => setError(formatError(err, "Unable to load submissions.")))
        .finally(() => setLoading(false));
      return;
    }
    contestApi.mySubmission(item.id)
      .then((data) => {
        setSubmission(data);
        if (data) {
          setForm({
            title: data.title || "",
            content: data.content || "",
            link: data.link || "",
          });
          contestApi.submissionFiles(data.id)
            .then((items) => setFiles(items || []))
            .catch(() => setFiles([]));
        }
      })
      .catch((err) => setError(formatError(err, "Unable to load your submission.")))
      .finally(() => setLoading(false));
  }, [isTeacher, item.id, item.mine]);

  useEffect(() => {
    load();
  }, [load]);

  

  const update = (key) => (event) => {
    setForm((current) => ({ ...current, [key]: event.target.value }));
  };

  const submitWork = (event) => {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError("");
    setNotice("");
    contestApi.submitWork(item.id, {
      title: form.title.trim(),
      content: form.content,
      link: form.link.trim(),
    })
      .then((data) => {
        setSubmission(data);
        setNotice("Your work has been saved.");
      })
      .catch((err) => setError(formatError(err, "Unable to submit your work.")))
      .finally(() => setBusy(false));
  };

  const saveScore = (event, entry) => {
    event.preventDefault();
    if (busy || scoringLocked) return;
    const current = scores[entry.id] || {};
    const dimensions = [current.contentScore, current.creativityScore, current.expressionScore]
      .filter((value) => value !== "" && value != null);
    if (dimensions.length === 0) {
      setError("Please enter at least one dimension score.");
      return;
    }
    setBusy(true);
    setError("");
    setNotice("");
    const toNumber = (value) => (value === "" || value == null ? null : Number(value));
    contestApi.scoreSubmission(entry.id, {
      contentScore: toNumber(current.contentScore),
      creativityScore: toNumber(current.creativityScore),
      expressionScore: toNumber(current.expressionScore),
      comment: current.comment || "",
    })
      .then((updated) => {
        setSubmissions((list) => list.map((row) => (row.id === updated.id ? updated : row)));
        setScores((map) => ({
          ...map,
          [updated.id]: {
            contentScore: updated.myContentScore ?? "",
            creativityScore: updated.myCreativityScore ?? "",
            expressionScore: updated.myExpressionScore ?? "",
            comment: updated.myComment || "",
          },
        }));
        setNotice(`Scored “${updated.title}” — overall ${updated.myScore}/100.`);
      })
      .catch((err) => setError(formatError(err, "Unable to save the score.")))
      .finally(() => setBusy(false));
  };

  const setScoreField = (id, key, value) => {
    setScores((map) => ({ ...map, [id]: { ...(map[id] || {}), [key]: value } }));
  };

  const saveAward = (entry, award) => {
    if (busy) return;
    setBusy(true);
    setError("");
    setNotice("");
    setAwards((map) => ({ ...map, [entry.id]: award }));
    contestApi.setAward(entry.id, award)
      .then((updated) => {
        setSubmissions((list) => list.map((row) => (row.id === updated.id ? updated : row)));
        setNotice(award
          ? `Award saved for “${updated.title}”.`
          : `Award cleared for “${updated.title}”.`);
      })
      .catch((err) => setError(formatError(err, "Unable to save the award.")))
      .finally(() => setBusy(false));
  };

  const toggleResults = () => {
    if (busy) return;
    setBusy(true);
    setError("");
    setNotice("");
    contestApi.publishResults(item.id, !item.resultsPublished)
      .then(() => {
        setNotice(item.resultsPublished ? "Results unpublished." : "Results published. Students can now see the leaderboard.");
        if (onRefresh) onRefresh();
      })
      .catch((err) => setError(formatError(err, "Unable to update result visibility.")))
      .finally(() => setBusy(false));
  };

  const assignJudge = (event, entry) => {
    event.preventDefault();
    const username = (judgeInputs[entry.id] || "").trim();
    if (busy || !username) return;
    setBusy(true);
    setError("");
    setNotice("");
    contestApi.assignSubmissionJudge(entry.id, username)
      .then((judge) => {
        setTeacherJudges((map) => ({
          ...map,
          [entry.id]: [...(map[entry.id] || []), judge],
        }));
        setJudgeInputs((map) => ({ ...map, [entry.id]: "" }));
        setNotice(`Assigned ${judge.displayName} to “${entry.title}”.`);
      })
      .catch((err) => setError(formatError(err, "Unable to assign the judge.")))
      .finally(() => setBusy(false));
  };

  const removeJudgeFromSubmission = (entry, judge) => {
    if (busy) return;
    setBusy(true);
    setError("");
    setNotice("");
    contestApi.removeSubmissionJudge(entry.id, judge.userId)
      .then(() => {
        setTeacherJudges((map) => ({
          ...map,
          [entry.id]: (map[entry.id] || []).filter((row) => row.userId !== judge.userId),
        }));
        setNotice(`Removed ${judge.displayName} from “${entry.title}”.`);
      })
      .catch((err) => setError(formatError(err, "Unable to remove the judge.")))
      .finally(() => setBusy(false));
  };

  const uploadFile = (event) => {
    const file = event.target.files && event.target.files[0];
    if (!file || !submission || uploading) return;
    setUploading(true);
    setError("");
    setNotice("");
    contestApi.uploadSubmissionFile(submission.id, file)
      .then((saved) => {
        setFiles((list) => [...list, saved]);
        setNotice(`Attached “${saved.originalName}”.`);
        if (fileInputRef.current) fileInputRef.current.value = "";
      })
      .catch((err) => setError(formatError(err, "Unable to upload the file.")))
      .finally(() => setUploading(false));
  };

  const removeFile = (file) => {
    const confirmed = window.confirm(`Remove attachment “${file.originalName}”?`);
    if (!confirmed) return;
    setError("");
    setNotice("");
    contestApi.deleteSubmissionFile(file.id)
      .then(() => {
        setFiles((list) => list.filter((row) => row.id !== file.id));
        setNotice(`Removed “${file.originalName}”.`);
      })
      .catch((err) => setError(formatError(err, "Unable to remove the file.")));
  };

  return (
    <section className="detail-section" data-tour="submission-panel">
      <h2>{isTeacher ? "Submissions & judging" : "Submit your work"}</h2>
      <p className="section-hint">
        {item.submissionDeadline
          ? `Submission deadline: ${item.submissionDeadline}.`
          : "No submission deadline has been set."}
        {item.registrationMode === "TEAM" && !isTeacher
          ? " Only the team captain can submit work for a team."
          : ""}
      </p>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      {loading ? (
        <p className="count">Loading…</p>
      ) : isTeacher ? (
        <>
          {!item.mine && (
            <div className="notice" role="status">
              You are reviewing as an assigned judge.
              {item.blindReview ? " Participant names are hidden for blind review." : ""}
            </div>
          )}
          {item.mine && (
            <div className="results-bar">
              <span>
                Results: <b>{item.resultsPublished ? "published" : "not published"}</b>
              </span>
              <button type="button" className="button ghost small" onClick={toggleResults} disabled={busy}>
                {item.resultsPublished ? "Unpublish results" : "Publish results"}
              </button>
            </div>
          )}
          {submissions.length === 0 ? (
            <p className="count">No submissions yet.</p>
          ) : (
          submissions.map((entry) => {
            const current = scores[entry.id] || {
              contentScore: "", creativityScore: "", expressionScore: "", comment: "",
            };
            return (
              <article className="judging-card" key={entry.id}>
                <div className="judging-head">
                  <div>
                    <b>{entry.title}</b>
                    <span className={`pill ${entry.status === "SCORED" ? "" : "warn"}`}>
                      {entry.status === "SCORED" ? "Scored" : "Pending review"}
                    </span>
                    <p className="count">
                      {entry.teamName ? `Team ${entry.teamName}` : entry.ownerName}
                      {` · Average ${entry.averageScore}/100 (${entry.scoreCount} score${entry.scoreCount === 1 ? "" : "s"})`}
                      {entry.myScore != null ? ` · My score ${entry.myScore}/100` : ""}
                      {` · Submitted ${formatDateTime(entry.submittedAt)}`}
                    </p>
                  </div>
                  {entry.link && (
                    <a className="button ghost small" href={entry.link} target="_blank" rel="noreferrer">
                      Open link ↗
                    </a>
                  )}
                  {item.mine && (
                    <select
                      className="award-select"
                      value={awards[entry.id] || ""}
                      onChange={(event) => saveAward(entry, event.target.value)}
                      disabled={busy}
                      aria-label={`Award for ${entry.title}`}
                    >
                      {AWARD_OPTIONS.map((value) => (
                        <option key={value || "none"} value={value}>
                          {value ? AWARD_LABELS[value] : "No award"}
                        </option>
                      ))}
                    </select>
                  )}
                </div>
                {entry.content && <div className="judging-body">{entry.content}</div>}
                {(teacherFiles[entry.id] || []).length > 0 && (
                  <div className="file-list">
                    {teacherFiles[entry.id].map((file) => (
                      <a
                        className="file-row"
                        key={file.id}
                        href={contestApi.fileUrl(file.id)}
                        target="_blank"
                        rel="noreferrer"
                      >
                        <span>{file.originalName}</span>
                        <span className="count">{formatFileSize(file.size)}</span>
                      </a>
                    ))}
                  </div>
                )}
                {(teacherJudges[entry.id] || []).length > 0 && (
                  <div className="file-list">
                    <span className="count">Assigned judges</span>
                    {(teacherJudges[entry.id] || []).map((judge) => (
                      <div className="file-row" key={judge.userId}>
                        <span>
                          <b>{judge.displayName}</b>
                          {judge.username ? ` · ${judge.username}` : ""}
                        </span>
                        {item.mine && (
                          <button
                            type="button"
                            className="button ghost small"
                            onClick={() => removeJudgeFromSubmission(entry, judge)}
                            disabled={busy}
                          >
                            Remove
                          </button>
                        )}
                      </div>
                    ))}
                  </div>
                )}
                {item.mine && (
                  <form className="score-form" onSubmit={(event) => assignJudge(event, entry)}>
                    <input
                      type="text"
                      value={judgeInputs[entry.id] || ""}
                      onChange={(event) => setJudgeInputs((map) => ({
                        ...map, [entry.id]: event.target.value,
                      }))}
                      placeholder="Assign judge by teacher username"
                      aria-label={`Assign a judge to ${entry.title}`}
                      disabled={busy}
                    />
                    <button
                      className="button ghost small"
                      type="submit"
                      disabled={busy || !(judgeInputs[entry.id] || "").trim()}
                    >
                      Assign judge
                    </button>
                  </form>
                )}
                {scoringLocked && (
                  <p className="count">
                    {item.resultsPublished
                      ? "Scoring is locked because results are published."
                      : "The judging deadline has passed."}
                  </p>
                )}
                <form className="score-form" onSubmit={(event) => saveScore(event, entry)}>
                  <input
                    type="number"
                    min="0"
                    max="100"
                    value={current.contentScore}
                    onChange={(event) => setScoreField(entry.id, "contentScore", event.target.value)}
                    placeholder="Content"
                    aria-label={`Content score for ${entry.title}`}
                    disabled={busy || scoringLocked}
                  />
                  <input
                    type="number"
                    min="0"
                    max="100"
                    value={current.creativityScore}
                    onChange={(event) => setScoreField(entry.id, "creativityScore", event.target.value)}
                    placeholder="Creativity"
                    aria-label={`Creativity score for ${entry.title}`}
                    disabled={busy || scoringLocked}
                  />
                  <input
                    type="number"
                    min="0"
                    max="100"
                    value={current.expressionScore}
                    onChange={(event) => setScoreField(entry.id, "expressionScore", event.target.value)}
                    placeholder="Expression"
                    aria-label={`Expression score for ${entry.title}`}
                    disabled={busy || scoringLocked}
                  />
                  <input
                    type="text"
                    value={current.comment}
                    onChange={(event) => setScoreField(entry.id, "comment", event.target.value)}
                    placeholder="Comment (optional)"
                    maxLength={2000}
                    aria-label={`Comment for ${entry.title}`}
                    disabled={busy || scoringLocked}
                  />
                  <button className="button small" type="submit" disabled={busy || scoringLocked}>
                    {scoringLocked ? "Locked" : busy ? "Saving…" : "Save score"}
                  </button>
                </form>
              </article>
            );
          })
          )}
        </>
      ) : (
        <>
          {submission && (
            <div className="notice" role="status">
              {submission.status === "SCORED"
                ? `Your work has been scored: average ${submission.averageScore}/100 from ${submission.scoreCount} judge(s).`
                : "Your work is submitted and awaiting review."}
              {` Last updated ${formatDateTime(submission.updatedAt)}.`}
            </div>
          )}
          {item.resultsPublished && (
            <div className="form-actions">
              {submission?.award && (
                <span className="pill">{AWARD_LABELS[submission.award] || submission.award}</span>
              )}
              <a
                className="button ghost small"
                href={contestApi.certificateUrl(item.id)}
                target="_blank"
                rel="noreferrer"
              >
                Download certificate
              </a>
            </div>
          )}
          <form onSubmit={submitWork}>
            <div className="sub-grid">
              <div className="full">
                <label htmlFor="submission-title">Title *</label>
                <input
                  id="submission-title"
                  value={form.title}
                  onChange={update("title")}
                  maxLength={200}
                  placeholder="Give your work a title"
                  disabled={busy || deadlinePassed}
                />
              </div>
              <div className="full">
                <label htmlFor="submission-content">Content</label>
                <textarea
                  id="submission-content"
                  value={form.content}
                  onChange={update("content")}
                  placeholder="Paste or write your work here…"
                  maxLength={50000}
                  disabled={busy || deadlinePassed}
                />
              </div>
              <div className="full">
                <label htmlFor="submission-link">Link (optional)</label>
                <input
                  id="submission-link"
                  value={form.link}
                  onChange={update("link")}
                  maxLength={500}
                  placeholder="https://…"
                  disabled={busy || deadlinePassed}
                />
              </div>
            </div>
            <div className="form-actions">
              <button className="button" type="submit" disabled={busy || deadlinePassed}>
                {busy ? "Saving…" : submission ? "Update submission" : "Submit work"}
              </button>
              {deadlinePassed && <span className="count">The submission deadline has passed.</span>}
            </div>
          </form>
          {submission && (
            <div className="attachments">
              <h3>Attachments</h3>
              <p className="count">PDF, images, text, Word or PowerPoint · max 10 MB each, 5 files and 50 MB total.</p>
              {files.length === 0 ? (
                <p className="count">No attachments yet.</p>
              ) : (
                <div className="file-list">
                  {files.map((file) => (
                    <div className="file-row" key={file.id}>
                      <a href={contestApi.fileUrl(file.id)} target="_blank" rel="noreferrer">
                        {file.originalName}
                      </a>
                      <span className="count">{formatFileSize(file.size)}</span>
                      {!attachmentsLocked && (
                        <button
                          type="button"
                          className="button ghost small"
                          onClick={() => removeFile(file)}
                        >
                          Remove
                        </button>
                      )}
                    </div>
                  ))}
                </div>
              )}
              {!attachmentsLocked && (
                <div className="inline-form">
                  <input
                    type="file"
                    ref={fileInputRef}
                    onChange={uploadFile}
                    disabled={uploading}
                  />
                  {uploading && <span className="count">Uploading…</span>}
                </div>
              )}
              {attachmentsLocked && (
                <p className="count">
                  {item.resultsPublished
                    ? "Attachments are locked because results are published."
                    : "The submission deadline has passed; attachments are locked."}
                </p>
              )}
            </div>
          )}
        </>
      )}
    </section>
  );
}