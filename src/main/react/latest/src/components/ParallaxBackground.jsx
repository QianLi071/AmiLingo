import PixelPlanet from './PixelPlanet';
import MusicNotes from './MusicNotes';

/**
 * 沉浸式背景：多层模糊玻璃光斑 + 动态像素行星 + 漂浮音符 + 星野，
 * 每层以不同深度响应 --px/--py，形成随鼠标游移的三维视差。
 */

const ORBS = [
  // 浅色：奶油/薄荷/杏色柔光；深色：星云的辉光
  { size: 520, left: '-8%', top: '-12%', depth: 26, cls: 'bg-emerald-200/50 dark:bg-emerald-500/[0.13]', blur: 'blur-[110px]' },
  { size: 420, left: '62%', top: '-6%', depth: 40, cls: 'bg-amber-200/45 dark:bg-indigo-500/[0.14]', blur: 'blur-[100px]' },
  { size: 380, left: '70%', top: '58%', depth: 20, cls: 'bg-teal-100/60 dark:bg-cyan-400/[0.10]', blur: 'blur-[90px]' },
  { size: 300, left: '6%', top: '62%', depth: 52, cls: 'bg-orange-100/50 dark:bg-orbit-500/[0.10]', blur: 'blur-[80px]' },
  { size: 220, left: '38%', top: '30%', depth: 64, cls: 'bg-lime-100/40 dark:bg-fuchsia-400/[0.07]', blur: 'blur-[70px]' },
];

const STARS = Array.from({ length: 42 }, (_, i) => ({
  left: `${(i * 37.7 + 11) % 100}%`,
  top: `${(i * 53.3 + 7) % 100}%`,
  size: (i % 3) + 1,
  delay: `${(i % 9) * 0.4}s`,
  depth: 8 + (i % 5) * 9,
}));

function Starfield() {
  return (
    <div className="absolute inset-0 opacity-0 transition-opacity duration-1000 dark:opacity-100" aria-hidden="true">
      {STARS.map((s, i) => (
        <div
          key={i}
          className="parallax-layer absolute"
          style={{ left: s.left, top: s.top, '--depth-x': `${s.depth}px`, '--depth-y': `${s.depth * 0.6}px` }}
        >
          <div
            className="animate-twinkle rounded-full bg-white"
            style={{ width: s.size, height: s.size, animationDelay: s.delay, boxShadow: '0 0 6px rgba(255,255,255,0.8)' }}
          />
        </div>
      ))}
    </div>
  );
}

export default function ParallaxBackground() {
  return (
    <div className="pointer-events-none absolute inset-0 overflow-hidden" aria-hidden="true">
      {/* 基底渐变：浅色奶油 / 深色宇宙 */}
      <div className="absolute inset-0 bg-[radial-gradient(120%_120%_at_20%_0%,#fafaf6_0%,#f1f2ea_45%,#e8ecdf_100%)] transition-colors duration-700 dark:bg-[radial-gradient(120%_120%_at_20%_0%,#0a0f22_0%,#070b18_45%,#04060d_100%)]" />

      {/* 星野（暗色） */}
      <Starfield />

      {/* 模糊玻璃光斑（视差主体） */}
      {ORBS.map((o, i) => (
        <div
          key={i}
          className="parallax-layer absolute"
          style={{ left: o.left, top: o.top, '--depth-x': `${o.depth}px`, '--depth-y': `${o.depth}px` }}
        >
          <div
            className={`${o.cls} ${o.blur} animate-pulse-soft rounded-full`}
            style={{ width: o.size, height: o.size, animationDelay: `${i * 0.9}s` }}
          />
        </div>
      ))}

      {/* 像素行星（中二浓度核心） */}
      <div className="parallax-layer absolute" style={{ right: '9%', top: '14%', '--depth-x': '34px', '--depth-y': '26px' }}>
        <div className="animate-float-slow opacity-80 drop-shadow-[0_18px_36px_rgba(201,138,61,0.35)] dark:opacity-95">
          <PixelPlanet size={118} cells={26} palette="gas" seed={7} ring speed={0.85} />
        </div>
      </div>
      <div className="parallax-layer absolute" style={{ left: '7%', top: '60%', '--depth-x': '48px', '--depth-y': '36px' }}>
        <div className="animate-float-slower opacity-70 drop-shadow-[0_14px_30px_rgba(91,180,214,0.3)] dark:opacity-85" style={{ animationDelay: '1.2s' }}>
          <PixelPlanet size={74} cells={22} palette="ice" seed={21} speed={1.2} />
        </div>
      </div>
      <div className="parallax-layer absolute hidden md:block" style={{ right: '16%', bottom: '10%', '--depth-x': '60px', '--depth-y': '44px' }}>
        <div className="animate-float-slow opacity-60 dark:opacity-80" style={{ animationDelay: '2.4s' }}>
          <PixelPlanet size={52} cells={18} palette="ember" seed={42} speed={1.5} />
        </div>
      </div>

      {/* 漂浮音符 */}
      <MusicNotes />

      {/* 细网格，增加空间纵深（暗色更可见） */}
      <div
        className="absolute inset-0 opacity-[0.05] dark:opacity-[0.08]"
        style={{
          backgroundImage:
            'linear-gradient(rgba(120,130,110,0.5) 1px, transparent 1px), linear-gradient(90deg, rgba(120,130,110,0.5) 1px, transparent 1px)',
          backgroundSize: '56px 56px',
          maskImage: 'radial-gradient(75% 75% at 50% 50%, black, transparent)',
          WebkitMaskImage: 'radial-gradient(75% 75% at 50% 50%, black, transparent)',
        }}
      />

      {/* 暗色下的金色轨道弧光，呼应 Golden Orbit */}
      <div className="absolute inset-0 opacity-0 transition-opacity duration-1000 dark:opacity-100">
        <div className="parallax-layer absolute left-1/2 top-1/2" style={{ '--depth-x': '14px', '--depth-y': '10px' }}>
          <div className="h-[130vmin] w-[130vmin] -translate-x-1/2 -translate-y-1/2 animate-spin-slow rounded-full border border-orbit-400/[0.08]" />
        </div>
        <div className="parallax-layer absolute left-1/2 top-1/2" style={{ '--depth-x': '20px', '--depth-y': '14px' }}>
          <div
            className="h-[95vmin] w-[95vmin] -translate-x-1/2 -translate-y-1/2 animate-spin-slow rounded-full border border-dashed border-orbit-400/[0.12]"
            style={{ animationDirection: 'reverse', animationDuration: '38s' }}
          />
        </div>
      </div>

      {/* 边缘暗角 */}
      <div className="absolute inset-0 bg-[radial-gradient(90%_90%_at_50%_50%,transparent_58%,rgba(20,24,20,0.10)_100%)] dark:bg-[radial-gradient(90%_90%_at_50%_50%,transparent_52%,rgba(0,0,0,0.5)_100%)]" />
    </div>
  );
}
