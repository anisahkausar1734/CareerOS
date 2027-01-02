import {useConfirmation} from "../components/confirmation/useConfirmation.js";
import {PageHeader} from "../components/PageLayout.jsx";
import ProfessionalRecordImport from "../components/portfolio/ProfessionalRecordImport.jsx";
import {addBuilderProfessionalRecords} from "../utils/professionalPortfolio.js";
import AiFeatureLink from "../components/copilot/AiFeatureLink.jsx";
import {useCallback,useEffect,useId,useLayoutEffect,useRef,useState} from "react";
import {createPortal} from "react-dom";
import axios from "axios";
import {ArrowLeft,ArrowUp,ArrowDown,FileText,GraduationCap,FolderGit2,LayoutTemplate,Eye,Plus,Printer,Save,Trash2,Upload,X} from "lucide-react";
import {API_ORIGIN,hostedFeatureUnavailable,isFullInvite} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {addSkill,suggestSkills,SKILL_CATALOG} from "../utils/skillSuggestions.js";
import {BUILDER_ENDPOINT,BUILDER_TEMPLATES,BUILDER_PURPOSES,BUILDER_KINDS,BUILDER_LIMITS,emptyBuilderEntry,newBuilderSection,newResumeDraft,builderDraftError,builderEnvelope,visibleBuilderSections,moveBuilderItem,mergeBuilderProfile,builderProjectChoices,addBuilderProjects,builderGuidance,builderHasContent,builderReferenceMagicError,builderListingComparison,builderReviewWarnings} from "../utils/resumeBuilder.js";
import "../styles/resumeBuilder.css";
import ResumeNotes from "./ResumeNotes.jsx";
import {applyResumeNotes} from "../utils/resumeNotes.js";

