import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import RoadmapExplorer from "../components/RoadmapExplorer.jsx";
import axios from "axios";
import { Map, Target, CheckCircle2, BookOpen, FolderGit2, ArrowRight, RefreshCw } from "lucide-react";
import { API_ORIGIN } from "../config/apiOrigin.js";

const endpoint = `${API_ORIGIN}/api/roadmap/me`;
const categories = {foundation:"Foundations", specialization:"Specialization", project:"Portfolio project", review:"Review and demonstrate"};
const card = "career-panel rounded-3xl bg-white border border-[#ECEAF5] p-6 shadow-sm";

export default function RoadmapPage(){
  const navigate=useNavigate();
  const [search,setSearch]=useSearchParams();
  const [plan,setPlan]=useState(null);
  const [loading,setLoading]=useState(true);
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState("");
  const [notice,setNotice]=useState("");
  async function load(){
    setLoading(true);setError("");setNotice("");setPlan(null);
    try{const r=await axios.get(endpoint);setPlan(r.data);}
    catch(e){setError(e.response?.status===401?"Please sign in again.":"Could not load your roadmap. Check the updated local backend and retry.");}
    finally{setLoading(false);}
  }
  useEffect(()=>{load();},[]);
  async function update(step,completed){
    if(busy)return;
    setBusy(true);setError("");setNotice("");
    try{
      const r=await axios.post(endpoint+"/progress",{planToken:plan.planToken,milestoneId:step.id,completed});
      setPlan(r.data);setNotice(completed?"Milestone checked and saved privately.":"Milestone unchecked and saved privately.");
    }catch(e){
      if(e.response?.status===409){await load();setNotice("Your profile changed; the roadmap was refreshed. Check the current milestones.");}
      else setError("Progress was not confirmed. Retry or refresh to see saved progress.");
    }finally{setBusy(false);}
  }
  const ready=plan?.status==="READY";
  const exploreByDefault=["ROLE_REQUIRED","UNSUPPORTED_ROLE"].includes(plan?.status);
  const showExplore=search.get("view")==="explore"||exploreByDefault;
  return <>

    <main className="career-workspace md:ml-72 min-h-screen bg-[#F5F3F8] text-[#222037]">

      <div className="career-content p-4 md:p-8 max-w-7xl mx-auto space-y-6">
        <section className="career-hero rounded-3xl p-8 bg-gradient-to-r from-[#7367F0] to-[#9D8DFF] text-white">
          <p className="uppercase tracking-widest text-xs opacity-90">Career planning • Local role rubric</p>
          <h1 className="text-3xl md:text-4xl font-bold mt-3 flex items-center gap-3"><Map/> Career Roadmap</h1>
          <p className="mt-3 opacity-95">Turn your skill gaps into an ordered, practical learning plan.</p>
          <div className="flex flex-wrap gap-2 mt-5">
            {plan?.targetRole && <span className="rounded-xl bg-white/20 px-4 py-2">Target: {plan.targetRole}</span>}
            <span className="rounded-xl bg-white/20 px-4 py-2">At your own pace</span>
            {ready && <span className="rounded-xl bg-white/20 px-4 py-2">{plan.completedCount} of {plan.milestones.length} checked</span>}
          </div>
        </section>
        <div className="flex flex-wrap gap-3 items-center">
          <button disabled={loading||busy} onClick={load} className="rounded-xl px-4 py-2 bg-white border border-[#E5E0F6] flex items-center gap-2 disabled:opacity-50"><RefreshCw size={17}/> Refresh from profile</button>
          {!exploreByDefault && <button onClick={()=>setSearch(showExplore?{}:{view:"explore"})} className="rounded-xl px-4 py-2 bg-white border border-[#E5E0F6] text-[#6B5CF6] font-semibold">{showExplore?"Back to roadmap":"Explore career directions"}</button>}
          <button onClick={()=>navigate("/skill-gap")} className="rounded-xl px-4 py-2 text-[#6B5CF6] font-semibold">View Skill Gap Analysis</button>
        </div>
        {loading && <div className={card} role="status">Loading your roadmap…</div>}
        {error && <div role="alert" className="bg-red-50 border border-red-200 p-4 rounded-xl text-red-800">{error}</div>}
        {notice && <div role="status" className="bg-violet-50 border border-violet-200 rounded-xl p-4">{notice}</div>}
        {showExplore && <>
          {plan && !ready && <p className="rounded-xl bg-white border border-[#ECEAF5] p-4 text-sm text-gray-700">{plan.status==="ROLE_REQUIRED"?"No target role is selected yet. Explore first and choose a role only when you are ready.":plan.message}</p>}
          <RoadmapExplorer supportedRoles={plan?.supportedRoles}/>
        </>}
        {plan && !ready && !showExplore && <section className={card}>
          <h2 className="text-xl font-bold">Let's set up your roadmap</h2>
          <p className="my-3">{plan.message}</p>
          <p className="text-sm text-gray-600 mb-4">Supported roles: {plan.supportedRoles?.join(", ")}</p>
          <button className="bg-[#7367F0] text-white rounded-xl py-3 px-5" onClick={()=>navigate("/profile/edit")}>Update my profile</button>
        </section>}
        {ready && !showExplore && <>
          <div className="grid sm:grid-cols-3 gap-4">
            <section className={card}><Target className="text-[#7367F0]"/><p className="text-sm text-gray-600 mt-3">Declared skill coverage</p><strong className="text-3xl">{plan.skillCoverage}%</strong><p className="text-sm mt-2 text-gray-600">From your Skill Gap rubric</p></section>
            <section className={card}><CheckCircle2 className="text-[#7367F0]"/><p className="text-sm text-gray-600 mt-3">Roadmap completion</p><strong className="text-3xl">{plan.completionPercentage}%</strong><div className="h-2 bg-violet-100 rounded-full mt-2" role="progressbar" aria-label="Roadmap completion" aria-valuenow={plan.completionPercentage}><div className="h-full bg-[#7367F0] rounded-full" style={{width:plan.completionPercentage+"%"}}/></div><p className="text-sm mt-2 text-gray-600">Self-reported current milestones</p></section>
            <section className={card}><ArrowRight className="text-[#7367F0]"/><p className="text-sm text-gray-600 mt-3">Your next action</p><strong className="text-lg">{plan.nextAction}</strong></section>
          </div>
          <p className="text-sm text-gray-600">{plan.message} A checked milestone does not automatically declare a skill in your profile. Adding skills removes corresponding gaps, so the plan and completion percentage can change. Switching roles shows that role's own progress.</p>
          <section className={card}>
            <h2 className="text-2xl font-bold mb-2">Your learning journey</h2>
            <p className="text-sm text-gray-600 mb-6">Practice foundations before specialization; check each milestone only after doing the work.</p>
            <ol className="space-y-4">
              {plan.milestones.map(step=><li key={step.id} className={"flex gap-4 items-start border rounded-2xl p-4 "+(step.completed?"border-green-200 bg-green-50":"border-[#ECEAF5]")}>
                <span className="bg-[#F0EDFF] text-[#6B5CF6] rounded-xl px-3 py-2 font-bold">{step.phase}</span>
                <div className="flex-1">
                  <p className="text-xs uppercase tracking-wide text-[#6B5CF6] font-semibold">{categories[step.category]}</p>
                  <h3 className="text-lg font-bold mt-1">{step.title}</h3>
                  <p className="text-sm text-gray-600 mt-1">{step.description}</p>
                  <label className="inline-flex gap-2 items-center text-sm font-medium mt-3 cursor-pointer">
                    <input type="checkbox" disabled={busy} checked={step.completed} onChange={e=>update(step,e.target.checked)} className="accent-[#7367F0] w-5 h-5" aria-label={step.title+" completed"}/> {step.completed?"Completed (self-reported)":"Mark complete"}
                  </label>
                  <button type="button" onClick={()=>navigate("/resources?topic="+encodeURIComponent(step.title))} className="block mt-3 text-indigo-700 font-semibold text-sm">Study resources ↗</button>
                </div>
              </li>)}
            </ol>
          </section>
          <div className="grid lg:grid-cols-2 gap-4">
            <section className={card}><h2 className="text-xl font-bold flex gap-2 items-center"><FolderGit2 className="text-[#7367F0]"/> Suggested projects</h2><ul className="list-disc pl-5 mt-4 space-y-3">{plan.projects?.map(p=><li key={p}>{p}</li>)}</ul><p className="text-sm text-gray-600 mt-4">Pick one and implement it yourself. No AI project blueprint is required.</p></section>
            <section className={card}><h2 className="text-xl font-bold flex gap-2 items-center"><BookOpen className="text-[#7367F0]"/> Learning resources</h2><ul className="list-disc pl-5 mt-4 space-y-3">{plan.resources?.map(r=><li key={r}>{r}</li>)}</ul><p className="text-sm text-gray-600 mt-4">Check current documentation and course requirements directly.</p><button onClick={()=>navigate("/resources")} className="mt-4 rounded-xl bg-indigo-600 text-white px-4 py-2 font-semibold">Open Learning Resources</button></section>
          </div>
        </>}
      </div>
    </main>
  </>;
}
