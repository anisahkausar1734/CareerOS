import {PageHeader} from "../components/PageLayout.jsx";
import AiFeatureLink from "../components/copilot/AiFeatureLink.jsx";
import {useEffect,useRef,useState,useSyncExternalStore} from "react";
import {Link,useSearchParams} from "react-router-dom";
import LearningSequenceLinks from "../components/LearningSequenceLinks.jsx";
import RoadmapExplorer from "../components/RoadmapExplorer.jsx";
import RoadmapLearningHub from "../components/RoadmapLearningHub.jsx";
import axios from "axios";
import {Map,Target,CheckCircle2,BookOpen,FolderGit2,ArrowRight,RefreshCw,Clock3} from "lucide-react";
import {getAccount,subscribeAccount} from "../services/session.js";
import {guidanceTiming} from "../utils/guidanceTiming.js";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {validRoadmap,milestoneDetails,groupMilestones,roadmapProjects,roadmapOverview,effortLabel,roadmapYearNote} from "../utils/weeklyRoadmap.js";
import {practiceSchedule,currentWeekIndex,nextPendingWeek,localPracticeChecked,carryForwardSchedule,reconcilePracticeSchedule,fourWeekTopics} from "../utils/roadmapPractice.js";
import {practiceQuiz} from "../utils/roadmapQuiz.js";
import "./SkillGapDevelopment.css";

const endpoint=API_ORIGIN+"/api/roadmap/me";
const card="career-panel skill-development-card";
const primary="skill-development-primary",secondary="skill-development-secondary";
const muted="skill-development-muted";

