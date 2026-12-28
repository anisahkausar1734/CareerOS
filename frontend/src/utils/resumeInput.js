import {GENERAL_CONTEXT} from "./resumeCenterReview.js";
import {EMPTY_ELIGIBILITY} from "./resumeAnalyzer.js";
export const REVIEW_PURPOSES=[
 {value:"general",label:"General feedback",hint:"Review the document without a target role."},
 {value:"explore",label:"Explore career directions",hint:"See reviewed role pathways suggested by actual evidence."},
 {value:"role",label:"Review for a role",hint:"Compare against a supported role rubric."},
 {value:"opportunity",label:"Specific opportunity",hint:"Use optional company and actual listing requirements."}
];
export const PURPOSES=new Set(REVIEW_PURPOSES.map(x=>x.value));
export const isTargeted=purpose=>purpose==="role"||purpose==="opportunity";
export const isOpportunity=purpose=>purpose==="opportunity";
export const emptyOpportunity=()=>({company:"",companyDescription:"",jd:"",required:"",preferred:"",responsibilities:"",eligibility:{...EMPTY_ELIGIBILITY}});
export function purposeFromContext(role,application){
 return application&&application!==GENERAL_CONTEXT?"opportunity":role?"role":"general";
}
export function sourceKind(choice,{hasResume=false,upload=false}={}){
 return ["current","new","archive"].includes(choice)?choice:upload||!hasResume?"new":"current";
}
export function inputSummary({source,personal,kind="other",candidate,purpose,role,application,listing,eligibility,project,description}={}){
 return [
  {label:"Document",value:source||"Choose a PDF"},
  {label:"Applicant",value:personal?"My Resume · saved profile context":kind==="sample"?"Sample/reference · temporary":kind==="independent"?"Independent review · temporary":"Another applicant · temporary"},
  {label:"Candidate background",value:candidate||"Not specified"},
  {label:"Purpose",value:REVIEW_PURPOSES.find(x=>x.value===purpose)?.label||"General feedback"},
  {label:"Role & opportunity",value:[isTargeted(purpose)&&role?role:"No selected role",application||GENERAL_CONTEXT].join(" · ")},
  {label:"Specific requirements",value:isOpportunity(purpose)&&listing?"User-entered listing comparison": "Not provided"},
  {label:"Eligibility",value:isOpportunity(purpose)&&eligibility?"Entered values · confirmed criteria required":"Not assessed without criteria"},
  {label:"Other context",value:[description?"Applicant description":null,personal&&project?"Explicit project selection":null].filter(Boolean).join(" · ")||"None added"}
 ];
}
