/**
 * 表单基础控件：图标库 + 带图标输入框 + 错误提示条。
 */

export const Icons = {
  phone: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
      <rect x="7" y="2.5" width="10" height="19" rx="2.5" />
      <path d="M10.5 18.5h3" strokeLinecap="round" />
    </svg>
  ),
  mail: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
      <rect x="3" y="5" width="18" height="14" rx="2.5" />
      <path d="m4 7 8 6 8-6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  ),
  lock: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
      <rect x="5" y="10.5" width="14" height="9.5" rx="2.5" />
      <path d="M8 10.5V8a4 4 0 1 1 8 0v2.5" strokeLinecap="round" />
    </svg>
  ),
  user: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
      <circle cx="12" cy="8" r="3.6" />
      <path d="M4.5 20c1.4-3.2 4.2-4.8 7.5-4.8s6.1 1.6 7.5 4.8" strokeLinecap="round" />
    </svg>
  ),
  shield: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
      <path d="M12 3 5 5.8v5.4c0 4.4 3 7.9 7 9.8 4-1.9 7-5.4 7-9.8V5.8L12 3Z" strokeLinejoin="round" />
      <path d="m9 11.8 2.2 2.2 3.8-4" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  ),
  code: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
      <path d="m8 8-4 4 4 4M16 8l4 4-4 4" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  ),
  eye: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
      <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z" strokeLinejoin="round" />
      <circle cx="12" cy="12" r="2.8" />
    </svg>
  ),
  eyeOff: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
      <path d="M4 4.5 20 19.5M9.9 5.9A9.6 9.6 0 0 1 12 5.5c6 0 9.5 6.5 9.5 6.5a17.3 17.3 0 0 1-2.7 3.6M6 7.6A16.5 16.5 0 0 0 2.5 12S6 18.5 12 18.5a9 9 0 0 0 3.9-.9" strokeLinecap="round" strokeLinejoin="round" />
      <path d="M9.5 9.8a2.9 2.9 0 0 0 4 4.1" strokeLinecap="round" />
    </svg>
  ),
  alert: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4 shrink-0">
      <path d="M12 8v5" strokeLinecap="round" />
      <circle cx="12" cy="16.4" r="0.4" fill="currentColor" />
      <path d="M10.3 3.8 2.9 17a2 2 0 0 0 1.7 3h14.8a2 2 0 0 0 1.7-3L13.7 3.8a2 2 0 0 0-3.4 0Z" strokeLinejoin="round" />
    </svg>
  ),
  check: (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="h-4 w-4 shrink-0">
      <circle cx="12" cy="12" r="9" />
      <path d="m8.2 12.4 2.6 2.6 5-5.4" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  ),
  spark: (
    <svg viewBox="0 0 24 24" fill="currentColor" className="h-4 w-4">
      <path d="M12 2c.6 4.8 2.4 7.4 9 8-6.6.6-8.4 3.2-9 8-.6-4.8-2.4-7.4-9-8 6.6-.6 8.4-3.2 9-8Z" />
    </svg>
  ),
};

/** 带左侧图标（可选右侧插槽）的输入框 */
export function Field({ icon, right, shakeKey, children }) {
  return (
    <div className="group relative" key={shakeKey}>
      <span className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-ink-400 transition-colors group-focus-within:text-moss-600 dark:text-white/35 dark:group-focus-within:text-orbit-400">
        {icon}
      </span>
      {children}
      {right && <span className="absolute right-3 top-1/2 -translate-y-1/2">{right}</span>}
    </div>
  );
}

/** 错误 / 通知横幅 */
export function Banner({ type = 'error', children }) {
  const isError = type === 'error';
  return (
    <div
      className={`flex items-start gap-2.5 rounded-xl border px-3.5 py-2.5 text-xs leading-relaxed animate-fade-in ${
        isError
          ? 'border-red-500/25 bg-red-500/[0.08] text-red-600 dark:border-red-400/25 dark:bg-red-400/10 dark:text-red-300'
          : 'border-moss-600/25 bg-moss-600/[0.07] text-moss-700 dark:border-orbit-400/25 dark:bg-orbit-400/10 dark:text-orbit-300'
      }`}
      role={isError ? 'alert' : 'status'}
    >
      {isError ? Icons.alert : Icons.check}
      <span>{children}</span>
    </div>
  );
}

/** 提交按钮：loading 时显示轨道环 spinner */
export function SubmitButton({ loading, children }) {
  return (
    <button type="submit" disabled={loading} className="btn-primary btn-sheen">
      <span className={`inline-flex items-center justify-center gap-2 transition-opacity ${loading ? 'opacity-0' : 'opacity-100'}`}>
        {children}
      </span>
      {loading && (
        <span className="absolute inset-0 flex items-center justify-center">
          <span className="h-5 w-5 animate-spin rounded-full border-2 border-white/40 border-t-white dark:border-space-950/30 dark:border-t-space-950" />
        </span>
      )}
    </button>
  );
}

export const inputCls = 'field-input pl-11';
export const inputClsWithRight = 'field-input pl-11 pr-20';
