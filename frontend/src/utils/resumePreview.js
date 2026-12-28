import {safeCatalogEvidence} from "./resumeAnalyzer.js";
import {normalizeReviewRole} from "./resumeCenterReview.js";
export const PREVIEW_STAGES=Object.freeze(["Unknown","1st Year","2nd Year","3rd Year","4th Year"]);
export const PREVIEW_ENDPOINT="/api/resume-analysis/preview";
export const normalizePreviewStage=stage=>PREVIEW_STAGES.includes(stage)?stage:"Unknown";
const CUES=new Set(["LIKELY_MATCH","NO_MATCH","UNCERTAIN","NOT_REQUESTED"]);
export const previewNameCue=value=>CUES.has(value)?value:"UNCERTAIN";
export const nameCueMessage=cue=>({
 LIKELY_MATCH:"The extracted text may contain a name matching your profile. This is a clue, not verified identity or authorship.",
 NO_MATCH:"The extracted text did not show a likely name match. Initials, nicknames, different name formats or extraction can explain this. You can still confirm that it is yours.",
 UNCERTAIN:"A reliable name comparison could not be made. The PDF may be scanned, use a different name format, or your profile name may be incomplete.",
 NOT_REQUESTED:"No name check was requested."
})[previewNameCue(cue)];

/** No identity, company, JD, or profile fields go into this request. */
export function previewForm(file,{role="",stage="Unknown",checkProfileName=false}={}){
 const form=new FormData(),nameCheck=checkProfileName===true;
 form.append("file",file,"resume.pdf");
 form.append("targetRole",nameCheck?"":normalizeReviewRole(role)??"");
 form.append("academicStage",nameCheck?"Unknown":normalizePreviewStage(stage));
 form.append("checkProfileName",nameCheck?"true":"false");
 return form;
}
/** Keep temporary feedback explicitly scoped to manually selected role and stage.
 * Ignore even accidentally returned account profile fields or old upload metadata. */
export function temporaryReview(payload,{role="",stage="Unknown"}={}){
 const review=payload?.review;
 const target=normalizeReviewRole(role)??"";
 if(!review||!["READY","TEXT_UNAVAILABLE"].includes(review.status))return null;
 if((review.targetRole??"")!==target)return null;
 const safe={status:review.status,targetRole:target,academicStage:normalizePreviewStage(stage),uploadedAt:null,
  documentEvidence:review.documentEvidence,checklist:review.checklist,catalogEvidence:safeCatalogEvidence(review.catalogEvidence),
  roleCoverage:target?review.roleCoverage:null,roleMentions:target?review.roleMentions:[],roleNotFound:target?review.roleNotFound:[],
  profileCoverage:null,profileMentions:[],profileNotFound:[]};
 return safe;
}
export function previewError(error){
 const status=error?.response?.status;
 return status===403?"Temporary PDF review is unavailable in this mode.":status===400?"Choose a readable, unencrypted PDF up to 2 MB and 10 pages.":status===429||status===503?"Temporary review is busy. Wait a moment, then try again.":status===401?"Sign in again before reviewing a PDF.":"The temporary review could not be completed. Try again.";
}
