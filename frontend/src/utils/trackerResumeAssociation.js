// Scope checks for server-owned Resume metadata, not a client authentication boundary.
export const trackerRecordRevision=row=>Number.isSafeInteger(row?.revision)&&row.revision>=0?row.revision:0;
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const token=/^[a-f0-9]{64}$/;
const isReference=r=>Boolean(r&&["PRIMARY","PORTFOLIO"].includes(r.sourceType)&&(r.sourceType==="PRIMARY"?r.recordId==null:typeof r.recordId==="string"&&uuid.test(r.recordId))&&typeof r.fileName==="string"&&r.fileName.length>0&&r.fileName.length<=160&&!/[/\\\p{Cc}\p{Cf}]/u.test(r.fileName));
const isChoice=c=>isReference(c)&&typeof c.versionToken==="string"&&token.test(c.versionToken);
export function validateResumeAssociationView(data,row){
 if(!data||!Array.isArray(data.choices)||data.choices.length>4||!data.choices.every(isChoice)||new Set(data.choices.map(c=>c.versionToken)).size!==data.choices.length||(data.selected!=null&&!isReference(data.selected))||(data.submitted!=null&&!isReference(data.submitted))||typeof data.selectedAvailable!=="boolean"||typeof data.submittedAvailable!=="boolean"||(!data.selected&&data.selectedAvailable)||(!data.submitted&&data.submittedAvailable))return "invalid";
 if(data.revision!==trackerRecordRevision(row))return "stale";
 return "ready";
}
export function resumeAssociationAction(row,view,action,choice=null){
 if(row?.archived||validateResumeAssociationView(view,row)!=="ready")return null;
 const base={expectedRevision:trackerRecordRevision(row),action};
 if(action==="SELECT"){
  if(!isChoice(choice)||!view.choices.some(c=>c.versionToken===choice.versionToken&&c.sourceType===choice.sourceType&&(c.recordId??null)===(choice.recordId??null)))return null;
  return {...base,sourceType:choice.sourceType,recordId:choice.recordId??null,versionToken:choice.versionToken};
 }
 if(action==="CLEAR_SELECTION")return view.selected?base:null;
 if(action==="CLEAR_SUBMITTED")return view.submitted?base:null;
 if(action==="CONFIRM_SUBMITTED")return view.selected&&view.selectedAvailable&&!view.submitted?base:null;
 if(action==="REPLACE_SUBMITTED")return view.selected&&view.selectedAvailable&&view.submitted?base:null;
 return null;
}
export function resumeDownloadParams(row,view,slot){
 if(validateResumeAssociationView(view,row)!=="ready"||!["SELECTED","SUBMITTED"].includes(slot))return null;
 const available=slot==="SELECTED"?view.selected&&view.selectedAvailable:view.submitted&&view.submittedAvailable;
 return available?{slot,expectedRevision:trackerRecordRevision(row)}:null;
}
