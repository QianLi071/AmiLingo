/* Dynamic parallax background: light spots that follow the mouse + soft gradients. Warm, energetic style. */
import { useEffect, useRef } from "react";

export default function ParallaxBackground() {
  const ref = useRef(null);

  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    let raf = 0;
    const onMove = (e) => {
      const x = e.clientX / window.innerWidth - 0.5;
      const y = e.clientY / window.innerHeight - 0.5;
      cancelAnimationFrame(raf);
      raf = requestAnimationFrame(() => {
        el.style.setProperty("--mx", x.toFixed(3));
        el.style.setProperty("--my", y.toFixed(3));
      });
    };
    window.addEventListener("mousemove", onMove);
    return () => {
      window.removeEventListener("mousemove", onMove);
      cancelAnimationFrame(raf);
    };
  }, []);

  return (
    <div ref={ref} className="pointer-events-none fixed inset-0 -z-10 overflow-hidden" aria-hidden="true">
      {/* Base gradient */}
      <div className="absolute inset-0 bg-gradient-to-br from-[#fff3e0] via-[#fff6ec] to-[#ffe3dc]" />

      {/* Parallax light spots */}
      <div
        className="animate-float absolute -left-32 -top-32 h-[42rem] w-[42rem] rounded-full opacity-45 blur-3xl"
        style={{
          background: "radial-gradient(circle, #ffb55a 0%, transparent 65%)",
          transform: "translate(calc(var(--mx, 0) * -40px), calc(var(--my, 0) * -40px))"
        }}
      />
      <div
        className="animate-float2 absolute -right-24 top-1/3 h-[36rem] w-[36rem] rounded-full opacity-40 blur-3xl"
        style={{
          background: "radial-gradient(circle, #ff8fab 0%, transparent 65%)",
          transform: "translate(calc(var(--mx, 0) * 30px), calc(var(--my, 0) * 30px))"
        }}
      />
      <div
        className="animate-float absolute bottom-[-12rem] left-1/4 h-[34rem] w-[34rem] rounded-full opacity-35 blur-3xl"
        style={{
          background: "radial-gradient(circle, #ff6b5e 0%, transparent 65%)",
          transform: "translate(calc(var(--mx, 0) * -20px), calc(var(--my, 0) * -20px))",
          animationDelay: "-6s"
        }}
      />

      {/* Fine-grained noise for added texture */}
      <div
        className="absolute inset-0 opacity-[0.04] mix-blend-multiply"
        style={{
          backgroundImage:
            "url(\"data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='120' height='120'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='2'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23n)'/%3E%3C/svg%3E\")"
        }}
      />
    </div>
  );
}
