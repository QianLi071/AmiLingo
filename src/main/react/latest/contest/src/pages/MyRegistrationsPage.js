import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatDate, formatError } from "../utils/formatError";

export default function MyRegistrationsPage() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [pendingId, setPendingId] = useState(null);

  useEffect(() => {
    let cancelled = false;
    contestApi.registrations()
      .then((data) => {
        if (!cancelled) setItems(data || []);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const cancel = (item) => {
    setPendingId(item.contestId);
    setError("");
    setNotice("");
    contestApi.cancelRegistration(item.contestId)
      .then(() => {
        setNotice(`已取消「${item.contestTitle}」的报名。`);
        // 以服务端为准刷新报名记录。
        return contestApi.registrations()
          .then((data) => setItems(data || []))
          .catch(() => setError("取消已成功，但刷新列表失败，请手动刷新。"));
      })
      .catch((err) => setError(formatError(err, "取消报名失败。")))
      .finally(() => setPendingId(null));
  };

  const activeCount = items.filter((item) => item.status === "REGISTERED").length;

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">MY REGISTRATIONS</span>
          <h1>我的报名</h1>
          <p>这里汇总你报名的所有比赛，当前有效报名 {activeCount} 场。</p>
        </div>
        <a className="button ghost" href="#/competitions">去比赛广场</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      {loading ? (
        <div className="empty"><strong>正在加载报名记录…</strong></div>
      ) : items.length === 0 ? (
        <div className="empty">
          <strong>还没有报名任何比赛</strong>
          <p>去「比赛广场」挑选一场感兴趣的比赛吧。</p>
        </div>
      ) : (
        <div className="sub-list">
          {items.map((item) => {
            const active = item.status === "REGISTERED";
            return (
              <article className="sub-card" key={item.id}>
                <div>
                  <h3>{item.contestTitle}</h3>
                  <p>
                    {[item.category, item.organizer].filter(Boolean).join(" · ") || "比赛信息暂不可用"}
                    {` · 比赛日期 ${formatDate(item.contestDate)}`}
                    {` · 报名截止 ${formatDate(item.registrationDeadline)}`}
                  </p>
                </div>
                <div className="sub-actions">
                  <span className={`pill ${active ? "" : "off"}`}>{active ? "已报名" : "已取消"}</span>
                  {active && (
                    <button
                      className="button ghost"
                      onClick={() => cancel(item)}
                      disabled={pendingId === item.contestId}
                    >
                      {pendingId === item.contestId ? "处理中…" : "取消报名"}
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}
    </>
  );
}

