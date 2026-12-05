import { useEffect, useMemo, useState } from "react";
import { careerApi } from "../api";
import { go } from "../router";
import { Empty, Notice, PageHeader, regionLabels, typeLabels } from "../ui";

export default function JobsPage() {
  const [filters, setFilters] = useState({ keyword: "", region: "", jobType: "" });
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

  const sourceSummary = useMemo(() => metadata ? `${metadata.count || jobs.length} opportunities · Updated ${formatTime(metadata.crawledAt)}` : "", [metadata, jobs.length]);
  const update = event => setFilters(value => ({ ...value, [event.target.name]: event.target.value }));
  const save = job => {
    window.CareerApplicationStore.addOrUpdateFromJob(localStorage, job);
    setTracked(new Set(window.CareerApplicationStore.load(localStorage).map(item => item.sourceJobId)));
  };

  return <>
    <PageHeader eyebrow="CAREER DISCOVERY" title="Find opportunities worth preparing for"
      description="Explore verified employer career pages, apply transparent filters, and turn your search into a clear set of actions."
      actions={<button className="button secondary" onClick={() => go("applications")}>View application tracker</button>} />

    <section className="filter-panel">
      <input name="keyword" value={filters.keyword} onChange={update} placeholder="Search by company, role, or industry" aria-label="Keyword" />
      <select name="region" value={filters.region} onChange={update} aria-label="Region">
        <option value="">All regions</option>{Object.entries(regionLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <select name="jobType" value={filters.jobType} onChange={update} aria-label="Job type">
        <option value="">All job types</option>{Object.entries(typeLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <span className="filter-summary">{loading ? "Loading…" : `${jobs.length} results`}</span>
    </section>

    {metadata && <div className="dataset-note"><span>{sourceSummary}</span><span>Verify all information on the employer website</span></div>}
    <Notice tone="danger">{error}</Notice>

    <div className="job-layout">
      <section className="job-list" aria-label="Opportunity list">
        {!loading && !jobs.length && <Empty title="No matching opportunities yet">Try changing your keyword or filters.</Empty>}
        {jobs.map(job => <button key={job.id} className={`job-card ${selected?.id === job.id ? "active" : ""}`} onClick={() => setSelected(job)}>
          <span className="job-card-top"><span className="company">{job.companyName}</span><span>{deadline(job.applicationDeadline)}</span></span>
          <strong>{job.positionTitle}</strong>
          <span className="tags"><i>{regionLabels[job.region] || job.region}</i><i>{typeLabels[job.jobType] || job.jobType}</i>{job.location && <i>{job.location}</i>}</span>
        </button>)}
      </section>

      <aside className="job-detail">
        {!selected ? <Empty title="Select an opportunity">Its details will appear here.</Empty> : <>
          <div className="detail-heading"><span>{selected.companyName}</span><h2>{selected.positionTitle}</h2>
            <div className="tags"><i>{regionLabels[selected.region]}</i><i>{typeLabels[selected.jobType]}</i>{selected.industry && <i>{selected.industry}</i>}</div>
          </div>
          <DetailBlock title="Role overview">{selected.description}</DetailBlock>
          {selected.requirements && <DetailBlock title="Requirements and notes">{selected.requirements}</DetailBlock>}
          <dl className="facts"><div><dt>Location</dt><dd>{selected.location || "See official website"}</dd></div><div><dt>Application deadline</dt><dd>{selected.applicationDeadline || "Not published"}</dd></div><div><dt>Source</dt><dd>{selected.sourceName}</dd></div></dl>
          <div className="detail-actions">
            <button className="button" onClick={() => save(selected)}>{tracked.has(String(selected.id)) ? "Added to tracker" : "Add to application tracker"}</button>
            <button className="button secondary" onClick={() => go("fit", { job: selected.id })}>Fit assessment</button>
            <a className="button ghost" href={selected.officialUrl} target="_blank" rel="noreferrer">Employer website ↗</a>
          </div>
          <div className="tool-links">
            <button onClick={() => go("risk", { company: selected.companyName })}>Risk check</button>
            <button onClick={() => go("interviews", { job: selected.id })}>Interview practice</button>
            <button onClick={() => go("written", { job: selected.id })}>Assessment practice</button>
            <button onClick={() => go("resume", { job: selected.id })}>AI resume</button>
            <button onClick={() => go("browser", { url: selected.officialUrl })}>Open in browser</button>
            <button onClick={() => go("interview-check", { job: selected.id })}>Interview check</button>
          </div>
        </>}
      </aside>
    </div>
  </>;
}

function DetailBlock({ title, children }) { return <section className="detail-block"><h3>{title}</h3><p>{children}</p></section>; }
function deadline(value) { if (!value) return "Deadline to be confirmed"; const days = window.CareerDeadlineUtils.daysUntil(value); return days < 0 ? "Expired" : days === 0 ? "Due today" : `Due in ${days} days`; }
function formatTime(value) { if (!value) return "Unknown"; try { return new Intl.DateTimeFormat("en-GB", { dateStyle: "medium" }).format(new Date(value)); } catch (_e) { return value; } }
