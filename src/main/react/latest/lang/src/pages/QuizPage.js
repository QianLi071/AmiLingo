import { useState } from "react";
import { Toast, Field, EmptyState } from "../ui";
import { langApi } from "../api";

export default function QuizPage() {
  const [form, setForm] = useState({ section: "LISTENING", questions: "", answers: "" });
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState(null);
  const [toast, setToast] = useState(null);

  const flash = (type, message) => {
    setToast({ type, message });
    setTimeout(() => setToast(null), 2600);
  };

  const submit = async () => {
    setSubmitting(true);
    setResult(null);
    try {
      const r = await langApi.submitQuiz({ section: form.section, answer: form.answers });
      setResult(r);
    } catch (e) {
      flash("error", e.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <Toast toast={toast} />
      <header className="animate-fadeUp">
        <p className="eyebrow">Practice</p>
        <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">Multiple-choice practice</h1>
        <p className="mt-2 text-muted">Answer listening / reading multiple-choice questions and get instant grading after submission.</p>
      </header>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="glass space-y-4 p-6">
          <Field label="Question type">
            <select className="input" value={form.section} onChange={(e) => setForm({ ...form, section: e.target.value })}>
              <option value="LISTENING">Listening</option>
              <option value="READING">Reading</option>
            </select>
          </Field>
          <Field label="Question content">
            <textarea className="input min-h-[160px]" placeholder="Paste the question (or question number)…" value={form.questions} onChange={(e) => setForm({ ...form, questions: e.target.value })} />
          </Field>
          <Field label="Your answer" hint="Fill in the answer (e.g. A / B / C)">
            <textarea className="input min-h-[120px]" placeholder="A / B / C" value={form.answers} onChange={(e) => setForm({ ...form, answers: e.target.value })} />
          </Field>
          <div className="flex justify-end">
            <button className="btn-primary" disabled={submitting || !form.answers.trim()} onClick={submit}>
              {submitting ? "Submitting…" : "Submit answer"}
            </button>
          </div>
        </section>

        <section className="glass p-6">
          {!result ? (
            <EmptyState icon="🧠" title="Awaiting submission" desc="Enter the question and answer on the left, then submit to see the grading result." />
          ) : (
            <QuizResult result={result} />
          )}
        </section>
      </div>
    </div>
  );
}

function QuizResult({ result }) {
  const correct = result.correct;
  return (
    <div className="space-y-5">
      <div className={`rounded-2xl p-5 text-center text-lg font-bold ${correct === true ? "bg-emerald-100 text-emerald-700" : correct === false ? "bg-rose-100 text-rose-600" : "bg-white/60 text-ink"}`}>
        {correct === true ? "✓ Correct" : correct === false ? "✗ Incorrect" : "Submitted"}
      </div>
      {result.correctAnswer != null && (
        <p className="rounded-xl bg-white/60 p-4 text-sm text-ink">Correct answer: <b>{result.correctAnswer}</b></p>
      )}
      {result.attemptId != null && <p className="text-xs text-muted">Record ID: {result.attemptId}</p>}
    </div>
  );
}
