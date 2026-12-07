/** Shared error text: 401 asks the user to log in; otherwise prefer the server message. */
export function formatError(error, fallback = "Something went wrong. Please try again.") {
  if (error?.status === 401) return "Your session has expired. Please log in again.";
  return error?.message || fallback;
}

/** Date (YYYY-MM-DD / ISO) → localized date; empty values show —. */
export function formatDate(value) {
  if (!value) return "—";
  const text = String(value);
  const date = new Date(text.length <= 10 ? `${text}T00:00:00` : text);
  if (Number.isNaN(date.getTime())) return text;
  return new Intl.DateTimeFormat("en-US", {
    year: "numeric",
    month: "short",
    day: "numeric",
  }).format(date);
}

/** Date-time → localized date-time, used for registration timestamps. */
export function formatDateTime(value) {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value).replace("T", " ").slice(0, 16);
  return new Intl.DateTimeFormat("en-US", {
    year: "numeric",
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}