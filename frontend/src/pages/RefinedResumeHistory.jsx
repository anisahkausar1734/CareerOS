import {useEffect,useLayoutEffect,useRef,useState} from "react";
import axios from "axios";
import {History,Download} from "lucide-react";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {isPortfolioId,isRefinedRecord,portfolioEndpoint,portfolioRecords} from "../utils/resumePortfolio.js";
import {useConfirmation} from "../components/confirmation/useConfirmation.js";
import {refinedPath,refinedView,validRefinedRevision,downloadRefinedText} from "../utils/refinedPortfolio.js";
const btn="resume-review-button";
export default function RefinedResumeHistory({account,initialId,initialRevision,saved,dirty,workspaceToken,disabled,onOpen}){
 const [open,setOpen]=useState(false),[rows,setRows]=useState(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const confirmAction=useConfirmation();
 const alive=useRef(true),request=useRef(null),openRef=useRef(onOpen),workspaceRef=useRef(workspaceToken),runRef=useRef(null);
 useLayoutEffect(()=>{openRef.current=onOpen;workspaceRef.current=workspaceToken;},[onOpen,workspaceToken]);
 useEffect(()=>{alive.current=true;return()=>{alive.current=false;request.current?.abort();};},[]);
 useEffect(()=>{
  if(!isPortfolioId(initialId)||!validRefinedRevision(initialRevision))return;
  const ctl=new AbortController(),token=workspaceRef.current;const active=()=>!ctl.signal.aborted&&alive.current&&getAccount()===account;
  // Open only the exact record/revision explicitly selected in Resume Centre.
  axios.get(API_ORIGIN+refinedPath(initialId),{signal:ctl.signal,timeout:8000}).then(({data})=>{
   if(!active())return;const result=refinedView(data,initialId,initialRevision);if(!result)throw Error("Changed");if(workspaceRef.current!==token)throw Error("Working text changed");openRef.current(result);
  }).catch(()=>{if(active()){setError("The selected refined version changed or is unavailable. Open saved versions to choose the current revision.");setOpen(true);}});
  return()=>ctl.abort();
 },[account,initialId,initialRevision]);
 async function run(action,row){
  if(busy||disabled||getAccount()!==account)return;
  const ctl=new AbortController(),token=workspaceRef.current;request.current?.abort();request.current=ctl;setBusy(true);setError("");
  const active=()=>alive.current&&!ctl.signal.aborted&&getAccount()===account;
  try{
   if(action==="list"){
    const {data}=await axios.get(API_ORIGIN+portfolioEndpoint,{signal:ctl.signal,timeout:8000});
    if(!active())return;const found=portfolioRecords(data,{includeRefined:true});if(!found)throw Error("Unexpected records");setRows(found.filter(isRefinedRecord));
   }else{
    const {data}=await axios.get(API_ORIGIN+refinedPath(row.recordId),{signal:ctl.signal,timeout:8000});
    if(!active())return;const version=refinedView(data,row.recordId,row.refinementRevision);if(!version)throw Error("Changed");
    if(action==="download")downloadRefinedText(version.content.text);else if(workspaceRef.current===token)openRef.current(version);else throw Error("Working text changed");
   }
  }catch{if(active())setError("Could not confirm this saved version. Refresh the list and choose its current revision.");}
  finally{if(active())setBusy(false);}
 }
 async function confirmOpen(row){
  const token=workspaceRef.current;
  if(dirty&&!(await confirmAction({title:"Open saved version?",message:"Unsaved working text and inputs will be replaced. Your saved versions stay unchanged.",confirmLabel:"Open version"})))return;
  if(!alive.current||getAccount()!==account||workspaceRef.current!==token)return;
  await run("open",row);
 }
 // The server list is authoritative; a deleted or externally updated record is never invented from the open draft.
 const visible=rows;
 useLayoutEffect(()=>{runRef.current=run;});
 useEffect(()=>{if(!open||!saved?.recordId)return;const timer=setTimeout(()=>runRef.current?.("list"),0);return()=>clearTimeout(timer);},[open,saved?.recordId,saved?.refinementRevision]);
 return <section className="career-panel resume-refinement-card" aria-label="Saved refined versions">
  <div className="resume-review-actions"><button type="button" className={btn} aria-expanded={open} disabled={disabled||busy} onClick={()=>{setOpen(!open);if(!open)run("list");}}><History size={17}/>Saved refined versions</button>{saved&&<small>Open version: {saved.label} · revision {saved.refinementRevision}</small>}</div>
  {error&&<p role="alert" className="resume-review-error">{error}</p>}
  {open&&<><p>Open a saved editable version, or download its text. Print or save a PDF from its final preview. All versions also appear in Resume Centre.</p><button type="button" className={btn} disabled={busy||disabled} onClick={()=>run("list")}>Refresh saved versions</button>{busy&&<p role="status">Checking saved versions…</p>}
  {visible?.length===0&&<p>No saved refined versions yet. Approve your final Resume and choose Save refined version.</p>}
  {visible?.map(row=><div className="resume-review-signal" key={row.recordId}><strong>{row.label}</strong><p className="resume-review-muted">Refined editable version · updated {row.updatedLabel} · revision {row.refinementRevision}</p><div className="resume-review-actions"><button className={btn} disabled={busy||disabled} aria-label={"Open saved refined version "+row.label} onClick={()=>confirmOpen(row)}>Open / edit</button><button className={btn} disabled={busy||disabled} aria-label={"Download saved refined text "+row.label} onClick={()=>run("download",row)}><Download size={15}/>Text</button></div></div>)}
  </>}
 </section>;
}
