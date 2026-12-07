import { useEffect, useState } from "react";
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

export default function App() {
  const route = useHashRoute();
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState("");
  const [switching, setSwitching] = useState("");
  const [notifications, setNotifications] = useState({ items: [], unread: 0 });
  const [notifOpen, setNotifOpen] = useState(false);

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
        <div className="notif">
          <button
            type="button"
            className="notif-bell"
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
        <a className="site-link" href={MAIN_SITE_URL}>Back to main site ↗</a>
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