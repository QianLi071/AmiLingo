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
      setError("请填写比赛标题。");
      return;
    }
    if (form.contestDate && form.registrationDeadline && form.registrationDeadline > form.contestDate) {
      setError("报名截止日期不能晚于比赛日期。");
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
        setNotice("比赛已发布。");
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
          <h1>发布比赛</h1>
          <p>填写比赛信息后发布，学生即可在比赛广场查看并报名。</p>
        </div>
        <a className="button ghost" href="#/mine">我发布的比赛</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      <form className="form-card" onSubmit={submit}>
        <div className="form-grid">
          <div className="field full">
            <label htmlFor="title">比赛标题 *</label>
            <input id="title" value={form.title} onChange={update("title")} placeholder="例如：全国大学生英语演讲大赛（校赛）" maxLength={200} />
          </div>
          <div className="field">
            <label htmlFor="category">类别</label>
            <input id="category" value={form.category} onChange={update("category")} placeholder="演讲 / 翻译 / 写作…" maxLength={64} />
          </div>
          <div className="field">
            <label htmlFor="organizer">主办方</label>
            <input id="organizer" value={form.organizer} onChange={update("organizer")} placeholder="例如：外国语学院" maxLength={200} />
          </div>
          <div className="field">
            <label htmlFor="location">比赛地点</label>
            <input id="location" value={form.location} onChange={update("location")} placeholder="线上 / 教学楼 B203" maxLength={200} />
          </div>
          <div className="field">
            <label htmlFor="capacity">报名名额</label>
            <input id="capacity" type="number" min="0" value={form.capacity} onChange={update("capacity")} placeholder="留空表示不限" />
          </div>
          <div className="field">
            <label htmlFor="contestDate">比赛日期</label>
            <input id="contestDate" type="date" value={form.contestDate} onChange={update("contestDate")} />
          </div>
          <div className="field">
            <label htmlFor="registrationDeadline">报名截止</label>
            <input id="registrationDeadline" type="date" value={form.registrationDeadline} onChange={update("registrationDeadline")} />
          </div>
          <div className="field full">
            <label htmlFor="contact">联系方式</label>
            <input id="contact" value={form.contact} onChange={update("contact")} placeholder="邮箱 / 电话 / 群号" maxLength={200} />
          </div>
          <div className="field full">
            <label htmlFor="description">比赛简介</label>
            <textarea id="description" value={form.description} onChange={update("description")} placeholder="介绍比赛主题、赛制、奖项等信息…" />
          </div>
        </div>
        <div className="form-actions">
          <button className="button" type="submit" disabled={submitting}>
            {submitting ? "发布中…" : "发布比赛"}
          </button>
          <button
            className="button ghost"
            type="button"
            onClick={() => setForm(EMPTY_FORM)}
            disabled={submitting}
          >
            清空
          </button>
        </div>
      </form>
    </>
  );
}

