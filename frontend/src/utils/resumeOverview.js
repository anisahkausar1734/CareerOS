import {portfolioFileName} from "./resumePortfolio.js";
import {resumeChecklistScore,overallResumeChecklist} from "./resumeChecklistScore.js";
import {currentResumePdf,normalizeReviewRole,GENERAL_CONTEXT} from "./resumeCenterReview.js";

export const RESUME_OVERVIEW_PATH="/resume-center";
export function resumeDashboardScreen(search){
 const params=search instanceof URLSearchParams?search:new URLSearchParams(search||"");
 if(params.getAll("view").includes("temporary-result"))return "temporary-result";
 if(params.getAll("view").includes("temporary"))return "temporary";
 if(params.get("view")==="builder")return "builder";
 if(params.get("view")==="portfolio-record")return "portfolio-record";
 if(params.get("view")==="result")return "result";
 if(params.get("tab")==="ats")return "ats";
 if(params.get("view")==="details")return params.get("focus")==="upload"?"upload":"details";
 return "overview";
}
export function resumeDashboardQuery(screen){
 if(screen==="ats")return {tab:"ats"};
 if(screen==="temporary"||screen==="temporary-result"||screen==="result"||screen==="portfolio-record"||screen==="builder")return {view:screen};
 if(screen==="upload")return {view:"details",focus:"upload"};
 if(screen==="details")return {view:"details"};
 return {};
}
export function resumeOverviewModel({data,view,profile=null,profileStatus="loading",loading=false,rolePending=false,hosted=false}={}){
 const hasPdf=!loading&&currentResumePdf(data),ready=hasPdf&&data?.status==="READY"&&view?.ready===true;
 const empty=!loading&&data?.status==="RESUME_REQUIRED"&&!hasPdf;
 const scan=hasPdf&&data?.status==="TEXT_UNAVAILABLE";
 const document=loading?{value:"Checking…",caption:"Saved document status pending",tone:"neutral"}:hasPdf?{value:"1 saved PDF",caption:scan?"Current PDF has unreadable text":"Your current private document",tone:scan?"attention":"positive"}:empty?{value:"No saved PDF",caption:hosted?"PDF upload closed in this pilot":"Add a PDF when ready",tone:"neutral"}:{value:"Unavailable",caption:"Current document status not confirmed",tone:"attention"};
 const pages=view?.metrics?.pageCount,usable=view?.metrics?.pagesWithUsableText;
 const measured=Number.isInteger(pages)&&pages>0&&Number.isInteger(usable)&&usable>=0&&usable<=pages;
 const partial=ready&&(view?.partial===true||(measured&&usable<pages));
 const extraction=loading?{value:"Checking…",caption:"Text evidence pending",tone:"neutral"}:scan?{value:"Text unavailable",caption:"OCR is not enabled",tone:"attention"}:ready?{value:partial?"Partial text":"Readable text",caption:partial?"Some text was unreadable. See review details.":"Text evidence available; employer ATS not tested",tone:partial?"attention":"positive"}:{value:"Not assessed",caption:"Employer ATS compatibility not tested",tone:"neutral"};
 const role=loading?{value:"Checking…",caption:"Review context pending",tone:"neutral"}:rolePending?{value:"Context changed",caption:"Review your updated context",tone:"attention"}:ready&&view.roleKnown?{value:view.roleFound.length+(view.roleFound.length===1?" term detected":" terms detected"),caption:partial?"Reviewed labels in extracted pages":(data.targetRole||"Reviewed role"),tone:"neutral"}:{value:"Not assessed",caption:ready?"No supported role rubric selected":"Review a readable PDF first",tone:"neutral"};
 const next=loading?{value:"Checking…",caption:"Feedback pending",screen:"details"}:rolePending?{value:"Review updated context",caption:"Refresh document feedback",screen:"details"}:ready?{value:"Review feedback",caption:view.priorities?.[0]?.label||"Inspect actual evidence",screen:"result"}:scan?{value:"Use text-based PDF",caption:hosted?"Review upload limits":"Replace only when ready",screen:hosted?"details":"upload"}:empty?{value:hosted?"Create a draft":"Upload a PDF",caption:hosted?"Use the editable text draft":"Choose a readable PDF",screen:hosted?"builder":"upload"}:{value:"Retry review",caption:"Current state is unavailable",screen:"details"};
 const actualReview=ready&&!rolePending,selectedRole=actualReview?data.targetRole||"":null;
 const observed=actualReview?view.checks.filter(x=>x.status==="OBSERVED").length:null;
 const date=hasPdf&&typeof data?.uploadedAt==="string"?new Date(data.uploadedAt):null;
 const uploadedLabel=date&&!Number.isNaN(date.valueOf())?date.toLocaleDateString(undefined,{day:"numeric",month:"short",year:"numeric"}):null;
 return {document,extraction,role,next,hasPdf,ready,empty,scan,partial,actualReview,selectedRole,observed,uploadedLabel,
  strengths:actualReview?view.strengths.slice(0,2):[],priorities:actualReview?view.priorities.slice(0,3):[],
  profile:profileStatus==="ready"?profile:null,profileStatus,
  scope:actualReview?(partial?"Some pages were not readable. Unmatched terms remain unassessed.":"Text evidence only; layout and employer ATS compatibility are not assessed."):"No current readable review is available."};
}

