import {useEffect,useRef,useState} from "react";
import axios from "axios";
import {FileText,X} from "lucide-react";
import {API_ORIGIN,hostedFeatureUnavailable,isFullInvite} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {portfolioRecordPath} from "../utils/resumePortfolio.js";
const btn="resume-review-button";
const MAX_BYTES=2*1024*1024;

/** Only fixed owner-scoped routes or the permitted existing volatile file. No
 * external URL accepts input. The current primary may change outside this
 * page; the original viewer does not claim a pinned primary revision. */
export default function ResumeOriginalPreview({account,primary=false,recordId,file,permitted=false,disabled=false}){
 const dialog=useRef(null),trigger=useRef(null),operation=useRef(null),urlRef=useRef(null),alive=useRef(true);
 const [url,setUrl]=useState(""),[loading,setLoading]=useState(false),[error,setError]=useState("");
 const path=primary?"/api/resumes/file":recordId?portfolioRecordPath(recordId)+"/file":null;
 const local=!primary&&!recordId&&permitted&&file instanceof Blob;
 const allowed=!hostedFeatureUnavailable("resume-private")&&(primary||recordId&&portfolioRecordPath(recordId)||local);
 const active=()=>alive.current&&getAccount()===account;
 useEffect(()=>{
  alive.current=true;
  return()=>{alive.current=false;operation.current?.abort();if(urlRef.current)URL.revokeObjectURL(urlRef.current);urlRef.current=null;};
 },[]);
 function clear(){
  operation.current?.abort();operation.current=null;
  if(urlRef.current)URL.revokeObjectURL(urlRef.current);urlRef.current=null;
  setUrl("");setLoading(false);setError("");
 }
 function closed(){clear();trigger.current?.focus();}
 async function open(){
  if(!allowed||disabled||!active()||dialog.current?.open)return;
  clear();dialog.current?.showModal();
  const controller=new AbortController();operation.current=controller;setLoading(true);
  try{
   const blob=local?file:(await axios.get(API_ORIGIN+path,{signal:controller.signal,responseType:"blob",timeout:15000})).data;
   if(!active()||controller.signal.aborted||!dialog.current?.open)return;
   if(!(blob instanceof Blob)||blob.size<5||blob.size>MAX_BYTES)throw new Error("Invalid PDF");
   const magic=await blob.slice(0,5).text();
   if(!active()||controller.signal.aborted||!dialog.current?.open)return;
   if(magic!=="%PDF-")throw new Error("Invalid PDF");
   const safeBlob=new Blob([blob],{type:"application/pdf"});
   const next=URL.createObjectURL(safeBlob);urlRef.current=next;setUrl(next);
  }catch{if(active()&&!controller.signal.aborted)setError("Original PDF could not be opened. Return to the review or download it through the available owner controls.");}
  finally{if(active()&&!controller.signal.aborted)setLoading(false);}
 }
 if(!allowed)return null;
 return <>
  <button ref={trigger} type="button" className={btn} disabled={disabled} onClick={open}><FileText size={16} aria-hidden="true"/>{isFullInvite()?"Download original Resume":"View Original Resume"}</button>
  <dialog ref={dialog} className="resume-original-dialog" aria-labelledby="resume-original-title" onClose={closed}>
    <header className="resume-review-row"><h2 id="resume-original-title">Original PDF</h2><button type="button" className={btn} onClick={()=>dialog.current?.close()}><X size={16} aria-hidden="true"/>Close preview</button></header>
    <p className="resume-review-muted">{primary?"This is the current saved private PDF and may have changed since the review; re-run the review if it was replaced.":local?"This is the temporary file selected for this review; it is not saved or uploaded again.":"This is the selected additional private PDF."} {isFullInvite()?"Use the private download; embedded preview is unavailable.":"Preview depends on your browser's local PDF viewer."} No visual or ATS layout grading is performed.</p>
    {loading&&<p role="status">Opening authorized PDF…</p>}{error&&<p role="alert" className="resume-review-error">{error}</p>}
    {url&&<>{!isFullInvite()&&<><iframe title="Original Resume PDF" sandbox="" src={url}/><a className={btn} href={url} target="_blank" rel="noopener noreferrer">Open in browser PDF viewer</a></>}{!local&&<a className={btn} href={url} download="resume.pdf">Download this private PDF</a>}<p className="resume-review-muted">If the embedded viewer is unavailable, use your original file or private download. Close the preview to revoke its temporary browser URL.</p></>}
  </dialog>
 </>;
}
