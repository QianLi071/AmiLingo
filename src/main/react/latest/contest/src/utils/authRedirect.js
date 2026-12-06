/** 主站登录页地址，携带登录后的回跳地址。 */
export function buildLoginUrl(current) {
  return `/login?redirect=${encodeURIComponent(current || "/")}`;
}

/** 是否已在登录页，避免 401 时反复跳转。 */
export function isLoginPath(pathname) {
  return String(pathname || "").startsWith("/login");
}