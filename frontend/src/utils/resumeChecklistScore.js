import {SKILL_CATALOG} from "./skillSuggestions.js";
import {branchExample} from "./resumeContext.js";
const normalize=value=>typeof value==="string"?value.normalize("NFKC").trim().toLowerCase().replace(/\s+/gu," "):"";
const safeTerm=value=>typeof value==="string"&&value.trim().length>=2&&value.length<=80&&/\p{L}/u.test(value)&&!/[()/|,;\p{Cc}\p{Cf}]|\b(?:or|and)\b/iu.test(value)&&!["go","backend framework","frontend framework","programming language","backend language","mobile language","mobile platform","data language"].includes(normalize(value));
const approved=new Set(SKILL_CATALOG.filter(safeTerm).map(normalize));
const rows=value=>Array.isArray(value)?value:[];
// The existing backend aliases vendor/tool-specific labels to broad concepts.
// Do not score or claim an individual vendor label merely from that broad cue.
const broadAliases=new Set(["mysql","postgresql","sqlite","aws","azure","google cloud","power bi","tableau","excel","unit testing","bash",".net","computer networks"]);

/** Contextual rubric-label coverage only, not a judgement of a student's skill.
 * Only backend-reviewed, unambiguous and deduplicated term evidence contributes.
 * Unknown/conflicting, preferred/unlabelled listing terms alone, optional headings,
 * manual checks and extraction metrics never contribute to a numeric score. */
export function resumeChecklistScore(view,{requiredProvided=false}={}){
 const m=view?.metrics,context=view?.contextModel,checks=rows(view?.checks);
 const usable=checks.some(c=>c.id==="usable_text"&&c.status==="OBSERVED");
 const full=!!view?.ready&&!view.legacy&&!view.partial&&usable&&Number.isInteger(m?.pageCount)&&m.pageCount>0&&m.pageCount<=10&&m.pagesWithUsableText===m.pageCount&&Number.isInteger(m?.extractedCharacters)&&m.extractedCharacters>=200&&Number.isInteger(m?.nonblankLines)&&m.nonblankLines>=6;
 const observed=new Map(),candidates=new Map();
 function record(label,hit){
  if(!safeTerm(label))return;
  const key=normalize(label),old=observed.get(key);
  if(old===undefined)observed.set(key,hit);else if(old!==hit)observed.set(key,null);
 }
 function select(label,source){
  if(!safeTerm(label))return;
  const key=normalize(label),existing=candidates.get(key)||{label:label.trim(),sources:[]};
  if(!existing.sources.includes(source))existing.sources.push(source);
  candidates.set(key,existing);
 }
 const rolePairs=view?.roleKnown?[[view?.roleFound,true],[view?.roleMissing,false]]:[],profilePairs=context?.personal?[[view?.profileFound,true],[view?.profileMissing,false]]:[];
 if(view?.catalogEvidence){
  for(const term of view.catalogEvidence.terms||[])if(term.status==="OBSERVED"||term.status==="NOT_DETECTED")record(term.label,term.status==="OBSERVED");
 }else for(const [terms,hit] of [...rolePairs,...profilePairs])for(const term of rows(terms))record(term,hit);
 if(view?.roleKnown)for(const [terms] of rolePairs)for(const term of rows(terms))select(term,"Reviewed role label");
 for(const [terms] of profilePairs)for(const term of rows(terms))if(approved.has(normalize(term)))select(term,"Recorded practiced skill");
 for(const term of rows(context?.terms)){
  if(!approved.has(normalize(term?.term)))continue;
  if(term.kind==="required")select(term.term,"User-marked required term");
  if(term.practice==="recorded")select(term.term,"Recorded practiced skill");
  if(term.practice==="described")select(term.term,"Described as practiced");
 }
 const terms=[...candidates].map(([key,item])=>{
  const value=observed.get(key);
  return {...item,status:broadAliases.has(key)?"unknown":value===true?"found":value===false&&full?"not_detected":"unknown"};
 });
 const practiced=t=>t.sources.some(s=>s==="Recorded practiced skill"||s==="Described as practiced");
 const required=requiredProvided||terms.some(t=>t.sources.includes("User-marked required term"));
 const scope=required?"User-marked required terms":"Recorded or described practiced skills";
 const relevant=terms.filter(t=>required?t.sources.includes("User-marked required term"):practiced(t));
 const found=relevant.filter(t=>t.status==="found"),missing=relevant.filter(t=>t.status==="not_detected"),unknown=relevant.filter(t=>t.status==="unknown");
 const assessed=found.length+missing.length,adequateCoverage=assessed>=4&&assessed*3>=relevant.length*2,available=full&&adequateCoverage;
 const roleTerms=terms.filter(t=>t.sources.includes("Reviewed role label"));
 return {available,score:available?Math.round(found.length/assessed*100):null,assessed,found,missing,unknown,terms:relevant,full,scope,roleTerms,insightsFound:terms.filter(t=>t.status==="found"),insightsMissing:terms.filter(t=>t.status==="not_detected"),
  reason:!full?"A complete readable PDF and enough extracted text are needed for numeric term coverage.":!adequateCoverage?"At least four distinct applicable labels and two-thirds of recognized labels must be assessed. Continue with qualitative feedback or provide more reviewable context.":""};
}

export function resumeReviewDimensions(view){
 const score=resumeChecklistScore(view),checks=new Map(rows(view?.checks).map(c=>[c.id,c.status])),m=view?.metrics;
 const educationIds=["degree","institution","education_dates"];
 const knownStudent=["First year","Second year","Third year","Final year"].includes(view?.stage?.label);
 const education=score.full&&knownStudent&&educationIds.every(id=>["OBSERVED","NOT_DETECTED"].includes(checks.get(id)))?{
  found:educationIds.filter(id=>checks.get(id)==="OBSERVED").length,assessed:educationIds.length}:null;
 const extraction=Number.isInteger(m?.pageCount)&&m.pageCount>=1&&m.pageCount<=10&&Number.isInteger(m?.pagesWithUsableText)&&m.pagesWithUsableText>=0&&m.pagesWithUsableText<=m.pageCount?{found:m.pagesWithUsableText,assessed:m.pageCount}:null;
 return {education,extraction};
}

