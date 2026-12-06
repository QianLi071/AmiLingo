import { useEffect, useState } from "react";

export function currentRoute() {
  const raw = window.location.hash.replace(/^#\/?/, "");
  const [path = "jobs", query = ""] = raw.split("?");
  return { path: path || "jobs", query: new URLSearchParams(query) };
}

export function useHashRoute() {
  const [route, setRoute] = useState(currentRoute);
  useEffect(() => {
    const update = () => setRoute(currentRoute());
    window.addEventListener("hashchange", update);
    if (!window.location.hash) window.history.replaceState(null, "", "#/jobs");
    return () => window.removeEventListener("hashchange", update);
  }, []);
  return route;
}

export function go(path, params = {}) {
  const query = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => value && query.set(key, value));
  const queryString = query.toString();
  window.location.hash = `/${path}${queryString ? `?${queryString}` : ""}`;
}
