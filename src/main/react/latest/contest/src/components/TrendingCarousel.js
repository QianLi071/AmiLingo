import { useEffect, useMemo, useState } from "react";
import { categoryPhoto } from "../utils/categoryArt";
import { formatDate } from "../utils/formatError";

const SLIDE_INTERVAL = 4000;
const MAX_SLIDES = 5;

/** Heat score: registration count dominates, capacity fill rate adds a small bonus. */
function heatScore(item) {
  const count = item.registeredCount || 0;
  const fill = item.capacity ? Math.round((count / item.capacity) * 100) : 0;
  return count * 10 + fill;
}

export default function TrendingCarousel({ items }) {
  const slides = useMemo(() => {
    return [...items]
      .sort((a, b) => {
        const byHeat = heatScore(b) - heatScore(a);
        if (byHeat !== 0) return byHeat;
        return (a.registrationDeadline || "9999").localeCompare(b.registrationDeadline || "9999");
      })
      .slice(0, MAX_SLIDES);
  }, [items]);

  const [index, setIndex] = useState(0);
  const [paused, setPaused] = useState(false);
  const [userPaused, setUserPaused] = useState(false);
  const [reducedMotion, setReducedMotion] = useState(false);

  useEffect(() => {
    const query = window.matchMedia("(prefers-reduced-motion: reduce)");
    setReducedMotion(query.matches);
    const listener = (event) => setReducedMotion(event.matches);
    query.addEventListener("change", listener);
    return () => query.removeEventListener("change", listener);
  }, []);

  useEffect(() => {
    setIndex(0);
  }, [slides.length]);

  useEffect(() => {
    if (paused || userPaused || reducedMotion || slides.length <= 1) return undefined;
    const timer = setInterval(() => {
      setIndex((current) => (current + 1) % slides.length);
    }, SLIDE_INTERVAL);
    return () => clearInterval(timer);
  }, [paused, userPaused, reducedMotion, slides.length]);

  if (slides.length === 0) return null;

  const current = slides[index] || slides[0];

  const move = (next) => {
    setIndex((next + slides.length) % slides.length);
  };

  return (
    <section
      className="trending"
      aria-label="Trending competitions"
      aria-roledescription="carousel"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onFocusCapture={() => setPaused(true)}
      onBlurCapture={() => setPaused(false)}
    >
      <img
        key={current.id}
        className="trending-ambient-photo"
        src={categoryPhoto(current.category)}
        alt=""
        aria-hidden="true"
      />
      <div className="trending-head">
        <div>
          <span className="eyebrow">TRENDING NOW</span>
          <h2>Most popular competitions</h2>
        </div>
        {slides.length > 1 && (
          <div className="trending-controls">
            <button type="button" onClick={() => move(index - 1)} aria-label="Previous competition">←</button>
            {!reducedMotion && (
              <button
                type="button"
                onClick={() => setUserPaused((value) => !value)}
                aria-label={userPaused ? "Play carousel" : "Pause carousel"}
                aria-pressed={userPaused}
              >
                {userPaused ? "▶" : "⏸"}
              </button>
            )}
            <span>{index + 1} / {slides.length}</span>
            <button type="button" onClick={() => move(index + 1)} aria-label="Next competition">→</button>
          </div>
        )}
      </div>

      <div className="trending-viewport">
        <div className="trending-track" style={{ transform: `translateX(-${index * 100}%)` }}>
          {slides.map((item, slideIndex) => {
            const active = slideIndex === index;
            const capacityText = item.capacity == null
              ? `${item.registeredCount} registered`
              : `${item.registeredCount} / ${item.capacity} registered`;
            return (
              <article
                className={`trending-slide${active ? " active" : ""}`}
                key={item.id}
                role="group"
                aria-roledescription="slide"
                aria-label={`${slideIndex + 1} of ${slides.length}`}
                aria-hidden={!active}
              >
                <img className="trending-photo" src={categoryPhoto(item.category)} alt="" aria-hidden="true" />
                <div className="trending-rank">
                  <b>#{slideIndex + 1}</b>
                  <span>HEAT {heatScore(item)}</span>
                </div>
                <div className="trending-main">
                  <span className="tag">{item.category || "General"}</span>
                  <h3>{item.title}</h3>
                  <p>{item.organizer || "—"} · {item.location || "—"}</p>
                  <div className="trending-meta">
                    <span><b>{capacityText}</b></span>
                    <span>Deadline {formatDate(item.registrationDeadline)}</span>
                    <span>Date {formatDate(item.contestDate)}</span>
                  </div>
                  <a
                    className="button ghost small"
                    href={`#/competition?id=${item.id}`}
                    tabIndex={active ? 0 : -1}
                  >
                    View details
                  </a>
                </div>
              </article>
            );
          })}
        </div>
      </div>

      {slides.length > 1 && (
        <div className="trending-dots">
          {slides.map((item, dotIndex) => (
            <button
              key={item.id}
              type="button"
              className={dotIndex === index ? "active" : ""}
              onClick={() => setIndex(dotIndex)}
              aria-label={`Go to slide ${dotIndex + 1}`}
              aria-current={dotIndex === index ? "true" : undefined}
            />
          ))}
        </div>
      )}
    </section>
  );
}