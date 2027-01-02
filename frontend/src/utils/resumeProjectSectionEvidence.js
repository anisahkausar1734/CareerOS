import {safeCatalogEvidence} from "./resumeAnalyzer.js";

const COVERAGES=["COMPLETE","PARTIAL","UNKNOWN","UNAVAILABLE"];
const STATUSES=["REVIEWABLE","EMPTY","NOT_DETECTED","AMBIGUOUS","LIMITED","UNAVAILABLE"];
const BOUNDARIES=["NEXT_RECOGNIZED_HEADING","END_OF_TEXT","UNKNOWN"];
const MAX_LINES=120,MAX_ENTRIES=8,MAX_TERMS=180;
const key=value=>typeof value==="string"?value.normalize("NFKC").trim().toLowerCase().replace(/\s+/gu," "):"";
const count=value=>Number.isInteger(value)&&value>=0&&value<=MAX_LINES;
function labels(values){
 if(!Array.isArray(values)||values.length>MAX_TERMS||values.some(v=>typeof v!=="string"||v.length>80))return null;
 // Accept only stable curated labels, not arbitrary PDF strings or HTML.
 const catalog=safeCatalogEvidence({version:"literal-skills-v1",coverage:"COMPLETE",terms:values.map(label=>({label,status:"OBSERVED"}))});
 return catalog?.terms.filter(t=>t.status==="OBSERVED").map(t=>t.label)||[];
}
function summary(raw){
 if(!raw||!["lineCount","actionLines","testingLines","numericResultLines"].every(id=>count(raw[id])))return null;
 if(raw.actionLines>raw.lineCount||raw.testingLines>raw.lineCount||raw.numericResultLines>raw.actionLines||raw.lineCount===0)return null;
 const terms=labels(raw.terms),actionTerms=labels(raw.actionTerms);
 if(!terms||!actionTerms||actionTerms.length&&!raw.actionLines||actionTerms.some(v=>!terms.includes(v)))return null;
 return {lineCount:raw.lineCount,terms,actionTerms,actionLines:raw.actionLines,testingLines:raw.testingLines,numericResultLines:raw.numericResultLines};
}
export function projectSectionEvidence(data){
 const raw=data?.status==="READY"?data.projectEvidence:null;
 if(!raw||raw.version!=="project-section-cues-v1"||!STATUSES.includes(raw.status)||!COVERAGES.includes(raw.textCoverage)||!BOUNDARIES.includes(raw.boundary))return null;
 if(raw.status!=="REVIEWABLE")return {status:raw.status,textCoverage:raw.textCoverage,boundary:raw.boundary,summary:null,entries:[]};
 const value=summary(raw.summary);
 if(!value||raw.textCoverage==="UNAVAILABLE"||raw.boundary==="UNKNOWN"||!Array.isArray(raw.entries)||raw.entries.length>MAX_ENTRIES)return null;
 const entries=raw.entryMode==="EXPLICIT_LABELS"&&raw.textCoverage==="COMPLETE"?raw.entries.map(summary):[];
 if(entries.some(v=>!v)||entries.length&&["lineCount","actionLines","testingLines","numericResultLines"].some(field=>entries.reduce((n,e)=>n+e[field],0)!==value[field]))return null;
 if(entries.some(e=>e.terms.some(term=>!value.terms.includes(term))||e.actionTerms.some(term=>!value.actionTerms.includes(term))))return null;
 return {status:raw.status,textCoverage:raw.textCoverage,boundary:raw.boundary,summary:value,entries};
}
export function projectRoleWording(project,view){
 if(!project||!view?.roleKnown||!Array.isArray(view.roleFound))return [];
 // Only exact known literal label overlap. Broader grouped or alias role terms
 // cannot turn one detected phrase into an assessed technology or capability.
 const role=new Set(view.roleFound.map(key));
 return project.actionTerms.filter(term=>role.has(key(term)));
}
export function projectRoleWithoutAction(project,view){
 if(!project||!view?.roleKnown||!Array.isArray(view.roleFound))return [];
 const role=new Set(view.roleFound.map(key)),action=new Set(project.actionTerms.map(key));
 return project.terms.filter(term=>role.has(key(term))&&!action.has(key(term)));
}
export function projectWordingAdvice(project){
 if(!project)return [];
 const advice=[];
 advice.push(project.actionLines?"Check each action describes the applicant’s individual responsibility, not the whole team’s work.":"State one specific task the applicant genuinely performed, starting with an accurate action verb.");
 if(project.terms.length&&!project.actionTerms.length)advice.push("Connect listed tools to the task where they were actually used and why.");
 else if(project.actionTerms.length)advice.push("Explain how the tools on those action lines were applied, not just their names.");
 else advice.push("Where relevant, name the actual method, tool or material and explain why it was chosen.");
 advice.push(project.testingLines?"Explain what was checked, the method and the observed result or limitation.":"If any testing, experiment or demonstration was performed, state what was checked and what happened.");
 if(!project.numericResultLines)advice.push("A real qualitative outcome is useful. Include a measured result only if it exists.");
 else advice.push("Verify any measurements against actual records; explain what the number represents.");
 return advice;
}
