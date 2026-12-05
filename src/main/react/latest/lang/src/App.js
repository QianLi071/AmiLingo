import { useHashRoute } from "./router";
import ParallaxBackground from "./components/ParallaxBackground";
import DashboardPage from "./pages/DashboardPage";
import GoalPage from "./pages/GoalPage";
import SchedulePage from "./pages/SchedulePage";
import PlanPage from "./pages/PlanPage";
import CyclePage from "./pages/CyclePage";
import WritingPage from "./pages/WritingPage";
import SpeakingPage from "./pages/SpeakingPage";
import QuizPage from "./pages/QuizPage";

const nav = [
  ["dashboard", "Overview"],
  ["goal", "Goals"],
  ["schedule", "Schedule"],
  ["plan", "Weekly Plan"],
  ["cycle", "Long-term"],
  ["writing", "Writing"],
  ["speaking", "Speaking"],
  ["quiz", "Practice"]
];

export default function App() {
  const route = useHashRoute();

  return (
    <div className="min-h-screen">
      <ParallaxBackground />

      <header className="glass sticky top-3 z-30 mx-auto mt-3 flex w-[min(1500px,96vw)] items-center gap-3 rounded-2xl px-4 py-2.5">
        <a href="#/dashboard" className="flex shrink-0 items-center gap-2.5">
          <span className="grid h-9 w-9 place-items-center rounded-xl bg-gradient-to-br from-brand-400 to-coral text-lg font-extrabold text-white shadow-lg">
            A
          </span>
          <span className="hidden sm:block">
            <b className="text-base text-ink">AmiLingo</b>
            <em className="not-italic text-xs font-semibold text-brand-600"> Lang</em>
          </span>
        </a>
        <nav className="flex flex-1 items-center gap-1 overflow-x-auto">
          {nav.map(([path, label]) => (
            <a
              key={path}
              href={`#/${path}`}
              className={`whitespace-nowrap rounded-xl px-3 py-1.5 text-sm font-medium transition-colors ${
                route.path === path
                  ? "bg-gradient-to-r from-brand-400 to-coral text-white shadow-md"
                  : "text-muted hover:bg-white/60 hover:text-ink"
              }`}
            >
              {label}
            </a>
          ))}
        </nav>
      </header>

      <main className="mx-auto w-[min(1500px,96vw)] px-2 pb-24 pt-6">
        <Route route={route} />
      </main>

      <footer className="mx-auto w-[min(1500px,96vw)] px-4 pb-8 text-center text-xs text-muted">
        AmiLingo Lang · Smart planning and practice for language learning
      </footer>
    </div>
  );
}

function Route({ route }) {
  switch (route.path) {
    case "goal":
      return <GoalPage />;
    case "schedule":
      return <SchedulePage />;
    case "plan":
      return <PlanPage />;
    case "cycle":
      return <CyclePage />;
    case "writing":
      return <WritingPage />;
    case "speaking":
      return <SpeakingPage />;
    case "quiz":
      return <QuizPage />;
    case "dashboard":
    default:
      return <DashboardPage />;
  }
}
