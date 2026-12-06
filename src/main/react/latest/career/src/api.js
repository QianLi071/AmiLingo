const API_BASE = process.env.REACT_APP_API_BASE || "";

async function request(path, options) {
  const response = await fetch(`${API_BASE}${path}`, {
    headers: { "Content-Type": "application/json", ...(options?.headers || {}) },
    ...options
  });
  let payload;
  try {
    payload = await response.json();
  } catch (_error) {
    throw new Error("The server returned an unreadable response.");
  }
  if (!response.ok || payload.success === false) {
    throw new Error(payload.message || `Request failed (${response.status}).`);
  }
  return payload.data;
}

export const careerApi = {
  jobs(filters = {}) {
    const query = new URLSearchParams();
    Object.entries(filters).forEach(([key, value]) => value && query.set(key, value));
    const queryString = query.toString();
    return request(`/api/v1/career/jobs${queryString ? `?${queryString}` : ""}`);
  },
  job(id) {
    return request(`/api/v1/career/jobs/${encodeURIComponent(id)}`);
  },
  metadata() {
    return request("/api/v1/career/jobs/metadata");
  },
  fit(id, body) {
    return request(`/api/v1/career/jobs/${encodeURIComponent(id)}/fit-assessments`, {
      method: "POST", body: JSON.stringify(body)
    });
  },
  inspectPage(url) {
    return request(`/api/v1/career/browser/inspect?url=${encodeURIComponent(url)}`);
  },
  mockInterviewTurn(body) {
    return request("/api/v1/career/mock-interviews/turns", {
      method: "POST", body: JSON.stringify(body)
    });
  },
  extractScreening(images) {
    return request("/api/v1/career/interview-screenings/extractions", {
      method: "POST", body: JSON.stringify({ images })
    });
  },
  screenInterview(body) {
    return request("/api/v1/career/interview-screenings", {
      method: "POST", body: JSON.stringify(body)
    });
  },
  improveResume(body) {
    return request("/api/v1/career/resume-improvements", {
      method: "POST", body: JSON.stringify(body)
    });
  },
  extractJobDescription(images) {
    return request("/api/v1/career/resume-improvements/job-description-extractions", {
      method: "POST", body: JSON.stringify({ images })
    });
  }
};
