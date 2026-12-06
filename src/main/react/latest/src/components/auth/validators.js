/** 客户端校验规则（与后端策略一致：大陆手机号 / 密码 8-32 位字母+数字） */

export const PHONE_RE = /^1[3-9]\d{9}$/;
export const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
export const CODE_RE = /^\d{4,8}$/;
export const PASSWORD_RE = /^(?=.*[A-Za-z])(?=.*\d)[A-Za-z\d]{8,32}$/;

export function validatePhone(phone) {
  if (!phone) return '请输入手机号';
  if (!PHONE_RE.test(phone)) return '手机号格式不正确';
  return null;
}

export function validateEmail(email) {
  if (!email) return '请输入邮箱';
  if (!EMAIL_RE.test(email)) return '邮箱格式不正确';
  return null;
}

export function validateCode(code) {
  if (!code) return '请输入验证码';
  if (!CODE_RE.test(code.trim())) return '验证码为 4-8 位数字';
  return null;
}

export function validatePassword(password) {
  if (!password) return '请输入密码';
  if (!PASSWORD_RE.test(password)) return '密码需为 8-32 位，且同时包含字母和数字';
  return null;
}
