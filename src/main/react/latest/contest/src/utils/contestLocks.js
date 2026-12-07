/** 竞赛提交/评审锁定规则，供页面与单元测试共用。 */

export function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

export function isDeadlinePassed(deadlineIso, today = todayIso()) {
  return Boolean(deadlineIso) && deadlineIso < today;
}

export function isScoringLocked(item, today = todayIso()) {
  return Boolean(item?.resultsPublished) || isDeadlinePassed(item?.judgeDeadline, today);
}

export function isAttachmentsLocked(item, today = todayIso()) {
  return Boolean(item?.resultsPublished) || isDeadlinePassed(item?.submissionDeadline, today);
}