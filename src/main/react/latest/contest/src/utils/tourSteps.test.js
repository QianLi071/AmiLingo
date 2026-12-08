import {
  markTourDone,
  shouldAutoStart,
  snoozeTour,
  tourSteps,
} from "./tourSteps";

beforeEach(() => {
  window.localStorage.clear();
  window.sessionStorage.clear();
});

describe("tour step definitions", () => {
  test("students and teachers get different navigation steps", () => {
    const studentIds = tourSteps("STUDENT").map((step) => step.id);
    const teacherIds = tourSteps("TEACHER").map((step) => step.id);

    expect(studentIds).toContain("registrations");
    expect(studentIds).not.toContain("publish");
    expect(studentIds).not.toContain("mine");
    expect(teacherIds).toContain("publish");
    expect(teacherIds).toContain("mine");
    expect(teacherIds).not.toContain("registrations");
  });

  test("falls back to student steps for unknown roles", () => {
    expect(tourSteps("ADMIN")).toBe(tourSteps("STUDENT"));
    expect(tourSteps(undefined)).toBe(tourSteps("STUDENT"));
  });

  test("every step has a unique id, title and body", () => {
    ["STUDENT", "TEACHER"].forEach((role) => {
      const steps = tourSteps(role);
      const ids = steps.map((step) => step.id);
      expect(new Set(ids).size).toBe(ids.length);
      steps.forEach((step) => {
        expect(typeof step.id).toBe("string");
        expect(step.id.length).toBeGreaterThan(0);
        expect(typeof step.title).toBe("string");
        expect(step.title.length).toBeGreaterThan(0);
        expect(typeof step.body).toBe("string");
        expect(step.body.length).toBeGreaterThan(0);
      });
    });
  });

  test("navigation steps switch to the matching page automatically", () => {
    const studentRoutes = tourSteps("STUDENT")
      .filter((step) => step.id !== "welcome")
      .map((step) => step.route)
      .filter(Boolean);
    expect(studentRoutes).toEqual([
      "competitions",
      "calendar",
      "exams",
      "dashboard",
      "registrations",
      "competition",
      "competitions",
      "competition",
      "competition",
    ]);

    const teacherRoutes = tourSteps("TEACHER")
      .filter((step) => step.target?.startsWith('[data-tour="nav-'))
      .map((step) => step.route);
    expect(teacherRoutes).toEqual([
      "competitions",
      "calendar",
      "exams",
      "dashboard",
      "publish",
      "mine",
    ]);
  });
});

describe("tour persistence", () => {
  test("auto starts for a fresh visitor", () => {
    expect(shouldAutoStart("STUDENT")).toBe(true);
    expect(shouldAutoStart("TEACHER")).toBe(true);
  });

  test("marking the tour done stops it from auto starting", () => {
    markTourDone("STUDENT");
    expect(shouldAutoStart("STUDENT")).toBe(false);
    expect(shouldAutoStart("TEACHER")).toBe(true);
  });

  test("skipping only suppresses the tour for the current session", () => {
    snoozeTour("STUDENT");
    expect(shouldAutoStart("STUDENT")).toBe(false);
    expect(window.sessionStorage.length).toBe(1);
    expect(window.localStorage.length).toBe(0);

    window.sessionStorage.clear();
    expect(shouldAutoStart("STUDENT")).toBe(true);
  });

  test("finishing clears an earlier skip and records completion", () => {
    snoozeTour("TEACHER");
    markTourDone("TEACHER");
    expect(window.sessionStorage.getItem("contest-tour-v1-teacher-snoozed")).toBeNull();
    expect(shouldAutoStart("TEACHER")).toBe(false);

    window.localStorage.clear();
    expect(shouldAutoStart("TEACHER")).toBe(true);
  });
});