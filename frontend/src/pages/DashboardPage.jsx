import AiFeatureLink from "../components/copilot/AiFeatureLink.jsx";
import {interviewPrepPath} from "../utils/interviewHandoff.js";
import {Link,useNavigate} from "react-router-dom";
import {useEffect,useState,useSyncExternalStore} from "react";
import {ArrowRight,ArrowUp,ArrowUpRight,ChevronRight,GraduationCap,Flag,BookOpen,Briefcase,Compass,FileText,FolderGit2,Map,Target,RefreshCw,TrendingUp,Brain,BarChart3,ShieldCheck,Sparkles,SquarePen,Clock,Mic,ClipboardList} from "lucide-react";
import {getAccount,getIdentity,subscribeAccount} from "../services/session.js";
import {initialStudentPlanName} from "../utils/profileSetupName.js";
import {getProfileDisplayName} from "../services/profileDisplayName.js";
import {hasInitialHomeWelcome,consumeInitialHomeWelcome} from "../utils/initialHomeWelcome.js";
import {getOpportunitySessionRevision} from "../utils/opportunityHandoff.js";
import {questionInputError} from "../utils/journeyInputs.js";
import {stageHomeCopilotQuestion} from "../utils/homeCopilotHandoff.js";
import {IS_HOSTED_BUILD,hostedFeatureUnavailable} from "../config/apiOrigin.js";
import {usePlanEvidence} from "../hooks/usePlanEvidence.js";
import {profileGoals,nextGoalLabel,goalShortcut} from "../utils/nextGoals.js";
import {yearAwarePlan,resumePresence} from "../utils/yearAwarePlan.js";
import {dashboardJourney} from "../utils/dashboardPresentation.js";
import {trackerReminderEvents} from "../utils/applicationTracker.js";
import "./DashboardHome.css";

