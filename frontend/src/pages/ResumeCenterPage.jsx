import {useConfirmation} from "../components/confirmation/useConfirmation.js";
import {PageHeader} from "../components/PageLayout.jsx";
import AiFeatureLink from "../components/copilot/AiFeatureLink.jsx";
import {openInterviewResume} from "../utils/interviewHandoff.js";
import {peekOpportunityHandoff,takeOpportunityHandoff,getOpportunitySessionRevision} from "../utils/opportunityHandoff.js";
import {offerRefinement} from "../utils/refinementWorkflow.js";
import {pdfSelectionError,pdfHeaderError,journeyTextError} from "../utils/journeyInputs.js";
import {useCallback,useEffect,useLayoutEffect,useState,useRef,useSyncExternalStore} from "react";
import {useNavigate,useSearchParams,useNavigationType,useLocation} from "react-router-dom";
import axios from "axios";
import {FileSearch,Target,AlertCircle,Download,RefreshCw,Upload,Trash2,GraduationCap,Lightbulb,ClipboardList,FileText} from "lucide-react";
import {API_ORIGIN,IS_HOSTED_BUILD,hostedFeatureUnavailable,isFullInvite} from "../config/apiOrigin.js";
import {getAccount,subscribeAccount} from "../services/session.js";
import {RESUME_ROLES,GENERAL_CONTEXT,applicationGuidance,normalizeReviewRole,resumeReviewParams,companyContextError,companyDescriptionError,COMPANY_DESCRIPTION_LIMIT,currentResumePdf,mayReanalyzeResume,singleResumePdf,ownResumeUploadMode,resumeUploadNotice,UPLOAD_REVIEW_RETRY,resumeCenterReview,evidenceStatusLabel,resumeCenterReport} from "../utils/resumeCenterReview.js";
import {CAREER_PHASES,APPLICANT_DESCRIPTION_LIMIT,BRANCH_LIMIT,applicantDescriptionError,applicantBranchError,ownResumeProfile,ownResumeProjects,partialResumeText} from "../utils/resumeContext.js";
import {REQUIREMENT_INPUT_LIMIT,requirementError,resumeProjectChoices,selectedResumeProject,resumeProjectInclusion,resumeScreeningSummary,splitResumePriorities} from "../utils/resumeFinalReview.js";
import {PREVIEW_ENDPOINT,PREVIEW_STAGES,previewForm,temporaryReview,previewNameCue,nameCueMessage,previewError} from "../utils/resumePreview.js";
import {JD_LIMIT} from "../utils/atsReview.js";
import "../styles/resumeCenterReview.css";
import {StepTitle,OwnershipChoices,SavedDocumentChoices,ProfileInputCard,PurposeChoices,FinalInputSummary,AdditionalInputTitle} from "./ResumeInputSteps.jsx";
import {isTargeted,isOpportunity,sourceKind,purposeFromContext} from "../utils/resumeInput.js";
import {portfolioFileName} from "../utils/resumePortfolio.js";
import "../styles/resumeInput.css";
import ResumeOverview from "./ResumeOverview.jsx";
import ResumeBuilder from "./ResumeBuilder.jsx";
import {EMPTY_ELIGIBILITY,literalResumeEvidence} from "../utils/resumeAnalyzer.js";
import {EligibilityInput,EligibilityGateNotice,CompanyMatchPanel,SourceEvidencePanel,DirectionPanel,SkillGapsPanel,RecruiterPanel,OpportunityImprovements} from "./ResumeEvidencePanels.jsx";
import {portfolioEndpoint,portfolioForm,portfolioRecord,portfolioRecords,portfolioRecordPath,portfolioUploadName} from "../utils/resumePortfolio.js";
import {primaryReviewRow,reviewKey,sameReviewRecord,matchesReviewData,primaryMetadataRow,sessionReviewFor,freshReviewContext,makeSessionReview} from "../utils/resumeSessionReview.js";
import ResumeOpportunityInput from "./ResumeOpportunityInput.jsx";
import {baseApplication} from "../utils/resumeOpportunity.js";
import ResumeOriginalPreview from "./ResumeOriginalPreview.jsx";
import ResumeReviewPresentation,{ReviewContextStrip} from "./ResumeReviewPresentation.jsx";
import {resumeDashboardScreen,resumeDashboardQuery,resumeResultAvailable,resumeTemporaryScreen,builderReviewContext} from "../utils/resumeOverview.js";

