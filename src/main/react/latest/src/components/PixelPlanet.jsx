import {useEffect, useRef} from 'react';

/**
 * 动态像素行星：Canvas 程序化生成像素风行星，色带随时间横向流动，
 * 模拟行星自转；支持行星环与暗面光影。低帧率（12fps）步进动画，复古味更浓。
 *
 * palettes 预置：gas(鎏金气态) / ember(余烬) / ice(霜蓝) / toxic(荧绿)
 */
const PALETTES = {
  gas: ['#f7e7c3', '#f2d391', '#e8b45f', '#c98a3d', '#9c6230', '#6e3f22'],
  ember: ['#ffd9a0', '#ffab63', '#f1733d', '#c2452d', '#82281f', '#4d1713'],
  ice: ['#e6fbff', '#bfeef7', '#8fd8ec', '#5bb4d6', '#3a86b0', '#265a7d'],
  toxic: ['#eaffd0', '#c9f58a', '#97dc5f', '#63b345', '#3e8334', '#265a26'],
};

function hashNoise(x, y, seed) {
  const n = Math.sin(x * 12.9898 + y * 78.233 + seed * 37.719) * 43758.5453;
  return n - Math.floor(n);
}

function drawPlanet(ctx, cells, palette, t, seed, withRing) {
  const size = ctx.canvas.width;
  const cell = size / cells;
  const c = cells / 2;
  const radius = c - 1;
  const bandCount = palette.length;

  ctx.clearRect(0, 0, size, size);

  // 行星环（后层）
  if (withRing) {
    ctx.save();
    ctx.translate(size / 2, size / 2);
    ctx.rotate(-0.42);
    ctx.scale(1, 0.32);
    ctx.strokeStyle = 'rgba(255,255,255,0.28)';
    ctx.lineWidth = cell * 1.1;
    ctx.beginPath();
    ctx.arc(0, 0, radius * cell * 1.45, Math.PI * 0.95, Math.PI * 2.05);
    ctx.stroke();
    ctx.restore();
  }

  for (let y = 0; y < cells; y += 1) {
    for (let x = 0; x < cells; x += 1) {
      const dx = x - c + 0.5;
      const dy = y - c + 0.5;
      const dist = Math.sqrt(dx * dx + dy * dy);
      if (dist > radius) continue;

      // 自转：采样坐标随时间横向环绕
      const u = (((x + t) % cells) + cells) % cells;
      const swirl =
        Math.sin(u * 0.55 + seed) * 1.6 +
        Math.sin((y - u) * 0.35 + seed * 2.1) * 1.2 +
        (hashNoise(Math.floor(u / 3), Math.floor(y / 3), seed) - 0.5) * 2.4;

      const band = Math.abs(Math.floor(((y + swirl) / cells) * bandCount * 1.6)) % bandCount;
      let color = palette[band];

      // 左上光源 → 右下暗面
      const light = (dx * 0.55 + dy * 0.8) / radius;
      if (light > 0.55) color = palette[Math.min(band + 2, bandCount - 1)];
      else if (light > 0.18) color = palette[Math.min(band + 1, bandCount - 1)];

      // 边缘像素抖动，制造像素风坑坑洼洼的轮廓
      if (dist > radius - 0.8 && hashNoise(x, y, seed + t * 0.13) < 0.35) continue;

      ctx.fillStyle = color;
      ctx.fillRect(Math.floor(x * cell), Math.floor(y * cell), Math.ceil(cell), Math.ceil(cell));
    }
  }

  // 行星环（前层遮罩）
  if (withRing) {
    ctx.save();
    ctx.translate(size / 2, size / 2);
    ctx.rotate(-0.42);
    ctx.scale(1, 0.32);
    ctx.strokeStyle = 'rgba(255,255,255,0.4)';
    ctx.lineWidth = cell * 1.1;
    ctx.beginPath();
    ctx.arc(0, 0, radius * cell * 1.45, -Math.PI * 0.05, Math.PI * 0.95);
    ctx.stroke();
    ctx.restore();
  }
}

export default function PixelPlanet({
  size = 120,
  cells = 26,
  palette = 'gas',
  seed = 7,
  ring = false,
  speed = 0.9,
  className = '',
  style,
}) {
  const canvasRef = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas || typeof canvas.getContext !== 'function') return undefined;
    const ctx = canvas.getContext('2d');
    if (!ctx) return undefined; // jsdom 等无 Canvas 环境
    const colors = PALETTES[palette] || PALETTES.gas;

    let rafId = 0;
    let last = 0;
    let t = 0;
    const frameInterval = 1000 / 12; // 12fps 步进，复古像素感

    const loop = (now) => {
      if (now - last >= frameInterval) {
        t += speed;
        drawPlanet(ctx, cells, colors, t, seed, ring);
        last = now;
      }
      rafId = window.requestAnimationFrame(loop);
    };
    rafId = window.requestAnimationFrame(loop);
    return () => window.cancelAnimationFrame(rafId);
  }, [cells, palette, seed, ring, speed]);

  return (
    <canvas
      ref={canvasRef}
      width={cells * 4}
      height={cells * 4}
      className={`pixelated ${className}`}
      style={{ width: size, height: size, ...style }}
      aria-hidden="true"
    />
  );
}
