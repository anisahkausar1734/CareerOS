import {journeyTextError} from "../../utils/journeyInputs.js";
import {useEffect,useId,useRef,useState} from "react";
import {Link} from "react-router-dom";
import {ArrowRight,Bot,Sparkles,RotateCcw} from "lucide-react";
import {guidanceForSituation,personalQuestion,profileSummary,situationPrompts,SITUATION_LIMIT} from "../../utils/situationGuidance.js";
import LearningSequenceLinks from "../LearningSequenceLinks.jsx";
import {IS_HOSTED_BUILD} from "../../config/apiOrigin.js";
import "./NextStepCopilot.css";

const actionLabels={compare:"career exploration",profile:"profile",gap:"Skill Gap",project:"Portfolio",resume:"Resume Studio",prep:"Interview Prep",learn:"Learning Resources",roadmap:"Roadmap",study:"profile"};
export default function NextStepCopilot({profile,evidence,profileStatus,pending,onRefresh,showWorkspaceLink=false}){
 const id=useId(),sectionRef=useRef(null),previousStage=useRef("confirm");
 const [stage,setStage]=useState("confirm"),[situation,setSituation]=useState(""),[submitted,setSubmitted]=useState(null);
 const options={hosted:IS_HOSTED_BUILD,profileUnavailable:profileStatus!=null&&profileStatus!==404};
 const result=!profile&&profileStatus===undefined&&pending?null:!profile?guidanceForSituation(profile,evidence,options):submitted?guidanceForSituation(profile,evidence,options,submitted.text,submitted.intent):null;
 const first=result?.actions?.[0],support=result?.actions?.slice(1)||[];
 const question=personalQuestion(profile,evidence),summary=profileSummary(profile,evidence);
 const situationIssue=journeyTextError(situation,{label:"Situation",max:SITUATION_LIMIT,multiline:true});
 const choose=(intent,text="")=>{if(journeyTextError(text,{label:"Situation",max:SITUATION_LIMIT,multiline:true}))return;setSubmitted({text,intent});setStage("result")};
 const restart=()=>{setSubmitted(null);setSituation("");setStage("confirm")};
 const back=()=>{setSubmitted(null);setStage("question")};
 const clarify=stage==="result"&&result?.kind==="clarify";
 useEffect(()=>{if(previousStage.current!==stage){previousStage.current=stage;sectionRef.current?.querySelector("[data-copilot-step-title]")?.focus({preventScroll:true})}},[stage]);
 const ask=profile&&(stage==="question"||clarify);
 const showResult=!profile||stage==="result"&&!clarify;
 return <section ref={sectionRef} className="career-panel next-copilot" aria-labelledby={id+"-title"}>
   <div className="next-copilot-head"><span className="next-copilot-icon"><Bot size={27}/></span><div><p className="next-copilot-kicker"><Sparkles size={14}/> YOUR PERSONAL GUIDE</p><h2 id={id+"-title"}>Career Copilot · What should I do next?</h2><p>Let’s make your next step feel clear, one conversation at a time.</p></div>{showWorkspaceLink&&<Link to="/copilot?tab=guidance" className="next-copilot-outline">Open Career Copilot <ArrowRight size={14}/></Link>}</div>
   {profile&&<nav aria-label="Guidance steps" className="next-copilot-steps">{[["confirm","Your starting point"],["question","Your priority"],["result","Next steps"]].map(([key,label],i)=><span key={key} aria-current={stage===key?"step":undefined} className={stage===key?"active":""}>{i+1} · {label}</span>)}</nav>}
   {profile&&stage==="confirm"&&<div className="next-copilot-grid">
      <div className="next-copilot-result"><p className="next-copilot-kicker">WHAT I KNOW SO FAR</p><h3 tabIndex={-1} data-copilot-step-title>Here’s your starting point</h3><p>From your saved profile and available records. No missing detail is required to continue.</p><dl className="next-copilot-summary">{summary.map(([label,value])=><div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl>{pending&&<p className="next-copilot-small">Some records are still loading…</p>}</div>
      <div className="next-copilot-form"><h3>Does this sound like you?</h3><p>You can confirm what is already saved, update it if anything changed, or show your current next steps.</p><button type="button" className="next-copilot-primary" onClick={()=>setStage("question")}>That’s right, continue <ArrowRight size={15}/></button><Link className="next-copilot-outline" to="/profile/edit">Update my profile</Link><button type="button" className="next-copilot-outline" onClick={()=>choose("saved")}>Show my next steps</button></div>
   </div>}
   {ask&&<div className="next-copilot-grid">
      <div className="next-copilot-result" aria-live="polite"><p className="next-copilot-kicker">ONE QUESTION AT A TIME</p><h3 tabIndex={-1} data-copilot-step-title>{clarify?"Which priority matters most?":question.text}</h3><p>{clarify?result.message:"Tell me what feels important today, or pick a suggestion. Your answer does not change your saved profile."}</p>{!clarify&&question.interestHint&&<p>{question.interestHint}</p>}<div className="next-copilot-chips">{(clarify?situationPrompts:question.choices).map(prompt=><button type="button" key={prompt.id} onClick={()=>choose(prompt.id)}>{prompt.label}</button>)}</div><details><summary>More topics</summary><div className="next-copilot-chips mt-2">{situationPrompts.map(prompt=><button type="button" key={prompt.id} onClick={()=>choose(prompt.id)}>{prompt.label}</button>)}</div></details></div>
      <form onSubmit={e=>{e.preventDefault();choose(null,situation)}} className="next-copilot-form"><label htmlFor={id+"-situation"}>Describe your situation (optional)</label><textarea id={id+"-situation"} maxLength={SITUATION_LIMIT} aria-invalid={situationIssue?true:undefined} aria-describedby={situationIssue?id+"-situation-error":undefined} rows={3} value={situation} onChange={e=>setSituation(e.target.value)} placeholder="e.g. I'm in my first year and don't know where to start…"/>{situationIssue&&<p id={id+"-situation-error"} role="alert" className="text-sm text-red-700">{situationIssue}</p>}<div className="next-copilot-buttons"><button type="submit" disabled={!situation.trim()||!!situationIssue} className="next-copilot-primary">Guide me <ArrowRight size={15}/></button><button type="button" className="next-copilot-outline" onClick={()=>choose("saved")}>Use my current profile</button></div><p className="next-copilot-small">Local topic matching, not generative AI. {situation.length}/{SITUATION_LIMIT} · Text stays in this page only, never saved or sent. Avoid personal details.</p><button type="button" className="next-copilot-outline" onClick={restart}>Back to starting point</button></form>
   </div>}
   {showResult&&<div className="next-copilot-result" aria-live="polite" aria-atomic="true">
      {!result?<p role="status">Loading your profile and saved evidence…</p>:<>
      <p className="next-copilot-kicker">{result.kind==="pause"?"AT YOUR PACE":"RECOMMENDED NEXT STEP"}</p>
      {first?<><h3 tabIndex={-1} data-copilot-step-title>{first.title}</h3><p>{["pause","setup"].includes(result.kind)?result.message:first.reason}</p><Link className="next-copilot-primary" to={first.path}>Open {first.id==="opportunity"?(IS_HOSTED_BUILD?"Application Tracker":"opportunities"):actionLabels[first.id]||"next step"} <ArrowRight size={15}/></Link></>:<p>{result.message}</p>}
      {support.length>0&&<><h4>Supporting steps (optional)</h4><ul>{support.map(a=><li key={a.id}><Link to={a.path}>{a.title} <ArrowRight size={13}/></Link></li>)}</ul></>}
      {result.notes?.map(note=><p key={note} className="next-copilot-small">{note}</p>)}
      {profileStatus!=null&&profileStatus!==404&&<button type="button" className="next-copilot-outline" onClick={onRefresh}>Retry loading saved profile</button>}
      {pending&&profile&&<p className="next-copilot-small">Updating as saved evidence loads…</p>}
      {profile&&<div className="next-copilot-buttons"><button type="button" className="next-copilot-outline" onClick={back}>Back to question</button><button type="button" className="next-copilot-outline" onClick={restart}><RotateCcw size={14}/> Restart</button><button type="button" className="next-copilot-outline" onClick={onRefresh}>Refresh saved evidence</button></div>}
      </>}
   </div>}
   {profile&&!profile.exploring&&profile.dreamRole&&evidence.roadmap?.status!=="UNSUPPORTED_ROLE"&&evidence.skillGap?.analysisStatus!=="UNSUPPORTED_ROLE"&&<div className="mt-4"><LearningSequenceLinks current={result?.actions?.[0]?.id}/></div>}
   {showWorkspaceLink?<a className="next-copilot-browse" href="#home-workspace">Browse the dashboard instead <ArrowRight size={14}/></a>:<Link className="next-copilot-browse" to="/dashboard">Browse the dashboard instead <ArrowRight size={14}/></Link>}
 </section>
}
