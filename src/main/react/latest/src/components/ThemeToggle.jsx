/**
 * 明暗风格切换：太阳/月相图标变形动画。
 * inline=true 时脱离 fixed 定位，嵌入导航栏等布局流内使用。
 */
export default function ThemeToggle({ dark, onToggle, inline = false }) {
  const placement = inline
    ? 'relative'
    : 'fixed right-5 top-5 z-50';
  return (
    <button
      type="button"
      onClick={onToggle}
      aria-label={dark ? '切换到浅色模式' : '切换到深色模式'}
      className={`group ${placement} flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl border border-ink-900/10 bg-white/60 text-ink-700 shadow-sm backdrop-blur-xl transition-all hover:scale-105 hover:shadow-md active:scale-95 dark:border-white/10 dark:bg-white/[0.07] dark:text-orbit-300`}
    >
      <span className="relative block h-5 w-5 overflow-visible">
        {/* 太阳核心 / 月盘 */}
        <span
          className={`absolute inset-0 rounded-full transition-all duration-500 ${
            dark
              ? 'translate-x-0 bg-orbit-300 shadow-[inset_5px_-3px_0_0_rgba(9,13,26,0.9)]'
              : 'bg-amber-400 shadow-[0_0_14px_rgba(251,191,36,0.7)]'
          }`}
        />
        {/* 光芒（浅色模式） */}
        {!dark && (
          <span className="absolute -inset-1.5 animate-spin-slow" style={{ animationDuration: '14s' }}>
            {Array.from({ length: 8 }, (_, i) => (
              <span
                key={i}
                className="absolute left-1/2 top-1/2 h-[3px] w-[3px] rounded-full bg-amber-400/90"
                style={{
                  transform: `rotate(${i * 45}deg) translateX(11px)`,
                  transformOrigin: '0 0',
                }}
              />
            ))}
          </span>
        )}
        {/* 星点（深色模式） */}
        {dark && (
          <>
            <span className="absolute -right-1 -top-1 h-1 w-1 animate-twinkle rounded-full bg-white" />
            <span className="absolute -left-1.5 top-0.5 h-[3px] w-[3px] animate-twinkle rounded-full bg-white/80" style={{ animationDelay: '0.7s' }} />
            <span className="absolute -bottom-1 left-0 h-[2px] w-[2px] animate-twinkle rounded-full bg-white/60" style={{ animationDelay: '1.3s' }} />
          </>
        )}
      </span>
    </button>
  );
}
