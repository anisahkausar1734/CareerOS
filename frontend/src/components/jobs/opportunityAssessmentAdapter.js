import {assessOpportunity} from "../../utils/opportunityAssessment.js";
export const opportunityDescription=job=>typeof (job.manual?job.description:job.providerDescription)==="string"&&(job.manual?job.description:job.providerDescription).length<=5000?(job.manual?job.description:job.providerDescription):"";
export function assessJob(job,candidate,internship,extra={}){
 return assessOpportunity({listing:opportunityDescription(job),title:job.title,role:job.title,internship,opportunityType:job.purpose||job.employmentType,listingPartial:!job.manual&&job.providerDescriptionTruncated===true,...candidate,...extra});
}
export function eligibilityLabel(a){if(!a?.eligibility?.rows?.length)return "No documented eligibility available";return ({NOT_SATISFIED:"Mandatory condition not satisfied",SATISFIED:"Documented conditions satisfied",UNKNOWN:"Eligibility requires confirmation"})[a?.eligibility?.status]||"No documented eligibility available";}