const endpoint=API_ORIGIN+BUILDER_ENDPOINT;
const btn="resume-review-button",primary=btn+" resume-review-primary";
function Field({label,value,onChange,max=150,multiline=false,placeholder="",type="text"}){
 return <label className="resume-builder-field">{label}{multiline?<textarea value={value} onChange={e=>onChange(e.target.value)} maxLength={max} rows={3} placeholder={placeholder}/>:<input value={value} onChange={e=>onChange(e.target.value)} maxLength={max} placeholder={placeholder} type={type}/>}</label>;
}
function SectionHeading({icon:Icon,children}){return <h2 className="resume-builder-heading"><span><Icon size={18} aria-hidden="true"/></span>{children}</h2>;}
const entryLabels={
 EDUCATION:["Degree / qualification","Institution","Dates / graduation"],
 PROJECTS:["Project title","Technologies or project context","Dates"],
 EXPERIENCE:["Role / position","Organization","Dates"],
 RESEARCH:["Research topic","Institution or method","Dates"],
 CERTIFICATIONS:["Certificate / course","Issuer","Completion date"],
 ACHIEVEMENTS:["Achievement","Organization / event","Date"],
 COURSEWORK:["Course / assignment","Institution or topic","Dates"],
 ACTIVITIES:["Activity / responsibility","Organization","Dates"],
 PUBLICATIONS:["Publication title","Venue / contribution","Date"],
 LANGUAGES:["Language","Actual proficiency / context","Dates"],
 CUSTOM:["Entry title","Subtitle / context","Dates"]
};
function SkillGroup({entry,onChange}){
 const id=useId(),[draft,setDraft]=useState(""),[notice,setNotice]=useState("");
 const options=suggestSkills(draft,entry.bullets);
 function add(){
  const result=addSkill(entry.bullets,draft,BUILDER_LIMITS.bullets);setNotice(result.error||"Skill added.");
  if(!result.error){onChange({...entry,bullets:result.values});setDraft("");}
 }
 return <div className="resume-builder-skillgroup"><Field label="Skill category" value={entry.title} onChange={value=>onChange({...entry,title:value})} placeholder="e.g. Programming languages"/>
  <div className="resume-builder-chips">{entry.bullets.map((s,i)=><span key={i}>{s}<button type="button" aria-label={"Remove skill "+s} onClick={()=>onChange({...entry,bullets:entry.bullets.filter((_,j)=>j!==i)})}><X size={13}/></button></span>)}</div>
  <label className="resume-builder-field" htmlFor={id}>Add practiced skill<input id={id} value={draft} onChange={e=>setDraft(e.target.value)} list={id+"-skills"} maxLength={80} placeholder="Type a skill or choose a suggestion" onKeyDown={e=>{if(e.key==="Enter"){e.preventDefault();if(draft.trim())add();}}}/></label><datalist id={id+"-skills"}>{options.map(s=><option value={s} key={s}/>)}</datalist>
  <button type="button" className={btn} onClick={add} disabled={!draft.trim()||entry.bullets.length>=8}><Plus size={15}/>Add skill</button><small className="resume-review-muted">{entry.bullets.length} / 8 in this category. Add another category for more.</small><p aria-live="polite" className="resume-review-muted">{notice}</p>
 </div>;
}
function EntryEditor({kind,entry,onChange,onRemove,index,total,onMove}){
 const labels=entryLabels[kind]||entryLabels.CUSTOM;
 const set=(key,value)=>onChange({...entry,[key]:value});
 return <section className="resume-builder-entry" aria-label={"Entry "+(index+1)}>
  <div className="resume-builder-entry-top"><strong>{kind==="SKILLS"?"Category":"Entry"} {index+1}</strong><div className="resume-builder-mini-actions"><button type="button" className={btn} disabled={!index} aria-label={"Move entry "+(index+1)+" up"} onClick={()=>onMove(-1)}><ArrowUp size={15}/></button><button type="button" className={btn} disabled={index===total-1} aria-label={"Move entry "+(index+1)+" down"} onClick={()=>onMove(1)}><ArrowDown size={15}/></button><button type="button" className={btn} onClick={onRemove} aria-label={"Remove entry "+(index+1)}><Trash2 size={15}/>Remove</button></div></div>
  {kind==="SKILLS"?<SkillGroup entry={entry} onChange={onChange}/>:<>
   <div className="resume-builder-fields two"><Field label={labels[0]} value={entry.title} onChange={v=>set("title",v)}/><Field label={labels[1]} value={entry.subtitle} onChange={v=>set("subtitle",v)}/><Field label={labels[2]} value={entry.dates} onChange={v=>set("dates",v)} max={80}/><Field label="Location (optional)" value={entry.location} onChange={v=>set("location",v)} max={120}/></div>
   <div className="resume-builder-bullets"><strong>Details / bullet points</strong><p className="resume-review-muted">State your own task, method and an actual result or limitation. Leave out unearned experience or unmeasured numbers.</p>{entry.bullets.map((b,i)=><div key={i} className="resume-builder-bullet"><label className="resume-builder-field">Bullet {i+1}<textarea rows={2} maxLength={500} value={b} onChange={e=>set("bullets",entry.bullets.map((old,j)=>i===j?e.target.value:old))} placeholder="Implemented [actual task] using [method]; observed [real outcome]."/></label><button type="button" className={btn} aria-label={"Remove bullet "+(i+1)} onClick={()=>set("bullets",entry.bullets.filter((_,j)=>j!==i))}><Trash2 size={15}/></button></div>)}<button type="button" className={btn} disabled={entry.bullets.length>=8} onClick={()=>set("bullets",[...entry.bullets,""])}><Plus size={15}/>Add bullet</button></div>
  </>}
 </section>;
}
function SectionEditor({section,index,total,onChange,onMove,onRemove}){
 const confirmAction=useConfirmation();
 const [expanded,setExpanded]=useState(index<3);
 return <section className="resume-builder-section" aria-label={"Resume section "+(index+1)}><div className="resume-builder-entry-top"><button type="button" className="resume-builder-section-toggle" aria-expanded={expanded} onClick={()=>setExpanded(x=>!x)}>{section.title||BUILDER_KINDS[section.kind]}{section.hidden?" (hidden)":""}</button><div className="resume-builder-mini-actions"><button type="button" className={btn} aria-label={"Move section "+(index+1)+" up"} disabled={!index} onClick={()=>onMove(-1)}><ArrowUp size={15}/></button><button type="button" className={btn} aria-label={"Move section "+(index+1)+" down"} disabled={index===total-1} onClick={()=>onMove(1)}><ArrowDown size={15}/></button><button type="button" className={btn} aria-label={"Remove section "+(index+1)} onClick={onRemove}><Trash2 size={15}/></button></div></div>
  {expanded&&<div className="resume-builder-section-body"><Field label="Section title" value={section.title} onChange={title=>onChange({...section,title})} max={80}/><label className="resume-review-authority"><input type="checkbox" checked={section.hidden} onChange={e=>onChange({...section,hidden:e.target.checked})}/>Hide section from preview and PDF</label>
   {section.entries.map((entry,i)=><EntryEditor key={entry.id} kind={section.kind} entry={entry} index={i} total={section.entries.length} onChange={value=>onChange({...section,entries:section.entries.map(e=>e.id===entry.id?value:e)})} onMove={direction=>onChange({...section,entries:moveBuilderItem(section.entries,i,direction)})} onRemove={async ()=>{if((await confirmAction("Remove this entry from your draft?")))onChange({...section,entries:section.entries.filter(e=>e.id!==entry.id)});}}/>)}
   <button type="button" className={btn} disabled={section.entries.length>=12} onClick={()=>onChange({...section,entries:[...section.entries,emptyBuilderEntry()]})}><Plus size={16}/>{section.kind==="SKILLS"?"Add skill category":"Add entry"}</button>
  </div>}
 </section>;
}
function ResumeDocument({draft}){
 const contact=draft.contact,visible=visibleBuilderSections(draft),details=[contact.email,contact.phone,contact.location].filter(x=>x.trim());
 return <article className={"resume-builder-document template-"+draft.template.toLowerCase().replaceAll("_","-")} aria-label="Printable resume">
  <header>{contact.name.trim()&&<h1>{contact.name}</h1>}{contact.headline.trim()&&<p className="resume-doc-headline">{contact.headline}</p>}{details.length>0&&<p className="resume-doc-contact">{details.join(" · ")}</p>}{contact.links.some(l=>l.url.trim())&&<div className="resume-doc-links">{contact.links.filter(l=>l.url.trim()).map((l,i)=><p key={i}>{l.label.trim()?l.label+": ":""}{l.url}</p>)}</div>}</header>
  {!!draft.summary.trim()&&<section><h2>Summary</h2><p className="resume-doc-summary">{draft.summary}</p></section>}
  {visible.map(s=><section key={s.id}><h2>{s.title.trim()||BUILDER_KINDS[s.kind]}</h2>{s.entries.map(e=><div key={e.id} className="resume-doc-entry">{s.kind==="SKILLS"?<p>{e.title.trim()&&<strong>{e.title}: </strong>}{e.bullets.join(", ")}</p>:<><div className="resume-doc-entry-head"><strong>{e.title}</strong>{e.dates.trim()&&<span>{e.title.trim()?" · ":""}{e.dates}</span>}</div>{(e.subtitle.trim()||e.location.trim())&&<p className="resume-doc-subtitle">{[e.subtitle,e.location].filter(x=>x.trim()).join(" · ")}</p>}{e.bullets.length>0&&<ul>{e.bullets.map((b,i)=><li key={i}>{b}</li>)}</ul>}</>}</div>)}</section>)}
 </article>;
}

