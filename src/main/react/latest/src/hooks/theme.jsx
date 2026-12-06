import {createContext, useCallback, useContext, useEffect, useMemo, useState} from 'react';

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

const ThemeContext = createContext({ dark: false, toggleTheme: () => {} });

/** 全局明暗主题：写入 <html> dark class 并持久化到 localStorage。 */
export function ThemeProvider({ children }) {
  const [dark, setDark] = useState(getInitialTheme);

  useEffect(() => {
    document.documentElement.classList.toggle('dark', dark);
    try {
      window.localStorage.setItem(THEME_KEY, dark ? 'dark' : 'light');
    } catch (_e) {
      // 忽略持久化失败
    }
  }, [dark]);

  const toggleTheme = useCallback(() => setDark((v) => !v), []);
  const value = useMemo(() => ({ dark, toggleTheme }), [dark, toggleTheme]);
  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>;
}

export function useTheme() {
  return useContext(ThemeContext);
}
