import {journeyTextError} from "./journeyInputs.js";
import {displayPercent} from "./resumePresentation.js";
const list=x=>Array.isArray(x)?x:[];
const sectionNames=new Set(["Education heading","Skills heading","Project or experience heading"]);
export const JD_LIMIT=5000;
export function atsPresentation(data){
 const ready=data?.status==="READY";
 if(!ready)return {ready:false,document:null,role:null,declared:null,sections:null,found:0,total:0,roleFound:[],roleMissing:[],declaredFound:[],declaredMissing:[],checks:[],strengths:[],improvements:[],next:null};
 const checks=list(data.checklist),sections=checks.filter(c=>sectionNames.has(c.title));
 return {ready,document:displayPercent(data.reviewScore),role:displayPercent(data.roleCoverage),declared:displayPercent(data.profileCoverage),sections:sections.length===3?{found:sections.filter(c=>c.found===true).length,total:3}:null,found:checks.filter(c=>c.found===true).length,total:checks.length,roleFound:list(data.roleMentions),roleMissing:list(data.roleNotFound),declaredFound:list(data.profileMentions),declaredMissing:list(data.profileNotFound),checks,strengths:list(data.strengths),improvements:list(data.gaps),next:data.nextMilestone||"Review the document evidence and verify the accuracy of your project descriptions."};
}
function normalize(text){return text.normalize("NFKC").trim().replace(/\s+/gu," ").toLocaleLowerCase("en-US");}
function validTerm(label){
 // Group labels frequently describe alternatives; a hit for one option is not proof of the others.
 return typeof label==="string"&&label.length<=80&&label.length>=2&&!/[()/|]/.test(label)&&/\p{L}/u.test(label);
}
function containsLiteral(text,term){
 const escaped=term.replace(/[.*+?^${}()|[\]\\]/g,"\\$&");
 return new RegExp("(?<![\\p{L}\\p{N}_+#])"+escaped+"(?![\\p{L}\\p{N}_+#])","u").test(text);
}
export function compareKnownTerms(data,jobDescription){
 if(data?.status!=="READY"||journeyTextError(jobDescription,{label:"Job description",max:JD_LIMIT,required:true,multiline:true}))return null;
 const terms=new Map();
 for(const [labels,detected] of [[data.roleMentions,true],[data.profileMentions,true],[data.roleNotFound,false],[data.profileNotFound,false]]){
   for(const raw of list(labels)){
     if(!validTerm(raw))continue;const key=normalize(raw);if(key.length<2)continue;
     const old=terms.get(key);
     if(old&&old.detected!==detected){old.detected=null;continue;}
     if(!old)terms.set(key,{label:raw,detected});
   }
 }
 const text=normalize(jobDescription),found=[],missing=[],ambiguous=[];
 for(const [key,item] of terms){if(!containsLiteral(text,key))continue;
   (item.detected===true?found:item.detected===false?missing:ambiguous).push(item.label);
 }
 return {found,missing,ambiguous,knownMentioned:found.length+missing.length+ambiguous.length};
}
export function formatEvidencePercent(value){return displayPercent(value)==null?"Not assessed":value+"%";}
export const resumeReviewEndpoint="/api/resume-analysis/me";

// ATS preparation lives in Resume Center; old /ats remains a protected redirect.
export const RESUME_ATS_PATH="/resume-center?tab=ats";
