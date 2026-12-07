import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatError } from "../utils/formatError";

const EMPTY_FORM = {
  title: "",
  category: "",
  organizer: "",
  location: "",
  contestDate: "",
  registrationDeadline: "",
  capacity: "",
  contact: "",
  description: "",
  article: "",
};

export default function PublishPage({ onPublished }) {
  const [form, setForm] = useState(EMPTY_FORM);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [models, setModels] = useState([]);
  const [model, setModel] = useState("");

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

  const update = (key) => (event) => {
    setForm((current) => ({ ...current, [key]: event.target.value }));
  };

  const toPayload = () => ({
    ...form,
    title: form.title.trim(),
    capacity: form.capacity === "" ? null : Number(form.capacity),
    contestDate: form.contestDate || null,
    registrationDeadline: form.registrationDeadline || null,
  });

  const generateReport = () => {
    if (!form.title.trim()) {
      setError("Please enter a competition title before generating a report.");
      return;
    }
    setGenerating(true);
    setError("");
    setNotice("");
    contestApi.generateReport({ ...toPayload(), model: model || null })
      .then((data) => {
        setForm((current) => ({ ...current, article: data.article || "" }));
        setNotice(`AI report generated${model ? ` with ${model}` : ""}. You can edit it before publishing.`);
      })
      .catch((err) => setError(formatError(err, "Unable to generate the report. Please try again.")))
      .finally(() => setGenerating(false));
  };

  const submit = (event) => {
    event.preventDefault();
    setError("");
    setNotice("");

    if (!form.title.trim()) {
      setError("Please enter a competition title.");
      return;
    }
    if (form.contestDate && form.registrationDeadline && form.registrationDeadline > form.contestDate) {
      setError("The registration deadline cannot be later than the competition date.");
      return;
    }

    setSubmitting(true);
    contestApi.createCompetition(toPayload())
      .then(() => {
        setForm(EMPTY_FORM);
        setNotice("Competition published.");
        onPublished?.();
      })
      .catch((err) => setError(formatError(err)))
      .finally(() => setSubmitting(false));
  };

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">PUBLISH · COMPETITION</span>
          <h1>Publish a competition</h1>
          <p>Fill in the details below. Students will see it on the competition board and can register.</p>
        </div>
        <a className="button ghost" href="#/mine">My competitions</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      <form className="form-card" onSubmit={submit}>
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
            <label htmlFor="contestDate">Competition date</label>
            <input id="contestDate" type="date" value={form.contestDate} onChange={update("contestDate")} />
          </div>
          <div className="field">
            <label htmlFor="registrationDeadline">Registration deadline</label>
            <input id="registrationDeadline" type="date" value={form.registrationDeadline} onChange={update("registrationDeadline")} />
          </div>
          <div className="field full">
            <label htmlFor="contact">Contact</label>
            <input id="contact" value={form.contact} onChange={update("contact")} placeholder="Email / phone / group chat" maxLength={200} />
          </div>
          <div className="field full">
            <label htmlFor="description">Short description</label>
            <textarea id="description" value={form.description} onChange={update("description")} placeholder="A short summary shown on the competition card…" />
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
                <button
                  type="button"
                  className="button ghost small"
                  onClick={generateReport}
                  disabled={generating || submitting}
                >
                  {generating ? "Generating…" : "Generate with AI"}
                </button>
              </div>
            </div>
            <textarea
              id="article"
              className="tall"
              value={form.article}
              onChange={update("article")}
              placeholder="Click “Generate with AI” to draft a formal English report, or write it yourself…"
            />
            <span className="field-hint">Shown on the competition detail page. You can edit the AI draft freely.</span>
          </div>
        </div>
        <div className="form-actions">
          <button className="button" type="submit" disabled={submitting || generating}>
            {submitting ? "Publishing…" : "Publish"}
          </button>
          <button
            className="button ghost"
            type="button"
            onClick={() => setForm(EMPTY_FORM)}
            disabled={submitting || generating}
          >
            Clear
          </button>
        </div>
      </form>
    </>
  );
}