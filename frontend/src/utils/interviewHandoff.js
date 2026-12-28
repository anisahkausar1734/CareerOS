import {getAccount,subscribeAccount} from "../services/session.js";
import {getOpportunitySessionRevision} from "./opportunityHandoff.js";
import {isPortfolioId} from "./resumePortfolio.js";
import {reviewRevision} from "./resumeSessionReview.js";
import {journeyTextError} from "./journeyInputs.js";
const recordId=id=>typeof id==="string"&&/^[A-Za-z0-9._-]{1,128}$/.test(id)&&![".",".."].includes(id)?id:null;
export function interviewPrepPath({application,round,project}={}){
 const params=new URLSearchParams();
 if(recordId(application)){params.set("application",application);if(recordId(round))params.set("round",round);}
 if(recordId(project))params.set("project",project);
 return "/interview-prep"+(params.size?"?"+params.toString():"");
}
export function interviewSelection(search,applications,projects){
 const p=new URLSearchParams(search),a=p.get("application"),r=p.get("round"),j=p.get("project");
 const application=recordId(a)?(Array.isArray(applications)?applications:[]).find(x=>x?.id===a):null;
 const round=application&&recordId(r)&&Array.isArray(application.rounds)?application.rounds.find(x=>x?.id===r):null;
 const project=recordId(j)?(Array.isArray(projects)?projects:[]).find(x=>x?.id===j):null;
 return {application:application||null,round:round||null,project:project||null,unavailable:Boolean(a&&!application||r&&!round||j&&!project)};
}
const TTL=60000;
let pending=null,timer=null,seq=0;
function clear(){pending=null;if(timer!==null){clearTimeout(timer);timer=null;}}
subscribeAccount(clear);
function safeLine(value,max,multiline=false){
 if(value==null)return "";
 return typeof value==="string"&&!journeyTextError(value,{max,multiline})&&!/[\p{Cf}\p{Cs}]/u.test(value)?value.trim():null;
}
// Student-supplied listings or metadata-only context. No provider descriptions or private data in URL.
export function openInterviewOpportunity(navigate,context,account=getAccount()){
 if(typeof navigate!=="function"||!account||account!==getAccount()||!["manual","metadata"].includes(context?.source))return false;
 if(context.source==="metadata"&&context.requirements)return false;
 const role=safeLine(context.role,150),company=safeLine(context.company,150),requirements=safeLine(context.requirements,5000,true);
 if([role,company,requirements].includes(null)||!role)return false;
 const type=["INTERNSHIP","JOB","OTHER"].includes(context.type)?context.type:"";
 clear();const id=String(++seq);
 pending={id,account,revision:getOpportunitySessionRevision(),context:Object.freeze({role,company,type,requirements}),expires:Date.now()+TTL};
 timer=setTimeout(clear,TTL);timer?.unref?.();
 try{navigate("/interview-prep",{state:{interviewOpportunityHandoffId:id}});return true;}catch{clear();return false;}
}
export function consumeInterviewHandoff(id,account=getAccount()){
 if(pending&&Date.now()>=pending.expires)clear();
 if(!pending||pending.kind==="resume"||!account||account!==getAccount()||pending.account!==account||pending.revision!==getOpportunitySessionRevision()||id!==pending.id)return null;
 const value=pending.context;clear();return value;
}
// Exact private saved document reference only. It is not a document copy.
export function openInterviewResume(navigate,row,account=getAccount()){
 if(typeof navigate!=="function"||!account||account!==getAccount()||!row)return false;
 const resumeSource=row.primary===true&&row.recordId==="primary"?"PRIMARY":isPortfolioId(row.recordId)?"PORTFOLIO":null;
 const resumeUploadedAt=reviewRevision(row.uploadedAt);
 if(!resumeSource||!resumeUploadedAt)return false;
 clear();const id=String(++seq);
 pending={id,kind:"resume",account,revision:getOpportunitySessionRevision(),context:Object.freeze({resumeSource,resumeRecordId:resumeSource==="PRIMARY"?null:row.recordId,resumeUploadedAt}),expires:Date.now()+TTL};
 timer=setTimeout(clear,TTL);timer?.unref?.();
 try{navigate("/interview-prep",{state:{interviewResumeHandoffId:id}});return true;}catch{clear();return false;}
}
export function consumeInterviewResumeHandoff(id,account=getAccount()){
 if(pending&&Date.now()>=pending.expires)clear();
 if(!pending||pending.kind!=="resume"||!account||account!==getAccount()||pending.account!==account||pending.revision!==getOpportunitySessionRevision()||id!==pending.id)return null;
 const value=pending.context;clear();return value;
}
