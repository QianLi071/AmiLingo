import {useEffect, useRef, useState} from 'react';

/**
 * +10 经验庆祝动画：
 *  - Canvas 粒子：绿色/紫色渐变（点缀金色）环绕宠物盘旋上升，带纵深（z 影响大小与透明度）；
 *  - DOM 浮动文案 "+10 Experience" 上升淡出。
 * 播完自动调用 onDone。
 */

const PARTICLE_COLORS = [
  // 绿色渐变
  ['#34d399', '#10b981', '#059669', '#0b6e4f'],
  // 紫色渐变
  ['#c4b5fd', '#a78bfa', '#8b5cf6', '#6d28d9'],
  // 金色点缀
  ['#f7c566', '#eeb14e'],
];
const FLAT_COLORS = PARTICLE_COLORS.flat();

const DURATION = 2400; // ms
const COUNT = 52;

export default function XpBurst({ amount = 10, onDone }) {
  const canvasRef = useRef(null);
  const [textGone, setTextGone] = useState(false);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas || typeof canvas.getContext !== 'function') return undefined;
    const ctx = canvas.getContext('2d');
    const W = canvas.width;
    const H = canvas.height;
    const cx = W / 2;
    const cy = H * 0.58; // 宠物中心附近

    const particles = Array.from({ length: COUNT }, (_, i) => {
      const family = i % 7 === 0 ? 2 : i % 2; // 少量金色，其余绿/紫交替
      return {
        angle: Math.random() * Math.PI * 2,
        radius: 26 + Math.random() * 74,
        angularSpeed: (0.9 + Math.random() * 1.6) * (Math.random() < 0.5 ? 1 : -1),
        riseSpeed: 34 + Math.random() * 52, // px/s
        y0: cy + 30 + Math.random() * 50,
        z: 0.55 + Math.random() * 0.85, // 纵深：越大越近
        size: 1.8 + Math.random() * 2.6,
        color: FLAT_COLORS[Math.floor(Math.random() * (family === 2 ? FLAT_COLORS.length : 8))],
        delay: Math.random() * 0.45,
        wobble: Math.random() * Math.PI * 2,
      };
    });

    let rafId = 0;
    let start = 0;

    const frame = (now) => {
      if (!start) start = now;
      const elapsed = (now - start) / 1000;
      ctx.clearRect(0, 0, W, H);

      let alive = 0;
      for (const p of particles) {
        const t = elapsed - p.delay;
        if (t < 0) continue;
        const life = 1.7 + p.z * 0.5; // 单粒子寿命
        if (t > life) continue;
        alive += 1;
        const k = t / life; // 0..1
        const angle = p.angle + p.angularSpeed * t;
        const radius = p.radius * (1 - k * 0.45);
        const x = cx + Math.cos(angle) * radius * p.z + Math.sin(p.wobble + t * 3) * 4;
        const y = p.y0 - p.riseSpeed * t * (0.8 + p.z * 0.5);
        const scale = p.z * (1 - k * 0.55);
        const alpha = k < 0.15 ? k / 0.15 : 1 - (k - 0.15) / 0.85;

        ctx.save();
        ctx.globalAlpha = Math.max(0, alpha) * 0.95;
        ctx.shadowColor = p.color;
        ctx.shadowBlur = 7 * p.z;
        ctx.fillStyle = p.color;
        const s = p.size * scale;
        // 菱形像素粒子，契合像素美学
        ctx.beginPath();
        ctx.moveTo(x, y - s);
        ctx.lineTo(x + s, y);
        ctx.lineTo(x, y + s);
        ctx.lineTo(x - s, y);
        ctx.closePath();
        ctx.fill();
        ctx.restore();
      }

      if (alive > 0 || elapsed < DURATION / 1000) {
        rafId = window.requestAnimationFrame(frame);
      } else {
        ctx.clearRect(0, 0, W, H);
      }
    };
    rafId = window.requestAnimationFrame(frame);

    const timer = window.setTimeout(() => {
      setTextGone(true);
      if (onDone) onDone();
    }, DURATION);

    return () => {
      window.cancelAnimationFrame(rafId);
      window.clearTimeout(timer);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <div className="pointer-events-none absolute inset-0 overflow-visible" aria-hidden="true">
      <canvas ref={canvasRef} width={340} height={300} className="absolute inset-0 h-full w-full" />
      {!textGone && (
        <span className="xp-float-text absolute left-1/2 top-[16%] -translate-x-1/2 whitespace-nowrap font-mono text-sm font-black uppercase tracking-[0.2em]">
          +{amount} Experience
        </span>
      )}
    </div>
  );
}
