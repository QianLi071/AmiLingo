import { useState } from "react";
import { Toast, Field, Ring, Bar, EmptyState } from "../ui";
import { langApi } from "../api";

export default function WritingPage() {
  const [mode, setMode] = useState("text");
  const [prompt, setPrompt] = useState("");
  const [essay, setEssay] = useState("");
  const [imageBase64, setImageBase64] = useState("");
  const [imageName, setImageName] = useState("");
  const [imageType, setImageType] = useState("jpeg");
  const [grading, setGrading] = useState(false);
  const [result, setResult] = useState(null);
  const [toast, setToast] = useState(null);

  const flash = (type, message) => {
    setToast({ type, message });
    setTimeout(() => setToast(null), 2600);
  };

  const onPickImage = (e) => {
    const file = e.target.files && e.target.files[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      const dataUrl = String(reader.result || "");
      setImageBase64(dataUrl.split(",")[1] || "");
      setImageName(file.name);
      setImageType(file.type.split("/")[1] || "jpeg");
    };
    reader.readAsDataURL(file);
  };

  const grade = async () => {
    setGrading(true);
    setResult(null);
    try {
      if (mode === "text") {
        const r = await langApi.gradeWriting({ content: essay, topic: prompt, exam_type: "IELTS_A" });
        setResult(r);
      } else {
        const r = await langApi.gradeWritingImage({ image_base64: imageBase64, topic: prompt, exam_type: "IELTS_A", image_type: imageType });
        setResult(r);
      }
    } catch (e) {
      flash("error", e.message);
    } finally {
      setGrading(false);
    }
  };

  const total = result?.total_score ?? 0;

  return (
    <div className="space-y-6">
      <Toast toast={toast} />
      <header className="animate-fadeUp">
        <p className="eyebrow">Writing Grader</p>
        <h1 className="mt-2 text-3xl font-bold text-ink md:text-4xl">AI grades your essay instantly</h1>
        <p className="mt-2 text-muted">Multi-round grading: total score + sub-scores + sentence-by-sentence feedback + model essay search.</p>
      </header>

      <div className="grid gap-6 lg:grid-cols-2">
        {/* Input area */}
        <section className="glass space-y-4 p-6">
          <div className="flex gap-1.5 rounded-xl bg-white/60 p-1">
            {[["text", "Text input"], ["image", "Image recognition"]].map(([val, label]) => (
              <button
                key={val}
                className={`flex-1 rounded-lg px-3 py-1.5 text-sm font-semibold transition-colors ${
                  mode === val ? "bg-gradient-to-r from-brand-400 to-coral text-white shadow" : "text-muted hover:text-ink"
                }`}
                onClick={() => setMode(val)}
              >
                {label}
              </button>
            ))}
          </div>

          <Field label="Topic / prompt (optional)">
            <textarea className="input min-h-[80px]" placeholder="Paste the essay topic…" value={prompt} onChange={(e) => setPrompt(e.target.value)} />
          </Field>

          {mode === "text" ? (
            <Field label="Essay text">
              <textarea className="input min-h-[240px]" placeholder="Paste your English essay here…" value={essay} onChange={(e) => setEssay(e.target.value)} />
            </Field>
          ) : (
            <Field label="Essay image" hint="Requires the backend FastAPI + multimodal model to be online; switch to text input if unavailable.">
              <input type="file" accept="image/*" className="input" onChange={onPickImage} />
              {imageName && <p className="mt-2 text-xs text-muted">Selected: {imageName}</p>}
            </Field>
          )}

          <div className="flex justify-end">
            <button
              className="btn-primary"
              disabled={grading || !(mode === "text" ? essay : imageBase64).trim()}
              onClick={grade}
            >
              {grading ? "Grading…" : "✍️ Start grading"}
            </button>
          </div>
        </section>

        {/* Results area */}
        <section className="glass p-6">
          {!result ? (
            <EmptyState icon="📝" title="Awaiting grading" desc="Enter your essay on the left and AI will give the total score, sub-scores, sentence-by-sentence feedback, and model essay reference." />
          ) : (
            <div className="space-y-5">
              <div className="flex items-center gap-6">
                <Ring value={(total / 9) * 100} size={130} color="#ff7a1a">
                  <b className="text-4xl text-ink">{total}</b>
                  <span className="text-[10px] text-muted">Total score</span>
                </Ring>
                <div>
                  <span className="chip bg-gradient-to-r from-brand-400 to-coral text-white">Band {result.band}</span>
                  {result.word_count != null && (
                    <p className="mt-2 text-sm text-muted">{result.word_count} words</p>
                  )}
                </div>
              </div>

              {result.content && (
                <p className="rounded-xl bg-white/60 p-4 text-sm leading-relaxed text-ink">Recognized text: {result.content}</p>
              )}

              {result.overall_comment && (
                <p className="rounded-xl bg-white/60 p-4 text-sm leading-relaxed text-ink">{result.overall_comment}</p>
              )}

              {/* Sub-scores */}
              {result.scores && Object.keys(result.scores).length > 0 && (
                <div className="space-y-2">
                  <h3 className="text-sm font-bold text-ink">Sub-scores</h3>
                  {Object.entries(result.scores).map(([k, v]) => (
                    <div key={k} className="flex items-center gap-3">
                      <span className="w-24 text-xs capitalize text-muted">{k.replace(/_/g, " ")}</span>
                      <div className="flex-1"><Bar value={(v / 9) * 100} color="linear-gradient(90deg,#ff9d33,#ff6b5e)" /></div>
                      <b className="w-8 text-right text-sm text-ink">{v}</b>
                    </div>
                  ))}
                </div>
              )}

              {/* Next steps */}
              {result.next_actions?.length > 0 && (
                <div>
                  <h3 className="mb-2 text-sm font-bold text-ink">Next-step suggestions</h3>
                  <ul className="space-y-1.5">
                    {result.next_actions.map((a, i) => (
                      <li key={i} className="flex gap-2 text-sm text-muted"><span className="text-brand-500">›</span>{a}</li>
                    ))}
                  </ul>
                </div>
              )}

              {/* Sentence-by-sentence feedback */}
              {result.sentences?.length > 0 && (
                <div>
                  <h3 className="mb-2 text-sm font-bold text-ink">Sentence-by-sentence feedback</h3>
                  <div className="space-y-2">
                    {result.sentences.map((s, i) => (
                      <div key={i} className="rounded-xl bg-white/60 p-3 text-sm">
                        <p className="text-muted line-through">{s.original}</p>
                        {s.revised && <p className="font-medium text-emerald-600">→ {s.revised}</p>}
                        {s.comment && <p className="mt-1 text-xs text-muted">{s.comment}</p>}
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
