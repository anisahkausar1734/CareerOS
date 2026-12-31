import {useEffect,useState} from "react";
import axios from "axios";
import {FileText,Target,UserRound,ClipboardList,ShieldCheck} from "lucide-react";
import {Link} from "react-router-dom";
import {API_ORIGIN,isFullInvite} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {portfolioEndpoint,portfolioRecords,portfolioFileName} from "../utils/resumePortfolio.js";
import {REVIEW_PURPOSES,inputSummary} from "../utils/resumeInput.js";
const card="career-panel resume-review-panel",btn="resume-review-button";
export function StepTitle({number,icon:Icon,title,children}){return <header className="resume-input-step-title"><span className="resume-input-number">{number}</span><div><h2><Icon size={18} aria-hidden="true"/>{title}</h2>{children&&<p className="resume-review-muted">{children}</p>}</div></header>;}
export function OwnershipChoices({personal,kind="other",onMine,onTemporary,onKind,hosted=false,disabled=false}){
 return <section className={card}><StepTitle number="2" icon={ShieldCheck} title="Whose Resume is this?">{isFullInvite()?"Your own documents can be saved privately. Other and reference documents are not available in this invited evaluation.":"Your own documents can be saved privately. Other and reference documents are temporary and never added to your portfolio. Changing ownership starts a fresh selection and clears prior context."}</StepTitle>
 <div className="resume-input-options" role="group" aria-label="Resume ownership"><button type="button" className={btn} aria-pressed={personal} disabled={disabled} onClick={onMine}>My Resume</button>{!hosted&&<><button type="button" className={btn} aria-pressed={!personal&&kind==="other"} disabled={disabled} onClick={()=>personal?onTemporary("other"):onKind("other")}>Someone else's Resume</button><button type="button" className={btn} aria-pressed={!personal&&kind==="sample"} disabled={disabled} onClick={()=>personal?onTemporary("sample"):onKind("sample")}>Sample / reference Resume</button></>}</div>
 {!personal&&kind==="independent"&&<p className="resume-review-muted">Independent review of your own document: no saved profile or projects used, no portfolio save.</p>}
 </section>;
}
export function SavedDocumentChoices({account,data,hasResume,source,archive,onSource,onArchive,onArchiveReady,hosted,disabled}){
 const [records,setRecords]=useState(null),[failed,setFailed]=useState(false);
 useEffect(()=>{if(hosted||source!=="archive")return;const ctl=new AbortController();axios.get(API_ORIGIN+portfolioEndpoint,{signal:ctl.signal}).then(r=>{if(!ctl.signal.aborted&&getAccount()===account){const rows=portfolioRecords(r.data);setRecords(rows);setFailed(!rows);}}).catch(()=>{if(!ctl.signal.aborted&&getAccount()===account)setFailed(true);});return()=>ctl.abort();},[account,hosted,source]);
 const valid=records?.find(r=>r.recordId===archive?.recordId);
 useEffect(()=>{onArchiveReady(source==="archive"&&!!valid&&!failed);},[source,valid,failed,onArchiveReady]);
 return <><div className="resume-input-options" role="group" aria-label="Document source">
 {!hosted&&<button type="button" className={btn} aria-pressed={source==="new"} disabled={disabled} onClick={()=>onSource("new")}>Upload a new PDF</button>}
 {hasResume&&<button type="button" className={btn} aria-pressed={source==="current"} disabled={disabled} onClick={()=>onSource("current")}>Current saved Resume</button>}
 {!hosted&&<button type="button" className={btn} aria-pressed={source==="archive"} disabled={disabled} onClick={()=>onSource("archive")}>Choose from portfolio</button>}
 </div>
 {source==="current"&&hasResume&&<div className="resume-review-signal"><strong>{portfolioFileName(data?.fileName)||"Current saved PDF"}</strong><p className="resume-review-muted">Review the selected document without uploading another copy.</p></div>}
 {source==="archive"&&!hosted&&<div className="resume-review-stack"><label className="resume-review-field">Saved portfolio Resume<select aria-label="Saved portfolio Resume" disabled={disabled||!records} value={valid?.recordId||""} onChange={e=>onArchive(records?.find(r=>r.recordId===e.target.value)||null)}><option value="">Choose an additional saved Resume</option>{records?.map(r=><option key={r.recordId} value={r.recordId}>{r.fileName||r.label}{r.uploadedLabel?" · "+r.uploadedLabel:""}</option>)}</select></label>{failed?<p role="alert">Portfolio could not be loaded. Select another source or return to the overview.</p>:!records?<p role="status">Loading saved portfolio…</p>:!records.length?<p>No additional saved PDF yet.</p>:null}{archive&&!valid&&records&&<p role="alert">The previously selected record is no longer available. Select another document.</p>}</div>}</>;
}
export function ProfileInputCard({profile,status,projects,onIndependent,hosted,disabled}){
 return <section className={card}><StepTitle number="3" icon={UserRound} title="Candidate context">For this personal review, your recorded profile is used for guidance, never as proof of what the PDF contains.</StepTitle>
 {status==="loading"?<p role="status">Loading your recorded profile…</p>:profile?<div className="resume-input-facts"><span><strong>Academic year</strong>{profile.year}</span><span><strong>Field / degree</strong>{[profile.branch,profile.degree].filter(Boolean).join(" · ")||"Not recorded"}</span><span><strong>Career goal</strong>{profile.role||profile.goal||"Need guidance"}</span><span><strong>Practiced skills</strong>{profile.skills.length} recorded labels</span><span><strong>Project portfolio</strong>{projects?projects.active+" recorded projects":"Unavailable or not loaded"}</span></div>:<p className="resume-review-muted">Saved context is unavailable; no missing evidence is inferred.</p>}
 <div className="resume-review-actions"><Link className={btn} to="/profile/edit">Update profile</Link>{!hosted&&<button className={btn} type="button" disabled={disabled} onClick={onIndependent}>Review a new PDF without my profile</button>}</div>
 <p className="resume-review-muted">{isFullInvite()?"Profile changes are made only in your profile. Independent review is unavailable here.":"Profile changes are made only in your profile. Independent review is temporary and does not save a PDF; download a saved PDF first if you want to use it independently."}</p></section>;
}
export function PurposeChoices({value,onChange}){return <><StepTitle number="4" icon={Target} title="What do you want feedback for?">Quick general feedback is enough. Add a target only if it is useful.</StepTitle><div className="resume-input-purpose-grid" role="group" aria-label="Analysis purpose">{REVIEW_PURPOSES.map(x=><button key={x.value} type="button" className={btn+" resume-input-purpose"} aria-pressed={value===x.value} onClick={()=>onChange(x.value)}><strong>{x.label}</strong><small>{x.hint}</small></button>)}</div></>;}
export function FinalInputSummary({summary,children,disabled=false,reason=""}){
 return <section className={card} aria-label="Analysis summary"><StepTitle number="7" icon={ClipboardList} title="Ready to analyze">Review your selection. Reports use evidence available in the selected PDF; unsupported or unknown checks are not guessed.</StepTitle><dl className="resume-input-summary">{inputSummary(summary).map(row=><div key={row.label}><dt>{row.label}</dt><dd>{row.value}</dd></div>)}</dl><p className="resume-review-muted">Complete evidence review includes document feedback, extraction cues, applicable role and requirement checks, and improvements. Private descriptions and opportunity inputs remain in this browser session.</p>{disabled&&reason&&<p role="status" className="resume-review-muted">{reason}</p>}<div className="resume-review-actions">{children}</div></section>;
}
export function AdditionalInputTitle(){return <StepTitle number="6" icon={FileText} title="Anything else to consider?">Optional context makes suggestions more relevant, not a qualification or new score.</StepTitle>;}
