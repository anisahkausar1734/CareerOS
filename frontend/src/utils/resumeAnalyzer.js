import {negatedRequirement,preferenceWording} from "./requirementLanguage.js";
import {SKILL_CATALOG} from "./skillSuggestions.js";
import {skillDirections,practiceTask} from "./skillDevelopment.js";
import {journeyTextError} from "./journeyInputs.js";

const key=value=>typeof value==="string"?value.normalize("NFKC").trim().toLowerCase().replace(/\s+/gu," "):"";
const safe=value=>typeof value==="string"&&value.length<=80&&value.trim().length>=2&&!/[\p{Cc}\p{Cf}\p{Cs}]/u.test(value)&&!["go","c","r"].includes(key(value));
const extra=["Relational databases","DSA","Testing","Authentication","Authorization","System design","Cloud fundamentals","Data preprocessing","Model evaluation","Feature engineering","Model deployment","Build & deployment","Responsive design","Web performance","OOP","Experimentation","Reproducibility","Spreadsheets","BI dashboards","Data quality","Data modeling","Data pipelines","Distributed data processing","Workflow orchestration","Networking","Automation scripting","Infrastructure as code","Observability","Security fundamentals","Threat modeling","Web security","Incident response","Cryptography fundamentals","Mobile UI","Mobile persistence","ASP.NET","Dart","Android","iOS","Flutter","React Native","REST API","JUnit","pytest","ETL","Terraform","Jenkins","GitHub Actions","Apache Spark","Apache Airflow","Vercel","Netlify","PowerShell","TCP/IP","OWASP"];
const labels=new Map([...SKILL_CATALOG,...extra].filter(safe).map(v=>[key(v),v]));
const array=value=>Array.isArray(value)?value:[];
const escape=value=>value.replace(/[.*+?^${}()|[\]\\]/g,"\\$&");
export function safeCatalogEvidence(raw){
 if(!raw||raw.version!=="literal-skills-v1"||!["COMPLETE","PARTIAL","UNKNOWN","UNAVAILABLE"].includes(raw.coverage)||!Array.isArray(raw.terms)||raw.terms.length>200)return null;
 const terms=new Map();
 for(const row of raw.terms){
  const label=labels.get(key(row?.label));
  if(!label||!["OBSERVED","NOT_DETECTED","NOT_ASSESSED"].includes(row?.status))continue;
  const status=row.status==="NOT_DETECTED"&&raw.coverage!=="COMPLETE"?"NOT_ASSESSED":row.status==="OBSERVED"&&raw.coverage==="UNAVAILABLE"?"NOT_ASSESSED":row.status;
  const k=key(label),old=terms.get(k);
  terms.set(k,{label,status:old&&old.status!==status?"NOT_ASSESSED":status});
 }
 return {version:"literal-skills-v1",coverage:raw.coverage,terms:[...terms.values()]};
}
export function literalResumeEvidence(data){
 const parsed=data?.status==="READY"?safeCatalogEvidence(data.catalogEvidence):null;
 const map=new Map((parsed?.terms||[]).map(row=>[key(row.label),row.status]));
 return {coverage:parsed?.coverage||"UNAVAILABLE",map,found:(parsed?.terms||[]).filter(row=>row.status==="OBSERVED").map(row=>row.label)};
}
function recognizedSpans(source){
 const text=key(source),matches=[];
 for(const [term,label] of [...labels,["react-native","React Native"],["react.js","React"],["nodejs","Node.js"],["express.js","Express"]]){
  const matcher=new RegExp("(?<![\\p{L}\\p{N}_+#.-])"+escape(term)+"(?![\\p{L}\\p{N}_+#]|[.-][\\p{L}\\p{N}])","gu");
  for(const match of text.matchAll(matcher))matches.push({label,key:key(label),start:match.index,end:match.index+match[0].length});
 }
 const selected=[];
 for(const match of matches.sort((a,b)=>b.end-b.start-(a.end-a.start)||a.start-b.start)){
  if(!selected.some(old=>match.start<old.end&&old.start<match.end))selected.push(match);
 }
 return selected.sort((a,b)=>a.start-b.start);
}
const ambiguous=/\b(?:not required|not necessary|preferred but not required|may|might|optional|nice to have|unless|except|without|not mandatory)\b/i;
const detailed=/\b(?:years?|months?|degree|graduat(?:ion|ed|e)|gpa|cgpa|certif(?:ication|ied)|experience|proficien(?:cy|t)|expert|minimum|at least|advanced|expertise|portfolio|demonstrat(?:e|ed)|knowledge of)\b/i;

