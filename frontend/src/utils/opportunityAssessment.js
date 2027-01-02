import {requirementReview,eligibilityReview} from "./refinementOpportunity.js";
import {analyzeListing,literalResumeEvidence} from "./resumeAnalyzer.js";
import {practiceTask,skillDirections} from "./skillDevelopment.js";
import {canonicalProjectRole} from "./projectIntelligence.js";
import {explorationDirections} from "./careerExploration.js";
import {journeyTextError} from "./journeyInputs.js";
import {requirementsQualityError} from "./opportunityManualQuality.js";

export const OPPORTUNITY_WEIGHTS=Object.freeze({required:50,preferred:15,resume:25,role:10,eligibility:0});
export const OPPORTUNITY_WEIGHT_PROFILES=Object.freeze({
 general:Object.freeze({id:"general",label:"General opportunity evidence",weights:OPPORTUNITY_WEIGHTS,reason:"Recorded mandatory and preferred labels, selected Resume wording and explicit role direction."}),
 industry:Object.freeze({id:"industry",label:"Industry internship evidence",weights:Object.freeze({required:45,preferred:15,resume:30,role:10,eligibility:0}),reason:"Slightly emphasizes actual document wording and demonstrable recorded skill evidence; no internship experience is assumed."}),
 research:Object.freeze({id:"research",label:"Research internship evidence",weights:Object.freeze({required:50,preferred:10,resume:30,role:10,eligibility:0}),reason:"Emphasizes explicit requirements and documented wording over preferences. Publications, research quality and experience are not inferred."}),
 graduate:Object.freeze({id:"graduate",label:"Fresher / graduate job evidence",weights:Object.freeze({required:55,preferred:15,resume:20,role:10,eligibility:0}),reason:"Emphasizes clearly recorded mandatory skill wording; actual employer eligibility remains a separate gate."})
});
export function opportunityWeightProfile({opportunityType="",purpose="",internship=false}={}){
 const value=[opportunityType,purpose].filter(v=>typeof v==="string").join(" ").toLowerCase().replace(/[_-]/g," ");
 if(/\b(?:research|fellowship|laboratory|r&d)\b/.test(value)&&(/\b(?:internships?|fellowship)\b/.test(value)||internship))return OPPORTUNITY_WEIGHT_PROFILES.research;
 if(internship||/\binternships?\b|\bindustrial training\b/.test(value))return OPPORTUNITY_WEIGHT_PROFILES.industry;
 if(/\b(?:fresher|graduate|placements?|entry level|jobs?|full time)\b/.test(value))return OPPORTUNITY_WEIGHT_PROFILES.graduate;
 return OPPORTUNITY_WEIGHT_PROFILES.general;
}
const array=value=>Array.isArray(value)?value:[];
const key=value=>typeof value==="string"?value.normalize("NFKC").trim().toLowerCase().replace(/\s+/gu," "):"";
const safe=value=>typeof value==="string"&&value.trim().length>=1&&value.length<=80&&!/[\p{Cc}\p{Cf}\p{Cs}]/u.test(value);
const escape=value=>value.replace(/[.*+?^$${}()|[\]\\]/g,"\\$&");
// True spelling/label equivalents only. Do not merge database vendors, cloud
// vendors, programming languages, frameworks or broad concepts into tools.
const equivalents=Object.freeze({
 "javascript":"JavaScript","js":"JavaScript","javascript programming":"JavaScript",
 "java":"Java","java programming":"Java","python":"Python","python3":"Python","python programming":"Python",
 "typescript":"TypeScript","typescript programming":"TypeScript","c++":"C++","cpp":"C++","c plus plus":"C++","c#":"C#","csharp":"C#","c sharp":"C#",
 "react":"React","reactjs":"React","react.js":"React","react js":"React","react-native":"React Native","express.js":"Express","node.js":"Node.js","nodejs":"Node.js","node js":"Node.js",
 "vue":"Vue","vue.js":"Vue","vuejs":"Vue","angular":"Angular","angularjs":"AngularJS",
 "spring boot":"Spring Boot","springboot":"Spring Boot","fastapi":"FastAPI","fast api":"FastAPI",
 "mongodb":"MongoDB","mongo db":"MongoDB","postgresql":"PostgreSQL","postgres":"PostgreSQL",
 "sql":"SQL","structured query language":"SQL","git":"Git","git version control":"Git",
 "rest api":"REST APIs","rest apis":"REST APIs","restful api":"REST APIs","restful apis":"REST APIs",
 "html":"HTML","html5":"HTML","css":"CSS","css3":"CSS","dsa":"DSA","data structures and algorithms":"DSA","data structures & algorithms":"DSA",
 "oop":"Object-Oriented Programming","object oriented programming":"Object-Oriented Programming","object-oriented programming":"Object-Oriented Programming",
 "scikit-learn":"Scikit-learn","scikit learn":"Scikit-learn","sklearn":"Scikit-learn",
 "kubernetes":"Kubernetes","k8s":"Kubernetes","power bi":"Power BI","powerbi":"Power BI","ci/cd":"CI/CD","ci cd":"CI/CD"
});
const canonicalLabel=value=>Object.hasOwn(equivalents,key(value))?equivalents[key(value)]:value;
export const opportunitySkillKey=value=>key(canonicalLabel(value));
const roleNames=new Set(explorationDirections().map(x=>x.title));
const recognizedRole=value=>{
 if(!safe(value))return null;
 const role=canonicalProjectRole(value);
 return roleNames.has(role)?role:null;
};
const text=(value,max)=>typeof value==="string"&&!journeyTextError(value,{max,multiline:false})?value.trim():"";
const labelKind={required:"Mandatory",preferred:"Preferred",responsibilities:"Responsibility",jd:"Unclassified"};
const statuses=Object.freeze({RECORDED:"Recorded evidence",DOCUMENTATION_GAP:"Document wording gap",PARTIAL_RECORDED:"Some recorded labels",CONFIRMED_GAP:"Self-confirmed practice gap",DOCUMENT_ONLY:"Resume wording only",NOT_RECORDED:"Not recorded",UNKNOWN:"Not assessed",REQUIRES_CONFIRMATION:"Needs clarification",ELIGIBILITY:"Eligibility condition",SUBMISSION:"Submission instruction",DUPLICATE:"Repeated criterion"});
export const OPPORTUNITY_EVIDENCE_LABELS=statuses;

