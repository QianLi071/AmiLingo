import { buildLoginUrl, isLoginPath } from "./authRedirect";
import { formatDate, formatDateTime, formatError } from "./formatError";

describe("formatError", () => {
  test("401 asks the user to log in", () => {
    expect(formatError({ status: 401 }, "fallback")).toContain("log in");
  });

  test("prefers the server message", () => {
    expect(formatError({ status: 400, message: "Registration is full" }, "fallback")).toBe(
      "Registration is full"
    );
  });

  test("uses the fallback when no message exists", () => {
    expect(formatError({}, "Failed to load")).toBe("Failed to load");
  });
});

describe("buildLoginUrl / isLoginPath", () => {
  test("encodes the redirect target", () => {
    expect(buildLoginUrl("/contest-app/#/competitions")).toBe(
      `/login?redirect=${encodeURIComponent("/contest-app/#/competitions")}`
    );
  });

  test("detects the login page to avoid redirect loops", () => {
    expect(isLoginPath("/login")).toBe(true);
    expect(isLoginPath("/contest-app/")).toBe(false);
  });
});

describe("formatDate", () => {
  test("shows a placeholder for empty values", () => {
    expect(formatDate(null)).toBe("—");
  });

  test("formats a valid date", () => {
    expect(formatDate("2027-01-15")).toMatch(/2027/);
  });

  test("returns invalid input unchanged", () => {
    expect(formatDate("not-a-date")).toBe("not-a-date");
  });

  test("shows a placeholder for empty date-times", () => {
    expect(formatDateTime("")).toBe("—");
  });
});