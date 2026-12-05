import {useEffect, useRef} from 'react';

/**
 * 鼠标视差引擎：监听全局鼠标位置，rAF 插值平滑后，
 * 把归一化坐标（-1 ~ 1）写入容器元素的 CSS 变量 --px / --py。
 * 各视差层通过 calc(var(--px) * depth) 消费，零重渲染。
 */
export default function useRafMouse() {
  const containerRef = useRef(null);

  useEffect(() => {
    const el = containerRef.current;
    if (!el) return undefined;

    const target = { x: 0, y: 0 };
    const current = { x: 0, y: 0 };
    let rafId = 0;

    const onMove = (e) => {
      target.x = (e.clientX / window.innerWidth) * 2 - 1;
      target.y = (e.clientY / window.innerHeight) * 2 - 1;
    };

    const tick = () => {
      // 缓动逼近目标，形成玻璃般的迟滞感
      current.x += (target.x - current.x) * 0.055;
      current.y += (target.y - current.y) * 0.055;
      el.style.setProperty('--px', current.x.toFixed(4));
      el.style.setProperty('--py', current.y.toFixed(4));
      rafId = window.requestAnimationFrame(tick);
    };

    window.addEventListener('mousemove', onMove, { passive: true });
    rafId = window.requestAnimationFrame(tick);
    return () => {
      window.removeEventListener('mousemove', onMove);
      window.cancelAnimationFrame(rafId);
    };
  }, []);

  return containerRef;
}
