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
        <p className="eyebrow">练习</p>
        <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">选择题练习</h1>
        <p className="mt-2 text-muted">听力 / 阅读选择题作答，提交后即时判分。</p>
      </header>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="glass space-y-4 p-6">
          <Field label="题型">
            <select className="input" value={form.section} onChange={(e) => setForm({ ...form, section: e.target.value })}>
              <option value="LISTENING">听力</option>
              <option value="READING">阅读</option>
            </select>
          </Field>
          <Field label="题目内容">
            <textarea className="input min-h-[160px]" placeholder="粘贴题目（或题目编号）…" value={form.questions} onChange={(e) => setForm({ ...form, questions: e.target.value })} />
          </Field>
          <Field label="你的答案" hint="填写该题答案（如 A / B / C）">
            <textarea className="input min-h-[120px]" placeholder="A / B / C" value={form.answers} onChange={(e) => setForm({ ...form, answers: e.target.value })} />
          </Field>
          <div className="flex justify-end">
            <button className="btn-primary" disabled={submitting || !form.answers.trim()} onClick={submit}>
              {submitting ? "提交中…" : "提交答案"}
            </button>
          </div>
        </section>

        <section className="glass p-6">
          {!result ? (
            <EmptyState icon="🧠" title="等待提交" desc="左侧输入题目与答案，提交后查看判分结果。" />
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
        {correct === true ? "✓ 回答正确" : correct === false ? "✗ 回答错误" : "已提交"}
      </div>
      {result.correctAnswer != null && (
        <p className="rounded-xl bg-white/60 p-4 text-sm text-ink">正确答案：<b>{result.correctAnswer}</b></p>
      )}
      {result.attemptId != null && <p className="text-xs text-muted">记录 ID：{result.attemptId}</p>}
    </div>
  );
}