/** Overall evidence coverage exists only with meaningful independent scope.
 * These are document text cue groups, not an assessment of actual qualifications.
 */
export function overallResumeChecklist(view,contextScore=resumeChecklistScore(view)){
 const checks=new Map(rows(view?.checks).map(c=>[c.id,c.status]));
 const dimensions=resumeReviewDimensions(view),student=["First year","Second year","Third year","Final year"].includes(view?.stage?.label);
 const definitions=[...(student?[["degree","Degree wording"],["institution","Institution wording"],["education_dates","Education date wording"]]:[]),["email","Email-shaped contact cue"],["skills","Recognized skills heading"]];
 const document=definitions.map(([id,label])=>({id,label,status:checks.get(id)==="OBSERVED"?"found":checks.get(id)==="NOT_DETECTED"?"not_detected":"unknown"}));
 const assessedDoc=document.filter(x=>x.status!=="unknown"),foundDoc=assessedDoc.filter(x=>x.status==="found");
 const independent=assessedDoc.some(c=>c.id==="email"||c.id==="skills");
 const assessed=contextScore.assessed+assessedDoc.length,found=contextScore.found.length+foundDoc.length;
 const available=contextScore.available&&!!dimensions.education&&independent&&assessed>=8;
 const reason=!contextScore.available?"A supported contextual term score is required.":!dimensions.education?"Known student-stage education cues must all be assessed for a combined score.":!independent?"At least one independent contact or skills-organization cue must also be assessed.":assessed<8?"At least eight distinct applicable cues must be assessed.":"";
 return {available,score:available?Math.round(found/assessed*100):null,assessed,found,document,unknown:document.filter(c=>c.status==="unknown").length,reason};
}

/** Useful mentor-style highlights without pretending headings or email prove strength. */
export function usefulResumeHighlights(view,score=resumeChecklistScore(view)){
 const result=[],checks=new Map(rows(view?.checks).map(c=>[c.id,c.status]));
 const found=score.insightsFound;
 const practiced=found.filter(t=>t.sources.some(s=>s==="Recorded practiced skill"||s==="Described as practiced"));
 const required=found.filter(t=>t.sources.includes("User-marked required term"));
 const role=found.filter(t=>t.sources.includes("Reviewed role label"));
 const list=items=>items.slice(0,5).map(t=>t.label).join(", ");
 if(required.length)result.push({label:"Relevant terms from your requirements",detail:list(required)+". These reviewed label or alias cues appear in the extracted evidence; verify the actual requirements and your own examples."});
 if(practiced.length)result.push({label:"Practiced-skill wording detected",detail:list(practiced)+". Pair each relevant skill with an actual example you can explain."});
 const remaining=role.filter(t=>!practiced.includes(t)&&!required.includes(t));
 if(remaining.length)result.push({label:"Role-related terms detected",detail:list(remaining)+". Some rubric labels may match aliases; describe how you applied them, not just the names."});
 if(checks.get("action_wording")==="OBSERVED"&&checks.get("result_wording")==="OBSERVED"&&["projects","experience","coursework","research","lab","internships","part_time_work"].some(id=>checks.get(id)==="OBSERVED"))result.push({label:"A contribution story to build on",detail:"Action and possible outcome wording and a contribution-related section cue were detected in the document; their location or relationship was not assessed. Check that your actual task, method and real result are clear in the same entry."});
 return result.slice(0,3);
}
export function usefulResumeImprovements(view,score=resumeChecklistScore(view),role=""){
 const result=[],practiced=score.insightsMissing.filter(t=>t.sources.some(s=>s==="Recorded practiced skill"||s==="Described as practiced"));
 const required=score.insightsMissing.filter(t=>t.sources.includes("User-marked required term")&&!practiced.includes(t));
 const template=branchExample(view?.contextModel?.branch,role);
 if(practiced.length)result.push({label:"Connect your practiced skills to evidence",detail:practiced.slice(0,4).map(t=>t.label).join(", ")+" were recorded or described but their reviewed labels were not detected. If relevant, link one to a real task.",example:template});
 if(required.length)result.push({label:"Verify the required terms",detail:required.slice(0,4).map(t=>t.label).join(", ")+" were marked required by you and not detected among reviewed labels. Confirm the actual listing and whether you can demonstrate them. Learn or practice first if needed.",example:template});
 if(result.length<3){
  for(const p of rows(view?.priorities)){
   if(result.length>=3)break;
   if(["email","education","graduation","listing-terms","profile-terms"].includes(p.id))continue;
   if(p.id==="role-terms"){
    if(!score.insightsMissing.length)continue;
    const roleTerms=score.insightsMissing.filter(t=>!practiced.includes(t)&&!required.includes(t)&&t.sources.includes("Reviewed role label"));
    if(!roleTerms.length)continue;
    result.push({label:"Connect relevant role wording",detail:roleTerms.slice(0,4).map(t=>t.label).join(", ")+" were not detected among reviewed labels. Add only terms you truly used and can support.",example:template});continue;
   }
   result.push({label:p.label,detail:p.action,example:p.example});
  }
 }
 if(!result.length)result.push({label:"Make one contribution easy to understand",detail:"Choose real coursework, a project, research or work you did. Describe what you personally did and the result or limitation you observed.",example:template});
 return result;
}
