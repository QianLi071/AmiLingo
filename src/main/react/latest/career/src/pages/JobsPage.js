import { useEffect, useMemo, useState } from "react";
import { careerApi } from "../api";
import { go } from "../router";
import { Empty, Notice, PageHeader, internshipLabels, recruitBatchLabels, regionLabels, typeLabels } from "../ui";

const emptyFilters = { keyword: "", region: "", jobType: "", internshipKind: "", recruitBatch: "", sourceKey: "" };

export default function JobsPage() {
  const [filters, setFilters] = useState(emptyFilters);
  const [jobs, setJobs] = useState([]);
  const [selected, setSelected] = useState(null);
  const [metadata, setMetadata] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [tracked, setTracked] = useState(() => new Set(
    window.CareerApplicationStore.load(localStorage).map(item => item.sourceJobId)
  ));

  useEffect(() => {
    careerApi.metadata().then(setMetadata).catch(() => {});
  }, []);

  useEffect(() => {
    const timer = setTimeout(() => {
      setLoading(true); setError("");
      careerApi.jobs(filters)
        .then(data => { setJobs(data || []); setSelected(current => data?.find(item => item.id === current?.id) || data?.[0] || null); })
        .catch(err => setError(err.message))
        .finally(() => setLoading(false));
    }, 180);
    return () => clearTimeout(timer);
  }, [filters]);

  const sourceSummary = useMemo(() => metadata ? `${metadata.sourcePostingCount ?? jobs.length} source opportunities · Updated ${formatTime(metadata.crawledAt)}` : "", [metadata, jobs.length]);
  const update = event => {
    const { name, value } = event.target;
    setFilters(current => {
      const next = { ...current, [name]: value };
      // An internship type only applies to internships; changing the job type clears it.
      if (name === "internshipKind" && value) { next.jobType = "INTERNSHIP"; next.recruitBatch = ""; }
      if (name === "jobType" && value !== "INTERNSHIP") next.internshipKind = "";
      // Recruitment rounds currently describe Mainland campus recruitment records.
      if (name === "recruitBatch" && value) {
        next.region = "MAINLAND_CHINA";
        next.internshipKind = "";
        if (next.jobType === "INTERNSHIP") next.jobType = "";
      }
      if (name === "region" && value !== "MAINLAND_CHINA") next.recruitBatch = "";
      return next;
    });
  };
  const save = job => {
    window.CareerApplicationStore.addOrUpdateFromJob(localStorage, job);
    setTracked(new Set(window.CareerApplicationStore.load(localStorage).map(item => item.sourceJobId)));
  };

  return <>
    <PageHeader eyebrow="CAREER DISCOVERY" title="Find opportunities worth preparing for"
      description="Search by major, role, company or industry, apply transparent filters, and open verified employer career pages."
      actions={<button className="button secondary" onClick={() => go("applications")}>View application tracker</button>} />

    <section className="filter-panel">
      <input name="keyword" list="career-search-suggestions" value={filters.keyword} onChange={update} placeholder="Major, role, company or industry" aria-label="Major or role" />
      <datalist id="career-search-suggestions">{["Computer Science","Software Engineering","Artificial Intelligence","Data Science","Statistics","Finance","Financial Engineering","Economics","Accounting","Marketing","Law","Human Resources","Mechanical Engineering","Electronic Engineering","Public Health","Design"].map(value=><option value={value} key={value}/>)}</datalist>
      <select name="region" value={filters.region} onChange={update} aria-label="Region">
        <option value="">All regions</option>{Object.entries(regionLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <select name="jobType" value={filters.jobType} onChange={update} aria-label="Job type">
        <option value="">All job types</option>{Object.entries(typeLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <select name="internshipKind" value={filters.internshipKind} onChange={update} aria-label="Internship type">
        <option value="">All internship types</option>{Object.entries(internshipLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <select name="recruitBatch" value={filters.recruitBatch} onChange={update} aria-label="Recruitment round">
        <option value="">All recruitment rounds</option>{Object.entries(recruitBatchLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <select name="sourceKey" value={filters.sourceKey} onChange={update} aria-label="Opportunity source">
        <option value="">All opportunity sources</option>
        <option value="import-zhaojiren-internships-2026-12">Hiring for Replacement</option>
      </select>
      <span className="filter-summary">{loading ? "Loading…" : `${jobs.length} results`}</span>
      {Object.values(filters).some(Boolean) && <button type="button" className="button ghost small" onClick={() => setFilters(emptyFilters)}>Clear filters</button>}
    </section>

    {metadata && <div className="dataset-note"><span>{sourceSummary}</span><span>{metadata.notice || "Verify all information on the employer website"}</span></div>}
    <Notice tone="danger">{error}</Notice>

    <div className="job-layout">
      <section className="job-list" aria-label="Opportunity list">
        {!loading && !jobs.length && <Empty title="No matching opportunities yet">Try changing your keyword or filters.</Empty>}
        {jobs.map(job => <button key={job.id} className={`job-card ${selected?.id === job.id ? "active" : ""}`} onClick={() => setSelected(job)}>
          <span className="job-card-top"><span className="company">{job.companyName}</span><span>{deadline(job.applicationDeadline)}</span></span>
          <strong>{job.positionTitle}</strong>
          <span className="tags"><i>{regionLabels[job.region] || job.region}</i><i>{typeLabels[job.jobType] || job.jobType}</i>{roundTag(job) && <i>{roundTag(job)}</i>}{job.location && <i>{job.location}</i>}{workPermitInfo[job.region] && <i className="permit-tag">Work authorisation check</i>}{hasRiskNotice(job) && <i className="risk-tag">Source risk notice</i>}</span>
        </button>)}
      </section>

      <aside className="job-detail">
        {!selected ? <Empty title="Select an opportunity">Its details will appear here.</Empty> : <>
          <div className="detail-heading"><span>{selected.companyName}</span><h2>{selected.positionTitle}</h2>
            <div className="tags"><i>{regionLabels[selected.region]}</i><i>{typeLabels[selected.jobType]}</i>{roundTag(selected) && <i>{roundTag(selected)}</i>}{selected.industry && <i>{selected.industry}</i>}</div>
          </div>
          {workPermitInfo[selected.region] && <WorkPermitNotice info={workPermitInfo[selected.region]} />}
          {hasRiskNotice(selected) && <Notice tone="danger"><strong>Source risk notice.</strong> This listing was flagged in the supplied workbook as third-party information. Verify the employer and application recipient before sending a CV or personal data.</Notice>}
          <DetailBlock title="Role overview">{selected.description}</DetailBlock>
          {selected.requirements && <DetailBlock title="Requirements and notes">{selected.requirements}</DetailBlock>}
          <dl className="facts"><div><dt>Location</dt><dd>{selected.location || "See official website"}</dd></div><div><dt>Application deadline</dt><dd>{selected.applicationDeadline || "See official website"}</dd></div><div><dt>Source</dt><dd>{selected.sourceName}</dd></div></dl>
          <div className="detail-actions">
            <button className="button" onClick={() => save(selected)}>{tracked.has(String(selected.id)) ? "Added to tracker" : "Add to application tracker"}</button>
            <button className="button secondary" onClick={() => go("fit", { job: selected.id })}>Fit assessment</button>
            <button className="button ghost" disabled={!selected.officialUrl} onClick={() => go("browser", { url: selected.officialUrl, job: selected.id, company: selected.companyName })}>Open employer website</button>
          </div>
          <div className="tool-links">
            <button onClick={() => go("interviews", { job: selected.id })}>Interview practice</button>
            <button onClick={() => go("written", { job: selected.id })}>Assessment practice</button>
            <button onClick={() => go("resume", { job: selected.id })}>AI resume</button>
            <button onClick={() => go("interview-check", { job: selected.id })}>Interview check</button>
            {selected.officialUrl && <a className="text-link" href={selected.officialUrl} target="_blank" rel="noreferrer">Open externally ↗</a>}
          </div>
        </>}
      </aside>
    </div>
  </>;
}

/** Most specific label: summer/winter/regular internship, otherwise the recruitment round. */
function roundTag(job) { return internshipLabels[job.internshipKind] || job.recruitBatch || ""; }
function DetailBlock({ title, children }) { return <section className="detail-block"><h3>{title}</h3><p>{children}</p></section>; }
function hasRiskNotice(job) { return job.requirements?.toLowerCase().includes("third-party listing"); }
function WorkPermitNotice({ info }) { return <section className="permit-panel">
  <strong>{info.title}</strong>
  <p>{info.reminder}</p>
  <details>
    <summary>View {info.shortName} work visa steps</summary>
    <ol>{info.steps.map(step => <li key={step}>{step}</li>)}</ol>
    <p className="permit-caveat">Requirements depend on nationality, residence status, graduate status and the role. Confirm the correct route with the authority and employer before applying.</p>
    <div className="permit-links">{info.sources.map(source => <a key={source.url} href={source.url} target="_blank" rel="noreferrer">{source.label} ↗</a>)}</div>
  </details>
</section>; }
function deadline(value) { if (!value) return "Deadline to be confirmed"; const days = window.CareerDeadlineUtils.daysUntil(value); return days < 0 ? "Expired" : days === 0 ? "Due today" : `Due in ${days} days`; }
function formatTime(value) { if (!value) return "Unknown"; try { return new Intl.DateTimeFormat("en-GB", { dateStyle: "medium" }).format(new Date(value)); } catch (_e) { return value; } }

const workPermitInfo = {
  HONG_KONG: {
    shortName: "Hong Kong",
    title: "Hong Kong work visa reminder",
    reminder: "If you do not already have the right to work in Hong Kong, confirm the correct employment visa or entry-permit route before accepting or starting this role.",
    steps: [
      "Identify the correct route: ASMTP for eligible Mainland residents, IANG for eligible non-local graduates, or GEP for eligible non-Mainland professionals.",
      "Confirm the offer and ask the Hong Kong employer which sponsorship and company documents it will provide. Recent graduates applying under IANG may have different offer requirements.",
      "Submit the relevant application online, upload the applicant and employer documents, and pay the applicable application fee.",
      "Respond to any request for supplementary documents and wait for approval. Do not treat a visitor status as permission to work.",
      "After approval and payment of any issuance fee, download the e-Visa and follow the entry and conditions-of-stay instructions."
    ],
    sources: [
      { label: "Hong Kong Immigration Department — visa routes", url: "https://www.immd.gov.hk/eng/services/" },
      { label: "General Employment Policy", url: "https://www.immd.gov.hk/eng/services/visas/GEP.html" },
      { label: "Mainland talents and non-local graduates", url: "https://www.immd.gov.hk/eng/services/visas/overseas-chinese-entry-arrangement.html" },
      { label: "IANG details", url: "https://www.immd.gov.hk/eng/services/visas/IANG.html" }
    ]
  },
  MACAO: {
    shortName: "Macao",
    title: "Macao work authorisation reminder",
    reminder: "A non-resident worker cannot legally start this role until the employer-side employment approval and the worker's authorisation to stay have been granted.",
    steps: [
      "Confirm that the employer is willing and eligible to hire a non-resident worker for this specific position.",
      "The employer applies to the Labour Affairs Bureau for an employment permit for the non-resident worker.",
      "After employment approval, the employer, its representative or an authorised employment agency applies to the Public Security Police Force for the worker's Authorisation to Stay.",
      "Provide the required application form, travel-document copy, photograph and other documents requested for the applicable worker category. Mainland residents may also need the appropriate travel permit and stay endorsement.",
      "Complete the formal examination and collect the Non-resident Worker's Identification Card. Work only for the employer and position stated on the card."
    ],
    sources: [
      { label: "Macao Government — Non-resident Worker's Card", url: "https://www.gov.mo/en/services/ps-1477/ps-1477a/" },
      { label: "Macao employment services", url: "https://www.gov.mo/en/browse/employment/" },
      { label: "Official guidance for hiring non-resident workers", url: "https://www.ipim.gov.mo/en/invest-here/operating-instructions" }
    ]
  }
};
