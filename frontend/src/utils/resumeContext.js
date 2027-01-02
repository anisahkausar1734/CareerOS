import {SKILL_CATALOG,normalizeSkills} from "./skillSuggestions.js";
import {journeyTextError} from "./journeyInputs.js";
import {REQUIREMENT_INPUT_LIMIT,requirementError,savedProjectEvidence} from "./resumeFinalReview.js";
import {JD_LIMIT} from "./atsReview.js";
import {nextGoal} from "./nextGoals.js";

export const APPLICANT_DESCRIPTION_LIMIT=750,BRANCH_LIMIT=100;
export const CAREER_PHASES=Object.freeze(["Not specified","Current student","Recent graduate","Early-career professional","Career transition"]);
export const normalizeCareerPhase=value=>CAREER_PHASES.includes(value)?value:CAREER_PHASES[0];
export const applicantDescriptionError=value=>journeyTextError(value,{label:"Applicant description",max:APPLICANT_DESCRIPTION_LIMIT,multiline:true});
export const applicantBranchError=value=>journeyTextError(value,{label:"Branch or field",max:BRANCH_LIMIT,meaningful:true});
const key=value=>typeof value==="string"?value.normalize("NFKC").trim().toLowerCase().replace(/\s+/gu," "):"";
const safeField=(value,max)=>typeof value==="string"&&!journeyTextError(value,{max})?value.trim():"";
const academicYears=["1st Year","2nd Year","3rd Year","4th Year"];
const applicationForGoal=goal=>({"FIND_INTERNSHIP":"Industry internship","PREPARE_PLACEMENTS":"Campus placement / graduate job","HIGHER_STUDIES":"Higher studies"})[goal]||null;

