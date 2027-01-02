import {isPortfolioId,isRefinedRecord,portfolioEndpoint,portfolioRecord,portfolioRecordPath} from "./resumePortfolio.js";
import {safeReferenceStyle} from "./refinementPdf.js";
import {hasDraft} from "./resumeRefinement.js";
import {checklist} from "./refinementWorkflow.js";
import {journeyTextError} from "./journeyInputs.js";
export const REFINED_ENDPOINT=portfolioEndpoint+"/refined";
export const refinedPath=id=>isPortfolioId(id)?portfolioRecordPath(id)+"/refined":null;
export const refinedLabelError=label=>journeyTextError(label,{label:"Version name",max:80,meaningful:true})||(/[\p{Cf}\p{Cs}]/u.test(label)?"Version name has unsupported characters.":"");
export const validRefinedRevision=value=>Number.isInteger(value)&&value>=1&&value<=1000000000;
const builtins=["CLASSIC_ACADEMIC","MODERN","MINIMAL"],styled=["ORIGINAL","REFERENCE"];
export function refinedContent(text,template,originalStyle,referenceStyle){
 if(!hasDraft(text)||!/[\p{L}\p{Nd}]/u.test(text)||checklist(text).issues.length||/[\p{Cf}\p{Cs}]/u.test(text)||![...builtins,...styled].includes(template))return null;
 const style=styled.includes(template)?safeReferenceStyle(template==="ORIGINAL"?originalStyle:referenceStyle):{fontFamily:"SANS",bodySize:11,heading:"LINE"};
 return {text,template,...style};
}
export function refinedView(raw,expectedId,expectedRevision){
 const metadata=portfolioRecord(raw?.metadata);
 if(!isRefinedRecord(metadata)||metadata.recordId!==expectedId||expectedRevision!=null&&metadata.refinementRevision!==expectedRevision)return null;
 const source=raw?.content;
 if(!source||typeof source.text!=="string"||!["SANS","SERIF","MONO"].includes(source.fontFamily)||!Number.isInteger(source.bodySize)||source.bodySize<10||source.bodySize>13||!["LINE","PLAIN","ACCENT"].includes(source.heading))return null;
 const content=refinedContent(source.text,source.template,source,source);
 if(!content||content.fontFamily!==source.fontFamily||content.bodySize!==source.bodySize||content.heading!==source.heading)return null;
 return {metadata,content};
}
export function refinedSaveBody({content,label,operationId=null,expectedRevision=null,approved}){
 if(!approved||!content||refinedLabelError(label)||(!isPortfolioId(operationId)&&!validRefinedRevision(expectedRevision))||operationId!==null&&expectedRevision!==null)return null;
 return {operationId,expectedRevision,label:label.trim()||"Refined Resume",text:content.text,template:content.template,fontFamily:content.fontFamily,bodySize:content.bodySize,heading:content.heading,approved:true};
}
export function downloadRefinedText(text){
 if(!hasDraft(text))return false;
 const url=URL.createObjectURL(new Blob([text],{type:"text/plain;charset=utf-8"})),a=document.createElement("a");
 a.href=url;a.download="careeros-refined-resume.txt";a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);return true;
}
