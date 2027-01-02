import {useConfirmation} from "../components/confirmation/useConfirmation.js";
import {useCallback,useEffect,useRef,useState} from "react";
import axios from "axios";
import {FileText,Download,Trash2} from "lucide-react";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {sessionReviewFor} from "../utils/resumeSessionReview.js";
import {portfolioEndpoint,portfolioRecordPath,portfolioRecords,isRefinedRecord} from "../utils/resumePortfolio.js";
import RefinedPortfolioRow from "./RefinedPortfolioRow.jsx";
import PortfolioEvidenceScore from "./PortfolioEvidenceScore.jsx";
const btn="resume-review-button";
const endpoint=API_ORIGIN+portfolioEndpoint;
export default function ResumePortfolioRecords({account,profile,profileStatus,onReview,onReanalyze,reviews,onRecords,onRemoved,onMutation,disabled=false}){
 const confirmAction=useConfirmation();
 const alive=useRef(true),request=useRef(null),listRequest=useRef(null);
 const active=useCallback(()=>alive.current&&getAccount()===account,[account]);
 const [records,setRecords]=useState(null),[loading,setLoading]=useState(true),[busy,setBusy]=useState(false),[error,setError]=useState(""),[notice,setNotice]=useState("");
 const refresh=useCallback(async()=>{
  listRequest.current?.abort();const ctl=new AbortController();listRequest.current=ctl;setLoading(true);setError("");
  try{const response=await axios.get(endpoint,{signal:ctl.signal});const next=portfolioRecords(response.data,{includeRefined:true});if(!next)throw new Error("Unexpected portfolio response");if(active()&&!ctl.signal.aborted){setRecords(next);onRecords(next);}}
  catch{if(active()&&!ctl.signal.aborted){setRecords(null);setError("Additional saved resumes are unavailable. Retry when the portfolio service is available.");}}
  finally{if(active()&&!ctl.signal.aborted)setLoading(false);}
 },[active,onRecords]);
 useEffect(()=>{alive.current=true;let cancelled=false;queueMicrotask(()=>{if(!cancelled)refresh();});return()=>{cancelled=true;alive.current=false;request.current?.abort();listRequest.current?.abort();onMutation(false);};},[refresh,onMutation]);
 async function remove(row){
  const prior=request.current;
  if(!active()||busy||!(await confirmAction("Delete "+row.label+" from your resume portfolio? Download a copy first if you want to keep it. Your current resume is unchanged.")))return;
  if(!active()||request.current!==prior)return;
  request.current?.abort();const ctl=new AbortController();request.current=ctl;setBusy(true);onMutation(true);setError("");setNotice("");
  try{await axios.delete(API_ORIGIN+portfolioRecordPath(row.recordId),{signal:ctl.signal});if(!active()||ctl.signal.aborted)return;onRemoved(row.recordId);setNotice("Additional resume deleted.");await refresh();}
  catch{if(active()&&!ctl.signal.aborted){setError("Deletion was not confirmed. Refresh before retrying.");}}
  finally{if(active()&&!ctl.signal.aborted){setBusy(false);onMutation(false);}}
 }
 async function original(row){
  if(!active()||busy)return;
  request.current?.abort();const ctl=new AbortController();request.current=ctl;setBusy(true);setError("");
  try{const response=await axios.get(API_ORIGIN+portfolioRecordPath(row.recordId)+"/file",{responseType:"blob",signal:ctl.signal});if(!active()||ctl.signal.aborted)return;const url=URL.createObjectURL(response.data),a=document.createElement("a");a.href=url;a.download=row.fileName||"careeros-portfolio-resume.pdf";a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);}
  catch{if(active()&&!ctl.signal.aborted)setError("PDF download unavailable.");}
  finally{if(active()&&!ctl.signal.aborted)setBusy(false);}
 }
 return <section aria-label="Additional saved Resumes" className="resume-overview-additional">
  <div className="resume-overview-section-title"><h3>Additional saved Resumes</h3>{records&&<small className="resume-overview-muted">{records.length} of 3 additional saved versions</small>}</div>
  <p className="resume-overview-muted">Additional versions stay separate from your current resume used by other CareerOS features. {records?.length===3?"The additional version limit is reached; delete an unneeded version before saving another.":""}</p>
  {error&&<div role="alert" className="resume-review-error">{error} <button type="button" className={btn} disabled={busy||loading} onClick={refresh}>Refresh portfolio</button></div>}{notice&&<p role="status" className="resume-review-notice">{notice}</p>}
  {loading?<p role="status" className="resume-overview-muted">Checking additional resumes…</p>:records?.length===0?<p className="resume-overview-muted">No additional saved resumes yet.</p>:records?.map(row=>{
   if(isRefinedRecord(row))return <RefinedPortfolioRow key={row.recordId} {...{account,row,onMutation,onRemoved}} onRefresh={refresh} disabled={busy||disabled}/>;
   const previous=sessionReviewFor(reviews,row);
   return <div key={row.recordId} className="resume-overview-saved resume-overview-portfolio-record" aria-label={"Saved resume "+row.label}><span className="resume-overview-icon resume-overview-icon--blue"><FileText size={21} aria-hidden="true"/></span><div className="resume-overview-record-info"><strong>{row.label}</strong>{row.fileName&&<p className="resume-overview-filename">{row.fileName}</p>}{row.uploadedLabel&&<p>Uploaded {row.uploadedLabel}</p>}<span className="resume-overview-record-status">{row.textAvailable?"Saved PDF":"Text unreadable"}</span></div><PortfolioEvidenceScore {...{account,row,profile,profileStatus,previous}}/><div className="resume-overview-record-actions"><button type="button" className={btn+" resume-review-primary"} disabled={busy||disabled} aria-label={(previous?"Open Review for ":"Review now for ")+row.label} onClick={()=>onReview(row)}>{previous?"Open Review":"Review now"}</button><button type="button" className={btn} disabled={busy||disabled} aria-label={"Re-analyze "+row.label} onClick={()=>onReanalyze(row)}>Re-analyze</button><button type="button" className={btn} disabled={busy||disabled} aria-label={"Download "+row.label} onClick={()=>original(row)}><Download size={15}/>PDF</button><button type="button" className={btn+" resume-review-danger"} disabled={busy||disabled} aria-label={"Delete "+row.label} onClick={()=>remove(row)}><Trash2 size={15}/>Delete</button></div></div>;
  })}

 </section>;
}
