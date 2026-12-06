/** 统一错误文案：401 提示重新登录，其余优先展示服务端消息。 */
export function formatError(error, fallback = "操作失败，请稍后重试。") {
  if (error?.status === 401) return "登录状态已失效，请重新登录。";
  return error?.message || fallback;
}

/** 日期（YYYY-MM-DD / ISO）→ 中文日期，空值显示 —。 */
export function formatDate(value) {
  if (!value) return "—";
  const text = String(value);
  const date = new Date(text.length <= 10 ? `${text}T00:00:00` : text);
  if (Number.isNaN(date.getTime())) return text;
  return new Intl.DateTimeFormat("zh-CN", {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(date);
}

/** 日期时间 → 中文日期时间，用于报名时间等。 */
export function formatDateTime(value) {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value).replace("T", " ").slice(0, 16);
  return new Intl.DateTimeFormat("zh-CN", {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}