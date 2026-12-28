import {useState} from "react";
import {demoChecks,demoLink,updateDemoResult} from "../../../utils/demoValidation.js";
import {secondary,field} from "../../../components/private-records/RecordLayout.jsx";

/** Deliberately ephemeral: no external requests, API submissions or persisted data. */
export default function DemoValidation({liveUrl}){
 const [authorized,setAuthorized]=useState(false),[results,setResults]=useState({});
 const link=demoLink(liveUrl);
 const clear=()=>{setResults({});setAuthorized(false);};
 return <section className="rounded-2xl border border-[#ECEAF5] p-5 space-y-4" aria-labelledby="demo-validation-heading">
  <div className="space-y-2">
   <h3 id="demo-validation-heading" className="text-xl font-bold">Functionality &amp; Demo Validation</h3>
   <p className="text-sm text-slate-600">Static repository evidence cannot establish whether a project works. Use these optional manual checks to prepare a real demonstration. CareerOS does not launch, inspect or validate your demo.</p>
   <span className="project-evidence-chip project-evidence-chip--unknown">Independent runtime verification: not assessed</span>
  </div>
  <div className="rounded-xl border border-[#ECEAF5] bg-[#F8F7FD] p-4 space-y-2">
   {link?<><a className={secondary+" inline-flex"} href={link} target="_blank" rel="noopener noreferrer" referrerPolicy="no-referrer">Open saved demo ↗</a><p className="text-sm text-slate-600">Opening the demo leaves CareerOS. A saved HTTPS address is not proof the destination is safe or reachable. For a public third-party demo, view only; never submit data, probe or test it without permission.</p></>:<p className="text-sm text-slate-600">No valid public HTTPS demo link recorded. A local demonstration of your own project is equally useful.</p>}
   <label className="block font-semibold text-sm" htmlFor="demo-test-permission">Where can you safely test?</label>
   <select id="demo-test-permission" className={field} value={authorized?"authorized":"view"} onChange={e=>{setAuthorized(e.target.value==="authorized");setResults({});}}>
    <option value="view">View only / no authorized test environment</option>
    <option value="authorized">My own test instance or one I am authorized to test</option>
   </select>
   <p className="text-xs text-slate-600">Use only fictional test data in an authorized environment. Never enter real student data or secrets.</p>
  </div>
  <fieldset className="space-y-3" aria-describedby="demo-check-scope">
   <legend className="font-bold">Optional guided checks</legend>
   <p className="text-sm text-slate-600" id="demo-check-scope">Selections are your own observations, held only on this page until you leave or refresh. Not sent, saved, downloaded or used to grade the project. Choose an authorized test environment to record an outcome.</p>
   <div className="grid md:grid-cols-2 gap-3">{demoChecks.map(row=><article key={row.id} className="project-evidence-card project-evidence-card--conditional space-y-2 min-w-0">
    <h4 className="font-semibold">{row.title}</h4>
    <p className="text-sm text-slate-600">{row.guide}</p>
    <label className="block text-sm font-medium" htmlFor={"demo-check-"+row.id}>{row.title} — self-reported outcome</label>
    <select id={"demo-check-"+row.id} className={field} disabled={!authorized} value={results[row.id]||""} onChange={e=>setResults(old=>updateDemoResult(old,authorized,row.id,e.target.value))}>
     <option value="">Not tried / not recorded</option>{row.options.map(([value,label])=><option key={value} value={value}>{label}</option>)}
    </select>
   </article>)}</div>
  </fieldset>
  <p className="text-xs text-slate-600">To keep truthful results for later, write a short actual outcome and limitation in the existing project’s achievements / results field. Do not copy private data or credentials.</p><button type="button" className={secondary} onClick={clear}>Clear manual outcomes</button>
 </section>;
}
