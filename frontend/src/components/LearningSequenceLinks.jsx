import {Link} from "react-router-dom";
const steps=[["gap","Skill Gap Analysis","/skill-gap"],["roadmap","Career Roadmap","/roadmap"],["learn","Learning Resources","/resources"]];
export default function LearningSequenceLinks({current,onRoadmap,busy=false}){
 return <nav aria-label="Suggested learning sequence" className="career-panel rounded-xl border border-violet-200 bg-violet-50 p-4 text-sm space-y-2">
   <p className="font-semibold text-slate-800">Suggested learning sequence</p>
   <div className="flex flex-wrap items-center gap-x-3 gap-y-2">{steps.map(([id,label,path],i)=><span key={id} className="inline-flex items-center gap-2">{i>0&&<span aria-hidden="true">→</span>}{current===id?<span aria-current="step" className="font-bold text-[#6B5CF6]">{i+1}. {label}</span>:id==="roadmap"&&onRoadmap?<button type="button" disabled={busy} onClick={onRoadmap} className="font-semibold text-[#6B5CF6] underline underline-offset-2">{i+1}. {label}</button>:<Link className="font-semibold text-[#6B5CF6] underline underline-offset-2" to={path}>{i+1}. {label}</Link>}</span>)}</div>
   <p className="text-xs text-slate-600">{current==="gap"?(onRoadmap?"Review missing skills and learning order first; then open Roadmap to plan milestones. Continuing from your current report keeps it in your private learning plan.":"Review the starting point first, then open Roadmap to plan what to practise."):current==="roadmap"?"Turn the current gaps into milestones, then use Learning Resources to practise each topic at your pace.":"Review what is missing, plan the order, then practise using reviewed resources. You can open any feature directly."}</p>
 </nav>
}
