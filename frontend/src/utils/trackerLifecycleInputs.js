import {textError,emailError,httpsUrlError} from "./inputValidation.js";
import {trackerDate} from "./applicationTracker.js";
import {todayIndia} from "./privateRecordInput.js";

export const lifecycleKeys=["opportunityDetails","contacts","communications","roundReflections","offerDetails"];
export const emptyLifecycle=()=>({opportunityDetails:null,contacts:[],communications:[],roundReflections:[],offerDetails:null});
export const emptyOpportunity=()=>({category:"",workMode:"",arrangement:"",department:"",requisitionId:"",duration:"",startDate:null,endDate:null,weeklyHours:null,academicCompatibility:"",academicRequirements:"",additionalInformation:""});
export const emptyOfferDetails=()=>({amount:"",currency:"",period:"",basis:"",status:"",receivedDate:null,fixedPay:"",variablePay:"",benefits:"",workConditions:"",learningMentorship:"",joiningConditions:""});
export const OFFER_PERIODS=["MONTH","YEAR","TOTAL","HOUR","DAY","WEEK","OTHER","UNKNOWN"];
export const OFFER_BASES=["STIPEND","FIXED","CTC","TOTAL","BASE","OTHER","UNKNOWN"];
export const OFFER_DETAIL_STATES=["RECEIVED","CONSIDERING","ACCEPTED","DECLINED","EXPIRED","WITHDRAWN","UNKNOWN"];
export const FEEDBACK_SOURCES=["STUDENT","EMPLOYER","OTHER","UNKNOWN"];
const dateError=(v,required=false)=>v?trackerDate(v)?"":"Choose a valid date from 1900 to 2100.":required?"Date is required.":"";
const issue=(value,label,max,required=false,multiline=false)=>textError(value,{label,max,required,multiline});
const enumError=(value,values)=>value&&!values.includes(value)?"Choose a supported value.":"";
const decimalError=v=>v&&!/^\d{1,14}(?:\.\d{1,2})?$/.test(v)?"Enter a nonnegative amount with up to two decimal places, without currency symbols.":"";
const idError=v=>typeof v==="string"&&/^[A-Za-z0-9_-]{1,64}$/.test(v)?"":"Invalid record identifier.";
const first=(...values)=>values.find(Boolean)||"";
function duplicateIds(list){return new Set(list.map(x=>x.id)).size!==list.length;}
export function lifecycleValidation(form,today=todayIndia()){
 const out={},o=form.opportunityDetails,d=form.offerDetails,contacts=form.contacts||[],communications=form.communications||[],reflections=form.roundReflections||[];
 if(o){for(const [key,label,max,multi] of [["category","Category",80],["workMode","Work mode",40],["arrangement","Arrangement",80],["department","Department / lab",150],["requisitionId","Reference ID",100],["duration","Duration",100],["academicCompatibility","Academic compatibility",300,true],["academicRequirements","Academic requirements",1000,true],["additionalInformation","Additional information",1500,true]])out["opportunity."+key]=issue(o[key],label,max,false,multi);out["opportunity.startDate"]=dateError(o.startDate);out["opportunity.endDate"]=dateError(o.endDate)||(o.startDate&&o.endDate&&o.endDate<o.startDate?"End date must be on or after start date.":"");out["opportunity.weeklyHours"]=o.weeklyHours!=null&&(!Number.isInteger(o.weeklyHours)||o.weeklyHours<0||o.weeklyHours>168)?"Enter whole hours from 0 to 168.":"";}
 if(contacts.length>10||duplicateIds(contacts))out.contacts="Use at most 10 unique contacts.";
 const contactIds=new Set(contacts.map(c=>c.id));
 for(const c of contacts)out["contact."+c.id]=first(idError(c.id),issue(c.name,"Contact name",120,true),issue(c.role,"Contact role",100),issue(c.organization,"Organization",150),c.email?.trim()?emailError(c.email):"",httpsUrlError(c.profileUrl,{label:"Profile URL",max:500}),issue(c.notes,"Contact notes",500,false,true));
 if(communications.length>30||duplicateIds(communications))out.communications="Use at most 30 unique communications.";
 for(const c of communications)out["communication."+c.id]=first(idError(c.id),dateError(c.date,true),c.date&&c.date>today?"Recorded communication date cannot be in the future.":"",issue(c.channel,"Channel",50,true),issue(c.subject,"Subject",160,true),issue(c.summary,"Summary",600,false,true),c.contactId&&!contactIds.has(c.contactId)?"Choose a retained contact or clear the contact reference.":"",dateError(c.followUpDate),c.followUpDate&&c.date&&c.followUpDate<c.date?"Follow-up must be on or after communication date.":"",c.followUpDone&&!c.followUpDate?"A completed follow-up needs a recorded follow-up date.":"");
 if(reflections.length>20||duplicateIds(reflections))out.reflections="Use at most 20 unique reflections.";
 const roundIds=new Set((form.rounds||[]).map(r=>r.id));
 for(const r of reflections)out["reflection."+r.id]=first(idError(r.id),dateError(r.recordedDate,true),r.recordedDate&&r.recordedDate>today?"Recorded reflection date cannot be in the future.":"",r.roundId&&!roundIds.has(r.roundId)?"Choose a retained round or clear the round reference.":"",issue(r.topics,"Topics",500,false,true),issue(r.workedWell,"What worked well",1000,false,true),issue(r.improve,"What to improve",1000,false,true),issue(r.feedback,"Feedback",1000,false,true),enumError(r.feedbackSource,FEEDBACK_SOURCES));
 if(d){out["offer.amount"]=decimalError(d.amount);out["offer.fixedPay"]=decimalError(d.fixedPay);out["offer.variablePay"]=decimalError(d.variablePay);out["offer.currency"]=d.currency&&!/^[A-Z]{3}$/.test(d.currency)?"Use a three-letter currency code, such as INR.":"";out["offer.period"]=enumError(d.period,OFFER_PERIODS);out["offer.basis"]=enumError(d.basis,OFFER_BASES);out["offer.status"]=enumError(d.status,OFFER_DETAIL_STATES);out["offer.receivedDate"]=dateError(d.receivedDate)||(d.receivedDate&&d.receivedDate>today?"Recorded offer received date cannot be in the future.":"");for(const [k,l] of [["benefits","Benefits"],["workConditions","Work conditions"],["learningMentorship","Learning or mentorship"],["joiningConditions","Joining conditions"]])out["offer."+k]=issue(d[k],l,1000,false,true);}
 return out;
}
// Preserve omitted legacy fields and never attach local-only private data to hosted CRUD.
export function lifecyclePayload(form,row,hosted=false){
 if(hosted)return {};
 const defaults=emptyLifecycle(),out={};
 for(const key of lifecycleKeys){const value=form[key]??defaults[key],previous=row?.[key]??defaults[key];if(JSON.stringify(value)!==JSON.stringify(previous))out[key]=value;}
 return out;
}
