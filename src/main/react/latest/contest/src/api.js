/**
 * 竞赛区 API 客户端，对应后端 com.amilingo.platform.module.contest.controller.CompetitionController：
 *   GET    /api/v1/contest/profile                                竞赛区身份
 *   PUT    /api/v1/contest/profile                                切换身份 { role: STUDENT | TEACHER }
 *   GET    /api/v1/contest/competitions                           比赛列表
 *   POST   /api/v1/contest/competitions                           发布比赛（老师）
 *   GET    /api/v1/contest/competitions/mine                      我发布的比赛（老师）
 *   GET    /api/v1/contest/competitions/{id}/registrations        报名名单（发布者）
 *   POST   /api/v1/contest/competitions/{id}/register             报名（学生）
 *   DELETE /api/v1/contest/competitions/{id}/registration         取消报名（学生）
 *   GET    /api/v1/contest/registrations                          我的报名（学生）
 *
 * 登录凭证由服务端 HttpOnly Cookie（access_token）携带，前端只需 same-origin 请求。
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

  // 登录态失效：跳回主站登录页，并带上当前地址用于登录后回跳。
  if (response.status === 401 && !isLoginPath(window.location.pathname)) {
    const current = `${window.location.pathname}${window.location.search}${window.location.hash}`;
    window.location.assign(buildLoginUrl(current));
  }

  let payload = null;
  try {
    payload = await response.json();
  } catch (_error) {
    // 204 等无 JSON 响应
  }

  if (!response.ok || (payload && payload.success === false)) {
    const error = new Error((payload && payload.message) || `请求失败（${response.status}）`);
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
  createCompetition(payload) {
    return request("/api/v1/contest/competitions", { method: "POST", body: payload });
  },
  myCompetitions() {
    return request("/api/v1/contest/competitions/mine");
  },
  contestants(contestId) {
    return request(`/api/v1/contest/competitions/${contestId}/registrations`);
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
};