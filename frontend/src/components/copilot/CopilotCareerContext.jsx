import {useState} from "react";
import {Link} from "react-router-dom";
import {UserRound,Target,Clock3,FolderKanban,FileText,Pencil,RefreshCw,GraduationCap} from "lucide-react";
import {copilotCareerContext} from "../../utils/copilotGuidedPlan.js";
function Stat({icon:Icon,label,value}){return <div className="copilot-context-stat"><Icon size={18}/><div><span>{label}</span><strong>{value}</strong></div></div>;}
export default function CopilotCareerContext({profile,evidence,pending,profileError,onRefresh,compact=false}){
 const [expanded,setExpanded]=useState(false);
 const c=copilotCareerContext(profile,evidence),skills=c.skills,role=c.role||"Finding my career direction";
 const academics=[c.branch,c.year,c.graduationYear?"Class of "+c.graduationYear:""].filter(Boolean);
 const resume={AVAILABLE:"Available",TEXT_UNAVAILABLE:"Saved · text unreadable",NOT_RECORDED:"Not yet added",UNAVAILABLE:"Not confirmed"}[c.resume]||"Not confirmed";
 const content=<><div className="copilot-context-head"><span className="copilot-context-avatar"><GraduationCap size={23}/></span><div><p className="copilot-subtitle">{profile?c.name?"Welcome, "+c.name:"Your saved career profile":pending?"Loading your profile…":"Profile not available"}</p><h3>{profile?role:"Start with what you know"}</h3>{academics.length>0&&<p className="copilot-subtitle">{academics.join(" · ")}</p>}</div><Link className="copilot-soft-action" to="/profile/edit"><Pencil size={14}/> Edit profile</Link><button className="copilot-soft-action" type="button" disabled={pending} onClick={onRefresh}><RefreshCw size={14}/> Refresh context</button></div>{profileError&&profileError!==404&&<p className="copilot-subtitle" role="status">Some profile information could not be loaded. You can still choose a priority or retry.</p>}<div className="copilot-context-grid">
 <Stat icon={Target} label="Current goal" value={profile?c.goal:"Not recorded"}/>
 <Stat icon={Clock3} label="Available time" value={Number.isInteger(c.weeklyHours)?c.weeklyHours+" hours/week":"Not specified"}/>
 <Stat icon={FolderKanban} label="Project portfolio" value={c.projects!==null?c.projects+" "+(c.projects===1?"project":"projects"):"Not loaded"}/>
 <Stat icon={FileText} label="Resume status" value={resume}/>
 </div><div className="copilot-context-skills"><strong>Recorded technical skills</strong>{skills.length>0?<div className="copilot-chips">{(expanded?skills:skills.slice(0,6)).map(skill=><span key={skill}>{skill}</span>)}{skills.length>6&&<button type="button" onClick={()=>setExpanded(x=>!x)} aria-expanded={expanded}>{expanded?"Show fewer":"+"+(skills.length-6)+" more"}</button>}</div>:<p className="copilot-subtitle">No skills recorded{pending?" yet loaded":""}. Add them when useful, not as a condition to continue.</p>}</div>{pending&&<p className="copilot-subtitle" role="status">Some related records are still loading.</p>}</>;
 return compact?<section className="career-panel copilot-card copilot-context" aria-label="Your Career Context"><details className="career-clarity-stack"><summary className="copilot-context-summary"><UserRound size={19}/> Your Career Context <span className="copilot-subtitle">Expand to review</span></summary>{content}</details></section>:<section className="career-panel copilot-card copilot-context" aria-label="Your Career Context"><h2><UserRound size={20}/> Your Career Context</h2><p className="copilot-subtitle">Career Copilot uses available CareerOS records to personalize guidance.</p>{content}</section>;
}