/** Aliases are expanded only in this local comparison copy. Original source is
 * always retained in rows and is never rewritten or presented as a listing. */
const aliasExpression=new RegExp("(?<![\\p{L}\\p{N}_+#.-])(?:"+Object.keys(equivalents).sort((a,b)=>b.length-a.length).map(escape).join("|")+")(?![\\p{L}\\p{N}_+#]|[.-][\\p{L}\\p{N}])","giu");
function aliasText(source){
 // One pass: a canonical Node.js replacement must never be rewritten by
 // the independent JS alias, and an unsupported dotted label stays unknown.
 return source.normalize("NFKC").replace(aliasExpression,match=>equivalents[key(match)]??match);
}
function recordedSkills(profile){
 const valid=Array.isArray(profile?.skills)&&profile.skills.every(v=>safe(v));
 return {available:valid,keys:new Set(array(profile?.skills).filter(safe).map(opportunitySkillKey))};
}
function projectSkillIndex(projects){
 const map=new Map();
 for(const project of array(projects).slice(0,100)){
  if(!project||!["IN_PROGRESS","COMPLETED"].includes(project.status))continue;
  const name=text(project.projectName??project.name,150);
  if(!name)continue;
  for(const term of array(project.techStack).filter(safe).slice(0,30)){
   const id=opportunitySkillKey(term);
   const names=map.get(id)||[];if(!names.includes(name)&&names.length<3)names.push(name);map.set(id,names);
  }
 }
 return map;
}
function documentIndex(resumeReview){
 const evidence=literalResumeEvidence(resumeReview),map=new Map();
 // Each returned exact literal is trusted only through safeCatalogEvidence.
 // Equivalent spellings can support positive wording; absence remains bounded.
 for(const [label,status] of evidence.map){
  const id=opportunitySkillKey(label),previous=map.get(id)||[];
  previous.push(status);map.set(id,previous);
 }
 return {coverage:evidence.coverage,lookup:id=>{
  const states=map.get(id)||[];
  if(states.includes("OBSERVED"))return "OBSERVED";
  return evidence.coverage==="COMPLETE"&&states.length>0&&states.every(s=>s==="NOT_DETECTED")?"NOT_DETECTED":"NOT_ASSESSED";
 }};
}
const numericStage=value=>{
 const v=key(value);
 if(/^(?:1|1st|first)(?: year)?$/.test(v))return "1st Year";
 if(/^(?:2|2nd|second)(?: year)?$/.test(v))return "2nd Year";
 if(/^(?:3|3rd|third)(?: year)?$/.test(v))return "3rd Year";
 if(/^(?:4|4th|fourth|final)(?: year)?$/.test(v))return "4th Year";
 return "Not specified";
};
function alignRole(profile,role){
 const target=profile?.exploring===true?null:recognizedRole(profile?.dreamRole??profile?.role);
 const opportunity=recognizedRole(role);
 const applicable=!!role||!!opportunity;
 const matched=!!target&&!!opportunity&&target===opportunity;
 const connections=opportunity?skillDirections(array(profile?.skills),[opportunity])[0]?.connections||[]:[];
 return {targetRole:target||null,opportunityRole:opportunity||null,applicable,matched:target&&opportunity?matched:null,connections,
  status:target&&opportunity?(matched?"SAME_REVIEWED_DIRECTION":"DIFFERENT_REVIEWED_DIRECTION"):"UNKNOWN",
  reason:target&&opportunity?(matched?"The explicitly supplied opportunity role matches your recorded reviewed direction. This is not hiring eligibility.":"This is a different reviewed direction from your recorded goal. Related roles remain possible; no suitability failure is inferred."):"A supported opportunity role and recorded goal are both needed for an exact direction comparison."};
}
function opportunityStageGuidance(stage,scheme){
 const stageText=stage==="1st Year"?"Build one small coursework or practice artifact and explain your actual learning. Formal experience is optional unless explicitly required.":stage==="2nd Year"?"Choose one relevant project feature, run a real test and document your own contribution.":stage==="3rd Year"?"Prioritize relevant skills, a demonstrable project contribution and genuine test or evaluation evidence for the opportunity.":stage==="4th Year"?"Verify actual application conditions and prepare concise explanations of your technical contributions and limitations.":"Choose one relevant, demonstrable task at your actual starting point. No academic stage is inferred.";
 const contextText=scheme.id==="research"?"If relevant, explain the real research question, method, observed result or limitation; do not invent publications or experiments.":scheme.id==="industry"?"Show a real small implementation, workflow or task that you can explain and reproduce.":scheme.id==="graduate"?"Prepare role-relevant examples and check the actual opening's requirements; no hiring prediction is made.":"Check the actual listing and use only relevant evidence.";
 return {stage,context:scheme.label,text:stageText+" "+contextText};
}
const groupId=row=>row.terms.length?row.relation+"|"+row.terms.map(t=>t.key).sort().join("|"):null;
const clear=row=>["required","preferred"].includes(row.kind)&&!row.needsManual&&!row.conflicting&&!row.duplicate&&row.terms.length>0&&["single","AND","OR"].includes(row.relation);
/** Evidence-point calculation per explicit requirement group. The returned
 * credit measures recorded coverage, never actual ability or qualification. */
