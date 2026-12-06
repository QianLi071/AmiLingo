(function (root, factory) {
  "use strict";
  const api = factory();
  if (typeof module === "object" && module.exports) module.exports = api;
  else root.AmiLingoLocalDataBackup = api;
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  "use strict";

  const FORMAT = "amilingo-local-backup";
  const VERSION = 1;
  const MAX_FILE_BYTES = 2 * 1024 * 1024;
  const DEFINITIONS = Object.freeze([
    { key: "amilingo.career.profile.v1", group: "Career", label: "Career profile", limit: 80 * 1024 },
    { key: "amilingo.career.applications.v1", group: "Career", label: "Application records", limit: 350 * 1024 },
    { key: "amilingo.career.offers.v1", group: "Career", label: "Offer comparison", limit: 150 * 1024 },
    { key: "amilingo.career.interviews.v1", group: "Career", label: "Interview practice", limit: 600 * 1024 },
    { key: "amilingo.career.written-practice.v1", group: "Career", label: "Assessment practice", limit: 500 * 1024 },
    { key: "amilingo.career.offer-compare.workspace.v1", group: "Career", label: "Offer Compare workspace key", limit: 1024, format: "uuid" },
    { key: "amilingo.career.mock-interview.v1", group: "Career", label: "Mock interview reports", limit: 600 * 1024 },
    { key: "amilingo.career.browser.favorites.v1", group: "Career", label: "Browser favorites", limit: 80 * 1024 },
    { key: "amilingo.career.browser.recent.v1", group: "Career", label: "Browser history", limit: 80 * 1024 },
    { key: "amilingo.career.calendar.v1", group: "Career", label: "Career calendar", limit: 200 * 1024 },
    { key: "amilingo.career.planner.v1", group: "Career", label: "Career plan and timeline", limit: 400 * 1024 },
    { key: "amilingo.club.profile.v1", group: "Campus", label: "Campus preferences", limit: 40 * 1024 },
    { key: "amilingo.club.saved.v1", group: "Campus", label: "Saved campus items", limit: 40 * 1024 },
    { key: "amilingo.club.experiences.v1", group: "Campus", label: "Campus experiences", limit: 300 * 1024 }
  ]);
  const BY_KEY = new Map(DEFINITIONS.map(item => [item.key, item]));

  function byteLength(value) {
    const text = String(value || "");
    if (typeof TextEncoder !== "undefined") return new TextEncoder().encode(text).length;
    return unescape(encodeURIComponent(text)).length;
  }

  const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

  // Most keys hold versioned JSON objects; the Offer Compare workspace key holds a bare UUID string.
  function readPayload(raw, definition) {
    if (byteLength(raw) > definition.limit) throw new Error(`${definition.label} exceeds the allowed size.`);
    if (definition.format === "uuid") {
      const value = String(raw).trim();
      if (!UUID_PATTERN.test(value)) throw new Error(`${definition.label} has an invalid format.`);
      return value;
    }
    let payload;
    try { payload = JSON.parse(raw); } catch (_error) { throw new Error(`${definition.label} has an invalid format.`); }
    if (!payload || typeof payload !== "object" || Array.isArray(payload) || payload.version !== 1) {
      throw new Error(`${definition.label} uses an unsupported version.`);
    }
    return payload;
  }

  function toStored(value, definition) {
    return definition.format === "uuid" ? String(value) : JSON.stringify(value);
  }

  function selectedDefinitions(keys) {
    if (keys === undefined || keys === null) return [...DEFINITIONS];
    const selected = new Set(Array.isArray(keys) ? keys : []);
    return DEFINITIONS.filter(item => selected.has(item.key));
  }

  function itemCount(payload) {
    if (typeof payload === "string") return 1;
    if (Array.isArray(payload.items)) return payload.items.length;
    if (Array.isArray(payload.reports)) return payload.reports.length + (payload.session ? 1 : 0);
    if (Array.isArray(payload.offers)) return payload.offers.length;
    if (Array.isArray(payload.ids)) return payload.ids.length;
    if (Array.isArray(payload.experiences)) return payload.experiences.length;
    if (payload.profile && typeof payload.profile === "object") {
      return Object.values(payload.profile).filter(value => Array.isArray(value) ? value.length : Boolean(value)).length;
    }
    return 1;
  }

  function inspectStorage(storage) {
    return DEFINITIONS.map(definition => {
      const raw = storage.getItem(definition.key);
      if (!raw) return { ...definition, available: false, count: 0, bytes: 0 };
      try {
        const payload = readPayload(raw, definition);
        return { ...definition, available: true, count: itemCount(payload), bytes: byteLength(raw) };
      } catch (error) {
        return { ...definition, available: false, invalid: true, count: 0, bytes: byteLength(raw), error: error.message };
      }
    });
  }

  function createBackup(storage, keys, now) {
    const data = {};
    selectedDefinitions(keys).forEach(definition => {
      const raw = storage.getItem(definition.key);
      if (raw) data[definition.key] = readPayload(raw, definition);
    });
    if (!Object.keys(data).length) throw new Error("There is no local data to export.");
    return {
      format: FORMAT,
      version: VERSION,
      exportedAt: (now || new Date()).toISOString(),
      data
    };
  }

  function parseBackup(text) {
    if (typeof text !== "string" || !text.trim()) throw new Error("Choose a valid backup file.");
    if (byteLength(text) > MAX_FILE_BYTES) throw new Error("The backup file cannot exceed 2 MB.");
    let backup;
    try { backup = JSON.parse(text); } catch (_error) { throw new Error("The backup file is not valid JSON."); }
    if (!backup || backup.format !== FORMAT || backup.version !== VERSION || !backup.data || typeof backup.data !== "object" || Array.isArray(backup.data)) {
      throw new Error("This is not a supported AmiLingo local backup.");
    }
    const data = {};
    const items = [];
    Object.keys(backup.data).forEach(key => {
      const definition = BY_KEY.get(key);
      if (!definition) return;
      const raw = toStored(backup.data[key], definition);
      const payload = readPayload(raw, definition);
      data[key] = payload;
      items.push({ ...definition, count: itemCount(payload), bytes: byteLength(raw) });
    });
    if (!items.length) throw new Error("The backup contains no data that can be imported.");
    return { format: FORMAT, version: VERSION, exportedAt: backup.exportedAt || "", data, items };
  }

  function restoreBackup(storage, backup, keys) {
    if (!backup || backup.format !== FORMAT || backup.version !== VERSION || !backup.data) throw new Error("The backup content is invalid.");
    const restored = [];
    selectedDefinitions(keys).forEach(definition => {
      if (!Object.prototype.hasOwnProperty.call(backup.data, definition.key)) return;
      const raw = toStored(backup.data[definition.key], definition);
      readPayload(raw, definition);
      storage.setItem(definition.key, raw);
      restored.push(definition.key);
    });
    if (!restored.length) throw new Error("Select at least one category to restore.");
    return restored;
  }

  function clearSelected(storage, keys) {
    const removed = [];
    selectedDefinitions(keys).forEach(definition => {
      if (storage.getItem(definition.key) !== null) {
        storage.removeItem(definition.key);
        removed.push(definition.key);
      }
    });
    return removed;
  }

  return Object.freeze({ FORMAT, VERSION, MAX_FILE_BYTES, DEFINITIONS, byteLength, inspectStorage, createBackup, parseBackup, restoreBackup, clearSelected });
});
