import {useCallback, useEffect, useState} from 'react';
import useRafMouse from './hooks/useRafMouse';
import ParallaxBackground from './components/ParallaxBackground';
import ThemeToggle from './components/ThemeToggle';
import AuthCard from './components/auth/AuthCard';

const THEME_KEY = 'amilingo.theme';

function getInitialTheme() {
  try {
    const saved = window.localStorage.getItem(THEME_KEY);
    if (saved === 'dark') return true;
    if (saved === 'light') return false;
  } catch (_e) {
    // localStorage 不可用时静默回退
  }
  return (
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-color-scheme: dark)').matches
  );
}

export default function App() {
  const [dark, setDark] = useState(getInitialTheme);
  const containerRef = useRafMouse();

  useEffect(() => {
    document.documentElement.classList.toggle('dark', dark);
    try {
      window.localStorage.setItem(THEME_KEY, dark ? 'dark' : 'light');
    } catch (_e) {
      // 忽略持久化失败
    }
  }, [dark]);

  const toggleTheme = useCallback(() => setDark((v) => !v), []);

  return (
    <div
      ref={containerRef}
      className="relative flex min-h-screen items-center justify-center overflow-hidden bg-cream-100 font-sans text-ink-900 transition-colors duration-700 dark:bg-space-950 dark:text-cream-100"
    >
      <ParallaxBackground />
      <ThemeToggle dark={dark} onToggle={toggleTheme} />

      <main className="relative z-10 flex w-full items-center justify-center px-4 py-10">
        <AuthCard />
      </main>

      <footer className="absolute inset-x-0 bottom-4 z-10 text-center">
        <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/60 dark:text-white/25">
          AmiLingo · Golden Orbit · Speak Beyond The Stars
        </p>
      </footer>
    </div>
  );
}
