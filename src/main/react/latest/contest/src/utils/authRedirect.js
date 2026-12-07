/** Main-site login URL with a post-login return path. */
export function buildLoginUrl(current) {
  return `/login?redirect=${encodeURIComponent(current || "/")}`;
}

/** Whether we are already on the login page, to avoid redirect loops on 401. */
export function isLoginPath(pathname) {
  return String(pathname || "").startsWith("/login");
}