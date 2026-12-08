const STUDENT_STEPS = [
  {
    id: "welcome",
    title: "Welcome to the contest area",
    body: "This short guide shows where everything lives. Use Next to continue, or Skip at any time. You can replay it later with the ? button in the top bar.",
    center: true,
  },
  {
    id: "competitions",
    target: '[data-tour="nav-competitions"]',
    route: "competitions",
    title: "Competitions",
    body: "Start here to browse every competition. The carousel highlights popular events; the list below can be searched, filtered and sorted.",
  },
  {
    id: "calendar",
    target: '[data-tour="nav-calendar"]',
    route: "calendar",
    title: "Calendar",
    body: "See registration windows, competition dates and exam sessions in one month view. Export an .ics file to add everything to your own calendar.",
  },
  {
    id: "exams",
    target: '[data-tour="nav-exams"]',
    route: "exams",
    title: "Exam seats",
    body: "Check exam sessions and remaining seats, then subscribe to seat alerts. You can unsubscribe at any time.",
  },
  {
    id: "dashboard",
    target: '[data-tour="nav-dashboard"]',
    route: "dashboard",
    title: "Dashboard",
    body: "Your personal snapshot: active registrations, pending approvals, waitlists, submitted work and competitions closing soon.",
  },
  {
    id: "registrations",
    target: '[data-tour="nav-registrations"]',
    route: "registrations",
    title: "My registrations",
    body: "Track every registration and its status here. You can cancel a registration or leave a waitlist, subject to the cancellation deadline.",
  },
  {
    id: "register-flow",
    title: "How to register",
    body: "Review the date, capacity and approval rules on this page, then use this button to register, request to join, or join the waitlist. Team events ask you to create or join a team below.",
    target: '[data-tour="register-action"]',
    route: "competition",
  },
  {
    id: "search",
    title: "Find the right competition",
    body: "Use the search box with the category, status and sort filters. The count on the right updates as you narrow the list.",
    target: '[data-tour="competitions-toolbar"]',
    route: "competitions",
  },
  {
    id: "detail",
    title: "Inside a competition",
    body: "The detail page holds Share and Add to calendar. Scroll down for the full report, team panel, submission area and leaderboard.",
    target: '[data-tour="detail-actions"]',
    route: "competition",
  },
  {
    id: "submission",
    title: "Submitting work",
    body: "After registering, fill in the title, content and optional link here, and attach files before the deadline. For team events only the team leader can submit.",
    target: '[data-tour="submission-panel"]',
    route: "competition",
  },
  {
    id: "theme",
    target: '[data-tour="theme"]',
    title: "Day and night mode",
    body: "The theme follows local time automatically. Use this button to override it; your choice lasts until the next 6:00 or 18:00 boundary.",
  },
  {
    id: "notifications",
    target: '[data-tour="notifications"]',
    title: "Notifications",
    body: "Registration approvals, waitlist changes, results and deadline reminders arrive here. The badge shows unread items; open one to jump to the related competition.",
  },
  {
    id: "site-link",
    target: '[data-tour="site-link"]',
    title: "Back to the main site",
    body: "Use this link when you are done in the contest area. You can replay this guide anytime with the ? button.",
  },
];

const TEACHER_STEPS = [
  {
    id: "welcome",
    title: "Welcome to the contest area",
    body: "This short guide shows where everything lives. Use Next to continue, or Skip at any time. You can replay it later with the ? button in the top bar.",
    center: true,
  },
  {
    id: "competitions",
    target: '[data-tour="nav-competitions"]',
    route: "competitions",
    title: "Competitions",
    body: "Browse every competition from here. The carousel highlights popular events; the list below can be searched, filtered and sorted.",
  },
  {
    id: "calendar",
    target: '[data-tour="nav-calendar"]',
    route: "calendar",
    title: "Calendar",
    body: "See registration windows, competition dates and exam sessions in one month view. Export an .ics file to share the schedule.",
  },
  {
    id: "exams",
    target: '[data-tour="nav-exams"]',
    route: "exams",
    title: "Exam seats",
    body: "Check exam sessions and remaining seats, and subscribe to seat alerts for changes.",
  },
  {
    id: "dashboard",
    target: '[data-tour="nav-dashboard"]',
    route: "dashboard",
    title: "Dashboard",
    body: "Your overview: competition count, participants, the registration funnel, capacity usage and submission totals.",
  },
  {
    id: "publish",
    target: '[data-tour="nav-publish"]',
    route: "publish",
    title: "Publish",
    body: "Create a competition here. Set dates and capacity, choose individual or team registration, enable blind review, set a judging deadline and generate the introduction with AI.",
  },
  {
    id: "mine",
    target: '[data-tour="nav-mine"]',
    route: "mine",
    title: "My competitions",
    body: "Manage competitions you created: edit, publish, close or reopen registration, and export the participant list as CSV.",
  },
  {
    id: "publish-form",
    title: "Publishing details",
    body: "Dates, capacity, team size, blind review and the judging deadline all live in the publish form. You can save a draft first, generate a report with AI, then publish when ready.",
    target: '[data-tour="publish-header"]',
    route: "publish",
  },
  {
    id: "manage",
    title: "Managing a competition",
    body: "Open My competitions to edit or close an event. Expand the participant list to approve or waitlist students, then open the detail page to review submissions.",
    target: '[data-tour="my-competitions-header"]',
    route: "mine",
  },
  {
    id: "judging",
    title: "Judging and results",
    body: "Score content, creativity and presentation in this panel, assign judges per submission, then publish results. Certificates are generated for every team member.",
    target: '[data-tour="submission-panel"]',
    route: "competition",
  },
  {
    id: "theme",
    target: '[data-tour="theme"]',
    title: "Day and night mode",
    body: "The theme follows local time automatically. Use this button to override it; your choice lasts until the next 6:00 or 18:00 boundary.",
  },
  {
    id: "notifications",
    target: '[data-tour="notifications"]',
    title: "Notifications",
    body: "Registration requests, waitlist changes and other contest updates arrive here. Open a notification to jump to the related competition.",
  },
  {
    id: "site-link",
    target: '[data-tour="site-link"]',
    title: "Back to the main site",
    body: "Use this link when you are done in the contest area. You can replay this guide anytime with the ? button.",
  },
];

const VERSION = "v1";

export function tourSteps(role) {
  return role === "TEACHER" ? TEACHER_STEPS : STUDENT_STEPS;
}

function doneKey(role) {
  return `contest-tour-${VERSION}-${String(role || "student").toLowerCase()}-done`;
}

function snoozeKey(role) {
  return `contest-tour-${VERSION}-${String(role || "student").toLowerCase()}-snoozed`;
}

export function shouldAutoStart(role) {
  if (typeof window === "undefined") return false;
  try {
    const done = window.localStorage.getItem(doneKey(role));
    const snoozed = window.sessionStorage.getItem(snoozeKey(role));
    return done !== "done" && snoozed !== "1";
  } catch (_error) {
    return true;
  }
}

export function markTourDone(role) {
  if (typeof window === "undefined") return;
  try {
    window.localStorage.setItem(doneKey(role), "done");
    window.sessionStorage.removeItem(snoozeKey(role));
  } catch (_error) {
    // Storage is optional; the tour still works without persistence.
  }
}

export function snoozeTour(role) {
  if (typeof window === "undefined") return;
  try {
    window.sessionStorage.setItem(snoozeKey(role), "1");
  } catch (_error) {
    // Ignore storage failures.
  }
}