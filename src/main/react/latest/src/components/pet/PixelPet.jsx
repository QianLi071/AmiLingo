import {useEffect, useRef} from 'react';

/**
 * 像素风宠物（Canvas 程序化绘制，12fps 步进动画）。
 * 参考 treehole 右侧宠物挂件的形象（圆身猫 + 尾摆 + 待机浮动），并追加细节：
 *   - 进化阶段：EGG（带裂纹的蛋，裂纹随经验进度生长）→ BABY → ADULT（围巾铃铛）→ LEGEND（金冠 + 星辉）
 *   - 心情：HAPPY / NEUTRAL / SAD 的眼睛与嘴型差分，眨眼、尾巴摇摆、腮红、胡须
 *   - boost 状态（获得经验后短暂雀跃）：连续小跳 + 四角星闪光
 */

const CELL = 9;
const COLS = 30;
const ROWS = 26;

const C = {
  outline: '#3a2718',
  fur: '#f6a95c',
  furShade: '#e08a3c',
  cream: '#fff5e8',
  innerEar: '#ff9eae',
  nose: '#e86a7a',
  eye: '#26221f',
  shine: '#ffffff',
  blush: 'rgba(240,120,90,0.5)',
  scarf: '#0b6e4f',
  scarfDark: '#074a36',
  gold: '#f7c566',
  goldDark: '#d99a2b',
  egg: '#fdf3e3',
  eggShade: '#edd9b8',
  spot: '#e8b45f',
  crack: '#8a6a45',
  tear: '#7cc7f0',
};

function makeCtx(canvas) {
  const ctx = canvas.getContext('2d');
  ctx.imageSmoothingEnabled = false;
  return ctx;
}

function px(ctx, x, y, w, h, color) {
  ctx.fillStyle = color;
  ctx.fillRect(Math.round(x * CELL), Math.round(y * CELL), Math.round(w * CELL), Math.round(h * CELL));
}

/** 像素椭圆（可选描边：先画大一圈的轮廓色） */
function blob(ctx, cx, cy, rx, ry, color, outlineColor) {
  const pass = outlineColor
    ? [[rx + 0.9, ry + 0.9, outlineColor], [rx, ry, color]]
    : [[rx, ry, color]];
  for (const [rrx, rry, col] of pass) {
    for (let y = Math.floor(cy - rry); y <= cy + rry; y += 1) {
      for (let x = Math.floor(cx - rrx); x <= cx + rrx; x += 1) {
        const dx = (x + 0.5 - cx) / rrx;
        const dy = (y + 0.5 - cy) / rry;
        if (dx * dx + dy * dy <= 1) px(ctx, x, y, 1, 1, col);
      }
    }
  }
}

/** 像素三角（尖朝上），cx 底边中心 */
function triangleUp(ctx, cx, baseY, halfW, height, color, outlineColor) {
  if (outlineColor) triangleUp(ctx, cx, baseY, halfW + 1, height + 1, outlineColor);
  for (let i = 0; i < height; i += 1) {
    const w = Math.max(1, Math.round(halfW * 2 * (1 - i / height)));
    px(ctx, cx - w / 2, baseY - i, w, 1, color);
  }
}

/* ---------- 部件 ---------- */

function drawEars(ctx) {
  // 左耳
  triangleUp(ctx, 10.5, 6, 2.2, 4, C.fur, C.outline);
  triangleUp(ctx, 10.5, 6, 0.9, 2, C.innerEar);
  // 右耳
  triangleUp(ctx, 19.5, 6, 2.2, 4, C.fur, C.outline);
  triangleUp(ctx, 19.5, 6, 0.9, 2, C.innerEar);
}

function drawTail(ctx, t) {
  const wag = Math.sin(t * 0.45) * 1.4;
  const pts = [
    [21.5, 19], [22.8, 18], [23.8, 16.6], [24.4, 15], [24.6 + wag * 0.4, 13.4], [24.2 + wag, 12],
  ];
  for (let i = 0; i < pts.length - 1; i += 1) {
    const [x1, y1] = pts[i];
    const [x2, y2] = pts[i + 1];
    const steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)) * 2;
    for (let s = 0; s <= steps; s += 1) {
      const x = x1 + ((x2 - x1) * s) / steps;
      const y = y1 + ((y2 - y1) * s) / steps;
      blob(ctx, x, y, 1.1, 1.1, i >= pts.length - 2 ? C.cream : C.fur, C.outline);
    }
  }
}

