import { useMemo, useState } from "react";
import { contestApi } from "../api";
import useContests from "../hooks/useContests";
import { formatDate, formatError } from "../utils/formatError";

export default function CompetitionsPage({ profile }) {
  const { items, loading, error, setError, refresh } = useContests();
  const [notice, setNotice] = useState("");
  const [keyword, setKeyword] = useState("");
  const [category, setCategory] = useState("ALL");
  const [pendingId, setPendingId] = useState(null);

  const categories = useMemo(
    () => Array.from(new Set(items.map((item) => item.category).filter(Boolean))),
    [items]
  );

  const visible = useMemo(() => {
    const text = keyword.trim().toLowerCase();
    return items.filter((item) => {
      if (category !== "ALL" && item.category !== category) return false;
      if (!text) return true;
      return [item.title, item.organizer, item.location, item.category]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(text));
    });
  }, [items, keyword, category]);

  const isStudent = profile?.role !== "TEACHER";

  const toggleRegistration = (item) => {
    setPendingId(item.id);
    setError("");
    setNotice("");
    const cancelling = item.registeredByMe;
    const action = cancelling
      ? contestApi.cancelRegistration(item.id)
      : contestApi.register(item.id);
    action
      .then(() => {
        setNotice(
          cancelling
            ? `已取消「${item.title}」的报名。`
            : `报名成功：「${item.title}」，请留意比赛时间。`
        );
        // 以服务端为准刷新报名人数与状态，避免本地拼接产生偏差。
        return refresh({ silent: true });
      })
      .catch((err) => setError(formatError(err, "操作失败，请稍后重试。")))
      .finally(() => setPendingId(null));
  };

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">CONTEST · COMPETITIONS</span>
          <h1>{isStudent ? "发现比赛，报名参加" : "比赛资讯与报名情况"}</h1>
          <p>
            {isStudent
              ? "浏览学校与机构发布的比赛，选择感兴趣的项目报名，报名后可随时取消。"
              : "查看已发布的比赛和实时报名人数，切换到「我发布的」即可管理自己发布的比赛。"}
          </p>
        </div>
        <button className="button ghost" onClick={() => refresh()} disabled={loading}>
          刷新
        </button>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      <div className="toolbar">
        <input
          type="search"
          placeholder="搜索比赛名称 / 主办方 / 地点"
          value={keyword}
          onChange={(event) => setKeyword(event.target.value)}
        />
        <select value={category} onChange={(event) => setCategory(event.target.value)}>
          <option value="ALL">全部类别</option>
          {categories.map((value) => (
            <option key={value} value={value}>{value}</option>
          ))}
        </select>
        <span className="count">共 {visible.length} 场比赛</span>
      </div>

      {loading ? (
        <div className="empty"><strong>正在加载比赛…</strong></div>
      ) : visible.length === 0 ? (
        <div className="empty">
          <strong>没有找到匹配的比赛</strong>
          <p>{items.length === 0 ? "稍后再来看看，或请老师在「发布比赛」中创建。" : "换个关键词或类别试试。"}</p>
        </div>
      ) : (
        <div className="card-grid">
          {visible.map((item) => {
            const status = statusOf(item);
            const pending = pendingId === item.id;
            return (
              <article className="event-card" key={item.id}>
                <div className="event-top">
                  <span className="tag">{item.category || "综合"}</span>
                  <span className={`pill ${status.cls}`}>{status.text}</span>
                </div>
                <h2>{item.title}</h2>
                <p className="desc">{item.description || "暂无比赛简介。"}</p>
                <dl>
                  <div><dt>主办方</dt><dd>{item.organizer || "—"}</dd></div>
                  <div><dt>地点</dt><dd>{item.location || "—"}</dd></div>
                  <div><dt>比赛日期</dt><dd>{formatDate(item.contestDate)}</dd></div>
                  <div><dt>报名截止</dt><dd>{formatDate(item.registrationDeadline)}</dd></div>
                  <div>
                    <dt>报名人数</dt>
                    <dd>{item.capacity == null ? `${item.registeredCount} 人` : `${item.registeredCount} / ${item.capacity}`}</dd>
                  </div>
                  <div><dt>联系方式</dt><dd>{item.contact || "—"}</dd></div>
                </dl>
                <div className="card-foot">
                  <span className="count">
                    发布者：{item.createdByName}
                    {item.mine ? "（我）" : ""}
                  </span>
                  {isStudent ? (
                    item.registeredByMe ? (
                      <button className="button ghost" onClick={() => toggleRegistration(item)} disabled={pending}>
                        {pending ? "处理中…" : "取消报名"}
                      </button>
                    ) : (
                      <button
                        className="button"
                        onClick={() => toggleRegistration(item)}
                        disabled={pending || item.deadlinePassed || item.full}
                      >
                        {pending
                          ? "报名中…"
                          : item.deadlinePassed
                            ? "报名已截止"
                            : item.full
                              ? "名额已满"
                              : "立即报名"}
                      </button>
                    )
                  ) : (
                    <a className="button ghost" href="#/mine">管理我的比赛</a>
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

function statusOf(item) {
  if (item.deadlinePassed) return { text: "报名已截止", cls: "off" };
  if (item.full) return { text: "名额已满", cls: "warn" };
  return { text: "报名中", cls: "" };
}

