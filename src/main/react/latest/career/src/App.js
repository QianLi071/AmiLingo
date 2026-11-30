import "./App.css";
import { useHashRoute } from "./router";
import JobsPage from "./pages/JobsPage";
import ApplicationsPage from "./pages/ApplicationsPage";
import ProfilePage from "./pages/ProfilePage";
import { FitPage, RiskPage } from "./pages/AssessmentsPage";
import { DataCenterPage, DeadlinesPage, OffersPage } from "./pages/DecisionPages";
import { InterviewsPage, WrittenPage } from "./pages/PracticePages";

const nav = [
  ["jobs","Opportunities"],["applications","Applications"],["profile","Profile"],["offers","Offer Compare"],
  ["deadlines","Deadlines"],["interviews","Interviews"],["written","Assessments"],["data","Local Data"]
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
