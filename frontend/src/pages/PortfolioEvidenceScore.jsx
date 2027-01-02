import {useEffect,useState} from "react";
import axios from "axios";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {GENERAL_CONTEXT,resumeCenterReview} from "../utils/resumeCenterReview.js";
import {resumeChecklistScore,overallResumeChecklist} from "../utils/resumeChecklistScore.js";
import {matchesReviewData} from "../utils/resumeSessionReview.js";
import {portfolioRecordPath} from "../utils/resumePortfolio.js";

/** At most one local deterministic, owner-scoped GET per displayed saved PDF.
 * Never persists scores, sends listing context, requests raw bytes or uses a provider. */
export default function PortfolioEvidenceScore({account,row,profile,profileStatus,initialData,previous,disabled=false}){
 const [result,setResult]=useState(null);
 const {recordId,uploadedAt,fileName,primary}=row||{};
 const key=recordId&&uploadedAt?recordId+"@"+uploadedAt:"";
 useEffect(()=>{
  if(disabled||!key||profileStatus==="loading")return;
  const controller=new AbortController(),record={recordId,uploadedAt,fileName,primary};
  const active=()=>!controller.signal.aborted&&getAccount()===account;
  function accept(data){
   if(!active())return;
   const valid=matchesReviewData(record,data)&&(data.targetRole??"")==="";
   setResult({key,profile,profileStatus,valid,data:valid?data:null,checkedAt:new Date().toISOString()});
  }
  if(primary&&initialData&&(initialData.targetRole??"")===""&&matchesReviewData(record,initialData)){
   Promise.resolve().then(()=>accept(initialData));
  }else{
   const path=primary?"/api/resume-analysis/me":portfolioRecordPath(recordId)+"/review";
   axios.get(API_ORIGIN+path,{params:{targetRole:""},signal:controller.signal,timeout:10000}).then(({data})=>accept(data)).catch(()=>{if(active())setResult({key,profile,profileStatus,valid:false,data:null,checkedAt:new Date().toISOString()});});
  }
  return()=>controller.abort();
 },[account,key,recordId,uploadedAt,fileName,primary,profile,profileStatus,initialData,disabled]);
 const fresh=result?.key===key&&result.profile===profile&&result.profileStatus===profileStatus?result:null;
 const view=fresh?.valid&&!disabled?resumeCenterReview(fresh.data,GENERAL_CONTEXT,{personal:true,profile}):null;
 const scoped=view?resumeChecklistScore(view):null,score=view?overallResumeChecklist(view,scoped):null;
 const old=previous?.score;
 return <div className="resume-overview-record-score">
  <small>General evidence review</small>
  {score?.available?<><strong>{score.score}%</strong><span className="resume-overview-muted">{score.found} of {score.assessed} checklist cues · not an ATS or hiring score.</span></>:<><strong>{!disabled&&key&&!fresh?"Checking…":"Not assessed"}</strong><span className="resume-overview-muted">{disabled?"Private review unavailable.":!key?"Refresh the saved version first.":!fresh?"Checking current document and recorded profile.":!fresh.valid?"Current saved document or review could not be confirmed.":fresh.data?.status==="TEXT_UNAVAILABLE"?"PDF text was not readable.":scoped?.reason||score?.reason||"Insufficient comparable document evidence."}</span></>}
  {fresh&&<small className="resume-overview-muted">Checked {new Date(fresh.checkedAt).toLocaleString(undefined,{dateStyle:"medium",timeStyle:"short"})} · general context</small>}
  {previous&&<details><summary>Last review this session</summary><span className="resume-overview-muted">{old?old.score+"% · "+old.scope:"Not assessed for that review"}. Historical session context, not the current general checklist.</span></details>}
 </div>;
}
