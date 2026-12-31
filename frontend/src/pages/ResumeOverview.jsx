import {PageHeader} from "../components/PageLayout.jsx";
import AiFeatureLink from "../components/copilot/AiFeatureLink.jsx";
import {ChevronRight,FileText,Upload,Download,Target,BookOpen,BriefcaseBusiness,GraduationCap,Sparkles,ScanText,ShieldCheck,Plus,UserRound,FolderGit2,PenLine} from "lucide-react";
import {sessionReviewFor} from "../utils/resumeSessionReview.js";
import ResumePortfolioRecords from "./ResumePortfolioRecords.jsx";
import {resumeOverviewModel,resumePortfolioRecord} from "../utils/resumeOverview.js";
import "../styles/resumeOverview.css";

const panel="career-panel resume-overview-panel";
const button="resume-review-button";
function SectionTitle({title,action,onAction,disabled=false}){return <div className="resume-overview-section-title"><h2>{title}</h2>{action&&<button type="button" className="resume-overview-inline" disabled={disabled} onClick={onAction}>{action}<ChevronRight size={16} aria-hidden="true"/></button>}</div>;}
function Icon({icon:Glyph,tone="lavender"}){return <span className={"resume-overview-icon resume-overview-icon--"+tone}><Glyph size={21} aria-hidden="true" strokeWidth={1.85}/></span>;}
function DocumentArt(){
 return <svg className="resume-overview-art" viewBox="0 0 280 200" aria-hidden="true" focusable="false">
  <ellipse cx="170" cy="173" rx="103" ry="24" className="overview-art-shadow"/>
  <g transform="translate(57 14) rotate(9 79 80)">
   <rect x="22" y="12" width="143" height="164" rx="12" className="overview-art-back"/>
   <rect x="10" y="5" width="143" height="164" rx="12" className="overview-art-middle"/>
   <rect x="0" y="0" width="143" height="164" rx="12" className="overview-art-paper"/>
   <path d="M18 22h66" className="overview-art-title"/>
   <rect x="16" y="34" width="38" height="41" rx="6" className="overview-art-photo"/>
   <circle cx="35" cy="47" r="8" className="overview-art-person"/><path d="M22 68c0-10 6-15 13-15s13 5 13 15z" className="overview-art-person"/>
   <path d="M65 40h61M65 50h52M65 60h56M18 90h106M18 101h93M18 112h105M18 128h69M18 139h101M18 150h87" className="overview-art-line"/>
  </g>
  <path d="M51 22l-5-12M40 29L26 25M56 42L41 47M222 32l8-9M230 45l12-1" className="overview-art-spark"/>
  <circle cx="211" cy="146" r="27" className="overview-art-badge"/><path d="M198 146l8 8 17-20" className="overview-art-check"/>
 </svg>;
}
function Tile({title,description,icon,tone,action,disabled}){return <button type="button" className="resume-overview-tile" disabled={disabled} onClick={action}><Icon icon={icon} tone={tone}/><strong>{title}</strong><span>{description}</span></button>;}
export default function ResumeOverview({data,view,profile,profileStatus,projects,loading,rolePending,primaryRow,sessionReviews,busy,hosted,allowTemporary=!hosted,error,notice,onOpen,onNavigate,onDownload,onRetry,account,onPortfolioReview,onPortfolioReanalyze,onPortfolioRecords,onPortfolioRemoved,onPortfolioMutation}){
 const model=resumeOverviewModel({data,view,profile,profileStatus,loading,rolePending,hosted});
 const record=resumePortfolioRecord({data,view,loading,rolePending:false});
 const previous=sessionReviewFor(sessionReviews,primaryRow),lastScore=previous?.score;
 const open=screen=>()=>screen==="draft"?onNavigate("/resume-refinement"):onOpen(screen);
 const nav=path=>()=>onNavigate(path);
 const tiles=[
  {title:"ATS & job match",description:"Review known resume wording against a listing",icon:ScanText,tone:"mint",action:open("ats")},
  ...(allowTemporary?[{title:"Review another Resume",description:"Temporary review with permission, not saved",icon:ShieldCheck,tone:"lavender",action:open("temporary")}]:[]),
  {title:"Resume Refinement",description:"Tailor your editable Resume draft for a role or opportunity",icon:PenLine,tone:"blue",action:open("draft")}
 ];

 return <><PageHeader icon={FileText} title="Resume Centre" description="Create, review and manage your resumes using evidence you can explain." headingId="resume-center-view-heading" headingTabIndex={-1}/><section className="resume-overview" aria-label="Resume Center overview">
  <div className="resume-overview-top">
   <section className="career-hero resume-overview-hero"><div className="resume-overview-hero-copy"><h2>Build, Analyze and Grow Your Resume</h2><p>Create a Resume or review one you already have.</p><div className="resume-overview-hero-actions"><button type="button" className={button+" career-page-action primary"} disabled={busy} onClick={open("builder")}><Plus size={17} aria-hidden="true"/>Create Resume</button>{!hosted&&<button type="button" className={button+" career-page-action"} disabled={busy} onClick={open("upload")}><Upload size={17} aria-hidden="true"/>Upload &amp; Review Resume</button>}{!hosted&&<AiFeatureLink feature="RESUME_CENTER" className={button+" career-page-action"} disabled={busy}>AI guidance</AiFeatureLink>}</div><small>{hosted?"PDF uploads are closed in this synthetic pilot.":"ATS & job match is part of Resume review. Files are never sent automatically."}</small></div><DocumentArt/></section>

  </div>

  {error&&<section className={panel}><p role="alert" className="resume-review-error">{error}</p><button type="button" className={button} disabled={busy||loading} onClick={onRetry}>Retry review</button></section>}
  {notice&&<p className="resume-review-notice" role="status">{notice}</p>}
  <section className={panel+" resume-overview-portfolio"} aria-label="Resume Portfolio"><SectionTitle title="Resume Portfolio" action={!hosted?"Add Resume":undefined} disabled={busy||loading} onAction={open("upload")}/>
   <p className="resume-overview-muted">Saved private resumes only; temporary reviews and editable drafts are separate.</p>
   {record?<div className="resume-overview-saved resume-overview-portfolio-record"><Icon icon={FileText} tone="lavender"/><div className="resume-overview-record-info"><strong>{record.fileName||"Current Resume PDF"}</strong>{record.fileName&&<span className="resume-overview-muted">Current Resume PDF</span>}{record.uploadedLabel&&<p>Uploaded {record.uploadedLabel}</p>}<span className={"resume-overview-record-status "+(record.status==="Feedback available"?"is-ready":"")}>{previous?"Review available this session":record.status==="Text unreadable"?"Text unreadable":"Saved PDF"}</span></div>
    <div className="resume-overview-record-score"><small>Last review this session</small>{lastScore?<><strong>{lastScore.score}%</strong><span className="resume-overview-muted">{Number.isInteger(lastScore.found)&&Number.isInteger(lastScore.assessed)?lastScore.found+" of "+lastScore.assessed+" cues · ":""}{lastScore.scope}. Not saved to the database.</span></>:<><strong>{previous?"Score unavailable":"Review to see current score"}</strong><span className="resume-overview-muted">{previous?"Review available; checklist score unavailable.":"No review saved in this session. Review now uses general feedback and recorded profile."}</span></>}</div>
    <div className="resume-overview-record-actions"><button type="button" className={button+" resume-review-primary"} disabled={busy||loading} onClick={()=>onPortfolioReview(primaryRow)}>{previous?"Open Review":"Review now"}</button><button type="button" className={button} disabled={busy||loading} onClick={()=>onPortfolioReanalyze(primaryRow)}>Re-analyze</button>{!hosted&&<button type="button" className={button} disabled={busy||loading} onClick={onDownload} aria-label="Download current PDF"><Download size={15} aria-hidden="true"/>PDF</button>}{!hosted&&<button type="button" className={button} disabled={busy||loading} onClick={open("details")}>Manage PDF</button>}</div>
   </div>:<div className="resume-overview-portfolio-empty"><Icon icon={FileText} tone="lavender"/><div><strong>{loading?"Checking saved documents…":model.empty?"No saved resume yet":"Resume portfolio unavailable"}</strong><p className="resume-overview-muted">{loading?"Loading your current account's document.":model.empty?(hosted?"PDF uploads are closed in this synthetic pilot. Create a fictional sample Resume in the builder instead.":"Upload your own text-based PDF to begin, or create one in the Resume Builder."):"We could not confirm your current saved document. Retry the review when ready."}</p></div></div>}
   <small className="resume-overview-muted">{hosted?"Additional PDF storage is closed in this synthetic pilot.":"Additional versions do not replace your current resume."}</small>{!hosted&&<ResumePortfolioRecords account={account} disabled={busy||loading} reviews={sessionReviews} onReview={onPortfolioReview} onReanalyze={onPortfolioReanalyze} onRecords={onPortfolioRecords} onRemoved={onPortfolioRemoved} onMutation={onPortfolioMutation}/>}
  </section>
  <section className={panel} aria-label="Other review options"><SectionTitle title="Other review options"/><div className={"resume-overview-tiles resume-overview-secondary-actions"+(hosted?" is-hosted":"")}>{tiles.map(tile=><Tile key={tile.title} disabled={busy} {...tile}/>)}</div></section>
   <section className={panel+" resume-overview-context"} aria-label="Your Resume Context"><details className="career-clarity-stack"><summary className="career-clarity-summary">Your Resume Context</summary><SectionTitle title="Your Resume Context" action="Edit Profile" disabled={busy} onAction={nav("/profile/edit")}/>{model.profile?<><div className="resume-overview-context-tags">{model.profile.branch&&<span><GraduationCap size={15} aria-hidden="true"/>{model.profile.branch}</span>}{model.profile.year!=="Unknown"&&<span><BookOpen size={15} aria-hidden="true"/>{model.profile.year}</span>}{model.profile.goal&&<span><Target size={15} aria-hidden="true"/>{model.profile.goal}</span>}{model.profile.role&&<span><BriefcaseBusiness size={15} aria-hidden="true"/>{model.profile.role}</span>}{!model.profile.branch&&model.profile.year==="Unknown"&&!model.profile.goal&&!model.profile.role&&<small>Optional profile context has not been recorded.</small>}</div><div className="resume-overview-context-note"><Sparkles size={20} aria-hidden="true"/><div><strong>Guidance uses your recorded starting point</strong><p>{model.profile.skills.length} recorded skill {model.profile.skills.length===1?"label":"labels"}{projects?"; "+projects.active+" active project "+(projects.active===1?"record":"records"):""}. {model.profile.hours===null?"Study time not recorded.":model.profile.hours===0?"No study time planned.":"Weekly availability: "+model.profile.hours+" hours."} These are self-reported, not verified proficiency.</p></div></div></>:<p className="resume-overview-muted">{model.profileStatus==="loading"?"Loading saved profile context…":"Saved profile context is unavailable. You can still review a resume."}</p>}</details></section>
  <section className={panel+" resume-overview-strengthen"} aria-label="Strengthen your Resume"><details className="career-clarity-stack"><summary className="career-clarity-summary">Strengthen your Resume</summary><p className="resume-overview-muted">Build relevant evidence you can explain, then update your resume when you are ready.</p><div className="resume-overview-strengthen-grid">
   <article className="resume-overview-strengthen-card"><Icon icon={UserRound} tone="lavender"/><div><h3>Keep your skills and profile up to date</h3><p>{model.profile?model.profile.skills.length+" recorded skill "+(model.profile.skills.length===1?"label":"labels")+" in your profile. Add only what you have genuinely practiced.":model.profileStatus==="loading"?"Loading saved profile context…":"Saved profile context is unavailable."}</p><button className={button} disabled={busy} type="button" onClick={nav("/profile/edit")}>Update profile &amp; skills</button></div></article>
   <article className="resume-overview-strengthen-card"><Icon icon={FolderGit2} tone="mint"/><div><h3>Review your project evidence</h3><p>{projects?projects.active+" active project "+(projects.active===1?"record":"records")+" · "+projects.complete+" marked completed · "+(Number.isInteger(projects.reviewed)?projects.reviewed+" saved public review "+(projects.reviewed===1?"snapshot":"snapshots"):"saved review count unavailable")+".": "Project portfolio context unavailable."}</p>{projects&&<p className="resume-overview-muted">{projects.withContribution} completed entries record individual contributions; {projects.withOutcome} record outcomes. Recorded facts are self-reported; saved public evidence is not proof of quality or ownership.</p>}<button className={button} disabled={busy} type="button" onClick={nav("/project-intelligence")}>Open Project Intelligence</button> <button className={button} disabled={busy} type="button" onClick={nav("/project-intelligence?view=professional-portfolio")}>Professional portfolio</button></div></article>
  </div></details></section>

 </section></>;
}
