import {negatedRequirement,preferenceWording} from "./requirementLanguage.js";
import {compareEligibility, EMPTY_ELIGIBILITY} from "./resumeAnalyzer.js";
import {journeyTextError} from "./journeyInputs.js";

export const LISTING_LIMIT=5000;
const normalize=v=>String(v??"").trim().replace(/\s+/g," ");
const key=v=>normalize(v).toLowerCase();
const headings=[
 ["required",/^(?:minimum|mandatory|required|essential|basic) (?:requirements|qualifications|criteria|skills)$|^(?:eligibility(?: criteria)?|requirements|required qualifications|must have)$/i],
 ["preferred",/^(?:preferred|desirable|optional) (?:requirements|qualifications|skills)$|^(?:nice to have|preferred)$/i],
 ["responsibilities",/^(?:responsibilities|role responsibilities|what you(?:'ll| will) do|job duties)$/i],
 ["submission",/^(?:how to apply|application instructions|submission(?: instructions| requirements)?|application process)$/i],
 ["jd",/^(?:about us|about the role|benefits|job description|overview|about the company)$/i],
];
const uncertain=/\b(?:unless|except|waiver|or equivalent|and\/or|may|might|subject to|typically|not required|not mandatory|not eligible|not accepted)\b/i;
/** Exact source lines retained. Only explicit headings and clear priority wording
 * classify a line. Unknown text stays unknown; never turn a company name into criteria. */
export function classifyOpportunity(text){
 const groups={required:[],preferred:[],responsibilities:[],submission:[],jd:[]},lines=[];
 if(journeyTextError(text,{max:LISTING_LIMIT,multiline:true})||!text.trim())return {groups,lines,limited:false};
 let current="jd",eligibilityHeading=false;
 for(const raw of text.split(/\r?\n/).slice(0,100)){
  const source=raw.trim().replace(/^\s*(?:[-•*]|\d+[.)])\s+/,"");
  if(!source)continue;
  const heading=headings.find(([,re])=>re.test(source.replace(/:$/,"").trim()));
  if(heading){current=heading[0];eligibilityHeading=/^eligibility/i.test(source);continue;}
  let kind=current;
  if(negatedRequirement.test(source))kind="jd";
  else if(preferenceWording.test(source)||/\b(?:not eligible|not accepted)\b/i.test(source))kind=eligibilityHeading||/\b(?:must|required|mandatory)\b/i.test(source)?"jd":"preferred";
  else if(/^(?:must(?: have| be)?|required\s*:|minimum\b|at least\b|maximum\b|at most\b|no more than\b|no (?:active|pending) backlogs?\b|mandatory\b|eligibility\s*:)/i.test(source)||/\b(?:is required|are required|must have|must be|must graduate|must hold)\b/i.test(source))kind="required";
  else if(/^(?:submit|upload|send|include your|apply(?: through| by))\b/i.test(source))kind="submission";
  if(uncertain.test(source)&&kind==="required")kind="jd";
  groups[kind].push(source);lines.push({kind,source,eligibilityHeading});
 }
 return {groups,lines,limited:text.split(/\r?\n/).length>100};
}
function unique(values){return [...new Map(values.filter(Boolean).map(v=>[key(v),normalize(v)])).values()];}
const criteriaFields={batches:["Graduation batch","actualBatch"],cgpaMin:["Academic score / CGPA","cgpaActual"],degrees:["Degree","actualDegree"],branches:["Branch / field","actualBranch"],experienceMin:["Relevant experience","experienceActual"],backlogs:["Active backlogs","actualBacklogs"],availability:["Availability","actualAvailability"],teamSize:["Team size","actualTeamSize"],studentStatus:["Student status","actualStudentStatus"],certification:["Certification","actualCertification"]};
function alternatives(value){return unique(value.split(/\s*(?:,|;|\bor\b)\s*/i));}
function degreeLabels(value){return unique([...value.matchAll(/\b(?:B\.?\s?Tech|B\.?\s?E\.?|B\.?\s?Sc|BCA|M\.?\s?Tech|M\.?\s?Sc|MCA|MBA|Ph\.?\s?D)\b/gi)].map(m=>m[0]));}
const canonicalDegree=v=>key(v).replace(/[.\s]/g,"");
const knownBranch=/^(?:CSE|CS|IT|ECE|EEE|EE|ME|CE|Computer Science(?: and Engineering)?|Information Technology|Electronics(?: and Communication Engineering)?|Electrical(?: and Electronics Engineering)?|Mechanical(?: Engineering)?|Civil(?: Engineering)?|Chemical(?: Engineering)?|Aerospace(?: Engineering)?|Biotechnology|Mathematics|Physics|Statistics|Data Science|Artificial Intelligence)$/i;
/** Only bounded, explicit, closed-list academic or numeric cues are comparable.
 * All other requirements remain visible for manual review. */
export function documentedCriteria(lines){
 const items=[];
 for(const {source,kind,eligibilityHeading,provenance} of lines){
  if(kind!=="required"||negatedRequirement.test(source)||preferenceWording.test(source)){if((kind==="jd"||kind==="required")&&(eligibilityHeading||/\b(?:eligib|graduat|batch|degree|branch|cgpa|gpa|years? of experience|work authorization|authorized to work|citizenship|backlogs?|availability|certif|team size|enrolled|student status)\w*/i.test(source)))items.push({field:"manual",label:"Unclassified possible eligibility condition",possible:true,value:source,source,provenance,mandatory:false});continue;}
  let found=false;
  const add=(field,value,scale="")=>{found=true;items.push({field,label:criteriaFields[field][0],actualField:criteriaFields[field][1],value,scale,source,provenance,mandatory:true});};
  const statement=source.replace(/^(?:eligibility|required|mandatory)\s*:\s*/i,"").replace(/^(?:applicants?|candidates?|students?)\s+/i,"");
  const batch=statement.match(/^(?:(?:eligible|allowed)\s+)?(?:graduation(?: year| batch)?|batch|graduating class)\s*[:=-]?\s*((?:(?:19\d{2}|20\d{2}|2100))(?:\s*(?:,|or)\s*(?:19\d{2}|20\d{2}|2100))*)\s*\.?$/i)
    ||statement.match(/^(?:must (?:be )?)?(?:graduat(?:e|ing) (?:in|by)|graduation year\s+must be)\s+((?:19\d{2}|20\d{2}|2100)(?:\s+or\s+(?:19\d{2}|20\d{2}|2100))*)\s*\.?$/i);
  if(batch&&!/\bby\b/i.test(source))add("batches",alternatives(batch[1]).join(", "));
  const score=statement.match(/^(?:minimum\s+|at least\s+|required\s+)?(?:academic score|CGPA|GPA)\s*(?:of\s+|minimum\s+|at least\s+|>=\s*|:\s*)?(\d+(?:\.\d{1,3})?)\s*(?:\/\s*(\d{1,3})|(?:out of|on a?\s*)\s*(\d{1,3})(?:[- ]point scale)?)?\s*\.?$/i)
    ||source.match(/^(?:minimum|at least)\s+(\d+(?:\.\d{1,3})?)\s*(?:\/\s*(\d{1,3})|(?:out of|on a?\s*)\s*(\d{1,3})(?:[- ]point scale)?)?\s*(?:CGPA|GPA)\s*\.?$/i);
  if(score)add("cgpaMin",score[1],score[2]||score[3]||"");
  const percentage=statement.match(/^(?:minimum|at least)\s+(\d+(?:\.\d{1,3})?)\s*%\s*(?:marks|academic score|aggregate)?\s*\.?$/i)||statement.match(/^(?:minimum\s+)?(?:percentage|aggregate marks)\s*:?\s*(\d+(?:\.\d{1,3})?)\s*%\s*\.?$/i);
  if(percentage)add("cgpaMin",percentage[1],"100");
  const degree=statement.match(/^(?:(?:eligible|allowed|required)\s+)?degrees?\s*:\s*(.+)$/i)||statement.match(/^must hold (?:a |an )?(.+?) degree\.?$/i);
  if(degree){const parts=alternatives(degree[1]);if(parts.length&&parts.every(v=>degreeLabels(v).length===1&&canonicalDegree(v)===canonicalDegree(degreeLabels(v)[0])))add("degrees",parts.join(", "));}
  const branch=statement.match(/^(?:(?:eligible|allowed|required)\s+)?(?:branches?|fields? of study)\s*:\s*(.+)$/i);
  if(branch){const parts=alternatives(branch[1]);if(parts.length&&parts.every(v=>knownBranch.test(v)))add("branches",parts.join(", "));}
  const exp=statement.match(/^(?:minimum|at least)\s+(\d+(?:\.\d{1,3})?)\s*\+?\s*years?\s+(?:of\s+)?(?:relevant\s+)?experience\s*\.?$/i)||source.match(/^(\d+(?:\.\d{1,3})?)\+\s*years?\s+(?:of\s+)?(?:relevant\s+)?experience\s*(?:required)?\.?$/i);
  if(exp)add("experienceMin",exp[1]);
  const backlog=statement.match(/^(?:maximum|at most|no more than)\s+(\d{1,2})\s+(?:active\s+)?backlogs?\s*\.?$/i);
  if(/^no (?:active|pending) backlogs?\.?$/i.test(statement))add("backlogs","0");
  else if(backlog)add("backlogs",backlog[1]);
  const avail=statement.match(/^(?:minimum\s+availability\s*:?\s*|available (?:for )?at least\s+|must be available for at least\s+)(\d+(?:\.\d{1,2})?)\s*(months?|weeks?|hours? per week)\s*\.?$/i);
  if(avail)add("availability",avail[1],key(avail[2]).replace(/^(month|week|hour)(?:s)?(?= |$)/,"$1"));
  const team=statement.match(/^team size\s*:\s*(\d{1,2})(?:\s*(?:to|–|-)\s*(\d{1,2}))?\s*\.?$/i);
  if(team)add("teamSize",team[1]+(team[2]?"–"+team[2]:""));
  if(/^(?:must be (?:an? )?(?:currently )?enrolled student|student status\s*:\s*(?:currently )?enrolled)\.?$/i.test(statement))add("studentStatus","Enrolled");
  const cert=statement.match(/^(?:required certification|certification required|certification)\s*:\s*(.{1,100})$/i);
  if(cert&&!/\b(?:or|and|either|equivalent)\b/i.test(cert[1]))add("certification",cert[1]);
  if(!found&&(eligibilityHeading||/\b(?:eligib|graduat|batch|degree|branch|cgpa|gpa|years? of experience|years? experience|work authorization|authorized to work|citizenship|residen|age limit|backlogs?|enrolled|availability|full.time|part.time|visa|location|certif|team size|student status|portfolio|participation)\w*/i.test(source)))items.push({field:"manual",label:"Other eligibility condition",value:source,source,provenance,mandatory:true});
 }
 // Different conditions of the same type are not silently intersected or unioned.
 return [...new Map(items.map(item=>[item.field+"|"+key(item.source),item])).values()].slice(0,24).map((row,i)=>({...row,id:"condition-"+i,conflict:row.field!=="manual"&&items.some(other=>other.field===row.field&&(key(other.value)!==key(row.value)||other.scale!==row.scale))}));
}
/** The Create Resume handoff joins the education entry's editable fields with
 * " · ". Recover explicit labelled education facts without interpreting an
 * unlabeled degree/title or splitting arbitrary project/reference text. A blank
 * boundary and recognized section headings end the education block. */
function originalCandidateLines(text){
 const lines=[];let education=false;
 const educationHeading=/^(?:education|academic background|academic qualifications|educational qualifications|educational background|academics|qualifications)\s*:?$/i;
 const otherHeading=/^(?:summary|professional summary|profile|objective|career objective|contact|contact information|skills|technical skills|technical competencies|technologies|projects|personal projects|academic projects|selected projects|experience|work experience|internships?|employment|research|coursework|publications|presentations|certifications?|achievements|awards|honou?rs|activities|leadership|volunteering|hackathons?|competitions?|languages|references|additional information|other|interests|portfolio)\s*:?$/i;
 const labelledEducation=/^(?:(?:expected graduation(?: year)?|graduation year|graduation batch)\s*[:=-]|(?:degree|branch|field of study|percentage|aggregate marks)\s*[:=-]|(?:CGPA|GPA|academic score)\s*[:=-])/i;
 for(const raw of text.split(/\r?\n/)){
  const line=raw.trim();
  if(!line){education=false;continue;}
  if(educationHeading.test(line)){education=true;continue;}
  if(otherHeading.test(line)){education=false;continue;}
  lines.push(raw);
  if(education&&/\s+·\s+/u.test(line)){
   // Each candidate still must satisfy the existing exact labelled-value parser.
   for(const segment of line.split(/\s+·\s+/u).map(value=>value.trim()))if(labelledEducation.test(segment))lines.push(segment);
  }
 }
 return lines;
}
export function candidateEvidence(original,profile,own,additional="",document=""){
 const text=String(original||"").slice(0,12000);
 const values={actualBatch:[],cgpaActual:[],actualDegree:[],actualBranch:[],experienceActual:[],actualBacklogs:[],actualAvailability:[],actualTeamSize:[],actualStudentStatus:[],actualCertification:[]};
 const add=(field,value,source,scale="")=>{if(value)values[field].push({value:String(value),scale,source});};
 if(own&&profile){if(Number.isInteger(profile.graduationYear)&&profile.graduationYear>=1900&&profile.graduationYear<=2100)add("actualBatch",profile.graduationYear,"Recorded profile");if(typeof profile.branch==="string")add("actualBranch",profile.branch,"Recorded profile");if(typeof profile.degree==="string")add("actualDegree",profile.degree,"Recorded profile");}
 for(const [raw,source] of [...originalCandidateLines(text).map(line=>[line,"Original Resume text"]),...String(additional||"").slice(0,1000).split(/\r?\n/).map(line=>[line,"Additional applicant information"]),...String(document||"").slice(0,4000).split(/\r?\n/).map(line=>[line,"Supporting candidate document (user supplied)"])]){
  const line=raw.trim();
  let m=line.match(/^(?:expected graduation(?: year)?|graduation year|graduation batch)\s*[:=-]\s*((?:19\d{2}|20\d{2}|2100))\s*$/i);
  if(m)add("actualBatch",m[1],source);
  m=line.match(/^(?:CGPA|GPA|academic score)\s*[:=-]?\s*(\d+(?:\.\d{1,3})?)\s*(?:\/\s*(\d{1,3})|(?:out of|on a?\s*)\s*(\d{1,3})(?:[- ]point scale)?)?\s*$/i);
  if(m)add("cgpaActual",m[1],source,m[2]||m[3]||"");
  const percent=line.match(/^(?:percentage|aggregate marks)\s*[:=-]\s*(\d+(?:\.\d{1,3})?)\s*%\s*$/i);
  if(percent)add("cgpaActual",percent[1],source,"100");
  m=line.match(/^degree\s*:\s*(.+)$/i);
  if(m&&degreeLabels(m[1]).length===1&&canonicalDegree(m[1])===canonicalDegree(degreeLabels(m[1])[0]))add("actualDegree",m[1],source);
  m=line.match(/^(?:branch|field of study)\s*:\s*(.+)$/i);
  if(m&&knownBranch.test(m[1]))add("actualBranch",m[1],source);
  m=line.match(/^relevant experience\s*:\s*(\d+(?:\.\d{1,3})?)\s*years?\s*$/i);
  if(m)add("experienceActual",m[1],source);
  m=line.match(/^(?:active|pending) backlogs?\s*:\s*(\d{1,2})\s*$/i);if(m)add("actualBacklogs",m[1],source);
  if(/^no (?:active|pending) backlogs?\.?$/i.test(line))add("actualBacklogs","0",source);
  m=line.match(/^availability\s*:\s*(\d+(?:\.\d{1,2})?)\s*(months?|weeks?|hours? per week)\s*$/i);if(m)add("actualAvailability",m[1],source,key(m[2]).replace(/^(month|week|hour)(?:s)?(?= |$)/,"$1"));
  m=line.match(/^team size\s*:\s*(\d{1,2})\s*$/i);if(m)add("actualTeamSize",m[1],source);
  m=line.match(/^student status\s*:\s*(enrolled|not enrolled)\s*$/i);if(m)add("actualStudentStatus",m[1],source);
  m=line.match(/^certification\s*:\s*(.{1,100})$/i);if(m)add("actualCertification",m[1],source);
 }
 return values;
}
export const REQUIREMENT_CATEGORIES={required:"Mandatory",preferred:"Preferred",responsibilities:"Responsibilities",eligibility:"Eligibility",submission:"Submission instructions",jd:"Unclassified"};
/** One bounded, source-preserving model shared by the correction UI, the literal
 * requirements comparison, submission checklist and eligibility engine. */
export function requirementReview(context){
 const rows=[];let limited=false;
 const collect=(text,origin,provenance,forcedKind)=>{
  if(!text?.trim())return;
  const parsed=forcedKind?{lines:text.split(/\r?\n/).filter(Boolean).map(source=>({source:source.trim(),kind:forcedKind})),limited:false}:classifyOpportunity(text);
  limited||=parsed.limited;
  parsed.lines.slice(0,100).forEach((row,i)=>{
   const id=origin+"-"+i;
   const recognized=row.kind==="required"&&(row.eligibilityHeading||documentedCriteria([row]).some(item=>item.field!=="manual"));
   const kind=recognized||origin==="legacy-extra"&&row.kind==="jd"&&!uncertain.test(row.source)?"eligibility":row.kind,edit=context.requirementEdits?.[id];
   rows.push({...row,id,origin,provenance,original:row.source,kind:edit?.kind&&Object.hasOwn(REQUIREMENT_CATEGORIES,edit.kind)?edit.kind:kind,source:typeof edit?.text==="string"?edit.text:row.source,removed:edit?.removed===true,corrected:!!edit});
  });
 };
 collect(context.jd,"listing",context.jdSource==="document"?"Uploaded opportunity document (user supplied)":"Pasted opportunity listing (user supplied)");
 collect(context.documentText,"document","Uploaded opportunity document (user supplied)");
 collect(context.additional,"legacy-extra","Carried additional requirements");
 for(const kind of ["required","preferred","responsibilities","submission"])collect(context[kind],"legacy-"+kind,"Carried user-classified requirement",kind);
 for(const [i,entry] of (Array.isArray(context.requirementAdditions)?context.requirementAdditions:[]).slice(0,20).entries()){
  const id="added-"+i,edit=context.requirementEdits?.[id];
  if(typeof entry.text!=="string"||!Object.hasOwn(REQUIREMENT_CATEGORIES,entry.kind))continue;
  rows.push({id,origin:"added",provenance:"User-added documented requirement",original:entry.text,source:typeof edit?.text==="string"?edit.text:entry.text,kind:edit?.kind&&Object.hasOwn(REQUIREMENT_CATEGORIES,edit.kind)?edit.kind:entry.kind,removed:edit?.removed===true,corrected:!!edit});
 }
 return {rows:rows.slice(0,100),limited:limited||rows.length>100};
}
export function opportunityContext(context){
 const review=requirementReview(context),lines=review.rows.filter(row=>!row.removed&&row.source.trim()&&!journeyTextError(row.source,{max:LISTING_LIMIT,multiline:true}));
 const map={required:"Mandatory",eligibility:"Mandatory",preferred:"Preferred",responsibilities:"Responsibility"};
 return {...context,jd:"",required:"",preferred:"",responsibilities:"",classificationLimited:review.limited,classified:lines.filter(row=>map[row.kind]).map(row=>({kind:map[row.kind],source:row.source})),submission:lines.filter(row=>row.kind==="submission").map(row=>row.source).join("\n")};
}
const numeric=(value,max)=>/^\d+(?:\.\d{1,3})?$/.test(String(value))&&Number(value)<=max?Number(value):null;
function compareDynamic(item,criterion,actual,scale,actualScale){
 const unknown={status:"REQUIRES_CONFIRMATION",reason:"Confirm the missing or incomparable applicant value. No conversion or qualification is inferred."};
 const verdict=(ok,reason)=>({status:ok?"SATISFIED":"NOT_SATISFIED",reason});
 if(!actual.trim())return {status:"UNKNOWN",reason:"Applicant information is unavailable; provide it or skip."};
 if(item.field==="cgpaMin"){
  const max=numeric(scale,1000),actualMax=numeric(actualScale,1000);
  if(max===null||max<=0||actualMax!==max)return unknown;
  const min=numeric(criterion,max),score=numeric(actual,max);return min===null||score===null?unknown:verdict(score>=min,"Explicit numeric scores compared on the same recorded scale; no conversion.");
 }
 if(["backlogs","availability","teamSize"].includes(item.field)){
  const bound=item.field==="availability"?1000:100;const n=numeric(actual,bound),limit=numeric(criterion,bound);
  if(n===null)return unknown;
  if(item.field==="availability"){if(!["month","week","hour per week"].includes(scale)||scale!==actualScale||limit===null)return unknown;return verdict(n>=limit,"Compared explicit availability in the same unit.");}
  if(item.field==="backlogs")return Number.isInteger(n)&&Number.isInteger(limit)&&limit!==null?verdict(n<=limit,"Compared documented maximum active backlogs.") : unknown;
  const range=criterion.match(/^(\d{1,2})(?:[–-](\d{1,2}))?$/);if(!range||!Number.isInteger(n)||n<1||Number(range[1])<1||Number(range[2]||range[1])<Number(range[1]))return unknown;
  return verdict(n>=Number(range[1])&&n<=Number(range[2]||range[1]),"Compared the documented team size range.");
 }
 if(item.field==="studentStatus"){if(!["enrolled","not enrolled"].includes(key(actual))||key(criterion)!=="enrolled")return unknown;return verdict(key(actual)==="enrolled","Compared explicitly recorded student status.");}
 if(item.field==="certification")return key(actual)===key(criterion)?verdict(true,"Exact self-reported credential label; confirm issuer, validity and equivalence with the provider."):unknown;
 const v={...EMPTY_ELIGIBILITY,confirmedCriteria:true,confirmedActual:true,[item.field]:criterion,[item.actualField]:actual,requiredScale:scale,actualScale};
 return compareEligibility(v).rows[0]||unknown;
}
export function eligibilityReview(context,original,profile,own,overrides={},additionalCandidate="",candidateDocument=""){
 const review=requirementReview(context);
 const items=documentedCriteria([...review.rows.filter(row=>!row.removed&&(!context.ignoreUnclassified||row.kind!=="jd")&&row.source.trim()&&!journeyTextError(row.source,{max:LISTING_LIMIT,multiline:true})).map(row=>({...row,kind:row.kind==="eligibility"?"required":row.kind,eligibilityHeading:row.kind==="eligibility"||row.eligibilityHeading,provenance:row.provenance+(row.corrected?" · Applicant-corrected":"")})),...String(context.resultCriteria||"").split(/\r?\n/).filter(Boolean).map(source=>({kind:/\b(?:preferred|optional|nice to have)\b/i.test(source)?"preferred":uncertain.test(source)?"jd":"required",source,eligibilityHeading:true,provenance:"User-added documented criterion in results"}))]);
 const legacy=context.eligibility||{};
 for(const [field,[label,actualField]] of Object.entries(criteriaFields)){
  if(typeof legacy[field]!=="string"||!legacy[field].trim())continue;
  const scale=field==="cgpaMin"?(legacy.requiredScale||""):"",legacyActual=legacy.confirmedActual?legacy[actualField]||"":"",legacyScale=legacy.confirmedActual?legacy.actualScale||"":"";
  const same=items.find(item=>item.field===field&&key(item.value)===key(legacy[field])&&item.scale===scale);
  if(same){same.legacyActual=legacyActual;same.legacyScale=legacyScale;continue;}
  items.push({id:"legacy-"+field,field,label,actualField,value:legacy[field],scale,source:legacy[field],provenance:"Carried Resume Analysis criteria",mandatory:legacy.confirmedCriteria===true,legacy:true,legacyActual,legacyScale,conflict:!legacy.confirmedCriteria});
 }
 const evidence=candidateEvidence(original,profile,own,additionalCandidate,candidateDocument);
 const rows=items.filter(item=>!overrides[item.id]?.removed).map(item=>{
  const manual=overrides[item.id],candidates=[...(evidence[item.actualField]||[])];
  if(item.legacyActual)candidates.push({value:item.legacyActual,scale:item.field==="cgpaMin"?item.legacyScale:"",source:"Confirmed Resume Analysis context"});
  if(item.field==="certification"){const exact=candidates.filter(c=>key(c.value)===key(item.value));if(exact.length)candidates.splice(0,candidates.length,...exact);}
  const distinct=unique(candidates.map(c=>c.value+"|"+c.scale)),conflict=distinct.length>1;
  const actual=manual?.actual!==undefined?manual.actual:conflict?"":candidates[0]?.value||"";
  const actualScale=manual?.actualScale!==undefined?manual.actualScale:conflict?"":candidates[0]?.scale||"";
  const criterion=manual?.criterion!==undefined?manual.criterion:item.value,scale=manual?.scale!==undefined?manual.scale:item.scale;
  const confirmed=manual?.confirmed===true,mandatory=item.mandatory||confirmed&&manual?.mandatory===true;
  const base={...item,mandatory,corrected:manual?.criterion!==undefined||manual?.scale!==undefined,value:criterion,scale,actual,actualScale,candidates,confirmed,manualStatus:manual?.manualStatus||"",skipped:manual?.skipped===true};
  if(base.skipped)return {...base,status:"UNKNOWN",reason:"Clarification skipped; no eligibility outcome inferred."};
  if(item.field==="manual"){
   const status=confirmed&&criterion.trim()&&actual.trim()&&!journeyTextError(criterion,{max:300})&&!journeyTextError(actual,{max:300})&&["SATISFIED","NOT_SATISFIED","PARTIALLY_DEMONSTRATED","NOT_APPLICABLE"].includes(manual.manualStatus)?manual.manualStatus:"REQUIRES_CONFIRMATION";
   return {...base,status,reason:status==="REQUIRES_CONFIRMATION"?"Confirm the documented condition and actual applicant information, or skip.":"Applicant-confirmed interpretation, not independently verified."};
  }
  const comparison=compareDynamic(item,criterion,actual,scale,actualScale);
  const requires=(item.conflict||conflict||manual&&!confirmed||["degrees","branches"].includes(item.field)&&comparison.status==="NOT_SATISFIED")&&!confirmed;
  return {...base,status:requires?"REQUIRES_CONFIRMATION":comparison.status||"UNKNOWN",reason:requires?"Confirm the conflicting or edited criterion and applicant value.":comparison.reason||"Not enough confirmed information."};
 });
 const mandatory=rows.filter(r=>r.mandatory&&r.status!=="NOT_APPLICABLE");
 const possibleUnknownRows=rows.filter(r=>r.possible&&!r.mandatory&&!["SATISFIED","NOT_APPLICABLE"].includes(r.status));
 const omitted=items.filter(item=>overrides[item.id]?.removed).length;
 const limited=items.length>=24||review.limited;
 return {rows,limited,omitted,possibleUnknownRows,status:mandatory.some(r=>r.status==="NOT_SATISFIED")?"NOT_SATISFIED":!limited&&!omitted&&!possibleUnknownRows.length&&mandatory.length&&mandatory.every(r=>r.status==="SATISFIED")?"SATISFIED":"UNKNOWN"};
}
export function opportunityLinkError(value){
 if(!String(value||"").trim())return "";
 try{const url=new URL(value);return url.protocol==="https:"&&!url.username&&!url.password&&url.hostname.includes(".")&&!/[\s\p{Cc}\p{Cf}]/u.test(value)&&value.length<=500?"":"Enter a valid HTTPS opportunity link.";}catch{return "Enter a valid HTTPS opportunity link.";}
}
