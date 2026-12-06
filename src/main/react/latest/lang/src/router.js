import { useEffect, useState } from "react";

export function currentRoute() {
  const raw = window.location.hash.replace(/^#\/?/, "");
  const [path = "dashboard", query = ""] = raw.split("?");
  return { path: path || "dashboard", query: new URLSearchParams(query) };
}

export function useHashRoute() {
  const [route, setRoute] = useState(currentRoute);
  useEffect(() => {
    const update = () => setRoute(currentRoute());
    window.addEventListener("hashchange", update);
    if (!window.location.hash) window.history.replaceState(null, "", "#/dashboard");
    return () => window.removeEventListener("hashchange", update);
  }, []);
  return route;
}

export function go(path, params = {}) {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") query.set(key, value);
  });
  window.location.hash = `/${path}${query.size ? `?${query}` : ""}`;
}
