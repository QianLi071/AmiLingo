import { useState } from "react";
import { useAsync, Spinner, ErrorState, EmptyState, Toast, Field, Bar, sectionColor, SECTION_LABELS } from "../ui";
import { langApi } from "../api";

export default function PlanPage() {
  const plan = useAsync(() => langApi.getCurrentPlan());
  const [form, setForm] = useState({ examType: "IELTS", examDate: "" });
  const [generating, setGenerating] = useState(false);
  const [toast, setToast] = useState(null);

  const flash = (type, message) => {
    setToast({ type, message });
    setTimeout(() => setToast(null), 2600);
  };

  const generate = async () => {
    setGenerating(true);
    try {
      await langApi.generatePlan({
        examType: form.examType,
        examDate: form.examDate || null
      });
      flash("success", "Weekly plan generated");
      plan.reload();
    } catch (e) {
      flash("error", e.message);
    } finally {
      setGenerating(false);
    }
  };

  const toggle = async (taskId) => {
    try {
      await langApi.toggleTask(taskId);
      plan.reload();
    } catch (e) {
      flash("error", e.message);
    }
  };

  if (plan.loading) return <Spinner />;
  if (plan.error) return <ErrorState error={plan.error} onRetry={plan.reload} />;

  const data = plan.data;
  const done = data?.tasks?.filter((t) => t.done).length ?? 0;
  const total = data?.tasks?.length ?? 0;

  return (
    <div className="space-y-6">
      <Toast toast={toast} />
      <header className="animate-fadeUp">
        <p className="eyebrow">Weekly Plan</p>
        <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">This Week's Study Tasks</h1>
        <p className="mt-2 text-muted">AI auto-schedules this week's tasks based on your goals and schedule.</p>
      </header>

      {/* Generation panel */}
      <section className="glass p-6">
        <h2 className="mb-4 font-bold text-ink">Generate new plan</h2>
        <div className="grid gap-4 md:grid-cols-2">
          <Field label="Exam type">
            <select className="input" value={form.examType} onChange={(e) => setForm({ ...form, examType: e.target.value })}>
              {["IELTS", "TOEFL", "CET4", "CET6", "POSTGRAD", "GRE"].map((t) => (
                <option key={t}>{t}</option>
              ))}
            </select>
          </Field>
          <Field label="Exam date">
            <input type="date" className="input" value={form.examDate} onChange={(e) => setForm({ ...form, examDate: e.target.value })} />
          </Field>
        </div>
        <div className="mt-5 flex justify-end">
          <button className="btn-primary" disabled={generating} onClick={generate}>
            {generating ? "Generating…" : "⚡ Generate weekly plan"}
          </button>
        </div>
      </section>

      {/* Plan content */}
      {!data || total === 0 ? (
        <EmptyState icon="🗓️" title="No plan yet" desc="Click “Generate weekly plan” above and AI will lay out this week's tasks for you." />
      ) : (
        <>
          <section className="glass flex flex-wrap items-center gap-6 p-6">
            <div className="flex-1">
              <p className="text-sm text-muted">This week's goal</p>
              <p className="mt-1 text-lg font-semibold text-ink">{data.weeklyGoal || "Not set, progressing on default goal"}</p>
            </div>
            <div className="w-52">
              <div className="mb-1.5 flex justify-between text-xs">
                <span className="text-muted">Progress</span>
                <b className="text-ink">{done}/{total}</b>
              </div>
              <Bar value={total ? (done / total) * 100 : 0} color="linear-gradient(90deg,#ff9d33,#ff6b5e)" />
            </div>
          </section>

          {data.warnings?.length > 0 && (
            <section className="glass-soft rounded-2xl border-amber-200/50 bg-amber-50/40 p-4">
              {data.warnings.map((w, i) => (
                <p key={i} className="text-sm text-amber-700">⚠️ {w}</p>
              ))}
            </section>
          )}

          <section className="grid gap-3">
            {data.tasks.map((t) => (
              <TaskRow key={t.taskId} task={t} onToggle={() => toggle(t.taskId)} />
            ))}
          </section>
        </>
      )}
    </div>
  );
}

function TaskRow({ task, onToggle }) {
  const c = sectionColor(task.section);
  return (
    <button
      onClick={onToggle}
      className="glass-soft group flex w-full items-center gap-4 p-4 text-left transition-all hover:-translate-y-0.5 hover:bg-white/60"
    >
      <span
        className={`grid h-8 w-8 shrink-0 place-items-center rounded-lg text-sm font-bold text-white transition-colors ${
          task.done ? "bg-emerald-400" : "bg-white/70 text-muted group-hover:text-ink"
        }`}
        style={!task.done ? {} : {}}
      >
        {task.done ? "✓" : ""}
      </span>
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-2">
          <span className="chip text-white" style={{ background: c }}>
            {SECTION_LABELS[task.section] || task.section}
          </span>
          {task.stage && <span className="chip bg-white/60 text-muted">{task.stage}</span>}
          {task.taskType && <span className="chip bg-white/60 text-muted">{task.taskType}</span>}
        </div>
        <p className={`mt-1.5 font-semibold text-ink ${task.done ? "line-through opacity-50" : ""}`}>{task.title}</p>
        {task.description && <p className="mt-0.5 truncate text-xs text-muted">{task.description}</p>}
      </div>
      <div className="shrink-0 text-right text-xs text-muted">
        <p className="font-medium text-ink">{task.start} – {task.end}</p>
        {task.durationMinutes && <p>{task.durationMinutes} min</p>}
      </div>
    </button>
  );
}
