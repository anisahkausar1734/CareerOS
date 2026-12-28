import {journeyTextError} from "./journeyInputs.js";
export const REQUIREMENTS_LIMIT=5000;
export const internshipAnalysisEndpoint="/api/internship-analysis/me";
const list=x=>Array.isArray(x)?x:[];
const norm=s=>s.normalize("NFKC").trim().replace(/\s+/gu," ").toLowerCase();
const valid=s=>typeof s==="string"&&s.length>=2&&s.length<=80&&!/[()/|]/.test(s)&&/\p{L}/u.test(s);
function contains(text,term){const escaped=term.replace(/[.*+?^${}()|[\]\\]/g,"\\$&");return new RegExp("(?<![\\p{L}\\p{N}_+#])"+escaped+"(?![\\p{L}\\p{N}_+#])","u").test(text);}
export function compareRequirements(result,text){
 if(!result||journeyTextError(text,{label:"Requirements",max:REQUIREMENTS_LIMIT,required:true,multiline:true}))return null;
 const terms=new Map();
 function add(labels,field,status){
  for(const label of list(labels)){
    if(!valid(label))continue;const key=norm(label);if(key.length<2)continue;
    const row=terms.get(key)||{label,declared:null,observed:null,declaredSeen:false,observedSeen:false};
    const seen=field+"Seen";
    if(row[seen]&&row[field]!==status)row[field]=null;else if(!row[seen]){row[field]=status;row[seen]=true;}
    terms.set(key,row);
  }
 }
 add(result.currentSkills,"declared",true);add(result.declaredMatched,"declared",true);add(result.declaredMissing,"declared",false);
 const r=result.resumeReview;
 if(r?.status==="READY"){
  add(r.roleMentions,"observed",true);add(r.profileMentions,"observed",true);add(r.roleNotFound,"observed",false);add(r.profileNotFound,"observed",false);
 }
 const input=norm(text);
 return [...terms].filter(([term])=>contains(input,term)).map(([,row])=>({label:row.label,declared:row.declared,observed:row.observed}));
}
export function evidencePercent(n){return typeof n==="number"&&Number.isFinite(n)&&n>=0&&n<=100?n+"%":"Not assessed";}
