import { useEffect, useState } from "react";
import { go, useHashRoute } from "./router";
import { contestApi } from "./api";
import CompetitionsPage from "./pages/CompetitionsPage";
import MyRegistrationsPage from "./pages/MyRegistrationsPage";
import PublishPage from "./pages/PublishPage";
import MyContestsPage from "./pages/MyContestsPage";
import CompetitionDetailPage from "./pages/CompetitionDetailPage";
import { formatError } from "./utils/formatError";

const STUDENT_NAV = [
  ["competitions", "Competitions"],
  ["registrations", "My registrations"],
];

const TEACHER_NAV = [
  ["competitions", "Competitions"],
  ["publish", "Publish"],
  ["mine", "My competitions"],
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
        if (!cancelled) setError(formatError(err, "Unable to load your contest profile."));
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const role = profile?.role === "TEACHER" ? "TEACHER" : "STUDENT";
  const nav = role === "TEACHER" ? TEACHER_NAV : STUDENT_NAV;

  useEffect(() => {
    if (!profile) return;
    if (route.path !== "competition" && !nav.some(([path]) => path === route.path)) {
      go("competitions");
    }
    // Only correct the route when the role or path changes.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [profile, role, route.path]);

  const switchRole = (next) => {
    if (switching || !profile || next === role) return;
    setSwitching(next);
    setError("");
    contestApi.updateProfile(next)
      .then((data) => setProfile(data))
      .catch((err) => setError(formatError(err, "Unable to switch role.")))
      .finally(() => setSwitching(""));
  };

  let content;
  if (!profile) {
    content = (
      <div className="empty">
        <strong>{error ? "Unable to load profile" : "Entering the contest area…"}</strong>
        {error && <p>{error}</p>}
      </div>
    );
  } else if (route.path === "competition" && route.query.get("id")) {
    content = <CompetitionDetailPage profile={profile} contestId={route.query.get("id")} />;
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
              className={route.path === path || (path === "competitions" && route.path === "competition") ? "active" : ""}
              href={`#/${path}`}
              aria-current={route.path === path || (path === "competitions" && route.path === "competition") ? "page" : undefined}
            >
              {label}
            </a>
          ))}
        </nav>
        <div className="role-switch" role="group" aria-label="Contest role">
          <span title="Current role">{profile ? profile.displayName : "Guest"}</span>
          {profile?.roleSwitchEnabled ? (
            <>
              <button
                type="button"
                className={role === "STUDENT" ? "on" : ""}
                onClick={() => switchRole("STUDENT")}
                disabled={Boolean(switching)}
              >
                Student
              </button>
              <button
                type="button"
                className={role === "TEACHER" ? "on" : ""}
                onClick={() => switchRole("TEACHER")}
                disabled={Boolean(switching)}
              >
                Teacher
              </button>
            </>
          ) : (
            <span className={`role-badge ${role === "TEACHER" ? "teacher" : ""}`}>
              {role === "TEACHER" ? "Teacher" : "Student"}
            </span>
          )}
        </div>
        <a className="site-link" href="/">Back to main site ↗</a>
      </header>

      <main className="page">
        {profile && error && <div className="notice danger" role="alert">{error}</div>}
        {content}
      </main>

      <footer>
        <span>AmiLingo Contest · Competition news &amp; registration</span>
        <span>Please refer to the organizer&apos;s official information.</span>
      </footer>
    </div>
  );
}