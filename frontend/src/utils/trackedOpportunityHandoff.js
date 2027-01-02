import {getAccount,subscribeAccount} from "../services/session.js";
import {getOpportunitySessionRevision,openOpportunityHandoff} from "./opportunityHandoff.js";
import {journeyTextError} from "./journeyInputs.js";
import {requirementsQualityError} from "./opportunityManualQuality.js";
import {safeApplyUrl} from "../components/jobs/opportunityUtils.js";
const TTL=60000;
let pending=null,timer=null,sequence=0;
function clear(){pending=null;if(timer!==null){clearTimeout(timer);timer=null;}}
subscribeAccount(clear);
const line=(value,max,required=false)=>{
 if(value==null&&!required)return "";
 if(journeyTextError(value,{max,required})||/[\p{Cf}\p{Cs}]/u.test(value))return null;
 return value.trim();
};
export function trackerUserRequirements(value){
 if(typeof value!=="string"||journeyTextError(value,{max:5000,multiline:true})||/[\p{Cf}\p{Cs}]/u.test(value))return null;
 return value;
}
const recordId=id=>typeof id==="string"&&/^[A-Za-z0-9._-]{1,128}$/.test(id)&&id!=="."&&id!==".."?id:null;
const revision=value=>Number.isSafeInteger(value)&&value>=0?value:null;
export function normalizeTrackedOpportunity(row){
 if(!row||typeof row!=="object"||!recordId(row.id))return null;
 const expectedRevision=revision(row.revision??0),title=line(row.role,150,true),company=line(row.company,150,true),location=line(row.location,150),recordedSource=line(row.source,100),requirements=trackerUserRequirements(row.requirements??"");
 if([expectedRevision,title,company,location,recordedSource,requirements].includes(null))return null;
 const type=["INTERNSHIP","JOB","OTHER"].includes(row.opportunityType)?row.opportunityType:"UNKNOWN",link=safeApplyUrl(row.listingUrl)||"";
 return Object.freeze({recordId:row.id,expectedRevision,title,company,location,recordedSource,requirements,type,link});
}
export function openTrackedOpportunity(navigate,row,account=getAccount()){
 if(typeof navigate!=="function"||!account||getAccount()!==account)return false;
 const context=normalizeTrackedOpportunity(row);if(!context)return false;
 clear();const id=String(++sequence),destination=context.type==="INTERNSHIP"?"/internships":"/jobs";
 pending={id,account,revision:getOpportunitySessionRevision(),destination,context,expiresAt:Date.now()+TTL};
 timer=setTimeout(clear,TTL);timer?.unref?.();
 try{navigate(destination+"?mode=analyze",{state:{trackedOpportunityHandoffId:id}});return true;}catch{clear();return false;}
}
export function peekTrackedOpportunity(account,destination,id){
 if(pending&&Date.now()>=pending.expiresAt)clear();
 if(!account||account!==getAccount()||pending?.account!==account||pending.revision!==getOpportunitySessionRevision()||pending.destination!==destination||pending.id!==id)return null;
 return pending.context;
}
export function takeTrackedOpportunity(account,destination,id){const value=peekTrackedOpportunity(account,destination,id);if(value)clear();return value;}
export function trackedManualValues(context){return context?{title:context.title,company:context.company,location:context.location,workMode:"",description:context.requirements,applyLink:context.link,purpose:""}:null;}
export function trackedContextMatches(context,job){
 if(!context||!job)return false;const key=value=>typeof value==="string"?value.trim().toLowerCase():"";
 return key(context.title)===key(job.title)&&key(context.company)===key(job.company)&&key(context.location)===key(job.location)&&context.link===(safeApplyUrl(job.applyLink)||"");
}
export function requirementsAttachment(record,value){const id=recordId(record?.recordId??record?.id),expectedRevision=revision(record?.expectedRevision??record?.revision),requirements=trackerUserRequirements(value);return id&&expectedRevision!==null&&requirements!==null&&requirements.trim()&&!requirementsQualityError(requirements,{required:true})?{path:"/api/applications/"+encodeURIComponent(id)+"/requirements",payload:{requirements,expectedRevision}}:null;}
export function trackedOpportunityPurpose(type,purpose=""){
 if(["Research internship","Research position"].includes(purpose))return "Research internship / fellowship";
 if(purpose==="Part-time job")return "Part-time role";
 if(["Fresher job","Graduate engineer trainee"].includes(purpose))return "Campus placement / graduate job";
 if(purpose==="Experienced job")return "Other employment / freelance";
 if(purpose==="Apprenticeship")return "Professional development";
 if(["Technical internship","Industrial training","Core engineering internship","Startup internship"].includes(purpose))return "Industry internship";
 return type==="INTERNSHIP"?"Industry internship":type==="JOB"?"Other employment / freelance":type==="OTHER"?"Custom opportunity":"General review / Not sure";
}
export function openTrackedRefinement(navigate,row,account=getAccount()){
 const context=normalizeTrackedOpportunity(row);if(!context)return false;
 const type=trackedOpportunityPurpose(context.type);
 return openOpportunityHandoff(navigate,"refinement",{title:context.title,company:context.company,type,text:context.requirements,source:"manual",link:context.link.length<=500?context.link:"",role:context.title.length<=100?context.title:""},account);
}
