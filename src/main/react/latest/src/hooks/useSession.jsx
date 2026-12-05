import {createContext, useCallback, useContext, useEffect, useMemo, useState} from 'react';
import {Navigate, useLocation} from 'react-router-dom';
import {userApi} from '../api/user';
import {resetPetVisitGrant} from '../api/pet';
import logo from '../assets/logo.png';

const SessionContext = createContext(null);

/**
 * 会话上下文：应用挂载时拉取一次 GET /users/me，
 * status: loading | authed | guest。
 */
export function SessionProvider({ children }) {
  const [state, setState] = useState({ status: 'loading', user: null });

  const refresh = useCallback(async () => {
    try {
      const user = await userApi.me();
      setState({ status: 'authed', user });
      return user;
    } catch (_e) {
      setState({ status: 'guest', user: null });
      return null;
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  /** 资料更新后同步会话内的用户对象。 */
  const setUser = useCallback((user) => {
    setState({ status: 'authed', user });
  }, []);

  const logout = useCallback(async () => {
    try {
      await userApi.logout();
    } catch (_e) {
      // 网络异常也按本地登出处理
    }
    resetPetVisitGrant();
    setState({ status: 'guest', user: null });
  }, []);

  const value = useMemo(
    () => ({ ...state, refresh, setUser, logout }),
    [state, refresh, setUser, logout],
  );
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  return useContext(SessionContext);
}

/** 全屏加载页：会话探测期间的过渡画面。 */
export function SplashScreen() {
  return (
    <div className="flex min-h-screen items-center justify-center bg-cream-100 dark:bg-space-950">
      <div className="flex flex-col items-center gap-4 animate-fade-in">
        <img src={logo} alt="AmiLingo" className="h-12 w-auto animate-pulse-soft object-contain dark:drop-shadow-[0_8px_24px_rgba(238,177,78,0.45)]" />
        <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/70 dark:text-white/30">
          Establishing Link<span className="animate-blink">…</span>
        </p>
      </div>
    </div>
  );
}

/** 路由守卫：未登录跳转 /login 并携带回跳地址。 */
export function RequireAuth({ children }) {
  const { status } = useSession();
  const location = useLocation();

  if (status === 'loading') {
    return <SplashScreen />;
  }
  if (status === 'guest') {
    const back = encodeURIComponent(location.pathname + location.search);
    return <Navigate to={`/login?redirect=${back}`} replace />;
  }
  return children;
}
