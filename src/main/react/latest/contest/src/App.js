import { useEffect, useRef, useState } from "react";
import { go, useHashRoute } from "./router";
import { contestApi } from "./api";
import CompetitionsPage from "./pages/CompetitionsPage";
import MyRegistrationsPage from "./pages/MyRegistrationsPage";
import PublishPage from "./pages/PublishPage";
import MyContestsPage from "./pages/MyContestsPage";
import CompetitionDetailPage from "./pages/CompetitionDetailPage";
import CalendarPage from "./pages/CalendarPage";
import DashboardPage from "./pages/DashboardPage";
import ExamEventsPage from "./pages/ExamEventsPage";
import OnboardingTour from "./components/OnboardingTour";
import { markTourDone, shouldAutoStart, snoozeTour } from "./utils/tourSteps";
import { formatDateTime, formatError } from "./utils/formatError";

// Locally the React main site runs on :3000; deployments serve it from the same origin root.
const LOCAL_HOST = ["localhost", "127.0.0.1"].includes(window.location.hostname);
const MAIN_SITE_URL =
  process.env.REACT_APP_MAIN_SITE_URL || (LOCAL_HOST ? "http://localhost:3000/" : "/");

const STUDENT_NAV = [
  ["competitions", "Competitions"],
  ["calendar", "Calendar"],
  ["exams", "Exam seats"],
  ["dashboard", "Dashboard"],
  ["registrations", "My registrations"],
];

const TEACHER_NAV = [
  ["competitions", "Competitions"],
  ["calendar", "Calendar"],
  ["exams", "Exam seats"],
  ["dashboard", "Dashboard"],
  ["publish", "Publish"],
  ["mine", "My competitions"],
];

const THEME_KEY = "contest-theme-pref";
const DAY_START_HOUR = 6;
const DAY_END_HOUR = 18;

function autoTheme(date = new Date()) {
  const hour = date.getHours();
  return hour >= DAY_START_HOUR && hour < DAY_END_HOUR ? "light" : "dark";
}

function nextThemeBoundary(date = new Date()) {
  const boundary = new Date(date);
  boundary.setMinutes(0, 0, 0);
  const hour = date.getHours();
  if (hour < DAY_START_HOUR) {
    boundary.setHours(DAY_START_HOUR);
  } else if (hour < DAY_END_HOUR) {
    boundary.setHours(DAY_END_HOUR);
  } else {
    boundary.setDate(boundary.getDate() + 1);
    boundary.setHours(DAY_START_HOUR);
  }
  return boundary.getTime();
}

function readThemePreference() {
  try {
    const raw = window.localStorage.getItem(THEME_KEY);
    if (!raw) return null;
    const pref = JSON.parse(raw);
    if ((pref.theme === "light" || pref.theme === "dark") && Number(pref.until) > Date.now()) {
      return pref;
    }
    window.localStorage.removeItem(THEME_KEY);
  } catch (_error) {
    // Ignore invalid or unavailable storage.
  }
  return null;
}

function initialTheme() {
  if (typeof window === "undefined") return "light";
  const preset = document.documentElement.getAttribute("data-theme");
  if (preset === "dark" || preset === "light") return preset;
  const pref = readThemePreference();
  if (pref) return pref.theme;
  return autoTheme();
}

