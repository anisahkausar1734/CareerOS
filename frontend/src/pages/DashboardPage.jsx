import {Link,useLocation,useNavigate} from "react-router-dom";
import {ArrowRight,ArrowUpRight,BookOpen,Briefcase,Compass,FileText,FolderGit2,Map,Target,RefreshCw,TrendingUp,Brain,BarChart3,ShieldCheck,Sparkles,SquarePen,Clock,Mic,ClipboardList} from "lucide-react";
import JourneyArt from "../components/dashboard/JourneyArt";
import {getIdentity} from "../services/session.js";
import {IS_HOSTED_BUILD} from "../config/apiOrigin.js";
import NextStepCopilot from "../components/dashboard/NextStepCopilot.jsx";
import {usePlanEvidence} from "../hooks/usePlanEvidence.js";
import {yearAwarePlan} from "../utils/yearAwarePlan.js";
import {dashboardJourney} from "../utils/dashboardPresentation.js";
import "./DashboardHome.css";

const groups=[
 ["My Plan",Map,"purple","Turn your career goal into a practical learning plan.",[["Skill Gap","/skill-gap"],["Roadmap","/roadmap"],["Learning resources","/resources"]]],
 ["Portfolio",FolderGit2,"blue","Document projects and explore public repository evidence.",[["My projects","/projects"],[IS_HOSTED_BUILD?"GitHub evidence (disabled)":"GitHub evidence","/project-intelligence"]]],
 ["Resume Studio",FileText,"amber","Review your résumé and prepare with a document checklist.",[[IS_HOSTED_BUILD?"Resume Center (upload disabled)":"Resume Center","/resume-center"],["ATS preparation","/ats"],["Resume Refinement","/resume-refinement"]]],
 ["Opportunities",Briefcase,"green","Explore openings and track your applications privately.",[[IS_HOSTED_BUILD?"Internships (search disabled)":"Internships","/internships"],[IS_HOSTED_BUILD?"Jobs (search disabled)":"Jobs","/jobs"],["Internship analyzer","/internship-analyzer"],["Application tracker","/application-tracker"]]],
 ["Prepare",Mic,"teal","Practice real, role-specific interview questions.",[["Interview practice","/interview-prep"]]],
 ["Guidance",Brain,"purple","Get practical guidance and review your career evidence.",[["Career Copilot","/copilot"],["Career Progress","/progress"]]]
];
const journeyIcons=[Compass,Target,BookOpen,FileText,Briefcase,TrendingUp];
const actionIcons={compare:Compass,profile:SquarePen,learn:BookOpen,project:FolderGit2,resume:FileText,prep:Mic,opportunity:Briefcase,gap:Target,roadmap:Map};
const values=[[Target,"Personalized","Your goal & year","purple"],[Clock,"At your pace","Your available time","blue"],[BarChart3,"Evidence-led","Real private records","purple"],[BookOpen,"Practical learning","Small next steps","amber"],[ShieldCheck,"Private by design","Your own account","green"]];
const duration=a=>a?.minutes>0?"~"+a.minutes+" min":"Optional • no time scheduled";
function IconBadge({Icon,tone="purple",size=19}){return <span className={"home-icon home-"+tone}><Icon size={size} strokeWidth={1.9}/></span>}
export default function DashboardPage(){
 const email=getIdentity("email");
 const location=useLocation(),navigate=useNavigate();
 const {state,evidence,pending,refresh}=usePlanEvidence(email);
 const profile=state.profile?.data;
 const plan=yearAwarePlan(profile,evidence,{hosted:IS_HOSTED_BUILD}),next=plan?.actions?.[0];
 const roadmap=state.roadmap?.data;
 const missing=Object.keys(state).filter(k=>k!=="profile"&&state[k]?.error);
 const journey=dashboardJourney(profile,plan,evidence,{hosted:IS_HOSTED_BUILD});
 const firstName=(profile?.fullName||getIdentity("fullName")||"student").trim().split(/\s+/)[0];
 const goal=plan?.goal||"Choose your direction";
 const stage=plan?.year==="Unknown"?"Year not specified":plan?.year||"Not set";
 const count=array=>Array.isArray(array)?array.length:"—";
 const readyRoadmap=roadmap?.status==="READY"&&!plan?.exploring&&Array.isArray(roadmap.milestones);
 return <><main className="home-shell lg:ml-[240px]">

 <div className="home-content">
 <header className="home-hero">
 <JourneyArt/>
 <div className="home-hero-copy"><span className="home-welcome"><Sparkles size={13}/> Your Career Journey Starts Here</span>
 <h1>Welcome, <span>{firstName}</span> <span aria-hidden="true">👋</span></h1>
 <h2>{plan?.exploring?"Let's discover a direction that feels right.":plan?"Let's build your journey towards ":"Let's build your career journey."}{plan&&!plan.exploring&&<strong>{goal}</strong>}</h2>
 <p>{plan?"Your journey is unique. Take small, practical steps based on your year, interests and the time you have.":"Choose your interests and academic year to start; no résumé or final role is required."}</p>
 {next&&<div className="home-recommended"><IconBadge Icon={actionIcons[next.id]||Compass} size={16}/><div><small>Recommended next step</small><b>{next.title}</b></div></div>}
 <div className="home-buttons">{next?<Link className="home-primary" to={next.path}>Start your next action <ArrowRight size={16}/></Link>:<Link className="home-primary" to={profile?"/profile/edit":"/profile-setup"}>Set up my plan <ArrowRight size={16}/></Link>}
 <Link className="home-secondary" to={profile?"/profile/edit":"/profile-setup"}><SquarePen size={15}/> {profile?"Update my plan":"Profile setup"}</Link>
 {plan&&<a href="#home-actions" className="home-browse">Browse dashboard <ArrowRight size={13}/></a>}</div>
 </div>
 <aside className="home-snapshot"><div className="home-snapshot-heading"><h3>Your Snapshot</h3><BarChart3 size={16}/></div>
 <dl><div><dt>Career goal</dt><dd>{goal}</dd></div><div><dt>Academic year</dt><dd>{stage}</dd></div><div><dt>Year focus</dt><dd><span className="home-stage"><Compass size={12}/>{plan?.stage||"Start with your profile"}</span></dd></div><div><dt>Weekly study time</dt><dd>{plan?.hours==null?"Flexible":plan.hours+" h / week"}</dd></div>{next&&<div><dt>Next step</dt><dd><Link to={next.path}>{next.title}</Link></dd><span className="home-duration"><Clock size={12}/>{duration(next)}</span></div>}</dl>
 </aside>
 </header>
 <NextStepCopilot key={email} profile={profile} evidence={evidence} profileStatus={state.profile?.error} pending={pending} onRefresh={refresh} showWorkspaceLink/>
 {location.state?.offerEvidence&&<section className="home-panel" aria-label="Optional onboarding evidence"><h2 className="home-heading">Have work to share? Add it anytime.</h2><p className="home-subtitle">Your plan is saved. Projects and a résumé are optional; record what you actually built or wrote. No skill is inferred automatically.</p><div className="home-buttons"><Link className="home-primary" to="/projects">Add a private project <ArrowRight size={14}/></Link><Link className="home-secondary" to={IS_HOSTED_BUILD?"/resume-refinement":"/resume-center"}>{IS_HOSTED_BUILD?"Draft a fictional résumé":"Add or review a résumé"} <ArrowRight size={14}/></Link><button className="home-text-link" onClick={()=>navigate("/dashboard",{replace:true,state:null})}>Skip for now</button></div></section>}
 <section aria-label="CareerOS guiding principles" className="home-values">{values.map(([Icon,title,subtitle,tone])=><div key={title}><IconBadge Icon={Icon} tone={tone}/><span><b>{title}</b><small>{subtitle}</small></span></div>)}</section>
 {!state.profile&&<p role="status" className="home-panel">Loading your private plan…</p>}
 {state.profile?.error===404&&<section className="home-panel"><h2 className="home-heading">Start with your own goals</h2><p className="home-subtitle">Set your year, interests and availability. Explore without choosing a role or uploading a résumé.</p><Link className="home-text-link" to="/profile-setup">Set up my plan <ArrowRight size={15}/></Link></section>}
 {state.profile?.error&&state.profile.error!==404&&<p role="alert" className="home-panel">Could not load your private profile. <button className="home-text-link" onClick={refresh}>Retry</button></p>}
 {plan&&<section id="home-actions" className="home-section"><div className="home-section-header"><div><p className="home-kicker">Today / This week</p><h2 className="home-heading">Your next 3 actions</h2><p className="home-subtitle">Suggested from your year, goal, time and private records. Not a readiness score.</p></div><button onClick={refresh} className="home-text-link"><RefreshCw size={15}/> Refresh</button></div>
 {plan.hours===0&&<p className="home-note">You have no study time set this week. Revisit these optional ideas when you're ready.</p>}
 {pending&&<p role="status" className="home-subtitle">Updating suggestions as your records load…</p>}{missing.length>0&&<p role="status" className="home-note">Some records could not load ({missing.join(", ")}). Suggestions use available information only.</p>}
 <div className="home-action-grid">{plan.actions.map((a,i)=><article key={a.id} className={"home-panel home-action"+(i===0?" home-priority":"")}>
 <div className="home-action-top"><IconBadge Icon={actionIcons[a.id]||Compass}/><span className="home-action-rank">{i+1===1?"Start here":"Step "+(i+1)}</span></div><h3>{a.title}</h3><p>{a.reason}</p><div className="home-action-footer"><span className="home-duration"><Clock size={13}/>{duration(a)}</span><Link to={a.path} className="home-text-link">Open <ArrowRight size={15}/></Link></div>
 </article>)}</div></section>}
 <section className="home-section"><div className="home-section-header"><div><h2 className="home-heading">Where are you in your career journey?</h2><p className="home-subtitle">Explore any stage. Your year guides suggestions, not access.</p></div></div>
 <div className="home-journey-grid">{journey.map((s,i)=><article key={s.title} className={"home-journey home-panel"+(s.suggested?" home-priority":"")}><span className={"home-number home-"+s.tone}>{i+1}</span><IconBadge Icon={journeyIcons[i]} tone={s.tone} size={21}/><h3>{s.title}</h3><p>{s.description}</p><span className={"home-journey-status home-"+s.tone}>{s.status}</span><Link to={(!profile&&i===0)?"/profile-setup":s.path} className={"home-journey-link "+(s.suggested?"home-journey-active":"")}>{s.suggested?"Suggested":"Explore"} <ArrowRight size={12}/></Link></article>)}</div></section>
 <section className="home-section"><div className="home-section-header"><div><h2 className="home-heading">What CareerOS can do for you</h2><p className="home-subtitle">Your workspace, organized around the next steps in your journey.</p></div><Link className="home-text-link" to="/copilot?tab=insights">Copilot insights <ArrowRight size={15}/></Link></div>
 <div className="home-feature-grid">{groups.map(([name,Icon,tone,description,links])=><article className="home-panel home-feature" key={name}><div><IconBadge Icon={Icon} tone={tone}/><h3>{name}</h3></div><p>{description}</p><ul>{links.map(([label,path])=><li key={path}><Link to={path}>{label} <ArrowUpRight size={12}/></Link></li>)}</ul></article>)}</div></section>
 {plan&&<section className="home-section"><div className="home-section-header"><div><h2 className="home-heading">Your Career Snapshot</h2><p className="home-subtitle">Your own records and self-reported progress, not hiring predictions.</p></div><Link className="home-text-link" to="/copilot?tab=insights">View detailed evidence <ArrowRight size={15}/></Link></div>
 <div className="home-evidence-grid">
 <article className="home-panel home-evidence"><IconBadge Icon={Map}/><h3>Roadmap progress</h3>{readyRoadmap?<><b>{roadmap.completedCount} / {roadmap.milestones.length}</b><progress aria-label="Checked roadmap milestones" value={roadmap.completedCount} max={roadmap.milestones.length||1}/><p>Self-reported milestones, not verified skills.</p></>:<><b className="home-evidence-small">{plan.exploring?"Exploring":state.roadmap?.error?"Not loaded":roadmap?"Role plan not ready":"Loading…"}</b><p>Choose a supported role when ready.</p></>}<Link className="home-text-link" to={plan.exploring?"/roadmap?view=explore":"/roadmap"}>{plan.exploring?"Explore roles":"Open roadmap"} <ArrowRight size={13}/></Link></article>
 {[[Target,"Declared skills",Array.isArray(profile.skills)?profile.skills.length:0,"Skills you entered", "/profile/edit","purple"],[FolderGit2,"Private projects",count(state.projects?.data),"Your documented work","/projects","green"],[ClipboardList,"Tracked opportunities",count(state.applications?.data),"Tracked, not applications sent","/application-tracker","amber"],[FileText,"Résumé",profile.hasResume?"Uploaded":"Optional","Your document, your choice","/resume-center","blue"]].map(([Icon,label,value,desc,path,tone])=><article className="home-panel home-evidence" key={label}><IconBadge Icon={Icon} tone={tone}/><h3>{label}</h3><b>{value}</b><p>{desc}</p><Link to={path} className="home-text-link">View <ArrowRight size={13}/></Link></article>)}</div>
 </section>}
 </div></main></>;
}
