import {Sparkles,CheckCircle2,BookOpen,ArrowRight} from "lucide-react";
import {resumeStrengths} from "../utils/resumeStrengths.js";
const card="career-panel resume-review-panel resume-result-card",btn="resume-review-button";
function EvidenceCard({item,context=false}){return <article className={"resume-review-signal resume-strength-card"+(context?" is-context":"")}><div className="resume-strength-card-heading"><span className="resume-strength-icon">{context?<BookOpen size={18} aria-hidden="true"/>:<CheckCircle2 size={18} aria-hidden="true"/>}</span><div><small>{item.source}</small><h3>{item.title}</h3></div></div><p>{item.detail}</p><p><strong>Build on it:</strong> {item.next}</p></article>;}
export default function ResumeStrengths({data,view,model,personal,onTab}){
 const strengths=resumeStrengths(data,view,{personal,lens:model.lens});
 return <section className={card+" resume-strengths-panel"} aria-label="Strengths to build on">
  <div className="resume-strengths-welcome"><span className="resume-strength-icon"><Sparkles size={23} aria-hidden="true"/></span><div><h2>{strengths.hasEvidence?"Strengths to build on":"Start from the evidence you have"}</h2><p>{strengths.encouragement}</p></div></div>
  <p className="resume-review-muted">{strengths.scope}</p>
  {strengths.cards.length>0?<div className="resume-strength-grid">{strengths.cards.map(item=><EvidenceCard key={item.id} item={item}/>)}</div>:<div className="resume-review-signal"><strong>No meaningful positive wording cues were established yet.</strong><p>Check the original PDF and include one relevant, truthful contribution when you can. A sparse or unreadable document may hide experience that this review cannot assess.</p></div>}
  {strengths.context.length>0&&<><h3>Recorded context to build on (not verified PDF evidence)</h3><div className="resume-strength-grid">{strengths.context.map(item=><EvidenceCard key={item.id} item={item} context/>)}</div></>}
  <div className="resume-review-signal"><strong>Your next step for this opportunity</strong><p>{strengths.focus}</p><p className="resume-review-muted">{strengths.stage}</p><div className="resume-review-actions"><button type="button" className={btn} onClick={()=>onTab("interview")}>Practice explaining evidence <ArrowRight size={15} aria-hidden="true"/></button><button type="button" className={btn} onClick={()=>onTab("improvements")}>See focused improvements <ArrowRight size={15} aria-hidden="true"/></button></div></div>
 </section>;
}
