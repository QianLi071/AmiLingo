import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import App from "./App";
import { convertLegacyOffer } from "./pages/offer/OfferComparePage";
import demoQuestionBank from "./demoQuestionBank";
import { formatCampusExperience, rankCampusExperiences } from "./campusResumeMatcher";
import { buildAutofillExport } from "./autofillProfile";

beforeEach(() => {
  localStorage.clear();
  window.location.hash = "#/jobs";
  window.CareerApplicationStore = { load: () => [], addOrUpdateFromJob: () => [] };
  window.CareerOfferStore = { load: () => ({ offers: [] }) };
  window.CareerProfileStore = { load: () => ({}) };
  window.CareerDeadlineUtils = { daysUntil: () => 10 };
  global.fetch = jest.fn(async url => ({
    ok: true,
    json: async () => ({ success: true, data: String(url).includes("metadata") ? { sourcePostingCount: 0, warnings: [] } : [] })
  }));
});

afterEach(() => jest.restoreAllMocks());

test("renders the React career workspace", async () => {
  render(<App />);
  expect(screen.getByText("AmiLingo")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "Discover" })).toHaveClass("active");
  expect(screen.queryByRole("navigation", { name: "Discover tools" })).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole("button", { name: "Discover" }));
  expect(screen.getByRole("navigation", { name: "Discover tools" })).toBeInTheDocument();
  expect(screen.queryByRole("link", { name: "AI Resume" })).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole("button", { name: "Prepare" }));
  expect(screen.getByRole("button", { name: "Prepare" })).toHaveClass("active");
  expect(screen.getByRole("button", { name: "Discover" })).not.toHaveClass("active");
  expect(screen.getByRole("navigation", { name: "Prepare tools" })).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Find opportunities worth preparing for" })).toBeInTheDocument();
  expect(await screen.findByText("No matching opportunities yet")).toBeInTheDocument();
});

test("shows only the active journey group's tools", async () => {
  window.location.hash = "#/resume";
  await act(async () => { render(<App />); });
  expect(screen.getByRole("button", { name: "Prepare" })).toHaveClass("active");
  expect(screen.queryByRole("navigation", { name: "Prepare tools" })).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole("button", { name: "Prepare" }));
  expect(screen.getByRole("navigation", { name: "Prepare tools" })).toBeInTheDocument();
  expect(screen.getByRole("link", { name: "AI Resume" })).toHaveClass("active");
  expect(screen.queryByRole("link", { name: "Opportunities" })).not.toBeInTheDocument();
});

test("accepts any pasted job description without loading the full opportunity list", async () => {
  window.location.hash = "#/resume";
  await act(async () => { render(<App />); });

  expect(screen.getByRole("heading", { name: "Paste any job description" })).toBeInTheDocument();
  expect(screen.getByPlaceholderText("Paste the full job description here…")).toBeRequired();
  expect(screen.getByRole("button", { name: "Read job description" })).toBeDisabled();
  expect(screen.queryByLabelText("Target job on AmiLingo (optional)")).not.toBeInTheDocument();
  expect(global.fetch).not.toHaveBeenCalled();
});

test("uses source metadata fields without displaying collection warnings", async () => {
  global.fetch = jest.fn(async url => ({
    ok: true,
    json: async () => ({ success: true, data: String(url).includes("metadata")
      ? { sourcePostingCount: 42, crawledAt: "2026-12-05T00:00:00Z", notice: "Official sources only.", warnings: ["One source needs review."] }
      : [] })
  }));
  render(<App />);
  expect(await screen.findByText(/42 source opportunities/)).toBeInTheDocument();
  expect(screen.queryByText("Collection notes")).not.toBeInTheDocument();
  expect(screen.queryByText("One source needs review.")).not.toBeInTheDocument();
});

