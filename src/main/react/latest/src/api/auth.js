/**
 * AmiLingo 认证 API 客户端。
 * 与后端 com.amilingo.platform.module.user.controller.AuthController 一一对应：
 *   POST /api/v1/auth/portal/login          统一登录（EMAIL_PWD / PHONE_CODE）
 *   POST /api/v1/auth/portal/login/verify   陌生设备/位置 邮箱验证码二次验证
 *   POST /api/v1/auth/portal/login/resend   二次验证重发验证码
 *   POST /api/v1/auth/portal/phone/send     发送手机号登录验证码
 *   POST /api/v1/auth/portal/register       注册（邮箱 + 用户名 + 密码）
 *
 * 响应统一为 ApiResponse { success, message, data }；
 * 登录 data 为 LoginResultDTO { verificationRequired, challengeId, maskedEmail, user }。
 * 认证凭证由服务端通过 Set-Cookie 下发 HttpOnly access_token，前端不触碰。
 */

const API_BASE = process.env.REACT_APP_API_BASE || '';
const PORTAL = '/api/v1/auth/portal';

async function request(path, { method = 'GET', body } = {}) {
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
    throw new Error((payload && payload.message) || `请求失败（${response.status}）`);
  }
  return payload ? payload.data : null;
}

/** 稳定设备指纹：localStorage 持久化，提升登录设备信任判定稳定性（后端约定字段 deviceId）。 */
export function getDeviceId() {
  const KEY = 'amilingo.deviceId';
  try {
    let id = window.localStorage.getItem(KEY);
    if (!id) {
      id = window.crypto && window.crypto.randomUUID
        ? window.crypto.randomUUID()
        : `${Date.now().toString(16)}-${Math.random().toString(16).slice(2, 10)}`;
      window.localStorage.setItem(KEY, id);
    }
    return id;
  } catch (_e) {
    return null;
  }
}

export const authApi = {
  /** 邮箱 + 密码登录；可能返回 verificationRequired=true 触发二次验证。 */
  loginByEmail({ email, password }) {
    return request(`${PORTAL}/login`, {
      method: 'POST',
      body: {
        loginType: 'EMAIL_PWD',
        credential: { email, password, deviceId: getDeviceId() },
      },
    });
  },

  /** 手机号 + 短信验证码登录（首次登录自动注册，不触发二次验证）。 */
  loginByPhone({ phone, code }) {
    return request(`${PORTAL}/login`, {
      method: 'POST',
      body: {
        loginType: 'PHONE_CODE',
        credential: { phone, code, deviceId: getDeviceId() },
      },
    });
  },

  /** 发送手机号登录验证码。 */
  sendPhoneCode(phone) {
    return request(`${PORTAL}/phone/send`, { method: 'POST', body: { phone } });
  },

  /** 登录二次验证：提交 challengeId + 邮箱验证码。 */
  verifyLogin({ challengeId, code }) {
    return request(`${PORTAL}/login/verify`, {
      method: 'POST',
      body: { challengeId, code },
    });
  },

  /** 重发二次验证邮箱验证码。 */
  resendLoginCode(challengeId) {
    return request(`${PORTAL}/login/resend`, {
      method: 'POST',
      body: { challengeId },
    });
  },

  /** 注册：邮箱 + 用户名 + 密码，成功即签发登录 Cookie。 */
  register({ name, email, password }) {
    return request(`${PORTAL}/register`, {
      method: 'POST',
      body: { name, email, password },
    });
  },
};

/** 登录/注册成功后的跳转目标：?redirect= 优先，默认进入 Career 主页。 */
export function getRedirectTarget() {
  const params = new URLSearchParams(window.location.search);
  const target = params.get('redirect');
  if (target && target.startsWith('/') && !target.startsWith('//')) {
    return target;
  }
  return '/career/';
}