const endpoint=API_ORIGIN+"/api/resume-analysis/me";
const card="career-panel resume-review-panel";
const btn="resume-review-button";
const roleDefault="PROFILE";
// Focus only within the shared content scroll owner. scrollIntoView can
// scroll the overflow:hidden workspace column as well, hiding its topbar.
function focusResumeTarget(target,focusTarget=target){
 if(!target)return;
 const scroller=target.closest("#student-workspace-content");
 if(scroller){
  const top=scroller.scrollTop+target.getBoundingClientRect().top-scroller.getBoundingClientRect().top-14;
  scroller.scrollTo({top:Math.max(0,top),behavior:"instant"});
 }
 focusTarget?.focus({preventScroll:true});
}
const eligibleCriteriaEntered=e=>["batches","cgpaMin","degrees","branches","experienceMin"].some(k=>typeof e?.[k]==="string"&&e[k].trim());
function Heading({icon:Icon,title}){return <h2 className="resume-review-heading"><span><Icon size={18} aria-hidden="true"/></span>{title}</h2>;}
function Badge({status}){return <span className={"resume-review-badge resume-review-badge--"+status.toLowerCase()}>{evidenceStatusLabel(status)}</span>;}
function Tags({items,empty,missing=false,unknown=false}){return items.length?<div className="resume-review-tags">{items.map((x,i)=><span key={i} className={"resume-review-badge resume-review-badge--"+(unknown?"not_assessed":missing?"not_detected":"observed")}>{x}</span>)}</div>:<p className="resume-review-muted">{empty}</p>;}
function download(blob,name){const url=URL.createObjectURL(blob);const a=document.createElement("a");a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);}
const accountKeys=new WeakMap();let accountSequence=0;
function accountKey(account){if(!accountKeys.has(account))accountKeys.set(account,++accountSequence);return accountKeys.get(account);}
function ContextCard({model,profileStatus,projectStatus,role,year,application}){
 const known=model.described;
 return <section className={card} aria-label="Context used for this review">
   <Heading icon={Target} title="Context used for this review"/>
   <div className="resume-review-context-source"><div><strong>{model.personal?"Saved profile context":"Manually selected context"}</strong>
   {model.personal?(profileStatus==="loading"?<p className="resume-review-muted">Reading your saved profile…</p>:model.profile?<><p>Academic year: {model.profile.year} · Field: {model.branch||"Not recorded"}</p><p>Saved goal: {model.profile.role||"Not selected"}{model.profile.goal?" · "+model.profile.goal:""}</p><p>Practiced skills recorded: {model.profile.skills.length} · Weekly time: {model.profile.hours===null?"Not recorded":model.profile.hours+" hours"}</p>{model.profile.hours===0&&<p className="resume-review-muted">No work is required now. Save these suggestions for when you have time.</p>}{model.profile.skills.length>0&&<p className="resume-review-muted">Skills are self-reported, not verified mastery.</p>}</>:<p className="resume-review-muted">Saved profile context is unavailable; feedback uses the reviewed PDF and optional choices only.</p>):<><p>Academic stage: {year==="Unknown"?"Not specified":year} · Career stage: {model.careerPhase}</p><p>Branch / field: {model.branch||"Not specified"}</p><p className="resume-review-muted">No account profile, skills or projects are used for this temporary review.</p></>}
   <p>Review role: {role||"General review"} · Application: {application}</p></div>
   {model.personal&&<div><strong>Saved portfolio context</strong>{projectStatus==="loading"?<p className="resume-review-muted">Reading your project records…</p>:model.projects?<><p>{model.projects.active} active project records · {model.projects.complete} marked completed</p><p className="resume-review-muted">{model.projects.withContribution} completed entries record an individual contribution; {model.projects.withOutcome} record an actual result. These are self-reported records, not evidence that the project works or appears in your PDF.</p></>:<p className="resume-review-muted">Portfolio context unavailable. No missing-project claim is made.</p>}</div>}</div>
   {model.hasDescription&&<div className="resume-review-context-source"><div><strong>Terms you described as practiced</strong><Tags items={known.practiced} empty="No explicit practiced-skill phrase recognized." unknown/><p className="resume-review-muted">These are clues from your own description, not verified skill or automatic changes to your profile.</p></div><div><strong>Other mentioned terms</strong><Tags items={known.mentioned} empty="No other recognized skill phrase." unknown/><strong>Negated or uncertain terms</strong><Tags items={known.uncertain} empty="No recognized uncertain skill phrase." unknown/></div></div>}
   {known.evidence.length>0&&<p className="resume-review-muted">Activity cues described: {known.evidence.join(", ")}. Describe only what you actually did.</p>}
   {known.uncertainEvidence.length>0&&<p className="resume-review-muted">Activity cues not treated as completed: {known.uncertainEvidence.join(", ")}.</p>}
   <p className="resume-review-muted">Document wording, recorded skill labels and opportunity requirements are compared separately in the dedicated tabs. A missing label is not a missing skill.</p>
   <p className="resume-review-muted">Optional description and listing text stays only in this browser page. It is not sent, stored or included in downloads. Recognized phrases are not a semantic assessment.</p>
 </section>;
}
function ApplicantDescription({value,onChange,personal=false}){
 const error=applicantDescriptionError(value);
 return <label className="resume-review-field">{personal?"Anything else to consider? (optional)":"Applicant description (optional)"}<textarea rows={3} maxLength={APPLICANT_DESCRIPTION_LIMIT} value={value} onChange={e=>onChange(e.target.value)} aria-invalid={!!error} placeholder="For example: I practiced Python and SQL; I built a small coursework project. I have not done an internship."/><span className="resume-review-muted" role={error?"alert":undefined}>{error||"A short description of actual skills, experience or goals is enough. No personal identifiers. Browser-only; recognized phrases guide suggestions, not a new score."}</span></label>;
}
function PriorityLane({title,rows,empty}){
 return <section className="resume-review-lane" aria-label={title}><h3>{title}</h3>{rows.length?<ol className="resume-review-stack">{rows.map(c=><li className="resume-review-signal" key={c.id}><Badge status={c.status}/><h4>{c.number}. {c.label}</h4><p className="resume-review-muted">{c.evidence}</p>{c.conditional&&<p className="resume-review-muted"><strong>First verify:</strong> {c.conditional}</p>}<p><strong>Why:</strong> {c.why}</p><p><strong>How:</strong> {c.action}</p><p className="resume-review-example"><strong>Example template:</strong> {c.example} Replace placeholders with real facts.</p></li>)}</ol>:<p className="resume-review-muted">{empty}</p>}</section>;
}
function ProjectSuggestion({choices,consent,setConsent,selectedId,setSelectedId,suggestion}){
 const navigate=useNavigate();
 if(!choices.length)return null;
 return <details className={card+" resume-review-details"} aria-label="Use a saved project (optional)"><summary>Use a saved project (optional)</summary>
   <p className="resume-review-muted">If one of your existing project records is relevant, choose it for a local wording suggestion. No new repository review, automatic association or account change.</p>
   <label className="resume-review-authority"><input type="checkbox" checked={consent} onChange={e=>{setConsent(e.target.checked);if(!e.target.checked)setSelectedId("");}}/>Use one of my saved projects for this review</label>
   {consent&&<label className="resume-review-field">Saved project<select value={selectedId} onChange={e=>setSelectedId(e.target.value)}><option value="">Choose a project (optional)</option>{choices.map(p=><option key={p.id} value={p.id}>{p.title} · {p.status==="COMPLETED"?"Recorded completed":"Recorded in progress"}</option>)}</select></label>}
   {consent&&suggestion&&<section className="resume-review-signal" aria-label="Suggested inclusion"><h3>Suggested inclusion</h3><strong>{suggestion.title}</strong><p className="resume-review-muted">{suggestion.prompt}</p><p>{suggestion.contributionRecorded?"An individual contribution is recorded; confirm the specific work yourself.":"No individual contribution text is recorded for this entry; explain your own actual task if you can."} {suggestion.resultRecorded?"A result is recorded; include it only if you can substantiate it.":"If you have no observed result yet, leave it out or test the project first."}</p>
    {suggestion.recordedSkills.length>0&&<><strong>Recorded project technologies (self-reported)</strong><Tags items={suggestion.recordedSkills} empty="" unknown/></>}
    {suggestion.possibleSkills.length>0&&<><strong>Recorded technologies not detected in reviewed PDF terms</strong><Tags items={suggestion.possibleSkills} empty="" missing/><p className="resume-review-muted">Only exact reviewed text misses are shown. A skill or project may already be described differently in your PDF.</p></>}
    <section className="resume-review-signal" aria-label="Saved project review evidence"><h4>Saved Project Intelligence evidence</h4>{suggestion.publicReview?<><strong>Saved public review · {suggestion.publicReview.reviewedAt}</strong><p className="resume-review-muted">{suggestion.publicReview.scope}</p>{suggestion.publicReview.observed.length?<ul className="resume-review-stack">{suggestion.publicReview.observed.map(c=><li key={c.id}><strong>{c.title}</strong><p>{c.evidence}</p><p className="resume-review-muted">{c.action}</p></li>)}</ul>:<p className="resume-review-muted">No recognized positive static indicators were established in this saved review. This does not prove a weakness.</p>}</>:<p className="resume-review-muted">No matching saved public review was confirmed for this project. A private or manual project is still useful; verify your own actual work.</p>}{/^[A-Za-z0-9_-]{1,150}$/.test(selectedId)&&<button type="button" className={btn} onClick={()=>navigate("/project-intelligence/"+encodeURIComponent(selectedId))}>Open this project review</button>}</section>
    <p className="resume-review-example"><strong>Editable example structure:</strong> {suggestion.template} Fill with your real contribution; nothing is added automatically.</p></section>}
   <p className="resume-review-muted">Selection is only for this page and is not included in the downloaded review.</p>
 </details>;
}
function GrowthSections({view,context,personal=true}){
 const lanes=splitResumePriorities(view);
 return <>
      <section className={card}><Heading icon={GraduationCap} title="Academic stage guidance"/><strong>{view.stage.label}</strong><p>{view.stage.text}</p><p>{applicationGuidance(context)}</p><p className="resume-review-muted">{personal?"Suggested priorities based on your recorded year; no mandatory experience.":"Suggested priorities based on the manually chosen stage, not your account profile."}</p></section>
        <section className={card}><Heading icon={Lightbulb} title="Your next three improvements"/><p className="resume-review-muted">Separate document edits from evidence you may still choose to build. These are priorities to consider, not tasks you must complete or an assessment of your ability.</p>
        <PriorityLane title="Edit your Resume now" rows={lanes.edit} empty="No separate immediate edit was prioritized. Review your original document and make only truthful edits."/>
        <PriorityLane title="Build real evidence next" rows={lanes.build} empty="No separate evidence-building priority was inferred. If relevant practice is genuinely still needed, complete it first rather than adding an unsupported claim."/>
        </section>
 </>;
}
function RoleSections({view,data,navigate,personal=true}){
 return <>
      <section className={card}><Heading icon={Target} title={personal?"Role and practiced skill mentions":"Reviewed role terms"}/><div className={personal?"resume-review-two-column":"resume-review-stack"}>
        <div><h3>{data.targetRole?"Reviewed role labels · "+data.targetRole:"Reviewed role labels"}</h3>{view.roleKnown?<><p className="resume-review-muted">Reviewed rubric cues (may include aliases or groups)</p><Tags items={view.roleFound} empty="No reviewed role label was detected."/><p className="resume-review-muted">Not detected (not missing ability)</p><Tags items={view.roleMissing} empty={view.partial?"Unmatched terms are not assessed because text extraction was incomplete.":"All reviewed role labels were detected; check actual evidence."} missing/></>:<p className="resume-review-muted">Role terms not assessed. No supported role rubric was selected or available; choose a supported role or continue with general document review.</p>}</div>
        {personal&&        <div><h3>Declared profile skill labels</h3>{view.profileFound.length+view.profileMissing.length>0?<><p className="resume-review-muted">Reviewed profile-label cues (may include aliases)</p><Tags items={view.profileFound} empty="No declared term was detected."/><p className="resume-review-muted">Not detected</p><Tags items={view.profileMissing} empty={view.partial?"Unmatched terms are not assessed because text extraction was incomplete.":"All declared terms detected; verify accuracy."} missing/></>:<p className="resume-review-muted">{view.partial?"Some text could not be extracted; unmatched profile terms are not assessed.":"No declared profile skill terms available for comparison. Adding practiced skills is optional."}</p>}<button type="button" className={btn} onClick={()=>navigate("/profile/edit")}>Edit profile</button></div>}
      </div>{view.partialUndetected.length>0&&<div><strong>Terms not assessed due to incomplete text extraction</strong><Tags items={view.partialUndetected} empty="" unknown/></div>}{view.ambiguousTerms.length>0&&<div><strong>Ambiguous short terms (not assessed)</strong><Tags items={view.ambiguousTerms} empty="" unknown/></div>}<p className="resume-review-muted">Role labels can represent alternatives: a detected group does not mean every alternative appeared. Matches may include aliases, and do not prove mastery. Add terms only if you can demonstrate the skill; do not keyword-stuff.</p></section>

 </>;
}
function AtsInputPanel({atsRef,atsInput,atsOpen,setAtsOpen,atsInteractedRef,jd,setJd,jdError,required,setRequired,preferred,setPreferred,responsibilities,setResponsibilities,onReview,canReview}){
 const requiredError=requirementError(required,"Required criteria"),preferredError=requirementError(preferred,"Preferred criteria"),responsibilitiesError=requirementError(responsibilities,"Responsibilities");
 return <details ref={atsRef} id="resume-ats" open={atsOpen} onToggle={e=>setAtsOpen(e.currentTarget.open)} className={card+" resume-review-details resume-review-ats"}><summary onClick={()=>{atsInteractedRef.current=true;}}>ATS &amp; job description check</summary>
   <p className="resume-review-muted">Optionally paste the actual role specifications, responsibilities or requirements. Known terms are compared after you review a PDF, not scored by an employer ATS. Text stays in this browser page only; never sent, saved or included in the downloaded report.</p>
   <label className="resume-review-field" htmlFor="resume-job-description">Job description (optional)<textarea ref={atsInput} id="resume-job-description" rows={5} maxLength={JD_LIMIT} value={jd} aria-invalid={!!jdError} aria-describedby="resume-jd-feedback" onChange={e=>setJd(e.target.value)} placeholder="Paste a public listing description (omit personal data)…"/></label>
   <div className="resume-review-actions">{onReview&&<button type="button" className={btn+" resume-review-primary"} disabled={!canReview||!jd.trim()||!!jdError} onClick={onReview}>Compare known terms</button>}<button type="button" className={btn} onClick={()=>setJd("")}>Clear job description</button><span id="resume-jd-feedback" role={jdError?"alert":undefined} className="resume-review-muted">{jdError||jd.length+" of "+JD_LIMIT+" characters"}</span></div>
   <details className="resume-review-details resume-review-structured"><summary>Mark required vs preferred criteria (optional)</summary><p className="resume-review-muted">Only use these fields when the actual listing makes the distinction. Labels are yours; use one requirement per line. For explicit alternatives enter “Java OR Python”; for a documented combined requirement use “Java AND Python”. Unclear relationships need manual review.</p><div className="resume-review-two-column">
     <label className="resume-review-field">Required skills or criteria (optional)<textarea rows={3} maxLength={REQUIREMENT_INPUT_LIMIT} value={required} aria-invalid={!!requiredError} onChange={e=>setRequired(e.target.value)} placeholder="One per line, e.g. Java OR Python"/>{requiredError&&<span role="alert">{requiredError}</span>}</label>
     <label className="resume-review-field">Preferred skills or criteria (optional)<textarea rows={3} maxLength={REQUIREMENT_INPUT_LIMIT} value={preferred} aria-invalid={!!preferredError} onChange={e=>setPreferred(e.target.value)} placeholder="Paste criteria explicitly marked preferred"/>{preferredError&&<span role="alert">{preferredError}</span>}</label></div>
     <label className="resume-review-field">Documented responsibilities (optional)<textarea rows={2} maxLength={REQUIREMENT_INPUT_LIMIT} value={responsibilities} aria-invalid={!!responsibilitiesError} onChange={e=>setResponsibilities(e.target.value)} placeholder="Copy actual stated responsibilities, one per line"/>{responsibilitiesError&&<span role="alert">{responsibilitiesError}</span>}</label>
     {(required||preferred||responsibilities)&&<button type="button" className={btn} onClick={()=>{setRequired("");setPreferred("");setResponsibilities("");}}>Clear required and preferred criteria</button>}
   </details>
   <p className="resume-review-muted">Leave all fields blank for general feedback. Continue to the document step when ready.</p>
 </details>;
}
function AtsResults({data,view}){
 const literal=literalResumeEvidence(data),m=view?.metrics,headings=(view?.checks||[]).filter(c=>["education","skills","projects","experience","certifications","research","internships","achievements"].includes(c.id)&&c.status==="OBSERVED");
 return <section className={card} aria-label="ATS document evidence"><Heading icon={FileSearch} title="ATS document evidence"/>
  <p className="resume-review-muted">Actual extracted text cues only. This is not an employer ATS score or a visual layout inspection.</p>
  {m&&Number.isInteger(m.pageCount)&&Number.isInteger(m.pagesWithUsableText)?<p><strong>Pages yielding usable text:</strong> {m.pagesWithUsableText} of {m.pageCount}. A readable page is not a guarantee that all its content was extracted.</p>:<p>Extraction page coverage is unconfirmed.</p>}
  {partialResumeText(data)&&<p className="resume-review-caution">Text extraction is incomplete. Positive cues are available; unmatched terms are not assessed.</p>}
  <h3>Recognized section cues</h3><Tags items={headings.map(c=>c.label)} empty="No reviewed section cue was established."/>
  <details className="resume-review-details"><summary>Recognized literal PDF skill / domain labels ({literal.found.length})</summary><Tags items={literal.found} empty="No supported literal labels were established."/><p className="resume-review-muted">The bounded catalog uses exact wording, not semantic inference or actual proficiency. Raw extracted text and precise reading order are not available in this review.</p></details>
  <div className="resume-review-signal"><h3>Manual formatting check</h3><p>Inspect selectable text and reading order, clear headings, legible consistent font, and actual employer file instructions. Review columns, graphics and tables manually.</p><h3>Link check (manual, not fetched)</h3><p>{resumeScreeningSummary(view)?.links||"Link validity has not been assessed."} Inspect the original PDF URLs yourself; no URL is fetched.</p></div>
 </section>;
}
function TechnicalReviewDetails({view}){
 if(!view.metrics)return null;
 const rows=[["PDF pages",view.metrics.pageCount],["Pages with usable text",view.metrics.pagesWithUsableText],["Extracted characters",view.metrics.extractedCharacters]];
 return <details className={card+" resume-review-details"}><summary>Technical review details</summary><p className="resume-review-muted">Counts describe the extracted text only, not resume quality or employability.</p><dl className="resume-review-metric-grid">{rows.map(([label,value])=><div key={label}><dt>{label}</dt><dd><strong>{value==null?"Not available":value.toLocaleString()}</strong></dd></div>)}</dl></details>;
}
function ReviewResultHero({view,data,stale,temporary=false,loading=false}){
 const available=view.ready&&!stale;
 return <section className="career-hero resume-review-hero" aria-label="Document evidence overview"><div className="resume-review-hero-main"><span className="resume-review-icon"><FileSearch size={33} aria-hidden="true"/></span><div><p className="resume-review-kicker">Evidence-based review</p>
   <h2>{loading?"Reviewing your document":stale?"Review the updated context first":available?"Your resume feedback":data?.status==="TEXT_UNAVAILABLE"?"We could not read the PDF text":temporary?"Temporary review unavailable":data?.status==="RESUME_REQUIRED"?"No saved PDF to review":"Review unavailable"}</h2>
   {available?<><p className="resume-review-muted">Reviewed role: {data?.targetRole||"General review"} · text-based feedback.</p>{view.priorities[0]&&<p><strong>Start here:</strong> {view.priorities[0].label}</p>}{view.strengths[0]&&<p className="resume-review-muted">Visible text cue: {view.strengths[0].label}</p>}{view.partial&&<p className="resume-review-caution">Some pages were not readable. Unmatched terms remain unassessed.</p>}</>:<p className="resume-review-muted">{stale?"The context changed since the last review. Return to the review form and explicitly review again.":data?.status==="TEXT_UNAVAILABLE"?"Choose a PDF with selectable text to get feedback. OCR is not enabled. No meaningful strengths can be assessed from unreadable text; this does not reflect your abilities.":temporary?"This temporary result was not saved. Return to the review form and choose the authorized PDF again.":loading?"Checking your saved document.":"Return to the review form or retry the saved document review."}</p>}
 </div></div></section>;
}
function PortfolioReviewWorkspace({modeNav,account,row,reviewContext,initialSnapshot,profile:currentProfile,profileStatus:currentProfileStatus,projects:currentProjects,projectStatus:currentProjectStatus,projectChoices:currentProjectChoices,onBack,onEdit,navigate,onSaveReview,onInvalidate}){
 const alive=useRef(true),request=useRef(null),downloadRequest=useRef(null);
 const active=useCallback(()=>alive.current&&getAccount()===account,[account]);
 const [data,setData]=useState(null),[loading,setLoading]=useState(true),[error,setError]=useState(""),[downloading,setDownloading]=useState(false);
 const primary=row?.primary===true,key=reviewKey(row),path=!primary&&row?portfolioRecordPath(row.recordId):null;
 const context=reviewContext?.application||GENERAL_CONTEXT,chosenRole=reviewContext?.role??null;
 const [profile,setProfile]=useState(()=>initialSnapshot?initialSnapshot.profile:currentProfile),[profileStatus,setProfileStatus]=useState(()=>initialSnapshot?initialSnapshot.profileStatus:currentProfileStatus);
 const [projects,setProjects]=useState(()=>initialSnapshot?initialSnapshot.projects:currentProjects),[projectStatus,setProjectStatus]=useState(()=>initialSnapshot?initialSnapshot.projectStatus:currentProjectStatus),[projectChoices,setProjectChoices]=useState(()=>initialSnapshot?initialSnapshot.projectChoices:currentProjectChoices);
 const [projectConsent,setProjectConsent]=useState(!!reviewContext?.projectId),[selectedProjectId,setSelectedProjectId]=useState(reviewContext?.projectId||""),[confirmedGaps,setConfirmedGaps]=useState(()=>initialSnapshot?.confirmed||[]);
 const chosenProject=selectedResumeProject(projectChoices,selectedProjectId,projectConsent);
 const latestContext=useRef({currentProfile,currentProfileStatus,currentProjects,currentProjectStatus,currentProjectChoices});
 useLayoutEffect(()=>{latestContext.current={currentProfile,currentProfileStatus,currentProjects,currentProjectStatus,currentProjectChoices};},[currentProfile,currentProfileStatus,currentProjects,currentProjectStatus,currentProjectChoices]);
 const load=useCallback(async()=>{
  if(!key||!active()||!primary&&(hostedFeatureUnavailable("resume-private")||!path))return;
  request.current?.abort();const ctl=new AbortController();request.current=ctl;setData(null);setError("");setLoading(true);
  try{
   if(initialSnapshot){
    // Metadata only: never rerun an already evaluated review or silently change historical context.
    const {data:metadata}=await axios.get(API_ORIGIN+(primary?"/api/resumes/"+encodeURIComponent(account.email):portfolioEndpoint),{signal:ctl.signal,timeout:8000});
    const current=primary?primaryMetadataRow(metadata,account):portfolioRecords(metadata)?.find(x=>x.recordId===key);
    if(!active()||ctl.signal.aborted)return;
    if(!sameReviewRecord(row,current)||!matchesReviewData(row,initialSnapshot.data)){onInvalidate(key);throw new Error("Changed record");}
    setData(initialSnapshot.data);return;
   }
   const response=await axios.get(primary?endpoint:API_ORIGIN+path+"/review",{signal:ctl.signal,params:resumeReviewParams(chosenRole)});
   if(!active()||ctl.signal.aborted)return;
   const result=response.data;
   if(!resumeResultAvailable(result)||(chosenRole!==null&&(result.targetRole??"")!==chosenRole)||row.uploadedAt&&!matchesReviewData(row,result)){onInvalidate(key);throw new Error("Unconfirmed result");}
   const frozen=latestContext.current;
   setProfile(frozen.currentProfile);setProfileStatus(frozen.currentProfileStatus);setProjects(frozen.currentProjects);setProjectStatus(frozen.currentProjectStatus);setProjectChoices(frozen.currentProjectChoices);
   setData(result);setConfirmedGaps([]);
  }catch{if(active()&&!ctl.signal.aborted){setData(null);setError(initialSnapshot?"This saved document could not be confirmed or has changed. Return to the portfolio and review the current record again.":"This saved resume review is unavailable. Retry or return to your portfolio.");onInvalidate(key);}}
  finally{if(active()&&!ctl.signal.aborted)setLoading(false);}
 },[key,primary,path,active,row,account,chosenRole,initialSnapshot,onInvalidate]);
 useEffect(()=>{alive.current=true;let cancelled=false;if(initialSnapshot||currentProfileStatus!=="loading"&&currentProjectStatus!=="loading")queueMicrotask(()=>{if(!cancelled)load();});return()=>{cancelled=true;alive.current=false;request.current?.abort();downloadRequest.current?.abort();};},[load,initialSnapshot,currentProfileStatus,currentProjectStatus]);
 const view=resumeCenterReview(data,context,{personal:true,profile,projects,description:reviewContext?.description||"",selectedProject:chosenProject}),ready=view.ready;
 useEffect(()=>{
   if(!data||loading||!active())return;
   const reviewedRow=primary?primaryReviewRow(data):row;
   const snapshot=makeSessionReview({row:reviewedRow,data,context:{...(reviewContext||freshReviewContext()),projectId:chosenProject?.id||""},profile,profileStatus,projects,projectStatus,projectChoices,confirmed:confirmedGaps,view:resumeCenterReview(data,context,{personal:true,profile,projects,description:reviewContext?.description||"",selectedProject:chosenProject})});
   if(snapshot)onSaveReview(key,snapshot);
 },[active,data,loading,primary,row,key,reviewContext,chosenProject,profile,profileStatus,projects,projectStatus,projectChoices,confirmedGaps,context,onSaveReview]);
 if(!row||!key||!primary&&(hostedFeatureUnavailable("resume-private")||!path))return <><PageHeader icon={FileSearch} title="Portfolio Resume Review" description="Select a saved document to review its evidence." headingId="resume-center-view-heading" headingTabIndex={-1} actions={<button type="button" className={btn+" career-page-action"} onClick={()=>onBack(!!error)}>Back to Resume Center</button>}/>{modeNav}<section className={card}><p>This record was not selected in the current session. Return to your resume portfolio and open a saved resume.</p></section></>;
 async function original(){
  if(!active()||downloading)return;
  downloadRequest.current?.abort();const ctl=new AbortController();downloadRequest.current=ctl;setDownloading(true);setError("");
  try{const response=await axios.get(API_ORIGIN+(primary?"/api/resumes/file":path+"/file"),{signal:ctl.signal,responseType:"blob"});if(active()&&!ctl.signal.aborted)download(response.data,primary?"resume.pdf":"careeros-portfolio-resume.pdf");}
  catch{if(active()&&!ctl.signal.aborted)setError("PDF download unavailable.");}
  finally{if(active()&&!ctl.signal.aborted)setDownloading(false);}
 }
 function report(){if(!active()||!ready)return;const text=resumeCenterReport(data,view);if(text)download(new Blob([text],{type:"text/plain;charset=utf-8"}),"careeros-portfolio-resume-review.txt");}
 return <>
  <PageHeader icon={FileSearch} title={primary?"Resume Review":"Portfolio Resume Review"} description="Review the selected saved document and its actual evidence." headingId="resume-center-view-heading" headingTabIndex={-1} actions={<><button type="button" className={btn+" career-page-action"} onClick={()=>onBack(!!error)}>Back to Resume Center</button><button type="button" className={btn+" career-page-action"} disabled={loading||!data} onClick={onEdit}>Re-analyze</button>{!hostedFeatureUnavailable("resume-private")&&<><ResumeOriginalPreview account={account} primary={primary} recordId={primary?undefined:row.recordId} disabled={downloading||loading||!data}/><button type="button" className={btn+" career-page-action"} disabled={downloading||loading||!data} onClick={original}><Download size={16}/>Download PDF</button></>}{ready&&<button type="button" className={btn+" career-page-action primary"} onClick={report}><Download size={16}/>Download Report</button>}{ready&&!hostedFeatureUnavailable("resume-private")&&<button className={btn+" career-page-action"} onClick={()=>{offerRefinement(account,{row:primary?primaryReviewRow(data):row,data,context:reviewContext});navigate("/resume-refinement");}}>Refine This Resume</button>}</>}/>{modeNav}<p className="resume-review-muted">{row.fileName||row.label} · {initialSnapshot?(data?"Last evaluated review in this signed-in session; the document revision was confirmed. No new analysis was run.":"Confirming the document revision before reopening the session review."):"Fresh review of the selected saved PDF using the chosen context. No historical report was retrieved."} Other saved PDFs are unchanged.</p>
  <ReviewContextStrip data={data} view={view} loading={loading} application={context} purpose={reviewContext?.purpose} opportunity={reviewContext?.opportunity} subtype={reviewContext?.subtype} fileName={row.fileName} uploadedLabel={row.uploadedLabel}/>
  {loading&&<p role="status" className={card}>{initialSnapshot?"Confirming the saved document revision…":"Reviewing the selected saved PDF…"}</p>}
  {error&&<section className={card}><p role="alert" className="resume-review-error">{error}</p><button type="button" className={btn} disabled={loading} onClick={load}>Retry review</button></section>}
  {!loading&&!ready&&!error&&<ReviewResultHero view={view} data={data}/>}
  {data&&!loading&&<EligibilityGateNotice eligibility={reviewContext?.eligibility}/>}
  {ready&&<ResumeReviewPresentation view={view} data={data} application={context} purpose={reviewContext?.purpose} opportunity={reviewContext?.opportunity} subtype={reviewContext?.subtype} customName={reviewContext?.customName} customDescription={reviewContext?.customDescription} jd={reviewContext?.jd} required={reviewContext?.required} preferred={reviewContext?.preferred} responsibilities={reviewContext?.responsibilities} eligibility={reviewContext?.eligibility} confirmed={confirmedGaps} personal onNavigate={navigate} onPrepareResume={!hostedFeatureUnavailable("resume-private")?()=>openInterviewResume(navigate,primary?primaryReviewRow(data):row,account):undefined}
   rolePanel={<><RoleSections view={view} data={data} navigate={navigate}/><DirectionPanel data={data} view={view} navigate={navigate} personal/></>}
   atsPanel={<AtsResults data={data} view={view}/>}
   companyPanel={<CompanyMatchPanel data={data} view={view} {...(reviewContext||{})} onEdit={onEdit}/>}
   sourcePanel={<SourceEvidencePanel data={data} view={view} listingProvided={!!(reviewContext?.jd||reviewContext?.required||reviewContext?.preferred||reviewContext?.responsibilities)}/>}
   gapPanel={<SkillGapsPanel data={data} view={view} {...(reviewContext||{})} confirmed={confirmedGaps} setConfirmed={setConfirmedGaps} navigate={navigate} personal/>}
   recruiterPanel={<RecruiterPanel data={data} view={view} navigate={navigate} personal/>}
   contextPanel={<ContextCard model={view.contextModel} profileStatus={profileStatus} projectStatus={projectStatus} role={data?.targetRole||""} year={data?.academicStage||profile?.year||"Unknown"} application={context}/>}
   improvementPanel={<><OpportunityImprovements data={data} view={view} {...(reviewContext||{})} navigate={navigate} personal/><GrowthSections view={view} context={context}/></>} projectPanel={<ProjectSuggestion choices={projectChoices} consent={projectConsent} setConsent={setProjectConsent} selectedId={selectedProjectId} setSelectedId={setSelectedProjectId} suggestion={resumeProjectInclusion(chosenProject,data)}/>} technicalPanel={<TechnicalReviewDetails view={view}/>}/>}
  {!ready&&data&&<TechnicalReviewDetails view={view}/>}
 </>;
}
function ReviewWorkspace({modeNav,mutation,account,onTemporary,onMutation,screen,onOpen,onResult,getEpoch,sessionReviews,onSaveReview,onInvalidate,onPortfolioRecords}){
 const confirmAction=useConfirmation();
 const navigate=useNavigate(),[searchParams]=useSearchParams(),navigationType=useNavigationType(),location=useLocation();
 const handoffId=location.state?.opportunityHandoffId;
 const [handoff]=useState(()=>screen==="details"&&location.pathname==="/resume-center"?peekOpportunityHandoff(account,"analysis",handoffId):null);
 useEffect(()=>{if(handoff)takeOpportunityHandoff(account,"analysis",handoffId);},[account,handoff,handoffId]);
 const [handoffVisible,setHandoffVisible]=useState(!!handoff);
 const targetAts=searchParams.get("tab")==="ats";
 const uploadRef=useRef(null),uploadFocusHandled=useRef(false),initialAts=useRef(targetAts);
 const alive=useRef(true),operation=useRef(null),atsRef=useRef(null),atsInput=useRef(null),deepLinkHandled=useRef(false),atsInteractedRef=useRef(false);
 const active=useCallback(()=>alive.current&&getAccount()===account,[account]);
 const [jd,setJd]=useState(handoff?.text||""),[atsOpen,setAtsOpen]=useState(targetAts||!!handoff),[required,setRequired]=useState(""),[preferred,setPreferred]=useState(""),[responsibilities,setResponsibilities]=useState(""),[eligibility,setEligibility]=useState({...EMPTY_ELIGIBILITY}),[confirmedGaps,setConfirmedGaps]=useState([]);
 const [contextRevision,setContextRevision]=useState(0),[reviewedRevision,setReviewedRevision]=useState(null);
 const [purpose,setPurpose]=useState(targetAts||handoff?"opportunity":"general"),[documentSource,setDocumentSource]=useState(screen==="upload"?"new":"auto"),[selectedArchive,setSelectedArchive]=useState(null),[archiveReady,setArchiveReady]=useState(false);
 const [replacementRow,setReplacementRow]=useState(null);
 const [portfolioRow,setPortfolioRow]=useState(null),[portfolioContext,setPortfolioContext]=useState(null),[portfolioSnapshot,setPortfolioSnapshot]=useState(null),[portfolioMutating,setPortfolioMutating]=useState(false);
 const onPortfolioMutation=useCallback(value=>{setPortfolioMutating(value);onMutation(value);},[onMutation]);
 const changed=(setter,value)=>{setter(value);setContextRevision(n=>n+1);setConfirmedGaps([]);};
 const jdError=journeyTextError(jd,{label:"Job description",max:JD_LIMIT,multiline:true});
 const revealAts=useCallback(()=>{if(!active())return;setAtsOpen(true);requestAnimationFrame(()=>{if(active()){focusResumeTarget(atsRef.current,atsInput.current);}});},[active]);
 const fileInput=useRef(null),selection=useRef(0),request=useRef(null),nameRequest=useRef(null),uploadId=useRef(null);
 const [ownConfirmed,setOwnConfirmed]=useState(false),[nameCue,setNameCue]=useState(null),[nameChecking,setNameChecking]=useState(false),[nameError,setNameError]=useState("");
 const [fileChecking,setFileChecking]=useState(false),[fileError,setFileError]=useState(""),[dragging,setDragging]=useState(false),[documentUpdating,setDocumentUpdating]=useState(false);
 const [data,setData]=useState(null),[loading,setLoading]=useState(true),[busy,setBusy]=useState(false),[error,setError]=useState(""),[notice,setNotice]=useState(""),[file,setFile]=useState(null);
 const [roleChoice,setRoleChoice]=useState(handoff?.reviewRole||""),[activeOverride,setActiveOverride]=useState(""),[contextChoice,setContext]=useState(handoff?.type||GENERAL_CONTEXT),[company,setCompany]=useState(handoff?.company||""),[companyDescription,setCompanyDescription]=useState(handoff?"Listing title supplied by you: "+handoff.title:"");
 const [description,setDescription]=useState(""),[profile,setProfile]=useState(null),[profileStatus,setProfileStatus]=useState("loading"),[projects,setProjects]=useState(null),[projectStatus,setProjectStatus]=useState("loading");
 const [projectChoices,setProjectChoices]=useState([]),[projectConsent,setProjectConsent]=useState(false),[selectedProjectId,setSelectedProjectId]=useState("");
 const chosenProject=selectedResumeProject(projectChoices,selectedProjectId,projectConsent);
 const [opportunitySubtype,setOpportunitySubtype]=useState(""),[customOpportunityName,setCustomOpportunityName]=useState(handoff?.type==="Custom opportunity"?handoff.title:""),[customOpportunityDescription,setCustomOpportunityDescription]=useState("");
 const context=baseApplication(contextChoice??GENERAL_CONTEXT);
 useEffect(()=>{
   const controller=new AbortController();
   axios.get(API_ORIGIN+"/api/student-profile/"+encodeURIComponent(account.email),{signal:controller.signal,timeout:8000}).then(({data:raw})=>{if(active()&&!controller.signal.aborted){const safe=ownResumeProfile(raw);setProfile(safe);setProfileStatus(safe?"ready":"unavailable");}}).catch(()=>{if(active()&&!controller.signal.aborted)setProfileStatus("unavailable");});
   axios.get(API_ORIGIN+"/api/portfolio/me",{signal:controller.signal,timeout:8000}).then(({data:raw})=>{if(active()&&!controller.signal.aborted){const safe=ownResumeProjects(raw);setProjects(safe);setProjectChoices(safe?resumeProjectChoices(raw):[]);setProjectStatus(safe?"ready":"unavailable");}}).catch(()=>{if(active()&&!controller.signal.aborted)setProjectStatus("unavailable");});
   return()=>controller.abort();
 },[account,active]);
 const chosenOverride=isTargeted(purpose)?(roleChoice===roleDefault?null:normalizeReviewRole(roleChoice)):"";
 const companyError=companyContextError(company),companyDetailsError=companyDescriptionError(companyDescription);
 const rolePending=chosenOverride!==activeOverride;
 const load=useCallback(async (post=false,role=null)=>{
   if(!active())return false;request.current?.abort();const controller=new AbortController();request.current=controller;
   setActiveOverride(normalizeReviewRole(role));setLoading(true);setData(null);setError("");setNotice("");
   const options={params:resumeReviewParams(role),signal:controller.signal};
   try{const r=post?await axios.post(endpoint,{},options):await axios.get(endpoint,options);if(!active()||controller.signal.aborted)return false;if(!r.data||typeof r.data.status!=="string")throw Error("Invalid review");const requested=normalizeReviewRole(role);if(requested!==null&&(r.data.targetRole??"")!==requested)throw Error("Mismatched review role");setData(r.data);return r.data;}
   catch(e){if(active()&&!controller.signal.aborted)setError(e.response?.status===401||e.response?.status===403?"Please sign in again or check whether this review is enabled.":e.response?.status===400?"The selected review role is unavailable. Choose a supported role or general review.":"Review could not be loaded. Try again when the service is available.");return false;}
   finally{if(active()&&!controller.signal.aborted&&request.current===controller)setLoading(false);}
 },[active]);
 useEffect(()=>{alive.current=true;let cancelled=false;Promise.resolve().then(()=>{if(!cancelled)load(false,"");});return()=>{cancelled=true;alive.current=false;request.current?.abort();operation.current?.abort();nameRequest.current?.abort();onMutation(false);};},[load,onMutation]);
 useEffect(()=>{
  if(!targetAts){deepLinkHandled.current=false;atsInteractedRef.current=false;initialAts.current=false;return;}
  if(loading||deepLinkHandled.current)return;
  // Deep links wait for the preceding evidence cards to finish loading. Honor
  // a student's manual open/close before the load settles; never refocus on reanalysis.
  const timer=setTimeout(()=>{if(!active()||deepLinkHandled.current)return;deepLinkHandled.current=true;if(!atsInteractedRef.current){if(initialAts.current||navigationType==="PUSH")revealAts();else setAtsOpen(true);}},30);
  return()=>clearTimeout(timer);
 },[targetAts,loading,revealAts,active,navigationType]);
 useEffect(()=>{
  if(screen!=="upload"){uploadFocusHandled.current=false;return;}
  if(loading||uploadFocusHandled.current||navigationType!=="PUSH")return;
  const timer=setTimeout(()=>{if(active()&&uploadRef.current){uploadFocusHandled.current=true;focusResumeTarget(uploadRef.current);}},30);
  return()=>clearTimeout(timer);
 },[screen,loading,navigationType,active]);
  function clearSelectedFile(){
    selection.current++;uploadId.current=null;nameRequest.current?.abort();
    setFile(null);setOwnConfirmed(false);setFileError("");setNameCue(null);setNameError("");setNameChecking(false);setFileChecking(false);setDragging(false);
    if(fileInput.current)fileInput.current.value="";
  }
  function chooseSource(value){
    if(value===source)return;
    setReplacementRow(null);clearSelectedFile();setArchiveReady(false);setDocumentSource(value);setSelectedArchive(null);setContextRevision(n=>n+1);setConfirmedGaps([]);
  }
  function choosePurpose(value){
    changed(setPurpose,value);
    if(!isTargeted(value))setRoleChoice("");
    if(!isOpportunity(value)){setCompany("");setCompanyDescription("");setJd("");setRequired("");setPreferred("");setResponsibilities("");setEligibility({...EMPTY_ELIGIBILITY});setAtsOpen(false);}
  }
  function resetSetup(next){
    setReplacementRow(null);setHandoffVisible(false);clearSelectedFile();setArchiveReady(false);setSelectedArchive(null);setDocumentSource(next==="upload"?"new":"auto");setPurpose(next==="ats"?"opportunity":"general");setRoleChoice("");setContext(GENERAL_CONTEXT);setOpportunitySubtype("");setCustomOpportunityName("");setCustomOpportunityDescription("");setCompany("");setCompanyDescription("");setJd("");setRequired("");setPreferred("");setResponsibilities("");setEligibility({...EMPTY_ELIGIBILITY});setAtsOpen(next==="ats");setDescription("");setProjectConsent(false);setSelectedProjectId("");setConfirmedGaps([]);setContextRevision(n=>n+1);
  }
  function formReviewContext(){return {application:context,purpose,opportunity:contextChoice,subtype:opportunitySubtype,customName:customOpportunityName,customDescription:customOpportunityDescription,role:chosenOverride,roleChoice,description,jd,required,preferred,responsibilities,eligibility,company,companyDescription,projectId:chosenProject?.id||""};}
  function showSavedReview(row){
    if(!active()||busy||loading||!reviewKey(row)||!row.primary&&hostedFeatureUnavailable("resume-private"))return;
    const old=sessionReviewFor(sessionReviews,row);
    if(!old)onInvalidate(reviewKey(row));
    setPortfolioRow(row);setPortfolioSnapshot(old);setPortfolioContext(old?.context||freshReviewContext());onOpen("portfolio-record");
  }
  function reanalyzeSaved(row,prior){
    if(!active()||!reviewKey(row))return;
    const previous=prior?.context||freshReviewContext();
    resetSetup("details");
    setDocumentSource(row.primary?"current":"archive");setSelectedArchive(row.primary?null:row);
    setPurpose(previous.purpose||"general");setRoleChoice(previous.roleChoice??previous.role??"");setContext(previous.opportunity||previous.application||GENERAL_CONTEXT);setOpportunitySubtype(previous.subtype||"");setCustomOpportunityName(previous.customName||"");setCustomOpportunityDescription(previous.customDescription||"");
    setDescription(previous.description||"");setJd(previous.jd||"");setRequired(previous.required||"");setPreferred(previous.preferred||"");setResponsibilities(previous.responsibilities||"");setEligibility(previous.eligibility||{...EMPTY_ELIGIBILITY});setCompany(previous.company||"");setCompanyDescription(previous.companyDescription||"");setProjectConsent(!!previous.projectId);setSelectedProjectId(previous.projectId||"");
    onOpen("details");
  }
  function prepareArchive(){
    if(!active()||busy||loading||!selectedArchive||!archiveReady||hostedFeatureUnavailable("resume-private")||inputError)return;
    setPortfolioRow(selectedArchive);setPortfolioSnapshot(null);
    setPortfolioContext(formReviewContext());
    onOpen("portfolio-record");
  }
  async function selectFiles(files){
    const attempt=++selection.current;uploadId.current=null;setConfirmedGaps([]);setDocumentSource("new");setSelectedArchive(null);
    if(!active()||hostedFeatureUnavailable("resume-private")||busy||loading)return;
    setContextRevision(n=>n+1);
    nameRequest.current?.abort();setOwnConfirmed(false);setNameCue(null);setNameChecking(false);setNameError("");
    setFile(null);setFileError("");setDragging(false);
    const {file:candidate,error:metadataError}=singleResumePdf(files);
    if(fileInput.current)fileInput.current.value="";
    if(metadataError){setFileChecking(false);setFileError(metadataError);return;}
    setFileChecking(true);
    const invalid=await pdfHeaderError(candidate);
    if(!active()||attempt!==selection.current)return;
    setFileChecking(false);
    if(invalid){setFileError(invalid);if(fileInput.current)fileInput.current.value="";return;}
    setFile(candidate);
  }
  function onFileDrop(e){
    e.preventDefault();setDragging(false);
    if(!hostedFeatureUnavailable("resume-private")&&!busy&&!loading&&active())selectFiles(e.dataTransfer.files);
  }
  async function checkName(){
    if(isFullInvite()||hostedFeatureUnavailable("resume-private")||!file||!active()||busy||fileChecking||nameChecking)return;
    const attempt=selection.current,controller=new AbortController();nameRequest.current?.abort();nameRequest.current=controller;
    setNameChecking(true);setNameCue(null);setNameError("");
    try{
      const result=await axios.post(API_ORIGIN+PREVIEW_ENDPOINT,previewForm(file,{checkProfileName:true}),{signal:controller.signal});
      if(!active()||controller.signal.aborted||attempt!==selection.current)return;
      setNameCue(previewNameCue(result.data?.nameCue));
    }catch(e){if(active()&&!controller.signal.aborted&&attempt===selection.current)setNameError(previewError(e));}
    finally{if(active()&&!controller.signal.aborted&&attempt===selection.current)setNameChecking(false);}
  }
  async function reviewExisting(post=false){
    if(!active()||busy||loading||hostedFeatureUnavailable("resume-private")&&post||post&&!currentResumePdf(data)||inputError)return;
    const origin=screen,revision=contextRevision,epoch=getEpoch();setConfirmedGaps([]);
    if(contextChoice===null)setContext(context);
    setBusy(true);
    try{const refreshed=await load(post,chosenOverride);if(active()&&resumeResultAvailable(refreshed)){setReviewedRevision(revision);onResult("result",origin,epoch);}}
    finally{if(active())setBusy(false);}
  }
  async function upload(){
    if(hostedFeatureUnavailable("resume-private")||!file||busy||loading||fileChecking||nameChecking||!ownConfirmed||!active()||inputError||source!=="new")return;
    const invalid=pdfSelectionError(file);if(invalid){setFileError(invalid);return;}
    const uploadMode=ownResumeUploadMode(data),replacing=!!replacementRow,additional=uploadMode==="additional"&&!replacing;
    if(replacing&&(!sameReviewRecord(replacementRow,primaryReviewRow(data))||uploadMode!=="additional")){setError("The current Resume changed. Return to the portfolio and choose Replace again.");return;}
    if(!uploadMode){setError("Your saved Resume status is unavailable. Refresh before uploading.");return;}
    if(additional&&!uploadId.current){try{uploadId.current=crypto.randomUUID();}catch{setError("Secure upload is unavailable. Try a supported browser.");return;}}
    if(replacing){
      const prior=operation.current,chosenFile=selection.current,epochBefore=getEpoch();
      if(!(await confirmAction({title:"Replace current Resume?",message:"Replace only the current PDF and its extracted text with this selected file.",details:"Retired generated Resume-related caches are cleared. Additional saved PDFs and refined versions remain unchanged; download the old current PDF first if you need a copy.",confirmLabel:"Replace Resume",danger:true})))return;
      if(!active()||operation.current!==prior||selection.current!==chosenFile||getEpoch()!==epochBefore)return;
    }
    if(contextChoice===null)setContext(context);
    const epoch=getEpoch();
    const controller=new AbortController();operation.current=controller;onMutation(true);setBusy(true);setDocumentUpdating(true);setError("");setNotice("");
    try{
      if(additional){
        const {data:raw}=await axios.post(API_ORIGIN+portfolioEndpoint,portfolioForm(file,"",uploadId.current),{signal:controller.signal,...(isFullInvite()?{headers:{"X-CareerOS-Own-Resume":"true"}}:{})});
        if(!active()||controller.signal.aborted)return;
        const row=portfolioRecord(raw);if(!row)throw new Error("Unconfirmed portfolio save");
        setPortfolioRow(row);setPortfolioSnapshot(null);setPortfolioContext(formReviewContext());
        uploadId.current=null;setFile(null);setOwnConfirmed(false);setNameCue(null);setNameError("");
        if(fileInput.current)fileInput.current.value="";
        setNotice("Resume saved to your portfolio.");onResult("portfolio-record",screen,epoch);return;
      }
      const form=new FormData();form.append("email",account.email);form.append("file",file,portfolioUploadName(file));form.append("initialOnly",replacing?"false":"true");if(replacing)form.append("expectedUploadedAt",replacementRow.uploadedAt);
      await axios.post(API_ORIGIN+"/api/resumes/upload",form,{signal:controller.signal,...(isFullInvite()?{headers:{"X-CareerOS-Own-Resume":"true"}}:{})});if(!active()||controller.signal.aborted)return;onInvalidate("primary");setReplacementRow(null);setFile(null);setOwnConfirmed(false);setNameCue(null);setNameError("");if(fileInput.current)fileInput.current.value="";const refreshed=await load(false,chosenOverride);if(active()){setNotice(resumeUploadNotice(refreshed));if(resumeResultAvailable(refreshed)){setReviewedRevision(contextRevision);onResult("result",screen,epoch);}}}
    catch(e){if(active()&&!controller.signal.aborted){if(!additional&&![400,403,413,409].includes(e.response?.status))setData(null);setError(e.response?.status===413?"Upload exceeds the server file limit. Choose a PDF up to 2 MB.":e.response?.status===409?(replacing?"The current Resume changed or the selected PDF already exists in your portfolio. Return to the portfolio before replacing.":"This PDF may already be your current Resume, your portfolio may be full, or the saved document changed. Return to the portfolio to open or manage your saved PDFs."):e.response?.status===403?"Upload is unavailable in this mode.":e.response?.status===400?"Upload rejected. Choose a readable, unencrypted PDF of up to 10 pages and 2 MB.":"Upload was not confirmed. Refresh before retrying.");}}
    finally{if(active()&&!controller.signal.aborted){setBusy(false);setDocumentUpdating(false);onMutation(false);}}
  }
  async function original(){
    if(!active()||busy||!hasResume)return;
    const controller=new AbortController();operation.current=controller;setBusy(true);setError("");
    try{const r=await axios.get(API_ORIGIN+"/api/resumes/file",{responseType:"blob",signal:controller.signal});if(active()&&!controller.signal.aborted)download(r.data,"resume.pdf");}
    catch{if(active()&&!controller.signal.aborted)setError("Download failed. Refresh your resume and retry.");}finally{if(active()&&!controller.signal.aborted)setBusy(false);}
  }
  async function remove(requireCurrent=false){
    const exact=requireCurrent===true,expected=exact?primaryReviewRow(data)?.uploadedAt:null;
    if(exact&&!expected)return;
    if(hostedFeatureUnavailable("resume-private")||busy||!active())return;
    const prior=operation.current;
    if(!(await confirmAction(hasResume?{title:"Delete current Resume?",message:"Delete the current PDF, its extracted text and retired generated Resume-related caches from the active database.",details:"Additional PDFs, refined versions, older manually entered interview content, downloads and backups remain unchanged.",confirmLabel:"Delete Resume",danger:true}:{title:"Clear retired Resume records?",message:"Clear any remaining retired generated Resume-related records in the active database.",details:"This does not delete your profile, projects, tracker, local roadmap progress, manually entered interview history, downloads or backups.",confirmLabel:"Clear records",danger:true})))return;
    if(!active()||operation.current!==prior)return;
    const controller=new AbortController();operation.current=controller;onMutation(true);setBusy(true);setDocumentUpdating(true);setError("");setNotice("");
    try{await axios.delete(API_ORIGIN+"/api/resumes/"+encodeURIComponent(account.email),{signal:controller.signal,...(exact?{params:{expectedUploadedAt:expected}}:{})});if(!active()||controller.signal.aborted)return;onInvalidate("primary");setProjectConsent(false);setSelectedProjectId("");const refreshed=await load(false,activeOverride);if(active())setNotice(refreshed?"Current PDF, extracted text and retired generated resume-related caches were removed from the active database.":"PDF, extracted text and retired generated resume-related cache deletion confirmed, but review reload failed. Refresh again.");}catch{if(active()&&!controller.signal.aborted){setData(null);setError(exact?"Deletion was not confirmed. The current Resume may have changed. Refresh the portfolio before retrying.":"Deletion was not confirmed. Refresh and retry.");}}finally{if(active()&&!controller.signal.aborted){setBusy(false);setDocumentUpdating(false);onMutation(false);}}
  }
 const staleResult=rolePending||(reviewedRevision===null?contextRevision!==0:reviewedRevision!==contextRevision);
 const view=resumeCenterReview(data,context,{personal:true,profile,projects,description,selectedProject:chosenProject}),ready=view.ready,hasResume=currentResumePdf(data),showReanalyze=mayReanalyzeResume(data,{loading,documentUpdating,hosted:hostedFeatureUnavailable("resume-private")});
 const source=sourceKind(documentSource,{hasResume,upload:screen==="upload"});
 const inputError=(contextChoice==="Custom opportunity"&&(companyContextError(customOpportunityName)||companyDescriptionError(customOpportunityDescription)))||applicantDescriptionError(description)||(isOpportunity(purpose)&&(companyError||companyDetailsError||jdError||requirementError(required,"Required criteria")||requirementError(preferred,"Preferred criteria")||requirementError(responsibilities,"Responsibilities")));
 const summary={personal:true,candidate:profile?[profile.year,profile.branch].filter(Boolean).join(" · "):"Recorded profile unavailable",source:source==="current"&&hasResume?(portfolioFileName(data?.fileName)||"Current saved PDF"):source==="archive"?selectedArchive?.fileName||selectedArchive?.label:source==="new"?file?.name:null,purpose,role:roleChoice===roleDefault?profile?.role:roleChoice,application:[contextChoice,opportunitySubtype,contextChoice==="Custom opportunity"?customOpportunityName:null].filter(Boolean).join(" · "),listing:!!(jd||required||preferred||responsibilities),eligibility:eligibleCriteriaEntered(eligibility),project:!!chosenProject,description:!!description.trim()};
 const blocked=busy||loading||!!inputError||!!replacementRow&&!sameReviewRecord(replacementRow,primaryReviewRow(data))||(source==="current"?!hasResume:source==="archive"?!(selectedArchive&&archiveReady):hostedFeatureUnavailable("resume-private")||!file||!ownConfirmed||fileChecking||nameChecking||!!fileError||!ownResumeUploadMode(data));
 const primaryRow=primaryReviewRow(data);
 useEffect(()=>{if(!loading&&sessionReviews.primary&&!sessionReviewFor(sessionReviews,primaryReviewRow(data)))onInvalidate("primary");},[loading,data,sessionReviews,onInvalidate]);
 useEffect(()=>{
   if(!active()||screen!=="result"||staleResult||reviewedRevision===null||!hasResume||loading||profileStatus==="loading"||projectStatus==="loading")return;
   const snapshot=makeSessionReview({row:primaryReviewRow(data),data,context:{application:context,purpose,opportunity:contextChoice,subtype:opportunitySubtype,customName:customOpportunityName,customDescription:customOpportunityDescription,role:chosenOverride,roleChoice,description,jd,required,preferred,responsibilities,eligibility,company,companyDescription,projectId:chosenProject?.id||""},profile,profileStatus,projects,projectStatus,projectChoices,confirmed:confirmedGaps,view:resumeCenterReview(data,context,{personal:true,profile,projects,description,selectedProject:chosenProject})});
   if(snapshot)onSaveReview("primary",snapshot);
 },[active,screen,staleResult,reviewedRevision,hasResume,loading,data,context,purpose,contextChoice,opportunitySubtype,customOpportunityName,customOpportunityDescription,chosenOverride,roleChoice,description,jd,required,preferred,responsibilities,eligibility,company,companyDescription,chosenProject,profile,profileStatus,projects,projectStatus,projectChoices,confirmedGaps,onSaveReview]);
 function report(){if(!active()||staleResult||!ready)return;const text=resumeCenterReport(data,resumeCenterReview(data,context));if(text)download(new Blob([text],{type:"text/plain;charset=utf-8"}),"careeros-resume-review.txt");}
 if(screen==="builder")return <ResumeBuilder account={account} profileContext={hostedFeatureUnavailable("resume-private")?null:profile} onBack={()=>onOpen("overview")} onAnalyze={(generated,selectedContext)=>{
  if(!active()||hostedFeatureUnavailable("resume-private"))return;
  // A new draft review must not inherit a previous document's unconfirmed listing,
  // name cue or selection. Only recognized, intentionally handed-off choices survive.
  selection.current++;uploadId.current=null;nameRequest.current?.abort();
  setFile(null);setFileError("");setOwnConfirmed(false);setNameCue(null);setNameError("");setNameChecking(false);setFileChecking(false);
  setHandoffVisible(false);const handoff=builderReviewContext(selectedContext);
  setContextRevision(n=>n+1);setRoleChoice(handoff.role);setContext(handoff.application);setOpportunitySubtype("");setCustomOpportunityName("");setCustomOpportunityDescription("");setPurpose(purposeFromContext(handoff.role,handoff.application));setDocumentSource("new");setSelectedArchive(null);
  setJd("");setRequired("");setPreferred("");setResponsibilities("");setEligibility({...EMPTY_ELIGIBILITY});setConfirmedGaps([]);setDescription("");setCompany("");setCompanyDescription("");setProjectConsent(false);setSelectedProjectId("");
  onOpen("upload");
  if(generated instanceof File)selectFiles([generated]);
 }}/>;
 if(screen==="portfolio-record")return <PortfolioReviewWorkspace modeNav={modeNav} key={navigationType==="POP"?"unbound":reviewKey(portfolioRow)||"none"} account={account} row={navigationType==="POP"?null:portfolioRow} reviewContext={portfolioContext} initialSnapshot={portfolioSnapshot} {...{profile,profileStatus,projects,projectStatus,projectChoices,navigate}} onBack={refresh=>{onOpen("overview");if(refresh&&portfolioRow?.primary)load(false,"");}} onEdit={()=>reanalyzeSaved(portfolioRow,sessionReviewFor(sessionReviews,portfolioRow))} onSaveReview={onSaveReview} onInvalidate={onInvalidate}/>;
 if(screen==="overview")return <ResumeOverview {...{data,view,profile,profileStatus,projects,loading,rolePending:staleResult,error,notice,account,sessionReviews,primaryRow}} busy={busy||portfolioMutating||profileStatus==="loading"||projectStatus==="loading"} hosted={hostedFeatureUnavailable("resume-private")} allowTemporary={!IS_HOSTED_BUILD} onOpen={next=>{if(["result","details","upload","ats"].includes(next)){resetSetup(next);onOpen(next==="result"?"details":next);return;}onOpen(next);}} onNavigate={navigate} onDownload={original} onReplace={()=>{if(primaryRow?.uploadedAt&&active()&&!busy&&!loading){resetSetup("upload");setReplacementRow(primaryRow);onOpen("upload");}}} onDelete={()=>remove(true)} onRetry={()=>load(false,activeOverride)} onPortfolioMutation={onPortfolioMutation} onPortfolioReview={showSavedReview} onPortfolioReanalyze={row=>reanalyzeSaved(row,sessionReviewFor(sessionReviews,row))} onPortfolioRecords={onPortfolioRecords} onPortfolioRemoved={id=>{if(active()){onInvalidate(id);setPortfolioRow(old=>old?.recordId===id?null:old);}}}/>;
 if(screen==="result")return <>
  <PageHeader icon={FileSearch} title="Resume Review" description="Review the text evidence and decide what you can truthfully improve." headingId="resume-center-view-heading" headingTabIndex={-1} actions={<><button type="button" className={btn+" career-page-action"} onClick={()=>{onOpen("overview");}}>Back to Resume Center</button><button type="button" className={btn+" career-page-action"} onClick={()=>{clearSelectedFile();setDocumentSource("current");setSelectedArchive(null);onOpen("details");}}>Edit review context</button>{hasResume&&!staleResult&&<ResumeOriginalPreview account={account} primary disabled={busy||loading}/>} {showReanalyze&&<button type="button" disabled={busy||loading||staleResult} onClick={()=>reanalyzeSaved(primaryRow,sessionReviewFor(sessionReviews,primaryRow))} className={btn+" career-page-action"}><RefreshCw size={16}/>Reanalyze Resume</button>}{ready&&!staleResult&&<button type="button" disabled={busy||loading} onClick={report} className={btn+" career-page-action primary"}><Download size={16}/>Download Report</button>}{ready&&!staleResult&&!hostedFeatureUnavailable("resume-private")&&<button className={btn+" career-page-action"} onClick={()=>{offerRefinement(account,{row:primaryReviewRow(data),data,context:{opportunity:contextChoice,subtype:opportunitySubtype,customName:customOpportunityName,customDescription:customOpportunityDescription,role:data.targetRole||"",company,description,jd,required,preferred,responsibilities,eligibility}});navigate("/resume-refinement");}}>Refine This Resume</button>}<AiFeatureLink feature="RESUME_CENTER" className={btn+" career-page-action"} disabled={mutation}>AI guidance</AiFeatureLink></>}/>{modeNav}
  {reviewedRevision===null&&!loading&&hasResume&&!staleResult&&<p className="resume-review-muted">Fresh general review loaded; no prior session report is available after a reload.</p>}{file&&!staleResult&&<p className="resume-review-muted">A replacement file is selected but has not been uploaded. This result covers only your current saved PDF.</p>}
  <ReviewContextStrip view={view} data={data} stale={staleResult} loading={loading} application={context} purpose={purpose} opportunity={contextChoice} subtype={opportunitySubtype}/>
  {(!ready||staleResult)&&<ReviewResultHero view={view} data={data} stale={staleResult} loading={loading}/>}
    {loading&&<p className={card} role="status">Reviewing your current PDF and profile…</p>}
    {error&&<section className={card}><p role="alert" className="resume-review-error">{error}</p>{!loading&&!busy&&<div><button type="button" className={btn} onClick={()=>reviewExisting(false)}>Retry review</button></div>}</section>}
    {notice&&<section className={card}><p role="status" className="resume-review-notice">{notice}</p>{notice===UPLOAD_REVIEW_RETRY&&!error&&!loading&&!busy&&<div><button type="button" className={btn} onClick={()=>reviewExisting(false)}>Retry review</button></div>}</section>}
    {data&&!ready&&!["RESUME_REQUIRED","TEXT_UNAVAILABLE"].includes(data.status)&&<section className={card}><Heading icon={AlertCircle} title="Review not available yet"/><p>{data.message||"The current review is unavailable. Refresh or choose a readable text-based PDF."}</p></section>}


  {data&&!loading&&!staleResult&&<EligibilityGateNotice eligibility={eligibility}/>}
  {ready&&!staleResult&&<ResumeReviewPresentation view={view} data={data} application={context} purpose={purpose} opportunity={contextChoice} subtype={opportunitySubtype} customName={customOpportunityName} customDescription={customOpportunityDescription} {...{jd,required,preferred,responsibilities,eligibility}} confirmed={confirmedGaps} personal onNavigate={navigate} onPrepareResume={!hostedFeatureUnavailable("resume-private")?()=>openInterviewResume(navigate,primaryReviewRow(data),account):undefined}
    rolePanel={<><RoleSections view={view} data={data} navigate={navigate}/><DirectionPanel data={data} view={view} navigate={navigate} personal/></>}
    atsPanel={<AtsResults data={data} view={view}/>}
    companyPanel={<CompanyMatchPanel data={data} view={view} {...{jd,required,preferred,responsibilities,company,companyDescription,eligibility}} onEdit={()=>{choosePurpose("opportunity");setAtsOpen(true);setDocumentSource("current");setSelectedArchive(null);onOpen("ats");}}/>}
    sourcePanel={<SourceEvidencePanel data={data} view={view} listingProvided={!!(jd||required||preferred||responsibilities)}/>}
    gapPanel={<SkillGapsPanel data={data} view={view} {...{jd,required,preferred,responsibilities}} confirmed={confirmedGaps} setConfirmed={setConfirmedGaps} navigate={navigate} personal/>}
    recruiterPanel={<RecruiterPanel data={data} view={view} navigate={navigate} personal/>}
    contextPanel={<ContextCard model={view.contextModel} profileStatus={profileStatus} projectStatus={projectStatus} role={data?.targetRole||""} year={data?.academicStage||profile?.year||"Unknown"} application={context}/>}
    improvementPanel={<><OpportunityImprovements data={data} view={view} {...{jd,required,preferred,responsibilities,eligibility}} onEdit={()=>{choosePurpose("opportunity");setAtsOpen(true);setDocumentSource("current");setSelectedArchive(null);onOpen("ats");}} navigate={navigate} personal/><GrowthSections view={view} context={context}/></>}
    projectPanel={<ProjectSuggestion choices={projectChoices} consent={projectConsent} setConsent={setProjectConsent} selectedId={selectedProjectId} setSelectedId={setSelectedProjectId} suggestion={resumeProjectInclusion(chosenProject,data)}/>}
    technicalPanel={<TechnicalReviewDetails view={view}/>}/>}
  {!ready&&!staleResult&&<TechnicalReviewDetails view={view}/>}
  {!hostedFeatureUnavailable("resume-private")&&hasResume&&<section className={card}><Heading icon={FileText} title="Manage your private PDF"/><p className="resume-review-muted">Upload another version to keep this PDF, or delete this one explicitly. The original PDF remains private to your signed-in account.</p><div className="resume-review-actions"><button type="button" disabled={busy||loading} onClick={original} className={btn}><Download size={16}/>Download PDF</button><button type="button" disabled={busy||loading} onClick={()=>{resetSetup("upload");onOpen("upload");}} className={btn}><Upload size={16}/>Upload another Resume</button><button type="button" disabled={busy||loading} onClick={remove} className={btn+" resume-review-danger"}><Trash2 size={16}/>Delete PDF</button></div></section>}
  <section className={card}><Heading icon={ClipboardList} title="Continue with your next step"/><p className="resume-review-muted">Use the review to decide what to improve. Resume Refinement opens a separate editable text draft, not your original PDF.</p><div className="resume-review-actions"><button type="button" className={btn} onClick={()=>{if(ready&&!staleResult&&!hostedFeatureUnavailable("resume-private"))offerRefinement(account,{row:primaryReviewRow(data),data,context:{opportunity:contextChoice,subtype:opportunitySubtype,role:data.targetRole||"",company,description,jd,required,preferred,responsibilities,eligibility}});navigate("/resume-refinement");}}>Open editable draft</button><button type="button" className={btn} onClick={()=>navigate("/project-intelligence")}>Document project evidence</button></div></section>
 </>;
 return <>
  <PageHeader icon={FileSearch} title="Resume Analysis" description="Choose a document, confirm ownership and optionally add a target." headingId="resume-center-view-heading" headingTabIndex={-1}/>{modeNav}<p className="resume-review-muted">Nothing is uploaded until you choose Analyze or an explicit name check.</p>
    <section ref={uploadRef} id="resume-review-context" tabIndex={-1} className={card} aria-label="Your private resume"><StepTitle number="1" icon={FileText} title="Choose the document">Text-based PDF · up to 2 MB · up to 10 pages. Select locally without uploading.</StepTitle><SavedDocumentChoices {...{account,data,hasResume,source}} archive={selectedArchive} onSource={chooseSource} onArchiveReady={setArchiveReady} onArchive={row=>{setArchiveReady(false);setSelectedArchive(row);setContextRevision(n=>n+1);}} hosted={hostedFeatureUnavailable("resume-private")} disabled={busy||loading}/><div className="resume-review-actions"><button type="button" className={btn} disabled={busy||loading} onClick={()=>onOpen("builder")}>Create a Resume first</button></div>
      {replacementRow&&source==="new"&&<div role="note" className="resume-review-caution"><strong>Replacing your current Resume PDF</strong><p>{replacementRow.fileName||"Current saved PDF"} will remain unchanged until you select your own PDF and confirm replacement. Your additional PDFs and saved refined versions are unaffected.</p><button type="button" className={btn} disabled={busy||loading} onClick={()=>{resetSetup("upload");onOpen("overview");}}>Cancel replacement</button></div>}
      {hostedFeatureUnavailable("resume-private")?<p role="note" className="resume-review-caution">PDF uploads are disabled in the closed synthetic pilot. Use the local editable draft tool below. Do not enter personal data.</p>:source==="new"&&<div className="resume-review-stack">
        <div className={"resume-review-dropzone"+(dragging?" resume-review-dropzone--active":"")} role="region" aria-label="PDF upload area" aria-busy={fileChecking} onDragOver={e=>{e.preventDefault();if(!busy&&!loading){e.dataTransfer.dropEffect="copy";setDragging(true);}}} onDragLeave={e=>{if(!(e.relatedTarget instanceof Node)||!e.currentTarget.contains(e.relatedTarget))setDragging(false);}} onDrop={onFileDrop}>
          <Upload size={27} aria-hidden="true" className="resume-review-drop-icon"/>
          <strong>Drag and drop your PDF here</strong>
          <p className="resume-review-muted">Or browse from your device. One PDF, up to 2 MB.</p>
          <input ref={fileInput} type="file" accept="application/pdf,.pdf" hidden aria-label="Choose PDF" disabled={busy||loading} onChange={e=>selectFiles(e.target.files)}/>
          <button type="button" disabled={busy||loading} onClick={()=>fileInput.current?.click()} className={btn} aria-describedby="resume-file-feedback">Browse PDF</button>
          {file&&<p className="resume-review-selected">Selected: {file.name}</p>}
        </div>
        <p id="resume-file-feedback" className={fileError?"resume-review-error":"resume-review-muted"} role={fileError?"alert":"status"}>{fileError||(fileChecking?"Checking PDF file…":file?"PDF selected. Upload when ready; the server will check readability and page count.":"Select a PDF to continue. Files are never uploaded automatically.")}</p>
        {file&&<div className="resume-review-actions"><button type="button" className={btn} disabled={busy||loading} onClick={clearSelectedFile}>Remove selected PDF</button></div>}


      </div>}
      {!hostedFeatureUnavailable("resume-private")&&hasResume&&<div className="resume-review-actions"><button type="button" disabled={busy||loading} onClick={original} className={btn}><Download size={16}/>Download PDF</button><button type="button" disabled={busy||loading} onClick={remove} className={btn+" resume-review-danger"}><Trash2 size={16}/>Delete PDF</button></div>}
      <details className="resume-review-details"><summary>Privacy and document lifecycle</summary><div className="resume-review-stack"><p><strong>What is stored:</strong> Your uploaded PDF and its extracted text are stored in the configured CareerOS database, tied to your signed-in account. Scanned images are not analyzed. The local server review does not send PDF content to an external AI provider.</p><p><strong>Replace or delete:</strong> New owned uploads save a separate version when a current PDF already exists, up to three additional versions shared with saved refinements. Use Replace on the current card to explicitly replace that PDF after confirming revision and ownership. Identical additional PDFs are not stored twice. Deleting the current PDF removes it, its extracted text and retired generated resume-related caches in the active database. Your separately entered profile, projects, roadmap progress, tracker, and manually entered interview history are not erased. Previously downloaded files, older backups, and prior third-party copies cannot be erased by these actions.</p><p>Do not upload government or student ID numbers, home addresses or unnecessary personal information. Keep PDF and report downloads private.</p>{!hostedFeatureUnavailable("resume-private")&&!hasResume&&data?.status==="RESUME_REQUIRED"&&<div className="resume-review-stack"><p className="resume-review-muted">No current PDF is stored. Older generated resume-related records may remain.</p><button type="button" disabled={busy||loading} onClick={remove} className={btn+" resume-review-danger"}><Trash2 size={16}/>Clear old resume-related records</button></div>}</div></details>
    </section>
    <OwnershipChoices personal hosted={IS_HOSTED_BUILD} disabled={busy||loading} onMine={()=>{}} onTemporary={kind=>onTemporary(null,kind)}/>
    {source==="new"&&file&&<section className="resume-review-signal" aria-label="Confirm resume ownership">
          <h3>Is this your Resume?</h3><p className="resume-review-muted">{isFullInvite()?"Only upload your own PDF. No temporary or third-party document analysis is enabled.":"Only save your own resume here. Check a name only on a document you own or have permission to review. The optional name check temporarily reads the PDF and compares a name clue; it does not verify identity, use your skills or academic stage, or save the PDF to the CareerOS database."}</p>
          {!isFullInvite()&&<div className="resume-review-actions"><button type="button" className={btn} disabled={busy||loading||fileChecking||nameChecking} onClick={checkName}>{nameChecking?"Checking name…":"Check name against my profile"}</button><button type="button" className={btn} disabled={busy||loading||fileChecking} onClick={()=>{if(active())onTemporary(file);}}>Review this file temporarily</button></div>}
          {nameCue&&<p role="status" className="resume-review-muted">{nameCueMessage(nameCue)}</p>}{nameError&&<p role="alert" className="resume-review-error">{nameError}</p>}
          <label className="resume-review-authority"><input type="checkbox" checked={ownConfirmed} disabled={busy||loading} onChange={e=>setOwnConfirmed(e.target.checked)}/>{isFullInvite()?"This is my own PDF. I consent to saving its file and extracted text in my private CareerOS account when I review it. Do not include unnecessary identifiers.":"This is my own resume. Save it privately in my portfolio when I review it."}</label>
        </section>}
    <ProfileInputCard profile={profile} status={profileStatus} projects={projects} hosted={IS_HOSTED_BUILD} disabled={busy||loading} onIndependent={()=>onTemporary(null,"independent")}/>
    {handoffVisible&&handoff&&<section className={card} aria-label="Opportunity imported into review"><h2>Opportunity carried into this review</h2><p><strong>{handoff.title}</strong>{handoff.company?" · "+handoff.company:""}</p><p className="resume-review-muted">Manually supplied opportunity details. Verify and edit the fields below. No listing lookup or review has been started.{handoff.reviewRole?"":" Choose a supported role if relevant; no role was inferred."}</p>{handoff.link&&<a href={handoff.link} target="_blank" rel="noopener noreferrer">Open supplied opportunity link</a>}</section>}
    <fieldset className="resume-review-workflow" disabled={busy||loading}><legend className="sr-only">Optional review context</legend>
    <section className={card}><PurposeChoices value={purpose} onChange={choosePurpose}/>
      <div className="resume-review-context-grid">{isTargeted(purpose)&&<label className="resume-review-field">Target role<select aria-label="Target role" value={roleChoice} onChange={e=>changed(setRoleChoice,e.target.value)}><option value="">No supported role selected</option><option value={roleDefault}>Use profile role</option>{RESUME_ROLES.map(role=><option value={role} key={role}>{role}</option>)}</select><span className="resume-review-muted">Select a reviewed role or leave blank for general guidance. No profile change.</span></label>}
      <ResumeOpportunityInput value={contextChoice} subtype={opportunitySubtype} onChange={value=>{changed(setContext,value);setOpportunitySubtype("");setCustomOpportunityName("");setCustomOpportunityDescription("");}} onSubtype={value=>changed(setOpportunitySubtype,value)} customName={customOpportunityName} customDescription={customOpportunityDescription} onCustomName={value=>changed(setCustomOpportunityName,value)} onCustomDescription={value=>changed(setCustomOpportunityDescription,value)}/></div>
      {isOpportunity(purpose)&&<><label className="resume-review-field">Company (optional)<input value={company} maxLength={150} aria-invalid={!!companyError} onChange={e=>changed(setCompany,e.target.value)} placeholder="Target company"/>{companyError&&<span role="alert">{companyError}</span>}</label><label className="resume-review-field">Company description (optional)<textarea rows={2} maxLength={COMPANY_DESCRIPTION_LIMIT} value={companyDescription} aria-invalid={!!companyDetailsError} onChange={e=>changed(setCompanyDescription,e.target.value)} placeholder="Optional context you know"/>{companyDetailsError&&<span role="alert">{companyDetailsError}</span>}</label><p className="resume-review-muted">Company name and description do not provide company-specific requirements. Enter the actual listing below.</p></>}
    </section>
    {isOpportunity(purpose)&&<section className={card}><StepTitle number="5" icon={Target} title="Company & job requirements">Optional, based only on the actual listing you provide. No automatic lookup.</StepTitle><AtsInputPanel {...{atsRef,atsInput,atsOpen,setAtsOpen,atsInteractedRef,jd,jdError,required,preferred,responsibilities}} setJd={value=>changed(setJd,value)} setRequired={value=>changed(setRequired,value)} setPreferred={value=>changed(setPreferred,value)} setResponsibilities={value=>changed(setResponsibilities,value)}/><EligibilityInput value={eligibility} onChange={value=>changed(setEligibility,value)} personal/></section>}
    <section className={card}><AdditionalInputTitle/><ApplicantDescription value={description} onChange={value=>changed(setDescription,value)} personal/><ProjectSuggestion choices={projectChoices} consent={projectConsent} setConsent={value=>changed(setProjectConsent,value)} selectedId={selectedProjectId} setSelectedId={value=>changed(setSelectedProjectId,value)} suggestion={null}/></section>
    </fieldset>
    <FinalInputSummary summary={summary} disabled={blocked} reason={inputError||"Select a document and confirm ownership where needed."}>{source==="current"?<button type="button" className={btn+" resume-review-primary"} disabled={blocked} onClick={()=>reviewExisting(false)}>Review existing Resume</button>:source==="archive"?<button type="button" className={btn+" resume-review-primary"} disabled={blocked} onClick={prepareArchive}>Analyze selected Resume</button>:<button type="button" className={btn+" resume-review-primary"} disabled={blocked} onClick={upload}><Upload size={16}/>{replacementRow?"Replace & Review Resume":"Upload & Review Resume"}</button>}</FinalInputSummary>
    {loading&&<p className={card} role="status">Reviewing your current PDF and profile…</p>}
    {error&&<section className={card}><p role="alert" className="resume-review-error">{error}</p>{!loading&&!busy&&<div><button type="button" className={btn} onClick={()=>load(false,chosenOverride)}>Retry review</button></div>}</section>}
    {notice&&<section className={card}><p role="status" className="resume-review-notice">{notice}</p>{notice===UPLOAD_REVIEW_RETRY&&!error&&!loading&&!busy&&<div><button type="button" className={btn} onClick={()=>load(false,chosenOverride)}>Retry review</button></div>}</section>}
    {data&&!ready&&!["RESUME_REQUIRED","TEXT_UNAVAILABLE"].includes(data.status)&&<section className={card}><Heading icon={AlertCircle} title="Review not available yet"/><p>{data.message||"The current review is unavailable. Refresh or choose a readable text-based PDF."}</p></section>}


 </>;
}
function TemporaryWorkspace({modeNav,account,initialFile,initialKind,onConsumed,screen,onOpen,onResult,getEpoch}){
 const alive=useRef(true),request=useRef(null),selection=useRef(0),fileInput=useRef(null);
 const atsRef=useRef(null),atsInput=useRef(null),atsInteractedRef=useRef(false);
 const active=useCallback(()=>alive.current&&getAccount()===account,[account]);
 const [kind,setKind]=useState(initialKind||"other"),[purpose,setPurpose]=useState("general");
 const [file,setFile]=useState(()=>initialFile||null),[fileChecking,setFileChecking]=useState(false),[fileError,setFileError]=useState(""),[dragging,setDragging]=useState(false),[permitted,setPermitted]=useState(false);
 const [data,setData]=useState(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const [role,setRole]=useState(""),[stage,setStage]=useState("Unknown"),[contextChoice,setContext]=useState(GENERAL_CONTEXT),[company,setCompany]=useState(""),[companyDescription,setCompanyDescription]=useState("");
 const [opportunitySubtype,setOpportunitySubtype]=useState(""),[customOpportunityName,setCustomOpportunityName]=useState(""),[customOpportunityDescription,setCustomOpportunityDescription]=useState("");
 const context=baseApplication(contextChoice);
 const [phase,setPhase]=useState("Not specified"),[branch,setBranch]=useState(""),[description,setDescription]=useState("");
 const [jd,setJd]=useState(""),[atsOpen,setAtsOpen]=useState(false),[required,setRequired]=useState(""),[preferred,setPreferred]=useState(""),[responsibilities,setResponsibilities]=useState(""),[eligibility,setEligibility]=useState({...EMPTY_ELIGIBILITY}),[confirmedGaps,setConfirmedGaps]=useState([]);
 const [contextRevision,setContextRevision]=useState(0),[reviewedRevision,setReviewedRevision]=useState(null);
 const changed=(setter,value)=>{setter(value);setContextRevision(n=>n+1);setConfirmedGaps([]);};
 const companyError=companyContextError(company),companyDetailsError=companyDescriptionError(companyDescription),jdError=journeyTextError(jd,{label:"Job description",max:JD_LIMIT,multiline:true});
 useEffect(()=>{alive.current=true;onConsumed();return()=>{alive.current=false;request.current?.abort();};},[onConsumed]);
 function clearResult(){setData(null);setError("");}
 function clearReview(){
   request.current?.abort();selection.current++;setBusy(false);setFile(null);setFileChecking(false);setFileError("");setDragging(false);setPermitted(false);clearResult();
   setReviewedRevision(null);setContextRevision(0);setPurpose("general");setRole("");setStage("Unknown");setContext(GENERAL_CONTEXT);setOpportunitySubtype("");setCustomOpportunityName("");setCustomOpportunityDescription("");setCompany("");setCompanyDescription("");setPhase("Not specified");setBranch("");setDescription("");setJd("");setRequired("");setPreferred("");setResponsibilities("");setEligibility({...EMPTY_ELIGIBILITY});setConfirmedGaps([]);setAtsOpen(false);
   if(fileInput.current)fileInput.current.value="";
 }
 function chooseKind(next){if(next===kind)return;clearReview();setKind(next);}
 function choosePurpose(next){
   changed(setPurpose,next);
   if(!isTargeted(next))setRole("");
   if(!isOpportunity(next)){setCompany("");setCompanyDescription("");setJd("");setRequired("");setPreferred("");setResponsibilities("");setEligibility({...EMPTY_ELIGIBILITY});setAtsOpen(false);}
 }
 function removeTemporaryFile(){selection.current++;setFile(null);setFileError("");setFileChecking(false);setPermitted(false);setDragging(false);clearResult();if(fileInput.current)fileInput.current.value="";}
 async function selectFiles(files){
   if(!active()||IS_HOSTED_BUILD||busy)return;
   const attempt=++selection.current;
   setFile(null);setFileError("");setDragging(false);setPermitted(false);setConfirmedGaps([]);clearResult();
   const {file:candidate,error:metadataError}=singleResumePdf(files);if(fileInput.current)fileInput.current.value="";
   if(metadataError){setFileChecking(false);setFileError(metadataError);return;}
   setFileChecking(true);const invalid=await pdfHeaderError(candidate);
   if(!active()||attempt!==selection.current)return;
   setFileChecking(false);
   if(invalid){setFileError(invalid);return;}
   setFile(candidate);
 }
 function drop(e){e.preventDefault();setDragging(false);if(active()&&!IS_HOSTED_BUILD&&!busy)selectFiles(e.dataTransfer.files);}
 async function reviewTemporarily(){
   if(!active()||IS_HOSTED_BUILD||!file||!permitted||busy||fileChecking||inputError)return;
   const invalid=pdfSelectionError(file);if(invalid){setFileError(invalid);return;}
   const controller=new AbortController();request.current?.abort();request.current=controller;
   const attempt=selection.current,epoch=getEpoch();clearResult();setConfirmedGaps([]);setBusy(true);
   try{
     const response=await axios.post(API_ORIGIN+PREVIEW_ENDPOINT,previewForm(file,{role,stage}),{signal:controller.signal});
     if(!active()||controller.signal.aborted||attempt!==selection.current)return;
     const result=temporaryReview(response.data,{role,stage});
     if(!result){setError("Temporary feedback was unavailable for this selection. Try again.");return;}
     setData(result);setReviewedRevision(contextRevision);onResult("temporary-result",screen,epoch);
   }catch(e){if(active()&&!controller.signal.aborted&&attempt===selection.current)setError(previewError(e));}
   finally{if(active()&&!controller.signal.aborted&&attempt===selection.current&&request.current===controller)setBusy(false);}
 }
 const view=resumeCenterReview(data,context,{personal:false,phase,branch,description}),ready=view.ready;
 const staleResult=reviewedRevision!==null&&reviewedRevision!==contextRevision;
 const inputError=(contextChoice==="Custom opportunity"&&(companyContextError(customOpportunityName)||companyDescriptionError(customOpportunityDescription)))||applicantDescriptionError(description)||applicantBranchError(branch)||(isOpportunity(purpose)&&(companyError||companyDetailsError||jdError||requirementError(required,"Required criteria")||requirementError(preferred,"Preferred criteria")||requirementError(responsibilities,"Responsibilities")));
 const blocked=IS_HOSTED_BUILD||!file||!permitted||busy||fileChecking||!!fileError||!!inputError;
 const summary={personal:false,kind,candidate:[phase,stage,branch].filter(v=>v&&v!=="Unknown"&&v!=="Not specified").join(" · ")||"Not specified",source:file?.name,purpose,role,application:[contextChoice,opportunitySubtype,contextChoice==="Custom opportunity"?customOpportunityName:null].filter(Boolean).join(" · "),listing:!!(jd||required||preferred||responsibilities),eligibility:eligibleCriteriaEntered(eligibility),description:!!description.trim()};
 if(screen==="temporary-result")return <>
  <PageHeader icon={FileSearch} title="Temporary resume review result" description="Feedback uses only the selected PDF and your manual context." headingId="resume-center-view-heading" headingTabIndex={-1} actions={<><button type="button" className={btn+" career-page-action"} onClick={()=>onOpen("overview")}>Back to Resume Center</button><button type="button" className={btn+" career-page-action"} onClick={()=>onOpen("temporary")}>Edit review context</button>{data&&!staleResult&&file&&permitted&&<ResumeOriginalPreview account={account} file={file} permitted={permitted} disabled={busy}/>}</>}/>{modeNav}<p className="resume-review-muted">No saved profile, projects or resume are used.</p>
  <ReviewContextStrip view={view} data={data} stale={staleResult} temporary loading={busy} application={context} purpose={purpose} opportunity={contextChoice} subtype={opportunitySubtype} fileName={file?.name} stage={stage}/>
  {(!ready||staleResult)&&<ReviewResultHero view={view} data={data} stale={staleResult} temporary loading={busy}/>}
  {error&&<p role="alert" className="resume-review-error">{error}</p>}
  {data&&!busy&&!staleResult&&<EligibilityGateNotice eligibility={eligibility}/>}
  {ready&&!staleResult&&<ResumeReviewPresentation view={view} data={data} application={context} purpose={purpose} opportunity={contextChoice} subtype={opportunitySubtype} customName={customOpportunityName} customDescription={customOpportunityDescription} {...{jd,required,preferred,responsibilities,eligibility}} confirmed={confirmedGaps} personal={false}
    rolePanel={<><RoleSections view={view} data={data} personal={false}/><DirectionPanel data={data} view={view} personal={false}/></>}
    atsPanel={<AtsResults data={data} view={view}/>}
    companyPanel={<CompanyMatchPanel data={data} view={view} {...{jd,required,preferred,responsibilities,company,companyDescription,eligibility}} onEdit={()=>{choosePurpose("opportunity");setAtsOpen(true);onOpen("temporary");}}/>}
    sourcePanel={<SourceEvidencePanel data={data} view={view} listingProvided={!!(jd||required||preferred||responsibilities)}/>}
    gapPanel={<SkillGapsPanel data={data} view={view} {...{jd,required,preferred,responsibilities}} confirmed={confirmedGaps} setConfirmed={setConfirmedGaps} personal={false}/>}
    recruiterPanel={<RecruiterPanel data={data} view={view} personal={false}/>}
    contextPanel={<ContextCard model={view.contextModel} role={role} year={stage} application={context}/>}
    improvementPanel={<><OpportunityImprovements data={data} view={view} {...{jd,required,preferred,responsibilities,eligibility}} onEdit={()=>{choosePurpose("opportunity");setAtsOpen(true);onOpen("temporary");}} personal={false}/><GrowthSections view={view} context={context} personal={false}/></>}
    technicalPanel={<TechnicalReviewDetails view={view}/>}/>}
  {!ready&&!staleResult&&<TechnicalReviewDetails view={view}/> }

 </>;
 return <>
   <PageHeader icon={FileSearch} title="Temporary resume review" description="Review an authorized PDF with context you know about the applicant." headingId="resume-center-view-heading" headingTabIndex={-1}/>{modeNav}<p className="resume-review-muted">Temporary PDF feedback is not saved to your portfolio; leaving this mode clears the document.</p>
   <section className={card}><StepTitle number="1" icon={FileText} title="Choose a temporary PDF">Choose locally. The file is not processed until you explicitly review it.</StepTitle>
    {IS_HOSTED_BUILD?<p role="note" className="resume-review-caution">Temporary PDF review is disabled in the closed synthetic pilot. Do not enter personal data.</p>:<>
      <div className={"resume-review-dropzone"+(dragging?" resume-review-dropzone--active":"")} role="region" aria-label="PDF upload area" aria-busy={fileChecking} onDragOver={e=>{e.preventDefault();if(!busy){e.dataTransfer.dropEffect="copy";setDragging(true);}}} onDragLeave={e=>{if(!(e.relatedTarget instanceof Node)||!e.currentTarget.contains(e.relatedTarget))setDragging(false);}} onDrop={drop}>
        <Upload size={27} aria-hidden="true" className="resume-review-drop-icon"/><strong>Drag and drop your PDF here</strong><p className="resume-review-muted">Or browse from your device. One PDF, up to 2 MB and 10 pages.</p>
        <input ref={fileInput} type="file" accept="application/pdf,.pdf" hidden aria-label="Choose PDF" disabled={busy} onChange={e=>selectFiles(e.target.files)}/>
        <button type="button" className={btn} onClick={()=>fileInput.current?.click()} disabled={busy} aria-describedby="temporary-file-feedback">Browse PDF</button>{file&&<p className="resume-review-selected">Selected: {file.name}</p>}
      </div>
      <p id="temporary-file-feedback" role={fileError?"alert":"status"} className={fileError?"resume-review-error":"resume-review-muted"}>{fileError||(fileChecking?"Checking PDF file…":file?"PDF selected. Review only when you choose the action below.":"Select one PDF. Nothing is uploaded automatically.")}</p>
      {file&&<button type="button" className={btn} disabled={busy} onClick={removeTemporaryFile}>Remove selected PDF</button>}
    </>}

   </section>

   <OwnershipChoices personal={false} kind={kind} hosted={IS_HOSTED_BUILD} disabled={busy} onMine={()=>onOpen("details")} onKind={chooseKind}/>
   {file&&<section className={card}><label className="resume-review-authority"><input type="checkbox" checked={permitted} onChange={e=>{changed(setPermitted,e.target.checked);if(!e.target.checked)clearResult();}} disabled={busy}/>I have permission to review this document</label><p className="resume-review-muted">No saved profile, projects or resume records are used. Only the temporary PDF and manually selected review context are considered.</p></section>}
   <fieldset className="resume-review-workflow" disabled={busy}><legend className="sr-only">Optional applicant and review context</legend>
   <section className={card}><StepTitle number="3" icon={GraduationCap} title="Candidate background (optional)">Enter only what you know about this applicant. Unknown is fine; no name or account profile needed.</StepTitle>
    <div className="resume-review-context-grid"><label className="resume-review-field">Career stage (optional)<select aria-label="Career stage (optional)" value={phase} onChange={e=>changed(setPhase,e.target.value)}>{CAREER_PHASES.map(value=><option key={value}>{value}</option>)}</select></label>
    <label className="resume-review-field">Academic stage<select aria-label="Academic stage" value={stage} onChange={e=>{changed(setStage,e.target.value);clearResult();}}>{PREVIEW_STAGES.map(value=><option key={value} value={value}>{value==="Unknown"?"Not sure / no stage":value}</option>)}</select></label>
    <label className="resume-review-field">Branch / field (optional)<input value={branch} maxLength={BRANCH_LIMIT} onChange={e=>changed(setBranch,e.target.value)} aria-invalid={!!applicantBranchError(branch)} placeholder="e.g. Mechanical Engineering"/>{applicantBranchError(branch)&&<span role="alert">{applicantBranchError(branch)}</span>}</label></div>
   </section>
   <section className={card}><PurposeChoices value={purpose} onChange={choosePurpose}/>
    <div className="resume-review-context-grid">{isTargeted(purpose)&&<label className="resume-review-field">Target role<select aria-label="Target role" value={role} onChange={e=>{changed(setRole,e.target.value);clearResult();}}><option value="">No supported role selected</option>{RESUME_ROLES.map(value=><option key={value}>{value}</option>)}</select></label>}
    <ResumeOpportunityInput value={contextChoice} subtype={opportunitySubtype} onChange={value=>{changed(setContext,value);setOpportunitySubtype("");setCustomOpportunityName("");setCustomOpportunityDescription("");}} onSubtype={value=>changed(setOpportunitySubtype,value)} customName={customOpportunityName} customDescription={customOpportunityDescription} onCustomName={value=>changed(setCustomOpportunityName,value)} onCustomDescription={value=>changed(setCustomOpportunityDescription,value)}/></div>
    {isOpportunity(purpose)&&<><label className="resume-review-field">Company (optional)<input value={company} maxLength={150} aria-invalid={!!companyError} onChange={e=>changed(setCompany,e.target.value)} placeholder="Target company"/>{companyError&&<span role="alert">{companyError}</span>}</label>
    <label className="resume-review-field">Company description (optional)<textarea rows={2} maxLength={COMPANY_DESCRIPTION_LIMIT} value={companyDescription} aria-invalid={!!companyDetailsError} onChange={e=>changed(setCompanyDescription,e.target.value)} placeholder="Optional context you know"/>{companyDetailsError&&<span role="alert">{companyDetailsError}</span>}</label><p className="resume-review-muted">Company name alone does not identify requirements.</p></>}
   </section>
   {isOpportunity(purpose)&&<section className={card}><StepTitle number="5" icon={Target} title="Company & job requirements">Optional, based on the actual listing you provide. No automatic lookup.</StepTitle><AtsInputPanel {...{atsRef,atsInput,atsOpen,setAtsOpen,atsInteractedRef,jd,jdError,required,preferred,responsibilities}} setJd={value=>changed(setJd,value)} setRequired={value=>changed(setRequired,value)} setPreferred={value=>changed(setPreferred,value)} setResponsibilities={value=>changed(setResponsibilities,value)}/><EligibilityInput value={eligibility} onChange={value=>changed(setEligibility,value)} personal={false}/></section>}
   <section className={card}><AdditionalInputTitle/><ApplicantDescription value={description} onChange={value=>changed(setDescription,value)}/></section>
   </fieldset>
   <FinalInputSummary summary={summary} disabled={blocked} reason={inputError||"Choose a PDF and confirm permission."}>{!IS_HOSTED_BUILD&&<button type="button" className={btn+" resume-review-primary"} disabled={blocked} onClick={reviewTemporarily}>{busy?"Reviewing temporarily…":"Review temporarily"}</button>}<button type="button" className={btn} disabled={busy} onClick={clearReview}>Clear temporary review</button></FinalInputSummary>
   {busy&&<p role="status" className={card}>Reviewing selected PDF temporarily…</p>}
   {error&&<p role="alert" className="resume-review-error">{error}</p>}
 </>;
}
function ResumeModeWorkspace({account}){
 const [params,setSearchParams]=useSearchParams(),location=useLocation(),requestedScreen=resumeDashboardScreen(params),screen=isFullInvite()&&resumeTemporaryScreen(requestedScreen)?"overview":requestedScreen,mode=resumeTemporaryScreen(screen)?"temporary":"mine";
 const [transfer,setTransfer]=useState(null),[mutation,setMutation]=useState(false),[sessionReviews,setSessionReviews]=useState({});
 const onSaveReview=useCallback((key,snapshot)=>{if(getAccount()===account&&key&&snapshot)setSessionReviews(old=>({...old,[key]:snapshot}));},[account]);
 const onInvalidate=useCallback(key=>{setSessionReviews(old=>{if(!old[key])return old;const next={...old};delete next[key];return next;});},[]);
 const onPortfolioRecords=useCallback(rows=>setSessionReviews(old=>{let next=old;for(const key of Object.keys(old)){if(key==="primary")continue;if(!rows.some(row=>reviewKey(row)===key&&sessionReviewFor(old,row))){if(next===old)next={...old};delete next[key];}}return next;}),[]);
 const previousScreen=useRef(screen),focusIntent=useRef(null),transitionEpoch=useRef(0);
 const getEpoch=useCallback(()=>transitionEpoch.current,[]);
 useLayoutEffect(()=>{transitionEpoch.current++;},[location.key]);
 useEffect(()=>{const changed=()=>{transitionEpoch.current++;};window.addEventListener("popstate",changed);return()=>window.removeEventListener("popstate",changed);},[]);
 const consume=useCallback(()=>setTransfer(null),[]);
 const onTemporary=useCallback((file,kind="other")=>{if(isFullInvite())return;setTransfer({file:file||null,kind});focusIntent.current="temporary";setSearchParams(resumeDashboardQuery("temporary"));},[setSearchParams]);
 function onResult(next,origin,epoch){
  if(getAccount()!==account||!["/resume-center","/resume","/resume-analysis"].includes(window.location.pathname.replace(/\/+$/,""))||resumeDashboardScreen(window.location.search)!==origin||getEpoch()!==epoch||next===origin)return;
  focusIntent.current=next;setSearchParams(resumeDashboardQuery(next));
 }
 function openScreen(next){
  if(mutation||next===screen)return;
  setTransfer(null);focusIntent.current=next;setSearchParams(resumeDashboardQuery(next));
 }
 useEffect(()=>{
  // File transfer is only for the immediately chosen temporary mode. Browser
  // history never carries a file, and any unrelated transition discards it.
  if(resumeTemporaryScreen(previousScreen.current)&&!resumeTemporaryScreen(screen))queueMicrotask(()=>setTransfer(null));
  previousScreen.current=screen;
  if(focusIntent.current!==screen){focusIntent.current=null;return;}
  focusIntent.current=null;
  if(screen==="upload"||screen==="ats")return; // these have deliberate section focus
  const timer=setTimeout(()=>{const heading=document.getElementById("resume-center-view-heading");focusResumeTarget(heading);},30);
  return()=>clearTimeout(timer);
 },[screen]);
 const modeNav=screen!=="builder"&&screen!=="overview"?<div className="resume-mode-navigation"><nav className="career-feature-tabs" aria-label="Resume review mode"><button type="button" aria-pressed={screen==="overview"} disabled={mutation} onClick={()=>openScreen("overview")}>Overview</button>{!IS_HOSTED_BUILD&&screen!=="overview"&&<button type="button" aria-pressed={mode==="temporary"} disabled={mutation} onClick={()=>openScreen("temporary")}>Review another Resume</button>}</nav><p className="resume-review-muted">{mode==="mine"?"Your private, saved resume and personal learning context.":"Temporary feedback only; your saved resume and profile are untouched."}</p></div>:null;
 return <main className="career-workspace resume-review-workspace"><div className={"career-content career-feature-content resume-review-content"+(screen==="overview"?" resume-overview-content":"")}>
   {mode==="mine"?<ReviewWorkspace modeNav={modeNav} mutation={mutation} account={account} onTemporary={onTemporary} onMutation={setMutation} screen={screen} onOpen={openScreen} onResult={onResult} getEpoch={getEpoch} {...{sessionReviews,onSaveReview,onInvalidate,onPortfolioRecords}}/>:<TemporaryWorkspace modeNav={modeNav} account={account} initialFile={transfer?.file} initialKind={transfer?.kind} onConsumed={consume} screen={screen} onOpen={openScreen} onResult={onResult} getEpoch={getEpoch}/>}
 </div></main>;
}
export default function ResumeCenterPage(){
 const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount),sessionRevision=useSyncExternalStore(subscribeAccount,getOpportunitySessionRevision,getOpportunitySessionRevision);
 return account?<ResumeModeWorkspace key={accountKey(account)+":"+sessionRevision} account={account}/>:null;
}