test("filters by internship type and shows the recruitment round", async () => {
  const urls = [];
  global.fetch = jest.fn(async url => {
    urls.push(String(url));
    return { ok: true, json: async () => ({ success: true, data: String(url).includes("metadata") ? { sourcePostingCount: 1, warnings: [] } : [{
      id: "7", companyName: "Example Bank", positionTitle: "Analyst Intern", region: "MAINLAND_CHINA", jobType: "INTERNSHIP",
      internshipKind: "SUMMER", recruitBatch: "Summer internship", description: "Summer analyst programme.", officialUrl: "https://example.com", sourceName: "Test"
    }] }) };
  });
  render(<App />);
  expect((await screen.findAllByText("Summer internship")).length).toBeGreaterThan(0);

  fireEvent.change(screen.getByLabelText("Internship type"), { target: { value: "SUMMER" } });

  await screen.findByRole("button", { name: "Clear filters" });
  expect(screen.getByLabelText("Job type").value).toBe("INTERNSHIP");
  await waitFor(() => expect(urls.some(u => u.includes("internshipKind=SUMMER") && u.includes("jobType=INTERNSHIP"))).toBe(true));

  fireEvent.change(screen.getByLabelText("Job type"), { target: { value: "FULL_TIME" } });
  expect(screen.getByLabelText("Internship type").value).toBe("");
});

test("searches opportunities by major or role", async () => {
  const urls=[];
  global.fetch=jest.fn(async url=>{urls.push(String(url));return {ok:true,json:async()=>({success:true,data:String(url).includes("metadata")?{sourcePostingCount:0,warnings:[]}:[]})};});
  render(<App/>);
  fireEvent.change(screen.getByLabelText("Major or role"),{target:{value:"Computer Science"}});
  await waitFor(()=>expect(urls.some(url=>new URL(url,"http://localhost").searchParams.get("keyword")==="Computer Science")).toBe(true));
});

test("filters Mainland opportunities by campus recruitment round", async () => {
  const urls = [];
  global.fetch = jest.fn(async url => {
    urls.push(String(url));
    return { ok: true, json: async () => ({ success: true, data: String(url).includes("metadata") ? { sourcePostingCount: 0, warnings: [] } : [] }) };
  });
  render(<App />);

  fireEvent.change(screen.getByLabelText("Recruitment round"), { target: { value: "Autumn campus recruitment" } });

  expect(screen.getByLabelText("Region").value).toBe("MAINLAND_CHINA");
  await waitFor(() => expect(urls.some(u => {
    const params = new URL(u, "http://localhost").searchParams;
    return params.get("region") === "MAINLAND_CHINA" && params.get("recruitBatch") === "Autumn campus recruitment";
  })).toBe(true));
});

test("filters opportunities from the Hiring for Replacement workbook", async () => {
  const urls = [];
  global.fetch = jest.fn(async url => {
    urls.push(String(url));
    return { ok: true, json: async () => ({ success: true, data: String(url).includes("metadata") ? { sourcePostingCount: 0, warnings: [] } : [] }) };
  });
  render(<App />);

  expect(screen.getByRole("option", { name: "Hiring for Replacement" })).toBeInTheDocument();

  fireEvent.change(screen.getByLabelText("Opportunity source"), { target: { value: "import-zhaojiren-internships-2026-12" } });

  await waitFor(() => expect(urls.some(u => new URL(u, "http://localhost").searchParams.get("sourceKey") === "import-zhaojiren-internships-2026-12")).toBe(true));
});

test("opens an opportunity website in the built-in browser by default", async () => {
  global.fetch = jest.fn(async url => ({
    ok: true,
    json: async () => ({ success: true, data: String(url).includes("metadata") ? { sourcePostingCount: 1, warnings: [] } : [{
      id:"job-88",companyName:"Harbour Example",positionTitle:"Graduate Analyst",region:"HONG_KONG",jobType:"GRADUATE_PROGRAM",officialUrl:"https://careers.example.com/jobs/88",description:"Graduate role",sourceName:"Official"
    }] })
  }));
  render(<App />);
  const button=await screen.findByRole("button",{name:"Open employer website"});
  expect(screen.getByText("Hong Kong work visa reminder")).toBeInTheDocument();
  expect(screen.getByText("View Hong Kong work visa steps")).toBeInTheDocument();
  fireEvent.click(button);
  await waitFor(()=>expect(window.location.hash).toContain("#/browser?"));
  const params=new URLSearchParams(window.location.hash.split("?")[1]);
  expect(params.get("url")).toBe("https://careers.example.com/jobs/88");
  expect(params.get("job")).toBe("job-88");
  expect(params.get("company")).toBe("Harbour Example");
});

