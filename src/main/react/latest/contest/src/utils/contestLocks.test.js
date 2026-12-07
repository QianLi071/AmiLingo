import {
  isAttachmentsLocked,
  isDeadlinePassed,
  isScoringLocked,
} from "./contestLocks";

describe("contest lock rules", () => {
  test("deadline passes only after the date", () => {
    expect(isDeadlinePassed(null, "2026-05-10")).toBe(false);
    expect(isDeadlinePassed("2026-05-10", "2026-05-10")).toBe(false);
    expect(isDeadlinePassed("2026-05-09", "2026-05-10")).toBe(true);
  });

  test("scoring locks when results are published", () => {
    expect(isScoringLocked({ resultsPublished: true }, "2026-05-10")).toBe(true);
    expect(isScoringLocked({ resultsPublished: false }, "2026-05-10")).toBe(false);
  });

  test("scoring locks after the judging deadline", () => {
    expect(isScoringLocked({ judgeDeadline: "2026-05-09" }, "2026-05-10")).toBe(true);
    expect(isScoringLocked({ judgeDeadline: "2026-05-11" }, "2026-05-10")).toBe(false);
  });

  test("attachments lock after the submission deadline or result publication", () => {
    expect(isAttachmentsLocked({ submissionDeadline: "2026-05-09" }, "2026-05-10")).toBe(true);
    expect(isAttachmentsLocked({ resultsPublished: true }, "2026-05-10")).toBe(true);
    expect(isAttachmentsLocked({ submissionDeadline: "2026-05-11" }, "2026-05-10")).toBe(false);
  });
});