export default function App() {
  const route = useHashRoute();
  const [theme, setTheme] = useState(initialTheme);
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState("");
  const [switching, setSwitching] = useState("");
  const [notifications, setNotifications] = useState({ items: [], unread: 0 });
  const [notifOpen, setNotifOpen] = useState(false);
  const [tourOpen, setTourOpen] = useState(false);
  const tourAutoStarted = useRef(new Set());

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", theme);
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute("content", theme === "dark" ? "#060c09" : "#eef4ef");
  }, [theme]);

  // 白天/夜晚自动切换；手动选择只在当前半天内生效。
  useEffect(() => {
    const sync = () => {
      const pref = readThemePreference();
      const next = pref ? pref.theme : autoTheme();
      setTheme((current) => (current === next ? current : next));
    };
    const timer = window.setInterval(sync, 60 * 1000);
    const onVisibility = () => {
      if (!document.hidden) sync();
    };
    document.addEventListener("visibilitychange", onVisibility);
    sync();
    return () => {
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", onVisibility);
    };
  }, []);

  // 轻微滚动视差 + 指针跟随，让背景光斑有层次感。
  useEffect(() => {
    const reduced = window.matchMedia("(prefers-reduced-motion: reduce)");
    if (reduced.matches) return undefined;
    let frame = 0;
    let pointerX = 0;
    let pointerY = 0;
    const apply = () => {
      frame = 0;
      const style = document.documentElement.style;
      style.setProperty("--scroll-y", `${window.scrollY}px`);
      style.setProperty("--pointer-x", `${pointerX}px`);
      style.setProperty("--pointer-y", `${pointerY}px`);
    };
    const schedule = () => {
      if (!frame) frame = window.requestAnimationFrame(apply);
    };
    const onPointer = (event) => {
      pointerX = (event.clientX / window.innerWidth - 0.5) * 36;
      pointerY = (event.clientY / window.innerHeight - 0.5) * 36;
      schedule();
    };
    window.addEventListener("scroll", schedule, { passive: true });
    window.addEventListener("pointermove", onPointer, { passive: true });
    schedule();
    return () => {
      window.removeEventListener("scroll", schedule);
      window.removeEventListener("pointermove", onPointer);
      if (frame) window.cancelAnimationFrame(frame);
    };
  }, []);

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

  const refreshNotifications = () => {
    contestApi.notifications()
      .then((data) => setNotifications(data || { items: [], unread: 0 }))
      .catch(() => {
        // Notifications are non-critical; ignore transient failures.
      });
  };

  useEffect(() => {
    refreshNotifications();
    // Prefer server-sent events, but keep polling as a fallback for proxies that block streaming.
    let source;
    if (typeof window !== "undefined" && "EventSource" in window) {
      source = new EventSource(contestApi.notificationStreamUrl(), { withCredentials: true });
      source.addEventListener("notification", refreshNotifications);
      source.onerror = () => {
        // EventSource reconnects automatically; polling below keeps the bell fresh meanwhile.
      };
    }
    const timer = setInterval(refreshNotifications, 30_000);
    return () => {
      clearInterval(timer);
      if (source) source.close();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const openNotification = (notification) => {
    if (!notification.read) {
      contestApi.markNotificationRead(notification.id)
        .then((data) => setNotifications(data))
        .catch(() => {});
    }
    setNotifOpen(false);
    if (notification.contestId) {
      window.location.hash = `#/competition?id=${notification.contestId}`;
    }
  };

  const markAllRead = () => {
    contestApi.markAllNotificationsRead()
      .then((data) => setNotifications(data))
      .catch((err) => setError(formatError(err, "Unable to update notifications.")));
  };

  const role = profile?.role === "TEACHER" ? "TEACHER" : "STUDENT";
  const nav = role === "TEACHER" ? TEACHER_NAV : STUDENT_NAV;

  useEffect(() => {
    if (!profile || tourAutoStarted.current.has(role)) return undefined;
    tourAutoStarted.current.add(role);
    if (!shouldAutoStart(role)) return undefined;
    const timer = window.setTimeout(() => setTourOpen(true), 700);
    return () => window.clearTimeout(timer);
  }, [profile, role]);

  useEffect(() => {
    setTourOpen(false);
  }, [role]);

  const closeTour = () => {
    snoozeTour(role);
    setTourOpen(false);
  };

  const finishTour = () => {
    markTourDone(role);
    setTourOpen(false);
  };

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
  } else if (route.path === "calendar") {
    content = <CalendarPage />;
  } else if (route.path === "exams") {
    content = <ExamEventsPage />;
  } else if (route.path === "dashboard") {
    content = <DashboardPage />;
  } else if (route.path === "registrations" && role === "STUDENT") {
    content = <MyRegistrationsPage />;
  } else if (route.path === "publish" && role === "TEACHER") {
    content = <PublishPage contestId={route.query.get("id")} onPublished={() => go("mine")} />;
  } else if (route.path === "mine" && role === "TEACHER") {
    content = <MyContestsPage />;
  } else {
    content = <CompetitionsPage profile={profile} />;
  }

  return (
    <div className="app-shell">
      <div className="ambient" aria-hidden="true">
        <span className="orb orb-a" />
        <span className="orb orb-b" />
        <span className="orb orb-c" />
        <span className="ambient-grid" />
        <span className="ambient-grain" />
      </div>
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
              data-tour={`nav-${path}`}
              aria-current={route.path === path || (path === "competitions" && route.path === "competition") ? "page" : undefined}
            >
              {label}
            </a>
          ))}
        </nav>
        <button
          type="button"
          className="theme-toggle"
          data-tour="theme"
          onClick={() => setTheme((current) => {
            const next = current === "dark" ? "light" : "dark";
            try {
              window.localStorage.setItem(
                THEME_KEY,
                JSON.stringify({ theme: next, until: nextThemeBoundary() })
              );
            } catch (_error) {
              // Ignore storage failures; the choice still applies for this session.
            }
            return next;
          })}
          aria-label={theme === "dark" ? "Switch to light mode" : "Switch to dark mode"}
          title={theme === "dark" ? "Light mode · auto by time" : "Dark mode · auto by time"}
        >
          {theme === "dark" ? (
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" aria-hidden="true">
              <circle cx="12" cy="12" r="4" />
              <path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
            </svg>
          ) : (
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8Z" />
            </svg>
          )}
        </button>
        <button
          type="button"
          className="tour-help"
          data-tour="help"
          onClick={() => setTourOpen(true)}
          aria-label="Open beginner guide"
          title="Beginner guide"
        >
          ?
        </button>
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
        <div className="notif">
          <button
            type="button"
            className="notif-bell"
            data-tour="notifications"
            onClick={() => setNotifOpen((open) => !open)}
            aria-label={`Notifications${notifications.unread ? `, ${notifications.unread} unread` : ""}`}
            aria-expanded={notifOpen}
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
              <path d="M13.7 21a2 2 0 0 1-3.4 0" />
            </svg>
            {notifications.unread > 0 && (
              <span className="notif-count">{notifications.unread > 9 ? "9+" : notifications.unread}</span>
            )}
          </button>
          {notifOpen && (
            <div className="notif-panel">
              <div className="notif-head">
                <b>Notifications</b>
                {notifications.unread > 0 && (
                  <button type="button" onClick={markAllRead}>Mark all read</button>
                )}
              </div>
              {notifications.items.length === 0 ? (
                <p className="notif-empty">No notifications yet.</p>
              ) : (
                <ul>
                  {notifications.items.map((notification) => (
                    <li key={notification.id} className={notification.read ? "read" : ""}>
                      <button type="button" onClick={() => openNotification(notification)}>
                        <span>{notification.message}</span>
                        <time>{formatDateTime(notification.createdAt)}</time>
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </div>
        <a className="site-link" data-tour="site-link" href={MAIN_SITE_URL}>Back to main site ↗</a>
      </header>

      <main className="page">
        {profile && error && <div className="notice danger" role="alert">{error}</div>}
        {content}
      </main>

      <footer>
        <span>AmiLingo Contest · Competition news &amp; registration</span>
        <span>Please refer to the organizer&apos;s official information.</span>
      </footer>
      <OnboardingTour
        open={tourOpen}
        role={role}
        route={route.path}
        navigate={go}
        onClose={closeTour}
        onFinish={finishTour}
      />
    </div>
  );
}