test("shows Macao work authorisation steps beside a Macao opportunity", async () => {
  global.fetch = jest.fn(async url => ({
    ok: true,
    json: async () => ({ success: true, data: String(url).includes("metadata") ? { sourcePostingCount: 1, warnings: [] } : [{
      id:"macao-1",companyName:"Macao Example",positionTitle:"Graduate Associate",region:"MACAO",jobType:"GRADUATE_PROGRAM",description:"Graduate role",sourceName:"Official"
    }] })
  }));
  render(<App />);
  expect(await screen.findByText("Macao work authorisation reminder")).toBeInTheDocument();
  expect(screen.getByText("View Macao work visa steps")).toBeInTheDocument();
  expect(screen.getAllByText("Work authorisation check").length).toBeGreaterThan(0);
});

test("translates and highlights a supplied third-party source warning", async () => {
  global.fetch = jest.fn(async url => ({
    ok: true,
    json: async () => ({ success: true, data: String(url).includes("metadata") ? { sourcePostingCount: 1, warnings: [] } : [{
      id:"risk-1",companyName:"Example Securities",positionTitle:"Finance Intern",region:"MAINLAND_CHINA",jobType:"INTERNSHIP",description:"Finance support.",requirements:"Third-party listing: verify the employer and recipient before sending personal information.",sourceName:"Hiring for Replacement internship workbook (6 Dec 2026)"
    }] })
  }));
  render(<App />);
  expect((await screen.findAllByText("Source risk notice")).length).toBeGreaterThan(0);
  expect(screen.getByText(/Verify the employer and application recipient before sending a CV or personal data/)).toBeInTheDocument();
});

test("renders fit results as an evidence checklist using backend field names", async () => {
  window.location.hash = "#/fit?job=1";
  global.fetch = jest.fn(async (url, options) => ({
    ok: true,
    json: async () => ({ success: true, data: options?.method === "POST" ? {
      fitLevel: "POSSIBLE_MATCH", informationQuality: "GOOD", summary: "A credible starting point.",
      criteria: [{ name: "Skills", score: 6, maxScore: 10, explanation: "Some required skills are supported." }],
      matchedEvidence: ["Java appears in the profile."], itemsToVerify: ["Confirm the language requirement."],
      nextActions: ["Add a project example to the CV."], disclaimer: "This is not a hiring prediction."
    } : { companyName: "Example Co", positionTitle: "Graduate Engineer" } })
  }));
  render(<App />);
  fireEvent.change(screen.getByLabelText("Major"), { target: { value: "Computer Science" } });
  fireEvent.click(screen.getByRole("button", { name: "Assess fit" }));
  expect((await screen.findAllByText("Possible match")).length).toBeGreaterThan(0);
  expect(screen.getByText("Java appears in the profile.")).toBeInTheDocument();
  expect(screen.getByText("Confirm the language requirement.")).toBeInTheDocument();
  expect(screen.queryByText("Reference score")).not.toBeInTheDocument();
});

test("imports saved campus experiences into the fit form", async () => {
  window.location.hash = "#/fit?job=1";
  localStorage.setItem("amilingo.club.experiences.v1", JSON.stringify({ version: 1, items: [{
    groupName: "Robotics Club", activityName: "Autonomous car", role: "Team lead", actions: "Built the control service", outcome: "Won second place", skills: "Java, teamwork"
  }] }));
  global.fetch = jest.fn(async () => ({ ok: true, json: async () => ({ success: true, data: { companyName: "Example Co", positionTitle: "Engineer" } }) }));
  render(<App />);
  await screen.findByRole("heading", { name: "Example Co · Engineer" });

  fireEvent.click(screen.getByRole("button", { name: "Import saved campus experience" }));

  expect(screen.getByLabelText("Experience summary").value).toContain("Robotics Club · Autonomous car");
  expect(screen.getByText(/Imported 1 campus experience draft/)).toBeInTheDocument();
});