function drawEyes(ctx, mood, blink) {
  const LX = 11.5;
  const RX = 18.5;
  const Y = 9.5;
  if (blink) {
    px(ctx, LX - 1, Y, 2, 0.45, C.outline);
    px(ctx, RX - 1, Y, 2, 0.45, C.outline);
    return;
  }
  if (mood === 'HAPPY') {
    // 眯眯眼 ⌒ ⌒
    px(ctx, LX - 1, Y, 0.7, 0.7, C.eye);
    px(ctx, LX + 0.3, Y, 0.7, 0.7, C.eye);
    px(ctx, LX - 0.35, Y + 0.55, 1.7, 0.45, C.eye);
    px(ctx, RX - 1, Y, 0.7, 0.7, C.eye);
    px(ctx, RX + 0.3, Y, 0.7, 0.7, C.eye);
    px(ctx, RX - 0.35, Y + 0.55, 1.7, 0.45, C.eye);
    return;
  }
  // NEUTRAL / SAD：方瞳 + 高光
  blob(ctx, LX, Y + 0.4, 0.95, 1.05, C.eye);
  blob(ctx, RX, Y + 0.4, 0.95, 1.05, C.eye);
  px(ctx, LX - 0.35, Y - 0.1, 0.45, 0.45, C.shine);
  px(ctx, RX - 0.35, Y - 0.1, 0.45, 0.45, C.shine);
  if (mood === 'SAD') {
    // 耷拉眉 + 泪滴
    px(ctx, LX - 1.1, Y - 1.5, 1.9, 0.42, C.outline);
    px(ctx, RX - 0.8, Y - 1.5, 1.9, 0.42, C.outline);
    px(ctx, LX - 1.6, Y + 1.7, 0.55, 0.9, C.tear);
  }
}

function drawMouth(ctx, mood, boost) {
  if (mood === 'HAPPY' || boost) {
    // 开口笑 + 小舌头
    px(ctx, 14, 12.6, 2, 0.5, C.outline);
    px(ctx, 14.4, 13.1, 1.2, 0.6, C.nose);
    return;
  }
  if (mood === 'SAD') {
    px(ctx, 14.2, 13.1, 1.6, 0.42, C.outline);
    px(ctx, 13.8, 12.7, 0.5, 0.42, C.outline);
    px(ctx, 15.7, 12.7, 0.5, 0.42, C.outline);
    return;
  }
  // NEUTRAL：猫猫 ω 嘴
  px(ctx, 14.5, 12.7, 0.45, 0.45, C.outline);
  px(ctx, 13.9, 13, 0.6, 0.4, C.outline);
  px(ctx, 15.5, 13, 0.6, 0.4, C.outline);
}

function drawWhiskers(ctx) {
  px(ctx, 7.2, 10.6, 2.4, 0.32, 'rgba(58,39,24,0.65)');
  px(ctx, 7.4, 11.8, 2.2, 0.32, 'rgba(58,39,24,0.5)');
  px(ctx, 20.4, 10.6, 2.4, 0.32, 'rgba(58,39,24,0.65)');
  px(ctx, 20.4, 11.8, 2.2, 0.32, 'rgba(58,39,24,0.5)');
}

function drawScarf(ctx) {
  // 围巾：颈带 + 飘尾 + 铃铛
  px(ctx, 9.4, 13.9, 11.2, 1.5, C.scarf);
  px(ctx, 9.4, 13.9, 11.2, 0.5, C.scarfDark);
  px(ctx, 17.6, 15.4, 2, 2.6, C.scarf);
  px(ctx, 17.6, 17.6, 2, 0.5, C.scarfDark);
  blob(ctx, 15, 15.1, 0.85, 0.85, C.gold, C.goldDark);
  px(ctx, 14.7, 14.75, 0.6, 0.3, C.cream);
}

function drawCrown(ctx, t) {
  const y = 2.1 + Math.sin(t * 0.3) * 0.25;
  px(ctx, 12.4, y + 1.4, 5.2, 1.1, C.gold);
  px(ctx, 12.4, y + 2.2, 5.2, 0.35, C.goldDark);
  for (let i = 0; i < 3; i += 1) {
    const pxX = 12.7 + i * 2.1;
    triangleUp(ctx, pxX + 0.5, y + 1.4, 0.75, 1.6, C.gold);
    px(ctx, pxX + 0.2, y - 0.3, 0.65, 0.65, i === 1 ? '#e86a7a' : '#7cc7f0');
  }
}

const SPARKS = [
  [6.5, 7], [23.5, 6.5], [5.5, 15], [24.5, 16.5], [8, 3.5], [22, 3], [15, 0.8],
];

function drawSparkles(ctx, t, color) {
  for (let i = 0; i < SPARKS.length; i += 1) {
    const [x, y] = SPARKS[i];
    const phase = (t * 0.35 + i * 2.1) % 6;
    if (phase > 2.4) continue;
    const s = phase < 1.2 ? 1 : 0.55;
    px(ctx, x - s / 2, y, s, 0.3, color);
    px(ctx, x, y - s / 2, 0.3, s, color);
  }
}

/* ---------- 主体 ---------- */

