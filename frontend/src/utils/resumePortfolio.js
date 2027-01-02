import {journeyTextError} from "./journeyInputs.js";
const ID=/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
export const isPortfolioId=value=>typeof value==="string"&&ID.test(value);
export const portfolioLabelError=value=>journeyTextError(value,{label:"Resume label",max:80});
export const isRefinedRecord=row=>row?.kind==="REFINED";
export const effectivePortfolioLabel=value=>typeof value==="string"&&value.trim()?value.trim():"Additional Resume";
/** Metadata is a server-sanitized basename; never display a local path/control text. */
const reservedStem=value=>/^(?:con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\.|$)/i.test(value);
export function portfolioFileName(value){
 if(typeof value!=="string"||value.length>115||value!==value.trim()||!/^[-._() \p{L}\p{M}\p{N}]+\.pdf$/iu.test(value)||/^[. ]/.test(value)||reservedStem(value))return null;
 return value;
}
export function portfolioUploadName(file){
 if(typeof file?.name!=="string")return "resume.pdf";
 const base=file.name.normalize("NFKC").split(/[\\/]/).pop()||"";
 if(!/\.pdf$/i.test(base))return "resume.pdf";
 const stem=base.slice(0,-4).replace(/[\p{Cc}\p{Cf}\p{Cs}]/gu,"").replace(/[^-._() \p{L}\p{M}\p{N}]/gu,"_").replace(/^[. ]+|[. ]+$/g,"").slice(0,110).replace(/[. ]+$/g,"");
 return portfolioFileName(stem+".pdf")||"resume.pdf";
}
export function portfolioRecord(raw){
 if(!raw||!isPortfolioId(raw.recordId)||typeof raw.label!=="string"||!raw.label.trim()||portfolioLabelError(raw.label)||typeof raw.textAvailable!=="boolean")return null;
 const date=typeof raw.uploadedAt==="string"?new Date(raw.uploadedAt):null;
 const row={recordId:raw.recordId,label:raw.label.trim(),uploadedAt:typeof raw.uploadedAt==="string"&&date&&!Number.isNaN(date.valueOf())?raw.uploadedAt:null,uploadedLabel:date&&!Number.isNaN(date.valueOf())?date.toLocaleDateString(undefined,{day:"numeric",month:"short",year:"numeric"}):null,textAvailable:raw.textAvailable,fileName:portfolioFileName(raw.fileName)};
 if(raw.kind==="REFINED"){
  const updated=typeof raw.updatedAt==="string"?new Date(raw.updatedAt):null;
  if(raw.fileName!=null||raw.pageCount!=null||raw.pagesWithUsableText!=null||!row.uploadedAt||!raw.textAvailable||!Number.isInteger(raw.refinementRevision)||raw.refinementRevision<1||raw.refinementRevision>1000000000||!updated||!Number.isFinite(updated.valueOf()))return null;
  return {...row,kind:"REFINED",refinementRevision:raw.refinementRevision,updatedAt:raw.updatedAt,updatedLabel:updated.toLocaleDateString(undefined,{day:"numeric",month:"short",year:"numeric"})};
 }
 return raw.kind==null||raw.kind==="PDF"?row:null;
}
/** PDF-only consumers never see an editable refined version masquerading as a PDF.
 * The portfolio UI opts in to all canonical rows and counts the shared limit. */
export function portfolioRecords(raw,{includeRefined=false}={}){
 if(!Array.isArray(raw)||raw.length>3)return null;
 const items=raw.map(portfolioRecord);
 if(!items.every(Boolean)||new Set(items.map(x=>x.recordId)).size!==items.length)return null;
 return includeRefined?items:items.filter(row=>!isRefinedRecord(row));
}
export function portfolioForm(file,label,operationId){
 const form=new FormData();form.append("file",file,portfolioUploadName(file));form.append("label",typeof label==="string"?label.trim():"");form.append("operationId",operationId);return form;
}
export const portfolioEndpoint="/api/resume-portfolio";
export const portfolioRecordPath=id=>isPortfolioId(id)?portfolioEndpoint+"/"+id:null;
export function portfolioScoreSnapshot(score,scope){
 if(!score?.available)return null;
 return {score:score.score,found:score.found,assessed:score.assessed,scope};
}
