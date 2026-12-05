import { useState } from "react";
import { useAsync, Spinner, ErrorState, EmptyState, Toast, Field, Bar, Ring, sectionColor, SECTION_LABELS } from "../ui";
import { langApi } from "../api";

const LEVELS = [
  ["OFF", "全手动"],
  ["SMART", "智能（默认）"],
  ["FULL", "全自动"]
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
      flash("success", "月度规划草稿已生成");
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
      flash("success", "自动调整级别已更新");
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
          <p className="eyebrow">长周期规划</p>
          <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">备考全局视图</h1>
          <p className="mt-2 text-muted">月 — 周 — 任务三层拆解，AI 时间切片自动排布。</p>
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

      {/* 生成面板 */}
      <section className="glass p-6">
        <h2 className="mb-4 font-bold text-ink">生成月度规划</h2>
        <div className="grid gap-4 md:grid-cols-3">
          <Field label="考试类型">
            <select className="input" value={form.examType} onChange={(e) => setForm({ ...form, examType: e.target.value })}>
              {["IELTS", "TOEFL", "CET4", "CET6", "考研英语", "GRE"].map((t) => (
                <option key={t}>{t}</option>
              ))}
            </select>
          </Field>
          <Field label="考试日期">
            <input type="date" className="input" value={form.examDate} onChange={(e) => setForm({ ...form, examDate: e.target.value })} />
          </Field>
          <Field label="目标总分">
            <input type="number" step="0.5" min="0" className="input" value={form.targetTotal} onChange={(e) => setForm({ ...form, targetTotal: e.target.value })} />
          </Field>
        </div>
        <div className="mt-5 flex justify-end">
          <button className="btn-primary" disabled={generating} onClick={generate}>
            {generating ? "生成中…" : "⚡ 生成规划草稿"}
          </button>
        </div>
      </section>

      {/* 调整建议 */}
      {adjust.data?.length > 0 && (
        <AdjustmentCards items={adjust.data} busy={busy} onAccept={(id) => act(() => langApi.acceptAdjustment(id), "已采纳调整")} onReject={(id) => act(() => langApi.rejectAdjustment(id), "已拒绝调整")} onUndo={(id) => act(() => langApi.undoAdjustment(id), "已撤销调整")} />
      )}

      {!data || !data.cycle ? (
        <EmptyState icon="🗺️" title="暂无长周期规划" desc="先设定目标与考试日期，生成你的月度备考规划。" />
      ) : (
        <CycleBody data={data} busy={busy} act={act} />
      )}
    </div>
  );
}

