import { useEffect, useMemo, useRef, useState } from "react";
import { contestApi } from "../api";
import { tourSteps } from "../utils/tourSteps";

const HOLE_PADDING = 8;
const CARD_WIDTH = 380;

function clamp(value, min, max) {
  return Math.min(Math.max(value, min), max);
}

export default function OnboardingTour({ open, role, route, navigate, onClose, onFinish }) {
  const steps = useMemo(() => tourSteps(role), [role]);
  const [index, setIndex] = useState(0);
  const [rect, setRect] = useState(null);
  const [cardHeight, setCardHeight] = useState(260);
  const [viewport, setViewport] = useState(() => ({
    width: typeof window === "undefined" ? 1024 : window.innerWidth,
    height: typeof window === "undefined" ? 768 : window.innerHeight,
  }));
  const cardRef = useRef(null);
  const nextRef = useRef(null);
  const [sampleContestId, setSampleContestId] = useState(null);

  const step = steps[Math.min(index, steps.length - 1)];
  const needsContest = steps.some((item) => item.route === "competition");
  const wrongRoute = Boolean(step.route && (
    step.route === "competition" ? route !== "competition" : route !== step.route
  ));

  // 报错/提交等步骤需要打开一场具体比赛，这里取一场开放中的个人赛作为示例。
  useEffect(() => {
    if (!open || !needsContest || sampleContestId) return undefined;
    let cancelled = false;
    contestApi.searchCompetitions({ status: "OPEN", sort: "deadline", page: 0, size: 5 })
      .then((result) => {
        const items = result?.items || [];
        const sample = items.find((item) =>
          item.registrationMode !== "TEAM"
          && !item.full
          && !item.registeredByMe
          && !item.waitlistedByMe
          && item.myRegistrationStatus !== "PENDING"
        ) || items.find((item) => item.registrationMode !== "TEAM");
        if (!cancelled && sample) setSampleContestId(sample.id);
      })
      .catch(() => {
        // 取不到示例比赛时，引导仍可在比赛列表页继续。
      });
    return () => {
      cancelled = true;
    };
  }, [open, needsContest, sampleContestId]);

  // 引导走到某个页面步骤时，自动切换到对应页面。
  useEffect(() => {
    if (!open || !step.route) return;
    if (step.route === "competition") {
      if (!sampleContestId || route === "competition") return;
      navigate("competition", { id: sampleContestId });
      return;
    }
    if (route !== step.route) navigate(step.route);
  }, [open, step, route, navigate, sampleContestId]);

  useEffect(() => {
    if (!open) return;
    setIndex(0);
    setRect(null);
    setSampleContestId(null);
  }, [open, role]);

  useEffect(() => {
    const onResize = () => setViewport({ width: window.innerWidth, height: window.innerHeight });
    window.addEventListener("resize", onResize);
    return () => window.removeEventListener("resize", onResize);
  }, []);

  useEffect(() => {
    if (!open || !step.target || wrongRoute) {
      setRect(null);
      return undefined;
    }
    let cancelled = false;
    let timer;
    let attempts = 0;
    let lastKey = "";
    let lastScroll = 0;
    const deadline = Date.now() + 10_000;

    const measure = () => {
      if (cancelled) return;
      const element = document.querySelector(step.target);
      if (!element) {
        attempts += 1;
        if (attempts < 30) {
          timer = window.setTimeout(measure, 100);
        } else {
          setRect(null);
        }
        return;
      }
      const box = element.getBoundingClientRect();
      const key = `${Math.round(box.top)}:${Math.round(box.left)}:${Math.round(box.width)}:${Math.round(box.height)}`;
      if (key !== lastKey) {
        lastKey = key;
        setRect({ top: box.top, left: box.left, width: box.width, height: box.height });
      }
      if (box.bottom < 0 || box.top > window.innerHeight) {
        if (Date.now() - lastScroll > 800) {
          lastScroll = Date.now();
          element.scrollIntoView({ block: "center", behavior: "smooth" });
        }
      }
      // 页面数据加载会改变布局（例如热门轮播插入后工具栏下移），
      // 持续跟踪一段时间，避免高亮停留在旧位置。
      if (Date.now() < deadline) {
        timer = window.setTimeout(measure, 250);
      }
    };

    measure();
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [open, step, wrongRoute, route]);

  useEffect(() => {
    if (!open || !step.target || wrongRoute) return undefined;
    const update = () => {
      const element = document.querySelector(step.target);
      if (!element) return;
      const box = element.getBoundingClientRect();
      setRect({ top: box.top, left: box.left, width: box.width, height: box.height });
    };
    window.addEventListener("resize", update);
    window.addEventListener("scroll", update, true);
    return () => {
      window.removeEventListener("resize", update);
      window.removeEventListener("scroll", update, true);
    };
  }, [open, step, wrongRoute]);

  useEffect(() => {
    if (!open) return undefined;
    const previous = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = previous;
    };
  }, [open]);

  useEffect(() => {
    if (!open) return undefined;
    const onKey = (event) => {
      if (event.key === "Escape") {
        event.preventDefault();
        onClose();
        return;
      }
      if (event.key === "ArrowRight") {
        event.preventDefault();
        if (index >= steps.length - 1) {
          onFinish();
        } else {
          setIndex(index + 1);
        }
        return;
      }
      if (event.key === "ArrowLeft") {
        event.preventDefault();
        setIndex((current) => Math.max(0, current - 1));
        return;
      }
      if (event.key !== "Tab") return;
      const nodes = cardRef.current?.querySelectorAll("button, [href]");
      if (!nodes || nodes.length === 0) return;
      const focusable = Array.from(nodes).filter((node) => !node.disabled);
      if (focusable.length === 0) return;
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, index, steps.length, onClose, onFinish]);

  useEffect(() => {
    if (!open) return undefined;
    const node = cardRef.current;
    if (!node) return undefined;
    const update = () => setCardHeight(node.offsetHeight || 260);
    update();
    if (typeof ResizeObserver === "undefined") return undefined;
    const observer = new ResizeObserver(update);
    observer.observe(node);
    return () => observer.disconnect();
  }, [open, index]);

  useEffect(() => {
    if (open) nextRef.current?.focus();
  }, [open, index]);

  if (!open) return null;

  const cardWidth = Math.min(CARD_WIDTH, viewport.width - 32);
  let cardLeft = (viewport.width - cardWidth) / 2;
  let cardTop = Math.max(16, viewport.height / 2 - cardHeight / 2);

  if (rect && !wrongRoute) {
    cardLeft = clamp(rect.left + rect.width / 2 - cardWidth / 2, 16, viewport.width - cardWidth - 16);
    const below = rect.top + rect.height + 16;
    const above = rect.top - cardHeight - 16;
    cardTop = below + cardHeight <= viewport.height - 16 ? below : Math.max(16, above);
  }

  const hole = rect && !wrongRoute ? {
    x: Math.max(0, rect.left - HOLE_PADDING),
    y: Math.max(0, rect.top - HOLE_PADDING),
    width: rect.width + HOLE_PADDING * 2,
    height: rect.height + HOLE_PADDING * 2,
  } : null;

  return (
    <div className="tour-layer">
      <svg
        className="tour-mask"
        width={viewport.width}
        height={viewport.height}
        aria-hidden="true"
        focusable="false"
      >
        <defs>
          <mask id="tour-spotlight-mask" maskUnits="userSpaceOnUse">
            <rect x="0" y="0" width={viewport.width} height={viewport.height} fill="white" />
            {hole && (
              <rect
                x={hole.x}
                y={hole.y}
                width={hole.width}
                height={hole.height}
                rx="14"
                fill="black"
              />
            )}
          </mask>
        </defs>
        <rect
          x="0"
          y="0"
          width={viewport.width}
          height={viewport.height}
          fill="rgba(5, 12, 9, 0.68)"
          mask="url(#tour-spotlight-mask)"
        />
      </svg>

      {hole && (
        <span
          className="tour-spotlight"
          style={{
            left: `${hole.x}px`,
            top: `${hole.y}px`,
            width: `${hole.width}px`,
            height: `${hole.height}px`,
          }}
          aria-hidden="true"
        />
      )}

      <section
        ref={cardRef}
        className="tour-card"
        style={{ left: `${cardLeft}px`, top: `${cardTop}px`, width: `${cardWidth}px` }}
        role="dialog"
        aria-modal="true"
        aria-labelledby="tour-title"
        aria-describedby="tour-body"
      >
        <div className="tour-top">
          <span>Beginner guide</span>
          <span>{index + 1} / {steps.length}</span>
        </div>
        <div aria-live="polite">
          <h2 id="tour-title">{step.title}</h2>
          <p id="tour-body">{step.body}</p>
        </div>

        <div className="tour-actions">
          <button type="button" className="tour-skip" onClick={onClose}>Skip</button>
          <div>
            {index > 0 && (
              <button
                type="button"
                className="button ghost small"
                onClick={() => setIndex((current) => Math.max(0, current - 1))}
              >
                Back
              </button>
            )}
            <button
              ref={nextRef}
              type="button"
              className="button small"
              onClick={() => {
                if (index >= steps.length - 1) {
                  onFinish();
                } else {
                  setIndex((current) => current + 1);
                }
              }}
            >
              {index >= steps.length - 1 ? "Finish" : "Next"}
            </button>
          </div>
        </div>

        <div className="tour-dots" aria-hidden="true">
          {steps.map((item, dotIndex) => (
            <span key={item.id} className={dotIndex === index ? "on" : ""} />
          ))}
        </div>
      </section>
    </div>
  );
}