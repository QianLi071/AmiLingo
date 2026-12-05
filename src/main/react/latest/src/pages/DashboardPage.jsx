import {useEffect, useState} from 'react';
import useRafMouse from '../hooks/useRafMouse';
import {useSession} from '../hooks/useSession';
import {isPetVisitGranted, markPetVisitGranted, petApi} from '../api/pet';
import ParallaxBackground from '../components/ParallaxBackground';
import Navbar from '../components/layout/Navbar';
import Footer from '../components/layout/Footer';
import ModuleGrid from '../components/dashboard/ModuleGrid';
import PetSection from '../components/pet/PetSection';

/** 主界面：顶部导航 + 欢迎区 + 模块平铺 + 宠物 + 页脚。 */
export default function DashboardPage() {
  const containerRef = useRafMouse();
  const { user } = useSession();
  const [pet, setPet] = useState(null);
  const [granted, setGranted] = useState(false);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      try {
        if (!isPetVisitGranted()) {
          // 本次登录首次到访：+10 经验并播放粒子动画
          const p = await petApi.visit();
          if (cancelled) return;
          setPet(p);
          setGranted(true);
          markPetVisitGranted();
        } else {
          const p = await petApi.status();
          if (!cancelled) setPet(p);
        }
      } catch (_e) {
        // 宠物服务异常时保留默认占位形象
      }
    })();
    return () => { cancelled = true; };
  }, []);

  const displayName = (user && (user.nickname || user.name)) || 'Traveler';
  const today = new Date().toLocaleDateString('en-US', { weekday: 'long', month: 'short', day: 'numeric' });

  return (
    <div
      ref={containerRef}
      className="relative min-h-screen bg-cream-100 font-sans text-ink-900 transition-colors duration-700 dark:bg-space-950 dark:text-cream-100"
    >
      <ParallaxBackground />
      <Navbar />

      <main className="relative z-10 mx-auto w-full max-w-7xl px-4 pb-10 pt-10 sm:px-6">
        {/* 欢迎区 */}
        <section className="mb-10 animate-rise-in px-1">
          <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/80 dark:text-white/30">{today}</p>
          <h1 className="mt-2 text-3xl font-black tracking-tight text-ink-900 sm:text-4xl dark:text-cream-100">
            Welcome back,{' '}
            <span className="bg-gradient-to-r from-moss-600 to-emerald-500 bg-clip-text text-transparent dark:from-orbit-300 dark:to-amber-500">
              {displayName}
            </span>
          </h1>
          <p className="mt-2 text-sm text-ink-400 dark:text-white/40">
            The golden orbit is calm today. Pick a sector and keep your streak alive.
          </p>
        </section>

        <ModuleGrid />
        <PetSection pet={pet} granted={granted} onBurstDone={() => setGranted(false)} />
      </main>

      <Footer />
    </div>
  );
}
