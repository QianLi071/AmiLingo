/** 客户端校验规则（与后端策略一致：大陆手机号 / 密码 8-32 位字母+数字） */

export const PHONE_RE = /^1[3-9]\d{9}$/;
export const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
export const CODE_RE = /^\d{4,8}$/;
export const PASSWORD_RE = /^(?=.*[A-Za-z])(?=.*\d)[A-Za-z\d]{8,32}$/;

export function validatePhone(phone) {
  if (!phone) return 'Please enter mobile phone number';
  if (!PHONE_RE.test(phone)) return 'Mobile phone number format is incorrect';
  return null;
}

export function validateEmail(email) {
  if (!email) return 'Please enter your email';
  if (!EMAIL_RE.test(email)) return 'Email format is incorrect';
  return null;
}

export function validateCode(code) {
  if (!code) return 'Please enter the verification code';
  if (!CODE_RE.test(code.trim())) return 'Verification code is 4-8 digits';
  return null;
}

export function validatePassword(password) {
  if (!password) return 'Please enter password';
  if (!PASSWORD_RE.test(password)) return 'Password must be 8-32 characters long and contain both letters and numbers';
  return null;
}
