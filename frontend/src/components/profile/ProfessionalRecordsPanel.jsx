import {useConfirmation} from "../confirmation/useConfirmation.js";
import {Link} from "react-router-dom";
import {useEffect,useRef,useState,useSyncExternalStore} from "react";
import {Award,ExternalLink,Plus,Pencil,Trash2,RefreshCw} from "lucide-react";
import axios from "axios";
import {hostedFeatureUnavailable} from "../../config/apiOrigin.js";
import {getAccount,subscribeAccount} from "../../services/session.js";
import {getOpportunitySessionRevision} from "../../utils/opportunityHandoff.js";
import {PROFESSIONAL_RECORD_TYPES,professionalRecordsEndpoint,newProfessionalEntry,professionalEntryErrors,normalizeProfessionalEntry,validateProfessionalRecordsView,fetchProfessionalRecords} from "../../utils/professionalRecords.js";
import "../../styles/professionalRecords.css";

function EntryEditor({draft,setDraft,busy,onSave,onCancel,blocked}){
 const [skill,setSkill]=useState("");
 const errors=professionalEntryErrors(draft);
 const nextSkill=skill.trim();
 const skillIssue=nextSkill?professionalEntryErrors({...draft,skills:[...draft.skills,skill]}).skills:"";
 const field=(key,label,limit,type="text")=><label className="professional-field" key={key}>{label}<input type={type} value={draft[key]??""} maxLength={limit} disabled={busy} onChange={e=>setDraft({...draft,[key]:e.target.value})} aria-invalid={!!errors[key]} aria-describedby={errors[key]?"professional-error-"+key:undefined}/>{errors[key]&&<span id={"professional-error-"+key} className="professional-error">{errors[key]}</span>}</label>;
 function addSkill(){if(nextSkill&&!skillIssue){setDraft({...draft,skills:[...draft.skills,nextSkill]});setSkill("");}}
 return <form className="professional-editor" onSubmit={e=>{e.preventDefault();if(!blocked&&!busy&&!Object.values(errors).some(Boolean)&&!nextSkill)onSave();}}>
  <h3>{draft.title?"Edit professional record":"Professional record details"}</h3>
  <div className="professional-editor-grid">
   {field("title","Title (required)",150)}
   <label className="professional-field">Type<select aria-label="Type" value={draft.type} disabled={busy} onChange={e=>setDraft({...draft,type:e.target.value})}>{Object.entries(PROFESSIONAL_RECORD_TYPES).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label>
   {field("issuer","Issuer / organization (optional)",120)}
   {field("credentialId","Credential ID (optional)",120)}
   {field("issueDate","Issue date (optional)",undefined,"date")}
   {field("expiryDate","Expiry date (optional)",undefined,"date")}
  </div>
  {field("verificationUrl","Verification link (optional)",500)}
  <p className="professional-muted">The link must be public HTTPS. CareerOS does not open or verify it automatically. Do not enter private access tokens or documents.</p>
  <div className="professional-field"><label htmlFor="professional-skill">Related skills (optional)</label><div className="professional-actions"><input id="professional-skill" value={skill} placeholder="Add a skill" maxLength={80} disabled={busy||draft.skills.length>=10} onChange={e=>setSkill(e.target.value)} onKeyDown={e=>{if(e.key==="Enter"){e.preventDefault();addSkill();}}}/><button type="button" className="professional-button" disabled={busy||!nextSkill||!!skillIssue} onClick={addSkill}>Add skill</button></div>{skillIssue&&<p className="professional-error">{skillIssue}</p>}{nextSkill&&!skillIssue&&<p className="professional-muted">Add this skill or clear it before saving.</p>}<div className="professional-actions">{draft.skills.map((s,i)=><button type="button" key={i} className="professional-tag" disabled={busy} onClick={()=>setDraft({...draft,skills:draft.skills.filter((_,j)=>i!==j)})} aria-label={"Remove skill "+s}>{s} ×</button>)}</div></div>
  <label className="professional-field">Description (optional)<textarea rows={3} maxLength={500} value={draft.description} disabled={busy} onChange={e=>setDraft({...draft,description:e.target.value})} aria-invalid={!!errors.description}/>{errors.description&&<span className="professional-error">{errors.description}</span>}</label>
  <div className="professional-actions"><button className="professional-primary" type="submit" disabled={busy||blocked||!!nextSkill||Object.values(errors).some(Boolean)}>Save record</button><button className="professional-button" type="button" disabled={busy} onClick={onCancel}>Cancel</button></div>
 </form>;
}
function RecordsList({view,onEdit,onDelete,busy,blocked}){
 return view.entries.length?<ul className="professional-list">{view.entries.map(entry=><li key={entry.id} className="professional-record"><div className="professional-record-head"><div><p className="professional-muted">{PROFESSIONAL_RECORD_TYPES[entry.type]}</p><h3>{entry.title}</h3>{entry.issuer&&<p>{entry.issuer}</p>}</div><div className="professional-actions"><button className="professional-button" type="button" disabled={busy||blocked} onClick={()=>onEdit(entry)} aria-label={"Edit "+entry.title}><Pencil size={15}/> Edit</button><button className="professional-button" type="button" disabled={busy||blocked} onClick={()=>onDelete(entry)} aria-label={"Delete "+entry.title}><Trash2 size={15}/> Delete</button></div></div>
  {(entry.issueDate||entry.expiryDate)&&<p className="professional-muted">{entry.issueDate?"Issued "+entry.issueDate:""}{entry.issueDate&&entry.expiryDate?" · ":""}{entry.expiryDate?"Expires "+entry.expiryDate:""}</p>}
  {entry.skills.length>0&&<div className="professional-actions">{entry.skills.map(s=><span className="professional-tag" key={s}>{s}</span>)}</div>}
  {(entry.credentialId||entry.description||entry.verificationUrl)&&<details><summary>Recorded details</summary>{entry.credentialId&&<p>Credential ID: {entry.credentialId}</p>}{entry.description&&<p className="whitespace-pre-wrap">{entry.description}</p>}{entry.verificationUrl&&<a className="professional-link" href={entry.verificationUrl} target="_blank" rel="noopener noreferrer">Open student-provided verification link <ExternalLink size={13}/></a>}</details>}
 </li>)}</ul>:<p className="professional-muted">No certificates or achievements recorded yet. Add one only if you want to.</p>;
}
function RecordsWorkspace({account,sessionRevision}){
 const confirmAction=useConfirmation();
 const [view,setView]=useState(null),[draft,setDraft]=useState(null),[attempt,setAttempt]=useState(0),[loading,setLoading]=useState(true),[busy,setBusy]=useState(false),[blocked,setBlocked]=useState(false),[notice,setNotice]=useState(""),[error,setError]=useState("");
 const mounted=useRef(false),pending=useRef(false);
 const active=()=>mounted.current&&getAccount()===account&&getOpportunitySessionRevision()===sessionRevision;
 useEffect(()=>{mounted.current=true;return()=>{mounted.current=false;}},[]);
 useEffect(()=>{
  if(hostedFeatureUnavailable("professional-records"))return;
  const controller=new AbortController();
  fetchProfessionalRecords({signal:controller.signal}).then(next=>{if(!controller.signal.aborted&&getAccount()===account&&getOpportunitySessionRevision()===sessionRevision){setView(next);setBlocked(false);setLoading(false);}}).catch(()=>{if(!controller.signal.aborted&&getAccount()===account&&getOpportunitySessionRevision()===sessionRevision){setError("Professional records could not be loaded. Nothing was changed.");setLoading(false);setBlocked(true);}});
  return()=>controller.abort();
 },[account,sessionRevision,attempt]);
 async function reload(){if(pending.current||draft&&!(await confirmAction("Discard unsaved edits and reload your saved records?")))return;setDraft(null);setLoading(true);setNotice("");setError("");setAttempt(n=>n+1);}
 async function mutate(entries,clear=false){
  if(!active()||hostedFeatureUnavailable("professional-records")||!view||blocked||pending.current)return;
  pending.current=true;setBusy(true);setError("");setNotice("");
  try{
   const response=clear?await axios.delete(professionalRecordsEndpoint,{params:{expectedRevision:view.revision},timeout:8000}):await axios.put(professionalRecordsEndpoint,{expectedRevision:view.revision,entries},{timeout:8000});
   if(!active())return;
   const next=validateProfessionalRecordsView(response.data);
   const noChange=!clear&&JSON.stringify(entries)===JSON.stringify(view.entries);
   if(!next||(next.revision!==view.revision+1&&!(noChange&&next.revision===view.revision))||JSON.stringify(next.entries)!==JSON.stringify(entries))throw Error("Unconfirmed update");
   setView(next);setDraft(null);setNotice(clear?"Professional records cleared.":"Professional records saved privately.");
  }catch(e){if(!active())return;if(e.response?.status===400)setError("Check the record fields. Your changes were not saved.");else{setBlocked(true);setError(e.response?.status===409?"Records changed elsewhere. Reload your current records before editing again.":"Save was not confirmed. Reload current records before retrying.");}}
  finally{pending.current=false;if(active())setBusy(false);}
 }
 function save(){const record=normalizeProfessionalEntry(draft);if(!record||!view)return;const exists=view.entries.some(e=>e.id===record.id);if(!exists&&view.entries.length>=20)return;mutate(exists?view.entries.map(e=>e.id===record.id?record:e):[...view.entries,record]);}
 async function remove(entry){if(draft&&!(await confirmAction("Discard unsaved record edits?")))return;if((await confirmAction("Delete this professional record?")))mutate(view.entries.filter(e=>e.id!==entry.id));}
 async function clear(){if((await confirmAction("Clear all saved certificates and achievements? This cannot be undone.")))mutate([],true);}
 return <section id="professional-records" className="career-panel professional-panel" aria-label="Certificates and Achievements">
  <div className="professional-heading"><span className="professional-icon"><Award size={22}/></span><div><h2>Certificates and Achievements</h2><p className="professional-muted">Record courses, awards, competitions, publications and other professional evidence. Student-reported, not independently verified.</p><Link className="professional-button inline-flex mt-2" to="/project-intelligence?view=professional-portfolio">Build professional portfolio</Link></div></div>
  {hostedFeatureUnavailable("professional-records")?<p className="professional-notice">Private professional records are unavailable in the closed hosted pilot. Use the local workspace for your own records.</p>:<>
   {notice&&<p className="professional-notice" role="status">{notice}</p>}{error&&<p className="professional-error" role="alert">{error}</p>}
   {loading?<p role="status">Loading private professional records…</p>:view&&<><div className="professional-actions"><span className="professional-muted">{view.entries.length} / 20 saved records</span><button type="button" className="professional-primary" disabled={busy||blocked||!!draft||view.entries.length>=20} onClick={()=>setDraft(newProfessionalEntry())}><Plus size={16}/> Add record</button><button type="button" className="professional-button" disabled={busy||blocked||!view.entries.length} onClick={clear}>Clear all records</button></div><RecordsList view={view} onEdit={async entry=>{if(!draft||(await confirmAction("Discard unsaved record edits?")))setDraft({...entry,skills:[...entry.skills]});}} onDelete={remove} busy={busy} blocked={blocked}/></>}
   {!loading&&<button type="button" className="professional-button self-start" disabled={busy} onClick={reload}><RefreshCw size={15}/> Reload records</button>}
   {draft&&<EntryEditor key={draft.id} draft={draft} setDraft={setDraft} busy={busy} blocked={blocked} onSave={save} onCancel={()=>setDraft(null)}/>}
   <p className="professional-muted">Optional and private to your account. Save each record explicitly. Adding a record does not add a profile skill, change a score or send information to a credential provider. Unsaved edits are lost when leaving.</p>
  </>}
 </section>;
}
export default function ProfessionalRecordsPanel(){
 const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount);
 const revision=useSyncExternalStore(subscribeAccount,getOpportunitySessionRevision,getOpportunitySessionRevision);
 return account?<RecordsWorkspace key={revision} account={account} sessionRevision={revision}/>:null;
}