const groups=()=>[
 ["My Plan",Map,"purple","Turn your career goal into a practical learning plan.",[["Career Explorer","/career-explorer"],["Skill Gap","/skill-gap"],["Roadmap","/roadmap"],["Learning resources","/resources"]]],
 ["Portfolio",FolderGit2,"blue","Document projects and explore public repository evidence.",[["My projects","/projects"],[hostedFeatureUnavailable("provider-github")?"GitHub evidence (disabled)":"GitHub evidence","/project-intelligence"]]],
 ["Resume Studio",FileText,"amber","Review your resume and prepare with a document checklist.",[[hostedFeatureUnavailable("resume-private")?"Resume Center (upload disabled)":"Resume Center","/resume-center"],["Resume Refinement","/resume-refinement"]]],
 ["Opportunities",Briefcase,"green","Explore openings and track your applications privately.",[[hostedFeatureUnavailable("provider-jsearch")?"Internships (search disabled)":"Internships","/internships"],[hostedFeatureUnavailable("provider-jsearch")?"Jobs (search disabled)":"Jobs","/jobs"],["Analyze an opportunity","/internships?mode=analyze"],["Application tracker","/application-tracker"]]],
 ["Prepare",Mic,"teal","Practice real, role-specific interview questions.",[["Interview practice","/interview-prep"]]],
 ["Guidance",Brain,"purple","Get practical guidance and review your career evidence.",[["Career Copilot","/copilot"],["Career Progress","/progress"]]]
];
const journeyIcons=[Compass,Target,BookOpen,FileText,Briefcase,TrendingUp];
const actionIcons={compare:Compass,profile:SquarePen,learn:BookOpen,project:FolderGit2,resume:FileText,prep:Mic,opportunity:Briefcase,gap:Target,roadmap:Map,study:BookOpen};
const values=[[Target,"Personalized","Your goal & year","purple"],[Clock,"At your pace","Your available time","blue"],[BarChart3,"Evidence-led","Real private records","purple"],[BookOpen,"Practical learning","Small next steps","amber"],[ShieldCheck,"Private by design","Your own account","green"]];
const duration=a=>a?.minutes>0?"~"+a.minutes+" min":"Optional • no time scheduled";
const nextLabels={compare:"Explore career paths",profile:"Update profile",learn:"Open learning resources",project:"Open portfolio",resume:"Open Resume Center",prep:"Practice interviews",opportunity:"Explore opportunities",gap:"Review skill gaps",roadmap:"Continue roadmap",study:"Review your direction"};
const nextActionLabel=a=>a?.path==="/resume-center?view=builder"?"Create Resume":a?.path==="/resume-refinement"?"Open Resume Refinement":a?.path==="/application-tracker"?"Open Application Tracker":nextLabels[a?.id]||"Open next step";
function IconBadge({Icon,tone="purple",size=19}){return <span className={"home-icon home-"+tone}><Icon size={size} strokeWidth={1.9}/></span>}
function HomeCopilotComposer({plan}){
 const navigate=useNavigate(),[question,setQuestion]=useState(""),[error,setError]=useState("");
 const issue=question?questionInputError(question):"";
 const starters=plan?.exploring?["How strong is my profile?","What should I learn next?","How can my learning plan help me explore career paths?"]:plan?.year==="4th Year"?["How should I track my applications?","What should I learn next?","How can I practice interviews?"]:["How should I prepare for internships?","What should I learn next?","What is my roadmap?"];
 function openQuestion(value){const validation=questionInputError(value);if(validation){setError(validation);return;}const id=stageHomeCopilotQuestion(getAccount(),value);if(!id){setError("Could not open this question. Refresh your session and try again.");return;}navigate("/copilot?tab=guidance&mode=conversation",{state:{homeCopilotDraftId:id}});}
 return <section className="home-copilot-card" aria-labelledby="home-copilot-title"><header className="home-copilot-header"><span className="home-copilot-symbol"><Sparkles size={25}/></span><div><h2 id="home-copilot-title">Career Copilot</h2><p>Your personal career guide</p></div><Link aria-label="Open Career Copilot" className="home-copilot-open-icon" to="/copilot?tab=guidance&mode=conversation"><ArrowUpRight size={17}/></Link></header><div className="home-copilot-intro"><h3>Uncertain about what's next?</h3><p>Let's make sense of your options, find your priorities and work out your next move together.</p></div>
 <form className="home-copilot-form" onSubmit={e=>{e.preventDefault();openQuestion(question);}}><label htmlFor="home-copilot-question" className="sr-only">Ask anything about your career</label><div className="home-copilot-input"><input id="home-copilot-question" value={question} maxLength={500} placeholder="Ask anything about your career..." aria-invalid={Boolean(issue||error)} aria-describedby={issue||error?"home-copilot-input-error":undefined} onChange={e=>{setQuestion(e.target.value);setError("");}}/><button type="submit" aria-label="Open question in Copilot" disabled={!question.trim()||Boolean(issue)}><ArrowUp size={20}/></button></div>{(issue||error)&&<p id="home-copilot-input-error" role="alert" className="home-copilot-error">{issue||error}</p>}</form>
 <div className="home-copilot-starters"><p>Not sure what to ask?</p><div>{starters.map(prompt=><button type="button" key={prompt} onClick={()=>openQuestion(prompt)}>{prompt} <ArrowUpRight size={13}/></button>)}</div></div>
 <footer className="home-copilot-footer"><p><ShieldCheck size={16}/> Review your question in Copilot before asking.</p><div><AiFeatureLink feature="HOME" className="home-copilot-ai-link">Optional AI next-step guidance</AiFeatureLink><Link className="home-copilot-footer-link" to="/copilot?tab=guidance&mode=conversation">Open Copilot <ArrowRight size={14}/></Link></div></footer>
 </section>;
}
function DashboardWorkspace(){
 const account=getAccount(),email=getIdentity("email");
 const [firstWelcome]=useState(()=>hasInitialHomeWelcome(account));
 useEffect(()=>{if(firstWelcome)consumeInitialHomeWelcome(account);},[account,firstWelcome]);
 const {state,evidence,pending,refresh}=usePlanEvidence(email);
 const profile=state.profile?.data;
 const plan=yearAwarePlan(profile,evidence,{hosted:IS_HOSTED_BUILD}),next=plan?.actions?.[0];
 const roadmap=state.roadmap?.data;
 const missing=Object.keys(state).filter(k=>k!=="profile"&&state[k]?.error);
 const journey=dashboardJourney(profile,plan,evidence,{hosted:IS_HOSTED_BUILD});
 const firstName=(profile?.fullName||getProfileDisplayName()||initialStudentPlanName(getIdentity("fullName"))||"").trim().split(/\s+/)[0];
 const stage=plan?.year==="Unknown"?"Year not specified":plan?.year||"Not set";
 const count=array=>Array.isArray(array)?array.length:"—";
 const upcoming=Array.isArray(state.applications?.data)?trackerReminderEvents(state.applications.data).filter(e=>e.urgency==="overdue"||e.urgency==="today"||e.reminderEligible).slice(0,3):[];
 const readyRoadmap=roadmap?.status==="READY"&&!plan?.exploring&&Array.isArray(roadmap.milestones);
 return <><main className="home-shell lg:ml-[240px]">

 <div className="home-content">
 <header className="home-hero home-hero-modern">
 <div className="home-hero-intro"><span className="home-workspace-kicker">Your Career Workspace</span>
 <h1>{firstWelcome?"Welcome":"Welcome back"}{firstName?<>, <span>{firstName}</span>.</>:"."}</h1>
 <p>You don't need to figure everything out today. Just take the next meaningful step.</p>
 <div className="home-inline-context"><span><GraduationCap size={17}/>{[stage,profile?.branch?.trim()].filter(Boolean).join(" · ")}</span><span><Target size={16}/>{plan?.goal||"Direction not selected"}</span><span><Clock size={16}/>{plan?.hours==null?"Time not specified":plan.hours+" hrs/week"}</span></div></div>
 <section className="home-next-card" aria-label="Your next step"><div className="home-next-header"><strong><Compass size={19}/> Your next step</strong>{next&&<span className="home-next-duration"><Clock size={13}/>{duration(next)}</span>}</div>
 {next?<><h2>{next.title}.</h2><p>{next.reason}</p><div className="home-next-actions"><Link className="home-next-primary" aria-label={"Start your next action: "+(nextActionLabel(next))} to={next.path}>{nextActionLabel(next)} <ArrowRight size={16}/></Link><a className="home-next-secondary" href="#home-actions">View my plan</a></div></>:pending&&!state.profile?<><h2>Finding your next step…</h2><p>Loading your saved career context.</p></>:state.profile?.error&&state.profile.error!==404?<><h2>Let's check your saved context.</h2><p>Your private profile could not be loaded yet.</p><div className="home-next-actions"><button type="button" className="home-next-primary" onClick={refresh}>Retry profile <RefreshCw size={15}/></button></div></>:<><h2>Start with your own goals.</h2><p>Choose your academic year, interests and starting direction. A target role or Resume is not required.</p><div className="home-next-actions"><Link className="home-next-primary" to={profile?"/profile/edit":"/profile-setup"}>Set up my plan <ArrowRight size={16}/></Link></div></>}
 </section>
 <Link className="home-current-goal" to={profile?"/profile/edit":"/profile-setup"}><Flag size={18}/><span>Main goal <strong>{plan?.nextGoal||"Not selected"}</strong></span><ChevronRight size={18} className="home-current-chevron"/></Link>
 {profileGoals(profile).length>1&&<section className="home-secondary-goals" aria-label="Other selected goals"><span>Also working on</span><div>{profileGoals(profile).slice(1).map(id=><Link to={goalShortcut(id)} key={id}>{nextGoalLabel(id)} <ArrowRight size={14}/></Link>)}</div></section>}
 </header>
 <HomeCopilotComposer plan={plan}/>

 {upcoming.length>0&&<section aria-label="Application priorities" className="home-panel home-section"><div className="home-section-header"><div><h2 className="home-heading">Application priorities</h2><p className="home-subtitle">Recorded dates due now or inside your reminder window. No notifications are scheduled.</p></div><Link className="home-text-link" to="/application-tracker">Open tracker <ArrowRight size={15}/></Link></div><div className="home-action-grid">{upcoming.map(event=><article className="home-panel home-action" key={event.applicationId+":"+event.eventId}><div className="home-action-top"><IconBadge Icon={ClipboardList} tone="amber"/><span className="home-duration">{event.urgency==="overdue"?"Overdue":event.urgency==="today"?"Due today":"Upcoming"}</span></div><h3>{event.title}</h3><p>{[event.company,event.role].filter(Boolean).join(" · ")}</p><div className="home-action-footer"><time className="home-duration" dateTime={event.date}>{event.date}</time><Link className="home-text-link" to={"/application-tracker?application="+encodeURIComponent(event.applicationId)}>Open <ArrowRight size={15}/></Link>{event.kind==="interview"&&event.eventId.startsWith("round:")&&<Link className="home-text-link" to={interviewPrepPath({application:event.applicationId,round:event.eventId.slice(6)})}>Prepare <ArrowRight size={15}/></Link>}</div></article>)}</div></section>}
 <section aria-label="CareerOS guiding principles" className="home-values">{values.map(([Icon,title,subtitle,tone])=><div key={title}><IconBadge Icon={Icon} tone={tone}/><span><b>{title}</b><small>{subtitle}</small></span></div>)}</section>
 {!state.profile&&<p role="status" className="home-panel">Loading your private plan…</p>}
 {state.profile?.error===404&&<section className="home-panel"><h2 className="home-heading">Start with your own goals</h2><p className="home-subtitle">Set your year, direction and availability. Explore without choosing a role or uploading a resume.</p><Link className="home-text-link" to="/profile-setup">Set up my plan <ArrowRight size={15}/></Link></section>}
 {state.profile?.error&&state.profile.error!==404&&<p role="alert" className="home-panel">Could not load your private profile. <button className="home-text-link" onClick={refresh}>Retry</button></p>}
 {plan&&<section id="home-actions" className="home-section"><div className="home-section-header"><div><p className="home-kicker">Today / This week</p><h2 className="home-heading">Your next 3 actions</h2><p className="home-subtitle">Suggested from your year, goal, time and private records. Not a readiness score.</p></div><button onClick={refresh} className="home-text-link"><RefreshCw size={15}/> Refresh</button></div>
 {plan.timing&&<div className="home-note"><strong>Guidance based on your year and recorded time left.</strong> {plan.timing.reason} {plan.timing.graduation}</div>}
 {plan.hours===0&&<p className="home-note">You have no study time set this week. Revisit these optional ideas when you're ready.</p>}
 {pending&&<p role="status" className="home-subtitle">Updating suggestions as your records load…</p>}{missing.length>0&&<p role="status" className="home-note">Some records could not load ({missing.join(", ")}). Suggestions use available information only.</p>}
 <div className="home-action-grid">{plan.actions.map((a,i)=><article key={a.id} className={"home-panel home-action"+(i===0?" home-priority":"")}>
 <div className="home-action-top"><IconBadge Icon={actionIcons[a.id]||Compass}/><span className="home-action-rank">{i+1===1?"Start here":"Step "+(i+1)}</span></div><h3>{a.title}</h3><p>{a.reason}</p><div className="home-action-footer"><span className="home-duration"><Clock size={13}/>{duration(a)}</span><Link to={a.path} className="home-text-link">Open <ArrowRight size={15}/></Link></div>
 </article>)}</div></section>}
 <section className="home-section"><div className="home-section-header"><div><h2 className="home-heading">Where are you in your career journey?</h2><p className="home-subtitle">Explore any stage. Your year guides suggestions, not access.</p></div></div>
 <div className="home-journey-grid">{journey.map((s,i)=><article key={s.title} className={"home-journey home-panel"+(s.suggested?" home-priority":"")}><span className={"home-number home-"+s.tone}>{i+1}</span><IconBadge Icon={journeyIcons[i]} tone={s.tone} size={21}/><h3>{s.title}</h3><p>{s.description}</p><span className={"home-journey-status home-"+s.tone}>{s.status}</span><Link to={(!profile&&i===0)?"/profile-setup":s.path} className={"home-journey-link "+(s.suggested?"home-journey-active":"")}>{s.suggested?"Suggested":"Explore"} <ArrowRight size={12}/></Link></article>)}</div></section>
 <section id="home-workspace" className="home-section"><details className="home-feature-directory"><summary className="home-section-header"><span><span className="home-heading">Browse all CareerOS features</span><span className="home-subtitle">Open the full directory whenever you need it.</span></span></summary>
 <div className="home-feature-grid">{groups().map(([name,Icon,tone,description,links])=><article className="home-panel home-feature" key={name}><div><IconBadge Icon={Icon} tone={tone}/><h3>{name}</h3></div><p>{description}</p><ul>{links.map(([label,path])=><li key={path}><Link to={path}>{label} <ArrowUpRight size={12}/></Link></li>)}</ul></article>)}</div></details></section>
 {plan&&<section className="home-section"><div className="home-section-header"><div><h2 className="home-heading">Your Career Snapshot</h2><p className="home-subtitle">Your own records and self-reported progress, not hiring predictions.</p></div><Link className="home-text-link" to="/copilot?tab=insights">View detailed evidence <ArrowRight size={15}/></Link></div>
 <div className="home-evidence-grid">
 <article className="home-panel home-evidence"><IconBadge Icon={Map}/><h3>Roadmap progress</h3>{readyRoadmap?<><b>{roadmap.completedCount} / {roadmap.milestones.length}</b><progress aria-label="Checked roadmap milestones" value={roadmap.completedCount} max={roadmap.milestones.length||1}/><p>Self-reported milestones, not verified skills.</p></>:<><b className="home-evidence-small">{plan.exploring?"Exploring":state.roadmap?.error?"Not loaded":roadmap?"Role plan not ready":"Loading…"}</b><p>Choose a supported role when ready.</p></>}<Link className="home-text-link" to={plan.exploring?"/career-explorer":"/roadmap"}>{plan.exploring?"Explore roles":"Open roadmap"} <ArrowRight size={13}/></Link></article>
 {[[Target,"Declared skills",Array.isArray(profile.skills)?profile.skills.length:0,"Skills you entered", "/profile/edit","purple"],[FolderGit2,"Private projects",count(state.projects?.data),"Your documented work","/projects","green"],[ClipboardList,"Tracked opportunities",count(state.applications?.data),"Tracked, not applications sent","/application-tracker","amber"],[FileText,"Resume",resumePresence(evidence.resume)==="PRESENT"?"Current PDF saved":resumePresence(evidence.resume)==="ABSENT"?"No current PDF":state.resume?.error?"Not available":"Not assessed","Your current document, upload optional","/resume-center","blue"]].map(([Icon,label,value,desc,path,tone])=><article className="home-panel home-evidence" key={label}><IconBadge Icon={Icon} tone={tone}/><h3>{label}</h3><b>{value}</b><p>{desc}</p><Link to={path} className="home-text-link">View <ArrowRight size={13}/></Link></article>)}</div>
 </section>}
 </div></main></>;
}

export default function DashboardPage(){const revision=useSyncExternalStore(subscribeAccount,getOpportunitySessionRevision,getOpportunitySessionRevision);return <DashboardWorkspace key={revision}/>;}
