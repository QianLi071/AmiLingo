import { useState } from "react";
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
};

export default function PublishPage({ onPublished }) {
  const [form, setForm] = useState(EMPTY_FORM);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const update = (key) => (event) => {
    setForm((current) => ({ ...current, [key]: event.target.value }));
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

    const payload = {
      ...form,
      title: form.title.trim(),
      capacity: form.capacity === "" ? null : Number(form.capacity),
      contestDate: form.contestDate || null,
      registrationDeadline: form.registrationDeadline || null,
    };

    setSubmitting(true);
    contestApi.createCompetition(payload)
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
            <label htmlFor="description">Description</label>
            <textarea id="description" value={form.description} onChange={update("description")} placeholder="Describe the theme, format, awards, and other details…" />
          </div>
        </div>
        <div className="form-actions">
          <button className="button" type="submit" disabled={submitting}>
            {submitting ? "Publishing…" : "Publish"}
          </button>
          <button
            className="button ghost"
            type="button"
            onClick={() => setForm(EMPTY_FORM)}
            disabled={submitting}
          >
            Clear
          </button>
        </div>
      </form>
    </>
  );
}