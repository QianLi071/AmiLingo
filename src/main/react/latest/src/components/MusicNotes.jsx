/**
 * Kimi 风格漂浮音符群：柔和的八分音符 / 连音音符 SVG，
 * 以不同深度参与鼠标视差，自带漂移 + 摇摆 + 明暗呼吸动画。
 */

function NoteSingle({ size = 24 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M9 18.5a3.2 3.2 0 1 1-1.6-2.78V5.6c0-.46.3-.86.74-.98l9-2.4A1 1 0 0 1 18.4 3.2v11.1a3.2 3.2 0 1 1-1.6-2.78V7.02l-7.8 2.08v9.4Z"
        fill="currentColor"
      />
    </svg>
  );
}

function NoteBeamed({ size = 26 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M21 3.4a1 1 0 0 0-1.26-.97l-11 3A1 1 0 0 0 8 6.4v9.43A3.4 3.4 0 1 0 9.7 19V9.72l8.6-2.35v6.46A3.4 3.4 0 1 0 20 17V3.4Z"
        fill="currentColor"
      />
    </svg>
  );
}

const NOTES = [
  { left: '8%', top: '22%', size: 30, depth: 46, variant: 'beamed', anim: 'animate-note-drift', delay: '0s', tone: 'accent' },
  { left: '14%', top: '68%', size: 22, depth: 30, variant: 'single', anim: 'animate-note-drift-alt', delay: '1.4s', tone: 'soft' },
  { left: '84%', top: '18%', size: 26, depth: 54, variant: 'single', anim: 'animate-note-drift', delay: '0.8s', tone: 'accent' },
  { left: '88%', top: '58%', size: 34, depth: 38, variant: 'beamed', anim: 'animate-note-drift-alt', delay: '2.2s', tone: 'accent' },
  { left: '70%', top: '82%', size: 20, depth: 24, variant: 'single', anim: 'animate-note-drift', delay: '3s', tone: 'soft' },
  { left: '30%', top: '12%', size: 18, depth: 60, variant: 'single', anim: 'animate-note-drift-alt', delay: '2.6s', tone: 'soft' },
  { left: '58%', top: '8%', size: 24, depth: 42, variant: 'beamed', anim: 'animate-note-drift', delay: '1.9s', tone: 'soft' },
  { left: '4%', top: '46%', size: 18, depth: 34, variant: 'single', anim: 'animate-note-drift-alt', delay: '0.4s', tone: 'accent' },
];

export default function MusicNotes() {
  return (
    <div className="pointer-events-none absolute inset-0 overflow-hidden" aria-hidden="true">
      {NOTES.map((n, i) => (
        <div
          key={i}
          className="parallax-layer absolute"
          style={{
            left: n.left,
            top: n.top,
            '--depth-x': `${n.depth}px`,
            '--depth-y': `${n.depth * 0.7}px`,
          }}
        >
          <div
            className={`${n.anim} animate-pulse-soft ${
              n.tone === 'accent'
                ? 'text-moss-600/50 dark:text-orbit-400/70'
                : 'text-ink-400/40 dark:text-white/30'
            }`}
            style={{ animationDelay: n.delay, filter: 'drop-shadow(0 6px 14px rgba(0,0,0,0.12))' }}
          >
            {n.variant === 'beamed' ? <NoteBeamed size={n.size} /> : <NoteSingle size={n.size} />}
          </div>
        </div>
      ))}
    </div>
  );
}
