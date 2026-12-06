import { useState } from "react";
import { buildAutofillExport } from "../autofillProfile";
import { Notice, PageHeader } from "../ui";

export default function AutofillPage() {
  const [message,setMessage]=useState("");
  const profile=window.CareerProfileStore.load(localStorage);
  const count=window.CareerProfileStore.filledCount(profile);
  const copy=async()=>{
    try {
      await navigator.clipboard.writeText(JSON.stringify(buildAutofillExport(profile),null,2));
      setMessage("Autofill profile copied. Paste it into the extension popup and save it there.");
    } catch (_error) { setMessage("The browser blocked clipboard access. Use HTTPS or copy your profile fields manually."); }
  };
  return <><PageHeader eyebrow="APPLICATION AUTOFILL" title="Fill common application fields with a review step" description="A local browser extension recognises similar English and Chinese field labels, then fills matching profile data without submitting the form."/><Notice>{message}</Notice><div className="autofill-grid"><section className="panel"><span className="eyebrow">1 · PREPARE</span><h2>Check your career profile</h2><p className="muted">{count} profile fields are ready. Empty fields are never guessed.</p><a className="button ghost" href="#/profile">Review profile</a></section><section className="panel"><span className="eyebrow">2 · INSTALL</span><h2>Add the local extension</h2><p className="muted">Download and unzip it. In Chrome or Edge, open the extensions page, enable Developer mode, choose “Load unpacked”, and select the extracted folder.</p><a className="button" href="/career/amilingo-autofill-extension.zip" download>Download extension</a></section><section className="panel"><span className="eyebrow">3 · CONNECT</span><h2>Copy only your profile fields</h2><p className="muted">The copied JSON excludes resumes, applications, offers, campus experiences and interview records.</p><button className="button secondary" type="button" onClick={copy} disabled={!count}>Copy autofill profile</button></section><section className="panel"><span className="eyebrow">4 · FILL AND REVIEW</span><h2>Open an application form</h2><p className="muted">Open the extension, paste and save the profile once, then choose “Scan and fill this page”. Highlighted fields must be reviewed before submission.</p></section></div><div className="privacy-banner autofill-warning"><b>Safety boundary</b><span>The extension does not click Submit, accept declarations, answer screening questions, upload documents, solve CAPTCHAs or fill passwords. Always verify every field on the employer website.</span></div></>;
}
