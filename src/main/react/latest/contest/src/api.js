/**
 * Contest API client for com.amilingo.platform.module.contest.controller.CompetitionController:
 *   GET    /api/v1/contest/profile                                contest profile
 *   PUT    /api/v1/contest/profile                                switch role { role: STUDENT | TEACHER }
 *   GET    /api/v1/contest/competitions                           competition list
 *   POST   /api/v1/contest/competitions                           publish a competition (teacher)
 *   GET    /api/v1/contest/competitions/mine                      my competitions (teacher)
 *   GET    /api/v1/contest/competitions/{id}/registrations        registrant list (publisher)
 *   POST   /api/v1/contest/competitions/{id}/register             register (student)
 *   DELETE /api/v1/contest/competitions/{id}/registration         cancel registration (student)
 *   GET    /api/v1/contest/registrations                          my registrations (student)
 *
 * Auth is carried by the server-side HttpOnly cookie (access_token); the client only sends same-origin requests.
 */

import { buildLoginUrl, isLoginPath } from "./utils/authRedirect";

const API_BASE = process.env.REACT_APP_API_BASE || "";

async function request(path, { method = "GET", body } = {}) {
  const response = await fetch(`${API_BASE}${path}`, {
    method,
    credentials: "same-origin",
    headers: body ? { "Content-Type": "application/json" } : undefined,
    body: body ? JSON.stringify(body) : undefined,
  });

  // Session expired: go back to the main login page with a return URL.
  if (response.status === 401 && !isLoginPath(window.location.pathname)) {
    const current = `${window.location.pathname}${window.location.search}${window.location.hash}`;
    window.location.assign(buildLoginUrl(current));
  }

  let payload = null;
  try {
    payload = await response.json();
  } catch (_error) {
    // 204 and other responses without a JSON body
  }

  if (!response.ok || (payload && payload.success === false)) {
    const error = new Error((payload && payload.message) || `Request failed (${response.status})`);
    error.status = response.status;
    throw error;
  }
  return payload ? payload.data : null;
}

async function upload(path, file) {
  const form = new FormData();
  form.append("file", file);
  const response = await fetch(`${API_BASE}${path}`, {
    method: "POST",
    credentials: "same-origin",
    body: form,
  });
  if (response.status === 401 && !isLoginPath(window.location.pathname)) {
    const current = `${window.location.pathname}${window.location.search}${window.location.hash}`;
    window.location.assign(buildLoginUrl(current));
  }
  let payload = null;
  try {
    payload = await response.json();
  } catch (_error) {
    // Non-JSON error body.
  }
  if (!response.ok || (payload && payload.success === false)) {
    const error = new Error((payload && payload.message) || `Upload failed (${response.status})`);
    error.status = response.status;
    throw error;
  }
  return payload ? payload.data : null;
}