function lineEntries(text,kind,max){
 if(journeyTextError(text,{max,multiline:true})||!text.trim())return [];
 return text.split(/\r?\n/u).map(line=>line.trim()).filter(Boolean).slice(0,24).map(source=>({source,kind}));
}
/** The user's explicit sections establish classification, not a company name or
 * guessed intent. Raw listing lines are uncertain unless copied into a category. */
export function analyzeListing(data,view,{jd="",required="",preferred="",responsibilities="",classified=[]}={}){
 const evidence=literalResumeEvidence(data),model=view?.contextModel;
 const recorded=new Set((model?.personal?array(model.profile?.skills):[]).map(key));
 const described=new Set(array(model?.described?.practiced).map(key));
 const project=new Set((model?.personal?array(model.selectedProject?.skills):[]).map(key));
 const entered=[...lineEntries(required,"Mandatory",1500),...lineEntries(preferred,"Preferred",1500),...lineEntries(responsibilities,"Responsibility",1500),...lineEntries(jd,"Unclassified",5000),...array(classified).filter(row=>["Mandatory","Preferred","Responsibility","Unclassified"].includes(row?.kind)&&typeof row.source==="string"&&!journeyTextError(row.source,{max:5000,multiline:true})).slice(0,100)];
 const rows=[],seen=new Set();
 const typed=new Map();
 for(const item of entered.filter(x=>x.kind!=="Unclassified")){
  const norm=key(item.source);
  const current=typed.get(norm)||new Set();current.add(item.kind);typed.set(norm,current);
 }
 for(const item of entered){
  const identity=key(item.source);
  if(seen.has(identity))continue;
  seen.add(identity);
  const kinds=typed.get(identity);
  const conflicting=kinds?.size>1;
  const kind=conflicting?"Needs clarification":(kinds?[...kinds][0]:item.kind);
  const spans=recognizedSpans(item.source),unique=[...new Map(spans.map(x=>[x.key,x])).values()];
  const terms=unique.slice(0,12).map(t=>({label:t.label,key:t.key,pdf:evidence.map.get(t.key)||"NOT_ASSESSED",recorded:recorded.has(t.key),described:described.has(t.key),project:project.has(t.key)}));
  const normalized=key(item.source);
  const separators=spans.slice(1).map((span,i)=>normalized.slice(spans[i].end,span.start).trim());
  const outsideRelation=spans.length>0&&/\b(?:or|and)\b/i.test(normalized.slice(0,spans[0].start)+" "+normalized.slice(spans.at(-1).end));
  const relation=outsideRelation?"uncertain":terms.length===1?"single":terms.length>1&&separators.every(part=>/^or$/i.test(part))?"OR":terms.length>1&&separators.every(part=>/^and$/i.test(part))?"AND":"uncertain";
  // A literal label's presence is not proof that a credential, experience,
  // proficiency, task, or numeric requirement is met.
  const needsManual=conflicting||kind==="Unclassified"||kind==="Responsibility"||ambiguous.test(item.source)||negatedRequirement.test(item.source)||kind==="Mandatory"&&preferenceWording.test(item.source)||detailed.test(item.source)||relation==="uncertain"||unique.length>12;
  const found=terms.filter(t=>t.pdf==="OBSERVED").length,unknown=terms.filter(t=>t.pdf==="NOT_ASSESSED").length;
  let pdf="Not assessed";
  if(terms.length){
   if(relation==="OR")pdf=found?"At least one alternative detected":unknown?"Alternatives partly not assessed":"No listed alternative detected";
   else if(relation==="AND")pdf=found===terms.length?"All listed labels detected":unknown?"Partly not assessed":found?"Some listed labels not detected":"No listed label detected";
   else if(relation==="single")pdf=found?"Label detected":unknown?"Not assessed":"Label not detected";
   else pdf="Relationship unclear; inspect labels";
  }
  rows.push({id:"requirement-"+rows.length,source:item.source,kind,relation,terms,pdf,needsManual,conflicting});
  if(rows.length===48)break;
 }
 return {rows,coverage:evidence.coverage,hasListing:[jd,required,preferred,responsibilities].some(v=>typeof v==="string"&&v.trim()),limited:entered.length>48};
}

