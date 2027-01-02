import {journeyTextError} from "./journeyInputs.js";
import {classifyOpportunity} from "./refinementOpportunity.js";
import {SKILL_CATALOG} from "./skillSuggestions.js";
import {REFINEMENT_ROLE_TITLES} from "./refinementRoleSuggestions.js";
import {REFINEMENT_ORGANIZATION_NAMES} from "./refinementOrganizationSuggestions.js";
import {resolveOpportunityCity,suggestOpportunityCities} from "./opportunitySearchInputs.js";

// Local suggestions, not an authoritative directory; users may keep genuine custom labels.
export const MANUAL_LOCATIONS=Object.freeze(["India","Visakhapatnam","Hyderabad","Bengaluru","Chennai","Pune","Mumbai","Delhi","New Delhi","Noida","Gurugram","Kolkata","Ahmedabad","Kochi","Vijayawada","Bhubaneswar","Coimbatore","Indore","Jaipur","Lucknow","Chandigarh","Thiruvananthapuram"]);
const locations={cities:MANUAL_LOCATIONS};
export const manualLocationSuggestions=(q,choices)=>suggestOpportunityCities(q,{cities:choices});
export const manualLocationChoices=MANUAL_LOCATIONS;
const key=v=>typeof v==="string"?v.normalize("NFKC").trim().replace(/\s+/gu," ").toLocaleLowerCase("en"):"";
export const MANUAL_TITLE_CHOICES=Object.freeze([...new Set(REFINEMENT_ROLE_TITLES)]);
export const MANUAL_ORGANIZATION_CHOICES=REFINEMENT_ORGANIZATION_NAMES;
export function manualLabelSuggestions(q,choices){
 const needle=key(q);
 return [...new Set(choices)].filter(x=>!needle||key(x).startsWith(needle)||(needle.length>=2&&key(x).split(/[\s/()&.-]+/).some(w=>w.startsWith(needle)))||(needle.length>=3&&key(x).includes(needle))).sort((a,b)=>a.localeCompare(b,"en",{sensitivity:"base"}));
}
const recognized=(value,choices)=>choices.some(x=>key(x)===key(value)||[...x.matchAll(/\(([^)]+)\)/g)].some(m=>key(m[1])===key(value)));
export const knownManualTitle=value=>recognized(value,MANUAL_TITLE_CHOICES)||recognized(key(value).replace(/\s+intern(?:ship)?$/,""),MANUAL_TITLE_CHOICES);
export const knownManualOrganization=value=>recognized(value,MANUAL_ORGANIZATION_CHOICES);
export const knownManualLocation=value=>!!resolveOpportunityCity(value,locations);
export const manualIdentityFields=Object.freeze(["title","role","company","location"]);
export function hasCustomOpportunityDetails(fields){
 const title=fields.title??fields.role;
 return !!(key(title)&&!knownManualTitle(title)||key(fields.company)&&!knownManualOrganization(fields.company)||key(fields.location)&&!knownManualLocation(fields.location));
}
export function updateOpportunityField(old,keyName,value){
 return {...old,[keyName]:value,...(manualIdentityFields.includes(keyName)&&old[keyName]!==value?{manualMetadataConfirmed:false}:{})};
}
export function manualLabelError(value,label,required=false){
 const issue=journeyTextError(value,{label,max:150,required,meaningful:true});
 if(issue)return issue;
 return /[\p{Cf}\p{Cs}]/u.test(value)?label+" contains unsupported invisible characters.":"";
}
export function manualMetadataError(fields){
 return hasCustomOpportunityDetails(fields)&&fields.manualMetadataConfirmed!==true?"Confirm the custom opportunity details against the real listing, or select known options.":"";
}

const skillKeys=new Set(SKILL_CATALOG.map(key));
const skillSignalKey=value=>key(value.replace(/[.,;:!?]+$/u,""));
const genericWords=new Set(["required","requirements","skills","qualifications","eligibility","preferred","mandatory","minimum","must","have","job","description","opportunity","details","please","enter","paste","test","none","unknown","na","n","a","the","and","or","of","to","for","in","is","are","be"]);
const words=s=>s.match(/[\p{L}\p{N}][\p{L}\p{M}\p{N}+#./'-]*/gu)||[];
const meaningfulWord=w=>{
 const clean=w.replace(/[+#./'-]+$/g,""),lower=key(clean);
 if(skillKeys.has(skillSignalKey(w))&&!genericWords.has(skillSignalKey(w)))return true;
 if(genericWords.has(lower)||/^\d+$/.test(clean)||/(.)\1{4,}/iu.test(clean))return false;
 // Recognize unfamiliar acronyms, ordinary words, and non-Latin text.
 // Do not try to prove that a language, company or qualification is real.
 if(/^[A-Z][A-Z0-9+#.-]{1,11}$/.test(clean))return true;
 if(/^[A-Za-z]+$/.test(clean))return clean.length>=2&&/[aeiouy]/i.test(clean)&&!/[bcdfghjklmnpqrstvwxz]{6}/i.test(clean);
 return /\p{L}/u.test(clean)&&clean.length>=2;
};
export function hasDocumentedRequirementSignal(text){
 if(typeof text!=="string"||!text.trim())return false;
 const lines=classifyOpportunity(text).lines.map(r=>r.source);
 if(!lines.length)return false;
 // One exact skill or uppercase acronym is a possible documented short criterion;
 // unsupported cues still receive no invented score in the assessment engine.
 if(lines.some(l=>skillKeys.has(skillSignalKey(l))||/^[A-Z][A-Z0-9+#.-]{1,11}$/.test(l)))return true;
 const tokens=lines.flatMap(words);
 if(tokens.some(w=>skillKeys.has(skillSignalKey(w))&&!genericWords.has(skillSignalKey(w))))return true;
 if(tokens.some(w=>w.length>=4&&Array.from(w).some(c=>c.codePointAt(0)>127)&&/\p{L}/u.test(w)&&!/^[\p{Script=Latin}\p{M}\p{N}+#./'-]+$/u.test(w)))return true;
 // Numeric criteria such as CGPA, graduation year or experience need context.
 if(/\b(?:cgpa|gpa|graduation|experience|backlogs?|batch|availability|duration)\b/i.test(text)&&/\d/.test(text))return true;
 return tokens.filter(meaningfulWord).length>=2;
}
export function requirementsQualityError(value,{required=false,label="Opportunity requirements"}={}){
 const issue=journeyTextError(value,{label,max:5000,multiline:true,required});
 if(issue)return issue;
 if(!value.trim())return "";
 if(/[\p{Cf}\p{Cs}]/u.test(value))return label+" contains unsupported invisible characters.";
 return hasDocumentedRequirementSignal(value)?"":"Enter the actual documented skills, eligibility, or responsibilities; placeholder or unclear text cannot be analyzed.";
}
