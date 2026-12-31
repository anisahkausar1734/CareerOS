import axios from "axios";
import {API_ORIGIN,hostedFeatureUnavailable} from "../config/apiOrigin.js";
import {getAccount} from "../services/session.js";
import {getOpportunitySessionRevision} from "./opportunityHandoff.js";
import {httpsUrlError} from "./inputValidation.js";
import {containsControl} from "./journeyInputs.js";

export const PROFESSIONAL_RECORD_TYPES=Object.freeze({CERTIFICATE:"Certificate",ACHIEVEMENT:"Achievement",AWARD:"Award",COMPETITION:"Competition",COURSE:"Course",WORKSHOP:"Workshop",PUBLICATION:"Publication",OTHER:"Other"});
export const professionalRecordsEndpoint=API_ORIGIN+"/api/professional-records/me";
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
export const newProfessionalEntry=()=>({id:crypto.randomUUID(),title:"",type:"CERTIFICATE",issuer:"",issueDate:null,expiryDate:null,credentialId:"",verificationUrl:null,skills:[],description:""});
function plainError(value,label,max,required=false,multiline=false){
 if(value==null)value="";
 if(typeof value!=="string"||value.length>max||containsControl(value,multiline)||/\p{Cf}|[\uD800-\uDFFF]/u.test(value))return label+" must contain at most "+max+" supported characters.";
 if(required&&!value.trim())return label+" is required.";
 return "";
}
function dateError(value,label){
 if(value==null||value==="")return "";
 if(typeof value!=="string"||!/^\d{4}-\d{2}-\d{2}$/.test(value)||value.startsWith("0000"))return "Enter a real "+label.toLowerCase()+".";
 const d=new Date(value+"T00:00:00Z");
 return Number.isNaN(d.valueOf())||d.toISOString().slice(0,10)!==value?"Enter a real "+label.toLowerCase()+".":"";
}
export function professionalEntryErrors(e={}){
 const skills=Array.isArray(e.skills)?e.skills:null;
 const keys=skills?.filter(s=>typeof s==="string").map(s=>s.trim().replace(/\s+/g," ").toLowerCase());
 const issue=dateError(e.issueDate,"Issue date"),expiry=dateError(e.expiryDate,"Expiry date");
 return {
 id:typeof e.id==="string"&&uuid.test(e.id)?"":"Invalid record identifier.",
 title:plainError(e.title,"Title",150,true),type:Object.hasOwn(PROFESSIONAL_RECORD_TYPES,e.type)?"":"Choose a record type.",
 issuer:plainError(e.issuer,"Issuer",120),issueDate:issue,
 expiryDate:expiry||(!issue&&e.issueDate&&e.expiryDate&&e.expiryDate<e.issueDate?"Expiry cannot precede issue date.":""),
 credentialId:plainError(e.credentialId,"Credential ID",120),
 verificationUrl:plainError(e.verificationUrl,"Verification link",500)||httpsUrlError(e.verificationUrl,{label:"Verification link",max:500}),
 skills:!skills||skills.length>10||skills.some(s=>plainError(s,"Each skill",80,true))||new Set(keys).size!==skills.length?"Use up to 10 distinct, nonblank skills of at most 80 characters.":"",
 description:plainError(e.description,"Description",500,false,true)
 };
}
const clean=s=>typeof s==="string"?s.replace(/\r\n?/g,"\n").trim():"";
export function normalizeProfessionalEntry(e){
 if(!e||Object.values(professionalEntryErrors(e)).some(Boolean))return null;
 return {id:e.id,title:clean(e.title),type:e.type,issuer:clean(e.issuer),issueDate:e.issueDate||null,expiryDate:e.expiryDate||null,credentialId:clean(e.credentialId),verificationUrl:clean(e.verificationUrl)||null,skills:e.skills.map(clean),description:clean(e.description)};
}
export function validateProfessionalRecordsView(v){
 if(!v||!Number.isSafeInteger(v.revision)||v.revision<0||!Array.isArray(v.entries)||v.entries.length>20)return null;
 const entries=v.entries.map(normalizeProfessionalEntry);
 if(entries.some(e=>!e)||new Set(entries.map(e=>e.id)).size!==entries.length)return null;
 return {revision:v.revision,entries};
}
// Only explicit consumer selection should use this safe factual projection;
// no private notes, credential ID or external verification URL by default.
export function professionalRecordProjection(e){
 const valid=normalizeProfessionalEntry(e);
 if(!valid)return null;
 const {id,title,type,issuer,issueDate,expiryDate,skills}=valid;
 return {id,title,type,issuer,issueDate,expiryDate,skills};
}
export async function fetchProfessionalRecords({signal}={}){
 if(hostedFeatureUnavailable("professional-records"))return null;
 const account=getAccount(),generation=getOpportunitySessionRevision();
 if(!account)throw Error("No authenticated account");
 const {data}=await axios.get(professionalRecordsEndpoint,{signal,timeout:8000});
 if(signal?.aborted||getAccount()!==account||generation!==getOpportunitySessionRevision())throw Error("Account changed");
 const view=validateProfessionalRecordsView(data);
 if(!view)throw Error("Invalid professional records");
 return view;
}
