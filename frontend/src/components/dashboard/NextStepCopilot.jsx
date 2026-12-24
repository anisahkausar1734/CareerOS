import {useId,useState} from "react";
import {Link} from "react-router-dom";
import {ArrowRight,Bot,Sparkles} from "lucide-react";
import {guidanceForSituation,situationPrompts,SITUATION_LIMIT} from "../../utils/situationGuidance.js";
import {IS_HOSTED_BUILD} from "../../config/apiOrigin.js";
import "./NextStepCopilot.css";

export default function NextStepCopilot({profile,evidence,profileStatus,pending,onRefresh,showWorkspaceLink=false}){
 const id=useId();
 const [situation,setSituation]=useState(""),[submitted,setSubmitted]=useState({text:"",intent:"saved"});
 const result=!profile&&profileStatus===undefined&&pending?null:guidanceForSituation(profile,evidence,{hosted:IS_HOSTED_BUILD,profileUnavailable:profileStatus!=null&&profileStatus!==404},submitted.text,submitted.intent);
 const first=result?.actions?.[0],support=result?.actions?.slice(1)||[];
 function submit(e){e.preventDefault();setSubmitted({text:situation,intent:null});}
 return <section className="career-panel next-copilot" aria-labelledby={id+"-title"}>
   <div className="next-copilot-head"><span className="next-copilot-icon"><Bot size={27}/></span><div><p className="next-copilot-kicker"><Sparkles size={14}/> YOUR PERSONAL GUIDE</p><h2 id={id+"-title"}>Career Copilot · What should I do next?</h2><p>Tell me where you are right now, or let your saved career plan guide you.</p></div>{showWorkspaceLink&&<Link to="/copilot?tab=guidance" className="next-copilot-outline">Open Career Copilot <ArrowRight size={14}/></Link>}</div>
   <div className="next-copilot-grid">
    <form onSubmit={submit} className="next-copilot-form">
      <label htmlFor={id+"-situation"}>Describe your situation (optional)</label>
      <textarea id={id+"-situation"} maxLength={SITUATION_LIMIT} rows={3} value={situation} onChange={e=>setSituation(e.target.value)} placeholder="e.g. I'm in my third year and want to find an internship…"/>
      <div className="next-copilot-buttons"><button type="submit" disabled={!situation.trim()} className="next-copilot-primary">Guide me <ArrowRight size={15}/></button><button type="button" className="next-copilot-outline" onClick={()=>{setSituation("");setSubmitted({text:"",intent:"saved"})}}>Use my saved plan</button></div>
      <p className="next-copilot-small">Local topic matching, not generative AI. {situation.length}/{SITUATION_LIMIT} · This text stays in this page and is not saved or sent. Avoid personal details.</p>
      <p className="next-copilot-label">Or choose a topic</p>
      <div className="next-copilot-chips">{situationPrompts.map(prompt=><button type="button" key={prompt.id} aria-pressed={submitted.intent===prompt.id} onClick={()=>setSubmitted({text:"",intent:prompt.id})}>{prompt.label}</button>)}</div>
    </form>
    <div className="next-copilot-result" aria-live="polite" aria-atomic="true">
      {!result?<p role="status">Loading your profile and saved evidence…</p>:<>
      <p className="next-copilot-kicker">{first?(result.kind==="pause"?"AT YOUR PACE":"RECOMMENDED NEXT STEP"):"LET'S CLARIFY"}</p>
      {first?<><h3>{first.title}</h3><p>{["pause","setup"].includes(result.kind)?result.message:first.reason}</p><Link className="next-copilot-primary" to={first.path}>Open {first.id==="compare"?"role exploration":first.id==="profile"?"profile":first.id==="gap"?"Skill Gap":first.id==="project"?"Portfolio":first.id==="resume"?"Resume Studio":first.id==="opportunity"?(IS_HOSTED_BUILD?"Application Tracker":"opportunities"):first.id==="prep"?"Interview Prep":first.id==="learn"?"Learning Resources":"Roadmap"} <ArrowRight size={15}/></Link></>:<><h3>Which priority matters most?</h3><p>{result.message}</p></>}
      {support.length>0&&<><h4>Two supporting steps</h4><ul>{support.map(a=><li key={a.id}><Link to={a.path}>{a.title} <ArrowRight size={13}/></Link></li>)}</ul></>}
      {result.notes?.map(note=><p key={note} className="next-copilot-small">{note}</p>)}
      {profileStatus!=null&&profileStatus!==404&&<button type="button" className="next-copilot-outline" onClick={onRefresh}>Retry loading saved profile</button>}
      {pending&&profile&&<p className="next-copilot-small">Updating as saved evidence loads…</p>}
      </>}
    </div>
   </div>
 </section>
}
