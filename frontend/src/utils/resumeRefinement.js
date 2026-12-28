import {journeyTextError} from "./journeyInputs.js";
import {compareKnownTerms,JD_LIMIT} from "./atsReview.js";

export const DRAFT_LIMIT=12000;
export const CONTEXT_LIMIT=150;
export const NOTES_LIMIT=1000;
export const VERSION_LIMIT=6;
export {JD_LIMIT};
export const BULLET_TEMPLATES=[
 {label:"Project contribution",text:"Implemented [feature you built] using [technology you actually used]; tested [specific scenario]."},
 {label:"Problem and outcome",text:"Resolved [specific problem] by [your implementation]; observed [truthful result]."},
 {label:"Team contribution",text:"Contributed [your own work] to [project or team]; verified [what you actually checked]."}
];
const UNRESOLVED=[...BULLET_TEMPLATES.flatMap(t=>t.text.match(/\[[^\]]+\]/g)||[]),"[Describe what you personally implemented]","[Add an actual tested result or outcome if you have evidence]"];
export const within=(value,max)=>!journeyTextError(value,{max,multiline:true});
export const hasDraft=value=>within(value,DRAFT_LIMIT)&&!!value.trim();
export function remainingPlaceholders(value){
 if(!within(value,DRAFT_LIMIT))return [];
 return [...new Set(UNRESOLVED.filter(p=>value.includes(p)))];
}
export function insertTemplate(draft,index){
 if(!within(draft,DRAFT_LIMIT)||!Number.isInteger(index)||!BULLET_TEMPLATES[index])return null;
 const result=(draft?draft.trimEnd()+"\n":"")+"• "+BULLET_TEMPLATES[index].text;
 return within(result,DRAFT_LIMIT)?result:null;
}
const normalize=text=>text.normalize("NFKC").trim().replace(/\s+/gu," ").toLocaleLowerCase("en-US");
function literal(text,label){
 const escaped=normalize(label).replace(/[.*+?^${}()|[\]\\]/g,"\\$&");
 return new RegExp("(?<![\\p{L}\\p{N}_+#])"+escaped+"(?![\\p{L}\\p{N}_+#])","u").test(normalize(text));
}
export function refinementComparison(review,jd,draft){
 if(!within(draft,DRAFT_LIMIT)||!within(jd,JD_LIMIT))return null;
 const original=compareKnownTerms(review,jd);
 if(!original)return null;
 const known=[...original.found,...original.missing];
 return {...original,draftFound:known.filter(t=>literal(draft,t)),draftMissing:known.filter(t=>!literal(draft,t))};
}
export function textChanges(before,after){
 if(!within(before,DRAFT_LIMIT)||!within(after,DRAFT_LIMIT))return null;
 const lines=value=>value.split(/\r?\n/u).map(x=>x.trim()).filter(Boolean);
 const a=lines(before),b=lines(after),count=list=>{const tally=new Map();for(const x of list)tally.set(x,(tally.get(x)||0)+1);return tally};
 const ac=count(a),bc=count(b);
 const removed=[...ac].reduce((sum,[line,n])=>sum+Math.max(0,n-(bc.get(line)||0)),0);
 const added=[...bc].reduce((sum,[line,n])=>sum+Math.max(0,n-(ac.get(line)||0)),0);
 return {added,removed,beforeLines:a.length,afterLines:b.length,changed:before!==after};
}
export function saveVersion(versions,draft,context,id){
 if(!Array.isArray(versions)||!hasDraft(draft)||!Number.isInteger(id)||!within(context,CONTEXT_LIMIT))return null;
 if(versions.some(v=>v.id===id))return null;
 return [...versions,{id,text:draft,label:context.trim()||"Draft"}].slice(-VERSION_LIMIT);
}
export function draftDownload(draft){
 // Do not include pasted JD, profile metadata, review evidence or hidden content.
 if(!hasDraft(draft)||remainingPlaceholders(draft).length)return null;
 return {filename:"careeros-refined-resume.txt",type:"text/plain;charset=utf-8",text:draft};
}
