import {Link} from 'react-router-dom';
import logo from '../../assets/logo.png';

/** 页脚：品牌信息 + 模块速链 + 版权行。 */
export default function Footer() {
  const year = new Date().getFullYear();
  return (
    <footer className="relative z-10 mt-16 border-t border-ink-900/[0.06] bg-white/40 backdrop-blur-xl dark:border-white/[0.06] dark:bg-white/[0.02]">
      <div className="mx-auto grid w-full max-w-7xl gap-10 px-4 py-12 sm:grid-cols-[1.4fr_1fr_1fr] sm:px-6">
        <div>
          <img src={logo} alt="AmiLingo" className="h-8 w-auto object-contain brightness-[0.8] dark:brightness-110" />
          <p className="mt-3 max-w-xs text-xs leading-relaxed text-ink-400 dark:text-white/35">
            Chart your course across the golden orbit of languages — career, contests, research and beyond.
          </p>
        </div>
        <div>
          <p className="font-mono text-[10px] uppercase tracking-[0.26em] text-ink-400/80 dark:text-white/30">Modules</p>
          <ul className="mt-3 space-y-2 text-sm text-ink-500 dark:text-white/50">
            <li><a className="transition-colors hover:text-moss-600 dark:hover:text-orbit-300" href="/career-app/">Career</a></li>
            <li><Link className="transition-colors hover:text-moss-600 dark:hover:text-orbit-300" to="/modules/contest">Contest</Link></li>
            <li><Link className="transition-colors hover:text-moss-600 dark:hover:text-orbit-300" to="/modules/language">Language</Link></li>
            <li><Link className="transition-colors hover:text-moss-600 dark:hover:text-orbit-300" to="/modules/research">Research</Link></li>
          </ul>
        </div>
        <div>
          <p className="font-mono text-[10px] uppercase tracking-[0.26em] text-ink-400/80 dark:text-white/30">Account</p>
          <ul className="mt-3 space-y-2 text-sm text-ink-500 dark:text-white/50">
            <li><Link className="transition-colors hover:text-moss-600 dark:hover:text-orbit-300" to="/space">My Space</Link></li>
            <li><Link className="transition-colors hover:text-moss-600 dark:hover:text-orbit-300" to="/badges">My Badges</Link></li>
            <li><Link className="transition-colors hover:text-moss-600 dark:hover:text-orbit-300" to="/login">Sign In</Link></li>
          </ul>
        </div>
      </div>
      <div className="border-t border-ink-900/[0.05] dark:border-white/[0.05]">
        <div className="mx-auto flex w-full max-w-7xl flex-col items-center justify-between gap-2 px-4 py-5 sm:flex-row sm:px-6">
          <p className="text-xs text-ink-400 dark:text-white/30">© {year} AmiLingo. All rights reserved.</p>
          <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/60 dark:text-white/25">
            Golden Orbit · Speak Beyond The Stars
          </p>
        </div>
      </div>
    </footer>
  );
}
