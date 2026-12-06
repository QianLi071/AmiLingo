import { useState, useEffect } from "react";
import { useAsync, Spinner, ErrorState, Toast } from "../ui";
import { langApi } from "../api";

const DAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
const BLOCK_TYPES = ["CLASS", "WORK", "REST", "OTHER"];
const TYPE_LABELS = { CLASS: "Class", WORK: "Work", REST: "Rest", OTHER: "Other" };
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
      flash("success", "Schedule saved");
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
          <p className="eyebrow">Weekly Schedule</p>
          <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">Mark your available time</h1>
          <p className="mt-2 text-muted">
            AI avoids your busy times and fits study tasks into free slots. About{" "}
            <b className="text-brand-600">{(totalFree / 60).toFixed(1)} hours</b> free this week.
          </p>
        </div>
        <button className="btn-primary" disabled={saving} onClick={save}>
          {saving ? "Saving…" : "Save schedule"}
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
                  title="Add block"
                >
                  +
                </button>
              </div>

              {dayBlocks.length === 0 && (
                <p className="rounded-xl border border-dashed border-white/60 py-6 text-center text-xs text-muted">
                  No blocks yet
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
                      title="Delete"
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
                    placeholder="Note (optional)"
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
