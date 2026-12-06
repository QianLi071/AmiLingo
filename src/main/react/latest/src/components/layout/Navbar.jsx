import {useEffect, useState} from 'react';
import {Link, useNavigate} from 'react-router-dom';
import logo from '../../assets/logo.png';
import {useSession} from '../../hooks/useSession';
import {useTheme} from '../../hooks/theme';
import {userApi} from '../../api/user';
import ThemeToggle from '../ThemeToggle';

/** 顶部导航栏：左侧 Logo，右侧主题切换 + 用户头像悬浮菜单。 */
export default function Navbar() {
  const { user, logout } = useSession();
  const { dark, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [stats, setStats] = useState(null);

  useEffect(() => {
    let cancelled = false;
    userApi.stats()
      .then((s) => { if (!cancelled) setStats(s); })
      .catch(() => {});
    return () => { cancelled = true; };
  }, []);

  const displayName = (user && (user.nickname || user.name)) || 'Traveler';
  const initial = displayName.trim().charAt(0).toUpperCase() || 'A';

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <header className="sticky top-0 z-40 border-b border-white/50 bg-white/55 backdrop-blur-2xl transition-colors duration-500 dark:border-white/[0.06] dark:bg-space-950/55">
      <nav className="mx-auto flex h-16 w-full max-w-7xl items-center justify-between gap-4 px-4 sm:px-6">
        {/* 左侧：Logo 字标 */}
        <Link to="/" className="group flex items-center gap-3" aria-label="AmiLingo Home">
          <img
            src={logo}
            alt="AmiLingo"
            className="h-9 w-auto object-contain brightness-[0.8] contrast-[1.1] transition-transform duration-500 group-hover:scale-[1.05] group-hover:-rotate-1 dark:h-10 dark:brightness-110 dark:drop-shadow-[0_6px_20px_rgba(238,177,78,0.4)]"
          />
          <span className="hidden select-none font-mono text-[10px] uppercase tracking-[0.28em] text-ink-400/70 sm:block dark:text-white/30">
            Golden Orbit
          </span>
        </Link>

        {/* 右侧：主题切换 + 头像菜单 */}
        <div className="flex items-center gap-3">
          <ThemeToggle dark={dark} onToggle={toggleTheme} inline />

          <div className="group relative">
            <button
              type="button"
              aria-label="Account menu"
              className="flex h-11 w-11 items-center justify-center overflow-hidden rounded-2xl border border-ink-900/10 bg-gradient-to-br from-moss-600 to-emerald-400 text-base font-bold text-white shadow-sm transition-all hover:scale-105 hover:shadow-md active:scale-95 dark:border-white/10 dark:from-orbit-400 dark:to-amber-600 dark:text-space-950"
            >
              {user && user.avatarUrl ? (
                <img src={user.avatarUrl} alt={displayName} className="h-full w-full object-cover" />
              ) : (
                initial
              )}
            </button>

            {/* 悬浮展开菜单（含桥接区，防止间隙断触） */}
            <div className="pointer-events-none absolute right-0 top-full w-72 translate-y-2 pt-3 opacity-0 transition-all duration-200 ease-out group-hover:pointer-events-auto group-hover:translate-y-0 group-hover:opacity-100 group-focus-within:pointer-events-auto group-focus-within:translate-y-0 group-focus-within:opacity-100">
              <div className="glass-card origin-top-right overflow-hidden rounded-2xl p-0 animate-none">
                {/* 用户摘要 */}
                <div className="flex items-center gap-3 px-5 pb-4 pt-5">
                  <div className="flex h-12 w-12 shrink-0 items-center justify-center overflow-hidden rounded-xl bg-gradient-to-br from-moss-600 to-emerald-400 text-lg font-bold text-white dark:from-orbit-400 dark:to-amber-600 dark:text-space-950">
                    {user && user.avatarUrl ? (
                      <img src={user.avatarUrl} alt={displayName} className="h-full w-full object-cover" />
                    ) : (
                      initial
                    )}
                  </div>
                  <div className="min-w-0">
                    <p className="truncate text-sm font-bold text-ink-900 dark:text-cream-100">{displayName}</p>
                    <p className="truncate font-mono text-[10px] uppercase tracking-wider text-ink-400 dark:text-white/35">
                      @{user ? user.name : '—'}
                    </p>
                  </div>
                </div>

                {/* 等级 / 连续打卡 / 徽章 */}
                <div className="grid grid-cols-3 gap-2 px-5 pb-4">
                  <MenuStat label="Level" value={stats ? `Lv.${stats.level}` : '—'} accent />
                  <MenuStat label="Streak" value={stats ? `${stats.currentStreak}d` : '—'} icon="🔥" />
                  <MenuStat label="Badges" value={stats ? String(stats.badgeCount) : '—'} icon="🏅" />
                </div>

                <div className="mx-5 border-t border-ink-900/[0.07] dark:border-white/[0.08]" />

                {/* 菜单项 */}
                <div className="flex flex-col gap-0.5 px-3 py-3">
                  <MenuLink to="/space" label="My Space" icon={<IconUser />} />
                  <MenuLink to="/badges" label="My Badges" icon={<IconMedal />} />
                </div>

                <div className="mx-5 border-t border-ink-900/[0.07] dark:border-white/[0.08]" />

                <div className="px-3 py-3">
                  <button
                    type="button"
                    onClick={handleLogout}
                    className="flex w-full items-center gap-3 rounded-xl px-3 py-2 text-left text-sm font-medium text-red-500 transition-colors hover:bg-red-500/[0.08] dark:text-red-400"
                  >
                    <IconLogout />
                    Sign Out
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </nav>
    </header>
  );
}

function MenuStat({ label, value, icon, accent = false }) {
  return (
    <div className="flex flex-col items-center gap-0.5 rounded-xl bg-ink-900/[0.04] px-2 py-2.5 dark:bg-white/[0.05]">
      <span className={`text-sm font-black ${accent ? 'text-moss-600 dark:text-orbit-300' : 'text-ink-900 dark:text-cream-100'}`}>
        {icon && <span className="mr-0.5 text-xs">{icon}</span>}
        {value}
      </span>
      <span className="font-mono text-[9px] uppercase tracking-[0.18em] text-ink-400 dark:text-white/35">{label}</span>
    </div>
  );
}

function MenuLink({ to, label, icon }) {
  return (
    <Link
      to={to}
      className="flex items-center gap-3 rounded-xl px-3 py-2 text-sm font-medium text-ink-700 transition-colors hover:bg-moss-600/[0.08] hover:text-moss-700 dark:text-cream-100/80 dark:hover:bg-white/[0.07] dark:hover:text-orbit-300"
    >
      {icon}
      {label}
    </Link>
  );
}

const ICON_CLS = 'h-4 w-4 shrink-0 opacity-70';

function IconUser() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" className={ICON_CLS} aria-hidden="true">
      <circle cx="12" cy="8" r="4" />
      <path d="M4 21c0-4 3.6-6.5 8-6.5s8 2.5 8 6.5" />
    </svg>
  );
}

function IconMedal() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" className={ICON_CLS} aria-hidden="true">
      <circle cx="12" cy="14" r="5" />
      <path d="M9 9.5 7 3h10l-2 6.5" />
      <path d="M12 12.2v2.6l1.7 1" />
    </svg>
  );
}

function IconLogout() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" className={ICON_CLS} aria-hidden="true">
      <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
      <path d="m16 17 5-5-5-5" />
      <path d="M21 12H9" />
    </svg>
  );
}
