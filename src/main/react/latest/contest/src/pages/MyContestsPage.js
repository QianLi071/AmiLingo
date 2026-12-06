import { useEffect, useState } from "react";
import { contestApi } from "../api";
import { formatDate, formatDateTime, formatError } from "../utils/formatError";

export default function MyContestsPage() {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [expandedId, setExpandedId] = useState(null);
  const [contestants, setContestants] = useState({});
  const [contestantErrors, setContestantErrors] = useState({});
  const [pendingId, setPendingId] = useState(null);

  useEffect(() => {
    let cancelled = false;
    contestApi.myCompetitions()
      .then((data) => {
        if (!cancelled) setItems(data || []);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "无法加载发布的比赛。"));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const loadContestants = (item, force = false) => {
    if (!force && contestants[item.id]) return;
    setPendingId(item.id);
    setContestantErrors((map) => ({ ...map, [item.id]: "" }));
    contestApi.contestants(item.id)
      .then((list) => setContestants((map) => ({ ...map, [item.id]: list || [] })))
      .catch((err) => setContestantErrors((map) => ({
        ...map,
        [item.id]: formatError(err, "无法加载报名名单。"),
      })))
      .finally(() => setPendingId(null));
  };

  const toggleContestants = (item) => {
    if (expandedId === item.id) {
      setExpandedId(null);
      return;
    }
    setExpandedId(item.id);
    loadContestants(item);
  };

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">MY COMPETITIONS</span>
          <h1>我发布的比赛</h1>
          <p>查看每场比赛的报名人数，并展开查看报名学生名单。</p>
        </div>
        <a className="button ghost" href="#/publish">发布新比赛</a>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}

      {loading ? (
        <div className="empty"><strong>正在加载比赛…</strong></div>
      ) : items.length === 0 ? (
        <div className="empty">
          <strong>还没有发布比赛</strong>
          <p>点击右上角「发布新比赛」创建第一场比赛。</p>
        </div>
      ) : (
        <div className="sub-list">
          {items.map((item) => {
            const expanded = expandedId === item.id;
            const list = contestants[item.id];
            return (
              <article className="sub-card column" key={item.id}>
                <div className="sub-main">
                  <div>
                    <h3>
                      {item.title}
                      <span className="tag inline">{item.category || "综合"}</span>
                    </h3>
                    <p>
                      {`比赛日期 ${formatDate(item.contestDate)}`}
                      {` · 报名截止 ${formatDate(item.registrationDeadline)}`}
                      {` · 已报名 ${item.registeredCount}${item.capacity == null ? " 人" : ` / ${item.capacity} 人`}`}
                    </p>
                  </div>
                  <button className="button ghost" onClick={() => toggleContestants(item)} disabled={pendingId === item.id}>
                    {pendingId === item.id
                      ? "加载中…"
                      : expanded
                        ? "收起名单"
                        : `查看报名学生（${item.registeredCount}）`}
                  </button>
                </div>

                {expanded && (
                  <div className="contestant-list">
                    <div className="contestant-head">
                      <span className="count">报名学生</span>
                      <button
                        type="button"
                        className="button ghost small"
                        onClick={() => loadContestants(item, true)}
                        disabled={pendingId === item.id}
                      >
                        {pendingId === item.id ? "加载中…" : "刷新名单"}
                      </button>
                    </div>
                    {pendingId === item.id && !list && <p className="count">正在加载报名学生…</p>}
                    {contestantErrors[item.id] && (
                      <p className="danger-text" role="alert">{contestantErrors[item.id]}</p>
                    )}
                    {list && list.length === 0 && <p className="count">还没有学生报名。</p>}
                    {list && list.map((student) => (
                      <div className="contestant" key={student.userId}>
                        <span>
                          <b>{student.displayName}</b>
                          {student.username ? ` · ${student.username}` : ""}
                        </span>
                        <span className="count">{formatDateTime(student.registeredAt)}</span>
                      </div>
                    ))}
                  </div>
                )}
              </article>
            );
          })}
        </div>
      )}
    </>
  );
}

