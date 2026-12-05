import {useEffect} from 'react';
import {Navigate} from 'react-router-dom';
import useRafMouse from '../hooks/useRafMouse';
import {useSession} from '../hooks/useSession';
import {useTheme} from '../hooks/theme';
import {getRedirectTarget} from '../api/auth';
import {resetPetVisitGrant} from '../api/pet';
import ParallaxBackground from '../components/ParallaxBackground';
import ThemeToggle from '../components/ThemeToggle';
import AuthCard from '../components/auth/AuthCard';

/**
 * 登录 & 注册门户。进入本页即视为一次新的登录会话开始：
 * 重置宠物到访签到标记，使登录成功后进入主界面可再次获得 +10 经验。
 */
export default function LoginPage() {
  const containerRef = useRafMouse();
  const { dark, toggleTheme } = useTheme();
  const { status } = useSession();

  useEffect(() => {
    resetPetVisitGrant();
  }, []);

  // 已登录用户直接跳过登录页
  if (status === 'authed') {
    return <Navigate to={getRedirectTarget()} replace />;
  }

  return (
    <div
      ref={containerRef}
      className="relative flex min-h-screen items-center justify-center overflow-hidden bg-cream-100 font-sans text-ink-900 transition-colors duration-700 dark:bg-space-950 dark:text-cream-100"
    >
      <ParallaxBackground />
      <ThemeToggle dark={dark} onToggle={toggleTheme} />

      <main className="relative z-10 flex w-full items-center justify-center px-4 py-10">
        {status === 'loading' ? (
          <div className="glass-card flex w-full max-w-[400px] flex-col items-center gap-4 px-7 py-16 animate-rise-in">
            <span className="h-8 w-8 animate-spin rounded-full border-2 border-moss-600/30 border-t-moss-600 dark:border-orbit-400/30 dark:border-t-orbit-400" />
            <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/70 dark:text-white/30">Checking Session</p>
          </div>
        ) : (
          <AuthCard />
        )}
      </main>

      <footer className="absolute inset-x-0 bottom-4 z-10 text-center">
        <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/60 dark:text-white/25">
          AmiLingo · Golden Orbit · Speak Beyond The Stars
        </p>
      </footer>
    </div>
  );
}
