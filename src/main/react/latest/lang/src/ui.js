import { useEffect, useRef, useState } from "react";

/* Loading/error state wrapper */
export function useAsync(fn, deps = []) {
  const [state, setState] = useState({ loading: true, data: null, error: null });
  const [tick, setTick] = useState(0);
  const fnRef = useRef(fn);
  fnRef.current = fn;

  useEffect(() => {
    let alive = true;
    setState((s) => ({ ...s, loading: true, error: null }));
    fnRef.current()
      .then((data) => alive && setState({ loading: false, data, error: null }))
      .catch((error) => alive && setState({ loading: false, data: null, error }));
    return () => {
      alive = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick]);

  return {
    loading: state.loading,
    data: state.data,
    error: state.error,
    reload: () => setTick((n) => n + 1),
    setData: (updater) =>
      setState((s) => ({
        ...s,
        data: typeof updater === "function" ? updater(s.data) : updater
      }))
  };
}

export function Spinner() {
  return (
    <div className="flex items-center justify-center gap-3 py-16 text-muted">
      <span className="h-5 w-5 animate-spin rounded-full border-2 border-brand-400 border-t-transparent" />
      <span className="text-sm">Loading…</span>
    </div>
  );
}

export function ErrorState({ error, onRetry }) {
  return (
    <div className="glass-soft flex flex-col items-center gap-4 rounded-2xl p-10 text-center">
      <div className="text-3xl">😕</div>
      <p className="text-sm text-muted">{error?.message || "Something went wrong"}</p>
      {onRetry && (
        <button className="btn-ghost" onClick={onRetry}>
          Retry
        </button>
      )}
    </div>
  );
}

export function EmptyState({ icon = "✨", title, desc, action }) {
  return (
    <div className="glass-soft flex flex-col items-center gap-3 rounded-2xl p-10 text-center">
      <div className="text-3xl">{icon}</div>
      <div className="font-semibold text-ink">{title}</div>
      {desc && <p className="max-w-sm text-sm text-muted">{desc}</p>}
      {action}
    </div>
  );
}

export function Toast({ toast }) {
  if (!toast) return null;
  const { type, message } = toast;
  const cls =
    type === "error"
      ? "from-rose-500 to-red-400"
      : type === "success"
      ? "from-brand-400 to-coral"
      : "from-brand-400 to-brand-600";
  return (
    <div className="fixed left-1/2 top-6 z-[100] -translate-x-1/2">
      <div
        className={`animate-fadeUp rounded-xl bg-gradient-to-r ${cls} px-5 py-3 text-sm font-semibold text-white shadow-xl`}
      >
        {message}
      </div>
    </div>
  );
}

/* Ring progress */
export function Ring({ value = 0, size = 120, stroke = 10, color = "#ff7a1a", children }) {
  const r = (size - stroke) / 2;
  const c = 2 * Math.PI * r;
  const pct = Math.max(0, Math.min(100, value));
  return (
    <div className="relative inline-flex items-center justify-center" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="rgba(255,255,255,0.5)" strokeWidth={stroke} />
        <circle
          cx={size / 2}
          cy={size / 2}
          r={r}
          fill="none"
          stroke={color}
          strokeWidth={stroke}
          strokeLinecap="round"
          strokeDasharray={c}
          strokeDashoffset={c - (c * pct) / 100}
          style={{ transition: "stroke-dashoffset 0.8s ease" }}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">{children}</div>
    </div>
  );
}

/* Segmented bar */
export function Bar({ value = 0, color = "linear-gradient(90deg,#ff9d33,#ff6b5e)" }) {
  const pct = Math.max(0, Math.min(100, value));
  return (
    <div className="h-2 w-full overflow-hidden rounded-full bg-white/60">
      <div className="h-full rounded-full" style={{ width: `${pct}%`, background: color, transition: "width 0.6s ease" }} />
    </div>
  );
}

/* Form field */
export function Field({ label, hint, children }) {
  return (
    <div>
      <label className="label">{label}</label>
      {children}
      {hint && <small className="mt-1 block text-[11px] text-muted">{hint}</small>}
    </div>
  );
}

/* Section marker: compatible with frontend full names (LISTENING…) and backend codes (L/R/W/S) */
export const SECTION_CODES = {
  LISTENING: "L",
  READING: "R",
  WRITING: "W",
  SPEAKING: "S"
};

export const SECTION_LABELS = {
  LISTENING: "Listening",
  READING: "Reading",
  WRITING: "Writing",
  SPEAKING: "Speaking",
  L: "Listening",
  R: "Reading",
  W: "Writing",
  S: "Speaking"
};

export const SECTION_COLORS = {
  LISTENING: "#ff7a1a",
  READING: "#ff9d33",
  WRITING: "#ff6b5e",
  SPEAKING: "#fbbf24",
  L: "#ff7a1a",
  R: "#ff9d33",
  W: "#ff6b5e",
  S: "#fbbf24"
};

export function sectionColor(section) {
  return SECTION_COLORS[section] || "#ff7a1a";
}

/* Normalize backend maps keyed by codes (L/R/W/S) into frontend full-name keys for form display */
export function sectionMapToNames(map) {
  const out = {};
  Object.entries(map || {}).forEach(([k, v]) => {
    const name = Object.keys(SECTION_CODES).find((n) => SECTION_CODES[n] === k) || k;
    out[name] = v;
  });
  return out;
}
