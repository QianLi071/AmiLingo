import { useCallback, useEffect, useRef, useState } from "react";
import { contestApi } from "../api";
import TrendingCarousel from "../components/TrendingCarousel";
import { categoryArt } from "../utils/categoryArt";
import { formatDate, formatError } from "../utils/formatError";

const PAGE_SIZE = 9;

function readFilters() {
  const raw = window.location.hash.replace(/^#\/?/, "");
  const queryPart = raw.includes("?") ? raw.slice(raw.indexOf("?") + 1) : "";
  const query = new URLSearchParams(queryPart);
  return {
    keyword: query.get("keyword") || "",
    category: query.get("category") || "ALL",
    status: query.get("status") || "ALL",
    sort: query.get("sort") || "newest",
    page: Math.max(0, Number(query.get("page")) || 0),
  };
}

function writeFilters({ keyword, category, status, sort, page }) {
  const query = new URLSearchParams();
  if (keyword) query.set("keyword", keyword);
  if (category && category !== "ALL") query.set("category", category);
  if (status && status !== "ALL") query.set("status", status);
  if (sort && sort !== "newest") query.set("sort", sort);
  if (page > 0) query.set("page", String(page));
  const suffix = query.toString();
  const next = `#/competitions${suffix ? `?${suffix}` : ""}`;
  if (window.location.hash !== next) {
    window.history.replaceState(null, "", next);
  }
}

export default function CompetitionsPage({ profile }) {
  const initial = useRef(readFilters());
  const [keyword, setKeyword] = useState(initial.current.keyword);
  const [category, setCategory] = useState(initial.current.category);
  const [status, setStatus] = useState(initial.current.status);
  const [sort, setSort] = useState(initial.current.sort);
  const [page, setPage] = useState(initial.current.page);
  const [data, setData] = useState({ items: [], total: 0, page: 0, size: PAGE_SIZE, categories: [] });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [pendingId, setPendingId] = useState(null);
  const requestSeq = useRef(0);

  const load = useCallback(({ silent = false } = {}) => {
    // 只接受最后一次请求的结果，避免快速输入时旧响应覆盖新结果。
    const seq = requestSeq.current + 1;
    requestSeq.current = seq;
    if (!silent) setLoading(true);
    setError("");
    return contestApi.searchCompetitions({ keyword, category, status, sort, page, size: PAGE_SIZE })
      .then((result) => {
        if (seq !== requestSeq.current) return null;
        setData(result || { items: [], total: 0, page: 0, size: PAGE_SIZE, categories: [] });
        return result;
      })
      .catch((err) => {
        if (seq !== requestSeq.current) return null;
        setError(formatError(err, "Unable to load competitions."));
        return null;
      })
      .finally(() => {
        if (seq === requestSeq.current) setLoading(false);
      });
  }, [keyword, category, status, sort, page]);

  // Debounce keyword changes; other filters apply immediately.
  useEffect(() => {
    const timer = setTimeout(() => {
      writeFilters({ keyword, category, status, sort, page });
      load();
    }, keyword === initial.current.keyword ? 0 : 300);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [keyword, category, status, sort, page]);

  const resetPage = (setter) => (value) => {
    setter(value);
    setPage(0);
  };

  const items = data.items || [];
  const categories = data.categories || [];
  const totalPages = Math.max(1, Math.ceil((data.total || 0) / PAGE_SIZE));
  const isStudent = profile?.role !== "TEACHER";
  const hasFilters = keyword || category !== "ALL" || status !== "ALL" || sort !== "newest";

  const toggleRegistration = (item) => {
    setPendingId(item.id);
    setError("");
    setNotice("");
    const cancelling = isJoined(item);
    const action = cancelling
      ? contestApi.cancelRegistration(item.id)
      : contestApi.register(item.id);
    action
      .then((result) => {
        setNotice(
          cancelling
            ? item.myRegistrationStatus === "PENDING"
              ? `Registration request cancelled for “${item.title}”.`
              : `Registration cancelled for “${item.title}”.`
            : result?.status === "PENDING"
              ? `Request submitted for “${item.title}”. The organizer will review it.`
              : result?.status === "WAITLIST"
                ? `The competition is full. You are on the waitlist for “${item.title}”.`
                : `Registered for “${item.title}”. Please note the schedule.`
        );
        return load({ silent: true });
      })
      .catch((err) => setError(formatError(err, "Action failed. Please try again.")))
      .finally(() => setPendingId(null));
  };

  const clearFilters = () => {
    setKeyword("");
    setCategory("ALL");
    setStatus("ALL");
    setSort("newest");
    setPage(0);
  };

  return (
    <>
      <header className="page-header">
        <div>
          <span className="eyebrow">CONTEST · COMPETITIONS</span>
          <h1>{isStudent ? "Discover competitions and sign up" : "Competition updates and registrations"}</h1>
          <p>
            {isStudent
              ? "Browse competitions posted by schools and organizations, register for the ones you like, and cancel anytime."
              : "See published competitions and live registration counts. Open “My competitions” to manage the ones you posted."}
          </p>
        </div>
        <button className="button ghost" onClick={() => load()} disabled={loading}>
          Refresh
        </button>
      </header>

      {error && <div className="notice danger" role="alert">{error}</div>}
      {notice && <div className="notice" role="status">{notice}</div>}

      {!loading && items.length > 0 && <TrendingCarousel items={items} />}

      <div className="toolbar" data-tour="competitions-toolbar">
        <input
          type="search"
          placeholder="Search by title, organizer, or location"
          value={keyword}
          onChange={(event) => resetPage(setKeyword)(event.target.value)}
          maxLength={120}
        />
        <select value={category} onChange={(event) => resetPage(setCategory)(event.target.value)}>
          <option value="ALL">All categories</option>
          {categories.map((value) => (
            <option key={value} value={value}>{value}</option>
          ))}
        </select>
        <select value={status} onChange={(event) => resetPage(setStatus)(event.target.value)} aria-label="Registration status">
          <option value="ALL">All statuses</option>
          <option value="OPEN">Open</option>
          <option value="CLOSED">Closed</option>
        </select>
        <select value={sort} onChange={(event) => resetPage(setSort)(event.target.value)} aria-label="Sort competitions">
          <option value="newest">Newest first</option>
          <option value="deadline">Deadline soonest</option>
          <option value="popular">Most popular</option>
        </select>
        <span className="count">{data.total || 0} competition{(data.total || 0) === 1 ? "" : "s"}</span>
        {hasFilters && (
          <button type="button" className="button ghost small" onClick={clearFilters}>Clear filters</button>
        )}
      </div>

      {loading && items.length === 0 ? (
        <div className="card-grid" aria-busy="true" aria-label="Loading competitions">
          {Array.from({ length: 6 }).map((_, index) => (
            <div className="event-card skeleton-card" key={index}>
              <span className="skeleton skeleton-line short" />
              <span className="skeleton skeleton-line title" />
              <span className="skeleton skeleton-line" />
              <span className="skeleton skeleton-line" />
              <span className="skeleton skeleton-line medium" />
            </div>
          ))}
        </div>
      ) : items.length === 0 ? (
        <div className="empty">
          <strong>No matching competitions</strong>
          <p>Try a different keyword, category, or status.</p>
        </div>
      ) : (
        <>
          <div className="card-grid">
            {items.map((item) => {
              const status = statusOf(item);
              const pending = pendingId === item.id;
              return (
                <article className="event-card" key={item.id}>
                  <img className="card-art" src={categoryArt(item.category)} alt="" aria-hidden="true" />
                  <div className="event-top">
                    <span className="tag">{item.category || "General"}</span>
                    <span className={`pill ${status.cls}`}>{status.text}</span>
                  </div>
                  <h2>{item.title}</h2>
                  <p className="desc">{item.description || "No description provided."}</p>
                  <dl>
                    <div><dt>Organizer</dt><dd>{item.organizer || "—"}</dd></div>
                    <div><dt>Location</dt><dd>{item.location || "—"}</dd></div>
                    <div><dt>Date</dt><dd>{formatDate(item.contestDate)}</dd></div>
                    <div><dt>Deadline</dt><dd>{formatDate(item.registrationDeadline)}</dd></div>
                    <div>
                      <dt>Registered</dt>
                      <dd>
                        {item.capacity == null ? `${item.registeredCount}` : `${item.registeredCount} / ${item.capacity}`}
                        {item.waitlistCount > 0 ? ` · waitlist ${item.waitlistCount}` : ""}
                      </dd>
                    </div>
                    <div><dt>Contact</dt><dd>{item.contact || "—"}</dd></div>
                  </dl>
                  <a className="detail-link" href={`#/competition?id=${item.id}`}>Read full report →</a>
                  <div className="card-foot">
                    <span className="count">
                      Hosted by: {item.createdByName}
                      {item.mine ? " (you)" : ""}
                    </span>
                    {isStudent ? (
                      isJoined(item) ? (
                        <span className="card-actions">
                          {item.myRegistrationStatus === "PENDING" && (
                            <span className="pill warn">Pending approval</span>
                          )}
                          <button className="button ghost" onClick={() => toggleRegistration(item)} disabled={pending}>
                            {pending
                              ? "Working…"
                              : item.myRegistrationStatus === "PENDING"
                                ? "Cancel request"
                                : item.waitlistedByMe
                                  ? "Leave waitlist"
                                  : "Cancel registration"}
                          </button>
                        </span>
                      ) : (
                        <button
                          className="button"
                          onClick={() => toggleRegistration(item)}
                          disabled={pending || item.deadlinePassed || item.ended}
                        >
                          {pending
                            ? "Registering…"
                            : item.ended
                              ? "Competition ended"
                              : item.deadlinePassed
                                ? "Registration closed"
                                : item.full
                                  ? "Join waitlist"
                                  : item.requiresApproval
                                    ? "Request to join"
                                    : "Register now"}
                        </button>
                      )
                    ) : (
                      <a className="button ghost" href="#/mine">Manage my competitions</a>
                    )}
                  </div>
                </article>
              );
            })}
          </div>

          {totalPages > 1 && (
            <nav className="pagination" aria-label="Competition pages">
              <button
                type="button"
                className="button ghost small"
                onClick={() => setPage((current) => Math.max(0, current - 1))}
                disabled={page <= 0 || loading}
              >
                ← Previous
              </button>
              <span className="count">Page {page + 1} of {totalPages}</span>
              <button
                type="button"
                className="button ghost small"
                onClick={() => setPage((current) => (current + 1 < totalPages ? current + 1 : current))}
                disabled={page + 1 >= totalPages || loading}
              >
                Next →
              </button>
            </nav>
          )}
        </>
      )}
    </>
  );
}

function isJoined(item) {
  return Boolean(item.registeredByMe || item.waitlistedByMe || item.myRegistrationStatus === "PENDING");
}

function statusOf(item) {
  if (item.status === "CANCELLED") return { text: "Removed", cls: "off" };
  if (item.ended) return { text: "Ended", cls: "off" };
  if (item.status === "CLOSED" || item.deadlinePassed) return { text: "Registration closed", cls: "off" };
  if (item.full) return { text: "Full · waitlist open", cls: "warn" };
  return { text: "Open", cls: "" };
}