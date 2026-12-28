import {getAccount,subscribeAccount} from "../services/session.js";
import {journeyTextError} from "./journeyInputs.js";
import {OPPORTUNITIES} from "./resumeOpportunity.js";
import {normalizeReviewRole} from "./resumeCenterReview.js";
import {opportunityLinkError} from "./refinementOpportunity.js";

// A one-time handoff while navigating inside the current signed-in tab. Only
// an opaque sequence marker is put in router state; content stays in memory.
// No provider descriptions, profile data, storage, network or automatic review.
const PATHS=Object.freeze({analysis:"/resume-center?view=details",refinement:"/resume-refinement"});
const TTL=60000;
let pending=null,expiry=null,sequence=0,revision=0;
function clear(){pending=null;if(expiry!==null){clearTimeout(expiry);expiry=null;}}
subscribeAccount(()=>{revision++;clear();});
export const getOpportunitySessionRevision=()=>revision;
function bounded(value,max,multiline=false,required=false){
 if(value===undefined&&!required)return "";
 if(journeyTextError(value,{max,multiline,required})||/[\p{Cf}\p{Cs}]/u.test(value))return null;
 return value.trim();
}
export function normalizeOpportunityHandoff(input){
 if(!input||typeof input!=="object"||Array.isArray(input)||input.source!=="manual")return null;
 const title=bounded(input.title,150,false,true),company=bounded(input.company,150),text=bounded(input.text,5000,true),link=bounded(input.link,500),role=bounded(input.role,100);
 if([title,company,text,link,role].includes(null)||!OPPORTUNITIES.some(o=>o.label===input.type)||opportunityLinkError(link))return null;
 const reviewRole=normalizeReviewRole(role||title);
 return Object.freeze({title,company,type:input.type,text,source:"manual",link,role:role||(title.length<=100?title:""),reviewRole:reviewRole||""});
}
export function openOpportunityHandoff(navigate,destination,input,account=getAccount()){
 if(typeof navigate!=="function"||!Object.hasOwn(PATHS,destination)||!account||getAccount()!==account)return false;
 const context=normalizeOpportunityHandoff(input);if(!context)return false;
 clear();const id=String(++sequence);
 pending={id,account,destination,context,expiresAt:Date.now()+TTL};
 expiry=setTimeout(clear,TTL);expiry?.unref?.();
 try{navigate(PATHS[destination],{state:{opportunityHandoffId:id}});return true;}catch{clear();return false;}
}
export function peekOpportunityHandoff(account,destination,id){
 if(pending&&Date.now()>=pending.expiresAt)clear();
 if(!account||getAccount()!==account||pending?.account!==account||pending.destination!==destination||pending.id!==id)return null;
 return pending.context;
}
export function takeOpportunityHandoff(account,destination,id){
 const value=peekOpportunityHandoff(account,destination,id);if(value)clear();return value;
}
export function opportunityRefinementContext(value){
 if(!value)return null;
 return {opportunityTitle:value.title,context:{opportunity:value.type,role:value.role,company:value.company,jd:value.text,jdSource:"manual",link:value.link,customName:value.type==="Custom opportunity"?value.title:""}};
}
