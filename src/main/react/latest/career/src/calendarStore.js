const STORAGE_KEY = "amilingo.career.calendar.v1";

export const calendarTypes = {
  CAREER_TALK: "Career talk",
  APPLICATION_DEADLINE: "Application deadline",
  WRITTEN_TEST: "Written test",
  INTERVIEW: "Interview",
  OFFER_DEADLINE: "Offer deadline",
  SIGNING_DEADLINE: "Signing deadline",
  DESTINATION: "Final destination",
  OTHER: "Other"
};

function clean(value, limit) {
  return String(value || "").trim().slice(0, limit);
}

function validDate(value) {
  return /^\d{4}-\d{2}-\d{2}$/.test(value || "") ? value : "";
}

function normalize(item) {
  const type = calendarTypes[item?.type] ? item.type : "OTHER";
  return {
    id: clean(item?.id, 80) || createId(),
    date: validDate(item?.date),
    type,
    title: clean(item?.title, 160),
    company: clean(item?.company, 128),
    notes: clean(item?.notes, 1000),
    createdAt: clean(item?.createdAt, 40) || new Date().toISOString()
  };
}

function createId() {
  return window.crypto?.randomUUID?.() || `calendar-${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

export function loadCalendar(storage = localStorage) {
  try {
    const payload = JSON.parse(storage.getItem(STORAGE_KEY) || "{}");
    return (Array.isArray(payload.items) ? payload.items : []).map(normalize).filter(item => item.date && item.title);
  } catch (_error) {
    return [];
  }
}

function save(storage, items) {
  storage.setItem(STORAGE_KEY, JSON.stringify({ version: 1, items }));
  return items;
}

export function addCalendarEvent(storage, draft) {
  const event = normalize(draft);
  if (!event.date || !event.title) throw new Error("Date and event title are required.");
  return save(storage, [...loadCalendar(storage), event]);
}

export function removeCalendarEvent(storage, id) {
  return save(storage, loadCalendar(storage).filter(item => item.id !== id));
}

export { STORAGE_KEY };
