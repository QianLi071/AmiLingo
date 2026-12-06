import { useState, useEffect } from "react";
import { useAsync, Spinner, ErrorState, Field, Toast, sectionMapToNames } from "../ui";
import { langApi } from "../api";

const EXAM_TYPES = ["IELTS", "TOEFL", "CET4", "CET6", "考研英语", "GRE", "其他"];
const PART_LABELS = {
  LISTENING: "听力",
  READING: "阅读",
  WRITING: "写作",
  SPEAKING: "口语"
};

export default function GoalPage() {
  const goal = useAsync(() => langApi.getGoal());
  const [form, setForm] = useState({
    examType: "IELTS",
    examDate: "",
    region: "",
    targetTotal: 6.5,
    targetParts: { LISTENING: 6.5, READING: 6.5, WRITING: 6.0, SPEAKING: 6.0 }
  });
  const [saving, setSaving] = useState(false);
  const [toast, setToast] = useState(null);

  useEffect(() => {
    if (goal.data) {
      setForm({
        examType: goal.data.examType || "IELTS",
        examDate: goal.data.examDate || "",
        region: goal.data.region || "",
        targetTotal: goal.data.targetTotal ?? 6.5,
        targetParts: { ...form.targetParts, ...sectionMapToNames(goal.data.targetParts) }
      });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [goal.data]);

  const flash = (type, message) => {
    setToast({ type, message });
    setTimeout(() => setToast(null), 2600);
  };

  const save = async () => {
    setSaving(true);
    try {
      await langApi.saveGoal({
        examType: form.examType,
        examDate: form.examDate || null,
        region: form.region || null,
        targetTotal: Number(form.targetTotal),
        targetParts: form.targetParts
      });
      flash("success", "目标已保存");
      goal.reload();
    } catch (e) {
      flash("error", e.message);
    } finally {
      setSaving(false);
    }
  };

  if (goal.loading) return <Spinner />;
  if (goal.error && !goal.data) return <ErrorState error={goal.error} onRetry={goal.reload} />;

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <Toast toast={toast} />
      <header className="animate-fadeUp">
        <p className="eyebrow">考试目标</p>
        <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">设定你的目标</h1>
        <p className="mt-2 text-muted">AI 将基于目标分数与考试日期，为你拆解备考计划。</p>
      </header>

      <section className="glass space-y-5 p-7">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="考试类型">
            <select
              className="input"
              value={form.examType}
              onChange={(e) => setForm({ ...form, examType: e.target.value })}
            >
              {EXAM_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </Field>
          <Field label="考试日期">
            <input
              type="date"
              className="input"
              value={form.examDate}
              onChange={(e) => setForm({ ...form, examDate: e.target.value })}
            />
          </Field>
          <Field label="目标总分">
            <input
              type="number"
              step="0.5"
              min="0"
              className="input"
              value={form.targetTotal}
              onChange={(e) => setForm({ ...form, targetTotal: e.target.value })}
            />
          </Field>
          <Field label="地区（可选）">
            <input
              className="input"
              placeholder="如：中国大陆 / 香港"
              value={form.region}
              onChange={(e) => setForm({ ...form, region: e.target.value })}
            />
          </Field>
        </div>

        <div>
          <label className="label">各科目标分</label>
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            {Object.keys(PART_LABELS).map((key) => (
              <div key={key} className="glass-soft p-3">
                <span className="mb-1.5 block text-xs font-semibold text-muted">{PART_LABELS[key]}</span>
                <input
                  type="number"
                  step="0.5"
                  min="0"
                  className="input"
                  value={form.targetParts[key] ?? ""}
                  onChange={(e) =>
                    setForm({
                      ...form,
                      targetParts: { ...form.targetParts, [key]: Number(e.target.value) }
                    })
                  }
                />
              </div>
            ))}
          </div>
        </div>

        <div className="flex justify-end gap-3">
          <button className="btn-primary" disabled={saving} onClick={save}>
            {saving ? "保存中…" : "保存目标"}
          </button>
        </div>
      </section>
    </div>
  );
}
