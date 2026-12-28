import {portfolioFileName,isPortfolioId,portfolioScoreSnapshot} from "./resumePortfolio.js";
import {resumeResultAvailable} from "./resumeOverview.js";
import {resumeChecklistScore,overallResumeChecklist} from "./resumeChecklistScore.js";
import {GENERAL_CONTEXT} from "./resumeCenterReview.js";
/** A raw server timestamp, not a localized display label, binds a session review. */
export function reviewRevision(value){return typeof value==="string"&&value.length<=50&&/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?(?:Z|[+-]\d{2}:\d{2})?$/.test(value)&&Number.isFinite(Date.parse(value))?value:null;}
export function primaryReviewRow(data){return resumeResultAvailable(data)?{recordId:"primary",primary:true,label:"Current Resume PDF",fileName:portfolioFileName(data.fileName),uploadedAt:reviewRevision(data.uploadedAt),textAvailable:data.status==="READY"}:null;}
export function reviewKey(row){return row?.primary===true&&row.recordId==="primary"?"primary":isPortfolioId(row?.recordId)?row.recordId:null;}
export function sameReviewRecord(a,b){const key=reviewKey(a),rev=reviewRevision(a?.uploadedAt);return !!key&&key===reviewKey(b)&&!!rev&&rev===reviewRevision(b?.uploadedAt)&&(!a.fileName||!b.fileName||a.fileName===b.fileName);}
export function matchesReviewData(row,data){return resumeResultAvailable(data)&&sameReviewRecord(row,{...row,uploadedAt:data.uploadedAt,fileName:portfolioFileName(data.fileName)});}
export function primaryMetadataRow(raw,account){return raw?.email===account?.email&&raw?.resumeUrl==="/api/resumes/file"?{recordId:"primary",primary:true,uploadedAt:reviewRevision(raw.uploadedAt),fileName:portfolioFileName(raw.resumeFileName)}:null;}
export function sessionReviewFor(reviews,row){const key=reviewKey(row),snapshot=key?reviews?.[key]:null;return snapshot&&sameReviewRecord(snapshot.row,row)&&matchesReviewData(row,snapshot.data)?snapshot:null;}
export const freshReviewContext=()=>({application:GENERAL_CONTEXT,purpose:"general",opportunity:GENERAL_CONTEXT,role:""});
/** All captured values are already scoped/validated browser review inputs.
 * No PDF bytes, raw PDF, file handle, or server/browser persistence. */
export function makeSessionReview({row,data,context,profile,profileStatus,projects,projectStatus,projectChoices,confirmed,view}){
 if(!matchesReviewData(row,data))return null;
 const contextual=resumeChecklistScore(view),score=portfolioScoreSnapshot(overallResumeChecklist(view,contextual),(data.targetRole||"General review")+" · "+contextual.scope);
 return {row,data,context:{...context},profile,profileStatus,projects,projectStatus,projectChoices:[...(projectChoices||[])],confirmed:[...(confirmed||[])],score};
}
