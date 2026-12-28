import {BookOpen,ExternalLink,ArrowRight} from "lucide-react";
import {Link} from "react-router-dom";
import {roadmapLearningHub} from "../utils/roadmapLearningHub.js";

export default function RoadmapLearningHub({plan,profile,profileLoading}){
 const hub=roadmapLearningHub(plan,profile?.weeklyHours);
 if(hub.status==="UNAVAILABLE"||profileLoading)return null;
 const path=hub.topic?"/resources?topic="+encodeURIComponent(hub.topic):"/resources";
 return <section className="career-panel skill-development-card space-y-3" aria-label="Learning Hub">
  <div className="flex gap-3 items-start"><span className="skill-development-icon"><BookOpen size={20}/></span><div><h2 className="text-xl font-bold">Learning Hub</h2><p className="skill-development-muted text-sm">Keep study and practice connected to your roadmap.</p></div></div>
  {hub.status==="COMPLETE"?<p className="skill-development-note text-sm">All current roadmap milestones are checked. Revisit any topic for optional practice; checks are not proof of mastery.</p>:hub.status==="PAUSED"?<p className="skill-development-note text-sm">You've recorded zero weekly study hours. Browse resources whenever you want; no new work is assigned.</p>:<>
   <div className="skill-development-note text-sm"><strong>Next unchecked milestone:</strong> {hub.milestone.title}. Based on the current saved order, not the week you are previewing.</div>
   {hub.options.length>0?<div className="grid sm:grid-cols-2 gap-3">{hub.options.map(option=><article key={option.url} className="skill-development-subcard space-y-2 min-w-0"><h3 className="font-semibold">{option.title}</h3><p className="text-sm">{option.reason}</p><p className="skill-development-muted text-xs">{option.access}</p><a className="skill-development-textlink inline-flex items-center gap-1" href={option.url} target="_blank" rel="noopener noreferrer">Open learning material <ExternalLink size={14}/><span className="sr-only"> (new tab): {option.title}</span></a></article>)}</div>:<p className="skill-development-muted text-sm">{hub.topic?"No focused source link for this topic yet. The library has its practice suggestion and optional topic search.":"No reviewed catalogue match for this milestone. Browse the library independently; no specific resource is assumed."}</p>}
   <p className="skill-development-muted text-xs">Optional study. Opening a link does not mark any milestone or record a skill. External pages open only when you choose them.</p>
  </>}
  <Link className="skill-development-secondary" to={path}>{hub.status==="NEXT"&&hub.topic?"Study this topic in Learning Resources":"Browse Learning Resources"} <ArrowRight size={16}/></Link>
 </section>;
}
