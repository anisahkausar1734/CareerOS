import {safeCatalogEvidence} from "./resumeAnalyzer.js";
import {explorationDirections} from "./careerExploration.js";
import {resumeContextModel,priorityWithContext,partialResumeText} from "./resumeContext.js";
import {journeyTextError,pdfSelectionError} from "./journeyInputs.js";

export const RESUME_ROLES=Object.freeze(explorationDirections().map(direction=>direction.title));
export const normalizeReviewRole=value=>value===""||RESUME_ROLES.includes(value)?value:null;
export function resumeReviewParams(value){
 const role=normalizeReviewRole(value);
 return role===null?{}:{targetRole:role};
}
export const GENERAL_CONTEXT="General review / Not sure";
export const RESUME_CONTEXTS=Object.freeze([GENERAL_CONTEXT,"Industry internship","Research internship / fellowship","Part-time role","Campus placement / graduate job","Higher studies"]);
export const normalizeResumeContext=value=>RESUME_CONTEXTS.includes(value)?value:GENERAL_CONTEXT;
const contextGuidanceMap={
 "Industry internship":{text:"Show practiced role-relevant skills through projects or coursework, your own implementation and actual test or demonstration results. Experience is optional. Keep an industry Resume focused on relevant evidence; check the advertised format and length.",order:["projects","skills","action_wording","result_wording","experience","graduation","education"]},
 "Research internship / fellowship":{text:"Show relevant coursework, a research question or experiment, the methods you actually used and observed results or limitations. Publications and posters are optional; never invent them. If an academic CV is requested, it may include additional relevant scholarly detail; follow the stated format.",order:["education","projects","result_wording","skills","action_wording","graduation","experience"]},
 "Part-time role":{text:"Show transferable skills and a specific task or project contribution. Confirm the actual hours and availability in the listing; they are not inferred from your resume.",order:["skills","projects","action_wording","result_wording","experience","education","graduation"]},
 "Campus placement / graduate job":{text:"Prioritize role-relevant technical contribution, accurate test or outcome evidence and your graduation/contact details. Confirm each actual role's requirements yourself.",order:["result_wording","action_wording","projects","skills","graduation","experience","education"]},
 "Higher studies":{text:"Prioritize accurate academic details, coursework and genuine research or project evidence, methods and outcomes. Check the program's actual eligibility and documents; no admission likelihood is inferred.",order:["education","graduation","projects","result_wording","skills","action_wording","experience"]}
};
export function applicationGuidance(value){return contextGuidanceMap[normalizeResumeContext(value)]?.text||"General review first. You can select a more specific application type later without changing your profile.";}
export const companyContextError=value=>journeyTextError(value,{label:"Company",max:150,meaningful:true});
export const COMPANY_DESCRIPTION_LIMIT=500;
export const companyDescriptionError=value=>journeyTextError(value,{label:"Company description",max:COMPANY_DESCRIPTION_LIMIT,multiline:true});
/** A confirmed server response is the only way to know current PDF presence. */
export function currentResumePdf(data){
 if(typeof data?.documentEvidence?.hasPdf==="boolean")return data.documentEvidence.hasPdf;
 return Boolean(data?.uploadedAt||data?.status==="READY"||data?.status==="TEXT_UNAVAILABLE");
}
/** Own upload never replaces a saved PDF. Unknown state fails closed. */
export function ownResumeUploadMode(data){
 if(currentResumePdf(data))return "additional";
 if(data?.status==="RESUME_REQUIRED"&&data?.documentEvidence?.hasPdf!==true)return "initial";
 return null;
}
export const UPLOAD_REVIEW_RETRY="Resume uploaded, but the review could not be refreshed. Try Retry review.";
export function resumeUploadNotice(review){
 if(currentResumePdf(review)&&review?.status==="READY")return "Resume uploaded. Your review has been refreshed.";
 if(currentResumePdf(review)&&review?.status==="TEXT_UNAVAILABLE")return "Resume uploaded, but we couldn't read its text. Upload a text-based PDF for feedback.";
 return UPLOAD_REVIEW_RETRY;
}
export function mayReanalyzeResume(data,{loading=false,documentUpdating=false,hosted=false}={}){
 return !loading&&!documentUpdating&&!hosted&&currentResumePdf(data);
}
/** Shared metadata validation for browser picker and drop; content header checked asynchronously before upload. */
export function singleResumePdf(files){
 const candidates=Array.from(files||[]);
 if(candidates.length!==1)return {file:null,error:candidates.length>1?"Choose just one PDF at a time.":"Choose one PDF file."};
 const error=pdfSelectionError(candidates[0]);
 return {file:error?null:candidates[0],error};
}