function AdjustmentCards({ items, busy, onAccept, onReject, onUndo }) {
  return (
    <section className="space-y-3">
      <h2 className="text-lg font-bold text-ink">📌 待处理调整建议</h2>
      {items.map((a) => (
        <div key={a.id} className="glass-soft flex flex-col gap-3 p-5 sm:flex-row sm:items-center">
          <div className="flex-1">
            <div className="flex flex-wrap items-center gap-2">
              <span className={`chip text-white ${a.source === "AUTO" ? "bg-indigo-400" : "bg-brand-400"}`}>
                {a.source === "AUTO" ? "自动执行" : "待处理"}
              </span>
              {a.scenario && <span className="chip bg-white/60 text-muted">{a.scenario}</span>}
              {a.triggerRate != null && <span className="chip bg-amber-100 text-amber-700">触发率 {a.triggerRate}%</span>}
            </div>
            <p className="mt-2 font-semibold text-ink">{a.title}</p>
            {a.description && <p className="mt-1 text-sm text-muted">{a.description}</p>}
          </div>
          <div className="flex shrink-0 gap-2">
            {a.source === "AUTO" ? (
              <button className="btn-ghost" disabled={busy} onClick={() => onUndo(a.id)}>撤销</button>
            ) : (
              <>
                <button className="btn-primary" disabled={busy} onClick={() => onAccept(a.id)}>采纳</button>
                <button className="btn-ghost" disabled={busy} onClick={() => onReject(a.id)}>拒绝</button>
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
      {/* 周期概览 + 草稿操作 */}
      <section className="glass flex flex-wrap items-center gap-6 p-6">
        <div className="flex-1">
          <div className="flex flex-wrap items-center gap-3">
            <h2 className="text-2xl font-bold text-ink">{c.examType}</h2>
            <span className="chip bg-white/70 text-brand-600">
              {c.startDate} → {c.endDate}
            </span>
            <span className={`chip ${c.status === "DRAFT" ? "bg-amber-100 text-amber-700" : "bg-emerald-100 text-emerald-700"}`}>
              {c.status === "DRAFT" ? "草稿" : "已生效"}
            </span>
          </div>
          <p className="mt-2 text-sm text-muted">
            目标 {c.targetTotal} 分 · 当前估分 {c.currentTotal ?? "—"} · 已完成 {data.doneCount}/{data.taskCount} 项任务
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
            <button className="btn-primary" disabled={busy} onClick={() => act(() => langApi.acceptCycle(c.id), "已采纳该规划")}>一键采纳</button>
            <button className="btn-ghost" disabled={busy} onClick={() => act(() => langApi.rejectCycle(c.id), "已拒绝草稿")}>拒绝</button>
          </div>
        )}
      </section>

      {/* 指标 */}
      <section className="grid gap-4 md:grid-cols-4">
        <div className="glass flex flex-col items-center gap-2 p-5">
          <Ring value={m.todayRate ?? 0} size={96} color="#ff7a1a">
            <b className="text-2xl text-ink">{m.todayRate ?? 0}%</b>
          </Ring>
          <span className="text-xs text-muted">今日完成率</span>
        </div>
        <div className="glass flex flex-col items-center gap-2 p-5">
          <Ring value={m.monthRate ?? 0} size={96} color="#ff6b5e">
            <b className="text-2xl text-ink">{m.monthRate ?? 0}%</b>
          </Ring>
          <span className="text-xs text-muted">月度进度</span>
        </div>
        <div className="glass flex flex-col items-center gap-2 p-5">
          <Ring value={m.recentAvgRate ?? 0} size={96} color="#fbbf24">
            <b className="text-2xl text-ink">{m.recentAvgRate ?? 0}%</b>
          </Ring>
          <span className="text-xs text-muted">近 7 日平均</span>
        </div>
        <div className="glass flex flex-col justify-center gap-3 p-5">
          <Stat label="今日" value={`${m.todayDone ?? 0}/${m.todayPlanned ?? 0}`} />
          <Stat label="本月已学" value={`${m.monthDone ?? 0} 分钟`} />
          <Stat label="逾期任务" value={`${m.overdueTaskCount ?? 0} 项`} accent={m.overdueTaskCount > 0} />
        </div>
      </section>

      {/* 月份 */}
      <section className="space-y-3">
        <h2 className="text-lg font-bold text-ink">📅 月度阶段</h2>
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {data.months?.map((mo) => (
            <div key={mo.monthKey} className="glass p-5">
              <div className="flex items-center justify-between">
                <h3 className="font-bold text-ink">{mo.label || mo.monthKey}</h3>
                <span className="chip bg-gradient-to-r from-brand-400 to-coral text-white">{mo.stageLabel || mo.stage}</span>
              </div>
              <p className="mt-1 text-xs text-muted">{mo.start} → {mo.end}</p>
              <div className="mt-3 grid grid-cols-2 gap-2 text-xs">
                <MiniStat label="可用" value={`${mo.availableMinutes}m`} />
                <MiniStat label="配额" value={`${mo.quotaMinutes}m`} />
                <MiniStat label="深度" value={`${mo.deepMinutes}m`} />
                <MiniStat label="碎片" value={`${mo.fragmentMinutes}m`} />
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

      {/* 任务列表 */}
      <section className="space-y-3">
        <h2 className="text-lg font-bold text-ink">✅ 任务清单</h2>
        <div className="grid gap-3">
          {data.tasks?.map((t) => (
            <CycleTaskRow key={t.taskId} task={t} busy={busy} onDelete={() => act(() => langApi.deleteTask(t.taskId), "任务已删除")} onSave={(title) => act(() => langApi.updateTask(t.taskId, { title }), "任务已修改")} />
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
        <p>{task.durationMinutes} 分钟 {task.actualMinutes ? `· 实际 ${task.actualMinutes}m` : ""}</p>
      </div>
      <div className="flex shrink-0 flex-col gap-1 opacity-0 transition-opacity group-hover:opacity-100">
        {editing ? (
          <>
            <button className="text-xs text-brand-600 hover:text-ink" disabled={busy} onClick={save}>保存</button>
            <button className="text-xs text-muted hover:text-ink" onClick={() => { setEditing(false); setTitle(task.title); }}>取消</button>
          </>
        ) : (
          <button className="text-xs text-muted hover:text-ink" onClick={() => { setEditing(true); setTitle(task.title); }}>编辑</button>
        )}
        <button className="text-xs text-rose-500" disabled={busy} onClick={onDelete}>删除</button>
      </div>
    </div>
  );
}
