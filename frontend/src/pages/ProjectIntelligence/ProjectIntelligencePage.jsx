import {useConfirmation} from "../../components/confirmation/useConfirmation.js";
import ConfirmLink from "../../components/confirmation/ConfirmLink.jsx";
import {FileSearch,FolderGit2,ArrowLeft,RefreshCw} from "lucide-react";
import ProfessionalPortfolio from "../../components/portfolio/ProfessionalPortfolio.jsx";
import {getOpportunitySessionRevision} from "../../utils/opportunityHandoff.js";
import AiFeatureLink from "../../components/copilot/AiFeatureLink.jsx";
import {interviewPrepPath} from "../../utils/interviewHandoff.js";
import ReviewScopeCard from "./components/ReviewScopeCard.jsx";
import DemoValidation from "./components/DemoValidation.jsx";
import SkillPicker from "../../components/profile/SkillPicker.jsx";
import {projectInputErrors,cleanedTechnologies,technologyError} from "../../utils/privateRecordInput.js";
import {readmeEvidence} from "../../utils/projectReadme.js";
import {useCallback,useEffect,useRef,useState,useSyncExternalStore} from "react";
import {Link,useNavigate,useParams,useLocation} from "react-router-dom";
import axios from "axios";
import {API_ORIGIN,hostedFeatureUnavailable,isFullInvite} from "../../config/apiOrigin.js";
import {getAccount,subscribeAccount} from "../../services/session.js";
import {RecordLayout,RecordStats,RecordNotice,RecordField,panel,field,primary,secondary} from "../../components/private-records/RecordLayout.jsx";
import {interviewEvidenceStatuses,interviewEvidenceGroups,interviewStageGuidance,projectStatusLabel} from "../../utils/projectInterviewEvidence.js";
import "../../styles/projectReviewEvidence.css";
import {sourceEvidence} from "../../utils/projectEvidenceRating.js";
import {normalizeRepository,reviewError} from "../../utils/repositoryEvidence.js";
import {IMPROVEMENTS,improvementIds,mentorReview,contextualNextProjects,resumeProjectDraft,reviewDownload,manifestExplanation} from "../../utils/projectIntelligence.js";
const endpoint=API_ORIGIN+"/api/portfolio/me";
const portfolioPath="/project-intelligence";
const validProjectId=id=>typeof id==="string"&&/^[A-Za-z0-9_-]{1,150}$/.test(id);
const projectReviewPath=id=>validProjectId(id)?portfolioPath+"/"+encodeURIComponent(id):null;
const states=["PLANNED","IN_PROGRESS","COMPLETED","ARCHIVED"];
const label=projectStatusLabel;
const statusTone=s=>s==="COMPLETED"?"recorded":s==="IN_PROGRESS"?"unknown":"conditional";
function EvidenceChip({status,children}){return <span className={"project-evidence-chip project-evidence-chip--"+status}>{children||interviewEvidenceStatuses[status]}</span>;}
const empty={projectName:"",description:"",techStack:[],status:"PLANNED",individualContribution:"",achievements:"",githubUrl:"",liveUrl:"",completedImprovements:[]};
const asForm=p=>({...empty,projectName:p.projectName||"",description:p.description||"",status:states.includes(p.status)?p.status:"",techStack:Array.isArray(p.techStack)?p.techStack:[],individualContribution:p.individualContribution||"",achievements:p.achievements||"",githubUrl:p.githubUrl||"",liveUrl:p.liveUrl||"",completedImprovements:improvementIds(p)});
const payload=f=>({projectName:f.projectName,description:f.description,status:f.status,individualContribution:f.individualContribution,achievements:f.achievements,githubUrl:f.githubUrl,liveUrl:f.liveUrl,techStack:f.techStack});
function download(project,profile){
 const url=URL.createObjectURL(new Blob([reviewDownload(project,profile)],{type:"text/plain;charset=utf-8"}));
 const a=document.createElement("a");a.href=url;a.download="careeros-project-review.txt";a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
}
const tag="rounded-lg bg-violet-50 text-violet-800 px-2 py-1 text-xs break-words";
const subtle="rounded-xl border border-[#ECEAF5] bg-[#F8F7FD] p-4";
function Tags({items,emptyText="None recorded."}){return items?.length?<div className="flex flex-wrap gap-2">{items.map((t,i)=><span key={i} className={tag}>{t}</span>)}</div>:<p className="text-sm text-slate-600">{emptyText}</p>}
function EvidenceAssessment({assessment,verdict}){
 return <section className="rounded-2xl bg-violet-50 border border-[#E8E3FF] p-5 space-y-3" aria-label="Project evidence assessment" id="project-evidence-assessment">
 <p className="text-xs uppercase font-bold text-[#7367F0]">Your project assessment</p>
 <h3 className="text-xl font-bold">Overall project rating unavailable — static evidence cannot establish overall quality</h3>
 <p className="text-sm text-slate-600">Independent evidence cues and recorded context, not a grade. Missing or unsupported cues do not prove a weakness.</p>
 <div className="flex flex-wrap gap-2" aria-label="Evidence coverage counts">{Object.keys(interviewEvidenceStatuses).map(k=><EvidenceChip key={k} status={k}>{interviewEvidenceStatuses[k]} · {assessment.counts[k]}</EvidenceChip>)}</div>
 <p className="font-semibold">{verdict}</p><p className="text-sm text-slate-600">{assessment.basis}</p><p className="text-xs text-slate-600">{assessment.scope}</p></section>;
}
function InterviewEvidenceChecklist({criteria,profile}){

 return <details className={subtle+" project-interview-checklist"}>
 <summary className="font-bold cursor-pointer">What interviewers typically look for · {interviewEvidenceGroups.length} areas, {criteria.length} checks</summary>
 <div className="mt-3 space-y-3">
 <p className="text-sm text-slate-600">A practical portfolio-preparation checklist. Interview expectations vary by role and company. Recorded context and recognized reviewed cues are not verified quality, authorship or mastery. Unknown and conditional items are not failures.</p>
 <p className="text-sm font-semibold">{interviewStageGuidance(profile)}</p>
 <div className="space-y-4" aria-label="Interview evidence checklist">{interviewEvidenceGroups.map(group=><section key={group.title} aria-label={group.title}><h4 className="text-sm font-bold mb-2">{group.title}</h4><ul className="grid md:grid-cols-2 gap-3">{criteria.filter(c=>group.ids.includes(c.id)).map(c=><li key={c.id} className={"project-evidence-card project-evidence-card--"+c.status+" min-w-0"}><div className="flex flex-wrap items-start gap-2 justify-between"><h5 className="font-bold text-sm">{c.title}</h5><EvidenceChip status={c.status}/></div><p className="text-sm text-slate-600 mt-2">{c.evidence}</p><p className="text-sm mt-2"><strong>How to show it:</strong> {c.next}</p></li>)}</ul></section>)}</div>
 <p className="text-xs text-slate-600">Preparation references: <a className="underline text-[#7367F0] font-semibold" href="https://careers.microsoft.com/v2/global/en/hiring-tips/technical-interviewing.html" target="_blank" rel="noopener noreferrer">Microsoft technical interviewing</a>, <a className="underline text-[#7367F0] font-semibold" href="https://google.github.io/eng-practices/review/reviewer/looking-for" target="_blank" rel="noopener noreferrer">Google code review guidance</a>, <a className="underline text-[#7367F0] font-semibold" href="https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-readmes" target="_blank" rel="noopener noreferrer">GitHub README guidance</a>. These are general references, not a company-specific scoring formula.</p>
 </div></details>;
}
function StaticSamples({source}){
 return <div className="space-y-2" aria-label="Static source review">
 <h4 className="font-bold">What the source review found</h4><p className="text-sm text-slate-600">{source.explanation}</p>
 {source.coverage?<><p className="text-sm font-semibold">Commit: <code>{source.coverage.commitSha.slice(0,12)}</code></p><p className="text-sm">Reviewed {source.implementation} implementation and {source.tests} test files{source.candidates==null?"":" from "+source.candidates+" eligible source paths"}. Recognized implementation/model/validation cues in {source.coverage.meaningfulImplementation} implementation files and test cues in {source.coverage.meaningfulTests} test files. Counts are not complexity or quality scores.</p></>:source.implementation+source.tests>0&&<p className="text-sm">Earlier bounded sample: {source.implementation} implementation and {source.tests} test files{source.candidates==null?"":" from "+source.candidates+" eligible files"}.</p>}
 <Tags items={source.kinds}/>{source.details.length>0&&<ul className="list-disc pl-5 text-sm space-y-1">{source.details.map(item=><li key={item.id}><strong>{item.title}:</strong> {item.evidence}</li>)}</ul>}
 <p className="text-xs text-slate-600">Language-specific static patterns, not a compiler or full semantic audit. No code execution, source snippets or actual test results. Skipped or unsupported paths are not evidence of weakness.</p></div>;
}
function ReadmeEvidence({snapshot}){
 const result=readmeEvidence(snapshot);
 return <div className={subtle+" space-y-2"}><h4 className="font-semibold text-sm">README documentation evidence</h4><p className="text-sm">{result.explanation}</p><Tags items={result.labels}/><p className="text-xs text-slate-600">Section and command markers only; actual instructions, behavior and authorship are not verified. README is optional.</p></div>;
}
function Review({project,profile,report,reviewState,busy,onAnalyze,onProgress,navigate,providerBlocked}){
 const view=mentorReview(project,profile),snapshot=project.publicEvidence,repo=normalizeRepository(project.githubUrl),checks=view.checks,ownDraft=resumeProjectDraft(project);
 const [permission,setPermission]=useState(""),key=JSON.stringify([project.id,repo]);
 const required=isFullInvite(),consented=!required||permission===key,providerClosed=hostedFeatureUnavailable("provider-github")||providerBlocked;
 function deliberate(refresh,archive=true){if(!repo||!consented||providerClosed||busy)return;setPermission("");onAnalyze(project,refresh,archive,required);}

 return <section id="project-review" className={panel+" space-y-5"} aria-label="Project review">
 <div className="flex flex-wrap justify-between gap-3"><div><p className="text-xs uppercase font-bold text-[#7367F0]">Your mentor review</p><h2 className="text-2xl font-bold break-words mt-1">Review: {project.projectName}</h2><div className="flex flex-wrap items-center gap-2 mt-1"><EvidenceChip status={statusTone(project.status)}>{label(project.status)}</EvidenceChip><p className="text-sm text-slate-600">Private portfolio · {view.role?view.rawRole:"Open career direction"}</p></div></div><button type="button" className={secondary} onClick={()=>download(project,profile)}>Download review</button></div>
 {providerClosed?<p className="text-sm text-amber-800">{isFullInvite()?"Public repository review is unavailable in this invited evaluation. Manual reviews and private portfolio records still work. If a provider window ended, reload to check availability.":"Public repository review is disabled in the closed pilot. Manual reviews and portfolio records still work."}</p>:repo?<div className={subtle+" space-y-2"}>{required&&<div className="space-y-2 rounded-xl border p-3"><p className="text-sm"><strong>Exact public repository to review:</strong> <span className="break-all">{repo}</span></p><label className="flex gap-2 items-start text-sm"><input type="checkbox" checked={consented} disabled={busy} onChange={e=>setPermission(e.target.checked?key:"")}/>I own this project's record and have permission to request inspection of this exact public repository. I authorize sending only the public repository owner/name to GitHub for this review.</label></div>}<div className="flex flex-wrap gap-2 items-center"><button type="button" className={primary} disabled={busy||!consented} onClick={()=>deliberate(!!snapshot)}>{reviewState?.state==="pending"?"Checking public evidence…":snapshot?"Re-review public repository":"Check public GitHub evidence"}</button>{snapshot?.sourceStatus==="ARCHIVE_UNAVAILABLE"&&<button type="button" className={secondary} disabled={busy||!consented} onClick={()=>deliberate(true,false)}>Try smaller source sample later</button>}{snapshot&&<span className="text-xs text-slate-600">Last review: {new Date(snapshot.fetchedAt).toLocaleDateString()}</span>}</div><p className="text-xs text-slate-600">Only the public repository owner/name you deliberately submit is sent to GitHub. Review one commit using metadata, selected manifests and bounded public source (8 MiB compressed, 32 MiB expanded, 300 eligible files). Other archive files are ignored; only allowlisted source and one small hash-verified root README are inspected. README markers and command examples are recognized; commands never run and links are never followed. No raw contents retained; only recognized indicators/counts saved. Shared limit: 12 requests/hour.</p>{reviewState&&<p role={reviewState.state==="error"?"alert":"status"} className={"rounded-xl p-3 text-sm "+(reviewState.state==="error"?"bg-red-50 text-red-800":"bg-violet-50 text-violet-900")}>{reviewState.message}</p>}</div>:<p className="text-sm text-slate-600">Manual review: save an exact public GitHub repository URL if you want source evidence. Private/team projects are welcome; recorded context remains distinct from reviewed evidence.</p>}
 <EvidenceAssessment assessment={view.assessment} verdict={view.verdict}/>
 <section className="space-y-3"><h3 className="text-xl font-bold">Your next three improvements</h3><p className="text-sm text-slate-600">{view.timing?.reason} {view.timing?.availability} {profile?.weeklyHours===0?"Save these ideas until you have time.":"Effort estimates are for a small practice task, not deadlines."}</p>{view.actions.map((item,i)=><article key={item.id} className={"project-evidence-card project-evidence-card--"+(checks.includes(item.id)?"recorded":item.evidenceStatus)+" space-y-2"}><div className="flex flex-wrap gap-2"><EvidenceChip status={checks.includes(item.id)?"recorded":item.evidenceStatus}>{checks.includes(item.id)?"Marked done by you":item.evidenceStatus==="needs"?"Evidence to add":"Verify next"}</EvidenceChip><span className="text-xs font-semibold text-slate-600">Focus: {item.focus}</span></div><label className="flex items-start gap-3 cursor-pointer"><input type="checkbox" className="mt-1" disabled={busy} checked={checks.includes(item.id)} onChange={e=>onProgress(project,item.id,e.target.checked)}/><strong>{i+1}. {item.title}{checks.includes(item.id)?" — recorded complete":""}</strong></label><p className="text-sm text-slate-600"><strong>Why:</strong> {item.why}</p><p className="text-sm"><strong>How:</strong> {item.action}</p><p className="text-sm"><strong>Done when:</strong> {item.done}</p><p className="text-xs text-slate-600">{item.effort} · split across your available time.</p></article>)}</section>
 <details className={subtle+" career-clarity-stack"}><summary className="career-clarity-summary">Review scope, demo validation &amp; evidence details</summary>
 <ReviewScopeCard snapshot={snapshot}/>
 <DemoValidation key={JSON.stringify([project.id,project.liveUrl])} liveUrl={project.liveUrl}/>
 {view.roleNote&&<p className="text-sm"><strong>For your goal:</strong> {view.roleNote}</p>}
 <section className="space-y-2"><h3 className="text-xl font-bold">Evidence visible or recorded</h3>{view.strengths.length?<ul className="space-y-2">{view.strengths.map(item=><li key={item.title} className="project-evidence-card project-evidence-card--recorded flex gap-3"><span aria-hidden="true" className="project-evidence-mark">✓</span><div><h4 className="font-bold">{item.title}</h4><p className="text-sm text-slate-600 mt-1">{item.detail}</p></div></li>)}</ul>:<p className="text-sm text-slate-600">Record one actual workflow and your contribution. Small projects are a useful starting point.</p>}</section>
 </details>
 <InterviewEvidenceChecklist criteria={view.criteria} profile={profile}/>
 <details className={subtle}><summary className="font-bold cursor-pointer">Technical evidence & technologies</summary><div className="space-y-3 mt-3">
 <p className="text-sm font-semibold">Your declared technologies</p><Tags items={view.technologies}/>
 {snapshot?<><p className="text-sm">Public snapshot: {new Date(snapshot.fetchedAt).toLocaleString()} · tree: {snapshot.treeStatus} · reported language: {snapshot.primaryLanguage||"Not reported"}</p><p className="font-semibold text-sm">Recognized dependency declarations</p><Tags items={view.dependencySignals}/><p className="text-xs text-slate-600">{manifestExplanation(snapshot.manifestStatus)}</p><Tags items={view.manifestFiles}/><p className="font-semibold text-sm">Observed file/path signals</p><Tags items={view.fileIndicators}/><ReadmeEvidence snapshot={snapshot}/><StaticSamples source={view.staticEvidence}/>{report?.assessments?.length>0&&<details><summary className="cursor-pointer text-sm font-semibold">All assessed tree categories</summary><ul className="space-y-2 mt-2">{report.assessments.map(a=><li key={a.category} className="text-sm"><strong>{a.category}:</strong> {a.evidence}</li>)}</ul></details>}</>:<p className="text-sm text-slate-600">No saved public repository review.</p>}
 <div className="flex flex-wrap gap-2">{repo&&<a className={secondary} href={repo} target="_blank" rel="noopener noreferrer">Open GitHub ↗</a>}</div></div></details>
 {view.comparison&&<details className={subtle}><summary className="font-bold cursor-pointer">Compare previous reviewed commit</summary><p className="text-sm mt-2">Earlier complete archive: {view.comparison.commit?.slice(0,12)} ({view.comparison.date}). Substantive implementation cues: {view.comparison.priorImplementation} → {view.comparison.currentImplementation}; test cues: {view.comparison.priorTests} → {view.comparison.currentTests}.</p><p className="text-sm">Newly recognized indicator types: {view.comparison.added.length?view.staticEvidence.details.filter(x=>view.comparison.added.includes(x.id)).map(x=>x.title).join(", "):"none"}.</p><p className="text-xs text-slate-600">This compares saved static indicator types and file counts only. Changes may reflect expanded reviewer coverage; they are not verified changes in project quality, grade or mastery.</p></details>}
 <details className={subtle}><summary className="font-bold cursor-pointer">Resume readiness & interview practice</summary><div className="space-y-3 mt-3"><p className="text-sm"><strong>Your contribution:</strong> {project.individualContribution||"Not recorded yet."}</p><p className="text-sm"><strong>Actual result:</strong> {project.achievements||"Not recorded yet."}</p>{ownDraft?<><p className="text-xs text-slate-600">Opens an editable resume refinement draft. Review and append what is truthful; your existing PDF is not changed.</p><pre className="whitespace-pre-wrap break-words font-sans text-sm">{ownDraft}</pre><button type="button" className={primary} onClick={()=>navigate("/resume-refinement",{state:{projectId:project.id}})}>Draft resume entry</button></>:<p className="text-sm">Complete the project and record truthful outcomes before transferring a resume draft.</p>}<h4 className="font-semibold">Practise explaining your project</h4><ul className="list-disc pl-5 text-sm space-y-1">{view.questions.map(q=><li key={q}>{q}</li>)}</ul><Link className="text-[#7367F0] font-semibold text-sm" to={hostedFeatureUnavailable("interview-sessions")?"/interview-prep":interviewPrepPath({project:project.id})}>{hostedFeatureUnavailable("interview-sessions")?"Open general Interview Prep":"Practice this project"} →</Link></div></details>
 </section>;
}
function NextProjects({profile,rows,project}){
 const next=contextualNextProjects(profile,rows,project);
 return <section className={panel+" space-y-4"} aria-label="Suggested next projects">
 <h2 className="text-xl font-bold">What should I build next?</h2>
 <p className="text-sm text-slate-600">Practical ideas based on your recorded goal, year, availability, skills, portfolio and {project?"this selected project’s declared or reviewed evidence":"your current starting point"}. These are suggestions, not hiring predictions or verified mastery.</p>
 {next.status==="unavailable"?<p>Portfolio records are unavailable. Refresh before using tailored suggestions.</p>:<>
 <p className="text-sm font-medium">{next.scope}</p>{next.timing&&<p className="text-sm text-slate-600">{next.timing.reason} {next.timing.graduation} {next.timing.availability}</p>}
 {next.status==="unsupported"&&<p className="text-sm">Your goal is outside our reviewed technical pathways. Keep it, or explore optional general practice.</p>}
 {next.ideas.length===0?<p className="text-sm">You already recorded related ideas. Revisit your actual work and choose one useful extension rather than duplicate it.</p>:<div className="grid xl:grid-cols-2 gap-4">{next.ideas.slice(0,2).map((idea,i)=><article className={subtle+" space-y-3"} key={i}>
 <span className={tag}>{idea.kind==="existing"?"Extend existing work":"Complement your portfolio"}</span>
 <h3 className="text-lg font-bold break-words">{idea.title}</h3><p className="text-sm">{idea.task}</p>
 <p className="text-sm text-slate-600"><strong>Why this is next for you:</strong> {idea.reason}</p>
 <Tags items={idea.skills}/>{idea.prerequisites?.length>0&&<p className="text-xs text-slate-600">Practise or confirm these not-yet-recorded skills: {idea.prerequisites.join(", ")}. Unrecorded does not mean unknown.</p>}
 <div className="rounded-xl bg-white border border-[#ECEAF5] p-3"><h4 className="font-bold text-sm">Start here</h4><ol className="list-decimal pl-5 mt-2 text-sm space-y-1">{idea.steps.map(step=><li key={step}>{step}</li>)}</ol></div>
 <div><h4 className="font-bold text-sm text-[#7367F0]">Resume evidence after completion</h4><p className="text-sm text-slate-600 mt-1">{idea.resumeEvidence}</p></div>
 </article>)}</div>}
 <p className="text-xs text-slate-600">If the reviewed repository is a public example or team project, build and describe your own contribution. Only add work and results to your resume after completing and verifying them.</p>
 </>}</section>;
}
function Workspace({projectId,account}){
 const confirmAction=useConfirmation();
 const navigate=useNavigate(),alive=useRef(true),working=useRef(false);
 const reviewMode=projectId!==undefined;
 const [rows,setRows]=useState([]),[profile,setProfile]=useState(null),[profileStatus,setProfileStatus]=useState("loading"),[loadFailed,setLoadFailed]=useState(false),[form,setForm]=useState({...empty}),[editing,setEditing]=useState(null),[project,setProject]=useState(null),[reviewLoad,setReviewLoad]=useState("loading"),[loading,setLoading]=useState(true),[busy,setBusy]=useState(false),[error,setError]=useState(""),[notice,setNotice]=useState(""),[includeArchived,setIncludeArchived]=useState(false),[report,setReport]=useState(null),[reviewState,setReviewState]=useState(null);
 const active=useCallback(()=>alive.current&&getAccount()===account,[account]);
 const [validated,setValidated]=useState(false);
 const issues=validated?projectInputErrors(form,states):{};
 const change=(k,v)=>setForm(f=>({...f,[k]:v}));
 const readRows=useCallback(async signal=>{
  let ownedProject=null;
  if(reviewMode){
   if(!validProjectId(projectId)){
    if(active()&&!signal?.aborted){setProject(null);setRows([]);setReviewLoad("missing");setLoading(false);}
    return false;
   }
   try{
    const {data}=await axios.get(endpoint+"/"+encodeURIComponent(projectId),{signal,timeout:8000});
    if(data?.id!==projectId)throw Error("Invalid project record");
    if(!active()||signal?.aborted)return false;
    ownedProject=data;setProject(data);setReviewLoad("ready");
   }catch(err){
    if(active()&&!signal?.aborted){setProject(null);setRows([]);setReviewLoad([404,403].includes(err.response?.status)?"missing":"unavailable");setLoading(false);}
    return false;
   }
  }
  try{
   const {data}=await axios.get(endpoint,{signal,timeout:8000});if(!Array.isArray(data))throw Error("Invalid records");
   if(active()&&!signal?.aborted){setRows(ownedProject?[ownedProject,...data.filter(p=>p?.id!==ownedProject.id)]:data);setLoadFailed(false);return true;}return false;
  }catch{
   if(active()&&!signal?.aborted){setRows([]);setLoadFailed(true);setError(reviewMode?"Cannot load your portfolio for tailored next projects. Your saved review is still available.":"Cannot load your private portfolio. Sign in or check your backend.");}return false;
  }finally{if(active()&&!signal?.aborted)setLoading(false);}
 },[active,projectId,reviewMode]);
 function load(){if(!active())return Promise.resolve(false);setLoading(true);setLoadFailed(false);setError("");if(reviewMode){setReviewLoad("loading");setReport(null);setReviewState(null);}return readRows();}
 useEffect(()=>{
  alive.current=true;const ctrl=new AbortController();
  Promise.resolve().then(()=>{if(!ctrl.signal.aborted)readRows(ctrl.signal)});
  axios.get(API_ORIGIN+"/api/student-profile/"+encodeURIComponent(account.email),{signal:ctrl.signal,timeout:8000}).then(({data})=>{if(active()&&!ctrl.signal.aborted){setProfile(data);setProfileStatus("ready")}}).catch(err=>{if(active()&&!ctrl.signal.aborted)setProfileStatus(err.response?.status===404?"missing":"unavailable")});
  return()=>{alive.current=false;ctrl.abort()};
 },[account.email,active,readRows]);
 function reset(){setValidated(false);setEditing(null);setForm({...empty});}
 function edit(p){setValidated(false);setEditing(p.id);setForm(asForm(p));document.getElementById("portfolio-editor")?.scrollIntoView({behavior:"smooth"});}
 async function select(p){
  const path=projectReviewPath(p?.id);if(busy||!path)return;
  if(!reviewMode){
   const original=editing?rows.find(x=>x.id===editing):null;
   const dirty=JSON.stringify(form)!==JSON.stringify(original?asForm(original):empty);
   if(dirty&&!(await confirmAction("Leave the unsaved project form and open this review?")))return;
  }
  navigate(path);
 }
 function begin(){if(working.current)return false;working.current=true;setBusy(true);setError("");setNotice("");return true}
 function finish(){working.current=false;if(active())setBusy(false)}
 async function save(e){
  e.preventDefault();setValidated(true);
  const problems=projectInputErrors(form,states);
  if(Object.values(problems).some(Boolean)){setError("Please correct the highlighted project fields. Nothing has been saved.");return;}
  const focusReview=e.nativeEvent.submitter?.value==="review";if(!begin())return;
  try{
   const {data}=editing?await axios.put(endpoint+"/"+encodeURIComponent(editing),payload(form)):await axios.post(endpoint,payload(form));
   if(!active())return;reset();
   const path=projectReviewPath(data?.id);
   if(focusReview&&path){navigate(path);return;}
   const refreshed=await load();if(active())setNotice(refreshed?(focusReview?"Project saved. Open its review from the portfolio.":"Project saved privately."):"Entry saved. Refresh to view the updated list.");
  }catch(err){if(active())setError(err.response?.status===400?"Check name, status, technology count and valid HTTPS links.":"Could not save your project. Refresh and retry.");}finally{finish();}
 }
 async function remove(id){if(!(await confirmAction("Delete this portfolio entry and its saved review? Consider archiving instead."))||!begin())return;try{await axios.delete(endpoint+"/"+encodeURIComponent(id));if(!active())return;if(editing===id)reset();const refreshed=await load();if(active())setNotice(refreshed?"Project deleted.":"Project deleted. Refresh to view the updated list.");}catch{if(active())setError("Deletion not confirmed. Refresh and retry.");}finally{finish()}}
 async function progress(p,id,checked){if(!begin())return;try{const {data}=await axios.put(endpoint+"/"+encodeURIComponent(p.id)+"/improvements",{improvementId:id,completed:checked});if(!active())return;if(data?.id!==p.id)throw Error("Invalid project response");setProject(data);setRows(prev=>prev.map(x=>x.id===p.id?data:x));setNotice("Your improvement progress was saved.");}catch{if(active())setError("Could not save progress. No check was changed locally; refresh and retry.");}finally{finish()}}
 const [providerBlocked,setProviderBlocked]=useState(false);
 async function analyze(p,refresh,archive=true,consent=false){
  const url=normalizeRepository(p.githubUrl);if(hostedFeatureUnavailable("provider-github")||providerBlocked||isFullInvite()&&(!consent||!p.id)||!url||!begin())return;
  setReport(null);setReviewState({projectId:p.id,state:"pending",message:"Checking public metadata and bounded source evidence. This review can take a short while; no code is executed."});
  try{
   const {data}=await axios.post(API_ORIGIN+"/api/project-evidence/analyze",{repositoryUrl:url,refresh,projectId:p.id,inspectSource:true,inspectArchive:archive},{timeout:100000,...(isFullInvite()?{headers:{"X-CareerOS-Provider-Consent":"github"}}:{})});
   if(!active())return;
   setReport({projectId:p.id,data});
   try{
    const {data:entry}=await axios.get(endpoint+"/"+encodeURIComponent(p.id),{timeout:8000});
    if(!active())return;
    if(entry?.id!==p.id||!entry.publicEvidence)throw Error("Snapshot missing");
    setProject(entry);setRows(prev=>prev.map(x=>x.id===p.id?entry:x));
    setReviewState({projectId:p.id,state:"success",message:"Public evidence snapshot saved privately. "+manifestExplanation(entry.publicEvidence.manifestStatus)+" "+sourceEvidence(entry.publicEvidence).explanation});
   }catch{
    if(active())setReviewState({projectId:p.id,state:"success",message:"Review request succeeded, but the saved record could not be reloaded. Refresh this review to view it; no repeat review is required."});
   }
  }catch(err){
   if(active()&&isFullInvite()&&[403,429,503].includes(err.response?.status))setProviderBlocked(true);
   if(active())setReviewState({projectId:p.id,state:"error",message:err.response?.status===409?"The saved project changed. Refresh this review and try again.":reviewError(err)});
  }finally{finish()}
 }
 const displayed=rows.filter(p=>includeArchived||p.status!=="ARCHIVED");
 const profileNotice=profileStatus==="missing"?<p className="text-sm text-slate-600">No profile was found. General project guidance is available; <Link className="text-[#7367F0] font-semibold" to="/profile-setup">set up your profile</Link> for year- and role-aware suggestions.</p>:profileStatus==="unavailable"?<p role="status" className="text-sm text-slate-600">Profile is unavailable. General project suggestions do not assume your role, year or available time.</p>:null;
 const suggestions=<div id="next-projects"><NextProjects profile={profile} rows={loadFailed||loading?null:rows} project={reviewMode?project:null}/></div>;
 if(reviewMode)return <RecordLayout title="Project Review" icon={FileSearch} description="Inspect your saved project evidence, practical improvements and next project ideas." actions={<><Link className="career-page-action career-page-action--secondary" to={portfolioPath}><ArrowLeft size={16}/> Back to Project Intelligence</Link><button type="button" className="career-page-action career-page-action--secondary" onClick={load} disabled={busy||loading}><RefreshCw size={16}/> Refresh review</button>{project&&!loading&&<AiFeatureLink feature="PROJECT_INTELLIGENCE" className="career-page-action career-page-action--secondary" disabled={busy}>AI guidance</AiFeatureLink>}</>}>
  <RecordNotice text={error} error/><RecordNotice text={notice}/>
  {loading?<p className={panel} role="status">Loading private project review…</p>:reviewLoad==="missing"?<p role="status" className={panel}>This private project is unavailable. Return to Project Intelligence to choose a saved project.</p>:reviewLoad==="unavailable"||!project?<p className={panel} role="alert">Cannot load the private project review. Refresh to retry or return to Project Intelligence.</p>:<>
   {profileNotice}
   <Review project={project} profile={profile} report={report?.projectId===project.id?report.data:null} reviewState={reviewState?.projectId===project.id?reviewState:null} busy={busy||loading} onAnalyze={analyze} providerBlocked={providerBlocked} onProgress={progress} navigate={navigate}/>
   {suggestions}
  </>}
 </RecordLayout>;
 return <RecordLayout title="Project Intelligence" icon={FolderGit2} description="Review what you have built, identify practical improvements and grow your private portfolio." actions={<><a className="career-page-action career-page-action--primary" href="#portfolio-editor">Review my project</a><a className="career-page-action career-page-action--secondary" href="#my-portfolio">My portfolio</a>{!editing&&<AiFeatureLink feature="PROJECT_INTELLIGENCE" className="career-page-action career-page-action--secondary" disabled={busy||loading} confirmation={JSON.stringify(form)!==JSON.stringify(empty)?"Leave this project form? Unsaved changes may be lost. No project text or repository data are transferred.":null}>AI guidance</AiFeatureLink>}</>}>
 {(!editing||(!loading&&!loadFailed&&rows.length===0))&&<div className="flex flex-wrap gap-2">{!editing&&<ConfirmLink className={secondary} to="/project-intelligence?view=professional-portfolio" onClick={e=>{if(busy)e.preventDefault();}} confirmation={JSON.stringify(form)!==JSON.stringify(empty)?"Leave this project form? Unsaved changes may be lost.":null}>Professional portfolio</ConfirmLink>}{!loading&&!loadFailed&&rows.length===0&&<a className={secondary} href="#next-projects">Suggested next projects</a>}</div>}
 <RecordNotice text={error} error/><RecordNotice text={notice}/>{hostedFeatureUnavailable("provider-github")&&<p role="note" className="text-sm bg-amber-50 text-amber-800 rounded-xl p-3">{isFullInvite()?"Public repository review is disabled here. Use only your own project records.":"Closed synthetic pilot: public repository review is disabled. Use fictional project records only."}</p>}
 <form id="portfolio-editor" noValidate onSubmit={save} className={panel+" space-y-4"}><h2 className="text-xl font-bold">{editing?"Edit project":"Review my project"}</h2><p className="text-sm text-slate-600">Coursework, personal, team, hackathon and private projects count. Enter what you know; only name and status are required.</p><div className="grid md:grid-cols-2 gap-4"><RecordField label="Project name" error={issues.projectName}><input className={field} required maxLength={150} value={form.projectName} onChange={e=>change("projectName",e.target.value)}/></RecordField><RecordField label="Status" error={issues.status}><select required aria-label="Status" className={field} value={form.status} onChange={e=>change("status",e.target.value)}><option value="">Choose status</option>{states.map(s=><option key={s} value={s}>{label(s)}</option>)}</select></RecordField></div>
 <RecordField label="Project description" error={issues.description}><textarea className={field} rows={3} maxLength={3000} value={form.description} onChange={e=>change("description",e.target.value)} placeholder="In 1–2 lines, what does your project do and who is it for?"/></RecordField><p className="text-xs text-slate-600">Optional: a public README can supplement your short description during an explicit repository review.</p><SkillPicker variant="technology" value={form.techStack} onChange={value=>change("techStack",value)}/>{technologyError(form.techStack)&&<div role="alert" className="text-sm text-red-700"><p>{technologyError(form.techStack)} Older tags have not been changed. Edit the tags or explicitly clean up invalid/duplicate tags before saving.</p><button type="button" className={secondary} onClick={()=>change("techStack",cleanedTechnologies(form.techStack))}>Normalize older tags</button></div>}
 <div className="grid md:grid-cols-2 gap-4"><RecordField label="Repository HTTPS link (optional)" error={issues.githubUrl} help="For public GitHub review, use https://github.com/owner/repo. Other repository links are stored only."><input className={field} type="url" maxLength={3500} value={form.githubUrl} onChange={e=>change("githubUrl",e.target.value)}/></RecordField><RecordField label="Live demo HTTPS link (optional)" error={issues.liveUrl} help="Optional HTTPS domain link (not a local address or embedded login)."><input className={field} type="url" maxLength={3500} value={form.liveUrl} onChange={e=>change("liveUrl",e.target.value)}/></RecordField></div><RecordField label="Individual contribution (optional)" error={issues.individualContribution}><textarea className={field} rows={3} maxLength={1600} value={form.individualContribution} onChange={e=>change("individualContribution",e.target.value)} placeholder="What you personally implemented, including your contribution to a team project"/></RecordField><RecordField label="Actual achievements / results (optional)" error={issues.achievements}><textarea className={field} rows={2} maxLength={1200} value={form.achievements} onChange={e=>change("achievements",e.target.value)} placeholder="A real demo, test outcome, award or measured result; include only facts you can support"/></RecordField><p className="text-sm text-slate-500">Do not include secrets, private data or embedded credentials. Links are never fetched automatically. Review Project saves the entered details and opens the private review; it does not contact GitHub until you deliberately choose the public review button.</p><div className="flex flex-wrap gap-2"><button type="submit" value="add" className={primary} disabled={busy||loading||loadFailed}>{editing?"Save changes":"Add project"}</button><button type="submit" value="review" className={secondary} disabled={busy||loading||loadFailed}>Review Project</button>{editing&&<button type="button" className={secondary} onClick={reset} disabled={busy}>Cancel</button>}</div></form>
 {profileNotice}{!loading&&!loadFailed&&rows.length===0&&suggestions}
 <section className={panel+" space-y-4"} id="my-portfolio"><div className="flex flex-wrap gap-4 items-center justify-between"><h2 className="text-xl font-bold">Your private portfolio</h2><label className="flex gap-2 text-sm"><input type="checkbox" checked={includeArchived} onChange={e=>setIncludeArchived(e.target.checked)}/>Show archived</label><button className={secondary} onClick={()=>{setError("");load()}} disabled={loading||busy}>Refresh</button></div>
 {!loadFailed&&!loading&&<RecordStats items={[["Total projects",rows.length],["In progress",rows.filter(x=>x.status==="IN_PROGRESS").length],["Completed",rows.filter(x=>x.status==="COMPLETED").length],["Archived",rows.filter(x=>x.status==="ARCHIVED").length]]}/>}
 {loading?<p role="status">Loading…</p>:loadFailed?<p role="status">Records unavailable. Refresh to retry.</p>:displayed.length===0?<p className="text-slate-600">No projects in this view. Add one or show archived entries.</p>:<div className="grid lg:grid-cols-2 gap-4">{displayed.map(p=><article key={p.id} className="rounded-2xl border border-[#ECEAF5] p-5 space-y-3 min-w-0"><div className="flex flex-wrap justify-between gap-3"><h3 className="text-lg font-bold break-words">{p.projectName||"Untitled project"}</h3><EvidenceChip status={statusTone(p.status)}>{label(p.status)}</EvidenceChip></div><p className="text-sm text-slate-600 whitespace-pre-wrap break-words">{p.description||"No description entered."}</p><Tags items={p.techStack}/><p className="text-xs text-slate-500">{improvementIds(p).length}/{IMPROVEMENTS.length} improvement checks recorded · {p.publicEvidence?"Saved public evidence snapshot":"Manual/self-reported review"}.</p><div className="flex flex-wrap gap-2"><button className={primary} disabled={busy} onClick={()=>select(p)}>Open review</button><button className={secondary} disabled={busy} onClick={()=>edit(p)}>Edit / archive</button>{p.status==="COMPLETED"&&<button className={secondary} disabled={busy} onClick={()=>navigate("/resume-refinement",{state:{projectId:p.id}})}>Draft resume entry</button>}<button className={secondary+" text-red-700"} disabled={busy} onClick={()=>remove(p.id)}>Delete</button></div></article>)}</div>}</section>
 </RecordLayout>;
}
export default function ProjectIntelligencePage(){const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount),revision=useSyncExternalStore(subscribeAccount,getOpportunitySessionRevision,getOpportunitySessionRevision),{projectId}=useParams(),location=useLocation();if(!account)return null;if(projectId===undefined&&new URLSearchParams(location.search).get("view")==="professional-portfolio")return <ProfessionalPortfolio key={revision} account={account}/>;return <Workspace key={JSON.stringify([account.email,projectId])} account={account} projectId={projectId}/>;}
