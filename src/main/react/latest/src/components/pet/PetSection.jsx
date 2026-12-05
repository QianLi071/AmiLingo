import {useEffect, useMemo, useState} from 'react';
import PixelPet from './PixelPet';
import XpBurst from './XpBurst';

/**
 * 宠物板块：玻璃舞台中的像素宠物 + 等级经验进度 + 心情气泡。
 * granted=true 时播放 +10 经验粒子上升动画，宠物短暂雀跃。
 */

const STAGE_LABEL = { EGG: 'Egg', BABY: 'Baby', ADULT: 'Adult', LEGEND: 'Legend' };
const MOOD_META = {
  HAPPY: { label: 'Happy', chip: 'bg-emerald-500/12 text-emerald-600 dark:text-emerald-300', quote: 'Meow~ So glad you are back!' },
  NEUTRAL: { label: 'Calm', chip: 'bg-sky-500/12 text-sky-600 dark:text-sky-300', quote: 'Meow… another quiet orbit day.' },
  SAD: { label: 'Missing you', chip: 'bg-indigo-500/12 text-indigo-600 dark:text-indigo-300', quote: 'Meow… stay a little longer?' },
};

export default function PetSection({ pet, granted, onBurstDone }) {
  const [boost, setBoost] = useState(false);

  useEffect(() => {
    if (!granted) return undefined;
    setBoost(true);
    const timer = window.setTimeout(() => setBoost(false), 3600);
    return () => window.clearTimeout(timer);
  }, [granted]);

  const stage = (pet && pet.evolution) || 'EGG';
  const mood = boost ? 'HAPPY' : ((pet && pet.mood) || 'HAPPY');
  const exp = (pet && pet.exp) || 0;
  const expToNext = (pet && pet.expToNext) || 0;
  const level = (pet && pet.level) || 0;
  const name = (pet && pet.name) || 'Ami';

  const progress = useMemo(() => {
    const total = exp + expToNext;
    return total > 0 ? Math.min(1, exp / total) : 0;
  }, [exp, expToNext]);

  const moodMeta = MOOD_META[mood] || MOOD_META.HAPPY;

  return (
    <section aria-label="Companion" className="mt-10">
      <div className="mb-5 flex items-end justify-between px-1">
        <div>
          <p className="font-mono text-[10px] uppercase tracking-[0.3em] text-ink-400/80 dark:text-white/30">Companion</p>
          <h2 className="mt-1 text-xl font-black tracking-tight text-ink-900 dark:text-cream-100">Your Orbit Pet</h2>
        </div>
        <p className="hidden font-mono text-[10px] uppercase tracking-[0.2em] text-ink-400/50 sm:block dark:text-white/25">
          +10 EXP per visit
        </p>
      </div>

      <div className="glass-card relative overflow-hidden p-6 sm:p-8">
        <div className="flex flex-col items-center gap-8 sm:flex-row sm:gap-12">
          {/* 宠物舞台 */}
          <div className="relative shrink-0">
            <div className="relative flex items-end justify-center overflow-hidden rounded-[2rem] border border-white/50 bg-gradient-to-b from-emerald-50/80 via-cream-100/60 to-amber-50/70 px-8 pt-6 dark:border-white/[0.07] dark:from-white/[0.05] dark:via-white/[0.02] dark:to-orbit-500/[0.06]">
              {/* 舞台光斑 */}
              <span className="absolute left-1/2 top-6 h-20 w-40 -translate-x-1/2 rounded-full bg-white/50 blur-2xl dark:bg-orbit-400/10" aria-hidden="true" />
              <PixelPet stage={stage} mood={mood} progress={progress} boost={boost} size={252} />
              {granted && <XpBurst amount={10} onDone={onBurstDone} />}
            </div>
            {/* 心情气泡 */}
            <div className="absolute -right-3 -top-3 max-w-[180px] animate-float-slow rounded-2xl rounded-bl-md border border-white/60 bg-white/85 px-3.5 py-2 text-[11px] font-medium text-ink-700 shadow-lg backdrop-blur-xl dark:border-white/[0.1] dark:bg-space-800/85 dark:text-cream-100/85">
              {boost ? 'Meow!! Power surging through!' : moodMeta.quote}
            </div>
          </div>

          {/* 状态栏 */}
          <div className="w-full min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-2">
              <h3 className="text-2xl font-black tracking-tight text-ink-900 dark:text-cream-100">{name}</h3>
              <span className={`rounded-full px-2.5 py-1 font-mono text-[10px] font-bold uppercase tracking-[0.16em] ${moodMeta.chip}`}>
                {moodMeta.label}
              </span>
              <span className="rounded-full bg-orbit-500/15 px-2.5 py-1 font-mono text-[10px] font-bold uppercase tracking-[0.16em] text-orbit-600 dark:bg-orbit-400/15 dark:text-orbit-300">
                {STAGE_LABEL[stage] || stage}
              </span>
            </div>

            <div className="mt-5">
              <div className="flex items-baseline justify-between">
                <p className="font-mono text-[10px] uppercase tracking-[0.24em] text-ink-400 dark:text-white/35">
                  Level {level}
                </p>
                <p className="font-mono text-[10px] tracking-wider text-ink-400 dark:text-white/35">
                  {exp} EXP{expToNext > 0 ? ` · ${expToNext} to next` : ' · MAX'}
                </p>
              </div>
              <div className="mt-2 h-3 overflow-hidden rounded-full border border-ink-900/[0.06] bg-ink-900/[0.05] dark:border-white/[0.08] dark:bg-white/[0.06]">
                <div
                  className="h-full rounded-full bg-gradient-to-r from-moss-600 via-emerald-400 to-orbit-400 transition-all duration-1000 ease-out dark:from-orbit-500 dark:via-amber-400 dark:to-orbit-300"
                  style={{ width: `${Math.max(4, Math.round(progress * 100))}%` }}
                />
              </div>
            </div>

            <p className="mt-5 text-xs leading-relaxed text-ink-400 dark:text-white/40">
              Your companion grows with every visit and every finished task. Keep the streak alive
              and it might hatch into something legendary.
            </p>
          </div>
        </div>
      </div>
    </section>
  );
}
