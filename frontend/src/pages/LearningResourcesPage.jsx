import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import axios from "axios";
import { API_ORIGIN } from "../config/apiOrigin.js";
import "../services/session.js";
import { externalUrl, focusedResource } from "../utils/learningLinks.js";

const states={NEXT:"Next milestone",UPCOMING:"Upcoming",CHECKED:"Checked (self-reported)",DECLARED:"Review declared coverage",STARTER:"Starter resource"};
const categories={foundation:"Foundations",specialization:"Specialization",project:"Project",review:"Review"};


export default function LearningResourcesPage() {
  const navigate=useNavigate();
  const [params,setParams]=useSearchParams();
  const requested=params.get("topic");
  const [data,setData]=useState(null);
  const [error,setError]=useState("");
  const [loading,setLoading]=useState(true);
  const [filter,setFilter]=useState("ALL");

  const load=async()=>{
    setLoading(true);setError("");
    try {
      const response=await axios.get(`${API_ORIGIN}/api/resources/me`);
      if(!Array.isArray(response.data?.cards))throw new Error("Invalid learning response");
      setData(response.data);
    }catch(e){
      setData(null);
      setError(e.response?.status===401||e.response?.status===403?"Sign in again to load your private learning resources.":"Unable to load learning resources. Please retry.");
    }finally{setLoading(false);}
  };
  useEffect(()=>{load();},[]);
  const cards=data?.cards??[];
  const focused=focusedResource(cards,requested);
  const displayed=focused?[focused]:filter==="ALL"?cards:cards.filter(c=>c.state===filter);

  return <div className="career-page-layout flex bg-slate-100 min-h-screen">

    <main className="career-workspace career-workspace-inset ml-72 flex-1 p-6 md:p-8 min-w-0">
      <div className="max-w-7xl mx-auto">
        <section className="career-hero bg-gradient-to-r from-[#7367F0] to-[#9D8DFF] text-white rounded-3xl p-8 mb-6">
          <p className="uppercase tracking-wide text-sm text-white/80 font-medium mb-2">CareerOS Learning Hub</p>
          <h1 className="text-4xl font-bold mb-3">Learning Resources</h1>
          <p className="text-white/90 max-w-3xl">Find documentation and practical study topics connected to your declared skills and career roadmap. Practice the fundamentals before specialization.</p>
          <div className="flex flex-wrap gap-3 mt-5">
            {["Role-based learning","Current roadmap priorities","Public documentation","YouTube search links"].map(label=><span key={label} className="bg-white/20 rounded-xl px-4 py-2 text-sm">{label}</span>)}
          </div>
        </section>
        {loading&&<p role="status" className="career-panel bg-white shadow rounded-2xl p-6">Loading your learning plan…</p>}
        {error&&<section role="alert" className="bg-red-50 text-red-800 rounded-2xl p-5"><p>{error}</p><button onClick={load} className="mt-3 rounded-xl bg-white px-4 py-2 font-semibold">Retry</button></section>}
        {!loading&&data&&<>
          <section className="career-panel bg-white p-6 rounded-2xl shadow mb-6">
            <div className="grid md:grid-cols-2 gap-4">
              <div><p className="text-sm text-slate-500">Target role</p><h2 className="text-xl font-bold">{data.targetRole||"Choose a supported target role"}</h2></div>
              <div className="bg-violet-50 rounded-xl p-4"><p className="text-sm text-violet-800">Current next action</p><p className="font-semibold">{data.nextAction||"Start with foundations and update your profile"}</p></div>
            </div>
            <p className="text-slate-600 mt-4">{data.message}</p>
            <div className="flex flex-wrap gap-3 mt-4">
              <button onClick={()=>navigate("/roadmap")} className="rounded-xl bg-indigo-600 text-white px-5 py-2 font-semibold">View Roadmap</button>
              <button onClick={()=>navigate("/skill-gap")} className="rounded-xl border border-indigo-200 text-indigo-700 px-5 py-2 font-semibold">Skill Gap</button>
              {data.status!=="READY"&&<button onClick={()=>navigate("/profile/edit")} className="rounded-xl border border-indigo-200 text-indigo-700 px-5 py-2 font-semibold">Update Profile</button>}
            </div>
          </section>
          <section className="bg-indigo-50 rounded-2xl border border-indigo-100 p-5 mb-6 text-sm text-indigo-950">
            <h2 className="font-semibold mb-2">How links work</h2>
            <p>Documentation links are curated learning suggestions. YouTube buttons open an ordinary search on youtube.com for a generic technical topic; they are not API video results, ranked recommendations, endorsements or verified courses. No request to YouTube is made automatically; opening a link leaves CareerOS. The destination may receive the generic search term, your IP address, browser information and any cookies or sign-in from its own site; its privacy policy applies. CareerOS does not attach your identity, resume, profile or skill list. Use free materials only; paid courses or certificates are optional and not needed here.</p>
          </section>
          <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
            <h2 className="text-2xl font-bold">Recommended Resources</h2>
            {focused?<button onClick={()=>{setParams({});setFilter("ALL");}} className="text-indigo-700 font-semibold">Show all resources</button>:<label className="text-sm font-medium flex gap-2 items-center">Filter<select value={filter} onChange={e=>setFilter(e.target.value)} className="rounded-lg border bg-white p-2"><option value="ALL">All topics</option>{Object.entries(states).filter(([key])=>cards.some(c=>c.state===key)).map(([key,label])=><option key={key} value={key}>{label}</option>)}</select></label>}
          </div>
          {requested&&!focused&&<p className="text-sm text-gray-600 mb-3">That milestone is no longer in your current plan. Showing current resources.</p>}
          {focused&&<p className="text-sm text-indigo-700 mb-3">Resource links for your selected roadmap milestone.</p>}
          {displayed.length===0&&<p className="career-panel bg-white rounded-2xl shadow p-6">No matching resource cards. Choose another filter.</p>}
          <div className="grid md:grid-cols-2 gap-5">
            {displayed.map(card=><article key={card.title} className={`bg-white shadow rounded-2xl p-6 border ${card.state==="NEXT"?"border-indigo-400":card.state==="CHECKED"?"border-green-200":"border-slate-200"}`}>
              <div className="flex flex-wrap gap-2 mb-3"><span className="rounded-full px-3 py-1 text-xs bg-green-100 text-green-800">{categories[card.category]||"Study"}</span><span className="rounded-full px-3 py-1 text-xs bg-indigo-100 text-indigo-800">{states[card.state]||"Study"}</span>{card.phase&&<span className="rounded-full px-3 py-1 text-xs bg-gray-100 text-gray-800">Step {card.phase}</span>}</div>
              <h3 className="text-xl font-bold">{card.title}</h3>
              <p className="text-slate-600 mt-2 text-sm">{card.practice}</p>
              <div className="mt-4 space-y-2">
                {card.documentation?.length?card.documentation.map(link=>{
                  const url=externalUrl(link.url);
                  return url?<a key={url} href={url} target="_blank" rel="noopener noreferrer" referrerPolicy="no-referrer" className="block rounded-xl p-3 bg-green-50 text-green-800 font-medium hover:bg-green-100">📘 {link.label} ↗</a>:null;
                }):<p className="text-sm text-slate-600">No curated documentation link for this topic yet. Compare reliable tutorials before using them.</p>}
                {externalUrl(card.youtubeSearchUrl,true)&&<a href={externalUrl(card.youtubeSearchUrl,true)} target="_blank" rel="noopener noreferrer" referrerPolicy="no-referrer" className="block rounded-xl p-3 bg-red-50 text-red-800 font-medium hover:bg-red-100">▶ Search YouTube tutorials ↗</a>}
              </div>
            </article>)}
          </div>
        </>}
      </div>
    </main>
  </div>;
}