function groupCredit(terms,relation,field,profileAvailable){
 if(!terms.length)return null;
 const value=term=>{
  if(field==="pdf")return term.pdf==="OBSERVED"?1:term.pdf==="NOT_DETECTED"?0:null;
  if(term.conflict)return null;
  if(term.recorded||term.project)return 1;
  return profileAvailable||term.confirmedUnpracticed?0:null;
 };
 const values=terms.map(value);
 if(relation==="OR")return values.includes(1)?1:values.every(v=>v===0)?0:null;
 if(values.some(v=>v===null))return null;
 return values.reduce((a,b)=>a+b,0)/values.length;
}
function confirmedGroupGap(terms,relation){
 const known=t=>t.confirmedUnpracticed&&!t.conflict&&!t.recorded&&!t.project&&t.pdf!=="OBSERVED";
 return relation==="OR"?terms.length>0&&terms.every(known):terms.some(known);
}
function rowOutcome(row,profileAvailable){
 const {terms,relation}=row;
 if(row.kind==="eligibility")return {evidenceStatus:"ELIGIBILITY",credit:null,resumeCredit:null,reason:"Compare this documented condition separately; skills and resume evidence cannot offset it.",preparation:"Confirm the exact condition and your own actual value."};
 if(row.kind==="submission")return {evidenceStatus:"SUBMISSION",credit:null,resumeCredit:null,reason:"Application instructions are not skill or qualification evidence.",preparation:"Check the original listing and prepare the stated submission items manually."};
 if(row.duplicate)return {evidenceStatus:"DUPLICATE",credit:null,resumeCredit:null,reason:"This recognized requirement group was already listed. It is counted once.",preparation:"Review the original repeated wording if its intent differs."};
 if(!clear(row))return {evidenceStatus:"REQUIRES_CONFIRMATION",credit:null,resumeCredit:null,reason:row.conflicting?"The same recognized requirement group has mixed mandatory/preferred wording; clarify the classification.":"Complex, unclassified, responsibility or ambiguous wording needs manual interpretation; no skill or requirement outcome is inferred.",preparation:"Read this exact source line and confirm its actual meaning, required alternatives and any experience or qualification conditions."};
 const credit=groupCredit(terms,relation,"recorded",profileAvailable),resumeCredit=groupCredit(terms,relation,"pdf",profileAvailable);
 const gap=confirmedGroupGap(terms,relation),recorded=terms.filter(t=>t.recorded||t.project),observed=terms.filter(t=>t.pdf==="OBSERVED"),docGap=recorded.some(t=>t.pdf==="NOT_DETECTED");
 const label=terms.find(t=>!t.recorded&&!t.project)?.label||terms[0].label;
 if(terms.some(t=>t.conflict))return {evidenceStatus:"REQUIRES_CONFIRMATION",credit:null,resumeCredit,reason:"Your explicit practice clarification conflicts with recorded or document wording evidence. Clarify it; no ability verdict is inferred.",preparation:"Confirm what you actually practiced, and check the original resume wording."};
 if(gap&&credit!==1)return {evidenceStatus:"CONFIRMED_GAP",credit,resumeCredit,reason:"You explicitly marked a relevant required label as not practiced. That is a self-reported preparation gap, not an employer decision.",preparation:practiceTask(label)};
 if(credit===1&&docGap&&resumeCredit!==1)return {evidenceStatus:"DOCUMENTATION_GAP",credit,resumeCredit,reason:"Recorded practice or project labels support this wording group, but reviewed exact resume labels were not all detected. Show only genuine examples.",preparation:"If relevant, add one truthful bullet connecting a recorded skill to your actual task, method and test or observed result."};
 if(credit===1)return {evidenceStatus:"RECORDED",credit,resumeCredit,reason:relation==="OR"?"At least one listed alternative is represented by your recorded skill or project metadata; mastery is not verified.":"Recorded skill or project metadata covers the reviewed label(s); mastery is not verified.",preparation:"Prepare to explain one actual example and the limits of your work."};
 if(credit!==null&&credit>0)return {evidenceStatus:"PARTIAL_RECORDED",credit,resumeCredit,reason:"Some labels in this explicitly combined group are recorded. Other labels are not recorded, which does not establish missing ability.",preparation:practiceTask(label)};
 if(observed.length)return {evidenceStatus:"DOCUMENT_ONLY",credit,resumeCredit,reason:"Reviewed resume wording includes a listed label, but it is not supported by a recorded practiced skill or project label for this group. Text does not prove proficiency.",preparation:"Check the wording against your actual practice. Record it only if you can demonstrate a genuine example."};
 if(credit===0)return {evidenceStatus:"NOT_RECORDED",credit,resumeCredit,reason:"No matching label is recorded for this requirement group in the available profile/project evidence. Unrecorded does not mean unable.",preparation:practiceTask(label)};
 return {evidenceStatus:"UNKNOWN",credit:null,resumeCredit,reason:"The available account evidence does not establish this group's recorded coverage. No failure or ability judgment is inferred.",preparation:"Confirm your actual practice or leave this criterion unassessed."};
}
function dimension(id,label,credits,total,reason,weights=OPPORTUNITY_WEIGHTS){
 const weight=weights[id],assessed=credits.length,coverage=total?Math.round(assessed/total*100):0;
 const sum=credits.reduce((a,b)=>a+b,0),supported=total>0&&assessed>0&&assessed*3>=total*2;
 return {id,label,weight,score:supported?Math.round(sum/assessed*100):null,assessed,total,coverage,supported,credit:sum,reason:!total?"No applicable reviewed criteria in this dimension.":!supported?"Insufficient assessed coverage (at least two thirds of applicable groups required). "+reason:reason};
}
function eligibilityDimension(eligibility){
 const rows=eligibility.rows.filter(r=>r.mandatory&&r.status!=="NOT_APPLICABLE"),credits=rows.filter(r=>["SATISFIED","NOT_SATISFIED"].includes(r.status)).map(r=>r.status==="SATISFIED"?1:0);
 return dimension("eligibility","Documented eligibility conditions (separate)",credits,rows.length,"Only comparable documented conditions and actual recorded or confirmed applicant information. This dimension never contributes to the evidence score or overrides a failed mandatory condition.");
}
function invalid(error){
 return {valid:false,error,requirements:[],eligibility:{rows:[],status:"UNKNOWN",blocking:false,blockingRows:[],unknownRows:[],mandatoryUnknown:0},dimensions:[],score:null,coverage:0,rankStatus:"INSUFFICIENT_EVIDENCE",why:[],preparation:[],limitations:[],roleAlignment:null,profileStage:"Not specified"};
}
/**
 * Assess only the supplied listing and current owner-scoped evidence.
 * Never fetch a company, posting, resume, project or profile from this helper;
 * caller must have loaded its own account's records and selected actual resume.
 */