const strings=value=>Array.isArray(value)?value.filter(x=>typeof x==="string"&&x.trim()):[];
const metric=value=>Number.isInteger(value)&&value>=0?value:null;
const labels={usable_text:"Usable PDF text",email:"Email",phone:"Phone",link:"Portfolio or profile link",education:"Education",graduation:"Graduation detail",skills:"Skills",projects:"Projects",experience:"Experience",certifications:"Certifications",achievements:"Achievements",competitions:"Competitions and hackathons",activities:"Activities and leadership",coursework:"Relevant coursework",degree:"Degree or qualification",institution:"Institution",education_dates:"Education date cues",academic_results:"Academic result cues",research:"Research work",lab:"Laboratory work",thesis:"Thesis or dissertation",publications:"Publications",presentations:"Presentations",internships:"Internships",part_time_work:"Part-time work",volunteering:"Volunteering",leadership:"Leadership",languages:"Languages",portfolio:"Portfolio links",references:"References",action_wording:"Action wording",result_wording:"Possible result wording",repeated_lines:"Repeated extracted lines",layout:"Layout and readability",ats:"Employer ATS compatibility"};
const stages=[
 {label:"First year",text:"Show your education, a few practiced skills and a small personal or coursework project. Formal experience and certifications are optional.",order:["education","graduation","projects","skills","action_wording","email"]},
 {label:"Second year",text:"Show what you built in projects, technologies you actually used and your contribution. Add real test or demo outcomes when you have them.",order:["projects","action_wording","skills","result_wording","education","graduation","email"]},
 {label:"Third year",text:"Prepare internship evidence: project contribution, technically relevant skills and reproducible results. Include experience if you have it; it is not a prerequisite.",order:["projects","result_wording","action_wording","skills","experience","email","graduation","education"]},
 {label:"Final year",text:"Prioritize role-relevant evidence, individual contribution, specific and truthful results, and contact and graduation details. Use experience or projects, whichever genuinely demonstrates your work.",order:["result_wording","action_wording","projects","experience","email","graduation","skills","education"]}
];
export function resumeStage(value){
 const key=String(value||"").trim().toLowerCase().replace(/[\s_-]+/g," ");
 const stage=/^(?:1|1st|first)(?: year)?$/.test(key)?stages[0]:/^(?:2|2nd|second)(?: year)?$/.test(key)?stages[1]:/^(?:3|3rd|third)(?: year)?$/.test(key)?stages[2]:/^(?:4|4th|fourth|final)(?: year)?$/.test(key)?stages[3]:null;
 return stage||{label:"Academic year not recorded",text:"Start with education, practiced skills and one demonstrable contribution if you have one. No year-level expectation is assumed.",order:["education","skills","projects","action_wording","result_wording","email"]};
}
const STATUSES=new Set(["OBSERVED","NOT_DETECTED","NOT_ASSESSED"]);
const legacyIds={"Contact email":"email","Education heading":"education","Skills heading":"skills","Project or experience heading":"projects","Evidence/action wording":"action_wording"};
function documentChecks(data){
 const nested=data?.documentEvidence;
 if(nested&&Array.isArray(nested.checks)){
  const valid=new Map();
  for(const c of nested.checks)if(c&&Object.hasOwn(labels,c.id)&&STATUSES.has(c.status)&&typeof c.evidence==="string"&&typeof c.action==="string"&&!valid.has(c.id))valid.set(c.id,{id:c.id,label:labels[c.id],status:c.status,evidence:c.evidence,action:c.action});
  return Object.keys(labels).map(id=>valid.get(id)||{id,label:labels[id],status:"NOT_ASSESSED",evidence:"No valid observation for this check.",action:"Review the actual document manually."});
 }
 // Older backend supports only five literal checks. Do not infer unavailable new checks.
 const rows=new Map();
 for(const c of Array.isArray(data?.checklist)?data.checklist:[]){
  const id=legacyIds[c?.title];if(!id||typeof c.found!=="boolean")continue;
  // A combined legacy Project/Experience signal must not imply a project heading.
  if(id==="projects")continue;
  rows.set(id,{id,label:labels[id],status:c.found?"OBSERVED":"NOT_DETECTED",evidence:"Earlier literal text checklist: "+(c.found?"signal detected.":"signal not detected."),action:typeof c.guidance==="string"?c.guidance:"Inspect the original document."});
 }
 return Object.keys(labels).map(id=>rows.get(id)||{id,label:labels[id],status:"NOT_ASSESSED",evidence:"The earlier document review did not assess this criterion.",action:"Review the actual document manually."});
}
const manualChecks=[
 {id:"identity-manual",label:"Identity & education details",status:"NOT_ASSESSED",evidence:"The name, degree, institution and dates are not verified from text patterns.",action:"Confirm that your name, institution, degree and graduation details are accurate and current."},
 {id:"contribution-manual",label:"Individual contribution & skill evidence",status:"NOT_ASSESSED",evidence:"Heading, action and possible result patterns do not establish actual contributions or role-specific achievements.",action:"Check that each bullet identifies your own work, actual techniques and real outcomes."},
 {id:"clarity-manual",label:"Clarity, spelling & date consistency",status:"NOT_ASSESSED",evidence:"Text extraction does not establish readability, spelling quality or chronological consistency.",action:"Proofread the original PDF, check date ranges and read your bullets aloud for clarity."},
 {id:"eligibility-manual",label:"Actual eligibility & requirements",status:"NOT_ASSESSED",evidence:"No employer, academic eligibility, deadline or role requirement has been independently verified.",action:"Read the original opening and confirm the actual requirements and accepted document format."}
];
function actualPriority(check,context,role){
 const research=context==="Research internship / fellowship",higher=context==="Higher studies",academic=research||higher;
 const ai=role==="AI/ML Engineer";
 if(ai&&check.id==="projects")return {...check,action:"For an AI/ML project you actually worked on, identify the real dataset or task, method/model you used and why it suited the problem. Use a clear project description."};
 if(ai&&check.id==="action_wording")return {...check,action:"Explain the specific implementation you personally contributed, distinguishing team work from your own; for example, data preparation, training, integration or testing only if you did it."};
 if(ai&&check.id==="result_wording")return {...check,action:"Explain a measured evaluation result, baseline comparison, failure case or known limitation if you actually assessed one. Never invent metrics; describe an actual observed test or demonstration if numbers are unavailable."};
 if(check.id==="experience")return {...check,action:"If you have relevant work or internship experience, state your contribution and verified result. Otherwise use projects or coursework; do not invent experience."};
 if(check.id==="phone")return {...check,action:"Include a contact number only when appropriate and comfortable sharing it with an employer."};
 if(check.id==="education"&&academic)return {...check,action:"Make your degree, institution, graduation date and relevant coursework accurate and easy to identify. Include research methods or coursework only if completed."};
 if(check.id==="projects")return {...check,action:academic?"If you have coursework, a research project or an experiment, describe the research question, method you actually used and one observed result or limitation. Publications/posters are optional.":"If you have a project or coursework contribution, identify the problem, your own implementation and a real test/demo result. Add a clear Projects heading only if useful."};
 if(check.id==="result_wording")return {...check,action:academic?"Describe a result actually observed in an experiment or project and one limitation; include measured values only if actually recorded.":"Describe a concrete outcome you actually observed, such as a test case or demonstration. Add a metric only if you measured it; do not invent impact."};
 if(check.id==="skills"&&context!==GENERAL_CONTEXT)return {...check,action:academic?"List practiced research or technical methods, coursework-related skills and tools only when you can explain their use.":"List only practiced skills relevant to the target opening. Link a skill to your real project or experience where possible."};
 if(check.id==="action_wording"&&academic)return {...check,action:"Describe a task or experiment using a truthful action verb and the method you personally applied. Do not imply research experience you do not have."};
 return check;
}
export function resumeCenterReview(data,context=GENERAL_CONTEXT,applicantContext={}){
 const ready=data?.status==="READY",stage=resumeStage(data?.academicStage),evidence=data?.documentEvidence,contextModel=resumeContextModel({...applicantContext,data});
 const possible=Object.fromEntries(["pageCount","pagesWithUsableText","extractedCharacters","nonblankLines","actionLineCount","possibleResultLineCount","repeatedLineCount"].map(k=>[k,metric(evidence?.[k])]));
 if(!ready)return {ready:false,stage,checks:[],strengths:[],priorities:[],metrics:evidence?.hasPdf===true?possible:null,roleFound:[],roleMissing:[],profileFound:[],profileMissing:[],roleKnown:false,legacy:false,catalogEvidence:null,ambiguousTerms:[],partial:false,partialUndetected:[],contextModel};
 const checks=[...documentChecks(data),...manualChecks].map(check=>{
  if(["competitions","activities","coursework"].includes(check.id))return {...check,action:check.id==="competitions"?"If relevant, name the actual competition, your individual contribution and any result you can substantiate. Include awards only when earned.":check.id==="activities"?"If relevant, mention an actual responsibility or activity and what you personally contributed. Leadership is optional.":"If useful, include coursework you actually completed and a relevant assignment or skill. A coursework section is optional."};
  if(["degree","institution","education_dates","academic_results","research","lab","thesis","publications","presentations","internships","part_time_work","volunteering","leadership","languages","portfolio","references"].includes(check.id))return {...check,action:check.action+" Include this only when relevant and truthful; an optional section or cue is not a requirement."};
  if(check.id==="certifications")return {...check,action:"If relevant, name the actual course or credential and issuer; include a verifiable credential link or completion date only when you have it. Certifications are optional."};
  if(check.id==="repeated_lines"&&check.status==="OBSERVED"&&possible.repeatedLineCount>0)return {...check,action:"Check the original PDF for unintended repeated headers, bullets or project/award descriptions. Merge duplicates only if you actually find them."};
  if(check.id==="contribution-manual"&&data.targetRole==="AI/ML Engineer")return {...check,action:"For an AI/ML project you actually did, explain the dataset or task, method/model, your own implementation and measured evaluation or a real limitation. A team project title does not establish your contribution."};
  return check;
 }),byId=new Map(checks.map(x=>[x.id,x]));
 const allTerms=[...strings(data.roleMentions),...strings(data.roleNotFound),...strings(data.profileMentions),...strings(data.profileNotFound)];
 const ambiguous=value=>Array.from(value.trim()).length<2;
 const ambiguousTerms=[...new Set(allTerms.filter(ambiguous))];
 const terms=value=>strings(value).filter(x=>!ambiguous(x));
 const partial=partialResumeText(data);
 const roleFound=terms(data.roleMentions),roleMissing=partial?[]:terms(data.roleNotFound),profileFound=terms(data.profileMentions),profileMissing=partial?[]:terms(data.profileNotFound);
 const partialUndetected=partial?[...new Set([...terms(data.roleNotFound),...terms(data.profileNotFound)])]:[];
 const roleKnown=typeof data.roleCoverage==="number"&&RESUME_ROLES.includes(data.targetRole);

 const chosenContext=normalizeResumeContext(context),appOrder=contextGuidanceMap[chosenContext]?.order;
 const rank=(rows,id)=>rows.indexOf(id)<0?rows.length:rows.indexOf(id);
 const phaseOrder=stage.label==="Academic year not recorded"&&["Recent graduate","Early-career professional","Career transition"].includes(contextModel.careerPhase)?["result_wording","action_wording","experience","projects","skills","education","graduation"]:stage.order;
 const stageOrder=[...new Set([...phaseOrder,"skills","education","result_wording","action_wording"])];
 // Preserve academic stage influence; when a specific application is chosen,
 // combine stage and application ranks rather than force a single generic order.
 const ordered=appOrder?[...new Set([...stageOrder,...appOrder])].filter(id=>id!=="email").sort((a,b)=>(rank(stageOrder,a)+rank(appOrder,a))-(rank(stageOrder,b)+rank(appOrder,b))):stageOrder.filter(id=>id!=="email");
 const order=["email",...ordered];
 const strengths=order.map(id=>byId.get(id)).filter(c=>c?.status==="OBSERVED"&&c.id!=="repeated_lines").slice(0,3);
 const priorities=[];
 const add=row=>{if(priorities.length<3&&!priorities.some(p=>p.id===row.id))priorities.push(priorityWithContext(row,contextModel,data.targetRole));};
 const gapTerm=term=>term.pdf==="missing"&&["recorded","described"].includes(term.practice);
 const uncertainTerm=term=>["unrecorded","unspecified"].includes(term.practice)&&term.pdf!=="found";
 const requiredGap=contextModel.terms.find(term=>term.kind==="required"&&gapTerm(term));
 const requiredUnrecorded=contextModel.terms.find(term=>term.kind==="required"&&uncertainTerm(term));
 // A explicitly user-marked required item receives attention first; a preferred
 // item or contradictory both label is never promoted to an eligibility condition.
 const listingGap=requiredGap||(!requiredUnrecorded?contextModel.terms.find(term=>["preferred","both","general"].includes(term.kind)&&gapTerm(term)):null);
 const listingUnrecorded=requiredUnrecorded||contextModel.terms.find(term=>["preferred","both","general"].includes(term.kind)&&uncertainTerm(term));
 const researchRelevant=["Research internship / fellowship","Higher studies"].includes(chosenContext)&&(contextModel.described.evidence.includes("research")||["research","lab","thesis"].some(id=>byId.get(id)?.status==="OBSERVED"));
 function contextualAttention(){
  if(listingGap)add({id:"listing-terms",label:requiredGap?"Connect a user-marked required skill to evidence":"Connect a relevant recorded skill to evidence",status:"NOT_DETECTED",evidence:"A skill mentioned in your listing and recorded or described as practiced was explicitly not detected among the reviewed PDF terms.",action:"Check the exact term under Context used for this review. If you actually used it, describe a real task or example demonstrating it; do not copy the listing's wording blindly."});
  if(researchRelevant)add({id:"research-evidence",label:"Explain your research method and one observed result",status:"NOT_ASSESSED",evidence:"The selected application values research context; a research heading or self-described activity is only a cue.",action:"If this is your work, explain the actual research question, method, contribution and result or limitation. Publications and presentations are optional."});
  if(listingUnrecorded&&(!listingGap||requiredUnrecorded))add({id:"target-review",label:requiredUnrecorded?"Verify a user-marked required term":"Verify an unconfirmed listing term",status:"NOT_ASSESSED",evidence:"A recognized listing term is not recorded or explicitly described as practiced; this is not proof of missing skill.",action:"Check the actual requirement and your own ability. If already practiced, document genuine evidence; otherwise plan learning separately, rather than adding an unearned term."});
 }
 for(const id of order){
  const check=byId.get(id);
  if(check?.status==="NOT_DETECTED"&&id!=="experience"&&!(id==="projects"&&byId.get("experience")?.status==="OBSERVED"))add(actualPriority(check,normalizeResumeContext(context),data.targetRole));
  if(id==="experience"&&check?.status==="NOT_DETECTED"&&byId.get("projects")?.status==="NOT_DETECTED")add(actualPriority(check,normalizeResumeContext(context),data.targetRole));
  if(priorities.length===1)contextualAttention();
 }
 contextualAttention();
 if(roleKnown&&roleMissing.length)add({id:"role-terms",label:"Relevant role terms to verify",status:"NOT_DETECTED",evidence:"Some reviewed role labels were not detected in extracted text.",action:"Review the literal terms below and the actual listing. Include only terms you genuinely used and can demonstrate; a missing term does not prove missing ability."});
 if(profileMissing.length)add({id:"profile-terms",label:"Connect practiced skills to examples",status:"NOT_DETECTED",evidence:"Some declared profile skills were not detected in your PDF.",action:"Check whether each practiced skill belongs in a truthful project or task description. Do not copy a list of keywords."});
 if(possible.repeatedLineCount>0)add({id:"repeats",label:"Inspect repeated extracted lines",status:"OBSERVED",evidence:"Repeated-line patterns were detected; they can be legitimate headers or extraction artifacts.",action:"Compare the original PDF and its selectable text. Remove duplicates only if unintended."});
 add({id:"verify-bullets",label:"Review the actual evidence and results",status:"NOT_ASSESSED",evidence:"Action verbs and heading patterns do not establish quality, authorship or results.",action:data.targetRole==="AI/ML Engineer"?"For an AI/ML project you actually did, check dataset/task, method/model, your own contribution and a real evaluation result or limitation. Add numbers only if measured.":"Read your bullets yourself. Check that each describes your contribution, actual tools and a truthful result."});
 add({id:"layout-review",label:"Inspect visual layout and text order",status:"NOT_ASSESSED",evidence:"Visual presentation, reading order and employer ATS compatibility were not tested.",action:"Open your PDF, check legibility and selectable-text order, and follow the actual opening's format requirements."});
 add({id:"target-review",label:"Check the actual opening or opportunity",status:"NOT_ASSESSED",evidence:"No employer-specific requirements or hiring outcome were verified.",action:"Use the optional ATS Analysis term comparison for a public job description. Review unrecognized or non-text requirements yourself."});
 return {ready,stage,checks,strengths,priorities,metrics:possible,roleFound,roleMissing,profileFound,profileMissing,roleKnown,legacy:!Array.isArray(evidence?.checks),catalogEvidence:safeCatalogEvidence(data.catalogEvidence),ambiguousTerms,partial,partialUndetected,contextModel};
}
export const evidenceStatusLabel=status=>({OBSERVED:"Observed",NOT_DETECTED:"Not detected",NOT_ASSESSED:"Not assessed"})[status]||"Not assessed";
export function resumeCenterReport(data,view){
 // Neither company context nor pasted job-description supplied to this function.
 if(!view?.ready)return null;
 const line=(label,value)=>label+": "+(value==null?"Not available":value);
 return ["CareerOS — Private Resume Review (text evidence, not a grade)","Overall resume quality and employer ATS score: Not assessed","Target role: "+(data.targetRole||"General review"),"Academic context: "+view.stage.label,view.stage.text,
 line("PDF pages",view.metrics.pageCount),line("Pages with usable text",view.metrics.pagesWithUsableText),line("Extracted characters",view.metrics.extractedCharacters),
 "Observed signals and suggested next steps:",...view.strengths.map(c=>c.label+" — "+c.evidence),...view.priorities.map(c=>c.label+" — "+c.action),
 "Full evidence checklist:",...view.checks.map(c=>evidenceStatusLabel(c.status)+": "+c.label+" — "+c.evidence+" How to review: "+c.action),
 "Reviewed role labels detected: "+view.roleFound.join(", "),"Reviewed role labels not detected: "+view.roleMissing.join(", "),"Declared profile terms detected: "+view.profileFound.join(", "),"Declared profile terms not detected: "+view.profileMissing.join(", "),"Ambiguous short terms (not assessed): "+view.ambiguousTerms.join(", "),"Terms unassessed due to incomplete text extraction: "+view.partialUndetected.join(", "),
 "Static text cues are not proof of ability or recruiter opinion. No automatic rewriting, visual assessment, AI provider or employer ATS simulation."].join("\n");
}
