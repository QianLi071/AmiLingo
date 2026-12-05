import { useState, useEffect } from "react";
import { useAsync, Spinner, ErrorState, Toast } from "../ui";
import { langApi } from "../api";

const DAYS = ["周一", "周二", "周三", "周四", "周五", "周六", "周日"];
const BLOCK_TYPES = ["CLASS", "WORK", "REST", "OTHER"];
const TYPE_LABELS = { CLASS: "上课", WORK: "工作", REST: "休息", OTHER: "其他" };
const TYPE_COLORS = {
  CLASS: "from-brand-400/80 to-coral/70",
  WORK: "from-sky-400/70 to-indigo-400/70",
  REST: "from-emerald-400/70 to-teal-400/70",
  OTHER: "from-slate-400/60 to-slate-500/60"
};

export default function SchedulePage() {
  const schedule = useAsync(() => langApi.getSchedule());
  const [blocks, setBlocks] = useState([]); // {blockId, startTime, endTime, blockType, title, dayOfWeek}
  const [saving, setSaving] = useState(false);
  const [toast, setToast] = useState(null);

  useEffect(() => {
    if (schedule.data?.days) {
      const list = [];
      schedule.data.days.forEach((d) => {
        (d.blocks || []).forEach((b) =>
          list.push({
            blockId: b.blockId,
            startTime: b.startTime?.slice(0, 5) || "",
            endTime: b.endTime?.slice(0, 5) || "",
            blockType: b.blockType || "OTHER",
            title: b.title || "",
            dayOfWeek: d.dayOfWeek
          })
        );
      });
      setBlocks(list);
    }
  }, [schedule.data]);

  const flash = (type, message) => {
    setToast({ type, message });
    setTimeout(() => setToast(null), 2600);
  };

  const addBlock = (day) => {
    setBlocks((prev) => [
      ...prev,
      { blockId: `tmp-${Date.now()}`, startTime: "09:00", endTime: "10:30", blockType: "CLASS", title: "", dayOfWeek: day }
    ]);
  };

  const updateBlock = (id, patch) => {
    setBlocks((prev) => prev.map((b) => (b.blockId === id ? { ...b, ...patch } : b)));
  };

  const removeBlock = (id) => setBlocks((prev) => prev.filter((b) => b.blockId !== id));

  const save = async () => {
    setSaving(true);
    try {
      const payload = blocks.map((b) => ({
        dayOfWeek: b.dayOfWeek,
        startTime: b.startTime,
        endTime: b.endTime,
        blockType: b.blockType,
        title: b.title
      }));
      await langApi.saveSchedule({ blocks: payload });
      flash("success", "课表已保存");
      schedule.reload();
    } catch (e) {
      flash("error", e.message);
    } finally {
      setSaving(false);
    }
  };

  if (schedule.loading) return <Spinner />;
  if (schedule.error) return <ErrorState error={schedule.error} onRetry={schedule.reload} />;

  const totalFree = schedule.data?.totalFreeMinutes ?? 0;

  return (
    <div className="space-y-6">
      <Toast toast={toast} />
      <header className="animate-fadeUp flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="eyebrow">每周课表</p>
          <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">标记你的可用时间</h1>
          <p className="mt-2 text-muted">
            AI 会避开忙碌时段，把学习任务插进空闲时间。本周空闲约{" "}
            <b className="text-brand-600">{(totalFree / 60).toFixed(1)} 小时</b>。
          </p>
        </div>
        <button className="btn-primary" disabled={saving} onClick={save}>
          {saving ? "保存中…" : "保存课表"}
        </button>
      </header>

      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
        {DAYS.map((day, i) => {
          const dayBlocks = blocks.filter((b) => b.dayOfWeek === i + 1);
          return (
            <div key={day} className="glass flex flex-col gap-2.5 p-4">
              <div className="flex items-center justify-between">
                <h3 className="font-bold text-ink">{day}</h3>
                <button
                  className="grid h-7 w-7 place-items-center rounded-lg bg-white/70 text-lg text-brand-600 hover:bg-white"
                  onClick={() => addBlock(i + 1)}
                  title="添加时段"
                >
                  +
                </button>
              </div>

              {dayBlocks.length === 0 && (
                <p className="rounded-xl border border-dashed border-white/60 py-6 text-center text-xs text-muted">
                  暂无安排
                </p>
              )}

              {dayBlocks.map((b) => (
                <div key={b.blockId} className={`rounded-xl bg-gradient-to-br ${TYPE_COLORS[b.blockType] || TYPE_COLORS.OTHER} p-3 text-white`}>
                  <div className="mb-2 flex items-center gap-1.5">
                    <select
                      className="w-full rounded-md border-0 bg-white/25 px-1.5 py-1 text-xs font-semibold text-white outline-none [&>option]:text-ink"
                      value={b.blockType}
                      onChange={(e) => updateBlock(b.blockId, { blockType: e.target.value })}
                    >
                      {BLOCK_TYPES.map((t) => (
                        <option key={t} value={t}>
                          {TYPE_LABELS[t]}
                        </option>
                      ))}
                    </select>
                    <button
                      className="shrink-0 rounded-md bg-white/25 px-1.5 py-1 text-xs font-bold hover:bg-white/40"
                      onClick={() => removeBlock(b.blockId)}
                      title="删除"
                    >
                      ✕
                    </button>
                  </div>
                  <div className="flex items-center gap-2 text-xs">
                    <input
                      type="time"
                      className="w-full rounded-md border-0 bg-white/25 px-1 py-1 text-white outline-none [&::-webkit-calendar-picker-indicator]:invert"
                      value={b.startTime}
                      onChange={(e) => updateBlock(b.blockId, { startTime: e.target.value })}
                    />
                    <span className="text-white/80">–</span>
                    <input
                      type="time"
                      className="w-full rounded-md border-0 bg-white/25 px-1 py-1 text-white outline-none [&::-webkit-calendar-picker-indicator]:invert"
                      value={b.endTime}
                      onChange={(e) => updateBlock(b.blockId, { endTime: e.target.value })}
                    />
                  </div>
                  <input
                    className="mt-2 w-full rounded-md border-0 bg-white/25 px-2 py-1 text-xs text-white placeholder:text-white/70 outline-none"
                    placeholder="备注（可选）"
                    value={b.title}
                    onChange={(e) => updateBlock(b.blockId, { title: e.target.value })}
                  />
                </div>
              ))}
            </div>
          );
        })}
      </div>
    </div>
  );
}
