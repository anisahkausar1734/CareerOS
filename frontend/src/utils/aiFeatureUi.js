import {AI_VERSION_FEATURES,AI_GENERIC_FEATURES,validAiReferenceVersion} from "./centralAiUi.js";
export const AI_FEATURE_LABELS=Object.freeze({COPILOT:"Career Copilot",SKILL_GAP:"Skill Gap Analysis",ROADMAP:"Career Roadmap",HOME:"CareerOS Dashboard",INTERVIEW:"Interview Prep",TRACKER:"Application Tracker",RESUME_CENTER:"Resume Center",RESUME_REFINEMENT:"Resume Refinement",RESUME_CREATE:"Create Resume",PROJECT_INTELLIGENCE:"Project Intelligence",JOBS:"Job Recommendations",INTERNSHIPS:"Internship Recommendations",OPPORTUNITY_ANALYZE:"Analyze an Opportunity",PROGRESS:"Career Progress",EXPLORER:"Career Explorer"});
export const aiFeatureLabel=value=>AI_FEATURE_LABELS[value]||AI_FEATURE_LABELS.COPILOT;
export const aiFeatureSelector=value=>Object.hasOwn(AI_FEATURE_LABELS,value)?value:null;
export function aiFeaturePath(feature){const value=aiFeatureSelector(feature);return value?"/copilot?tab=guidance&aiFeature="+value:null;}
const uuid=/^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/;
const allowedId=id=>typeof id==="string"&&/^[A-Za-z0-9._-]{1,160}$/.test(id)&&![".",".."].includes(id);
const plainLabel=value=>typeof value==="string"?value.trim().slice(0,150):"";
export const aiReferenceKey=row=>row?JSON.stringify([row.id,row.version??row.revision]):"";
export const aiRecordFeature=value=>["TRACKER","INTERVIEW",...AI_VERSION_FEATURES].includes(value);
export const aiContextFeature=value=>value!=="COPILOT"&&!AI_GENERIC_FEATURES.includes(value);
export function aiOwnedReferences(feature,rows){
 if(["RESUME_CENTER","RESUME_REFINEMENT"].includes(feature)){
  const out=[],primary=rows?.primary,portfolio=rows?.portfolio;
  if(validAiReferenceVersion(primary?.uploadedAt))out.push({id:"PRIMARY",version:primary.uploadedAt,label:plainLabel(primary.resumeFileName)||"Primary Resume"});
  const seen=new Set();
  for(const row of Array.isArray(portfolio)?portfolio:[])if((row?.kind==null||row.kind==="PDF")&&uuid.test(row?.recordId||"")&&!seen.has(row.recordId)&&validAiReferenceVersion(row.uploadedAt)){seen.add(row.recordId);out.push({id:row.recordId,version:row.uploadedAt,label:plainLabel(row.fileName)||plainLabel(row.label)||"Portfolio Resume"});}
  return out;
 }
 if(feature==="PROJECT_INTELLIGENCE"){
  const seen=new Set(),out=[];
  for(const row of Array.isArray(rows)?rows:[])if(allowedId(row?.id)&&!seen.has(row.id)&&validAiReferenceVersion(row.updatedAt)){seen.add(row.id);out.push({id:row.id,version:row.updatedAt,label:plainLabel(row.projectName||row.name)||"Saved project"});}
  return out;
 }
 if(!["TRACKER","INTERVIEW"].includes(feature)||!Array.isArray(rows))return [];
 const seen=new Set(),out=[];
 for(const row of rows){
  if(!allowedId(row?.id)||seen.has(row.id)||feature==="INTERVIEW"&&!uuid.test(row.id))continue;
  const revision=Number.isSafeInteger(row.revision)&&row.revision>=0?row.revision:feature==="TRACKER"&&row.revision==null?0:null;
  if(revision===null||feature==="INTERVIEW"&&revision<1)continue;
  const label=feature==="TRACKER"?[plainLabel(row.role),plainLabel(row.company)].filter(Boolean).join(" · "):[plainLabel(row.context?.role)||"General practice",row.mode==="SIMULATION"?"Simulation":"Guided practice",row.status==="COMPLETED"?"Completed":"In progress"].join(" · ");
  if(!label)continue;
  seen.add(row.id);out.push({id:row.id,revision,label});
 }
 return out;
}
export function exactAiReference(refs,id,revision,version=null){return Array.isArray(refs)?refs.find(r=>r.id===id&&(r.version!==undefined?r.version===version&&revision==null:r.revision===revision&&version==null))||null:null;}
export function eligiblePriorAnswer(result){return Boolean(result&&["SUCCEEDED","FAILED","UNKNOWN"].includes(result.status)&&typeof result.id==="string"&&Number.isSafeInteger(result.revision)&&result.revision>=1&&typeof result.generatedAt==="string"&&typeof result.answer?.answer==="string"&&result.answer.answer.trim());}
export function exactAiPrior(rows,id,revision){return Array.isArray(rows)?rows.find(r=>r.id===id&&r.revision===revision&&eligiblePriorAnswer(r))||null:null;}
