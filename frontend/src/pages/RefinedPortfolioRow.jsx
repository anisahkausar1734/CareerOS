import {useEffect,useLayoutEffect,useRef,useState} from "react";
import {Link} from "react-router-dom";
import axios from "axios";
import {FileText,Download,Trash2} from "lucide-react";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {useConfirmation} from "../components/confirmation/useConfirmation.js";
import {refinedPath,refinedView,downloadRefinedText} from "../utils/refinedPortfolio.js";
const btn="resume-review-button";
export default function RefinedPortfolioRow({account,row,disabled,onMutation,onRemoved,onRefresh}){
 const [busy,setBusy]=useState(false),[error,setError]=useState("");
 const confirmAction=useConfirmation();
 const alive=useRef(true),request=useRef(null),current=useRef({revision:row.refinementRevision,disabled});
 useLayoutEffect(()=>{current.current={revision:row.refinementRevision,disabled};},[row.refinementRevision,disabled]);
 useEffect(()=>{alive.current=true;return()=>{alive.current=false;request.current?.abort();};},[]);
 async function act(remove){
  if(busy||disabled||getAccount()!==account)return;
  if(remove&&!(await confirmAction({title:"Delete refined version?",message:"Only this saved editable version will be deleted. Your original and other versions stay unchanged.",confirmLabel:"Delete version",danger:true})))return;
  if(!alive.current||getAccount()!==account||current.current.disabled||current.current.revision!==row.refinementRevision)return;
  const ctl=new AbortController();request.current?.abort();request.current=ctl;setBusy(true);setError("");if(remove)onMutation(true);
  const active=()=>alive.current&&!ctl.signal.aborted&&getAccount()===account;
  try{
   if(remove){await axios.delete(API_ORIGIN+refinedPath(row.recordId),{params:{expectedRevision:row.refinementRevision},signal:ctl.signal});if(active()){onRemoved(row.recordId);await onRefresh();}}
   else{const {data}=await axios.get(API_ORIGIN+refinedPath(row.recordId),{signal:ctl.signal,timeout:8000});if(!active())return;const version=refinedView(data,row.recordId,row.refinementRevision);if(!version)throw Error("Changed record");downloadRefinedText(version.content.text);}
  }catch{if(active())setError(remove?"Deletion was not confirmed. Refresh the portfolio before retrying.":"The saved version changed or could not be confirmed. Refresh the portfolio.");}
  finally{if(remove&&getAccount()===account)onMutation(false);if(active())setBusy(false);}
 }
 return <div className="resume-overview-saved resume-overview-portfolio-record" aria-label={"Saved refined resume "+row.label}>
  <span className="resume-overview-icon resume-overview-icon--blue"><FileText size={21} aria-hidden="true"/></span>
  <div className="resume-overview-record-info"><strong>{row.label}</strong><p>Updated {row.updatedLabel} · revision {row.refinementRevision}</p><span className="resume-overview-record-status">Refined version · Editable text</span></div>
  <div className="resume-overview-record-score"><small>Saved refined Resume</small><strong>Ready to reopen</strong><span className="resume-overview-muted">Not a saved PDF. Open to edit, preview or print a PDF.</span></div>
  <div className="resume-overview-record-actions">
   <Link className={btn+" resume-review-primary"} to="/resume-refinement" state={{refinedRecordId:row.recordId,refinedRevision:row.refinementRevision}} aria-label={"Open refined version "+row.label} aria-disabled={disabled||busy} onClick={e=>{if(disabled||busy)e.preventDefault();}}>Open version</Link>
   <button type="button" className={btn} disabled={disabled||busy} onClick={()=>act(false)} aria-label={"Download editable text "+row.label}><Download size={15}/>Text</button>
   <button type="button" className={btn+" resume-review-danger"} disabled={disabled||busy} onClick={()=>act(true)} aria-label={"Delete refined version "+row.label}><Trash2 size={15}/>Delete</button>
   {error&&<p role="alert" className="resume-review-error">{error}</p>}
  </div>
 </div>;
}
