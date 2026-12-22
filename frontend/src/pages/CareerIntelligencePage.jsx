import {useEffect,useRef,useState} from "react";
import axios from "axios";
import Sidebar from "../components/Sidebar";
import Topbar from "../components/Topbar";
import {useNavigate} from "react-router-dom";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {careerPresentation,formatPercent,loadCareerEvidence} from "../utils/careerIntelligence.js";
const card="bg-white rounded-3xl border border-[#E8E6EF] p-5 md:p-6 shadow-sm";
const btn="rounded-xl px-4 py-2 font-semibold text-sm text-[#7367F0] border border-[#E8E6EF] bg-white";
const num=n=>n==null?"Not loaded":String(n);
function Metric({title,value,caption,open}){return <section className={card}><h2 className="text-sm text-slate-500 font-semibold">{title}</h2><p className="text-2xl md:text-3xl font-bold mt-3 text-slate-900">{value}</p><p className="text-xs text-slate-600 mt-2 min-h-8">{caption}</p>{open&&<button className="text-xs text-[#7367F0] font-semibold mt-3" onClick={open}>View details →</button>}</section>;}
function Bar({label,value}){return <div className="mb-4"><div className="flex justify-between gap-3 text-sm"><span>{label}</span><strong>{formatPercent(value)}</strong></div><div className="w-full rounded-full bg-slate-100 h-2.5 mt-2">{value!=null&&<div role="progressbar" aria-label={label} aria-valuenow={value} className="bg-[#7367F0] rounded-full h-2.5" style={{width:value+"%"}}/>}</div></div>;}
function Panel({title,items,empty,tone}){return <section className={"rounded-2xl p-5 "+tone}><h3 className="font-bold mb-3">{title}</h3>{items?.length?<ul className="space-y-2 text-sm list-disc pl-4">{items.map((x,i)=><li key={i}>{x}</li>)}</ul>:<p className="text-sm text-slate-600">{empty}</p>}</section>;}
function Tags({items,empty,tone}){return items.length?<div className="mt-2 flex flex-wrap gap-2">{items.map((x,i)=><span key={i} className={"text-xs px-3 py-1.5 rounded-lg break-all "+tone}>{x}</span>)}</div>:<p className="mt-2 text-sm text-slate-500">{empty}</p>;}
export default function CareerIntelligencePage(){
 const navigate=useNavigate(),[sources,setSources]=useState(null),[loading,setLoading]=useState(true),[showAllSkills,setShowAllSkills]=useState(false);
 const request=useRef(null);
 async function refresh(){
  request.current?.abort();
  const controller=new AbortController();request.current=controller;setLoading(true);setSources(null);
  const result=await loadCareerEvidence(async(path)=>{const r=await axios.get(API_ORIGIN+path,{signal:controller.signal});return r.data;});
  if(controller.signal.aborted||request.current!==controller)return;
  setSources(result);setLoading(false);
 }
 useEffect(()=>{refresh();return ()=>request.current?.abort();},[]);
 const view=careerPresentation(sources);
 return <div className="min-h-screen bg-[#F5F3F8]"><Sidebar/><main className="md:ml-72 min-h-screen"><Topbar/><div className="p-4 md:p-8 max-w-7xl mx-auto space-y-6">
 <section className="bg-gradient-to-r from-[#7367F0] to-[#9D8DFF] text-white rounded-3xl p-6 md:p-8">
   <p className="uppercase tracking-wider text-xs text-white/80 font-semibold">Career Intelligence</p><h1 className="text-3xl md:text-4xl font-bold mt-2">🧠 Career Intelligence</h1>
   <div className="flex flex-wrap gap-3 mt-5">
     <div className="bg-white/20 rounded-2xl px-5 py-3"><p className="text-xs text-white/80">Career Readiness</p><p className="text-xl font-bold">Not assessed</p></div>
     <div className="bg-white/20 rounded-2xl px-5 py-3"><p className="text-xs text-white/80">Target Role</p><p className="text-xl font-bold break-words">{loading?"Loading…":view.role}</p></div>
     <div className="bg-white/20 rounded-2xl px-5 py-3"><p className="text-xs text-white/80">Academic stage (profile)</p><p className="text-xl font-bold">{loading?"Loading…":view.stage}</p></div>
   </div>
   <p className="mt-4 text-sm text-white/90 leading-relaxed max-w-3xl">{loading?"Loading the current local account evidence…":view.summary}</p>
   <button onClick={refresh} disabled={loading} className="mt-5 bg-white text-[#7367F0] px-5 py-3 rounded-xl font-semibold disabled:opacity-50">{loading?"Refreshing…":"🔄 Refresh Insights"}</button>
 </section>
 {loading&&<p role="status" className={card}>Loading role, roadmap, resume, private portfolio and tracker evidence…</p>}
 {!loading&&<>
 {view.unavailable.length>0&&<section role="alert" className="rounded-2xl bg-amber-50 border border-amber-200 p-4 text-amber-900"><h2 className="font-bold">Some evidence could not be loaded</h2><p className="text-sm mt-1">{view.unavailable.map(k=>({skill:"Skill Gap",roadmap:"Roadmap",resume:"Resume",projects:"Portfolio",applications:"Application Tracker"}[k])).join(", ")}. Other available sections still appear. Refresh or check your sign-in/backend; failed requests are not treated as zero.</p></section>}
 <div className="grid grid-cols-2 xl:grid-cols-4 gap-4">
   <Metric title="Resume checklist" value={formatPercent(view.metrics.review)} caption="Five local document signals, not ATS." open={()=>navigate("/resume-center")}/>
   <Metric title="Role skill coverage" value={formatPercent(view.metrics.skill)} caption="Weighted declared-skill rubric, not proficiency." open={()=>navigate("/skill-gap")}/>
   <Metric title="Roadmap milestones" value={formatPercent(view.metrics.roadmap)} caption="Current milestones marked complete by you." open={()=>navigate("/roadmap")}/>
   <Metric title="Completed projects" value={view.completed==null?"Not loaded":view.completed+" / "+view.recorded} caption="Self-reported portfolio status, not independent evaluation." open={()=>navigate("/projects")}/>
 </div>
 <section className={card}><h2 className="text-2xl font-bold mb-4">🧠 CareerOS Insight</h2><div className="bg-slate-50 rounded-2xl p-5 text-slate-700">{view.summary}</div>
   <div className="grid md:grid-cols-2 gap-4 mt-5">
     <Panel title="🚀 Recorded evidence" items={view.highlights} empty="Add a profile, readable resume or project evidence to see recorded signals." tone="bg-emerald-50 text-emerald-900"/>
     <Panel title="⚠ Areas to review" items={view.attention} empty="No specific missing items are available. Review actual evidence rather than inferring strengths or weaknesses." tone="bg-amber-50 text-amber-900"/>
     <Panel title="💡 Key insight" items={["Resume term detection and your declared skill rubric measure different things.","Only mark a milestone or project complete after doing the work."]} tone="bg-blue-50 text-blue-900"/>
     <Panel title="⚠ Important limitation" items={["No recruiter opinion, job suitability, internship readiness or placement forecast is assessed.","Outdated profile details or absent document wording can change these signals without indicating actual proficiency."]} tone="bg-red-50 text-red-900"/>
     <Panel title="🚀 Next opportunity" items={[view.next]} tone="bg-emerald-50 text-emerald-900"/>
   </div><div className="flex flex-wrap gap-3 mt-5"><button className={btn} onClick={()=>navigate("/copilot")}>Ask Career Copilot →</button><button className={btn} onClick={()=>navigate("/roadmap")}>Open Career Roadmap →</button><button className={btn} onClick={()=>navigate("/resources")}>Find Learning Resources →</button></div>
 </section>
 <div className="grid lg:grid-cols-2 gap-4">
   <section className={card}><h2 className="text-xl font-bold mb-5">Resume Insights</h2>{view.resume&&!view.resumeReady&&<p className="text-sm text-slate-600 mb-4">{view.resume.message}</p>}{!view.resume&&<p className="text-sm text-slate-600 mb-4">Resume evidence unavailable.</p>}
      <Bar label="Document checklist" value={view.metrics.review}/><Bar label="Declared skills mentioned" value={view.metrics.declared}/><Bar label="Role terms mentioned" value={view.metrics.role}/>
      <p className="text-sm text-slate-600 mt-3">ATS score: <strong>Not assessed</strong>. Role and skill terms are literal mentions, not employer alignment or demonstrated proficiency.</p><button className={btn+" mt-4"} onClick={()=>navigate("/resume-center")}>Open Resume Center →</button>
   </section>
   <section className={card}><h2 className="text-xl font-bold">Skills and Learning Plan</h2>
      {!view.skillReady&&<p className="text-sm text-slate-600 mt-3">{view.skill?.scoreExplanation||"Skill Gap evidence unavailable."}</p>}
      <p className="text-sm font-semibold mt-4">Your declared skills {view.skill?"("+view.declaredSkills.length+")":"(not loaded)"}</p><Tags items={showAllSkills?view.declaredSkills:view.declaredSkills.slice(0,8)} empty="No declared terms loaded." tone="bg-violet-50 text-violet-800"/>{view.declaredSkills.length>8&&<button className="text-xs font-semibold mt-2 text-[#7367F0]" onClick={()=>setShowAllSkills(x=>!x)}>{showAllSkills?"Show fewer":"Show all skills"}</button>}
      <p className="text-sm font-semibold mt-4">Priority learning terms</p><Tags items={view.priority} empty={view.skillReady?"No stated gaps under this rubric.":"Not assessed."} tone="bg-amber-50 text-amber-800"/>
      <p className="text-sm mt-4 text-slate-600">{view.roadmapReady?view.roadmap.completedCount+" of "+view.roadmap.milestones.length+" milestones checked.":view.roadmap?.message||"Roadmap evidence unavailable."}</p>
      <div className="mt-4 flex flex-wrap gap-2"><button className={btn} onClick={()=>navigate("/skill-gap")}>Full Skill Gap →</button><button className={btn} onClick={()=>navigate("/profile/edit")}>Edit Profile →</button></div>
   </section>
 </div>
 <div className="grid lg:grid-cols-2 gap-4">
   <section className={card}><h2 className="text-xl font-bold">Project Portfolio</h2><div className="grid grid-cols-2 gap-3 mt-4"><div className="rounded-2xl bg-violet-50 p-4"><p className="text-xs text-slate-600">Documented projects</p><p className="text-xl font-bold mt-2">{num(view.recorded)}</p></div><div className="rounded-2xl bg-emerald-50 p-4"><p className="text-xs text-slate-600">Marked completed</p><p className="text-xl font-bold mt-2">{num(view.completed)}</p></div></div><p className="text-sm text-slate-600 mt-4">Project score or code quality: not assessed. Record your implementation and tests in your private portfolio.</p><div className="flex flex-wrap gap-2 mt-4"><button className={btn} onClick={()=>navigate("/projects")}>My Portfolio →</button><button className={btn} onClick={()=>navigate("/project-intelligence")}>Project Intelligence →</button></div></section>
   <section className={card}><h2 className="text-xl font-bold">Opportunity Tracker</h2><p className="mt-2 text-sm text-slate-600">Current self-reported application statuses, not a response rate.</p><div className="grid grid-cols-2 md:grid-cols-3 gap-2 mt-4">{[["Total",view.total],["Saved",view.saved],["Applied",view.applied],["Interview",view.interview],["Offer",view.offer],["Accepted",view.accepted]].map(([label,value])=><div key={label} className="bg-slate-50 rounded-xl p-3"><p className="text-xs text-slate-600">{label}</p><p className="text-lg font-bold mt-1">{num(value)}</p></div>)}</div><p className="mt-4 text-sm text-slate-600">Internship and job readiness: not assessed. No vacancy search was triggered by opening this page.</p><div className="flex flex-wrap gap-2 mt-4"><button className={btn} onClick={()=>navigate("/application-tracker")}>Application Tracker →</button><button className={btn} onClick={()=>navigate("/internships")}>Internships →</button><button className={btn} onClick={()=>navigate("/jobs")}>Jobs →</button></div></section>
 </div>
 </>}
 </div></main></div>;
}
