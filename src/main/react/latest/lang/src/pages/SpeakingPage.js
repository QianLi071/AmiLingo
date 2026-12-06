import { useState } from "react";
import { Toast, Field, EmptyState, Bar } from "../ui";
import { langApi } from "../api";

export default function SpeakingPage() {
  const [transcript, setTranscript] = useState("");
  const [prompt, setPrompt] = useState("");
  const [grading, setGrading] = useState(false);
  const [result, setResult] = useState(null);
  const [toast, setToast] = useState(null);

  const flash = (type, message) => {
    setToast({ type, message });
    setTimeout(() => setToast(null), 2600);
  };

  const grade = async () => {
    setGrading(true);
    setResult(null);
    try {
      const r = await langApi.gradeSpeaking({ prompt, transcript });
      setResult(r);
    } catch (e) {
      flash("error", e.message);
    } finally {
      setGrading(false);
    }
  };

  return (
    <div className="space-y-6">
      <Toast toast={toast} />
      <header className="animate-fadeUp">
        <p className="eyebrow">Speaking Grader</p>
        <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">Speaking transcription & grading</h1>
        <p className="mt-2 text-muted">Paste your speaking transcript and AI gives a score and improvement suggestions.</p>
      </header>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="glass space-y-4 p-6">
          <Field label="Speaking topic (optional)">
            <textarea className="input min-h-[80px]" placeholder="Speaking topic…" value={prompt} onChange={(e) => setPrompt(e.target.value)} />
          </Field>
          <Field label="Speaking transcript">
            <textarea className="input min-h-[240px]" placeholder="Paste what you said (transcript)…" value={transcript} onChange={(e) => setTranscript(e.target.value)} />
          </Field>
          <div className="flex justify-end">
            <button className="btn-primary" disabled={grading || !transcript.trim()} onClick={grade}>
              {grading ? "Grading…" : "🎙️ Start grading"}
            </button>
          </div>
        </section>

        <section className="glass p-6">
          {!result ? (
            <EmptyState icon="🎤" title="Awaiting grading" desc="Enter your speaking transcript on the left and AI will give a score and suggestions." />
          ) : (
            <SpeakingResult result={result} />
          )}
        </section>
      </div>
    </div>
  );
}

function SpeakingResult({ result }) {
  // SpeakingGradeResult structure may be {score, feedback, ...} or contain a scores field
  const score = result.score ?? result.total_score ?? result.overallScore ?? null;
  const feedback = result.feedback ?? result.comment ?? result.overallComment ?? result.overall_comment ?? null;
  const scores = result.scores ?? result.dimensions ?? result.parts ?? null;
  const suggestions = result.suggestions ?? result.next_actions ?? result.tips ?? null;

  return (
    <div className="space-y-5">
      {score != null && (
        <div className="flex items-center gap-6">
          <div className="grid h-32 w-32 place-items-center rounded-full bg-gradient-to-br from-brand-400 to-coral text-white shadow-lg">
            <div className="text-center">
              <b className="text-4xl">{score}</b>
              <span className="block text-xs opacity-80">Score</span>
            </div>
          </div>
          <p className="text-sm text-muted">Overall score</p>
        </div>
      )}

      {feedback && <p className="rounded-xl bg-white/60 p-4 text-sm leading-relaxed text-ink">{feedback}</p>}

      {scores && typeof scores === "object" && (
        <div className="space-y-2">
          <h3 className="text-sm font-bold text-ink">Sub-scores</h3>
          {Object.entries(scores).map(([k, v]) => (
            <div key={k} className="flex items-center gap-3">
              <span className="w-28 text-xs text-muted">{k}</span>
              <div className="flex-1"><Bar value={Math.min(100, Number(v) * 10)} color="linear-gradient(90deg,#ff9d33,#ff6b5e)" /></div>
              <b className="w-8 text-right text-sm text-ink">{v}</b>
            </div>
          ))}
        </div>
      )}

      {Array.isArray(suggestions) && suggestions.length > 0 && (
        <div>
          <h3 className="mb-2 text-sm font-bold text-ink">Improvement suggestions</h3>
          <ul className="space-y-1.5">
            {suggestions.map((s, i) => (
              <li key={i} className="flex gap-2 text-sm text-muted"><span className="text-brand-500">›</span>{typeof s === "string" ? s : s.text || s.title || JSON.stringify(s)}</li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
