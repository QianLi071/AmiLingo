import {useCallback, useRef} from 'react';
import {useNavigate} from 'react-router-dom';
import {IconCareer, IconContest, IconInterest, IconLanguage, IconPaper, IconPatent, IconResearch,} from './moduleIcons';

/**
 * 模块平铺网格：毛玻璃卡片 + 跟随鼠标的小幅 3D 旋转（限幅 ±7°）。
 * career 跳转已有的 Career 应用（独立构建产物 /career-app/），
 * 其余模块进入占位路由（由其他成员实现）。
 */
const MODULES = [
  {
    key: 'career',
    title: 'Career',
    desc: 'Jobs, internships & interview prep',
    icon: <IconCareer />,
    tile: 'from-emerald-500/90 to-teal-400/90 dark:from-emerald-400/80 dark:to-teal-300/80',
    href: '/career-app/',
    external: true,
    featured: true,
    status: 'Live',
  },
  {
    key: 'contest',
    title: 'Contest',
    desc: 'Competitions, rankings & glory',
    icon: <IconContest />,
    tile: 'from-amber-500/90 to-orange-400/90 dark:from-amber-400/80 dark:to-orange-300/80',
    href: '/contest-app/',
    external: true,
    status: 'Live',
  },
  {
    key: 'interest',
    title: 'Interest',
    desc: 'Clubs & communities you love',
    icon: <IconInterest />,
    tile: 'from-rose-500/90 to-pink-400/90 dark:from-rose-400/80 dark:to-pink-300/80',
  },
  {
    key: 'language',
    title: 'Language',
    desc: 'Courses, writing & speaking drills',
    icon: <IconLanguage />,
    tile: 'from-sky-500/90 to-cyan-400/90 dark:from-sky-400/80 dark:to-cyan-300/80',
  },
  {
    key: 'paper',
    title: 'Paper',
    desc: 'Academic writing & publications',
    icon: <IconPaper />,
    tile: 'from-violet-500/90 to-purple-400/90 dark:from-violet-400/80 dark:to-purple-300/80',
  },
  {
    key: 'patent',
    title: 'Patent',
    desc: 'Ideas worth protecting',
    icon: <IconPatent />,
    tile: 'from-lime-500/90 to-green-400/90 dark:from-lime-400/80 dark:to-green-300/80',
  },
  {
    key: 'research',
    title: 'Research',
    desc: 'Projects, labs & discovery',
    icon: <IconResearch />,
    tile: 'from-indigo-500/90 to-blue-400/90 dark:from-indigo-400/80 dark:to-blue-300/80',
  },
];

const MAX_TILT = 7; // 3D 旋转限幅（度）

function ModuleCard({ mod, index }) {
  const navigate = useNavigate();
  const cardRef = useRef(null);

  const handleMove = useCallback((e) => {
    const el = cardRef.current;
    if (!el) return;
    const rect = el.getBoundingClientRect();
    const px = ((e.clientX - rect.left) / rect.width) * 2 - 1;
    const py = ((e.clientY - rect.top) / rect.height) * 2 - 1;
    el.style.setProperty('--ry', `${(px * MAX_TILT).toFixed(2)}deg`);
    el.style.setProperty('--rx', `${(-py * MAX_TILT).toFixed(2)}deg`);
    el.style.setProperty('--lift', '1');
  }, []);

  const handleLeave = useCallback(() => {
    const el = cardRef.current;
    if (!el) return;
    el.style.setProperty('--rx', '0deg');
    el.style.setProperty('--ry', '0deg');
    el.style.setProperty('--lift', '0');
  }, []);

  const handleClick = useCallback(() => {
    if (mod.external) {
      window.location.assign(mod.href);
    } else {
      navigate(`/modules/${mod.key}`);
    }
  }, [mod, navigate]);

  return (
    <button
      ref={cardRef}
      type="button"
      onMouseMove={handleMove}
      onMouseLeave={handleLeave}
      onClick={handleClick}
      className={`module-card group relative overflow-hidden rounded-3xl border border-white/60 bg-white/60 p-6 text-left shadow-[0_18px_50px_-20px_rgba(21,23,28,0.25)] backdrop-blur-2xl dark:border-white/[0.08] dark:bg-white/[0.05] dark:shadow-[0_18px_50px_-16px_rgba(0,0,0,0.6)] ${
        mod.featured ? 'sm:col-span-2 sm:flex sm:items-center sm:gap-6' : ''
      } animate-rise-in`}
      style={{ animationDelay: `${index * 70}ms` }}
    >
      {/* 斜切高光 */}
      <span className="pointer-events-none absolute inset-0 -translate-x-full bg-gradient-to-br from-white/40 via-white/10 to-transparent transition-transform duration-700 group-hover:translate-x-0 dark:from-white/[0.08] dark:via-white/[0.03]" aria-hidden="true" />

      <span className={`relative flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br text-white shadow-lg dark:text-space-950 ${mod.tile}`}>
        {mod.icon}
      </span>

      <span className={`relative mt-4 block min-w-0 ${mod.featured ? 'sm:mt-0 sm:flex-1' : ''}`}>
        <span className="flex items-center gap-2">
          <span className="text-base font-bold tracking-tight text-ink-900 dark:text-cream-100">{mod.title}</span>
          {mod.status && (
            <span className="rounded-full bg-moss-600/10 px-2 py-0.5 font-mono text-[9px] font-bold uppercase tracking-[0.18em] text-moss-700 dark:bg-orbit-400/15 dark:text-orbit-300">
              {mod.status}
            </span>
          )}
        </span>
        <span className="mt-1 block text-xs leading-relaxed text-ink-400 dark:text-white/40">{mod.desc}</span>
      </span>

      <span
        className={`relative mt-4 flex items-center gap-1.5 font-mono text-[10px] uppercase tracking-[0.22em] text-ink-400/80 transition-colors group-hover:text-moss-600 dark:text-white/35 dark:group-hover:text-orbit-300 ${mod.featured ? 'sm:mt-0' : ''}`}
      >
        {mod.external ? 'Launch' : 'Soon'}
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" className="h-3.5 w-3.5 transition-transform duration-300 group-hover:translate-x-1" aria-hidden="true">
          <path d="M5 12h14" />
          <path d="m13 6 6 6-6 6" />
        </svg>
      </span>
    </button>
  );
}

export default function ModuleGrid() {
  return (
    <section aria-label="Modules">
      <div className="mb-5 flex items-end justify-between px-1">
        <div>
          <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/80 dark:text-white/30">Navigation Deck</p>
          <h2 className="mt-1 text-xl font-black tracking-tight text-ink-900 dark:text-cream-100">Choose Your Orbit</h2>
        </div>
        <p className="hidden font-mono text-[10px] uppercase tracking-[0.2em] text-ink-400/50 sm:block dark:text-white/25">
          7 Sectors Online
        </p>
      </div>
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {MODULES.map((mod, i) => (
          <ModuleCard key={mod.key} mod={mod} index={i} />
        ))}
      </div>
    </section>
  );
}
