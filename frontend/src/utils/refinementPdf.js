import {hasDraft} from "./resumeRefinement.js";
export const EDITABLE_ENDPOINT="/api/resume-analysis/preview/editable";
export const EDITABLE_SAVED_ENDPOINT="/api/resume-analysis/preview/editable-saved";
export const FALLBACK_STYLE=Object.freeze({fontFamily:"SANS",bodySize:11,heading:"LINE"});
export async function pdfSourceError(file){
 if(!file||file.type!=="application/pdf"||!Number.isInteger(file.size)||file.size<5||file.size>2*1024*1024)return "Choose one PDF no larger than 2 MB.";
 try{const bytes=new Uint8Array(await file.slice(0,5).arrayBuffer());return [37,80,68,70,45].every((v,i)=>bytes[i]===v)?"":"The file does not have a PDF header.";}catch{return "Could not read this file. Choose it again.";}
}
export function safeEditableSource(raw){
 const statuses=["READY","PARTIAL","UNREADABLE","TOO_LONG","UNSUPPORTED_TEXT"];
 if(!raw||!statuses.includes(raw.status)||!Number.isInteger(raw.pages)||raw.pages<1||raw.pages>10||!Number.isInteger(raw.readablePages)||raw.readablePages<0||raw.readablePages>raw.pages)return null;
 const usable=["READY","PARTIAL"].includes(raw.status);
 if(usable&&!hasDraft(raw.text)||!usable&&raw.text!=="")return null;
 if(raw.status==="READY"&&raw.readablePages!==raw.pages||raw.status==="PARTIAL"&&(raw.readablePages<1||raw.readablePages===raw.pages))return null;
 const fontFamily=["SERIF","SANS","MONO","UNKNOWN"].includes(raw.fontFamily)?raw.fontFamily:"UNKNOWN";
 return {status:raw.status,text:raw.text,pages:raw.pages,readablePages:raw.readablePages,style:{fontFamily,bodySize:Number.isInteger(raw.bodySize)&&raw.bodySize>=10&&raw.bodySize<=13?raw.bodySize:null,heading:"LINE"}};
}
export function editableSourceMessage(result){
 return ({UNREADABLE:"No readable text was found. This may be a scanned or image-only PDF. OCR is unavailable. Choose a PDF with selectable text, or type or paste your own Resume text.",TOO_LONG:"The extracted text exceeds the editor limit. No truncated copy was inserted; use a shorter PDF or paste the needed sections.",UNSUPPORTED_TEXT:"The PDF contains unsupported or garbled extracted characters. No partial text was inserted; use another PDF or paste corrected text.",PARTIAL:"Only some pages had readable text. Check the original and restore any missing text before refining.",READY:"Editable text extracted. Review the reading order and details before starting."})[result?.status]||"Could not confirm the extracted source. Try a readable unencrypted PDF.";
}
export function safeReferenceStyle(raw){
 return {fontFamily:["SERIF","SANS","MONO"].includes(raw?.fontFamily)?raw.fontFamily:"SANS",bodySize:Number.isInteger(raw?.bodySize)&&raw.bodySize>=10&&raw.bodySize<=13?raw.bodySize:11,heading:["LINE","PLAIN","ACCENT"].includes(raw?.heading)?raw.heading:"LINE"};
}
export function printStyle(template,originalStyle,referenceStyle){
 const selected=template==="ORIGINAL"?safeReferenceStyle(originalStyle):template==="REFERENCE"?safeReferenceStyle(referenceStyle):null;
 if(!selected)return {};
 return {"--refined-font":{SERIF:'Georgia, "Times New Roman", serif',SANS:"Arial, sans-serif",MONO:'"Courier New", monospace'}[selected.fontFamily],"--refined-size":selected.bodySize+"pt","--refined-heading":selected.heading==="PLAIN"?"none":"1px solid "+(selected.heading==="ACCENT"?"#6855a6":"#555"),"--refined-heading-color":selected.heading==="ACCENT"?"#493b87":"#171717"};
}
/** An explicit supported layout should survive selection/read of another PDF.
 * Original typography is only meaningful for a selected PDF with available
 * style cues, or before its explicit extraction. */
export function refinementSourceTemplate(current,nextSource,touched,createdDefault="CLASSIC_ACADEMIC"){
 const pdf=nextSource==="upload"||nextSource==="review";
 const builtins=["CLASSIC_ACADEMIC","MODERN","MINIMAL"];
 if(current==="REFERENCE"||touched&&builtins.includes(current))return current;
 return pdf?"ORIGINAL":builtins.includes(createdDefault)?createdDefault:"CLASSIC_ACADEMIC";
}
export function originalTemplateAvailable(source,extraction,style){
 return (source==="upload"||source==="review")&&(!extraction||!!style);
}
