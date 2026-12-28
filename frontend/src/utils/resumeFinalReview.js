import {journeyTextError} from "./journeyInputs.js";
import {normalizeSkills} from "./skillSuggestions.js";
import {normalizeRepository} from "./repositoryEvidence.js";
import {reviewedSourceEvidence} from "./projectEvidenceRating.js";

export const REQUIREMENT_INPUT_LIMIT=1500;
export const requirementError=(value,label="Requirements")=>journeyTextError(value,{label,max:REQUIREMENT_INPUT_LIMIT,multiline:true});
const clean=(value,max)=>typeof value==="string"&&!journeyTextError(value,{max})?value.trim():"";
const key=value=>typeof value==="string"?value.normalize("NFKC").trim().toLowerCase().replace(/\s+/gu," "):"";

/** A matching account-owned saved public snapshot, never a fresh GitHub call.
 * Return only fixed, recognized evidence summaries; omit URL/source/user text.
 */
export function savedProjectEvidence(row){
 const snapshot=row?.publicEvidence,repo=normalizeRepository(row?.githubUrl);
 if(!snapshot||!repo||normalizeRepository(snapshot.repositoryUrl)!==repo||typeof snapshot.fetchedAt!=="string")return null;
 const date=new Date(snapshot.fetchedAt);
 if(Number.isNaN(date.valueOf()))return null;
 const evidence=reviewedSourceEvidence(snapshot);
 return {reviewedAt:date.toLocaleDateString(undefined,{day:"numeric",month:"short",year:"numeric"}),
  observed:evidence.rows.filter(c=>c.status==="observed").slice(0,4).map(c=>({id:c.id,title:c.title,evidence:c.why,action:c.action})),
  scope:"Saved public repository snapshot. Static indicators only; no code execution, authorship, quality or actual project behavior was verified."};
}
/** Use only already loaded, account-owned records. Never include a raw project
 * description, URL, source, contribution text, achievements or external evidence. */
export function resumeProjectChoices(raw){
 if(!Array.isArray(raw))return [];
 const seen=new Set(),choices=[];
 for(const row of raw){
  if(!row||!["IN_PROGRESS","COMPLETED"].includes(row.status))continue;
  const id=clean(row.id,150),title=clean(row.projectName??row.name,150);
  if(!/^[a-zA-Z0-9_-]{1,150}$/.test(id)||!title||seen.has(id))continue;
  seen.add(id);
  choices.push({id,title,status:row.status,skills:normalizeSkills(row.techStack,12).filter(x=>!journeyTextError(x,{max:80})),
   contributionRecorded:typeof row.individualContribution==="string"&&!!row.individualContribution.trim(),
   resultRecorded:typeof row.achievements==="string"&&!!row.achievements.trim(),publicReview:savedProjectEvidence(row)});
  if(choices.length===30)break;
 }
 return choices;
}
export function selectedResumeProject(choices,id,consent,personal=true){
 return personal&&consent===true&&Array.isArray(choices)?choices.find(p=>p.id===id)||null:null;
}
export function resumeProjectInclusion(project,data){
 if(!project||!data||data.status!=="READY")return null;
 const evidence=data.documentEvidence;
 const partial=Number.isInteger(evidence?.pageCount)&&Number.isInteger(evidence?.pagesWithUsableText)&&evidence.pagesWithUsableText<evidence.pageCount;
 const found=new Set([...(Array.isArray(data.roleMentions)?data.roleMentions:[]),...(Array.isArray(data.profileMentions)?data.profileMentions:[])].map(key));
 const absent=new Set(partial?[]:[...(Array.isArray(data.roleNotFound)?data.roleNotFound:[]),...(Array.isArray(data.profileNotFound)?data.profileNotFound:[])].map(key));
 // Project technologies remain self-declared. Only exact returned PDF statuses
 // are used; the title, contribution and project presence are not compared.
 const possibleSkills=project.skills.filter(term=>key(term).length>=2&&absent.has(key(term))&&!found.has(key(term)));
 return {title:project.title,status:project.status,recordedSkills:project.skills,possibleSkills,
  contributionRecorded:project.contributionRecorded,resultRecorded:project.resultRecorded,publicReview:project.publicReview||null,
  prompt:"Only include the project if your individual contribution is relevant and truthful; check the original PDF for an existing entry. CareerOS has not verified whether this project appears in your resume or works.",
  template:"[Project name] — [your own implementation or task] using [technology/method you actually used]; [real test, result or limitation, if available]."};
}
/** The document's first-pass text clues, not a simulated hiring screen. */
export function resumeScreeningSummary(view){
 if(!view?.ready)return null;
 const checks=new Map(view.checks.map(c=>[c.id,c]));
 const observed=id=>checks.get(id)?.status==="OBSERVED";
 const prompts=[];
 const add=(id,text)=>{if(prompts.length<3)prompts.push({id,text});};
 if(observed("projects")||observed("experience")||observed("internships")||observed("action_wording"))add("contribution","Which part did you personally implement or contribute? Separate your own work from a team outcome.");
 if(observed("result_wording")||observed("research")||observed("lab")||observed("thesis"))add("result","What exactly did you test, measure or observe, and what limitation remains? Use only outcomes you actually recorded.");
 if(observed("certifications"))add("credential","Can you identify the actual course or credential, issuer and why it is relevant? A heading alone does not verify it.");
 if(observed("education")||observed("graduation"))add("education","Are the degree, institution and actual or expected graduation details accurate and current?");
 if(view.contextModel?.terms?.some(x=>x.kind==="required"&&x.pdf!=="found"))add("listing","Which user-marked required terms can you genuinely demonstrate? Check the actual listing and the original PDF; eligibility was not assessed.");
 if(!prompts.length)add("evidence","What actual coursework, project, task or experience could you explain with one concrete example? You do not need to invent an internship or credentials.");
 const scope=view.partial?"Some pages had no usable extracted text; positive cues are shown and unmatched text remains unassessed.":view.legacy?"Earlier text review has limited available evidence.":"This summary describes recognized text patterns only; no recruiter opinion, hiring prediction or eligibility decision.";
 return {scope,prompts,links:observed("link")||observed("portfolio")?"A link-shaped text cue was detected; its actual destination or validity was not tested.":"No link validity check has been performed."};
}
/** Preserve exactly the existing ranked three actions. Evidence-building is
 * conditional, never a judgment that the applicant lacks a skill. */
export function splitResumePriorities(view){
 const model=view?.contextModel,checks=new Map((view?.checks||[]).map(c=>[c.id,c]));
 const hasProject=model?.selectedProject?.contributionRecorded===true||model?.projects?.withContribution>0||model?.described?.evidence?.includes("project")||checks.get("projects")?.status==="OBSERVED"||checks.get("experience")?.status==="OBSERVED";
 const edit=[],build=[];
 for(const [index,row] of (view?.priorities||[]).entries()){
  const action={...row,number:index+1};
  const uncertainListing=row.id==="target-review"&&model?.terms?.some(t=>["required","preferred","both","general"].includes(t.kind)&&["unrecorded","unspecified"].includes(t.practice)&&t.pdf!=="found");
  const noProject=row.id==="projects"&&!hasProject;
  const unknownExperience=row.id==="experience"&&!hasProject;
  if(uncertainListing||noProject||unknownExperience)build.push({...action,conditional:"First check whether you already have relevant evidence. If not, build a small real example and document the outcome before adding it to your resume."});
  else edit.push(action);
 }
 return {edit,build};
}