export const EMPTY_ELIGIBILITY=Object.freeze({confirmedCriteria:false,confirmedActual:false,batches:"",actualBatch:"",cgpaMin:"",requiredScale:"10",cgpaActual:"",actualScale:"10",degrees:"",actualDegree:"",branches:"",actualBranch:"",experienceMin:"",experienceActual:""});
const validYear=v=>/^\d{4}$/.test(v)&&Number(v)>=1900&&Number(v)<=2200;
const num=(v,max)=>/^\d+(?:\.\d{1,3})?$/.test(v)&&Number(v)<=max?Number(v):null;
const values=value=>value.split(/[,;\n]/u).map(x=>x.trim()).filter(Boolean);
export function compareEligibility(input={}){
 const v={...EMPTY_ELIGIBILITY},rows=[];
 for(const field of Object.keys(v)){
  if(typeof v[field]==="boolean")v[field]=input?.[field]===true;
  else if(typeof input?.[field]==="string"&&input[field].length<=300)v[field]=input[field];
 }
 const confirmed=v.confirmedCriteria===true&&v.confirmedActual===true;
 const push=(label,criterion,actual,result,reason)=>rows.push({label,criterion,actual,status:confirmed?result:"UNKNOWN",reason:confirmed?reason:"Confirm the documented criteria and actual applicant values; nothing is inferred."});
 if(v.batches.trim()){
  const expected=values(v.batches),valid=expected.length>0&&expected.length<=10&&expected.every(validYear)&&validYear(v.actualBatch.trim());
  push("Graduation batch",v.batches,v.actualBatch,valid?(expected.includes(v.actualBatch.trim())?"SATISFIED":"NOT_SATISFIED"):"UNKNOWN",valid?"Compared exact listed graduation years only.":"Enter explicit four-digit allowed and actual years.");
 }
 if(v.cgpaMin.trim()){
  const scale=["4","10","100"].includes(v.requiredScale)?Number(v.requiredScale):null;
  const minimum=scale?num(v.cgpaMin.trim(),scale):null,actualScale=["4","10","100"].includes(v.actualScale)?Number(v.actualScale):null;
  const actual=actualScale?num(v.cgpaActual.trim(),actualScale):null,valid=minimum!==null&&actual!==null&&scale===actualScale;
  push("Academic score / CGPA",v.cgpaMin+" / "+v.requiredScale,v.cgpaActual?v.cgpaActual+" / "+v.actualScale:"",valid?(actual>=minimum?"SATISFIED":"NOT_SATISFIED"):"UNKNOWN",valid?"Compared the entered minimum and actual value on the same scale.":"Use valid numbers on the same documented scale; no scale conversion is inferred.");
 }
 for(const [label,criteria,actual] of [["Degree",v.degrees,v.actualDegree],["Branch / field",v.branches,v.actualBranch]]){
  if(!criteria.trim())continue;
  const expected=values(criteria),valid=expected.length>0&&expected.length<=10&&expected.every(x=> !journeyTextError(x,{max:100}))&&!!actual.trim()&&!journeyTextError(actual,{max:100});
  push(label,criteria,actual,valid?(expected.some(x=>key(x)===key(actual))?"SATISFIED":"NOT_SATISFIED"):"UNKNOWN",valid?"Exact label comparison against the complete list you entered. Confirm any accepted equivalents with the listing.":"Enter explicitly allowed labels and the actual label; equivalents are not guessed.");
 }
 if(v.experienceMin.trim()){
  const minimum=num(v.experienceMin.trim(),50),actual=num(v.experienceActual.trim(),50),valid=minimum!==null&&actual!==null;
  push("Relevant experience",v.experienceMin+" years",v.experienceActual?v.experienceActual+" years":"",valid?(actual>=minimum?"SATISFIED":"NOT_SATISFIED"):"UNKNOWN",valid?"Compared only your confirmed relevant duration, not a claim that experience qualifies.":"Enter actual and minimum relevant years; no internship equivalence is inferred.");
 }
 const status=rows.some(row=>row.status==="NOT_SATISFIED")?"NOT_SATISFIED":rows.length&&rows.every(row=>row.status==="SATISFIED")?"SATISFIED":"UNKNOWN";
 return {rows,status};
}

