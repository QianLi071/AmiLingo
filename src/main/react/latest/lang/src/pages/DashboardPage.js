import { useAsync, Spinner, ErrorState, EmptyState, Ring, Bar, sectionColor } from "../ui";
import { langApi } from "../api";
import { go } from "../router";

export default function DashboardPage() {
  const goal = useAsync(() => langApi.getGoal());
  const cycle = useAsync(() => langApi.getCurrentCycle());

  const loading = goal.loading || cycle.loading;
  const error = goal.error || cycle.error;

  if (loading) return <Spinner />;
  if (error) return <ErrorState error={error} onRetry={() => { goal.reload(); cycle.reload(); }} />;

  const g = goal.data;
  const c = cycle.data;

  return (
    <div className="space-y-6">
      {/* Hero */}
      <section className="glass animate-fadeUp relative overflow-hidden p-8 md:p-12">
        <div className="absolute -right-16 -top-16 h-64 w-64 rounded-full bg-gradient-to-br from-brand-300/40 to-rose/30 blur-2xl" />
        <p className="eyebrow">AmiLingo Lang</p>
        <h1 className="mt-3 max-w-2xl text-3xl font-bold leading-tight text-ink md:text-5xl">
          把语言学习，
          <br />
          交给<span className="bg-gradient-to-r from-brand-500 to-coral bg-clip-text text-transparent">智能规划</span>。
        </h1>
        <p className="mt-4 max-w-xl text-base text-muted md:text-lg">
          AI 拆解你的备考目标，自动排布每周任务，实时评分写作与口语，一路陪你到考场。
        </p>
        <div className="mt-7 flex flex-wrap gap-3">
          <button className="btn-primary" onClick={() => go("goal")}>
            设定考试目标 →
          </button>
          <button className="btn-ghost" onClick={() => go("cycle")}>
            查看长周期规划
          </button>
        </div>
      </section>

      {/* 关键指标 */}
      {c ? (
        <MetricsGrid cycle={c} goal={g} />
      ) : g ? (
        <GoalBanner goal={g} />
      ) : (
        <EmptyState
          icon="🎯"
          title="还没有设定目标"
          desc="先设定你的考试目标与目标分数，AmiLingo 才能为你量身规划。"
          action={
            <button className="btn-primary" onClick={() => go("goal")}>
              立即设定
            </button>
          }
        />
      )}

      {/* 快捷入口 */}
      <section className="grid gap-4 md:grid-cols-3">
        {[
          ["📅", "每周课表", "标记可用时间", "schedule"],
          ["🗓️", "周计划", "AI 生成每日任务", "plan"],
          ["✍️", "写作评分", "即时批改 + 范文", "writing"]
        ].map(([icon, title, desc, path]) => (
          <button
            key={path}
            onClick={() => go(path)}
            className="glass-soft group flex items-center gap-4 p-5 text-left transition-all hover:-translate-y-1 hover:bg-white/60"
          >
            <span className="grid h-12 w-12 place-items-center rounded-2xl bg-gradient-to-br from-brand-100 to-rose/30 text-2xl">
              {icon}
            </span>
            <span>
              <b className="block text-ink">{title}</b>
              <small className="text-muted">{desc}</small>
            </span>
          </button>
        ))}
      </section>
    </div>
  );
}

function MetricsGrid({ cycle, goal }) {
  const m = cycle.metrics || {};
  const today = m.todayRate ?? 0;
  const month = m.monthRate ?? 0;
  const done = cycle.doneCount ?? 0;
  const total = cycle.taskCount ?? 0;

  return (
    <section className="space-y-4">
      <div className="flex items-end justify-between">
        <h2 className="text-xl font-bold text-ink">今日进度</h2>
        {goal?.examType && <span className="chip bg-white/70 text-brand-600">{goal.examType}</span>}
      </div>

      <div className="grid gap-4 md:grid-cols-4">
        <div className="glass flex flex-col items-center gap-3 p-6">
          <Ring value={today} size={120} color="#ff7a1a">
            <b className="text-3xl text-ink">{today}%</b>
            <span className="text-[10px] text-muted">今日完成率</span>
          </Ring>
          <p className="text-xs text-muted">
            已完成 {m.todayDone ?? 0} / {m.todayPlanned ?? 0} 项
          </p>
        </div>

        <div className="glass flex flex-col items-center gap-3 p-6">
          <Ring value={month} size={120} color="#ff6b5e">
            <b className="text-3xl text-ink">{month}%</b>
            <span className="text-[10px] text-muted">月度进度</span>
          </Ring>
          <p className="text-xs text-muted">
            已学 {m.monthDone ?? 0} / {m.monthQuota ?? 0} 分钟
          </p>
        </div>

        <div className="glass col-span-1 flex flex-col justify-center gap-4 p-6">
          <div>
            <div className="mb-2 flex justify-between text-sm">
              <span className="text-muted">任务完成</span>
              <b className="text-ink">
                {done} / {total}
              </b>
            </div>
            <Bar value={total ? (done / total) * 100 : 0} color="linear-gradient(90deg,#ff9d33,#ff6b5e)" />
          </div>
          <div>
            <div className="mb-2 flex justify-between text-sm">
              <span className="text-muted">近 7 日平均完成率</span>
              <b className="text-ink">{m.recentAvgRate ?? 0}%</b>
            </div>
            <Bar value={m.recentAvgRate ?? 0} color="linear-gradient(90deg,#ff8fab,#ff6b5e)" />
          </div>
          {(m.overdueTaskCount ?? 0) > 0 && (
            <p className="rounded-xl bg-rose/20 px-3 py-2 text-xs font-medium text-rose-600">
              ⚠️ 有 {m.overdueTaskCount} 项任务逾期（{m.overdueMinutes} 分钟）
            </p>
          )}
        </div>

        <div className="glass col-span-1 flex flex-col justify-center gap-3 p-6">
          <h3 className="text-sm font-bold text-ink">各科进度</h3>
          {Object.entries(cycle.metrics && cycle.months?.length ? sectionBreakdown(cycle) : {}).map(
            ([sec, pct]) => (
              <div key={sec}>
                <div className="mb-1 flex justify-between text-xs">
                  <span className="text-muted">{sec}</span>
                  <b className="text-ink">{pct}%</b>
                </div>
                <Bar value={pct} color={sectionColor(sec)} />
              </div>
            )
          )}
        </div>
      </div>
    </section>
  );
}

function sectionBreakdown(cycle) {
  // 基于各月配额按科目聚合完成度
  const quota = {};
  cycle.months?.forEach((mo) => {
    Object.entries(mo.quotaBySection || {}).forEach(([k, v]) => {
      quota[k] = (quota[k] || 0) + v;
    });
  });
  const total = Object.values(quota).reduce((a, b) => a + b, 0) || 1;
  return Object.fromEntries(Object.entries(quota).map(([k, v]) => [k, Math.round((v / total) * 100)]));
}

function GoalBanner({ goal }) {
  return (
    <section className="glass p-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="eyebrow">当前目标</p>
          <h2 className="mt-2 text-2xl font-bold text-ink">
            {goal.examType} · 目标 {goal.targetTotal} 分
          </h2>
          <p className="mt-1 text-sm text-muted">
            考试日期 {goal.examDate || "未设定"} · {goal.region || ""}
          </p>
        </div>
        <button className="btn-ghost" onClick={() => go("cycle")}>
          生成长周期规划 →
        </button>
      </div>
    </section>
  );
}
