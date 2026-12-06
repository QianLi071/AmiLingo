import { useEffect, useState } from "react";
import { go, useHashRoute } from "./router";
import { contestApi } from "./api";
import CompetitionsPage from "./pages/CompetitionsPage";
import MyRegistrationsPage from "./pages/MyRegistrationsPage";
import PublishPage from "./pages/PublishPage";
import MyContestsPage from "./pages/MyContestsPage";
import { formatError } from "./utils/formatError";

const STUDENT_NAV = [
  ["competitions", "比赛广场"],
  ["registrations", "我的报名"],
];

const TEACHER_NAV = [
  ["competitions", "比赛广场"],
  ["publish", "发布比赛"],
  ["mine", "我发布的"],
];

export default function App() {
  const route = useHashRoute();
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState("");
  const [switching, setSwitching] = useState("");

  useEffect(() => {
    let cancelled = false;
    contestApi.profile()
      .then((data) => {
        if (!cancelled) setProfile(data);
      })
      .catch((err) => {
        if (!cancelled) setError(formatError(err, "无法加载竞赛区身份。"));
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const role = profile?.role === "TEACHER" ? "TEACHER" : "STUDENT";
  const nav = role === "TEACHER" ? TEACHER_NAV : STUDENT_NAV;

  useEffect(() => {
    if (!profile) return;
    if (!nav.some(([path]) => path === route.path)) {
      go("competitions");
    }
    // nav 由 role 决定，这里只需在身份或路径变化时校正
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [profile, role, route.path]);

  const switchRole = (next) => {
    if (switching || !profile || next === role) return;
    setSwitching(next);
    setError("");
    contestApi.updateProfile(next)
      .then((data) => setProfile(data))
      .catch((err) => setError(formatError(err, "切换身份失败。")))
      .finally(() => setSwitching(""));
  };

  let content;
  if (!profile) {
    content = (
      <div className="empty">
        <strong>{error ? "身份加载失败" : "正在进入竞赛区…"}</strong>
        {error && <p>{error}</p>}
      </div>
    );
  } else if (route.path === "registrations" && role === "STUDENT") {
    content = <MyRegistrationsPage />;
  } else if (route.path === "publish" && role === "TEACHER") {
    content = <PublishPage onPublished={() => go("competitions")} />;
  } else if (route.path === "mine" && role === "TEACHER") {
    content = <MyContestsPage />;
  } else {
    content = <CompetitionsPage profile={profile} />;
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="#/competitions">
          <span>A</span>
          <b>AmiLingo</b>
          <em>Contest</em>
        </a>
        <nav>
          {nav.map(([path, label]) => (
            <a
              key={path}
              className={route.path === path ? "active" : ""}
              href={`#/${path}`}
              aria-current={route.path === path ? "page" : undefined}
            >
              {label}
            </a>
          ))}
        </nav>
        <div className="role-switch" role="group" aria-label="竞赛区身份">
          <span title="当前身份">{profile ? profile.displayName : "访客"}</span>
          {profile?.roleSwitchEnabled ? (
            <>
              <button
                type="button"
                className={role === "STUDENT" ? "on" : ""}
                onClick={() => switchRole("STUDENT")}
                disabled={Boolean(switching)}
              >
                学生
              </button>
              <button
                type="button"
                className={role === "TEACHER" ? "on" : ""}
                onClick={() => switchRole("TEACHER")}
                disabled={Boolean(switching)}
              >
                老师
              </button>
            </>
          ) : (
            <span className={`role-badge ${role === "TEACHER" ? "teacher" : ""}`}>
              {role === "TEACHER" ? "老师" : "学生"}
            </span>
          )}
        </div>
        <a className="site-link" href="/">返回主站 ↗</a>
      </header>

      <main className="page">
        {profile && error && <div className="notice danger" role="alert">{error}</div>}
        {content}
      </main>

      <footer>
        <span>AmiLingo Contest · 比赛资讯与报名</span>
        <span>请以比赛主办方公布的信息为准。</span>
      </footer>
    </div>
  );
}