function drawCat(ctx, t, mood, stage, boost) {
  const bob = Math.round(Math.sin(t * 0.28) * 0.5);
  const blink = t % 46 < 3 && !boost;
  const jump = boost ? Math.abs(Math.sin(t * 0.9)) * 1.6 : 0;
  const dy = bob - jump;
  const scale = stage === 'BABY' ? 0.78 : 1;

  ctx.save();
  ctx.translate(COLS * CELL * 0.0, 0);
  // 以脚底中心为缩放原点
  ctx.translate(15 * CELL, 23.4 * CELL);
  ctx.scale(scale, scale);
  ctx.translate(-15 * CELL, (-23.4 + dy) * CELL);

  // 地面软影
  ctx.save();
  ctx.translate(15 * CELL, (24.6 - dy) * CELL);
  ctx.scale(1, 1);
  ctx.restore();

  drawTail(ctx, t);
  // 身体
  blob(ctx, 15, 18.6, 6.2, 4.9, C.fur, C.outline);
  blob(ctx, 15, 19.9, 3.4, 3, C.cream);
  // 小爪
  blob(ctx, 11.8, 22.7, 1.6, 1.15, C.cream, C.outline);
  blob(ctx, 18.2, 22.7, 1.6, 1.15, C.cream, C.outline);
  // 头
  blob(ctx, 15, 9.6, 6.6, 5.4, C.fur, C.outline);
  drawEars(ctx);
  // 面部
  blob(ctx, 9.6, 11.9, 1.05, 0.7, C.blush);
  blob(ctx, 20.4, 11.9, 1.05, 0.7, C.blush);
  drawEyes(ctx, mood, blink);
  px(ctx, 14.5, 11.7, 1, 0.85, C.nose, C.outline);
  px(ctx, 14.7, 11.85, 0.6, 0.45, C.nose);
  drawMouth(ctx, mood, boost);
  drawWhiskers(ctx);

  if (stage === 'ADULT' || stage === 'LEGEND') drawScarf(ctx);
  if (stage === 'LEGEND') {
    drawCrown(ctx, t);
    drawSparkles(ctx, t, C.gold);
  }
  if (boost) drawSparkles(ctx, t + 3, '#a78bfa');
  ctx.restore();

  // 影子（不随跳跃移动）
  ctx.save();
  ctx.globalAlpha = 0.16 - jump * 0.05;
  blob(ctx, 15, 24.9, 7 - jump, 1.15, '#1c1410');
  ctx.restore();
}

function drawEgg(ctx, t, progress, boost) {
  const wobble = Math.round(Math.sin(t * 0.5) * (boost ? 1.4 : 0.5));
  const cx = 15 + wobble * 0.4;

  ctx.save();
  ctx.translate(wobble * CELL * 0.4, 0);
  // 蛋身：上窄下宽
  blob(ctx, cx, 17.6, 6, 6.9, C.egg, C.outline);
  blob(ctx, cx, 15.2, 4.6, 3.4, C.egg);
  // 斑点
  blob(ctx, cx - 2.6, 15.4, 1.05, 0.85, C.spot);
  blob(ctx, cx + 2.4, 18.9, 0.85, 1.05, C.spot);
  blob(ctx, cx - 0.4, 20.9, 0.75, 0.65, C.spot);
  blob(ctx, cx + 0.8, 14.1, 0.6, 0.55, C.eggShade);
  // 裂纹：随经验进度延伸的锯齿
  const crackLen = Math.min(9, 2 + Math.floor(progress * 8));
  const crackY = 12.6;
  for (let i = 0; i < crackLen; i += 1) {
    const yOff = i % 2 === 0 ? 0 : 0.7;
    px(ctx, cx - crackLen / 2 + i, crackY + yOff, 1, 0.7, C.crack);
  }
  if (boost) drawSparkles(ctx, t, '#a78bfa');
  ctx.restore();

  ctx.save();
  ctx.globalAlpha = 0.16;
  blob(ctx, 15, 24.9, 6.4, 1.1, '#1c1410');
  ctx.restore();
}

function drawFrame(ctx, { stage, mood, t, boost, progress }) {
  ctx.clearRect(0, 0, COLS * CELL, ROWS * CELL);
  if (stage === 'EGG') {
    drawEgg(ctx, t, progress, boost);
  } else {
    drawCat(ctx, t, mood, stage, boost);
  }
}

export default function PixelPet({
  stage = 'EGG',
  mood = 'HAPPY',
  progress = 0,
  boost = false,
  size = 280,
  className = '',
}) {
  const canvasRef = useRef(null);
  const stateRef = useRef({ stage, mood, progress, boost });
  stateRef.current = { stage, mood, progress, boost };

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas || typeof canvas.getContext !== 'function') return undefined;
    const ctx = makeCtx(canvas);
    let rafId = 0;
    let last = 0;
    let t = 0;
    const frameInterval = 1000 / 12;

    const loop = (now) => {
      if (now - last >= frameInterval) {
        t += 1;
        drawFrame(ctx, { ...stateRef.current, t });
        last = now;
      }
      rafId = window.requestAnimationFrame(loop);
    };
    rafId = window.requestAnimationFrame(loop);
    return () => window.cancelAnimationFrame(rafId);
  }, []);

  return (
    <canvas
      ref={canvasRef}
      width={COLS * CELL}
      height={ROWS * CELL}
      className={`pixelated ${className}`}
      style={{ width: size, height: (size * ROWS) / COLS }}
      role="img"
      aria-label={`Pet companion, stage ${stage}, mood ${mood}`}
    />
  );
}
