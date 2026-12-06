import "./App.css";
import { useEffect, useState } from "react";
import { useHashRoute } from "./router";
import JobsPage from "./pages/JobsPage";
import ApplicationsPage from "./pages/ApplicationsPage";
import ProfilePage from "./pages/ProfilePage";
import { FitPage } from "./pages/AssessmentsPage";
import { DataCenterPage, DeadlinesPage, OffersPage } from "./pages/DecisionPages";
import { InterviewsPage, WrittenPage } from "./pages/PracticePages";
import ResumePage from "./pages/ResumePage";
import BrowserPage from "./pages/BrowserPage";
import InterviewCheckPage from "./pages/InterviewCheckPage";
import MockInterviewPage from "./pages/MockInterviewPage";
import OfferComparePage from "./pages/offer/OfferComparePage";
import CareerCalendarPage from "./pages/CareerCalendarPage";
import CareerPlannerPage from "./pages/CareerPlannerPage";
import RecruitmentTimelinePage from "./pages/RecruitmentTimelinePage";
import AutofillPage from "./pages/AutofillPage";

const navigationGroups = [
  { label: "Discover", items: [["jobs", "Opportunities", ["fit"]], ["planner", "Career Planner"], ["browser", "Browser"]] },
  { label: "Prepare", items: [["profile", "Profile"], ["resume", "AI Resume"], ["interview-check", "Interview Check", ["risk"]], ["autofill", "Application Autofill"], ["mock-interview", "Mock Interview"], ["interviews", "Interview Practice"], ["written", "Assessments"]] },
  { label: "Track", items: [["applications", "Applications"], ["timeline", "Recruitment Timeline"], ["calendar", "Calendar"], ["deadlines", "Deadlines"]] },
  { label: "Decide", items: [["offer-compare", "Offer Compare"], ["offers", "Offer Scorecard"]] }
];

const itemIsActive = ([path, _label, aliases = []], currentPath) => path === currentPath || aliases.includes(currentPath);

export default function App() {
  const route=useHashRoute();
  const [openGroup, setOpenGroup] = useState(null);
  const activeGroup = navigationGroups.find(group => group.items.some(item => itemIsActive(item, route.path)));
  const expandedGroup = navigationGroups.find(group => group.label === openGroup);
  useEffect(() => setOpenGroup(null), [route.path]);
  const moveGlow = event => {
    const bounds = event.currentTarget.getBoundingClientRect();
    event.currentTarget.style.setProperty("--nav-x", `${event.clientX - bounds.left}px`);
    event.currentTarget.style.setProperty("--nav-y", `${event.clientY - bounds.top}px`);
  };
  return <div className="app-shell">
    <header className="topbar" onPointerMove={moveGlow}>
      <div className="topbar-main">
        <a className="brand" href="#/jobs"><span>A</span><b>AmiLingo</b><em>Career</em></a>
        <nav className="primary-nav" aria-label="Career journey">
          {navigationGroups.map(group => <button type="button" key={group.label} className={(openGroup || activeGroup?.label)===group.label?"active":""} aria-expanded={openGroup === group.label} onClick={() => setOpenGroup(value => value === group.label ? null : group.label)}>{group.label}</button>)}
        </nav>
        <details className={`more-nav ${route.path === "data" ? "active" : ""}`}>
          <summary>More</summary>
          <div><a className={route.path === "data" ? "active" : ""} href="#/data">Local Data</a><a href="/club/">Campus Explorer ↗</a></div>
        </details>
      </div>
      {expandedGroup && <nav className="nav-popover" aria-label={`${expandedGroup.label} tools`}>
        {expandedGroup.items.map(item => <a key={item[0]} className={itemIsActive(item, route.path)?"active":""} href={`#/${item[0]}`} onClick={() => setOpenGroup(null)}>{item[1]}</a>)}
      </nav>}
    </header>
    <main className="page"><Route route={route}/></main>
    <footer><span>AmiLingo Career & Internship Assistant</span><span>Always verify job details and deadlines on the employer's official website.</span></footer>
  </div>;
}

function Route({route}) {
  switch(route.path){
    case "applications": return <ApplicationsPage/>;
    case "profile": return <ProfilePage/>;
    case "resume": return <ResumePage query={route.query}/>;
    case "browser": return <BrowserPage query={route.query}/>;
    case "interview-check": return <InterviewCheckPage query={route.query}/>;
    case "mock-interview": return <MockInterviewPage query={route.query}/>;
    case "offer-compare": return <OfferComparePage query={route.query}/>;
    case "fit": return <FitPage query={route.query}/>;
    case "risk": return <InterviewCheckPage query={route.query}/>; // retired Risk Check page; old links open Interview Check
    case "offers": return <OffersPage/>;
    case "planner": return <CareerPlannerPage/>;
    case "timeline": return <RecruitmentTimelinePage/>;
    case "autofill": return <AutofillPage/>;
    case "calendar": return <CareerCalendarPage/>;
    case "deadlines": return <DeadlinesPage/>;
    case "interviews": return <InterviewsPage query={route.query}/>;
    case "written": return <WrittenPage query={route.query}/>;
    case "data": return <DataCenterPage/>;
    default: return <JobsPage/>;
  }
}