function Overview({plan,profile,profileLoading}){
 const overview=roadmapOverview(plan,profile);
 const timing=guidanceTiming(profile);
 return <section className={card+" space-y-4"}>
  <div className="flex flex-wrap justify-between gap-3"><div><h2 className="text-xl font-bold">Your plan, at your pace</h2><p className={muted+" text-sm mt-1"}>Target: {plan.targetRole} · Prerequisite-ordered plan from your current declared skill gaps.</p></div><Link className={secondary} to="/profile/edit">Update availability</Link></div>
  <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3">
   <div className="skill-development-subcard"><p className="text-sm font-semibold">Your declared skills</p><p className="text-2xl font-bold">{overview.declared===null?"Not loaded":overview.declared.length}</p><p className={muted+" text-xs mt-1"}>Self-reported; see your complete list in Skill Gap.</p></div>
   <div className="skill-development-subcard"><p className="text-sm font-semibold">Core gaps not yet recorded</p><p className="text-2xl font-bold">{overview.foundations.length}</p><p className={muted+" text-xs mt-1"}>{overview.specializations.length} later skill gaps. Unlisted does not mean unable.</p></div>
   <div className="skill-development-subcard"><p className="text-sm font-semibold">Roadmap milestones checked</p><p className="text-2xl font-bold">{overview.checked} / {overview.total}</p><progress className="w-full accent-[#7367F0] mt-1" aria-label="Roadmap milestones checked" max={overview.total} value={overview.checked}/><p className={muted+" text-xs mt-1"}>Self-reported current plan, not mastery.</p></div>
  </div>
  {overview.declared?.length>0&&<div className="flex flex-wrap gap-2" aria-label="Recorded skills">{overview.declared.slice(0,8).map((s,i)=><span key={i} className="skill-development-tag recorded">{s}</span>)}{overview.declared.length>8&&<Link to="/skill-gap" className="skill-development-textlink">View all in Skill Gap</Link>}</div>}
  {overview.foundations.length>0&&<p className="text-sm"><strong>Core focus:</strong> {overview.foundations.slice(0,4).map(s=>s.title.replace(/^Practice /,"")).join(", ")}{overview.foundations.length>4?" …":""}</p>}
  <div className="skill-development-note space-y-1 text-sm">
   <h3 className="font-semibold">Guidance based on your year and recorded time left</h3>
   {timing?<><p>{profile.currentYear&&profile.currentYear!=="Unknown"?profile.currentYear+" · ":""}{roadmapYearNote(profile)}</p><p>{timing.graduation}</p></>:<p>{profileLoading?"Loading your recorded academic context…":"Your profile timing is not loaded. No academic deadline or weekly time is assumed."}</p>}
  </div>
  <p className={muted+" text-xs"}>Checking a milestone does not add a skill. Update practiced skills when you can demonstrate them; the plan can change. Past progress is retained for its respective role.</p>
 </section>
}
function QuickQuiz({item}){
 const quiz=practiceQuiz(item),[answer,setAnswer]=useState(null);
 if(!quiz)return <details className="skill-development-note text-sm"><summary className="cursor-pointer font-semibold">Optional practice reflection</summary><p className="mt-2">Without looking at your notes, explain one thing you tried, what changed, and how you would check your result. This is self-reflection, not an assessment.</p></details>;
 return <details className="skill-development-note text-sm"><summary className="cursor-pointer font-semibold">Try a quick quiz (optional)</summary>
  <fieldset className="space-y-2 mt-3"><legend className="font-semibold">{quiz.question}</legend>{quiz.choices.map((choice,i)=><button key={choice} type="button" aria-pressed={answer===i} onClick={()=>setAnswer(i)} className={secondary+" block w-full text-left"}>{choice}</button>)}</fieldset>
  {answer!==null&&<p role="status" className="mt-3">{answer===quiz.answer?"That's right. ":"Not quite — review this explanation. "}{quiz.explanation}</p>}
  <p className={muted+" text-xs mt-2"}>Your answer is not saved, scored or used to determine progress.</p>
 </details>
}
function PracticeItem({item,starter,busy,onUpdate,localChecked,onLocal}){
 const {step,final,idea}=item;
 const detail=milestoneDetails(step);
 const saved=step.completed===true,checked=final?saved:saved||localChecked;
 return <li className="skill-development-subcard space-y-3" data-practice-item>
  <div className="flex flex-wrap gap-2 justify-between"><h3 className="font-bold">{item.title}</h3><span className={"skill-development-tag "+(checked?"recorded":"")}>{saved?"✓ Milestone saved":localChecked?"✓ Practice marked":effortLabel(item.minutes)+(starter?" starter idea":" practice estimate")}</span>{item.carried&&!checked&&<span className="skill-development-tag">Carried forward</span>}</div>
  <p className="text-sm">{final?(idea?idea.task:detail.activity):"Focus on these smaller practice actions. Use a tiny fictional example and continue the remaining work in a later session."}</p>
  {!starter||!final?<ul className="space-y-1 text-sm list-disc pl-5">{item.actions.map(action=><li key={action}>{action}</li>)}</ul>:<p className="text-sm"><strong>Start with:</strong> {item.actions[0]}. The whole milestone may need multiple sessions.</p>}
  {idea&&<><div className="flex flex-wrap gap-2">{idea.skills.map(skill=><span key={skill} className="skill-development-tag">{skill}</span>)}</div>{idea.remainingLearning>0&&<p className={muted+" text-xs"}>Complete the preceding learning in practice first; {idea.remainingLearning} learning milestones are still unchecked.</p>}<Link className={secondary} to="/projects">Open Project Intelligence <ArrowRight size={14}/></Link></>}
  {final?<><p className="text-sm"><strong>Done when:</strong> {idea?idea.criterion:detail.criterion}</p><label className="flex gap-2 items-start text-sm font-medium cursor-pointer"><input type="checkbox" disabled={busy} checked={saved} onChange={e=>onUpdate(step,e.target.checked)} className="accent-[#7367F0] w-5 h-5 shrink-0" aria-label={step.title+" completed"}/> {saved?"Milestone completed (saved, self-reported)":"Mark whole milestone complete only when done"}</label></>:<label className="flex gap-2 items-start text-sm font-medium cursor-pointer"><input type="checkbox" disabled={busy||saved} checked={checked} onChange={e=>onLocal(item,e.target.checked)} className="accent-[#7367F0] w-5 h-5 shrink-0" aria-label={item.title+" practice checked"}/> {saved?"Whole milestone already saved; no dated session history.":"Mark this practice step done (this page only; not a saved skill milestone)"}</label>}
  {checked&&<QuickQuiz item={item}/>}
  <Link className="skill-development-textlink" to={detail.resourcePath}>Study resources ↗</Link>
 </li>
}
function WeeklyPractice({plan,profile,profileLoading,busy,onUpdate,requestedWeek,onWeek}){
 const initial=practiceSchedule(plan,profile?.weeklyHours);
 const [carried,setCarried]=useState(null),[localChecks,setLocalChecks]=useState(()=>new Set());
 const schedule=carried?reconcilePracticeSchedule(plan,carried):initial;
 const activeIndex=carried?.activeIndex??0;
 const index=currentWeekIndex(schedule,requestedWeek);
 const week=schedule.weeks[index],starter=schedule.status==="STARTER",paused=schedule.status==="PAUSED";
 const allChecked=plan.milestones.every(step=>step.completed),nextIndex=nextPendingWeek({weeks:schedule.weeks.slice(activeIndex)}),pendingIndex=nextIndex===null?null:activeIndex+nextIndex;
 const activeWeek=schedule.weeks[activeIndex];
 const unfinished=activeWeek?.items.some(item=>!item.step.completed&&(item.final||!localPracticeChecked(item,localChecks)));
 const month=fourWeekTopics(schedule,index);
 function onLocal(item,checked){setLocalChecks(old=>{const next=new Set(old);for(const key of item.unitKeys){if(checked)next.add(key);else next.delete(key)}return next})}
 function planNext(){if(busy||allChecked||index!==activeIndex)return;const future=carryForwardSchedule(plan,schedule,activeIndex,localChecks);if(future){setCarried(future);onWeek(future.activeIndex);}}

 if(profileLoading)return <section className="career-panel skill-development-focus" role="status">Loading your recorded weekly availability…</section>;
 return <>
  <section className="career-panel skill-development-focus space-y-4" aria-label="Weekly checklist">
   <div className="flex items-start gap-3"><span className="skill-development-icon"><Clock3 size={20}/></span><div><p className="text-xs font-bold uppercase tracking-wide skill-development-accent">Flexible practice focus</p><h2 className="text-2xl font-bold">{starter?"Your next starter session":"Weekly checklist"}</h2></div></div>
   {schedule.budget!==null?<p className="text-sm">Based on the {profile.weeklyHours} {profile.weeklyHours===1?"hour":"hours"} per week you've set. Adjust anytime. <Link className="skill-development-textlink" to="/profile/edit">Update availability</Link></p>:<p className="text-sm">Weekly availability {profile?"is not recorded":"could not be loaded"}. Try an optional 25-minute starter session, not a weekly schedule. <Link className="skill-development-textlink" to="/profile/edit">Set weekly availability</Link></p>}
   {allChecked&&<p className="skill-development-note text-sm"><strong>All current milestones are checked.</strong> Nice progress. Revisit existing evidence at your pace; this is not verified mastery or job readiness.</p>}
   {paused?<p className="skill-development-note text-sm">You have set zero study hours. Pause for now; no weekly or monthly activities are assigned.</p>:week&&<>
    <div className="flex flex-wrap justify-between gap-2 items-center">
     <h3 className="font-bold">{starter?"Practice topic ":"Suggested week "}{week.number} of {schedule.weeks.length}</h3>
     <div className="flex flex-wrap gap-2"><button type="button" disabled={busy||index===0} className={secondary} onClick={()=>onWeek(index-1)}>{starter?"Previous topic":"Previous week"}</button><button type="button" disabled={busy||index>=schedule.weeks.length-1} className={primary} onClick={()=>onWeek(index+1)}>{starter?"Next topic":index<activeIndex?"View next week":"Preview next week"}</button></div>
    </div>
    {!starter&&<div className="skill-development-note space-y-2 text-sm">{index===activeIndex?<><p className="font-semibold">Current practice focus</p><p>{unfinished?"Didn't finish? That's okay. Carry unfinished actions into your next focus before adding new work.":"Ready for another focus? Plan the next week from the remaining practice."} The same weekly limit applies, and your earlier checklist stays available.</p>{!allChecked&&<button type="button" disabled={busy} className={primary} onClick={planNext}>{unfinished?"Continue unfinished work":"Plan next week"}</button>}</>:<><p className="font-semibold">{index<activeIndex?"Earlier focus · Review":"Upcoming preview · Not started"}</p><p>Browsing weeks does not move your current focus or mark anything complete.</p><button type="button" className={secondary} disabled={busy} onClick={()=>onWeek(activeIndex)}>Return to current focus</button></>}</div>}
    {pendingIndex!==null&&pendingIndex!==index&&<button type="button" disabled={busy} className={secondary} onClick={()=>onWeek(pendingIndex)}>Go to earliest unchecked milestone</button>}
    {!starter&&<p className="text-sm font-semibold">{effortLabel(week.minutes)} estimated practice within {effortLabel(schedule.budget)} recorded weekly availability. Checked items stay in place; move to the next week when you are ready.</p>}
    <ol className="space-y-3">{week.items.map(item=><PracticeItem key={item.id} item={item} starter={starter} busy={busy} onUpdate={onUpdate} localChecked={localPracticeChecked(item,localChecks)} onLocal={onLocal}/>)}</ol>
    {!starter&&week.minutes<schedule.budget&&<p className={muted+" text-xs"}>{effortLabel(schedule.budget-week.minutes)} unallocated for revision or rest.</p>}
   </>}
   <p className={muted+" text-xs"}>The checklist stays stable after checking a milestone. Saved milestone checks persist; partial practice ticks, quiz answers and carry-forward focus history are for this page session only. Reloading restores the underlying roadmap and saved whole milestones, not an unfinished week history. No completion dates or spent hours are tracked. Update your role, practiced skills or availability to get a new plan.</p>
  </section>
  {schedule.status==="PLANNED"&&<section className={card+" space-y-3"} aria-label="Four-week overview">
   <h2 className="text-xl font-bold">Four-week focus · Topics to complete</h2><p className={muted+" text-sm"}>Includes the selected week and the next three suggested weeks. These are practice targets, not extra checklists or deadlines.</p>
   {month.topics.length?<ul className="grid sm:grid-cols-2 gap-3">{month.topics.map(topic=><li key={topic.id} className="skill-development-subcard space-y-2"><h3 className="font-bold">{topic.title}</h3><ul className="list-disc pl-5 text-sm space-y-1">{topic.actions.map(action=><li key={action}>{action}</li>)}</ul>{topic.checked?<p className={muted+" text-xs"}>Milestone already saved.</p>:!topic.final&&<p className={muted+" text-xs"}>Continue this topic after the four-week focus if needed.</p>}</li>)}</ul>:<p className={muted+" text-sm"}>No practice topics are planned in this focus.</p>}
   {month.hasReviewTime&&<p className={muted+" text-sm"}>Remaining time is available for review, rest or unexpected work.</p>}
  </section>}
  {schedule.status!=="PLANNED"?<details className={card} aria-label="Full roadmap"><summary className="font-semibold cursor-pointer">Full roadmap (ordered topics)</summary><ol className="mt-3 list-disc pl-5 space-y-1 text-sm">{groupMilestones(plan.milestones).map(group=><li key={group.category}><strong>{group.label}</strong><ul className="list-disc pl-5">{group.steps.map(step=><li key={step.id}>{step.title}{step.completed?" · Milestone saved":""}</li>)}</ul></li>)}</ol></details>:schedule.weeks.length>index+4&&<details className={card} aria-label="Full roadmap"><summary className="font-semibold cursor-pointer">Full roadmap · Topics beyond this four-week view</summary><ul className="mt-3 list-disc pl-5 space-y-2 text-sm">{schedule.weeks.slice(index+4).map(w=><li key={w.number}><strong>Week {w.number}</strong><ul className="list-disc pl-5">{w.items.map(item=><li key={item.id}>{item.title}{item.step.completed?" · Milestone saved":""}</li>)}</ul></li>)}</ul></details>}
  <SuggestedProjects plan={plan} profile={profile} alreadyInWeek={week?.items.some(item=>item.idea)}/>
 </>;
}
function SuggestedProjects({plan,profile,alreadyInWeek}){
 if(alreadyInWeek)return null;
 const ideas=roadmapProjects(plan);
 if(!ideas.length)return null;
 return <section className={card+" space-y-4"} aria-label="Suggested projects">
   <div className="flex items-start gap-3"><span className="skill-development-icon"><FolderGit2 size={20}/></span><div><h2 className="text-xl font-bold">Suggested projects after learning</h2><p className={muted+" text-sm mt-1"}>A small role-specific way to apply the skills you are practising. Choose one if useful; extend a similar existing project instead of starting over.</p></div></div>
   {ideas.map(idea=><article key={idea.title} className="skill-development-subcard space-y-2">
     <h3 className="font-bold">{idea.title}</h3><div className="flex flex-wrap gap-2">{idea.skills.map(skill=><span key={skill} className="skill-development-tag">{skill}</span>)}</div>
     {idea.remainingLearning>0?<p className="text-sm"><strong>Suggested timing:</strong> After the preceding learning milestones; {idea.remainingLearning} remain unchecked. {idea.pending.length?"Directly related unchecked topics: "+idea.pending.join(", ")+".": "No directly related unchecked topic is listed; review those skills in practice."}</p>:<p className="text-sm"><strong>Suggested timing:</strong> The current preceding learning milestones are checked or not listed as gaps. Review the skills independently before building; this is not proof of proficiency.</p>}
     {idea.checked&&<p className={muted+" text-xs"}>Your existing project milestone is checked. This is an optional example or extension, not another required milestone.</p>}
     <p className="text-sm">{idea.task}</p><p className="text-sm"><strong>Done when:</strong> {idea.criterion}</p>
     {profile?.currentYear==="4th Year"&&<p className={muted+" text-sm"}>Keep the scope small enough to document useful evidence alongside application and interview preparation; do not assume an exact graduation deadline.</p>}
     {profile?.weeklyHours===0&&<p className={muted+" text-sm"}>You have set zero weekly hours; save this idea for when you have time.</p>}
     <Link className={primary} to={idea.path}>Open Project Intelligence <ArrowRight size={16}/></Link>
   </article>)}
   <p className={muted+" text-xs"}>Project ideas do not assess your portfolio or repositories, declare skills, create records, or check the roadmap automatically. All work can be local with fictional data.</p>
 </section>
}
export default function RoadmapPage(){
 const [search,setSearch]=useSearchParams();
 const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount);
 const email=account?.email;
 const [attempt,setAttempt]=useState(0),[record,setRecord]=useState(null),[profileRecord,setProfileRecord]=useState(null),[notice,setNotice]=useState(null),[writeError,setWriteError]=useState(null),[busyAccount,setBusyAccount]=useState(null);
 const busy=!!account&&busyAccount===account;
 const pending=useRef(null),mounted=useRef(false);
 useEffect(()=>{mounted.current=true;return()=>{mounted.current=false}},[]);
 const matches=r=>r?.account===account&&r?.attempt===attempt;
 const plan=matches(record)?record.plan:null;
 const profile=matches(profileRecord)?profileRecord.profile:null;
 const profileLoading=!matches(profileRecord);
 const error=(matches(record)?record.error:null)||(matches(writeError)?writeError.message:null);
 const loading=!matches(record);
 const currentNotice=notice?.account===account?notice.message:null;
 useEffect(()=>{
  if(!email)return;
  const controller=new AbortController(),active=()=>!controller.signal.aborted&&getAccount()===account;
  axios.get(endpoint,{signal:controller.signal,timeout:8000}).then(({data})=>{if(active())setRecord(validRoadmap(data)?{account,attempt,plan:data}:{account,attempt,error:"The roadmap response was incomplete. Refresh from your profile."})}).catch(e=>{if(active())setRecord({account,attempt,error:e.response?.status===401?"Please sign in again.":"Could not load your roadmap. Try again when the service is available."})});
  axios.get(API_ORIGIN+"/api/student-profile/"+encodeURIComponent(email),{signal:controller.signal,timeout:8000}).then(({data})=>{if(active())setProfileRecord({account,attempt,profile:data})}).catch(()=>{if(active())setProfileRecord({account,attempt,profile:null})});
  return()=>controller.abort();
 },[account,email,attempt]);
 function load(){if(pending.current===account)return;setNotice(null);setWriteError(null);setAttempt(n=>n+1);}
 async function update(step,completed){
  if(pending.current===account||plan?.status!=="READY")return;
  pending.current=account;setBusyAccount(account);setNotice(null);setWriteError(null);
  const active=()=>mounted.current&&getAccount()===account;
  try{
   const {data}=await axios.post(endpoint+"/progress",{planToken:plan.planToken,milestoneId:step.id,completed},{timeout:8000});
   if(!active())return;
   if(!validRoadmap(data)||data.status!=="READY"||data.targetRole!==plan.targetRole||data.planToken!==plan.planToken){setAttempt(n=>n+1);setNotice({account,message:"Your roadmap changed. Reviewing the latest plan; progress was not confirmed."});return;}
   setRecord({account,attempt,plan:data});
   if(data.milestones.find(m=>m.id===step.id)?.completed!==completed){setWriteError({account,attempt,message:"The returned progress does not match your change. Refresh before retrying."});return;}
   setNotice({account,message:completed?"Milestone checked and saved privately.":"Milestone unchecked and saved privately."});
  }catch(e){
   if(!active())return;
   if(e.response?.status===409){if(search.has("week"))setSearch({});setAttempt(n=>n+1);setNotice({account,message:"Your profile changed; the roadmap was refreshed. Check the current milestones."});}
   else setWriteError({account,attempt,message:"Progress was not confirmed. Retry or refresh to see saved progress."});
  }finally{if(pending.current===account)pending.current=null;if(active())setBusyAccount(null);}
 }
 const ready=plan?.status==="READY",exploreByDefault=["ROLE_REQUIRED","UNSUPPORTED_ROLE"].includes(plan?.status);
 const showExplore=!loading&&!error&&(search.get("view")==="explore"||exploreByDefault);
 return <main className="career-workspace skill-development min-h-screen"><div className="career-content career-feature-content skill-development-content space-y-5">
  <PageHeader icon={Map} title="Career Roadmap" description="Turn current skill gaps into manageable practice milestones, at your own pace." actions={<><button type="button" disabled={loading||busy} onClick={load} className="career-page-action career-page-action--secondary"><RefreshCw size={16}/> Refresh from profile</button><AiFeatureLink feature="ROADMAP" className="career-page-action career-page-action--secondary">AI guidance</AiFeatureLink></>}/>
  <div className="flex flex-wrap gap-2">
   {plan&&!exploreByDefault&&<button type="button" onClick={()=>setSearch(showExplore?{}:{view:"explore"})} className={secondary}>{showExplore?"Back to roadmap":"Explore career directions"}</button>}
   <Link to="/career-explorer" className={secondary}>Discover or compare career paths</Link>
   <Link to="/skill-gap" className={secondary}><Target size={16}/> View Skill Gap Analysis</Link>
  </div>
  {loading&&<p role="status" className={card}>Loading your roadmap…</p>}
  {error&&<section role="alert" className={card+" space-y-3"}><p>{error}</p><button disabled={busy} className={primary} onClick={load}>Retry roadmap</button></section>}
  {currentNotice&&<p role="status" className="skill-development-note">{currentNotice}</p>}
  {showExplore && <>{plan&&!ready&&<p className="skill-development-note">{plan.status==="ROLE_REQUIRED"?"No target role is selected yet. Explore first and choose a role only when you are ready.":plan.message}</p>}<RoadmapExplorer supportedRoles={plan?.supportedRoles}/></>}
  {plan&&!ready&&!showExplore&&!error&&<section className={card+" space-y-3"}><h2 className="text-xl font-bold">{plan.status==="PROFILE_REQUIRED"?"Start with your own starting point":"Let's set up your roadmap"}</h2><p>{plan.message}</p><p className={muted+" text-sm"}>{plan.status==="SKILLS_REQUIRED"?"No practiced skills recorded yet; add any you know or begin with starter materials. No roadmap score is assumed.":"Choose a direction only when you are ready."}</p><div className="flex flex-wrap gap-2"><Link className={primary} to={plan.status==="PROFILE_REQUIRED"?"/profile-setup":"/profile/edit"}>{plan.status==="PROFILE_REQUIRED"?"Set up my profile":"Update my profile"}</Link><Link className={secondary} to="/resources">View learning resources</Link></div></section>}
  {ready&&!showExplore&&<>
   <Overview plan={plan} profile={profile} profileLoading={profileLoading}/>
   <LearningSequenceLinks current="roadmap"/>
   <RoadmapLearningHub plan={plan} profile={profile} profileLoading={profileLoading}/>
   <WeeklyPractice key={plan.planToken+":"+String(profile?.weeklyHours)} plan={plan} profile={profile} profileLoading={profileLoading} busy={busy} onUpdate={update} requestedWeek={search.get("week")} onWeek={index=>setSearch({week:String(index+1)})}/>
   <section className={card+" space-y-3"}><h2 className="text-xl font-bold flex gap-2 items-center"><BookOpen size={21}/> Use your learning in practice</h2><p className={muted+" text-sm"}>Optional next steps outside this plan. Use the independent learning, portfolio and preparation pages rather than repeating their work here.</p><div className="flex flex-wrap gap-2"><Link className={primary} to="/resources">Open Learning Resources <ArrowRight size={16}/></Link><Link className={secondary} to="/projects"><FolderGit2 size={16}/> Project Intelligence</Link><Link className={secondary} to="/interview-prep"><CheckCircle2 size={16}/> Interview Prep</Link>{["3rd Year","4th Year"].includes(profile?.currentYear)&&<Link className={secondary} to="/application-tracker">Application Tracker</Link>}</div></section>
  </>}
 </div></main>
}
