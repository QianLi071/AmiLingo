import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatDateTime, formatError } from "../utils/formatError";

const EMPTY_FORM = {
  title: "",
  category: "",
  organizer: "",
  location: "",
  contestDate: "",
  registrationDeadline: "",
  cancellationDeadline: "",
  capacity: "",
  requiresApproval: false,
  registrationMode: "INDIVIDUAL",
  maxTeamSize: "",
  submissionDeadline: "",
  blindReview: false,
  judgeDeadline: "",
  contact: "",
  description: "",
  article: "",
};

const LANGUAGES = [
  ["en", "English"],
  ["zh", "中文"],
];
const TONES = [
  ["formal", "Formal"],
  ["friendly", "Friendly"],
  ["energetic", "Energetic"],
];
const LENGTHS = [
  ["short", "Short"],
  ["medium", "Medium"],
  ["long", "Long"],
];

export default function PublishPage({ contestId }) {
  const [form, setForm] = useState(EMPTY_FORM);
  const [status, setStatus] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [loading, setLoading] = useState(Boolean(contestId));
  const [submitting, setSubmitting] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [models, setModels] = useState([]);
  const [model, setModel] = useState("");
  const [language, setLanguage] = useState("en");
  const [tone, setTone] = useState("formal");
  const [length, setLength] = useState("medium");
  const [versions, setVersions] = useState([]);
  const [showVersions, setShowVersions] = useState(false);

  useEffect(() => {
    let cancelled = false;
    contestApi.aiModels()
      .then((data) => {
        if (cancelled) return;
        const options = data?.models || [];
        setModels(options);
        setModel(data?.defaultModel || options[0] || "");
      })
      .catch(() => {
        // The selector is optional; generation still uses the server default.
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!contestId) return undefined;
    let cancelled = false;
    setLoading(true);
    contestApi.competition(contestId)
      .then((item) => {
        if (cancelled) return;
        setStatus(item.status || "");
        setForm({
          title: item.title || "",
          category: item.category || "",
          organizer: item.organizer || "",
          location: item.location || "",
          contestDate: item.contestDate || "",
          registrationDeadline: item.registrationDeadline || "",
          cancellationDeadline: item.cancellationDeadline || "",
          capacity: item.capacity == null ? "" : String(item.capacity),
          requiresApproval: Boolean(item.requiresApproval),
          registrationMode: item.registrationMode || "INDIVIDUAL",
          maxTeamSize: item.maxTeamSize == null ? "" : String(item.maxTeamSize),
          submissionDeadline: item.submissionDeadline || "",
          blindReview: Boolean(item.blindReview),
          judgeDeadline: item.judgeDeadline || "",
          contact: item.contact || "",
          description: item.description || "",
          article: item.article || "",
        });
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "Unable to load this competition."));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    contestApi.articleVersions(contestId)
      .then((data) => {
        if (!cancelled) setVersions(data || []);
      })
      .catch(() => {
        // Version history is optional.
      });
    return () => {
      cancelled = true;
    };
  }, [contestId]);

  const update = (key) => (event) => {
    setForm((current) => ({ ...current, [key]: event.target.value }));
  };

  const toPayload = (draft) => ({
    ...form,
    title: form.title.trim(),
    capacity: form.capacity === "" ? null : Number(form.capacity),
    contestDate: form.contestDate || null,
    registrationDeadline: form.registrationDeadline || null,
    cancellationDeadline: form.cancellationDeadline || null,
    registrationMode: form.registrationMode,
    maxTeamSize: form.registrationMode === "TEAM" && form.maxTeamSize !== ""
      ? Number(form.maxTeamSize) : null,
    submissionDeadline: form.submissionDeadline || null,
    blindReview: Boolean(form.blindReview),
    judgeDeadline: form.judgeDeadline || null,
    draft: Boolean(draft),
  });

  const validate = () => {
    if (!form.title.trim()) {
      setError("Please enter a competition title.");
      return false;
    }
    if (form.contestDate && form.registrationDeadline && form.registrationDeadline > form.contestDate) {
      setError("The registration deadline cannot be later than the competition date.");
      return false;
    }
    if (form.cancellationDeadline && form.registrationDeadline
        && form.cancellationDeadline > form.registrationDeadline) {
      setError("The cancellation deadline cannot be later than the registration deadline.");
      return false;
    }
    return true;
  };

  const generateReport = () => {
    if (!form.title.trim()) {
      setError("Please enter a competition title before generating a report.");
      return;
    }
    setGenerating(true);
    setError("");
    setNotice("");
    contestApi.generateReport({ ...toPayload(false), model: model || null, language, tone, length })
      .then((data) => {
        setForm((current) => ({ ...current, article: data.article || "" }));
        setNotice(
          data.fallback
            ? "AI service is unavailable right now, so a template draft was inserted. You can edit it before publishing."
            : `AI report generated${model ? ` with ${model}` : ""}. You can edit it before publishing.`
        );
      })
      .catch((err) => setError(formatError(err, "Unable to generate the report. Please try again.")))
      .finally(() => setGenerating(false));
  };

  const save = (draft) => {
    if (!validate()) return;
    setSubmitting(true);
    setError("");
    setNotice("");
    const payload = toPayload(draft);
    const action = contestId
      ? contestApi.updateCompetition(contestId, payload)
      : contestApi.createCompetition(payload);
    action
      .then((item) => {
        if (item?.status === "DRAFT") {
          setStatus("DRAFT");
          setNotice("Draft saved. You can publish it whenever you are ready.");
          if (contestId) {
            setVersions((current) => current);
          } else {
            window.location.hash = `#/publish?id=${item.id}`;
          }
          return;
        }
        setNotice(contestId ? "Competition updated." : "Competition published.");
        window.location.hash = `#/competition?id=${item.id}`;
      })
      .catch((err) => setError(formatError(err)))
      .finally(() => setSubmitting(false));
  };

  const publishNow = () => {
    if (!validate()) return;
    setSubmitting(true);
    setError("");
    setNotice("");
    contestApi.updateCompetition(contestId, toPayload(false))
      .then(() => contestApi.publishCompetition(contestId))
      .then((item) => {
        setNotice("Competition published.");
        window.location.hash = `#/competition?id=${item.id}`;
      })
      .catch((err) => setError(formatError(err, "Unable to publish the competition.")))
      .finally(() => setSubmitting(false));
  };

  const restoreVersion = (version) => {
    setForm((current) => ({ ...current, article: version.article }));
    setNotice("Version restored into the editor. Save changes to apply it.");
  };

  if (loading) {
    return <div className="empty"><strong>Loading competition…</strong></div>;
  }

  const isDraft = status === "DRAFT";

  return (
    <>
      <header className="page-header" data-tour="publish-header">
        <div>
          <span className="eyebrow">{contestId ? "EDIT · COMPETITION" : "PUBLISH · COMPETITION"}</span>
          <h1>{contestId ? "Edit competition" : "Publish a competition"}</h1>
          <p>
            {contestId
              ? "Update the details below. Changes are visible to students immediately."
              : "Fill in the details below. Students will see it on the competition board and can register."}
          </p>
        </div>
        <a className="button ghost" href="#/mine">My competitions</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}
      {isDraft && (
        <div className="notice" role="status">
          This competition is a draft and is not visible to students yet.
        </div>
      )}

      <form className="form-card" onSubmit={(event) => { event.preventDefault(); save(false); }}>
        <div className="form-grid">
          <div className="field full">
            <label htmlFor="title">Competition title *</label>
            <input id="title" value={form.title} onChange={update("title")} placeholder="e.g. National College English Speech Contest (Campus Round)" maxLength={200} />
          </div>
          <div className="field">
            <label htmlFor="category">Category</label>
            <input id="category" value={form.category} onChange={update("category")} placeholder="Speech / Translation / Writing…" maxLength={64} />
          </div>
          <div className="field">
            <label htmlFor="organizer">Organizer</label>
            <input id="organizer" value={form.organizer} onChange={update("organizer")} placeholder="e.g. School of Foreign Languages" maxLength={200} />
          </div>
          <div className="field">
            <label htmlFor="location">Location</label>
            <input id="location" value={form.location} onChange={update("location")} placeholder="Online / Building B203" maxLength={200} />
          </div>
          <div className="field">
            <label htmlFor="capacity">Capacity</label>
            <input id="capacity" type="number" min="0" value={form.capacity} onChange={update("capacity")} placeholder="Leave empty for unlimited" />
          </div>
          <div className="field">
            <label htmlFor="registrationMode">Registration mode</label>
            <select id="registrationMode" value={form.registrationMode} onChange={update("registrationMode")}>
              <option value="INDIVIDUAL">Individual</option>
              <option value="TEAM">Team</option>
            </select>
            <span className="field-hint">Team competitions require students to create or join a team.</span>
          </div>
          {form.registrationMode === "TEAM" && (
            <div className="field">
              <label htmlFor="maxTeamSize">Max team size</label>
              <input
                id="maxTeamSize"
                type="number"
                min="2"
                max="50"
                value={form.maxTeamSize}
                onChange={update("maxTeamSize")}
                placeholder="Defaults to 4"
              />
              <span className="field-hint">Between 2 and 50 members per team.</span>
            </div>
          )}
          <div className="field">
            <label htmlFor="requiresApproval">Registration approval</label>
            <label className="checkbox-row" htmlFor="requiresApproval">
              <input
                id="requiresApproval"
                type="checkbox"
                checked={form.requiresApproval}
                onChange={(event) => setForm((current) => ({
                  ...current,
                  requiresApproval: event.target.checked,
                }))}
              />
              <span>Require teacher approval before a registration is confirmed</span>
            </label>
            <span className="field-hint">When enabled, students submit a request and you approve or decline it.</span>
          </div>
          <div className="field">
            <label htmlFor="contestDate">Competition date</label>
            <input id="contestDate" type="date" value={form.contestDate} onChange={update("contestDate")} />
          </div>
          <div className="field">
            <label htmlFor="registrationDeadline">Registration deadline</label>
            <input id="registrationDeadline" type="date" value={form.registrationDeadline} onChange={update("registrationDeadline")} />
          </div>
          <div className="field">
            <label htmlFor="cancellationDeadline">Cancellation deadline</label>
            <input id="cancellationDeadline" type="date" value={form.cancellationDeadline} onChange={update("cancellationDeadline")} />
            <span className="field-hint">Optional. Defaults to the registration deadline.</span>
          </div>
          <div className="field">
            <label htmlFor="submissionDeadline">Submission deadline</label>
            <input id="submissionDeadline" type="date" value={form.submissionDeadline} onChange={update("submissionDeadline")} />
            <span className="field-hint">Optional. Students submit their work before this date.</span>
          </div>
          <div className="field">
            <label htmlFor="blindReview">
              <input
                id="blindReview"
                type="checkbox"
                checked={Boolean(form.blindReview)}
                onChange={(event) => setForm((current) => ({ ...current, blindReview: event.target.checked }))}
              />
              {" "}Blind review
            </label>
            <span className="field-hint">Hide participant and team names from assigned judges.</span>
          </div>
          <div className="field">
            <label htmlFor="judgeDeadline">Judging deadline</label>
            <input id="judgeDeadline" type="date" value={form.judgeDeadline} onChange={update("judgeDeadline")} />
            <span className="field-hint">Optional. Scores cannot be changed after this date.</span>
          </div>
          <div className="field full">
            <label htmlFor="contact">Contact</label>
            <input id="contact" value={form.contact} onChange={update("contact")} placeholder="Email / phone / group chat" maxLength={200} />
          </div>
          <div className="field full">
            <label htmlFor="description">Short description</label>
            <textarea id="description" value={form.description} onChange={update("description")} placeholder="A short summary shown on the competition card…" maxLength={4000} />
          </div>
          <div className="field full">
            <div className="field-head">
              <label htmlFor="article">Full report</label>
              <div className="ai-controls">
                {models.length > 1 && (
                  <select
                    value={model}
                    onChange={(event) => setModel(event.target.value)}
                    aria-label="AI model"
                    disabled={generating || submitting}
                  >
                    {models.map((name) => (
                      <option key={name} value={name}>{name}</option>
                    ))}
                  </select>
                )}
                <select value={language} onChange={(event) => setLanguage(event.target.value)} aria-label="Language" disabled={generating || submitting}>
                  {LANGUAGES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
                <select value={tone} onChange={(event) => setTone(event.target.value)} aria-label="Tone" disabled={generating || submitting}>
                  {TONES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
                <select value={length} onChange={(event) => setLength(event.target.value)} aria-label="Length" disabled={generating || submitting}>
                  {LENGTHS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
                <button
                  type="button"
                  className="button ghost small"
                  onClick={generateReport}
                  disabled={generating || submitting}
                >
                  {generating ? "Generating…" : form.article ? "Regenerate with AI" : "Generate with AI"}
                </button>
              </div>
            </div>
            <textarea
              id="article"
              className="tall"
              value={form.article}
              onChange={update("article")}
              maxLength={20000}
              placeholder="Click “Generate with AI” to draft a formal report, or write it yourself…"
            />
            <span className="field-hint">Shown on the competition detail page. You can edit the AI draft freely.</span>
          </div>

          {contestId && versions.length > 0 && (
            <div className="field full">
              <div className="field-head">
                <label>Version history</label>
                <button
                  type="button"
                  className="button ghost small"
                  onClick={() => setShowVersions((open) => !open)}
                >
                  {showVersions ? "Hide versions" : `Show versions (${versions.length})`}
                </button>
              </div>
              {showVersions && (
                <ul className="version-list">
                  {versions.map((version) => (
                    <li key={version.id}>
                      <span>{formatDateTime(version.createdAt)} · {version.createdBy}</span>
                      <button type="button" className="button ghost small" onClick={() => restoreVersion(version)}>
                        Restore
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </div>

        <div className="form-actions">
          {isDraft ? (
            <>
              <button className="button" type="button" onClick={publishNow} disabled={submitting || generating}>
                {submitting ? "Publishing…" : "Publish now"}
              </button>
              <button className="button ghost" type="submit" disabled={submitting || generating}>
                {submitting ? "Saving…" : "Save draft"}
              </button>
            </>
          ) : (
            <button className="button" type="submit" disabled={submitting || generating}>
              {submitting
                ? (contestId ? "Saving…" : "Publishing…")
                : (contestId ? "Save changes" : "Publish")}
            </button>
          )}
          {!contestId && (
            <>
              <button
                className="button ghost"
                type="button"
                onClick={() => save(true)}
                disabled={submitting || generating}
              >
                Save as draft
              </button>
              <button
                className="button ghost"
                type="button"
                onClick={() => setForm(EMPTY_FORM)}
                disabled={submitting || generating}
              >
                Clear
              </button>
            </>
          )}
        </div>
      </form>
    </>
  );
}