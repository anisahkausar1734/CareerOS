import {journeyTextError} from "../utils/journeyInputs.js";
import {useState} from "react";
import {Link} from "react-router-dom";
import {Compass, ArrowRight, Star, ListFilter} from "lucide-react";
import {careerForTarget} from "../utils/careerExplorer.js";
import {EXPLORER_STATUSES} from "../utils/careerExplorerUi.js";
import {hostedFeatureUnavailable} from "../config/apiOrigin.js";
import useCareerExplorerSaved from "./explorer/useCareerExplorerSaved.js";
import {explorationDirections,explorationPair} from "../utils/careerExploration.js";

function Details({direction}){return <><p className="font-semibold">{direction.description}</p><div><p className="text-xs font-semibold uppercase text-[#7367F0]">Foundations to explore</p><p className="text-sm mt-1">{direction.foundations}</p></div><div className="rounded-xl bg-[#F5F3FF] p-3"><p className="text-xs font-semibold uppercase text-[#7367F0]">Try a starter task</p><p className="text-sm mt-1">{direction.task}</p></div><div><p className="text-xs font-semibold uppercase text-[#7367F0]">Related career paths (examples)</p><p className="text-sm mt-1">{direction.careerPaths}</p></div></>}

export default function RoadmapExplorer({supportedRoles,account}){
 const directions=explorationDirections(supportedRoles);
 const [first,setFirst]=useState(""),[second,setSecond]=useState(""),[temporary,setTemporary]=useState([]),[compare,setCompare]=useState(false),[shortlistedOnly,setShortlistedOnly]=useState(false),[query,setQuery]=useState("");
 const saved=useCareerExplorerSaved(account),sessionOnly=hostedFeatureUnavailable("explorer-saved");
 const entryFor=title=>saved.saved.entries.find(e=>e.roleId===careerForTarget(title)?.id);
 const shortlist=sessionOnly?temporary:directions.filter(d=>entryFor(d.title)?.status==="SHORTLISTED").map(d=>d.title);
 const savedDirections=sessionOnly?temporary:directions.filter(d=>entryFor(d.title)).map(d=>d.title);
 const selected=explorationPair(directions,first,second);
 const queryIssue=journeyTextError(query,{label:"Search",max:100});
 const visible=queryIssue?[]:directions.filter(d=>(!shortlistedOnly||savedDirections.includes(d.title))&&Object.values(d).some(v=>typeof v==="string"&&v.toLowerCase().includes(query.trim().toLowerCase())));
 const toggle=title=>{if(sessionOnly){setTemporary(old=>old.includes(title)?old.filter(x=>x!==title):[...old,title]);return;}const id=careerForTarget(title)?.id;if(id)return saved.toggleShortlist(id);};
 function startCompare(){
   const choices=[...new Set([...shortlist,...savedDirections])].filter(title=>directions.some(d=>d.title===title));setFirst(choices[0]||"");setSecond(choices[1]||"");setCompare(true);
 }
 const choose=direction=><Link to="/profile/edit" state={{suggestedRole:direction.title}} className="inline-flex items-center gap-2 rounded-xl bg-[#7367F0] text-white py-2.5 px-4 font-semibold text-sm">Choose this direction <ArrowRight size={15}/></Link>;

 return <section className="career-panel rounded-3xl bg-white border border-[#ECEAF5] p-6 shadow-sm space-y-5">
  <header><p className="text-xs font-semibold uppercase tracking-wide text-[#7367F0]">Explore & discover</p><h2 className="mt-2 text-2xl font-bold flex items-center gap-2"><Compass className="text-[#7367F0]"/> Explore career directions</h2><p className="mt-2 text-sm text-gray-600">Browse all {directions.length} available reviewed technical directions, explore their work and try a practical starter task. Shortlist interesting roles or compare any two if you want. You do not need to decide today.</p>{!Array.isArray(supportedRoles)&&<p className="mt-2 text-sm text-gray-600">Showing the local catalogue; current backend roadmap availability has not been confirmed.</p>}</header>
  <div className="flex flex-wrap items-center gap-3"><label className="flex-1 min-w-[180px]"><span className="sr-only">Search career directions</span><input value={query} onChange={e=>setQuery(e.target.value)} maxLength={100} aria-invalid={queryIssue?true:undefined} aria-describedby={queryIssue?"career-direction-query-error":undefined} placeholder="Search directions or skills…" className="w-full bg-white border rounded-xl p-3"/></label><button type="button" aria-pressed={shortlistedOnly} onClick={()=>setShortlistedOnly(v=>!v)} className="rounded-xl border px-4 py-3 text-sm font-semibold flex gap-2 items-center"><ListFilter size={16}/>{shortlistedOnly?"Show all directions":sessionOnly?"Show shortlist":"Show saved directions"} ({savedDirections.length})</button><button type="button" onClick={()=>compare?setCompare(false):startCompare()} className="rounded-xl border px-4 py-3 text-sm font-semibold">{compare?"Close comparison":"Compare any two"}</button></div>
  {queryIssue&&<p id="career-direction-query-error" role="alert" className="text-sm text-red-700">{queryIssue}</p>}
  <p className="text-xs text-slate-500" role="status">{visible.length} of {directions.length} directions shown. {sessionOnly?"Shortlist is temporary in this closed pilot.":saved.loaded?"Shared with your private Career Explorer list.":"Saved directions are not loaded yet."} Selecting a role requires profile confirmation.</p>
  {!sessionOnly&&<div className="flex flex-wrap items-center gap-2 text-sm">{saved.error&&<p role="alert">{saved.error}</p>}{saved.notice&&<p role="status">{saved.notice}</p>}<button type="button" disabled={saved.busy} onClick={saved.reload} className="rounded-xl border px-3 py-2">{saved.busy?"Loading or saving…":"Reload saved directions"}</button><Link to="/career-explorer" className="text-indigo-700 font-semibold">Manage all saved careers and reflections in Career Explorer</Link></div>}
  {compare&&<section aria-label="Compare career directions" className="rounded-2xl border border-violet-200 p-4 space-y-4"><h3 className="text-xl font-bold">Compare career directions</h3>{selected.length?<div className="grid gap-4 sm:grid-cols-2">{selected.map((direction,index)=><article key={index} className="rounded-2xl border border-[#ECEAF5] p-4 space-y-3"><label className="block text-sm font-semibold" htmlFor={"explore-role-"+index}>Direction {index+1}</label><select id={"explore-role-"+index} className="w-full rounded-xl border border-[#E5E0F6] p-2 bg-white" value={direction.title} onChange={e=>index===0?setFirst(e.target.value):setSecond(e.target.value)}>{directions.filter(d=>d.title===direction.title||d.title!==selected[1-index]?.title).map(d=><option key={d.title}>{d.title}</option>)}</select><Details direction={direction}/>{choose(direction)}</article>)}</div>:<p>No reviewed role comparisons available right now.</p>}</section>}
  <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3" aria-label="Career direction catalogue">{visible.map(direction=><article key={direction.title} className="rounded-2xl border border-[#ECEAF5] p-4 space-y-3 min-w-0">
   <div className="flex flex-wrap gap-2 justify-between items-start"><h3 className="text-lg font-bold">{direction.title}</h3>{!sessionOnly&&entryFor(direction.title)&&<span className="text-xs font-semibold">{EXPLORER_STATUSES[entryFor(direction.title).status]}</span>}<button type="button" aria-label={(shortlist.includes(direction.title)?"Remove ":"Shortlist ")+direction.title} aria-pressed={shortlist.includes(direction.title)} disabled={!sessionOnly&&(!saved.loaded||saved.busy||saved.conflict||!careerForTarget(direction.title))} onClick={()=>toggle(direction.title)} className="inline-flex items-center gap-1 text-xs rounded-lg border px-2 py-1.5 text-indigo-700 font-semibold"><Star size={14} fill={shortlist.includes(direction.title)?"currentColor":"none"}/>{shortlist.includes(direction.title)?"Shortlisted":"Shortlist"}</button></div>
   <Details direction={direction}/>{choose(direction)}
  </article>)}</div>
  {!queryIssue&&!visible.length&&<p role="status" className="text-sm text-gray-600">No matching directions. Clear the search or show all roles. Your career goal can be outside this catalogue.</p>}
  <div className="rounded-xl bg-[#F5F3F8] p-4"><h3 className="font-semibold">Your path can be outside this catalogue</h3><p className="text-sm mt-1">These are reviewed technical pathways, not every career. Students in any branch can keep their own goal or consider higher studies. CareerOS does not yet provide verified non-technical or university-admission roadmaps. Record projects, clarify interests and check official program or employer requirements independently. No aptitude test or employment prediction is made.</p></div>
  <Link to="/profile/edit" className="inline-flex items-center gap-2 rounded-xl border border-violet-200 text-indigo-700 py-3 px-5 font-semibold">Update my own goal when ready <ArrowRight size={17}/></Link>
 </section>;
}