test("converts legacy Offer Scorecard items into Offer Compare drafts", () => {
  const converted = convertLegacyOffer({
    id: "legacy-1",
    companyName: "Harbour Bank Hong Kong",
    positionTitle: "Graduate Analyst",
    deadline: "2026-06-15",
    scores: { roleFit: 4, growth: 5, compensation: 3, location: 4, workLife: 3, stability: 5 },
    notes: "Waiting for written contract."
  });
  expect(converted.company).toBe("Harbour Bank Hong Kong");
  expect(converted.title).toBe("Graduate Analyst");
  expect(converted.region).toBe("HONG_KONG");
  expect(converted.currency).toBe("HKD");
  expect(converted.source).toBe("LOCAL");
  expect(converted.sourceRef).toBe("legacy:legacy-1");
  expect(converted.ratings).toEqual({ GROWTH: 5, ROLE_FIT: 4 });
  expect(converted.notes).toContain("Decision deadline: 2026-06-15");
  expect(converted.notes).toContain("Compensation 3/5");
});

test("adds a manual event to the career calendar", async () => {
  window.location.hash = "#/calendar";
  render(<App />);
  expect(screen.getByRole("heading", { name: "See every important date at a glance" })).toBeInTheDocument();

  fireEvent.change(screen.getByLabelText("Event title"), { target: { value: "Graduate interview" } });
  fireEvent.change(screen.getByLabelText("Company (optional)"), { target: { value: "Example Bank" } });
  fireEvent.click(screen.getByRole("button", { name: "Add to calendar" }));

  expect(await screen.findByText("Event saved in this browser.")).toBeInTheDocument();
  expect(screen.getByText("Graduate interview")).toBeInTheDocument();
  expect(JSON.parse(localStorage.getItem("amilingo.career.calendar.v1")).items).toHaveLength(1);
});

test("saves career preferences and shows direction suggestions", () => {
  window.location.hash = "#/planner";
  render(<App />);
  fireEvent.change(screen.getByLabelText("Main interest"), { target: { value: "TECHNOLOGY" } });
  fireEvent.change(screen.getByLabelText("Preferred work style"), { target: { value: "ANALYTICAL" } });
  fireEvent.change(screen.getByLabelText("Top career priority"), { target: { value: "GROWTH" } });
  fireEvent.click(screen.getByRole("button", { name: "Save and view directions" }));
  expect(screen.getByText("Software and data")).toBeInTheDocument();
  expect(JSON.parse(localStorage.getItem("amilingo.career.planner.v1")).assessment.interest).toBe("TECHNOLOGY");
});

test("renders all Mainland recruitment windows", async () => {
  window.location.hash = "#/timeline";
  render(<App />);
  expect(screen.getByRole("heading", { name: "Know which recruiting window comes next" })).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Spring recruitment" })).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Summer internship" })).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Early batch" })).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Autumn recruitment" })).toBeInTheDocument();
  expect(screen.getByRole("heading", { name: "Supplementary round" })).toBeInTheDocument();
  await waitFor(() => expect(global.fetch).toHaveBeenCalled());
});

test("includes a structured translated demo question bank", () => {
  expect(demoQuestionBank).toHaveLength(12);
  expect(new Set(demoQuestionBank.map(item => item.source.split(" · ")[0]))).toEqual(new Set(["Nowcoder 2024 compilation", "Beisen reasoning compilation"]));
  demoQuestionBank.forEach(item => {
    expect(item.options).toHaveLength(4);
    expect(item.options[item.answer]).toBeTruthy();
    expect(item.explanation).toBeTruthy();
  });
});

test("ranks and formats campus experience for a target resume", () => {
  const ranked = rankCampusExperiences([
    { id:"1",groupName:"Robotics Club",activityName:"Autonomous car",role:"Team lead",actions:"Built a Python control service",outcome:"Won second place",skills:"Python, teamwork" },
    { id:"2",groupName:"Debate Society",activityName:"Weekly debate",role:"Speaker",actions:"Prepared speeches",outcome:"Completed five events",skills:"Communication" }
  ],"Python software engineering teamwork");
  expect(ranked[0].id).toBe("1");
  expect(ranked[0].matchedKeywords).toEqual(expect.arrayContaining(["python","teamwork"]));
  expect(formatCampusExperience(ranked[0])).toContain("Outcome: Won second place");
});

test("exports only the supplied career profile for browser autofill", () => {
  const value=buildAutofillExport({fullName:"Ada Example",email:"ada@example.com"},new Date("2026-12-06T00:00:00Z"));
  expect(value.format).toBe("amilingo-career-autofill-profile");
  expect(value.profile).toEqual({fullName:"Ada Example",email:"ada@example.com"});
  expect(value.exportedAt).toBe("2026-12-06T00:00:00.000Z");
});