export function ownResumeProfile(raw){
 if(!raw||typeof raw!=="object"||Array.isArray(raw)||!["currentYear","skills","dreamRole","branch","nextGoal"].some(k=>Object.hasOwn(raw,k)))return null;
 const yearKey=key(raw.currentYear).replace(/[ _-]+/g," ");
 const aliases=[/^(?:1|1st|first)(?: year)?$/,/^(?:2|2nd|second)(?: year)?$/,/^(?:3|3rd|third)(?: year)?$/,/^(?:4|4th|fourth|final)(?: year)?$/];
 const year=academicYears[aliases.findIndex(pattern=>pattern.test(yearKey))]||"Unknown";
 return {year,phase:year==="Unknown"?"Not specified":"Current student",branch:safeField(raw.branch,150),degree:safeField(raw.degree,150),
  role:raw.exploring===true?"":safeField(raw.dreamRole,150),goal:nextGoal(raw.nextGoal)?.label||"",application:applicationForGoal(raw.nextGoal),
  skills:normalizeSkills(raw.skills).filter(x=>!journeyTextError(x,{max:80})),hours:Number.isInteger(raw.weeklyHours)&&raw.weeklyHours>=0&&raw.weeklyHours<=40?raw.weeklyHours:null};
}
export function ownResumeProjects(raw){
 if(!Array.isArray(raw)||raw.some(p=>!p||typeof p!=="object"||!["PLANNED","IN_PROGRESS","COMPLETED","ARCHIVED"].includes(p.status)))return null;
 const active=raw.filter(p=>p&&typeof p==="object"&&["PLANNED","IN_PROGRESS","COMPLETED"].includes(p.status));
 const complete=active.filter(p=>p.status==="COMPLETED");
 return {active:active.length,complete:complete.length,reviewed:active.filter(p=>savedProjectEvidence(p)!==null).length,withContribution:complete.filter(p=>typeof p.individualContribution==="string"&&p.individualContribution.trim()).length,withOutcome:complete.filter(p=>typeof p.achievements==="string"&&p.achievements.trim()).length};
}
// Phrase recognition is deliberately narrow; these cues are descriptions, never verified facts.
const catalog=SKILL_CATALOG.filter(x=>key(x).length>=2&&!["go","research","presentation","documentation","communication","teamwork","problem solving","critical thinking"].includes(key(x)));
const evidenceTerms=[["project",["project","projects","prototype"]],["research",["research project","research","experiment","experiments","laboratory","lab work"]],["internship",["internship","internships"]],["coursework",["coursework","course project","course assignment"]],["competition",["hackathon","hackathons","competition","competitions"]],["work",["part-time job","work experience","employment"]],["volunteering",["volunteering","volunteer work"]]];
const escape=value=>value.replace(/[.*+?^${}()|[\]\\]/g,"\\$&");
const has=(text,term)=>new RegExp("(?<![\\p{L}\\p{N}_+#])"+escape(key(term))+"(?![\\p{L}\\p{N}_+#])","u").test(text);
const clauses=value=>(typeof value==="string"?value.normalize("NFKC").toLowerCase().replace(/[ \t]+/g," "):"").split(/(?:[;!?\n]|\.(?=\s|$)|\b(?:but|however|although|whereas)\b)/u).map(x=>x.trim()).filter(Boolean).slice(0,24);
const uncertain=/\b(?:no|not|never|without|lack|lacking|haven't|havent|don't|dont|didn't|didnt|cannot|can't|yet to|want(?:s|ed)? to|hope(?:s|d)? to|planning to|plan to|interested in|interest in|limited|little experience|theoretical|only read|watched|heard of|goal to|aim to|looking to|intend to|wish to|currently learning|am learning|started learning|beginner|would like|need to|may|might|if)\b/u;
const explicit=/\b(?:i|my|applicant|student)\b.{0,80}\b(?:know|used|use|practiced|practise|practised|worked|built|developed|implemented|completed|tested|learned|learnt|studied|trained|participated|conducted|designed|created|contributed|did)\b|^\s*(?:skills|practiced skills|technologies used)\s*:/u;
export function describedContext(text){
 if(applicantDescriptionError(text))return {practiced:[],mentioned:[],uncertain:[],evidence:[],uncertainEvidence:[]};
 const parts=clauses(text),practiced=[],mentioned=[],unclear=[],evidence=[],uncertainEvidence=[];
 for(const term of catalog){
  const hits=parts.filter(c=>has(c,term));if(!hits.length)continue;
  if(hits.some(c=>uncertain.test(c)||/\b(?:my friend|friend uses|they|their|our team used|someone else)\b/u.test(c)))unclear.push(term);
  else if(hits.some(c=>explicit.test(c)))practiced.push(term);else mentioned.push(term);
 }
 for(const [id,terms] of evidenceTerms){
  const hits=parts.filter(c=>terms.some(t=>has(c,t)));if(!hits.length)continue;
  if(hits.some(c=>uncertain.test(c)))uncertainEvidence.push(id);
  else if(hits.some(c=>explicit.test(c)||/\b(?:i|my|applicant|student)\b.{0,60}\b(?:have|has)\b/u.test(c)||/\b(?:we|our team)\b.{0,80}\b(?:worked|built|developed|completed|participated|conducted|designed|created|contributed)\b/u.test(c)))evidence.push(id);
 }
 return {practiced:practiced.slice(0,12),mentioned:mentioned.slice(0,12),uncertain:unclear.slice(0,12),evidence,uncertainEvidence};
}
function listedTerms(text,max=JD_LIMIT){
 if(journeyTextError(text,{label:"Job description",max,multiline:true}))return [];
 // Listing words can be requirements, alternatives, or preferred skills. A
 // negated/aspirational clause is not a confirmed requirement.
 const parts=clauses(text);
 return catalog.filter(term=>parts.some(c=>!uncertain.test(c)&&has(c,term))).slice(0,16);
}
export function partialResumeText(data){
 const e=data?.documentEvidence;
 return Number.isInteger(e?.pageCount)&&Number.isInteger(e?.pagesWithUsableText)&&e.pagesWithUsableText<e.pageCount;
}
export function resumeComparisonData(data){
 // A partial document preserves positive signals; unmatched terms cannot establish absence.
 return partialResumeText(data)?{...data,roleNotFound:[],profileNotFound:[]}:data;
}
const labels={
 found:"Detected in PDF",missing:"Not detected in PDF",unknown:"PDF term not assessed",
 recorded:"Recorded in saved profile",unrecorded:"Not recorded in saved profile",described:"Described as practiced",unspecified:"No practice declaration"
};
export function resumeContextModel({data,personal=false,profile=null,projects=null,phase="Not specified",branch="",description="",jd="",required="",preferred="",selectedProject=null}={}){
 const described=describedContext(description),own=personal?profile:null,projectContext=personal?projects:null;
 const field=personal?own?.branch||"":applicantBranchError(branch)?"":branch.trim();
 const careerPhase=personal?own?.phase||"Not specified":normalizeCareerPhase(phase);
 const ownSkills=new Set((own?.skills||[]).map(key)),practiced=new Set(described.practiced.map(key));
 const found=new Set([...(Array.isArray(data?.roleMentions)?data.roleMentions:[]),...(personal&&Array.isArray(data?.profileMentions)?data.profileMentions:[])].map(key));
 const absent=new Set(partialResumeText(data)?[]:[...(Array.isArray(data?.roleNotFound)?data.roleNotFound:[]),...(personal&&Array.isArray(data?.profileNotFound)?data.profileNotFound:[])].map(key));
 const listing=listedTerms(jd),requiredTerms=requirementError(required)?[]:listedTerms(required,REQUIREMENT_INPUT_LIMIT),preferredTerms=requirementError(preferred)?[]:listedTerms(preferred,REQUIREMENT_INPUT_LIMIT),roleText=personal&&own?catalog.filter(term=>found.has(key(term))&&!ownSkills.has(key(term))):[];
 const recordedMissing=personal&&own?catalog.filter(term=>ownSkills.has(key(term))&&absent.has(key(term))):[];
 const candidates=[...new Set([...requiredTerms,...preferredTerms,...listing,...described.practiced,...recordedMissing,...roleText])].slice(0,20);
 const terms=candidates.map(term=>{
  const k=key(term),pdf=found.has(k)&&!absent.has(k)?"found":absent.has(k)&&!found.has(k)?"missing":"unknown";
  const practice=ownSkills.has(k)?"recorded":practiced.has(k)?"described":personal&&own?"unrecorded":"unspecified";
  const kind=requiredTerms.includes(term)&&preferredTerms.includes(term)?"both":requiredTerms.includes(term)?"required":preferredTerms.includes(term)?"preferred":listing.includes(term)?"general":"context";
  const source=kind==="both"?"Both (you marked; clarify)":kind==="required"?"Required (you marked)":kind==="preferred"?"Preferred (you marked)":kind==="general"?"Listing mention":described.practiced.includes(term)?"Description":recordedMissing.includes(term)?"Saved skill / PDF review":"Role text signal";
  return {term,pdf,practice,source,kind,pdfLabel:labels[pdf],practiceLabel:labels[practice]};
 });
 return {personal,profile:own,projects:projectContext,careerPhase,branch:field,described,terms,hasListing:[jd,required,preferred].some(value=>typeof value==="string"&&!!value.trim()),hasStructuredListing:[required,preferred].some(value=>typeof value==="string"&&!!value.trim()),selectedProject:personal?selectedProject:null,
  hasDescription:typeof description==="string"&&!!description.trim()&&!applicantDescriptionError(description),branchSource:personal?(field?"Saved profile":"Not provided"):(field?"Manual selection":"Not provided")};
}
export function branchExample(field,role){
 if(role==="AI/ML Engineer"||role==="Data Scientist")return "For [dataset/task], applied [actual method]; compared [real test or baseline] and observed [measured result or limitation].";
 const b=key(field);
 if(/mechanical|aerospace|automotive|manufactur/.test(b))return "Modeled [part/system] using [actual tool]; checked [constraint] and observed [real result].";
 if(/civil|structural|construction/.test(b))return "Analyzed [structure/site problem] using [actual method]; checked [constraint or measured result].";
 if(/electrical|electronics|\bece\b|\beee\b|instrumentation/.test(b))return "Built or simulated [circuit/system]; tested [actual input] and recorded [observed output].";
 if(/chemical|biotechnol|materials/.test(b))return "Investigated [process/material] using [actual method]; recorded [observed result or limitation].";
 if(/computer|software|\bcse\b|information technology|^it$/.test(b)||/(?:software|backend|frontend|full-stack|data engineer|devops|cybersecurity|mobile engineer)/i.test(role||""))return "Implemented [feature] using [technology you actually used]; tested [specific case] and recorded [real outcome].";
 return "Completed [task you actually did] using [method/tool]; observed [specific result or limitation].";
}
export function priorityWithContext(row,model,role){
 const next={...row};
 const contributionTemplate=branchExample(model?.branch,role);
 const research=["research-evidence","research","lab","thesis"].includes(row.id);
 const profiles=model?.projects;
 if(row.id==="projects"){
  if(model?.selectedProject)next.action="Using the saved project you selected, check the original resume for an existing entry; include only your own actual contribution and relevant evidence. "+next.action;
  else if(profiles?.complete>0)next.action="Choose one relevant completed project from your saved portfolio. "+next.action+" The portfolio entry is self-reported; use only your actual contribution.";
  else if(model?.described.evidence.includes("project")||model?.described.evidence.includes("competition"))next.action="If the project or competition you described is your own work, use one concrete example. "+next.action;
  else if(model?.described.uncertainEvidence.includes("project"))next.action="If you have not built a project yet, do not invent one. Start with a small coursework or practice task and add it after completion.";
 }
 if(row.id==="skills"&&model?.described.practiced.length)next.action="Review the skills you described as practiced, and include only those you genuinely used. "+next.action;
 if(row.id==="experience"&&model?.described.uncertainEvidence.includes("internship"))next.action="Do not invent an internship. Use coursework, project or voluntary work you actually did; if none, build evidence over time.";
 const why=research?"A research example is useful when it explains the actual question, method and limitation, not simply a topic.":row.id==="role-terms"||row.id==="listing-terms"?"Exact wording can make relevant experience easier to find, but missing wording is not missing ability.":row.id==="profile-terms"?"The recorded profile and extracted PDF give separate, incomplete signals. Connect them only where truthful.":row.id==="projects"||row.id==="action_wording"||row.id==="result_wording"||row.id==="verify-bullets"?"Specific contributions and real outcomes are more useful than unsupported adjectives.":row.id==="education"||row.id==="graduation"?"Accurate academic details help a reader understand your current stage and eligibility without guessing.":row.id==="email"?"A clear contact channel lets a reader contact you; verify its accuracy yourself.":row.id==="layout-review"?"Readable presentation matters, but the text review did not inspect visual layout.":row.evidence;
 const example=research?"Investigated [actual question] using [method]; observed [real result] and documented [limitation].":row.id==="email"?"Email: [professional address you control]":row.id==="education"||row.id==="graduation"?"[Degree] · [Institution] · [actual graduation/expected date]":row.id==="skills"||row.id==="role-terms"||row.id==="profile-terms"||row.id==="listing-terms"?"[Skill you actually practiced] — [specific project, task or exercise demonstrating it]":row.id==="layout-review"||row.id==="repeats"?"Use clear section headings; inspect the original PDF for actual duplicates and selectable text order.":row.id==="target-review"?"Compare [actual requirement] with [evidence you can demonstrate]; leave uncertain items for manual review.":contributionTemplate;
 return {...next,why,example};
}
