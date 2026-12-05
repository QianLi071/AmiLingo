/**
 * 统一 API 请求助手：same-origin Cookie 凭证 + ApiResponse { success, message, data } 解包。
 * 抛出的 Error 附带 status（HTTP 状态码），便于鉴权守卫识别 401。
 */

const API_BASE = process.env.REACT_APP_API_BASE || '';

export async function request(path, { method = 'GET', body } = {}) {
  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method,
      credentials: 'same-origin',
      headers: body ? { 'Content-Type': 'application/json' } : undefined,
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch (_e) {
    throw new Error('无法连接到服务器，请检查网络后重试');
  }

  let payload = null;
  try {
    payload = await response.json();
  } catch (_e) {
    // 204 NO_CONTENT 等非 JSON 响应
  }

  if (!response.ok || (payload && payload.success === false)) {
    const err = new Error((payload && payload.message) || `请求失败（${response.status}）`);
    err.status = response.status;
    throw err;
  }
  return payload ? payload.data : null;
}
