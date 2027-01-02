import {PageHeader} from "../PageLayout.jsx";
import {UserRoundPen} from "lucide-react";
import CareerOSBrand from "../CareerOSBrand.jsx";
import {useEffect,useRef,useState} from "react";
import {Link,useNavigate,useLocation} from "react-router-dom";
import axios from "axios";
import {API_ORIGIN,hostedFeatureUnavailable,isFullInvite} from "../../config/apiOrigin.js";
import {getIdentity,getAccount} from "../../services/session.js";
import {recordProfileDisplayName} from "../../services/profileDisplayName.js";
import SkillPicker from "./SkillPicker.jsx";
import {nextGoals,nextGoal,profileGoals,toggleGoal,prioritizeGoal} from "../../utils/nextGoals.js";
import {CAREER_CATALOG} from "../../utils/careerExplorerCatalog.js";
import {explorationDirections} from "../../utils/careerExploration.js";
import {parseGraduationYear} from "../../utils/graduationYear.js";
import {normalizeSkills} from "../../utils/skillSuggestions.js";
import {initialStudentPlanName} from "../../utils/profileSetupName.js";
import {markInitialHomeWelcome} from "../../utils/initialHomeWelcome.js";
import {optionalPrivateDetails} from "../../utils/privacyDetails.js";
import FormFieldError from "../FormFieldError.jsx";
import {fieldErrorProps,nameError,textError,labelError,phoneError,studentIdError,integerError,listError} from "../../utils/inputValidation.js";
const endpoint=API_ORIGIN+"/api/student-profile";
const years=["1st Year","2nd Year","3rd Year","4th Year","Unknown"];
const blank={fullName:"",phoneNumber:"",studentId:"",collegeName:"",degree:"",branch:"",currentYear:"Unknown",graduationYear:"",dreamRole:"",exploring:true,nextGoal:"",nextGoals:[],skills:[],interests:"",weeklyHours:""};
const box="w-full rounded-xl border border-slate-300 p-3 bg-white";
function Field({label,children}){return <label className="block space-y-2"><span className="text-sm font-semibold text-slate-800">{label}</span>{children}</label>}
const list=value=>value.trim()?value.split(/[,\n]/).map(x=>x.trim()):[];
const validYear=value=>/^(?:unknown|[1-4]|(?:1st|2nd|3rd|4th)(?: year)?|first(?: year)?|second(?: year)?|third(?: year)?|fourth(?: year)?|final(?: year)?|year [1-4])$/i.test(String(value??"").trim().replace(/\s+/g," "));
export default function StudentPlanForm({edit=false}){
 const nav=useNavigate(),location=useLocation(),email=getIdentity("email");
 const proposedRole=location.state?.suggestedRole;
 const reviewedRole=explorationDirections().some(d=>d.title===proposedRole);
 const suggestedRole=reviewedRole||CAREER_CATALOG.some(d=>d.title===proposedRole)?proposedRole:null;
 const savingRef=useRef(false);
 const [form,setForm]=useState(()=>({...blank,fullName:initialStudentPlanName(getIdentity("fullName"),edit)})),[loading,setLoading]=useState(true),[error,setError]=useState(""),[busy,setBusy]=useState(false),[loaded,setLoaded]=useState(false),[interestsEdited,setInterestsEdited]=useState(false),[fieldErrors,setFieldErrors]=useState({}),[legacyInterests,setLegacyInterests]=useState("");
 useEffect(()=>{let active=true;axios.get(endpoint+"/"+encodeURIComponent(email)).then(({data})=>{if(active){if(!edit){nav("/profile/edit",{replace:true,state:suggestedRole?{suggestedRole}:null});return;}setForm({...blank,...Object.fromEntries(Object.entries(data).filter(([k,v])=>k in blank&&v!=null)),exploring:suggestedRole?false:(data.exploring??!data.dreamRole),dreamRole:suggestedRole||data.dreamRole||"",nextGoal:profileGoals(data)[0]||"",nextGoals:profileGoals(data),skills:Array.isArray(data.skills)?data.skills:[],interests:(Array.isArray(data.interests)?data.interests:[]).join(", ")});setLegacyInterests(listError(Array.isArray(data.interests)?data.interests:[],{label:"Interests",maxItems:12}));setLoaded(true)}}).catch(error=>{if(active){if(error.response?.status===404){if(edit)nav("/profile-setup",{replace:true,state:suggestedRole?{suggestedRole}:null});else {if(suggestedRole)setForm(f=>({...f,exploring:false,dreamRole:suggestedRole}));setLoaded(true);}}else setError("Could not load your profile. Nothing was changed. Return Home or reload to retry.")}}).finally(()=>{if(active)setLoading(false)});return()=>{active=false}},[edit,email,nav,suggestedRole]);
 const set=(k,v)=>{setForm(f=>({...f,[k]:v}));setFieldErrors(f=>({...f,[k]:""}));};
 const chooseGoals=goals=>{setForm(f=>({...f,nextGoals:goals,nextGoal:goals[0]||""}));setFieldErrors(f=>({...f,nextGoal:""}));};
 const input=(k,props={})=><><input className={box} value={form[k]} {...fieldErrorProps("plan-"+k,fieldErrors[k])} {...props} onChange={e=>{if(props.onChange)props.onChange(e);else set(k,e.target.value);setFieldErrors(f=>({...f,[k]:""}));}}/><FormFieldError id={"plan-"+k} message={fieldErrors[k]}/></>;
 const skillsIssue=listError(form.skills,{label:"Skills",maxItems:80,maxLength:80});
 function validate(){
  return {fullName:nameError(form.fullName),collegeName:labelError(form.collegeName,{label:"College",max:150}),
   degree:labelError(form.degree,{label:"Degree",max:150}),branch:labelError(form.branch,{label:"Branch",max:150}),
   currentYear:validYear(form.currentYear)?"":"Choose a recognized academic year or Unknown.",
   graduationYear:parseGraduationYear(form.graduationYear).error,
   dreamRole:form.exploring?"":labelError(form.dreamRole,{label:"Target role",required:true,max:150}),
   nextGoal:form.nextGoals.length===profileGoals(form).length&&(!form.nextGoal||nextGoal(form.nextGoal))?"":"Choose supported goals or clear the preference.",
   weeklyHours:integerError(form.weeklyHours,{label:"Weekly availability",min:0,max:40}),
   phoneNumber:phoneError(form.phoneNumber),studentId:studentIdError(form.studentId),
   interests:edit&&interestsEdited?listError(list(form.interests),{label:"Interests",maxItems:12}):"",
   skills:skillsIssue};
 }
 function submit(e){e.preventDefault();void saveProfile();}
 function openEvidence(e,destination){
  // Optional evidence buttons use the same field validation as the ordinary save;
  // they never become the default submitter when Enter is pressed.
  void saveProfile(destination);
 }
 async function saveProfile(destination=null){
  if(savingRef.current||!loaded)return;
  const issues=validate();setFieldErrors(issues);
  if(Object.values(issues).some(Boolean)){
   setError("Review the highlighted fields before saving. Your previous profile has not changed.");
   const first=Object.keys(issues).find(key=>issues[key]);requestAnimationFrame(()=>document.getElementById("plan-"+first)?.focus());
   return;
  }
  const year=parseGraduationYear(form.graduationYear);
  setError("");savingRef.current=true;setBusy(true);
  const account=getAccount();
  try{
   // Omit interests entirely in setup and untouched edits; the existing API retains
   // saved interests when absent. Explicit edit/clear is the only way to change them.
   const {interests,...profileFields}=form;
   const payload={...profileFields,...optionalPrivateDetails(form),email,fullName:form.fullName.trim(),collegeName:form.collegeName.trim(),degree:form.degree.trim(),branch:form.branch.trim(),dreamRole:form.exploring?null:form.dreamRole.trim(),skills:form.skills,...(edit&&interestsEdited?{interests:list(interests)}:{}),weeklyHours:String(form.weeklyHours??"").trim()===""?null:Number(form.weeklyHours),graduationYear:year.value};
   if(isFullInvite()){delete payload.phoneNumber;delete payload.studentId;delete payload.collegeName;delete payload.hasResume;delete payload.email;}
   const saved=edit?await axios.put(endpoint+"/"+encodeURIComponent(email),payload):await axios.post(endpoint,payload);
   if(getAccount()!==account)return;
   recordProfileDisplayName(account,saved.data);
   if(!edit)markInitialHomeWelcome(account);
   // Evidence destinations are fixed internal routes, not data from the response.
   const next=["/resume-center","/projects"].includes(destination)?destination:suggestedRole&&!form.exploring&&explorationDirections().some(d=>d.title===form.dreamRole.trim())?"/skill-gap":"/dashboard";
   nav(next,{replace:true});
  }catch{setError("Could not save your plan. Check availability (0–40 hours), field lengths, and your connection, then retry. You are still on this page.")}
  finally{savingRef.current=false;setBusy(false)}
 }
 return <main className={edit?"career-workspace career-profile-edit":"career-onboarding min-h-screen bg-[#F5F3F8] px-4 py-8"}><div className={edit?"career-content career-feature-content max-w-4xl mx-auto space-y-5":"max-w-4xl mx-auto space-y-5"}>
 {edit?<PageHeader icon={UserRoundPen} title="Edit Profile" description="Update your academic details, career plan and optional personal information."/>:<>{!edit&&<CareerOSBrand className="careeros-setup-brand"/>}<header className="career-hero rounded-3xl bg-gradient-to-br from-[#5145CD] to-[#8C70F6] p-7 md:p-10 text-white"><p className="tracking-widest uppercase text-xs font-bold">Your starting point</p><h1 className="mt-3 text-3xl md:text-4xl font-bold">{edit?"Update your career plan":"Make CareerOS yours"}</h1><p className="mt-3 max-w-xl text-white/90">Every year is different. Tell us what you want to explore, where you are now and how much time you have. No resume or student ID required.</p></header></>}

 {loading&&<p role="status">Loading your private profile…</p>}{error&&<p role="alert" className="rounded-xl bg-red-50 text-red-800 p-4">{error}</p>}
 {loaded&&<form noValidate onSubmit={submit} className="career-panel bg-white rounded-3xl border border-violet-100 p-5 md:p-8 space-y-7">
 <section className="space-y-4"><h2 className="text-xl font-bold">1 · Where are you now?</h2><p className="text-sm text-slate-600">Only your display name is required. Other details are optional and saved privately.</p><div className="grid sm:grid-cols-2 gap-4">
 <Field label={isFullInvite()?"Display name":"Display name (fictional for testing)"}>{input("fullName",{required:true,maxLength:150})}</Field><Field label="Academic year"><select className={box} {...fieldErrorProps("plan-currentYear",fieldErrors.currentYear)} value={form.currentYear} onChange={e=>set("currentYear",e.target.value)}>{!years.includes(form.currentYear)&&<option value={form.currentYear}>Previously saved: {form.currentYear}</option>}{years.map(y=><option key={y}>{y}</option>)}</select><FormFieldError id="plan-currentYear" message={fieldErrors.currentYear}/></Field>
 {!isFullInvite()&&<Field label="College (optional)">{input("collegeName",{maxLength:150})}</Field>}<Field label="Degree (optional)">{input("degree",{maxLength:150,placeholder:"B.Tech"})}</Field><Field label="Branch (optional)">{input("branch",{maxLength:150,placeholder:"CSE"})}</Field><Field label="Graduation year (optional)">{input("graduationYear",{type:"text",inputMode:"numeric",autoComplete:"off",maxLength:12,placeholder:"e.g. 2028"})}</Field>
 </div></section>
 <section className="space-y-4"><h2 className="text-xl font-bold">2 · What direction feels right?</h2><fieldset className="grid sm:grid-cols-2 gap-3"><legend className="sr-only">Career goal</legend>{[true,false].map(v=><label key={String(v)} className={"rounded-xl border p-4 cursor-pointer "+(form.exploring===v?"border-indigo-500 bg-indigo-50":"border-slate-200")}><input type="radio" name="exploring" checked={form.exploring===v} onChange={()=>set("exploring",v)} className="accent-indigo-600 mr-2"/>{v?"Help me find my direction":"I have a career goal in mind"}</label>)}</fieldset>
 {suggestedRole&&<p className="rounded-xl border border-violet-200 p-3 text-sm">You selected {suggestedRole} from the career catalogue. Review your saved skills and goal, then use the normal Save button to keep your target. Reviewed roles can open Skill Gap Analysis; other directions have general guidance until a reviewed rubric exists. Optional evidence buttons open their selected page instead. Your previous role’s checked milestones stay with that role. Nothing changes until you save.</p>}
 {!form.exploring&&<Field label="Target role">{input("dreamRole",{required:true,maxLength:150,placeholder:"e.g. Backend Developer"})}</Field>}
 <fieldset className="space-y-3" aria-describedby={fieldErrors.nextGoal?"plan-nextGoal-error":undefined}><legend className="text-base font-semibold">What are you hoping to achieve next? (optional)</legend><p className="text-sm text-slate-600">Choose all that apply. The first selected goal is your main priority; you can change it anytime.</p><div className="grid sm:grid-cols-2 gap-2">{nextGoals.map(g=>{const selected=form.nextGoals.includes(g.id),primary=form.nextGoal===g.id;return <div key={g.id} className={"rounded-xl border "+(selected?"border-indigo-500 bg-indigo-50":"border-slate-200")}><label className="block p-3 cursor-pointer"><input type="checkbox" name="nextGoals" value={g.id} checked={selected} onChange={()=>chooseGoals(toggleGoal(form.nextGoals,g.id))} className="accent-indigo-600 mr-2"/>{g.label}</label>{primary&&g.id!=="NOT_SURE"?<span className="block px-3 pb-2 text-xs font-semibold text-indigo-700">Main priority</span>:selected&&g.id!=="NOT_SURE"&&<button type="button" onClick={()=>chooseGoals(prioritizeGoal(form.nextGoals,g.id))} className="mx-3 mb-2 text-indigo-700 text-xs font-semibold underline min-h-[44px] px-1 py-2" aria-label={"Make "+g.label+" main priority"}>Make main priority</button>}</div>})}</div><button type="button" onClick={()=>chooseGoals([])} className="text-indigo-700 text-sm font-semibold underline">Skip / clear this preference</button><FormFieldError id="plan-nextGoal" message={fieldErrors.nextGoal}/></fieldset>
 {edit&&(form.exploring||form.interests||interestsEdited)&&<details open={fieldErrors.interests?true:undefined} className="border rounded-xl p-4"><summary className="cursor-pointer font-semibold">Manage optional saved interests</summary><p className="text-sm text-slate-600 mt-2">These are not needed for your plan. Only deliberate edits are saved; leaving this section untouched preserves previous interests. You can also talk about interests privately in Copilot while exploring.</p>{legacyInterests&&!interestsEdited&&<p className="mt-2 text-sm text-amber-800">An older saved interests list needs review. It stays unchanged unless you deliberately edit or clear it.</p>}<div className="mt-3"><Field label="Interests (optional, comma-separated)">{input("interests",{maxLength:972,placeholder:"e.g. Python, design, robotics",onChange:e=>{set("interests",e.target.value);setInterestsEdited(true)}})}</Field><button type="button" className="mt-2 text-sm text-indigo-700 font-semibold underline" onClick={()=>{set("interests","");setInterestsEdited(true)}}>Clear saved interests</button></div></details>}
 {skillsIssue?<section className="rounded-xl border border-amber-200 p-4"><h3 className="font-semibold">Review saved skills before editing</h3><p className="text-sm mt-2">Your previously saved skills have not been removed. {skillsIssue} Choose the action below to normalize and remove invalid or duplicate entries before saving, or leave this page without changing them.</p><button type="button" className="mt-3 text-indigo-700 underline font-semibold" onClick={()=>set("skills",normalizeSkills(form.skills.filter(v=>typeof v==="string"&&!textError(v,{label:"Skill",required:true,max:80}))))}>Review and normalize saved skills</button></section>:<SkillPicker value={form.skills} onChange={value=>set("skills",value)}/>}<FormFieldError id="plan-skills" message={fieldErrors.skills}/>
 <section aria-labelledby="profile-evidence-heading" className="career-panel rounded-xl border border-violet-200 bg-violet-50/40 p-4 space-y-3">
   <h3 id="profile-evidence-heading" className="text-lg font-semibold">Add evidence (optional)</h3>
   <p className="text-sm text-slate-600">Save your profile, then open Resume or Project Intelligence. Nothing is uploaded or added automatically.</p>
   <div className="grid sm:grid-cols-2 gap-3">
    <article className="career-panel rounded-xl border border-violet-200 bg-white p-4 space-y-2">
     <h4 className="font-semibold text-slate-800">Add Resume</h4>
     <p className="text-sm text-slate-600">{hostedFeatureUnavailable("resume-private")?"Resume Center is available for review; PDF uploads are disabled in this closed pilot. A fictional browser-only draft is available there.":"Open Resume Center to add or review your private resume."}</p>
     <button type="button" disabled={busy} onClick={e=>openEvidence(e,"/resume-center")} className="rounded-xl border border-indigo-300 text-indigo-700 px-3 py-2 text-sm font-semibold disabled:opacity-50">Save profile &amp; open Resume Center</button>
    </article>
    <article className="career-panel rounded-xl border border-violet-200 bg-white p-4 space-y-2">
     <h4 className="font-semibold text-slate-800">Add projects</h4>
     <p className="text-sm text-slate-600">Open your private Project Intelligence to record work you actually built.</p>
     <button type="button" disabled={busy} onClick={e=>openEvidence(e,"/projects")} className="rounded-xl border border-indigo-300 text-indigo-700 px-3 py-2 text-sm font-semibold disabled:opacity-50">Save profile &amp; open Project Intelligence</button>
    </article>
   </div>
   {busy&&<p role="status" className="text-sm text-slate-600">Saving your profile before continuing…</p>}
   {error&&<p className="text-sm text-red-700">{error}</p>}
 </section>
 <Field label="Hours you can spend each week (optional)">{input("weeklyHours",{type:"text",inputMode:"numeric",maxLength:8,placeholder:"e.g. 4; 0 if taking a break"})}</Field>
 <p className="text-sm text-slate-500">Your plan is guidance, not a grade. You can change your preferences anytime.</p></section>
 {edit&&!isFullInvite()&&<details open={fieldErrors.phoneNumber||fieldErrors.studentId?true:undefined} className="border rounded-xl p-4"><summary className="cursor-pointer font-semibold">Optional private details · not needed for your plan</summary><p className="mt-3 text-sm text-slate-600">Neither field is required for sign-in, career guidance, or university verification. They are saved to your active profile only if you enter a value. Leave both blank unless needed; use fictional values for testing. To remove previously saved values, clear the fields and select Save changes. This does not erase past exports, backups, or unrelated records.</p><div className="grid sm:grid-cols-2 gap-4 mt-4"><Field label="Phone number (optional; not used for sign-in)">{input("phoneNumber",{type:"tel",maxLength:32,autoComplete:"off",inputMode:"tel",placeholder:"e.g. +91 98765 43210"})}</Field><Field label="Self-reported student ID (optional; not verified)">{input("studentId",{maxLength:40,autoComplete:"off"})}</Field></div><button type="button" className="mt-3 text-sm font-semibold text-indigo-700 underline" onClick={()=>{setForm(f=>({...f,phoneNumber:"",studentId:""}));setFieldErrors(f=>({...f,phoneNumber:"",studentId:""}));}} disabled={busy}>Clear both optional fields</button><p className="text-xs text-slate-500 mt-1">The cleared values take effect only after Save changes succeeds.</p></details>}

 <div className="flex flex-wrap gap-3 items-center"><button disabled={busy} className={edit?"career-page-action primary":"rounded-xl bg-indigo-600 text-white py-3 px-6 font-semibold disabled:opacity-50"}>{busy?"Saving…":edit?"Save changes":"Start my plan"}</button>{edit&&<Link to="/dashboard" className="text-indigo-700 font-semibold">Cancel</Link>}</div>
 </form>}
 {!loaded&&!loading&&<Link to="/dashboard">Return Home</Link>}
 </div></main>
}