export function assessOpportunity({listing="",title="",role="",opportunityType="",purpose="",internship=false,listingPartial=false,profile=null,projects=null,resumeReview=null,candidateInfo="",eligibilityOverrides={},confirmedUnpracticed=[]}={}){
 const issue=requirementsQualityError(listing,{label:"Opportunity description",required:true});
 if(issue)return invalid(issue);
 const extraIssue=journeyTextError(candidateInfo,{label:"Additional candidate information",max:1000,multiline:true});
 if(extraIssue)return invalid(extraIssue);
 const context={jd:listing},review=requirementReview(context),incomplete=listingPartial===true||review.limited,profileSkills=recordedSkills(profile),projectIndex=projectSkillIndex(projects),document=documentIndex(resumeReview);
 const confirmed=new Set(array(confirmedUnpracticed).filter(safe).map(opportunitySkillKey));
 const rows=review.rows.filter(r=>!r.removed).map(raw=>{
  const kind=raw.kind,source=raw.original||raw.source;
  const parsed=labelKind[kind]?analyzeListing(null,null,{classified:[{kind:labelKind[kind],source:aliasText(source)}]}).rows[0]:null;
  const terms=[...new Map(array(parsed?.terms).map(t=>{
   const id=opportunitySkillKey(t.label),recorded=profileSkills.keys.has(id),project=projectIndex.has(id),pdf=document.lookup(id),declaredGap=confirmed.has(id);
   return [id,{label:canonicalLabel(t.label),key:id,recorded,project,projectNames:projectIndex.get(id)||[],pdf,confirmedUnpracticed:declaredGap,conflict:declaredGap&&(recorded||project||pdf==="OBSERVED")}];
  })).values()];
  const relation=parsed?.relation||"uncertain";
  const extraManual=/\b(?:strong|excellent|comfortable|familiar(?:ity)?|hands.on|ability to|able to|expert(?:ise)?|demonstrable|developing|building|certified|certification|proven|minimum\s+experience)\b/i.test(source);
  return {id:raw.id,source,kind,category:kind==="eligibility"?"Eligibility":kind==="submission"?"Submission instructions":labelKind[kind]||"Unclassified",provenance:raw.provenance,relation,terms,needsManual:!parsed||parsed.needsManual||extraManual,conflicting:false,duplicate:false};
 });
 // Duplicate recognized groups within a category never add points; exact same
 // group labelled both mandatory and preferred needs classification clarification.
 const kinds=new Map(),seen=new Set();
 for(const r of rows)if(["required","preferred"].includes(r.kind)&&!r.needsManual&&groupId(r)){
  const id=groupId(r),value=kinds.get(id)||new Set();value.add(r.kind);kinds.set(id,value);
 }
 for(const r of rows)if(["required","preferred"].includes(r.kind)&&!r.needsManual&&groupId(r)){
  const id=groupId(r),identity=r.kind+"|"+id;
  r.conflicting=kinds.get(id)?.size>1;
  r.duplicate=seen.has(identity);seen.add(identity);
 }
 const requirements=rows.map(r=>({...r,...rowOutcome(r,profileSkills.available)}));
 const clarified={};
 if(eligibilityOverrides&&typeof eligibilityOverrides==="object"&&!Array.isArray(eligibilityOverrides))for(const [id,value] of Object.entries(eligibilityOverrides).slice(0,30)){
  if(!/^condition-[0-9]+$/.test(id)||!value||typeof value!=="object")continue;
  clarified[id]={...Object.fromEntries(["actual","actualScale","manualStatus"].filter(k=>typeof value[k]==="string"&&value[k].length<=300).map(k=>[k,value[k]])),confirmed:value.confirmed===true,skipped:value.skipped===true};
 }
 const eligibilityResult=eligibilityReview(context,"",profile,!!profile,clarified,candidateInfo,"");
 const blockingRows=eligibilityResult.rows.filter(r=>r.mandatory&&r.status==="NOT_SATISFIED"),unknownRows=eligibilityResult.rows.filter(r=>r.mandatory&&!["SATISFIED","NOT_SATISFIED","NOT_APPLICABLE"].includes(r.status));
 const eligibility={...eligibilityResult,status:blockingRows.length?"NOT_SATISFIED":incomplete?"UNKNOWN":eligibilityResult.status,limited:eligibilityResult.limited||incomplete,coverageIncomplete:incomplete,blocking:blockingRows.length>0,blockingRows,unknownRows,mandatoryUnknown:unknownRows.length};
 const roleAlignment=alignRole(profile,text(role,150)),profileStage=numericStage(profile?.currentYear??profile?.year),weightProfile=opportunityWeightProfile({opportunityType,purpose,internship}),weights=weightProfile.weights;
 const req=requirements.filter(r=>r.kind==="required"&&!r.duplicate),pref=requirements.filter(r=>r.kind==="preferred"&&!r.duplicate),skillRows=[...req,...pref];
 const recordedCredits=rs=>rs.map(r=>r.credit).filter(v=>typeof v==="number");
 const dimensions=[
  dimension("required","Mandatory recorded skill evidence",recordedCredits(req),req.length,"One point per fully recorded clear group; OR needs one alternative, AND is the fraction of recorded labels. Unrecorded labels are not missing ability.",weights),
  dimension("preferred","Preferred recorded skill evidence",recordedCredits(pref),pref.length,"Preferred wording is recorded-evidence coverage only; it is not a mandatory condition.",weights),
  dimension("resume","Selected Resume wording",resumeReview?skillRows.map(r=>r.resumeCredit).filter(v=>typeof v==="number"):[],resumeReview?skillRows.length:0,"Literal reviewed labels or true spelling equivalents only. Partial extraction cannot establish absence, and text does not prove skill.",weights),
  dimension("role","Recorded role direction",roleAlignment.matched===null?[]:[roleAlignment.matched?1:0],roleAlignment.applicable?1:0,roleAlignment.reason,weights),
  eligibilityDimension(eligibility)
 ];
 const applicable=dimensions.filter(d=>d.weight>0&&d.total>0),supported=applicable.filter(d=>d.score!==null);
 const applicableWeight=applicable.reduce((n,d)=>n+d.weight,0),availableWeight=supported.reduce((n,d)=>n+d.weight,0);
 const coverage=applicableWeight?Math.round(applicable.reduce((n,d)=>n+d.weight*d.coverage/100,0)/applicableWeight*100):0;
 const distinct=new Set(skillRows.filter(r=>r.credit!==null||r.resumeCredit!==null).map(r=>groupId(r)||r.id)).size+(roleAlignment.matched!==null?1:0);
 const assessedSkillGroups=skillRows.filter(r=>r.credit!==null).length;
 const sufficient=!incomplete&&supported.length>=2&&distinct>=4&&assessedSkillGroups>=2&&coverage>=60&&availableWeight*100>=applicableWeight*60;
 const score=sufficient?Math.round(supported.reduce((n,d)=>n+d.weight*d.score,0)/availableWeight):null;
 const confirmedMandatoryGaps=req.filter(r=>r.evidenceStatus==="CONFIRMED_GAP");
 const rankStatus=eligibility.blocking?"MANDATORY_CONDITION_NOT_SATISFIED":confirmedMandatoryGaps.length?"CONFIRMED_MANDATORY_SKILL_GAP":score===null?"INSUFFICIENT_EVIDENCE":(unknownRows.length||eligibility.possibleUnknownRows.length)?"REVIEW_MANDATORY_CONDITIONS":"EVIDENCE_SUPPORTED";
 const why=[];
 if(blockingRows.length)why.push(blockingRows.length+" documented mandatory condition"+(blockingRows.length===1?" is":"s are")+" not satisfied by the current recorded or confirmed information. Confirm the actual listing before deciding; no other score offsets this.");
 if(unknownRows.length)why.push(unknownRows.length+" mandatory condition"+(unknownRows.length===1?" remains":"s remain")+" unassessed or needs clarification. Unknown is not a failure.");
 if(eligibility.possibleUnknownRows.length)why.push("Possible eligibility conditions need clarification. Their priority or actual satisfaction is unknown, not a failure.");
 const positives=requirements.filter(r=>["RECORDED","DOCUMENTATION_GAP"].includes(r.evidenceStatus)),docGaps=requirements.filter(r=>r.evidenceStatus==="DOCUMENTATION_GAP");
 if(positives.length)why.push(positives.length+" reviewed skill group"+(positives.length===1?" has":"s have")+" recorded evidence. These are self-reported labels, not verified mastery.");
 if(docGaps.length)why.push(docGaps.length+" group"+(docGaps.length===1?" has":"s have")+" a potential wording gap between recorded practice and the selected Resume.");
 if(!why.length)why.push("There is not enough directly comparable recorded evidence for a strong conclusion. Start with the exact listing and your actual experience.");
 if(incomplete)why.push("The supplied opportunity description is incomplete or exceeded the reviewed scope. No overall evidence score or satisfied eligibility outcome is inferred; known documented mismatches remain visible.");
 else if(score===null)why.push("The evidence score is unavailable because the assessment does not meet the breadth or coverage floor. Unassessed criteria are never deducted.");
 const stageGuidance=opportunityStageGuidance(profileStage,weightProfile);
 const preparation=[],add=(title,reason,action,projectNames=[],sampleProject=null)=>{if(preparation.length<5&&!preparation.some(p=>p.title===title))preparation.push({title,reason,action,projectNames,sampleProject});};
 for(const r of [...blockingRows,...unknownRows,...eligibility.possibleUnknownRows])add("Confirm "+r.label,r.reason,"Read the stated condition, verify your actual value and ask the opportunity provider if equivalence or exceptions are unclear.");
 for(const state of ["CONFIRMED_GAP","DOCUMENTATION_GAP","PARTIAL_RECORDED","NOT_RECORDED","DOCUMENT_ONLY","REQUIRES_CONFIRMATION","UNKNOWN"])for(const r of [...req,...pref].filter(x=>x.evidenceStatus===state)){
  const term=r.terms.map(t=>t.label).join(r.relation==="OR"?" or ":" and ");
  const projectNames=[...new Set(r.terms.flatMap(t=>t.projectNames))].slice(0,3);
  const sampleProject=term&&["CONFIRMED_GAP","PARTIAL_RECORDED","NOT_RECORDED"].includes(r.evidenceStatus)?"Small "+(r.terms.find(t=>!t.recorded&&!t.project)?.label||r.terms[0].label)+" practice artifact":null;
  add(term?"Review "+term:"Clarify one listing condition",r.reason,r.preparation,projectNames,sampleProject);
 }
 if(!preparation.length)add(internship?"Prepare a small demonstrable example":"Prepare a truthful evidence example","Use your actual academic stage and recorded starting point; no ideal timeline or hiring outcome is inferred.",profileStage==="1st Year"?"Try a small coursework or practice task, document the result and explain what you learned.":"Choose one relevant task, explain your contribution and verify a real test or result.");
 return {valid:true,error:"",title:text(title,200),role:text(role,150),opportunityType:text(opportunityType,100),purpose:text(purpose,100),internship:internship===true,
  requirements,eligibility,dimensions,score,coverage,listingPartial:incomplete,coverageScope:incomplete?"Coverage of the visible supplied criteria only; listing completeness is unknown.":"Coverage of applicable recognized criteria in the supplied listing only.",scoreScope:"Weighted recorded evidence coverage; not employer eligibility, mastery, resume quality, or hiring probability.",
  availableWeight,applicableWeight,assessedCues:distinct,rankStatus,why,preparation,roleAlignment,profileStage,stageGuidance,weightProfile,resumeCoverage:document.coverage,
  limitations:["Only the pasted listing and caller-provided owner-scoped records were compared. Actual company policy, opening status and selection decisions are not verified.",...(incomplete?["The supplied listing is incomplete; the overall evidence score and satisfied eligibility are withheld."]:[]),"Unknown, conflicting and unsupported conditions remain manual. A missing recorded label does not establish missing ability.","Eligibility is separate and never contributes to or can be offset by the evidence score.","Supported evidence dimensions are renormalized by their weights; a score requires at least two dimensions, four distinct assessed cues, two assessed recorded skill groups, and 60% weighted coverage.","Weights depend only on the explicit opportunity category; compare scores within the same weight profile, not as universal hiring rankings."]};
}
/** Known mandatory failures sort after nonblocking evidence; unknown eligibility
 * is not treated as failure. Unscored results remain available, not fabricated. */
export function rankOpportunities(results){
 const entries=array(results).map((value,index)=>({value,index})),schemes=new Map();
 for(const {value} of entries){const id=value?.weightProfile?.id||"general";if(!schemes.has(id))schemes.set(id,schemes.size);}
 return entries.sort((a,b)=>{
  const x=a.value,y=b.value,blocked=v=>v?.eligibility?.blocking===true?1:0,scheme=v=>schemes.get(v?.weightProfile?.id||"general");
  return blocked(x)-blocked(y)||scheme(x)-scheme(y)||(Number.isFinite(y?.score)?y.score:-1)-(Number.isFinite(x?.score)?x.score:-1)||(y?.coverage||0)-(x?.coverage||0)||a.index-b.index;
 }).map(x=>x.value);
}