export default function ResumeBuilder({account,onBack,onAnalyze,profileContext=null}){
 const confirmAction=useConfirmation();
 const alive=useRef(true),request=useRef(null),referenceUrl=useRef(null),referenceGeneration=useRef(0),previewDialog=useRef(null),previewTrigger=useRef(null);
 const previewHeading=useId();
 const active=useCallback(()=>alive.current&&getAccount()===account,[account]);
 const [draft,setDraft]=useState(newResumeDraft),[baseline,setBaseline]=useState(()=>JSON.stringify(draft)),[saved,setSaved]=useState({draftId:null,revision:0,updatedAt:null});
 const [loading,setLoading]=useState(!hostedFeatureUnavailable("resume-builder")),[busy,setBusy]=useState(false),[error,setError]=useState(""),[notice,setNotice]=useState("");
 const [importFields,setImportFields]=useState(["contact","education","skills","goal"]),[confirmedDraft,setConfirmedDraft]=useState(""),[stage,setStage]=useState(""),[company,setCompany]=useState(""),[listing,setListing]=useState(""),[kind,setKind]=useState("EXPERIENCE"),[choices,setChoices]=useState(null),[selected,setSelected]=useState([]);
 const [reference,setReference]=useState(null),[referenceError,setReferenceError]=useState(""),[previewOpen,setPreviewOpen]=useState(false);
 const [notesEpoch,setNotesEpoch]=useState(0);
 const dirty=JSON.stringify(draft)!==baseline,issue=builderDraftError(draft),hasContent=builderHasContent(draft),listingTerms=builderListingComparison(listing,draft,SKILL_CATALOG),warnings=builderReviewWarnings(draft),canPrint=!!draft.contact.name.trim()&&confirmedDraft===JSON.stringify(draft);
 function begin(){if(!active()||busy)return null;request.current?.abort();const ctl=new AbortController();request.current=ctl;setBusy(true);setError("");setNotice("");return ctl;}
 const load=useCallback(async()=>{
  if(hostedFeatureUnavailable("resume-builder")||!active())return;
  request.current?.abort();const ctl=new AbortController();request.current=ctl;setLoading(true);setError("");
  try{const {data:raw}=await axios.get(endpoint,{signal:ctl.signal,timeout:8000});const value=builderEnvelope(raw);if(!value)throw Error();if(!active()||ctl.signal.aborted)return;
   const next=value.draft||newResumeDraft();setDraft(next);setBaseline(JSON.stringify(next));setSaved({draftId:value.draftId,revision:value.revision,updatedAt:value.updatedAt});
  }catch{if(active()&&!ctl.signal.aborted)setError("Saved draft could not be loaded. Your editor is available; retry before saving to avoid overwriting an unknown draft.");}
  finally{if(active()&&!ctl.signal.aborted)setLoading(false);}
 },[active,setDraft]);
 useEffect(()=>{alive.current=true;let cancelled=false;queueMicrotask(()=>{if(!cancelled)load();});return()=>{cancelled=true;alive.current=false;request.current?.abort();if(referenceUrl.current)URL.revokeObjectURL(referenceUrl.current);};},[load]);
 useEffect(()=>{if(!dirty)return;const warn=e=>{e.preventDefault();e.returnValue="";};window.addEventListener("beforeunload",warn);return()=>window.removeEventListener("beforeunload",warn);},[dirty]);
 // The native modal supplies top-layer focus containment and Escape behavior.
 // It is mounted only on request; the print-only document remains independent.
 useLayoutEffect(()=>{if(previewOpen&&previewDialog.current&&!previewDialog.current.open)previewDialog.current.showModal();},[previewOpen]);
 function openPreview(event){previewTrigger.current=event.currentTarget;setPreviewOpen(true);}
 function closePreview(){
  const trigger=previewTrigger.current;setPreviewOpen(false);
  requestAnimationFrame(()=>{if(active()&&trigger?.isConnected)trigger.focus();});
 }
 function keepPreviewFocus(event){
  if(event.key!=="Tab")return;
  const targets=Array.from(event.currentTarget.querySelectorAll("[data-preview-focus]"));
  if(!targets.length)return;
  const index=targets.indexOf(document.activeElement),step=event.shiftKey?-1:1;
  const next=index<0?(event.shiftKey?targets.length-1:0):(index+step+targets.length)%targets.length;
  event.preventDefault();targets[next].focus();
 }
 async function leave(action){if(busy)return;if(!dirty||(await confirmAction("Leave this editor? Unsaved changes will be lost. Only an explicitly saved draft can be restored.")))action();}
 function patch(key,value){setDraft(old=>({...old,[key]:value}));}
 function contact(key,value){setDraft(old=>({...old,contact:{...old.contact,[key]:value}}));}
 async function scratch(){if(dirty||hasContent){if(!(await confirmAction("Start a blank working draft? Your saved draft is unchanged until you choose Save draft.")))return;}setDraft(newResumeDraft());setNotesEpoch(n=>n+1);setNotice("Blank working draft started. Save only when you are ready.");}
 async function save(){
  if(hostedFeatureUnavailable("resume-builder")||issue||loading)return;const ctl=begin();if(!ctl)return;
  try{const {data:raw}=await axios.put(endpoint,{draftId:saved.draftId,revision:saved.revision,draft},{signal:ctl.signal,timeout:10000});const value=builderEnvelope(raw);if(!value?.draft)throw Error();if(!active()||ctl.signal.aborted)return;setDraft(value.draft);setBaseline(JSON.stringify(value.draft));setSaved({draftId:value.draftId,revision:value.revision,updatedAt:value.updatedAt});setNotice("Draft saved privately.");}
  catch(e){if(active()&&!ctl.signal.aborted)setError(e.response?.status===409?"Your saved draft changed in another session. Your edits are still here. Reload saved draft only if you want to discard these edits; no overwrite occurred.":"Draft save was not confirmed. Keep your edits and retry or reload the saved draft.");}
  finally{if(active()&&!ctl.signal.aborted)setBusy(false);}
 }
 async function removeSaved(){
  if(hostedFeatureUnavailable("resume-builder")||!saved.draftId||!(await confirmAction("Delete the saved draft and clear this editor? This does not delete any uploaded Resume PDF.")))return;const ctl=begin();if(!ctl)return;
  try{await axios.delete(endpoint,{params:{draftId:saved.draftId,revision:saved.revision},signal:ctl.signal,timeout:8000});if(!active()||ctl.signal.aborted)return;const next=newResumeDraft();setDraft(next);setBaseline(JSON.stringify(next));setSaved({draftId:null,revision:0,updatedAt:null});setNotesEpoch(n=>n+1);setNotice("Saved draft deleted.");}
  catch(e){if(active()&&!ctl.signal.aborted)setError(e.response?.status===409?"Saved draft changed. No deletion was confirmed. Reload before retrying.":"Draft deletion was not confirmed.");}
  finally{if(active()&&!ctl.signal.aborted)setBusy(false);}
 }
 async function prefill(){
  if(hostedFeatureUnavailable("resume-builder")||!importFields.length)return;const ctl=begin();if(!ctl)return;
  try{const {data:raw}=await axios.get(API_ORIGIN+"/api/student-profile/"+encodeURIComponent(account.email),{signal:ctl.signal,timeout:8000});if(!active()||ctl.signal.aborted)return;
   setDraft(old=>mergeBuilderProfile(old,raw,importFields));setStage(typeof raw?.currentYear==="string"?raw.currentYear:"");setNotice("Available profile fields added to empty fields only. Check and edit all details before sharing.");
  }catch{if(active()&&!ctl.signal.aborted)setError("Your profile could not be loaded. You can enter the details manually.");}
  finally{if(active()&&!ctl.signal.aborted)setBusy(false);}
 }
 async function chooseProjects(){
  if(hostedFeatureUnavailable("resume-builder"))return;const ctl=begin();if(!ctl)return;
  try{const {data:raw}=await axios.get(API_ORIGIN+"/api/portfolio/me",{signal:ctl.signal,timeout:8000});if(!active()||ctl.signal.aborted)return;setChoices(builderProjectChoices(raw));setSelected([]);}
  catch{if(active()&&!ctl.signal.aborted)setError("Saved projects are unavailable. You can add projects manually.");}
  finally{if(active()&&!ctl.signal.aborted)setBusy(false);}
 }
 function importProjects(){setDraft(old=>addBuilderProjects(old,choices||[],selected));setChoices(null);setSelected([]);setNotice("Selected project fields were added where space allowed. Only self-reported title, technologies, contribution and outcome text were used; overly long fields were omitted. Verify each entry.");}
 async function chooseReference(file){
  if(hostedFeatureUnavailable("resume-builder"))return;
  const generation=++referenceGeneration.current;
  if(referenceUrl.current){URL.revokeObjectURL(referenceUrl.current);referenceUrl.current=null;}setReference(null);setReferenceError("");
  const invalid=await builderReferenceMagicError(file);
  if(!active()||generation!==referenceGeneration.current)return;
  if(invalid){setReferenceError(invalid);return;}
  const url=URL.createObjectURL(file);referenceUrl.current=url;setReference({url,type:file.type});
 }
 function clearReference(){referenceGeneration.current++;if(referenceUrl.current)URL.revokeObjectURL(referenceUrl.current);referenceUrl.current=null;setReference(null);setReferenceError("");}

 const saveLabel=hostedFeatureUnavailable("resume-builder")?"Browser-only draft":loading?"Checking saved draft…":saved.draftId?(dirty?"Unsaved changes":"Draft saved"):"Not saved";
 return <section className="resume-builder" aria-label="Resume builder">
  <PageHeader className="resume-builder-header" icon={FileText} title="Create Resume" description="Build an editable, truthful text resume and review it before printing." headingId="resume-center-view-heading" headingTabIndex={-1} actions={<><button type="button" className={btn+" career-page-action"} disabled={busy} onClick={()=>leave(onBack)}><ArrowLeft size={16}/>Back to Resume Center</button>{!hostedFeatureUnavailable("resume-builder")&&<button type="button" className={primary+" career-page-action primary"} disabled={busy||loading||!!issue} onClick={save}><Save size={16}/>Save draft</button>}<button type="button" className={btn+" career-page-action"} disabled={busy||loading} aria-haspopup="dialog" aria-expanded={previewOpen} onClick={openPreview}><Eye size={16}/>Live Preview</button><AiFeatureLink feature="RESUME_CREATE" className={btn+" career-page-action"} disabled={busy||loading} confirmation={dirty?"Leave this editor? Unsaved changes may be lost. Your draft content is not transferred to AI guidance.":null}>AI guidance</AiFeatureLink></>}/><span role="status" className="resume-builder-status">{saveLabel}</span>
  {hostedFeatureUnavailable("resume-builder")&&<p className="resume-review-caution">Closed synthetic pilot: use fictional data. Drafts stay in this page only; private saving and profile/project import are disabled.</p>}
  {error&&<div role="alert" className="resume-review-error">{error}</div>}{notice&&<p role="status" className="resume-review-notice">{notice}</p>}
  <div className="resume-builder-grid">
   <fieldset disabled={busy||loading} className="resume-builder-editor"><legend className="sr-only">Resume draft editor</legend>
    <section className="career-panel resume-builder-card"><SectionHeading icon={FileText}>Start your Resume</SectionHeading><div className="resume-review-actions">{!hostedFeatureUnavailable("resume-builder")&&<button type="button" className={btn} disabled={!importFields.length} onClick={prefill}><GraduationCap size={16}/>Use my CareerOS profile</button>}<button type="button" className={btn} onClick={scratch}>Start from scratch</button>{!hostedFeatureUnavailable("resume-builder")&&<button type="button" className={btn} onClick={async ()=>{if(!dirty||(await confirmAction("Reload the saved draft and discard unsaved edits?")))load();}}>Reload saved draft</button>}</div>
     {!hostedFeatureUnavailable("resume-builder")&&<div className="resume-builder-import-fields" role="group" aria-label="Choose profile fields to import"><strong>Choose profile fields to fill if empty</strong>{[["contact","Name and email"],["phone","Phone (optional)"],["education","Education"],["skills","Practiced skills"],["goal","Target role"]].map(([id,label])=><label className="resume-review-authority" key={id}><input type="checkbox" checked={importFields.includes(id)} onChange={e=>setImportFields(old=>e.target.checked?[...old,id]:old.filter(x=>x!==id))}/>{label}</label>)}</div>}
     <Field label="Draft title (private)" value={draft.title} onChange={v=>patch("title",v)} max={80}/>
     <div className="resume-builder-fields two"><label className="resume-builder-field">Purpose<select value={draft.purpose} onChange={e=>patch("purpose",e.target.value)}>{Object.entries(BUILDER_PURPOSES).map(([id,title])=><option key={id} value={id}>{title}</option>)}</select></label><Field label="Target role (optional)" value={draft.targetRole} onChange={v=>patch("targetRole",v)} max={80} placeholder="e.g. Backend Engineer"/></div>{!hostedFeatureUnavailable("resume-builder")&&profileContext?.year&&profileContext.year!=="Unknown"&&<p className="resume-review-muted">Guidance uses your recorded academic year: {profileContext.year}{profileContext.branch?" · "+profileContext.branch:""}. Nothing is added to the draft automatically.</p>}<p className="resume-builder-guidance">{builderGuidance(draft.purpose,stage||(!hostedFeatureUnavailable("resume-builder")?profileContext?.year:""))}</p>
     <details><summary>Additional context (optional, browser only)</summary><div className="resume-builder-fields"><Field label="Target company (optional)" value={company} onChange={setCompany} max={120}/><Field label="Job requirements (optional)" value={listing} onChange={setListing} max={1500} multiline placeholder="Paste a public role requirement; no personal details."/><p className="resume-review-muted">Use this context to check your actual evidence. It is not sent, stored, printed or used to infer hiring eligibility. Read the real requirements yourself.</p>{listingTerms.length>0&&<div className="resume-builder-listing"><strong>Recognized listing terms</strong><ul>{listingTerms.map(t=><li key={t.term}>{t.term} · {t.recorded?"Recorded in a skill category":"Not recorded in a skill category"}</li>)}</ul><small>No inferred requirement, ability or eligibility. Add only skills you truly practiced.</small></div>}</div></details>
    </section>
    <section className="career-panel resume-builder-card"><SectionHeading icon={LayoutTemplate}>Choose a layout</SectionHeading>
     {!isFullInvite()&&!hostedFeatureUnavailable("resume-builder")&&<details><summary>Use a reference for style (optional)</summary><p className="resume-review-muted">Choose a redacted PDF or image you own or have permission to view. It stays in this browser and is not extracted, uploaded or copied into your Resume.</p><label className="resume-builder-field">Style reference<input type="file" accept="application/pdf,image/png,image/jpeg" onChange={e=>{chooseReference(e.target.files?.[0]);e.target.value="";}}/></label>{referenceError&&<p role="alert" className="resume-review-error">{referenceError}</p>}{reference&&<div className="resume-builder-reference"><button type="button" className={btn} onClick={clearReference}>Clear reference</button>{reference.type==="application/pdf"?<iframe title="Local redacted PDF style reference" src={reference.url} sandbox=""/>:<img src={reference.url} alt="Local redacted style reference"/>}<small className="resume-review-muted">Some browsers block embedded PDF previews; choose a redacted image if needed.</small></div>}</details>}
<div className="resume-builder-templates" role="group" aria-label="Resume templates">{Object.entries(BUILDER_TEMPLATES).map(([id,title])=><button className={"resume-builder-template"+(draft.template===id?" active":"")} type="button" aria-pressed={draft.template===id} key={id} onClick={()=>patch("template",id)}><span className={"resume-builder-template-sample sample-"+id.toLowerCase()} aria-hidden="true"><i/><i/><i/><i/></span>{title}</button>)}</div><p className="resume-review-muted">Single-column selectable text layouts. Visual preferences are not an employer ATS guarantee.</p>
    </section>
    <section className="career-panel resume-builder-card"><SectionHeading icon={FileText}>Contact and summary</SectionHeading><div className="resume-builder-fields two"><Field label="Name" value={draft.contact.name} onChange={v=>contact("name",v)}/><Field label="Email" value={draft.contact.email} onChange={v=>contact("email",v)}/><Field label="Phone (optional)" value={draft.contact.phone} onChange={v=>contact("phone",v)} max={40}/><Field label="Location (optional)" value={draft.contact.location} onChange={v=>contact("location",v)} max={120}/></div><Field label="Professional headline (optional)" value={draft.contact.headline} onChange={v=>contact("headline",v)} max={120} placeholder="e.g. CSE student interested in backend development"/>
     <p className="resume-review-muted">Add relevant professional contact links only. Do not include home addresses, student ID numbers or unnecessary personal data.</p>{draft.contact.links.map((l,i)=><div className="resume-builder-link" key={i}><Field label={"Link "+(i+1)+" label"} value={l.label} onChange={v=>contact("links",draft.contact.links.map((old,j)=>i===j?{...old,label:v}:old))} max={40} placeholder="LinkedIn / GitHub / Portfolio"/><Field label={"Link "+(i+1)+" HTTPS URL"} value={l.url} onChange={v=>contact("links",draft.contact.links.map((old,j)=>i===j?{...old,url:v}:old))} max={300}/><button type="button" className={btn} aria-label={"Remove link "+(i+1)} onClick={()=>contact("links",draft.contact.links.filter((_,j)=>j!==i))}><Trash2 size={15}/></button></div>)}<button type="button" className={btn} disabled={draft.contact.links.length>=4} onClick={()=>contact("links",[...draft.contact.links,{label:"",url:""}])}><Plus size={15}/>Add contact link</button>
     <Field label="Summary (optional)" value={draft.summary} onChange={v=>patch("summary",v)} max={1200} multiline placeholder="Two or three factual sentences about your relevant interests, practiced skills or contributions."/>
    </section>
    <ResumeNotes key={notesEpoch} onApply={(items,selectedIds)=>{
      const result=applyResumeNotes(draft,items,selectedIds);if(result.added)setDraft(result.draft);return result;
    }}/>
    <section className="career-panel resume-builder-card"><SectionHeading icon={FolderGit2}>Build your sections</SectionHeading><p className="resume-review-muted">Add, move or hide sections. Hidden content stays in your draft but is excluded from the PDF.</p>{!hostedFeatureUnavailable("resume-builder")&&<button type="button" className={btn} onClick={chooseProjects}>Choose saved projects</button>}<ProfessionalRecordImport account={account} onImport={(records,chosen)=>{setDraft(old=>addBuilderProfessionalRecords(old,records,chosen));setNotice("Selected student-reported metadata added where space allowed, without replacing existing entries. Check each imported fact and section visibility before sharing.");}}/>{choices&&<div className="resume-builder-project-choices"><strong>Choose your own projects to import</strong>{choices.length?choices.map(p=><label className="resume-review-authority" key={p.id}><input type="checkbox" checked={selected.includes(p.id)} onChange={e=>setSelected(old=>e.target.checked?[...old,p.id]:old.filter(id=>id!==p.id))}/>{p.title}</label>):<p className="resume-review-muted">No relevant saved project records available. Add your own entries below.</p>}<div className="resume-review-actions"><button className={primary} type="button" disabled={!selected.length} onClick={importProjects}>Add selected projects</button><button className={btn} type="button" onClick={()=>{setChoices(null);setSelected([]);}}>Cancel</button></div></div>}
     {draft.sections.map((section,i)=><SectionEditor key={section.id} section={section} index={i} total={draft.sections.length} onChange={value=>patch("sections",draft.sections.map(s=>s.id===section.id?value:s))} onMove={direction=>patch("sections",moveBuilderItem(draft.sections,i,direction))} onRemove={async ()=>{if((await confirmAction("Remove this section from your draft? You can hide it instead.")))patch("sections",draft.sections.filter(s=>s.id!==section.id));}}/>)}
     <div className="resume-builder-add-section"><label className="resume-builder-field">Section type<select value={kind} onChange={e=>setKind(e.target.value)}>{Object.entries(BUILDER_KINDS).map(([id,title])=><option value={id} key={id}>{title}</option>)}</select></label><button type="button" className={btn} disabled={draft.sections.length>=12} onClick={()=>patch("sections",[...draft.sections,newBuilderSection(kind)])}><Plus size={16}/>Add section</button></div>
    </section>
    {issue&&<p role="alert" className="resume-review-error">{issue}</p>}
    {!hostedFeatureUnavailable("resume-builder")&&saved.draftId&&<button className={btn+" resume-review-danger"} type="button" onClick={removeSaved}><Trash2 size={15}/>Delete saved draft</button>}
   </fieldset>
   <section className="career-panel resume-builder-export" aria-label="Review and export Resume"><div className="resume-builder-entry-top"><SectionHeading icon={FileText}>Review and export</SectionHeading><button type="button" className={btn} disabled={busy||loading} aria-haspopup="dialog" onClick={openPreview}><Eye size={16}/>Preview before sharing</button></div>
    <section className="resume-builder-final-check"><h3>Before sharing</h3>{warnings.length?<ul>{warnings.map(note=><li key={note}>{note}</li>)}</ul>:<p>No basic checklist prompt triggered. Read every entry and verify actual facts and formatting.</p>}<label className="resume-review-authority"><input type="checkbox" checked={confirmedDraft===JSON.stringify(draft)} onChange={e=>setConfirmedDraft(e.target.checked?JSON.stringify(draft):"")}/>I reviewed the visible Resume and confirm the details are accurate.</label><p className="resume-review-muted">A concise one-page resume is often useful for student roles; academic CVs may be longer when requested. Use the print preview to check page breaks without shrinking text until it is unreadable.</p></section>
    <div className="resume-review-actions"><button type="button" className={primary} disabled={busy||loading||!!issue||!hasContent||!canPrint} onClick={()=>window.print()}><Printer size={17}/>Print / Save as PDF</button>{!hostedFeatureUnavailable("resume-builder")&&<button type="button" className={btn} disabled={busy||loading||!!issue||!hasContent} onClick={()=>leave(()=>onAnalyze?.(undefined,{purpose:draft.purpose,targetRole:draft.targetRole}))}><Upload size={16}/>Review downloaded PDF</button>}</div>
    <p className="resume-review-muted">Choose “Save as PDF” in the print dialog. The output contains selectable text, not a screenshot. To review it, save the PDF first and then choose that file in Resume Center. Nothing is uploaded automatically.</p>
   </section>
  </div>
  {previewOpen&&<dialog ref={previewDialog} className="resume-builder-preview-dialog" aria-labelledby={previewHeading} onClose={closePreview} onKeyDown={keepPreviewFocus}>
   <div className="resume-builder-dialog-header"><div><h2 id={previewHeading}>Live Preview</h2><p className="resume-review-muted">The PDF uses this text and layout. Check the actual page breaks in print preview.</p></div><button type="button" className={btn} data-preview-focus onClick={()=>previewDialog.current?.close()}><X size={16}/>Close preview</button></div>
   <div className="resume-builder-paper" data-preview-focus tabIndex={0} aria-label="Resume document preview"><ResumeDocument draft={draft}/></div>
  </dialog>}
  {createPortal(<div className="resume-builder-print" aria-hidden="true"><ResumeDocument draft={draft}/></div>,document.body)}
 </section>;
}
