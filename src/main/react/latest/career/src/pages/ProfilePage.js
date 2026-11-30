import { useState } from "react";
import { Field, Notice, PageHeader } from "../ui";

const definitions = [
  ["fullName","Full name"],["preferredName","Preferred name"],["phone","Phone"],["email","Email"],
  ["currentCity","Current city"],["school","School / University"],["major","Major"],["degree","Degree"],
  ["graduationMonth","Graduation month"],["gpa","GPA / Results"],["languageAbility","Language skills"],
  ["portfolioUrl","Portfolio URL"],["keySkills","Key skills"],["availability","Availability"],
  ["projectHighlight","Project highlights"],["selfIntroduction","Personal statement"]
];

export default function ProfilePage() {
  const api = window.CareerProfileStore;
  const [profile, setProfile] = useState(()=>api.load(localStorage));
  const [message,setMessage] = useState("");
  const save = event => { event.preventDefault(); setProfile(api.save(localStorage,profile)); setMessage("Saved in this browser."); };
  const clear = () => { if(window.confirm("Clear the career profile saved in this browser?")){api.clear(localStorage);setProfile(api.load(localStorage));setMessage("Local profile cleared.");} };
  const copy = async (label,value) => { if(!value)return; await navigator.clipboard.writeText(value);setMessage(`Copied: ${label}`); };
  return <>
    <PageHeader eyebrow="LOCAL PROFILE" title="Your private career profile" description="Common application fields stay in this browser. Copy and verify them yourself; AmiLingo never fills or submits external forms." />
    <Notice>{message}</Notice>
    <section className="panel"><div className="privacy-banner"><strong>Privacy boundary</strong><span>Do not store identity or passport numbers, bank details, verification codes, passwords, or document files.</span></div>
      <form onSubmit={save} className="form-grid profile-grid">
        {definitions.map(([key,label]) => <Field key={key} label={label} wide={["languageAbility","keySkills","projectHighlight","selfIntroduction"].includes(key)}>
          <div className="copy-field">{["languageAbility","keySkills","projectHighlight","selfIntroduction"].includes(key)
            ? <textarea rows={key.includes("Introduction")||key.includes("Highlight")?5:3} value={profile[key]} onChange={e=>setProfile({...profile,[key]:e.target.value})}/>
            : <input type={key==="email"?"email":key==="portfolioUrl"?"url":key==="graduationMonth"?"month":"text"} value={profile[key]} onChange={e=>setProfile({...profile,[key]:e.target.value})}/>}<button type="button" onClick={()=>copy(label,profile[key])}>Copy</button></div>
        </Field>)}
        <div className="form-actions field-wide"><button className="button" type="submit">Save profile</button><button className="button danger" type="button" onClick={clear}>Clear local profile</button><span>{api.filledCount(profile)} of {definitions.length} fields completed</span></div>
      </form>
    </section>
  </>;
}
