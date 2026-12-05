import "./App.css";
import { useHashRoute } from "./router";
import JobsPage from "./pages/JobsPage";
import ApplicationsPage from "./pages/ApplicationsPage";
import ProfilePage from "./pages/ProfilePage";
import { FitPage, RiskPage } from "./pages/AssessmentsPage";
import { DataCenterPage, DeadlinesPage, OffersPage } from "./pages/DecisionPages";
import { InterviewsPage, WrittenPage } from "./pages/PracticePages";
import ResumePage from "./pages/ResumePage";
import BrowserPage from "./pages/BrowserPage";
import InterviewCheckPage from "./pages/InterviewCheckPage";
import MockInterviewPage from "./pages/MockInterviewPage";
import OfferComparePage from "./pages/offer/OfferComparePage";

const nav = [
  ["jobs","Opportunities"],["browser","Browser"],["interview-check","Interview Check"],["applications","Applications"],["profile","Profile"],["resume","AI Resume"],["offer-compare","Offer Compare"],["offers","Offer Scorecard"],
  ["deadlines","Deadlines"],["mock-interview","Mock Interview"],["interviews","Interviews"],["written","Assessments"],["data","Local Data"]
];

export default function App() {
  const route=useHashRoute();
  return <div className="app-shell">
    <header className="topbar"><a className="brand" href="#/jobs"><span>A</span><b>AmiLingo</b><em>Career</em></a><nav>{nav.map(([path,label])=><a key={path} className={route.path===path?"active":""} href={`#/${path}`}>{label}</a>)}</nav><a className="club-link" href="/club/">Campus Explorer ↗</a></header>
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
    case "risk": return <RiskPage query={route.query}/>;
    case "offers": return <OffersPage/>;
    case "deadlines": return <DeadlinesPage/>;
    case "interviews": return <InterviewsPage query={route.query}/>;
    case "written": return <WrittenPage query={route.query}/>;
    case "data": return <DataCenterPage/>;
    default: return <JobsPage/>;
  }
}
