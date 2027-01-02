import {useEffect,useLayoutEffect,useRef,useState} from "react";
import axios from "axios";
import {Save} from "lucide-react";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {isRefinedRecord,portfolioRecord} from "../utils/resumePortfolio.js";
import {useConfirmation} from "../components/confirmation/useConfirmation.js";
import {REFINED_ENDPOINT,refinedPath,refinedContent,refinedLabelError,refinedSaveBody} from "../utils/refinedPortfolio.js";
const btn="resume-review-button";
export default function RefinedResumeSave({account,draft,template,originalStyle,referenceStyle,ready,saved,onSaved,disabled=false}){
 const [label,setLabel]=useState(saved?.label||"Refined Resume"),[consented,setConsented]=useState(""),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const alive=useRef(true),request=useRef(null),operation=useRef(null),latest=useRef("");
 const confirmAction=useConfirmation();
 useEffect(()=>{alive.current=true;return()=>{alive.current=false;request.current?.abort();};},[]);
 const content=refinedContent(draft,template,originalStyle,referenceStyle),signature=content?JSON.stringify(content):"";
 const consent=!!signature&&consented===signature,labelError=refinedLabelError(label),canSave=ready&&consent&&!labelError&&!!content&&!busy&&!disabled;
 const currentKey=JSON.stringify([signature,label,saved?.recordId,saved?.refinementRevision,canSave]);
 useLayoutEffect(()=>{latest.current=currentKey;},[currentKey]);
 async function save(asNew){
  if(!canSave||getAccount()!==account)return;
  const updating=!asNew&&!!saved,key=JSON.stringify({content,label});
  if(updating&&!(await confirmAction({title:"Update saved version?",message:"This replaces only the selected editable version with the newly approved text and layout. The original and other versions stay unchanged.",confirmLabel:"Update version"})))return;
  if(!alive.current||getAccount()!==account||latest.current!==currentKey)return;
  if(!updating&&(!operation.current||operation.current.key!==key))operation.current={key,id:crypto.randomUUID()};
  const body=refinedSaveBody({content,label,operationId:updating?null:operation.current.id,expectedRevision:updating?saved.refinementRevision:null,approved:consent&&ready});
  if(!body)return;
  const ctl=new AbortController();request.current?.abort();request.current=ctl;setBusy(true);setError("");
  const active=()=>alive.current&&!ctl.signal.aborted&&getAccount()===account;
  try{
   const path=updating?refinedPath(saved.recordId):REFINED_ENDPOINT;
   const {data}=await axios[updating?"put":"post"](API_ORIGIN+path,body,{headers:{"X-CareerOS-Own-Resume":"true"},signal:ctl.signal,timeout:20000});
   if(!active())return;const row=portfolioRecord(data);
   if(!isRefinedRecord(row)||updating&&row.recordId!==saved.recordId)throw Error("Unconfirmed save");
   operation.current=null;setLabel(row.label);setConsented("");onSaved(row);
  }catch(e){if(active())setError(e.response?.status===409?"Save was not confirmed. The version may have changed, an identical version may exist, or all three additional slots may be occupied. Refresh saved versions or manage them in Resume Centre.":"Save was not confirmed. Retry the exact version safely, or check saved versions before saving a different one.");}
  finally{if(active())setBusy(false);}
 }
 return <section className="resume-review-signal" aria-label="Save approved refined Resume">
  <h3>Save refined Resume</h3><p>Only this approved Resume text and its layout are saved privately in Resume Centre and Saved refined versions. No original PDF, notes, opportunity requirements or profile evidence is stored with it. The three additional version slots are shared with uploaded PDFs.</p>
  <label className="resume-review-field">Version name<input maxLength={80} value={label} disabled={busy||disabled} onChange={e=>setLabel(e.target.value)}/></label>
  {labelError&&<p role="alert">{labelError}</p>}
  <label className="resume-review-authority"><input type="checkbox" checked={consent} disabled={!ready||!content||busy||disabled} onChange={e=>setConsented(e.target.checked?signature:"")}/>This is my own Resume. Save the approved text and layout privately.</label>
  {!ready&&<p className="resume-review-muted">Complete the final approval checklist before saving.</p>}
  {ready&&!content&&<p role="alert">The text contains unsupported characters or unfinished content. Correct the editable Resume before saving.</p>}
  <div className="resume-review-actions">{saved?<><button type="button" className={btn+" resume-review-primary"} disabled={!canSave} onClick={()=>save(false)}><Save size={16}/>Update saved version</button><button type="button" className={btn} disabled={!canSave} onClick={()=>save(true)}>Save as new version</button></>:<button type="button" className={btn+" resume-review-primary"} disabled={!canSave} onClick={()=>save(true)}><Save size={16}/>Save refined version</button>}</div>
  {busy&&<p role="status">Saving approved version…</p>}{error&&<p role="alert" className="resume-review-error">{error}</p>}
 </section>;
}