export function resumeResultAvailable(data){return !!data&&["READY","TEXT_UNAVAILABLE"].includes(data.status)&&currentResumePdf(data);}
export function resumeTemporaryScreen(screen){return screen==="temporary"||screen==="temporary-result";}
export function resumeResultScreen(screen){return screen==="result"||screen==="temporary-result";}

/** One confirmed, account-owned current PDF; never fabricate versions or persist a contextual score. */
export function resumePortfolioRecord({data,view,loading=false,rolePending=false,reviewedInSession=false,requiredProvided=false}={}){
 if(loading||!currentResumePdf(data))return null;
 const actual=data?.status==="READY"&&view?.ready===true&&!rolePending;
 const contextual=actual&&reviewedInSession?resumeChecklistScore(view,{requiredProvided}):null;
 const score=contextual?overallResumeChecklist(view,contextual):null;
 const date=typeof data?.uploadedAt==="string"?new Date(data.uploadedAt):null;
 return {fileName:portfolioFileName(data?.fileName),uploadedLabel:date&&!Number.isNaN(date.valueOf())?date.toLocaleDateString(undefined,{day:"numeric",month:"short",year:"numeric"}):null,
  status:rolePending?"Review context changed":actual?"Feedback available":data?.status==="TEXT_UNAVAILABLE"?"Text unreadable":"Saved PDF · Review unavailable",
  score:score?.available?score.score:null,scoreScope:score?.available?(data?.targetRole||"General review")+" · "+contextual.scope:null,
  scoreReason:rolePending?"Review the updated context first.":!actual?"Review readable PDF text first.":!reviewedInSession?"Open or run a review to see the current checklist.":score?.reason||"Not enough assessed evidence.",
  screen:actual?"result":"details",action:actual?"Open feedback":"Open review"};
}

/** Only supported role/category labels pass from an explicitly chosen builder
 * handoff. Company, descriptions, listing text and reference stay behind. */
export function builderReviewContext(selection){
 const purposes={GENERAL:GENERAL_CONTEXT,INDUSTRY_INTERNSHIP:"Industry internship",RESEARCH_INTERNSHIP:"Research internship / fellowship",PART_TIME:"Part-time role",GRADUATE_JOB:"Campus placement / graduate job",CAMPUS_PLACEMENT:"Campus placement / graduate job",HIGHER_STUDIES:"Higher studies"};
 return {role:normalizeReviewRole(selection?.targetRole)??"",application:Object.hasOwn(purposes,selection?.purpose)?purposes[selection.purpose]:GENERAL_CONTEXT};
}
