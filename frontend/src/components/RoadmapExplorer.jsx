import {useState} from "react";
import {Link} from "react-router-dom";
import {Compass, ArrowRight} from "lucide-react";
import {explorationDirections,explorationPair} from "../utils/careerExploration.js";

export default function RoadmapExplorer({supportedRoles}){
 const directions=explorationDirections(supportedRoles);
 const [first,setFirst]=useState(""),[second,setSecond]=useState("");
 const selected=explorationPair(directions,first,second);
 return <section className="career-panel rounded-3xl bg-white border border-[#ECEAF5] p-6 shadow-sm space-y-5">
  <header><p className="text-xs font-semibold uppercase tracking-wide text-[#7367F0]">Explore & discover</p><h2 className="mt-2 text-2xl font-bold flex items-center gap-2"><Compass className="text-[#7367F0]"/> Compare career directions</h2><p className="mt-2 text-sm text-gray-600">Choose two roles, compare the work involved and try a small task from each. You can explore without committing to a career goal.</p></header>
  {selected.length?<div className="grid gap-4 sm:grid-cols-2">{selected.map((direction,index)=><article key={index} className="rounded-2xl border border-[#ECEAF5] p-4 space-y-3">
    <label className="block text-sm font-semibold" htmlFor={"explore-role-"+index}>Direction {index+1}</label>
    <select id={"explore-role-"+index} className="w-full rounded-xl border border-[#E5E0F6] p-2 bg-white" value={direction.title} onChange={e=>index===0?setFirst(e.target.value):setSecond(e.target.value)}>{directions.filter(d=>d.title===direction.title||d.title!==selected[1-index]?.title).map(d=><option key={d.title}>{d.title}</option>)}</select>
    <p className="font-semibold">{direction.description}</p><div><p className="text-xs font-semibold uppercase text-[#7367F0]">Foundations to explore</p><p className="text-sm mt-1">{direction.foundations}</p></div>
    <div className="rounded-xl bg-[#F5F3FF] p-3"><p className="text-xs font-semibold uppercase text-[#7367F0]">Try a starter task</p><p className="text-sm mt-1">{direction.task}</p></div>
   </article>)}</div>:<p>No reviewed role comparisons are available right now.</p>}
  <div className="rounded-xl bg-[#F5F3F8] p-4"><h3 className="font-semibold">Reflect before choosing</h3><p className="text-sm mt-1">Which task held your attention? Which fundamentals would you like to practice next? Take notes and revisit your profile when you are ready. These are exploration ideas, not a test of aptitude or an employment prediction.</p></div>
  <Link to="/profile/edit" className="inline-flex items-center gap-2 rounded-xl bg-[#7367F0] text-white py-3 px-5 font-semibold">Update my goal when ready <ArrowRight size={17}/></Link>
 </section>;
}