export const contestApi = {
  profile() {
    return request("/api/v1/contest/profile");
  },
  updateProfile(role) {
    return request("/api/v1/contest/profile", { method: "PUT", body: { role } });
  },
  competitions() {
    return request("/api/v1/contest/competitions");
  },
  relatedCompetitions(id) {
    return request(`/api/v1/contest/competitions/${id}/related`);
  },
  auditLog(id) {
    return request(`/api/v1/contest/competitions/${id}/audit`);
  },
  searchCompetitions({ keyword = "", category = "", status = "", sort = "newest", page = 0, size = 9 } = {}) {
    const query = new URLSearchParams();
    if (keyword) query.set("keyword", keyword);
    if (category && category !== "ALL") query.set("category", category);
    if (status && status !== "ALL") query.set("status", status);
    if (sort) query.set("sort", sort);
    query.set("page", String(page));
    query.set("size", String(size));
    return request(`/api/v1/contest/competitions/search?${query.toString()}`);
  },
  publishCompetition(id) {
    return request(`/api/v1/contest/competitions/${id}/publish`, { method: "POST" });
  },
  articleVersions(id) {
    return request(`/api/v1/contest/competitions/${id}/versions`);
  },
  competition(id) {
    return request(`/api/v1/contest/competitions/${id}`);
  },
  updateCompetition(id, payload) {
    return request(`/api/v1/contest/competitions/${id}`, { method: "PUT", body: payload });
  },
  closeCompetition(id) {
    return request(`/api/v1/contest/competitions/${id}/close`, { method: "POST" });
  },
  reopenCompetition(id) {
    return request(`/api/v1/contest/competitions/${id}/reopen`, { method: "POST" });
  },
  removeCompetition(id) {
    return request(`/api/v1/contest/competitions/${id}`, { method: "DELETE" });
  },
  notifications() {
    return request("/api/v1/contest/notifications");
  },
  notificationStreamUrl() {
    return `${API_BASE}/api/v1/contest/notifications/stream`;
  },
  markNotificationRead(id) {
    return request(`/api/v1/contest/notifications/${id}/read`, { method: "POST" });
  },
  markAllNotificationsRead() {
    return request("/api/v1/contest/notifications/read-all", { method: "POST" });
  },
  async exportRegistrants(id) {
    const response = await fetch(`${API_BASE}/api/v1/contest/competitions/${id}/registrations.csv`, {
      credentials: "same-origin",
    });
    if (!response.ok) {
      throw new Error(`Export failed (${response.status})`);
    }
    return response.blob();
  },
  aiModels() {
    return request("/api/v1/contest/ai/models");
  },
  generateReport(payload) {
    return request("/api/v1/contest/ai/report", {
      method: "POST",
      body: payload,
    });
  },
  createCompetition(payload) {
    return request("/api/v1/contest/competitions", { method: "POST", body: payload });
  },
  myCompetitions() {
    return request("/api/v1/contest/competitions/mine");
  },
  contestants(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/registrations`);
  },
  approveRegistration(contestId, userId) {
    return request(`/api/v1/contest/competitions/${contestId}/registrations/${userId}/approve`, {
      method: "POST",
    });
  },
  rejectRegistration(contestId, userId) {
    return request(`/api/v1/contest/competitions/${contestId}/registrations/${userId}/reject`, {
      method: "POST",
    });
  },
  register(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/register`, { method: "POST" });
  },
  cancelRegistration(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/registration`, { method: "DELETE" });
  },
  registrations() {
    return request("/api/v1/contest/registrations");
  },
  events() {
    return request("/api/v1/contest/events");
  },
  subscriptions() {
    return request("/api/v1/contest/subscriptions");
  },
  subscribeEvent(eventId) {
    return request("/api/v1/contest/subscriptions", {
      method: "POST",
      body: { eventId },
    });
  },
  unsubscribeEvent(subscriptionId) {
    return request(`/api/v1/contest/subscriptions/${subscriptionId}/unsubscribe`, {
      method: "POST",
    });
  },
  dashboard() {
    return request("/api/v1/contest/dashboard");
  },
  myTeam(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/teams/mine`);
  },
  createTeam(contestId, name) {
    return request(`/api/v1/contest/competitions/${contestId}/teams`, {
      method: "POST",
      body: { name },
    });
  },
  joinTeam(inviteCode) {
    return request("/api/v1/contest/teams/join", {
      method: "POST",
      body: { inviteCode },
    });
  },
  leaveTeam(teamId) {
    return request(`/api/v1/contest/teams/${teamId}/leave`, { method: "DELETE" });
  },
  removeTeamMember(teamId, userId) {
    return request(`/api/v1/contest/teams/${teamId}/members/${userId}`, { method: "DELETE" });
  },
  teams(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/teams`);
  },
  approveTeam(teamId) {
    return request(`/api/v1/contest/teams/${teamId}/approve`, { method: "POST" });
  },
  rejectTeam(teamId) {
    return request(`/api/v1/contest/teams/${teamId}/reject`, { method: "POST" });
  },
  judges(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/judges`);
  },
  addJudge(contestId, username) {
    return request(`/api/v1/contest/competitions/${contestId}/judges`, {
      method: "POST",
      body: { username },
    });
  },
  removeJudge(contestId, userId) {
    return request(`/api/v1/contest/competitions/${contestId}/judges/${userId}`, {
      method: "DELETE",
    });
  },
  submissionJudges(submissionId) {
    return request(`/api/v1/contest/submissions/${submissionId}/judges`);
  },
  assignSubmissionJudge(submissionId, username) {
    return request(`/api/v1/contest/submissions/${submissionId}/judges`, {
      method: "POST",
      body: { username },
    });
  },
  removeSubmissionJudge(submissionId, userId) {
    return request(`/api/v1/contest/submissions/${submissionId}/judges/${userId}`, {
      method: "DELETE",
    });
  },
  mySubmission(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/submissions/mine`);
  },
  submitWork(contestId, payload) {
    return request(`/api/v1/contest/competitions/${contestId}/submissions`, {
      method: "POST",
      body: payload,
    });
  },
  submissions(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/submissions`);
  },
  scoreSubmission(submissionId, payload) {
    return request(`/api/v1/contest/submissions/${submissionId}/scores`, {
      method: "POST",
      body: payload,
    });
  },
  leaderboard(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/leaderboard`);
  },
  publishResults(contestId, published) {
    const action = published ? "publish" : "unpublish";
    return request(`/api/v1/contest/competitions/${contestId}/results/${action}`, {
      method: "POST",
    });
  },
  setAward(submissionId, award) {
    return request(`/api/v1/contest/submissions/${submissionId}/award`, {
      method: "POST",
      body: { award },
    });
  },
  certificateUrl(contestId) {
    return `${API_BASE}/api/v1/contest/competitions/${contestId}/certificate`;
  },
  submissionFiles(submissionId) {
    return request(`/api/v1/contest/submissions/${submissionId}/files`);
  },
  uploadSubmissionFile(submissionId, file) {
    return upload(`/api/v1/contest/submissions/${submissionId}/files`, file);
  },
  deleteSubmissionFile(fileId) {
    return request(`/api/v1/contest/files/${fileId}`, { method: "DELETE" });
  },
  fileUrl(fileId) {
    return `${API_BASE}/api/v1/contest/files/${fileId}`;
  },
};