import { useState } from "react";
import { useAsync, Spinner, ErrorState, EmptyState, Toast, Field, Bar, Ring, sectionColor, SECTION_LABELS } from "../ui";
import { langApi } from "../api";

const LEVELS = [
  ["OFF", "Manual"],
  ["SMART", "Smart (default)"],
  ["FULL", "Fully automatic"]
];

export default function CyclePage() {
  const cycle = useAsync(() => langApi.getCurrentCycle());
  const adjust = useAsync(() => langApi.pendingAdjustments());
  const [form, setForm] = useState({ examType: "IELTS", examDate: "", targetTotal: 6.5 });
  const [generating, setGenerating] = useState(false);
  const [toast, setToast] = useState(null);
  const [busy, setBusy] = useState(false);

  const flash = (type, message) => {
    setToast({ type, message });
    setTimeout(() => setToast(null), 2600);
  };

  const reloadAll = () => {
    cycle.reload();
    adjust.reload();
  };

  const generate = async () => {
    setGenerating(true);
    try {
      await langApi.generateCycle({
        examType: form.examType,
        endDate: form.examDate || null,
        targetTotal: Number(form.targetTotal)
      });
      flash("success", "Monthly plan draft generated");
      reloadAll();
    } catch (e) {
      flash("error", e.message);
    } finally {
      setGenerating(false);
    }
  };

  const act = async (fn, okMsg) => {
    setBusy(true);
    try {
      await fn();
      flash("success", okMsg);
      reloadAll();
    } catch (e) {
      flash("error", e.message);
    } finally {
      setBusy(false);
    }
  };

  const setLevel = async (level) => {
    try {
      await langApi.setAutoAdjustLevel(level, cycle.data?.cycle?.id);
      flash("success", "Auto-adjust level updated");
      reloadAll();
    } catch (e) {
      flash("error", e.message);
    }
  };

  if (cycle.loading) return <Spinner />;
  if (cycle.error) return <ErrorState error={cycle.error} onRetry={reloadAll} />;

  const data = cycle.data;

  return (
    <div className="space-y-6">
      <Toast toast={toast} />
      <header className="animate-fadeUp flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="eyebrow">Long-term Plan</p>
          <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">Full view of your exam prep</h1>
          <p className="mt-2 text-muted">Month — week — task three-level breakdown, auto-arranged by AI time slicing.</p>
        </div>
        {data?.cycle?.id && (
          <div className="flex items-center gap-1.5 rounded-xl bg-white/60 p-1">
            {LEVELS.map(([val, label]) => (
              <button
                key={val}
                className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors ${
                  data.cycle.autoAdjustLevel === val
                    ? "bg-gradient-to-r from-brand-400 to-coral text-white shadow"
                    : "text-muted hover:text-ink"
                }`}
                onClick={() => setLevel(val)}
              >
                {label}
              </button>
            ))}
          </div>
        )}
      </header>

      {/* Generation panel */}
      <section className="glass p-6">
        <h2 className="mb-4 font-bold text-ink">Generate monthly plan</h2>
        <div className="grid gap-4 md:grid-cols-3">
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
          <Field label="Target total score">
            <input type="number" step="0.5" min="0" className="input" value={form.targetTotal} onChange={(e) => setForm({ ...form, targetTotal: e.target.value })} />
          </Field>
        </div>
        <div className="mt-5 flex justify-end">
          <button className="btn-primary" disabled={generating} onClick={generate}>
            {generating ? "Generating…" : "⚡ Generate plan draft"}
          </button>
        </div>
      </section>

      {/* Adjustment suggestions */}
      {adjust.data?.length > 0 && (
        <AdjustmentCards items={adjust.data} busy={busy} onAccept={(id) => act(() => langApi.acceptAdjustment(id), "Adjustment accepted")} onReject={(id) => act(() => langApi.rejectAdjustment(id), "Adjustment rejected")} onUndo={(id) => act(() => langApi.undoAdjustment(id), "Adjustment undone")} />
      )}

      {!data || !data.cycle ? (
        <EmptyState icon="🗺️" title="No long-term plan yet" desc="Set your goal and exam date first, then generate your monthly study plan." />
      ) : (
        <CycleBody data={data} busy={busy} act={act} />
      )}
    </div>
  );
}

function AdjustmentCards({ items, busy, onAccept, onReject, onUndo }) {
  return (
    <section className="space-y-3">
      <h2 className="text-lg font-bold text-ink">📌 Pending adjustment suggestions</h2>
      {items.map((a) => (
        <div key={a.id} className="glass-soft flex flex-col gap-3 p-5 sm:flex-row sm:items-center">
          <div className="flex-1">
            <div className="flex flex-wrap items-center gap-2">
              <span className={`chip text-white ${a.source === "AUTO" ? "bg-indigo-400" : "bg-brand-400"}`}>
                {a.source === "AUTO" ? "Auto-applied" : "Pending"}
              </span>
              {a.scenario && <span className="chip bg-white/60 text-muted">{a.scenario}</span>}
              {a.triggerRate != null && <span className="chip bg-amber-100 text-amber-700">Trigger rate {a.triggerRate}%</span>}
            </div>
            <p className="mt-2 font-semibold text-ink">{a.title}</p>
            {a.description && <p className="mt-1 text-sm text-muted">{a.description}</p>}
          </div>
          <div className="flex shrink-0 gap-2">
            {a.source === "AUTO" ? (
              <button className="btn-ghost" disabled={busy} onClick={() => onUndo(a.id)}>Undo</button>
            ) : (
              <>
                <button className="btn-primary" disabled={busy} onClick={() => onAccept(a.id)}>Accept</button>
                <button className="btn-ghost" disabled={busy} onClick={() => onReject(a.id)}>Reject</button>
              </>
            )}
          </div>
        </div>
      ))}
    </section>
  );
}

function CycleBody({ data, busy, act }) {
  const m = data.metrics || {};
  const c = data.cycle;

  return (
    <div className="space-y-6">
      {/* Cycle overview + draft actions */}
      <section className="glass flex flex-wrap items-center gap-6 p-6">
        <div className="flex-1">
          <div className="flex flex-wrap items-center gap-3">
            <h2 className="text-2xl font-bold text-ink">{c.examType}</h2>
            <span className="chip bg-white/70 text-brand-600">
              {c.startDate} → {c.endDate}
            </span>
            <span className={`chip ${c.status === "DRAFT" ? "bg-amber-100 text-amber-700" : "bg-emerald-100 text-emerald-700"}`}>
              {c.status === "DRAFT" ? "Draft" : "Active"}
            </span>
          </div>
          <p className="mt-2 text-sm text-muted">
            Target {c.targetTotal} points · Current estimate {c.currentTotal ?? "—"} · {data.doneCount}/{data.taskCount} tasks done
          </p>
          {data.warnings?.length > 0 && (
            <div className="mt-3">
              {data.warnings.map((w, i) => (
                <p key={i} className="text-xs text-amber-700">⚠️ {w}</p>
              ))}
            </div>
          )}
        </div>
        {c.status === "DRAFT" && (
          <div className="flex gap-2">
            <button className="btn-primary" disabled={busy} onClick={() => act(() => langApi.acceptCycle(c.id), "Plan accepted")}>Accept plan</button>
            <button className="btn-ghost" disabled={busy} onClick={() => act(() => langApi.rejectCycle(c.id), "Draft rejected")}>Reject</button>
          </div>
        )}
      </section>

      {/* Metrics */}
      <section className="grid gap-4 md:grid-cols-4">
        <div className="glass flex flex-col items-center gap-2 p-5">
          <Ring value={m.todayRate ?? 0} size={96} color="#ff7a1a">
            <b className="text-2xl text-ink">{m.todayRate ?? 0}%</b>
          </Ring>
          <span className="text-xs text-muted">Today's completion</span>
        </div>
        <div className="glass flex flex-col items-center gap-2 p-5">
          <Ring value={m.monthRate ?? 0} size={96} color="#ff6b5e">
            <b className="text-2xl text-ink">{m.monthRate ?? 0}%</b>
          </Ring>
          <span className="text-xs text-muted">Monthly progress</span>
        </div>
        <div className="glass flex flex-col items-center gap-2 p-5">
          <Ring value={m.recentAvgRate ?? 0} size={96} color="#fbbf24">
            <b className="text-2xl text-ink">{m.recentAvgRate ?? 0}%</b>
          </Ring>
          <span className="text-xs text-muted">7-day average</span>
        </div>
        <div className="glass flex flex-col justify-center gap-3 p-5">
          <Stat label="Today" value={`${m.todayDone ?? 0}/${m.todayPlanned ?? 0}`} />
          <Stat label="Studied this month" value={`${m.monthDone ?? 0} min`} />
          <Stat label="Overdue tasks" value={`${m.overdueTaskCount ?? 0} tasks`} accent={m.overdueTaskCount > 0} />
        </div>
      </section>

      {/* Months */}
      <section className="space-y-3">
        <h2 className="text-lg font-bold text-ink">📅 Monthly phases</h2>
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {data.months?.map((mo) => (
            <div key={mo.monthKey} className="glass p-5">
              <div className="flex items-center justify-between">
                <h3 className="font-bold text-ink">{mo.label || mo.monthKey}</h3>
                <span className="chip bg-gradient-to-r from-brand-400 to-coral text-white">{mo.stageLabel || mo.stage}</span>
              </div>
              <p className="mt-1 text-xs text-muted">{mo.start} → {mo.end}</p>
              <div className="mt-3 grid grid-cols-2 gap-2 text-xs">
                <MiniStat label="Available" value={`${mo.availableMinutes}m`} />
                <MiniStat label="Quota" value={`${mo.quotaMinutes}m`} />
                <MiniStat label="Deep" value={`${mo.deepMinutes}m`} />
                <MiniStat label="Fragment" value={`${mo.fragmentMinutes}m`} />
              </div>
              {mo.quotaBySection && (
                <div className="mt-3 space-y-1.5">
                  {Object.entries(mo.quotaBySection).map(([sec, min]) => (
                    <div key={sec} className="flex items-center gap-2">
                      <span className="w-10 text-[11px] text-muted">{SECTION_LABELS[sec] || sec}</span>
                      <div className="flex-1"><Bar value={(min / (mo.quotaMinutes || 1)) * 100} color={sectionColor(sec)} /></div>
                      <span className="w-12 text-right text-[11px] text-muted">{min}m</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          ))}
        </div>
      </section>

      {/* Task list */}
      <section className="space-y-3">
        <h2 className="text-lg font-bold text-ink">✅ Task list</h2>
        <div className="grid gap-3">
          {data.tasks?.map((t) => (
            <CycleTaskRow key={t.taskId} task={t} busy={busy} onDelete={() => act(() => langApi.deleteTask(t.taskId), "Task deleted")} onSave={(title) => act(() => langApi.updateTask(t.taskId, { title }), "Task updated")} />
          ))}
        </div>
      </section>
    </div>
  );
}

function Stat({ label, value, accent }) {
  return (
    <div className="flex items-center justify-between">
      <span className="text-sm text-muted">{label}</span>
      <b className={`text-sm ${accent ? "text-rose-500" : "text-ink"}`}>{value}</b>
    </div>
  );
}

function MiniStat({ label, value }) {
  return (
    <div className="rounded-lg bg-white/50 px-2.5 py-2">
      <p className="text-[10px] text-muted">{label}</p>
      <p className="font-semibold text-ink">{value}</p>
    </div>
  );
}

function CycleTaskRow({ task, busy, onDelete, onSave }) {
  const c = sectionColor(task.section);
  const [editing, setEditing] = useState(false);
  const [title, setTitle] = useState(task.title);

  const save = () => {
    const next = title.trim();
    if (onSave && next && next !== task.title) onSave(next);
    setEditing(false);
  };

  return (
    <div className="glass-soft group flex items-center gap-4 p-4">
      <span className={`grid h-9 w-9 shrink-0 place-items-center rounded-lg text-sm font-bold text-white ${task.done ? "bg-emerald-400" : "bg-white/60 text-muted"}`}>
        {task.done ? "✓" : ""}
      </span>
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-2">
          <span className="chip text-white" style={{ background: c }}>{SECTION_LABELS[task.section] || task.section}</span>
          {task.stage && <span className="chip bg-white/60 text-muted">{task.stage}</span>}
          {task.slotType && <span className="chip bg-white/60 text-muted">{task.slotType}</span>}
          {task.difficulty && <span className="chip bg-white/60 text-muted">{task.difficulty}</span>}
          {task.progressStatus && <span className="chip bg-indigo-100 text-indigo-600">{task.progressStatus}</span>}
        </div>
        {editing ? (
          <input className="input mt-1.5" value={title} onChange={(e) => setTitle(e.target.value)} autoFocus />
        ) : (
          <p className={`mt-1.5 font-semibold text-ink ${task.done ? "line-through opacity-50" : ""}`}>{task.title}</p>
        )}
        {task.objective && <p className="mt-0.5 truncate text-xs text-muted">{task.objective}</p>}
      </div>
      <div className="shrink-0 text-right text-xs text-muted">
        <p className="font-medium text-ink">{task.start} – {task.end}</p>
        <p>{task.durationMinutes} min {task.actualMinutes ? `· actual ${task.actualMinutes}m` : ""}</p>
      </div>
      <div className="flex shrink-0 flex-col gap-1 opacity-0 transition-opacity group-hover:opacity-100">
        {editing ? (
          <>
            <button className="text-xs text-brand-600 hover:text-ink" disabled={busy} onClick={save}>Save</button>
            <button className="text-xs text-muted hover:text-ink" onClick={() => { setEditing(false); setTitle(task.title); }}>Cancel</button>
          </>
        ) : (
          <button className="text-xs text-muted hover:text-ink" onClick={() => { setEditing(true); setTitle(task.title); }}>Edit</button>
        )}
        <button className="text-xs text-rose-500" disabled={busy} onClick={onDelete}>Delete</button>
      </div>
    </div>
  );
}
