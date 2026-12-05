import {Link, useParams} from 'react-router-dom';
import useRafMouse from '../hooks/useRafMouse';
import ParallaxBackground from '../components/ParallaxBackground';
import Navbar from '../components/layout/Navbar';
import Footer from '../components/layout/Footer';
import PixelPlanet from '../components/PixelPlanet';

const TITLES = {
  contest: 'Contest',
  interest: 'Interest',
  language: 'Language',
  paper: 'Paper',
  patent: 'Patent',
  research: 'Research',
  badges: 'My Badges',
};

/** 模块占位页：路由已就位，功能由其他成员实现。 */
export default function PlaceholderPage({ moduleKey }) {
  const containerRef = useRafMouse();
  const params = useParams();
  const key = moduleKey || params.moduleKey || '';
  const title = TITLES[key] || 'Module';

  return (
    <div
      ref={containerRef}
      className="relative flex min-h-screen flex-col bg-cream-100 font-sans text-ink-900 transition-colors duration-700 dark:bg-space-950 dark:text-cream-100"
    >
      <ParallaxBackground />
      <Navbar />

      <main className="relative z-10 mx-auto flex w-full max-w-3xl flex-1 items-center justify-center px-4 py-16">
        <div className="glass-card flex w-full flex-col items-center gap-6 px-8 py-14 text-center animate-rise-in">
          <div className="animate-float-slow">
            <PixelPlanet size={96} cells={24} palette="gas" seed={11} ring speed={0.8} />
          </div>
          <div>
            <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/80 dark:text-white/30">Sector Under Construction</p>
            <h1 className="mt-2 text-3xl font-black tracking-tight text-ink-900 dark:text-cream-100">{title}</h1>
            <p className="mx-auto mt-3 max-w-md text-sm leading-relaxed text-ink-400 dark:text-white/40">
              This sector of the golden orbit is being forged by the crew. The route is locked in —
              check back soon.
            </p>
          </div>
          <Link
            to="/"
            className="btn-primary btn-sheen inline-flex w-auto items-center gap-2 px-6 no-underline"
          >
            Back to Dashboard
          </Link>
        </div>
      </main>

      <Footer />
    </div>
  );
}
