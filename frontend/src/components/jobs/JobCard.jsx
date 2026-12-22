import {useState,useRef} from "react";
import axios from "axios";
import {API_ORIGIN} from "../../config/apiOrigin.js";
import { opportunityTime, safeApplyUrl } from "./opportunityUtils.js";
export default function JobCard({job}) {
  const link=safeApplyUrl(job.applyLink);
  const [saveState,setSaveState]=useState("");
  const saving=useRef(false);
  async function save(){
    if(saving.current)return;saving.current=true;setSaveState("Saving…");
    try{await axios.post(`${API_ORIGIN}/api/applications`,{company:job.company,role:job.title,status:"SAVED",listingId:job.id,listingUrl:link||null});setSaveState("Saved to your tracker");}
    catch(e){setSaveState(e.response?.status===409?"Already saved to your tracker":"Unable to save; retry.");}
    finally{saving.current=false;}
  }
  const roleTerms=Array.isArray(job.roleTerms)?job.roleTerms:[];
  const skillTerms=Array.isArray(job.declaredSkillTerms)?job.declaredSkillTerms:[];
  return <article className="career-panel bg-white rounded-2xl shadow hover:shadow-lg transition p-6">
    <h2 className="text-xl font-bold">{job.title}</h2>
    <p className="text-gray-600 mt-2">🏢 {job.company}</p>
    <p className="text-gray-600">📍 {job.location}</p>
    <p className="text-sm text-gray-600 mt-2">{job.employmentType || "Employment type unknown"}{job.remote===true?" · Remote":""}</p>
    {job.postedAt && <p className="text-sm text-gray-500">Posted {opportunityTime(job.postedAt)}</p>}
    <div className="mt-4 rounded-xl bg-indigo-50 p-4 text-sm text-indigo-950">
      <h3 className="font-semibold">Local title relevance</h3>
      {roleTerms.length>0&&<p className="mt-2">Career role terms: {roleTerms.join(", ")}</p>}
      {skillTerms.length>0&&<p className="mt-2">Declared skill terms in title: {skillTerms.join(", ")}</p>}
      {roleTerms.length===0&&skillTerms.length===0&&<p className="mt-2">No recognized title keyword overlap detected. This does not mean you are unqualified.</p>}
      <p className="mt-2 text-xs">Only literal title terms, not a hiring likelihood, skill assessment or eligibility check.</p>
    </div>
    <p className="text-xs text-gray-600 mt-4">Source: {job.source} · Publisher: {job.publisher || "Original listing"}. Check original posting for requirements, deadline and availability.</p>
    {link?<a href={link} target="_blank" rel="noopener noreferrer" className="block w-full mt-4 text-center bg-blue-600 text-white py-2 rounded-lg font-medium">View original listing ↗</a>:<p className="mt-4 text-sm text-gray-500">Original link unavailable</p>}
    <button type="button" onClick={save} disabled={saveState==="Saving…"||saveState==="Saved to your tracker"||saveState==="Already saved to your tracker"||!job.id} className="block w-full mt-3 text-center border border-violet-200 text-[#6B5CF6] py-2 rounded-lg font-medium disabled:opacity-60">Save to Application Tracker</button>
    {saveState&&<p role="status" className="mt-2 text-xs text-slate-600">{saveState}</p>}
    <p className="mt-2 text-xs text-slate-500">Saving only records this listing privately; it does not apply.</p>
  </article>;
}
