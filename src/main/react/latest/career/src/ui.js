import { useEffect, useState } from "react";

export function useLocalState(loader) {
  const [value, setValue] = useState(() => loader());
  const refresh = () => setValue(loader());
  useEffect(() => {
    window.addEventListener("storage", refresh);
    return () => window.removeEventListener("storage", refresh);
  });
  return [value, refresh];
}

export function Field({ label, hint, children, wide = false }) {
  return <label className={`field ${wide ? "field-wide" : ""}`}>
    <span>{label}</span>{children}{hint && <small>{hint}</small>}
  </label>;
}

export function Empty({ title, children }) {
  return <div className="empty"><strong>{title}</strong><p>{children}</p></div>;
}

export function Notice({ tone = "info", children }) {
  return children ? <div className={`notice notice-${tone}`}>{children}</div> : null;
}

export function PageHeader({ eyebrow, title, description, actions }) {
  return <header className="page-header">
    <div><span className="eyebrow">{eyebrow}</span><h1>{title}</h1><p>{description}</p></div>
    {actions && <div className="page-actions">{actions}</div>}
  </header>;
}

export const regionLabels = { MAINLAND_CHINA: "Mainland China", HONG_KONG: "Hong Kong", MACAO: "Macao" };
export const typeLabels = { INTERNSHIP: "Internship", FULL_TIME: "Full-time job", GRADUATE_PROGRAM: "Graduate / management trainee programme" };
export const internshipLabels = { SUMMER: "Summer internship", WINTER: "Winter internship", REGULAR: "Regular internship" };
export const recruitBatchLabels = {
  "Spring campus recruitment": "Spring recruitment",
  "Autumn campus recruitment": "Autumn recruitment",
  "Early autumn batch": "Early batch",
  "Autumn supplementary round": "Supplementary round"
};
