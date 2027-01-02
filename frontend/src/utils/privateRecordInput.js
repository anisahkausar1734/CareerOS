import {textError,labelError,httpsUrlError,githubUrlError} from "./inputValidation.js";
import {normalizeSkills} from "./skillSuggestions.js";
const allowedStatuses=(value,states)=>states.includes(value)?"":"Choose a supported status.";
export function technologyError(values){
 if(!Array.isArray(values)||values.length>30)return "Use at most 30 technology tags.";
 if(values.some(value=>typeof value!=="string"||labelError(value,{label:"Technology",required:true,max:80})))return "Each technology must be a nonblank single-line label of at most 80 characters.";
 const keys=values.map(value=>value.trim().replace(/\s+/g," ").toLocaleLowerCase("en"));
 return new Set(keys).size===values.length?"":"Remove duplicate technology tags (case-insensitive).";
}
// Existing older tags may be outside current bounds. Do not discard them on load.
export const cleanedTechnologies=values=>normalizeSkills(values,30);
export function repositoryError(value){
 const issue=httpsUrlError(value,{label:"Repository URL",max:3500});
 if(issue||!value?.trim())return issue;
 const host=new URL(value.trim()).hostname.toLowerCase();
 return host==="github.com"||host==="www.github.com"?githubUrlError(value):"";
}
export function projectInputErrors(form,states){
 return {
  projectName:labelError(form.projectName,{label:"Project name",required:true,max:150}),
  status:allowedStatuses(form.status,states),
  description:textError(form.description,{label:"Project description",max:3000,multiline:true}),
  techStack:technologyError(form.techStack),
  githubUrl:repositoryError(form.githubUrl),
  liveUrl:httpsUrlError(form.liveUrl,{label:"Live demo URL",max:3500}),
  individualContribution:textError(form.individualContribution,{label:"Individual contribution",max:1600,multiline:true}),
  achievements:textError(form.achievements,{label:"Achievements",max:1200,multiline:true})
 };
}
export function todayIndia(date=new Date()){
 const parts=new Intl.DateTimeFormat("en-CA",{timeZone:"Asia/Kolkata",year:"numeric",month:"2-digit",day:"2-digit"}).formatToParts(date);
 const at=key=>parts.find(x=>x.type===key)?.value;
 return at("year")+"-"+at("month")+"-"+at("day");
}
export function applicationDateError(value,today=todayIndia()){
 if(!value)return "";
 if(typeof value!=="string"||!/^\d{4}-\d{2}-\d{2}$/.test(value))return "Enter a valid application date (YYYY-MM-DD).";
 const date=new Date(value+"T00:00:00Z");
 if(Number.isNaN(date.valueOf())||date.toISOString().slice(0,10)!==value||value<"1900-01-01")return "Enter a real application date from 1900 onward.";
 return value>today?"Application date cannot be in the future.":"";
}
export function trackerInputErrors(form,states,today=todayIndia()){
 return {
 company:labelError(form.company,{label:"Company",required:true,max:150}),role:labelError(form.role,{label:"Role",required:true,max:150}),
 status:allowedStatuses(form.status,states),notes:textError(form.notes,{label:"Notes",max:2000,multiline:true}),
 listingUrl:httpsUrlError(form.listingUrl,{label:"Listing URL"}),applicationDate:applicationDateError(form.applicationDate,today)
 };
}
export function opportunityInputErrors(filters,context,internship){
 const company=typeof filters.dreamCompany==="string"?filters.dreamCompany.trim().replace(/\s+/g," "):"";
 return {
 role:context?.roles?.includes(filters.role)?"":"Choose a listed role.",
 city:context?.cities?.includes(filters.city)?"":"Choose a listed location.",
 workMode:["","Remote","Hybrid","Onsite"].includes(filters.workMode)?"":"Choose a supported work mode.",
 employmentType:internship||["","PARTTIME","FULLTIME","CONTRACTOR"].includes(filters.employmentType)?"":"Choose a supported employment type.",
 experience:["","Fresher","1-3 Years","3-5 Years"].includes(filters.experience)?"":"Choose a supported experience filter.",
 dreamCompany:!company||(/^[\p{L}\p{N} .,+#&()/-]{1,80}$/u.test(company)&&/\p{L}/u.test(company)&&!company.includes(".."))?"":"Use an employer name (letters, common punctuation, no contact details or IDs)."
 };
}