/** Actual observed literal PDF terms and separate self-reported profile clues;
 * connections are a subset of reviewed foundations, not ranking or aptitude. */
export function roleDirections(data,view){
 const evidence=literalResumeEvidence(data),recorded=view?.contextModel?.personal?array(view.contextModel.profile?.skills):[];
 const docs=skillDirections(evidence.found),profiles=skillDirections(recorded);
 return docs.map((row,i)=>({title:row.title,description:row.description,task:row.task,pdf:row.connections,recorded:profiles[i]?.connections||[]}))
  .filter(row=>row.pdf.length||row.recorded.length).sort((a,b)=>b.pdf.length-a.pdf.length||b.recorded.length-a.recorded.length).slice(0,5);
}
export function skillEvidenceRows(data,view,listing,confirmed=[]){
 const evidence=literalResumeEvidence(data),model=view?.contextModel,recorded=new Set((model?.personal?array(model.profile?.skills):[]).map(key)),described=new Set(array(model?.described?.practiced).map(key)),project=new Set((model?.personal?array(model.selectedProject?.skills):[]).map(key));
 const candidates=new Map();
 for(const row of array(listing?.rows))for(const term of row.terms)if(row.kind==="Mandatory"||row.kind==="Preferred")candidates.set(term.key,{label:term.label,source:row.relation==="OR"?"Alternative in "+row.kind.toLowerCase()+" listing (not both required)":row.relation==="uncertain"?"Unresolved listing relation; clarify":row.kind==="Mandatory"?"User-marked mandatory listing cue":"User-marked preferred listing cue"});
 for(const label of [...array(view?.roleFound),...array(view?.roleMissing)])if(labels.has(key(label))&&!candidates.has(key(label)))candidates.set(key(label),{label:labels.get(key(label)),source:"Reviewed role label"});
 // A recorded or described skill is relevant for checking if it is represented
 // in their own PDF, even if no target is selected.
 for(const label of [...(model?.personal?array(model.profile?.skills):[]),...array(model?.described?.practiced)])if(labels.has(key(label))&&!candidates.has(key(label)))candidates.set(key(label),{label:labels.get(key(label)),source:"Self-reported practiced label"});
 const selection=new Set(confirmed);
 return [...candidates.entries()].slice(0,30).map(([id,item])=>{
  const pdf=evidence.map.get(id)||"NOT_ASSESSED",practice=recorded.has(id)||described.has(id)||project.has(id);
  const confirmation=selection.has(id);
  const gap=confirmation&&(practice||pdf==="OBSERVED")?"CONFLICT":confirmation?"CONFIRMED":practice&&pdf==="NOT_DETECTED"?"DOCUMENTATION":practice?"RECORDED":"UNKNOWN";
  return {id,...item,pdf,recorded:recorded.has(id),described:described.has(id),project:project.has(id),gap,task:practiceTask(item.label)};
 });
}
