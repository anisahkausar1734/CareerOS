import {useEffect,useRef,useState} from "react";
import {Link,useNavigate,useLocation} from "react-router-dom";
import axios from "axios";
import {API_ORIGIN,IS_HOSTED_BUILD} from "../../config/apiOrigin.js";
import {getIdentity,getAccount} from "../../services/session.js";
import {recordProfileDisplayName} from "../../services/profileDisplayName.js";
import SkillPicker from "./SkillPicker.jsx";
import {nextGoals,nextGoal} from "../../utils/nextGoals.js";
import {explorationDirections} from "../../utils/careerExploration.js";
import {graduationYearText,parseGraduationYear} from "../../utils/graduationYear.js";
import {normalizeSkills} from "../../utils/skillSuggestions.js";
import {optionalPrivateDetails} from "../../utils/privacyDetails.js";
const endpoint=API_ORIGIN+"/api/student-profile";
const years=["1st Year","2nd Year","3rd Year","4th Year","Unknown"];
const blank={fullName:"",phoneNumber:"",studentId:"",collegeName:"",degree:"",branch:"",currentYear:"Unknown",graduationYear:"",dreamRole:"",exploring:true,nextGoal:"",skills:[],interests:"",weeklyHours:""};
const box="w-full rounded-xl border border-slate-300 p-3 bg-white";
function Field({label,children}){return <label className="block space-y-2"><span className="text-sm font-semibold text-slate-800">{label}</span>{children}</label>}
const list=value=>value.split(/[,\n]/).map(x=>x.trim()).filter(Boolean);
export default function StudentPlanForm({edit=false}){
 const nav=useNavigate(),location=useLocation(),email=getIdentity("email");
 const suggestedRole=explorationDirections().some(d=>d.title===location.state?.suggestedRole)?location.state.suggestedRole:null;
 const savingRef=useRef(false);
 const [form,setForm]=useState({...blank,fullName:getIdentity("fullName")||""}),[loading,setLoading]=useState(true),[error,setError]=useState(""),[busy,setBusy]=useState(false),[loaded,setLoaded]=useState(false),[interestsEdited,setInterestsEdited]=useState(false);
 useEffect(()=>{let active=true;axios.get(endpoint+"/"+encodeURIComponent(email)).then(({data})=>{if(active){if(!edit){nav("/profile/edit",{replace:true,state:suggestedRole?{suggestedRole}:null});return;}setForm({...blank,...Object.fromEntries(Object.entries(data).filter(([k,v])=>k in blank&&v!=null)),exploring:suggestedRole?false:(data.exploring??!data.dreamRole),dreamRole:suggestedRole||data.dreamRole||"",nextGoal:nextGoal(data.nextGoal)?.id||"",skills:normalizeSkills(data.skills),interests:(Array.isArray(data.interests)?data.interests:[]).join(", ")});setLoaded(true)}}).catch(error=>{if(active){if(error.response?.status===404){if(edit)nav("/profile-setup",{replace:true,state:suggestedRole?{suggestedRole}:null});else {if(suggestedRole)setForm(f=>({...f,exploring:false,dreamRole:suggestedRole}));setLoaded(true);}}else setError("Could not load your profile. Nothing was changed. Return Home or reload to retry.")}}).finally(()=>{if(active)setLoading(false)});return()=>{active=false}},[edit,email,nav,suggestedRole]);
 const set=(k,v)=>setForm(f=>({...f,[k]:v}));
 const input=(k,props={})=><input className={box} value={form[k]} onChange={e=>set(k,e.target.value)} {...props}/>;
 function submit(e){e.preventDefault();void saveProfile();}
 function openEvidence(e,destination){
  // A regular button must explicitly run browser form validation. It never
  // becomes the default submitter when Enter is pressed in an ordinary field.
  if(e.currentTarget.form?.reportValidity())void saveProfile(destination);
 }
 async function saveProfile(destination=null){
  if(savingRef.current||!loaded)return;
  const year=parseGraduationYear(form.graduationYear);
  if(year.error){setError(year.error);return;}
  if(!form.fullName.trim()||(!form.exploring&&!form.dreamRole.trim())){setError("Enter a display name and, if you selected a career goal, a target role.");return;}
  setError("");savingRef.current=true;setBusy(true);
  const account=getAccount();
  try{
   // Omit interests entirely in setup and untouched edits; the existing API retains
   // saved interests when absent. Explicit edit/clear is the only way to change them.
   const {interests,...profileFields}=form;
   const payload={...profileFields,...optionalPrivateDetails(form),email,dreamRole:form.exploring?null:form.dreamRole.trim(),skills:normalizeSkills(form.skills),...(edit&&interestsEdited?{interests:list(interests)}:{}),weeklyHours:form.weeklyHours===""?null:Number(form.weeklyHours),graduationYear:year.value};
   const saved=edit?await axios.put(endpoint+"/"+encodeURIComponent(email),payload):await axios.post(endpoint,payload);
   if(getAccount()!==account)return;
   recordProfileDisplayName(account,saved.data);
   // Evidence destinations are fixed internal routes, not data from the response.
   const next=["/resume-center","/projects"].includes(destination)?destination:suggestedRole&&!form.exploring?"/skill-gap":"/dashboard";
   nav(next,{replace:true});
  }catch{setError("Could not save your plan. Check availability (0–40 hours), field lengths, and your connection, then retry. You are still on this page.")}
  finally{savingRef.current=false;setBusy(false)}
 }
 return <main className="career-onboarding min-h-screen bg-[#F5F3F8] px-4 py-8"><div className="max-w-4xl mx-auto space-y-5">
 <header className="career-hero rounded-3xl bg-gradient-to-br from-[#5145CD] to-[#8C70F6] p-7 md:p-10 text-white"><p className="tracking-widest uppercase text-xs font-bold">CareerOS · Your starting point</p><h1 className="mt-3 text-3xl md:text-4xl font-bold">{edit?"Update your career plan":"Make CareerOS yours"}</h1><p className="mt-3 max-w-xl text-white/90">Every year is different. Tell us what you want to explore, where you are now and how much time you have. No résumé or student ID required.</p></header>
 {loading&&<p role="status">Loading your private profile…</p>}{error&&<p role="alert" className="rounded-xl bg-red-50 text-red-800 p-4">{error}</p>}
 {loaded&&<form onSubmit={submit} className="career-panel bg-white rounded-3xl border border-violet-100 p-5 md:p-8 space-y-7">
 <section className="space-y-4"><h2 className="text-xl font-bold">1 · Where are you now?</h2><p className="text-sm text-slate-600">These preferences are saved to your signed-in profile in the configured CareerOS database. Only a display name is required here; leave unnecessary details blank. Use fictional data while testing.</p><div className="grid sm:grid-cols-2 gap-4">
 <Field label="Display name (fictional for testing)">{input("fullName",{required:true,maxLength:150})}</Field><Field label="Academic year"><select className={box} value={years.includes(form.currentYear)?form.currentYear:"Unknown"} onChange={e=>set("currentYear",e.target.value)}>{years.map(y=><option key={y}>{y}</option>)}</select></Field>
 <Field label="College (optional)">{input("collegeName",{maxLength:150})}</Field><Field label="Degree (optional)">{input("degree",{maxLength:150,placeholder:"B.Tech"})}</Field><Field label="Branch (optional)">{input("branch",{maxLength:150,placeholder:"CSE"})}</Field><Field label="Graduation year (optional)">{input("graduationYear",{type:"text",inputMode:"numeric",autoComplete:"off",maxLength:4,pattern:"[0-9]{4}",placeholder:"e.g. 2028",onChange:e=>set("graduationYear",graduationYearText(e.target.value))})}</Field>
 </div></section>
 <section className="space-y-4"><h2 className="text-xl font-bold">2 · What direction feels right?</h2><fieldset className="grid sm:grid-cols-2 gap-3"><legend className="sr-only">Career goal</legend>{[true,false].map(v=><label key={String(v)} className={"rounded-xl border p-4 cursor-pointer "+(form.exploring===v?"border-indigo-500 bg-indigo-50":"border-slate-200")}><input type="radio" name="exploring" checked={form.exploring===v} onChange={()=>set("exploring",v)} className="accent-indigo-600 mr-2"/>{v?"Help me find my direction":"I have a career goal in mind"}</label>)}</fieldset>
 {suggestedRole&&<p className="rounded-xl border border-violet-200 p-3 text-sm">You selected {suggestedRole} from the career catalogue. Review your saved skills and goal, then use the normal Save button to open Skill Gap Analysis. Optional evidence buttons open their selected page instead. Your previous role’s checked milestones stay with that role. Nothing changes until you save.</p>}
 {!form.exploring&&<Field label="Target role">{input("dreamRole",{required:true,maxLength:150,placeholder:"e.g. Backend Developer"})}</Field>}
 <fieldset className="space-y-3"><legend className="text-base font-semibold">What are you hoping to achieve next? (optional)</legend><p className="text-sm text-slate-600">Choose one priority, or leave it blank. You can change this anytime.</p><div className="grid sm:grid-cols-2 gap-2">{nextGoals.map(g=><label key={g.id} className={"rounded-xl border p-3 cursor-pointer "+(form.nextGoal===g.id?"border-indigo-500 bg-indigo-50":"border-slate-200")}><input type="radio" name="nextGoal" value={g.id} checked={form.nextGoal===g.id} onChange={()=>set("nextGoal",g.id)} className="accent-indigo-600 mr-2"/>{g.label}</label>)}</div><button type="button" onClick={()=>set("nextGoal","")} className="text-indigo-700 text-sm font-semibold underline">Skip / clear this preference</button></fieldset>
 {edit&&(form.exploring||form.interests||interestsEdited)&&<details className="border rounded-xl p-4"><summary className="cursor-pointer font-semibold">Manage optional saved interests</summary><p className="text-sm text-slate-600 mt-2">These are not needed for your plan. Only deliberate edits are saved; leaving this section untouched preserves previous interests. You can also talk about interests privately in Copilot while exploring.</p><div className="mt-3"><Field label="Interests (optional, comma-separated)">{input("interests",{maxLength:972,placeholder:"e.g. Python, design, robotics",onChange:e=>{set("interests",e.target.value);setInterestsEdited(true)}})}</Field><button type="button" className="mt-2 text-sm text-indigo-700 font-semibold underline" onClick={()=>{set("interests","");setInterestsEdited(true)}}>Clear saved interests</button></div></details>}
 <SkillPicker value={form.skills} onChange={value=>set("skills",value)}/>
 <section aria-labelledby="profile-evidence-heading" className="career-panel rounded-xl border border-violet-200 bg-violet-50/40 p-4 space-y-3">
   <h3 id="profile-evidence-heading" className="text-lg font-semibold">Add evidence (optional)</h3>
   <p className="text-sm text-slate-600">Already have a résumé or projects? These choices save your current profile first, then open the relevant page. Nothing is uploaded or added until you choose to do so there. Or continue with the normal save below.</p>
   <div className="grid sm:grid-cols-2 gap-3">
    <article className="career-panel rounded-xl border border-violet-200 bg-white p-4 space-y-2">
     <h4 className="font-semibold text-slate-800">Add résumé</h4>
     <p className="text-sm text-slate-600">{IS_HOSTED_BUILD?"Resume Center is available for review; PDF uploads are disabled in this closed pilot. A fictional browser-only draft is available there.":"Open Resume Center to add or review your private résumé."}</p>
     <button type="button" disabled={busy} onClick={e=>openEvidence(e,"/resume-center")} className="rounded-xl border border-indigo-300 text-indigo-700 px-3 py-2 text-sm font-semibold disabled:opacity-50">Save profile &amp; open Resume Center</button>
    </article>
    <article className="career-panel rounded-xl border border-violet-200 bg-white p-4 space-y-2">
     <h4 className="font-semibold text-slate-800">Add projects</h4>
     <p className="text-sm text-slate-600">Open your private Project Portfolio to record work you actually built.</p>
     <button type="button" disabled={busy} onClick={e=>openEvidence(e,"/projects")} className="rounded-xl border border-indigo-300 text-indigo-700 px-3 py-2 text-sm font-semibold disabled:opacity-50">Save profile &amp; open Project Portfolio</button>
    </article>
   </div>
   {busy&&<p role="status" className="text-sm text-slate-600">Saving your profile before continuing…</p>}
   {error&&<p className="text-sm text-red-700">{error}</p>}
 </section>
 <Field label="Hours you can spend each week (optional)">{input("weeklyHours",{type:"number",min:0,max:40,step:1,placeholder:"e.g. 4; 0 if taking a break"})}</Field>
 <p className="text-sm text-slate-500">Your plan is guidance, not a grade. You can change your preferences anytime.</p></section>
 {edit&&<details className="border rounded-xl p-4"><summary className="cursor-pointer font-semibold">Optional private details · not needed for your plan</summary><p className="mt-3 text-sm text-slate-600">Neither field is required for sign-in, career guidance, or university verification. They are saved to your active profile only if you enter a value. Leave both blank unless needed; use fictional values for testing. To remove previously saved values, clear the fields and select Save changes. This does not erase past exports, backups, or unrelated records.</p><div className="grid sm:grid-cols-2 gap-4 mt-4"><Field label="Phone number (optional; not used for sign-in)">{input("phoneNumber",{maxLength:150,autoComplete:"off",inputMode:"tel"})}</Field><Field label="Self-reported student ID (optional; not verified)">{input("studentId",{maxLength:40,autoComplete:"off"})}</Field></div><button type="button" className="mt-3 text-sm font-semibold text-indigo-700 underline" onClick={()=>setForm(f=>({...f,phoneNumber:"",studentId:""}))} disabled={busy}>Clear both optional fields</button><p className="text-xs text-slate-500 mt-1">The cleared values take effect only after Save changes succeeds.</p></details>}

 <div className="flex flex-wrap gap-3 items-center"><button disabled={busy} className="rounded-xl bg-indigo-600 text-white py-3 px-6 font-semibold disabled:opacity-50">{busy?"Saving…":edit?"Save changes":"Start my plan"}</button>{edit&&<Link to="/dashboard" className="text-indigo-700 font-semibold">Cancel</Link>}</div>
 </form>}
 {!loaded&&!loading&&<Link to="/dashboard">Return Home</Link>}
 </div></main>
}
