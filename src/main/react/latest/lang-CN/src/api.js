const API_BASE = process.env.REACT_APP_API_BASE || "";

async function request(path, options) {
  const url = `${API_BASE}${path}`;
  let response;
  try {
    response = await fetch(url, {
      headers: { "Content-Type": "application/json", ...(options?.headers || {}) },
      ...options
    });
  } catch (_error) {
    throw new Error(`无法连接到后端服务（${url}），请确认服务已启动。`);
  }

  const text = await response.text();
  let payload;
  try {
    payload = text ? JSON.parse(text) : {};
  } catch (_error) {
    throw new Error(`服务器返回了无法解析的响应（HTTP ${response.status}）：${text.slice(0, 200)}`);
  }

  if (!response.ok || payload.success === false) {
    throw new Error(payload.message || `请求失败 (${response.status})。`);
  }
  return payload.data;
}

export const langApi = {
  /* ---------- 考试目标 ---------- */
  getGoal() {
    return request("/api/v1/goals");
  },
  saveGoal(body) {
    return request("/api/v1/goals", { method: "PUT", body: JSON.stringify(body) });
  },

  /* ---------- 每周课表 ---------- */
  getSchedule() {
    return request("/api/v1/schedule");
  },
  saveSchedule(body) {
    return request("/api/v1/schedule", { method: "PUT", body: JSON.stringify(body) });
  },

  /* ---------- 周计划（AI 排程） ---------- */
  generatePlan(body) {
    return request("/api/v1/planner/generate", { method: "POST", body: JSON.stringify(body) });
  },
  getCurrentPlan() {
    return request("/api/v1/planner/current");
  },
  toggleTask(taskId) {
    return request(`/api/v1/planner/tasks/${taskId}/toggle`, { method: "POST" });
  },

  /* ---------- 长周期规划 ---------- */
  generateCycle(body) {
    return request("/api/v1/planner/cycle/generate", { method: "POST", body: JSON.stringify(body) });
  },
  getCurrentCycle() {
    return request("/api/v1/planner/cycle/current");
  },
  acceptCycle(cycleId) {
    return request(`/api/v1/planner/cycle/${cycleId}/accept`, { method: "POST" });
  },
  rejectCycle(cycleId) {
    return request(`/api/v1/planner/cycle/${cycleId}/reject`, { method: "POST" });
  },
  updateTask(taskId, body) {
    return request(`/api/v1/planner/tasks/${taskId}`, { method: "PUT", body: JSON.stringify(body) });
  },
  deleteTask(taskId) {
    return request(`/api/v1/planner/tasks/${taskId}`, { method: "DELETE" });
  },
  reportProgress(taskId, body) {
    return request(`/api/v1/planner/tasks/${taskId}/progress`, {
      method: "POST",
      body: JSON.stringify(body)
    });
  },
  taskPool() {
    return request("/api/v1/planner/task-pool");
  },

  /* ---------- 调整建议 ---------- */
  pendingAdjustments() {
    return request("/api/v1/planner/adjustments/pending");
  },
  acceptAdjustment(adjustmentId) {
    return request(`/api/v1/planner/adjustments/${adjustmentId}/accept`, { method: "POST" });
  },
  rejectAdjustment(adjustmentId) {
    return request(`/api/v1/planner/adjustments/${adjustmentId}/reject`, { method: "POST" });
  },
  undoAdjustment(adjustmentId) {
    return request(`/api/v1/planner/adjustments/${adjustmentId}/undo`, { method: "POST" });
  },
  getAutoAdjustLevel() {
    return request("/api/v1/planner/cycle/auto-adjust-level");
  },
  setAutoAdjustLevel(level, cycleId) {
    return request("/api/v1/planner/cycle/auto-adjust-level", {
      method: "PUT",
      body: JSON.stringify({ level, cycleId })
    });
  },

  /* ---------- 练习：写作 / 口语 / 选择题 ---------- */
  gradeWriting(body) {
    return request("/api/v1/writing/grade", { method: "POST", body: JSON.stringify(body) });
  },
  gradeWritingImage(body) {
    return request("/api/v1/writing/grade-image", { method: "POST", body: JSON.stringify(body) });
  },
  gradeSpeaking(body) {
    return request("/api/v1/practice/speaking", { method: "POST", body: JSON.stringify(body) });
  },
  submitQuiz(body) {
    return request("/api/v1/practice/quiz", { method: "POST", body: JSON.stringify(body) });
  }
};
