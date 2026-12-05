/** 主界面模块图标：统一 24px 描边风格。 */
const ICON_CLS = 'h-6 w-6';

function Svg({ children }) {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" className={ICON_CLS} aria-hidden="true">
      {children}
    </svg>
  );
}

export function IconCareer() {
  return (
    <Svg>
      <rect x="3" y="7" width="18" height="13" rx="2.5" />
      <path d="M9 7V5.5A2.5 2.5 0 0 1 11.5 3h1A2.5 2.5 0 0 1 15 5.5V7" />
      <path d="M3 12.5h18" />
      <path d="M12 11v3" />
    </Svg>
  );
}

export function IconContest() {
  return (
    <Svg>
      <path d="M8 4h8v5a4 4 0 0 1-8 0V4Z" />
      <path d="M8 5H5.5A1.5 1.5 0 0 0 4 6.5C4 8.4 5.6 10 7.5 10" />
      <path d="M16 5h2.5A1.5 1.5 0 0 1 20 6.5C20 8.4 18.4 10 16.5 10" />
      <path d="M12 13v3" />
      <path d="M8.5 20h7" />
      <path d="M10 16h4l.7 4H9.3L10 16Z" />
    </Svg>
  );
}

export function IconInterest() {
  return (
    <Svg>
      <circle cx="12" cy="12" r="9" />
      <path d="m15.5 8.5-2 5-5 2 2-5 5-2Z" />
      <circle cx="12" cy="12" r="0.6" fill="currentColor" />
    </Svg>
  );
}

export function IconLanguage() {
  return (
    <Svg>
      <path d="M4 5h9v7H8l-3.2 3V12H4V5Z" />
      <path d="M13 9h7v6h-1v2.5L16.2 15H13V9Z" />
      <path d="M6.5 8h4" />
      <path d="M8.5 6.5v1.5c0 1.2-1 2.4-2.3 2.8" />
      <path d="M10.5 8c-.3 1.5-1.5 2.6-2.9 2.9" />
    </Svg>
  );
}

export function IconPaper() {
  return (
    <Svg>
      <path d="M6 3h8l4 4v14H6V3Z" />
      <path d="M14 3v4h4" />
      <path d="M9 11h6" />
      <path d="M9 14.5h6" />
      <path d="M9 18h4" />
    </Svg>
  );
}

export function IconPatent() {
  return (
    <Svg>
      <path d="M9.5 14.5a5 5 0 1 1 5 0c-.8.6-1 1.4-1 2.5h-3c0-1.1-.2-1.9-1-2.5Z" />
      <path d="M10 20h4" />
      <path d="M10.8 22h2.4" />
      <path d="M12 6.5V8" />
      <path d="m9.2 7.7.9.9" />
      <path d="m14.8 7.7-.9.9" />
    </Svg>
  );
}

export function IconResearch() {
  return (
    <Svg>
      <path d="M10 3h4" />
      <path d="M11 3v5.5L5.8 17a2.4 2.4 0 0 0 2.1 3.5h8.2a2.4 2.4 0 0 0 2.1-3.5L13 8.5V3" />
      <path d="M7.5 14h9" />
      <circle cx="10.5" cy="17" r="0.6" fill="currentColor" />
      <circle cx="13.5" cy="18" r="0.6" fill="currentColor" />
    </Svg>
  );
}
