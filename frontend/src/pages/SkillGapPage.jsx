import {PageHeader} from "../components/PageLayout.jsx";
import AssessmentEvidencePanel from "../components/learning/AssessmentEvidencePanel.jsx";
import AiFeatureLink from "../components/copilot/AiFeatureLink.jsx";
import {useEffect,useRef,useState} from "react";
import {Link,useNavigate} from "react-router-dom";
import axios from "axios";
import {ArrowRight,BookOpen,CheckCircle2,Compass,FolderGit2,Lightbulb,RefreshCw,Target,TrendingUp,Award,TriangleAlert,BadgeCheck} from "lucide-react";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {getAccount,getIdentity} from "../services/session.js";
import LearningSequenceLinks from "../components/LearningSequenceLinks.jsx";
import {guidanceTiming} from "../utils/guidanceTiming.js";
import {terms,skillKey,validSkillReport,startingPoint,priorityForReport,practiceTask,minimalPortfolio,projectSuggestion} from "../utils/skillDevelopment.js";
import {credentialOptions,occupationSource,reviewedDate} from "../utils/skillDevelopmentSources.js";
import "./SkillGapDevelopment.css";

const endpoint=API_ORIGIN+"/api/career/skill-gap/me";
const primary="skill-development-primary",secondary="skill-development-secondary";
function Heading({icon:Icon,title,children}){return <div className="flex items-start gap-3"><span className="skill-development-icon"><Icon size={20}/></span><div className="min-w-0"><h2 className="text-lg font-bold">{title}</h2>{children&&<p className="skill-development-muted mt-1 text-sm">{children}</p>}</div></div>}
function Tags({values,empty,tone=""}){const list=terms(values);return list.length?<ul className="flex flex-wrap gap-2 mt-4">{list.map(v=><li className={"skill-development-tag "+tone} key={skillKey(v)}>{v}</li>)}</ul>:<p className="mt-3 text-sm skill-development-muted">{empty}</p>}
function Card({icon,title,description,children}){return <section className="career-panel skill-development-card"><Heading icon={icon} title={title}>{description}</Heading>{children}</section>}
function ExternalLink({url,children}){return <a className={secondary} href={url} target="_blank" rel="noopener noreferrer" referrerPolicy="no-referrer">{children} ↗</a>}
function Timing({profile}){const timing=guidanceTiming(profile);return timing?<div className="skill-development-note"><p className="font-semibold">Your time and starting point {profile.branch?.trim()?"· "+profile.branch:""}</p><p>{timing.reason} {timing.graduation}</p><p>{timing.availability}</p></div>:<p className="skill-development-muted text-sm">Academic year and availability are not loaded; these suggestions are optional and at your pace.</p>}
function StartingPoint({report,profile}){
 const view=startingPoint(report,profile);
 return <div className="space-y-4">
  <section className="career-panel skill-development-card space-y-4">
   <Heading icon={Compass} title={view.title}>{view.text}</Heading>
   {profile?.currentYear==="4th Year"&&report.analysisStatus==="ROLE_REQUIRED"&&<p className="skill-development-note">Your recorded final year suggests a shorter academic timeline, so a small exploration task may be more useful than a long course right now. There is no need to make a career decision under pressure.</p>}
   <div className="flex flex-wrap gap-2">{view.actions.map((a,i)=><Link key={a.path} to={a.path} className={i===0?primary:secondary}>{a.label} <ArrowRight size={15}/></Link>)}</div>
   <Timing profile={profile}/>
   {view.pause&&<p className="skill-development-note font-semibold">You have set zero study hours. Pause if you need to; nothing here is compulsory.</p>}
   {view.activity&&<div className="skill-development-note"><h3 className="font-semibold">A small activity for when you are ready</h3><p>{view.activity}</p></div>}
   {report.analysisStatus==="SKILLS_REQUIRED"&&<LearningSequenceLinks current="gap"/>}
  </section>
  {view.skills?.length>0&&<Card icon={Target} title="Skills you have recorded" description="Your declared practice only. These are not verified skills."><Tags values={view.skills} empty="No recorded skills."/></Card>}
  {view.directions&&<details className="career-panel skill-development-card space-y-4"><summary className="career-clarity-summary">Explore all reviewed career pathways</summary>
   <Heading icon={Compass} title="All reviewed career pathways">Starter connections are exact topic overlaps with a subset of the reviewed role foundations, not a full rubric score, ranking or career-fit prediction. A role without a displayed connection is still worth exploring.</Heading>
   {!Array.isArray(report.supportedRoles)&&<p className="skill-development-note">Showing the local catalogue; the service did not confirm supported roles.</p>}
   <div className="grid sm:grid-cols-2 xl:grid-cols-3 gap-3" aria-label="All reviewed pathways">
    {view.directions.map(direction=><article key={direction.title} className="skill-development-subcard space-y-2">
     <h3 className="font-bold">{direction.title}</h3><p className="text-sm skill-development-muted">{direction.description}</p>
     {view.skills?.length>0&&<><p className="text-xs font-semibold">Your starter connections</p><Tags values={direction.connections} empty="None in this starter subset — explore freely." tone="recorded"/></>}
     {view.skills?.length>0&&<p className="text-sm"><strong>Starter activity:</strong> {direction.task}</p>}
    </article>)}
   </div>
   {!view.directions.length&&<p>No reviewed directions were returned. Revisit your own goal or refresh.</p>}
   <Link to="/career-explorer" className={primary}>Browse, shortlist or optionally choose a direction <ArrowRight size={16}/></Link>
  </details>}
 </div>
}
function Stat({label,value,caption}){return <div className="career-panel skill-development-card"><p className="font-semibold text-sm">{label}</p><p className="text-3xl font-bold mt-2 break-words">{value}</p><p className="skill-development-muted text-xs mt-2">{caption}</p></div>}
function GuidanceCards({report}){
 const market=occupationSource(report.targetRole);
 const cards=[
  [Lightbulb,"Top Insights",report.topInsights],
  [BadgeCheck,"Practice Expectations",report.employerExpectations],
  [TrendingUp,"Industry Advice",report.industryAdvice],
  [TriangleAlert,"Avoid These Mistakes",report.commonMistakes]
 ];
 return <section className="career-panel skill-development-card space-y-4">
  <Heading icon={Lightbulb} title="Career Guidance & Industry Relevance">Practice guidance from your selected role rubric and self-reported skills. No live job-market analysis, employer prediction or hiring guarantee.</Heading>
  <div className="grid md:grid-cols-2 xl:grid-cols-4 gap-4">
   {cards.map(([icon,title,items])=><Card key={title} icon={icon} title={title}>{terms(items).length?<ul className="mt-3 space-y-2 list-disc pl-4 text-sm">{terms(items).map(item=><li key={item}>{item}</li>)}</ul>:<p className="text-sm mt-3 skill-development-muted">No guidance returned for this section. Refresh the current report to check again.</p>}</Card>)}
  </div>
  {market&&<div className="skill-development-subcard space-y-2"><h3 className="font-semibold text-sm">Related occupational context</h3><p className="text-xs skill-development-muted">U.S. Department of Labor O*NET occupation description, updated {market.updated}; not India-specific demand or an exact employer requirement.</p><ExternalLink url={market.url}>{market.title}</ExternalLink></div>}
  <Link className={secondary} to="/internships?mode=analyze">Compare a requirement you choose <ArrowRight size={14}/></Link>
 </section>
}
function CurrentReport({report,profile,portfolio,onContinue,onRefresh,saving,notice}){
 const priority=priorityForReport(report),project=projectSuggestion(report,portfolio),certifications=credentialOptions(report);
 const missing=terms(report.missingSkills),matched=terms(report.matchedSkills);
 const ordered=Array.isArray(report.learningOrder)?report.learningOrder.filter(step=>typeof step?.skill==="string"&&missing.some(s=>skillKey(s)===skillKey(step.skill))):[];
 const coverage=Number.isFinite(report.skillMatchPercentage)&&report.skillMatchPercentage>=0&&report.skillMatchPercentage<=100?report.skillMatchPercentage:null;
 return <div className="space-y-5">
  <section className="career-panel skill-development-card space-y-3">
   <Heading icon={Target} title={"Your role: "+(report.targetRole||"Current selected role")}>Current profile comparison · {report.rubricVersion||"Reviewed role rubric"}</Heading>
   <p className="text-sm">{report.saved?"Your current report is saved privately.":"This compares declared skills. Continue to Career Roadmap to save it privately."} Not a proficiency assessment.</p>
   <div className="flex flex-wrap gap-2"><button type="button" disabled={saving} onClick={onRefresh} className={secondary}><RefreshCw size={15}/> Refresh analysis</button><Link className={secondary} to="/profile/edit">Edit practiced skills</Link></div>
   {notice&&<p role="alert" tabIndex={-1} id="skill-gap-continue-notice" className="skill-development-note text-sm">{notice}</p>}
   <Timing profile={profile}/>
  </section>
  {priority&&<section className="career-panel skill-development-focus space-y-3">
   <p className="text-xs font-bold uppercase tracking-wide skill-development-accent">{profile?.weeklyHours===0?"When you are ready":"Your first priority"}</p>
   <h2 className="text-2xl font-bold">{priority.kind==="review"?"Demonstrate and review: ":"Start with "} {priority.skill}</h2><p className="text-sm">{priority.reason}</p>
   <div className="skill-development-subcard"><h3 className="font-semibold">Try one small activity</h3><p className="mt-1 text-sm">{practiceTask(priority.skill)}</p></div>
   <div className="flex flex-wrap gap-2"><Link className={primary} to={"/resources?topic="+encodeURIComponent("Practice "+priority.skill)}>Find practice resources <ArrowRight size={16}/></Link><button type="button" className={secondary} disabled={saving} onClick={onContinue}>{saving?"Preparing roadmap…":"Continue to Career Roadmap"}</button><Link className={secondary} to="/profile/edit">Update skills after practice</Link></div>
  </section>}
  <div className="grid sm:grid-cols-2 xl:grid-cols-3 gap-3">
   <Stat label="Declared role coverage" value={coverage===null?"Not available":coverage+"%"} caption="One weighted role rubric, not a readiness or proficiency score."/>
   <Stat label="Requirements recorded" value={matched.length} caption="Represented by your self-reported practiced skills."/>
   <Stat label="Not recorded in this rubric" value={missing.length} caption="Unlisted does not mean unable."/>
  </div>
  <p className="text-sm skill-development-muted">{typeof report.scoreExplanation==="string"?report.scoreExplanation:"Coverage comes only from declared skills and the reviewed role rubric."}</p>
  <div className="grid md:grid-cols-2 xl:grid-cols-3 gap-4">
   <Card icon={CheckCircle2} title="Your declared skills" description="Skills you recorded as practised."><Tags values={report.currentSkills} empty="No skills were recorded."/></Card>
   <Card icon={CheckCircle2} title="Matched requirements" description="Recorded matches, not verified ability."><Tags values={matched} tone="recorded" empty="No recorded terms match this rubric yet."/></Card>
   <Card icon={Target} title="Not recorded / practice next" description="Missing terms, not missing ability."><Tags values={missing} tone="gap" empty="No stated gaps in this rubric. Keep testing the skills in practice."/></Card>
   <Card icon={BookOpen} title="Core foundations"><Tags values={report.coreSkills} empty="No core list returned."/></Card>
   <Card icon={Target} title="Later specialisation gaps"><Tags values={report.advancedSkills} empty="No later-stage unrecorded terms returned."/></Card>
   <Card icon={Compass} title="Other recorded skills" description="Outside the current rubric, still valuable for other directions."><Tags values={report.unmappedSkills} empty="No other terms returned."/></Card>
  </div>
  <LearningSequenceLinks current="gap" onRoadmap={onContinue} busy={saving}/>
  <section className="career-panel skill-development-card">
   <Heading icon={BookOpen} title="Learning Order">Foundations first. Practise at your pace; no job-readiness time estimate.</Heading>
   {ordered.length?<ol className="space-y-3 mt-4">{ordered.map((step,i)=><li key={skillKey(step.skill)+i} className="skill-development-subcard flex gap-3 items-start"><span className="skill-development-icon shrink-0">{i+1}</span><div><h3 className="font-semibold">{step.skill}</h3><Link className="skill-development-textlink" to={"/resources?topic="+encodeURIComponent("Practice "+step.skill)}>Study resources ↗</Link></div></li>)}</ol>:<p className="text-sm mt-4">{missing.length?"Learning order unavailable. Refresh this report or open your roadmap before choosing the next steps.":"No stated gaps. Review and practise recorded skills; no mastery is inferred."}</p>}
  </section>
  <details className="career-panel skill-development-card career-clarity-stack"><summary className="career-clarity-summary">Career Guidance &amp; Industry Relevance</summary><GuidanceCards report={report}/></details>
  <details className="career-panel skill-development-card career-clarity-stack"><summary className="career-clarity-summary">Suggested projects and optional credentials</summary>
  <div className="grid lg:grid-cols-2 gap-4">
   <Card icon={FolderGit2} title="Recommended Projects" description="A small next project or improvement, not a project quality assessment.">
    {project?<div className="space-y-3 mt-4"><h3 className="font-semibold">{project.title}</h3><p className="text-sm">{project.task}</p><p className="skill-development-muted text-xs">{project.reason} Record the work only after you actually do it.</p><Link className={primary} to={project.path}>Open Project Intelligence <ArrowRight size={15}/></Link></div>:<p className="text-sm mt-4">Choose a learning topic first. Your independent portfolio is available anytime.</p>}
   </Card>
   <Card icon={Award} title="Optional free-first training and credentials" description={"Reviewed official provider pages · "+reviewedDate+". No purchase, enrollment or account created by CareerOS."}>
    {certifications.length?<ul className="space-y-3 mt-4">{certifications.map(c=><li key={c.id} className="skill-development-subcard space-y-2"><h3 className="font-semibold">{c.title}</h3><p className="text-xs skill-development-muted">{c.provider} · {c.level} · Related gap: {c.related}</p><p className="text-sm">{c.cost}</p>{c.prerequisite&&<p className="text-sm">Prerequisite: {c.prerequisite}</p>}<div className="flex flex-wrap gap-2"><ExternalLink url={c.url}>Official course</ExternalLink><ExternalLink url={c.source}>Cost / credential details</ExternalLink></div></li>)}</ul>:<p className="text-sm mt-4">No verified named option matched the current gaps. Use Learning Resources first. A certificate is never necessary to continue.</p>}
    <p className="mt-4 text-xs skill-development-muted">Providers can change requirements and schedules. Check current terms before enrolling; external links open another site's pages. No personal profile data is attached.</p>
   </Card>
  </div>
  </details>
  <Card icon={BookOpen} title="Learning Resources" description="Use the existing reviewed resources for your current learning order.">
   <div className="flex flex-wrap gap-2 mt-4"><button type="button" className={primary} disabled={saving} onClick={onContinue}>{saving?"Preparing roadmap…":"Continue to Career Roadmap"} <ArrowRight size={16}/></button><Link className={secondary} to="/resources">Open personalized Learning Resources</Link></div>
  </Card>
 </div>
}
export default function SkillGapPage(){
 const email=getIdentity("email");
 const navigate=useNavigate();
 const mounted=useRef(false);
 useEffect(()=>{mounted.current=true;return()=>{mounted.current=false}},[]);
 const [attempt,setAttempt]=useState(0),[record,setRecord]=useState(null),[profileRecord,setProfileRecord]=useState(null),[portfolioRecord,setPortfolioRecord]=useState(null),[saving,setSaving]=useState(false),[notice,setNotice]=useState("");
 const savingRef=useRef(false);
 const key=JSON.stringify([email,attempt]);
 const report=record?.key===key?record.data:null,error=record?.key===key?record.error:null;
 const profile=profileRecord?.key===key?profileRecord.data:null;
 const portfolio=portfolioRecord?.key===key?portfolioRecord.data:null;
 useEffect(()=>{
  if(!email)return;
  const controller=new AbortController(),account=getAccount();
  const active=()=>!controller.signal.aborted&&getAccount()===account;
  axios.get(endpoint,{signal:controller.signal,timeout:8000}).then(({data})=>{if(active())setRecord(validSkillReport(data)?{key,data}:{key,error:"The current skill report was incomplete. Refresh before using it."})}).catch(e=>{if(active())setRecord({key,error:e.response?.status===401?"Please sign in again.":"Analysis is unavailable right now. Retry when your local service is available."})});
  axios.get(API_ORIGIN+"/api/student-profile/"+encodeURIComponent(email),{signal:controller.signal,timeout:8000}).then(({data})=>{if(active())setProfileRecord({key,data})}).catch(()=>{});
  return()=>controller.abort();
 },[email,key]);
 useEffect(()=>{
  if(!email||report?.analysisStatus!=="READY")return;
  const controller=new AbortController(),account=getAccount();
  axios.get(API_ORIGIN+"/api/portfolio/me",{signal:controller.signal,timeout:8000}).then(({data})=>{if(!controller.signal.aborted&&getAccount()===account)setPortfolioRecord({key,data:minimalPortfolio(data)})}).catch(()=>{});
  return()=>controller.abort();
 },[email,key,report?.analysisStatus]);
 function refresh(){if(savingRef.current)return;setNotice("");setAttempt(x=>x+1);}
 async function continueToRoadmap(){
  if(savingRef.current||report?.analysisStatus!=="READY")return;
  if(report.saved===true){navigate("/roadmap");return;}
  const account=getAccount();savingRef.current=true;setSaving(true);setNotice("");
  const active=()=>mounted.current&&getAccount()===account;
  try{
   const {data}=await axios.post(endpoint,{},{timeout:8000});
   if(!active())return;
   if(!validSkillReport(data)){setNotice("The report response was incomplete. Refresh the analysis and try continuing again.");return;}
   setRecord({key,data});
   if(data.analysisStatus!=="READY"||data.saved!==true){
    setNotice("Your current profile has changed. Review your goal or practiced skills before continuing.");
    return;
   }
   if(report.targetRole!==data.targetRole||(report.reportInputHash&&report.reportInputHash!==data.reportInputHash)){
    setNotice("Your current comparison changed while preparing the roadmap. Review the updated report, then continue when ready.");
    return;
   }
   navigate("/roadmap");
  }catch{if(active())setNotice("Could not confirm the current report. Refresh the analysis, then try Continue to Career Roadmap again.")}
  finally{savingRef.current=false;if(active())setSaving(false)}
 }
 useEffect(()=>{if(notice)document.getElementById("skill-gap-continue-notice")?.focus()},[notice]);
 return <main className="career-workspace skill-development min-h-screen"><div className="career-content career-feature-content skill-development-content space-y-5">
  <PageHeader icon={Target} title="Skill Gap Analysis" description="Identify your next practice priority using your declared skills and a reviewed role rubric." actions={<AiFeatureLink feature="SKILL_GAP" className="career-page-action career-page-action--secondary">AI guidance</AiFeatureLink>}/>
  {error?<section className="career-panel skill-development-card space-y-3" role="alert"><h2 className="text-xl font-bold">Analysis unavailable</h2><p>{error}</p><button className={primary} onClick={refresh}>Retry analysis</button></section>:!report?<p className="career-panel skill-development-card" role="status">Loading your current skill report…</p>:report.analysisStatus==="READY"?<CurrentReport report={report} profile={profile} portfolio={portfolio} saving={saving} notice={notice} onContinue={continueToRoadmap} onRefresh={refresh}/>:<>{notice&&<p role="alert" tabIndex={-1} id="skill-gap-continue-notice" className="skill-development-note text-sm">{notice}</p>}<StartingPoint report={report} profile={profile}/><button className={secondary} onClick={refresh}><RefreshCw size={15}/> Refresh analysis</button></>}
  {report&&<AssessmentEvidencePanel role={report.targetRole||(!profile?.exploring?profile?.dreamRole:"")||""}/>}
  <p className="text-xs skill-development-muted">Skill coverage uses recorded skills only. Resume and project quality are separate; no repository access, live job-market feed, external AI or hiring prediction is used.</p>
 </div></main>
}
