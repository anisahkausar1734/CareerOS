import {createTypographySampler} from "./pdfTypography.js";
import {DRAFT_LIMIT} from "./resumeRefinement.js";
import {journeyTextError} from "./journeyInputs.js";

// A PDF is supplied by the current student; this bounded helper never renders,
// executes document actions, or reads attachments. Reading order is approximate.
export async function collectBrowserPdfText(document,signal){
 const pages=document.numPages;
 if(!Number.isSafeInteger(pages)||pages<1||pages>10)throw Error("PDF_PAGE_LIMIT");
 let text="",readablePages=0;const sampler=createTypographySampler();let styleUsable=true;
 const result=(status,value="")=>({status,text:value,pages,readablePages,...(styleUsable&&["READY","PARTIAL"].includes(status)?sampler.result():{fontFamily:"UNKNOWN",bodySize:null})});
 for(let index=1;index<=pages;index++){
  if(signal?.aborted)throw Error("PDF_CANCELLED");
  sampler.resetPage();const page=await document.getPage(index),reader=page.streamTextContent({includeMarkedContent:false}).getReader();
  let pageText="",previous=null;
  const append=value=>{
   if(text.length+pageText.length+value.length>DRAFT_LIMIT)throw Error("PDF_TEXT_LIMIT");
   pageText+=value;
  };
  try{
   while(true){
    if(signal?.aborted)throw Error("PDF_CANCELLED");
    const {value,done}=await reader.read();if(done)break;
    if(styleUsable)try{sampler.chunk(value);}catch{styleUsable=false;}
    for(const item of value?.items||[]){
     if(typeof item?.str!=="string")continue;
     const t=item.transform,cur=Array.isArray(t)&&t.length>=6&&Number.isFinite(t[4])&&Number.isFinite(t[5])?{x:t[4],y:t[5],width:Number(item.width)||0,height:Math.max(1,Number(item.height)||0)}:null;
     if(previous&&cur&&pageText&&!/\s$/u.test(pageText)&&!/^\s/u.test(item.str)&&item.str){
      // PDF text fragments need not correspond to complete words. A visible
      // baseline move gets a newline; a real horizontal gap gets a space.
      if(Math.abs(cur.y-previous.y)>Math.max(2,previous.height*.35))append("\n");
      else if(cur.x-(previous.x+previous.width)>Math.max(1,previous.height*.2))append(" ");
     }
     append(item.str.replace(/\r\n?/g,"\n").replace(/\t/g,"    "));
     if(item.hasEOL)append("\n");
     previous=item.hasEOL?null:cur;
    }
   }
  }catch(error){if(error?.message==="PDF_TEXT_LIMIT")return result("TOO_LONG");throw error;}
  finally{await reader.cancel().catch(()=>{});page.cleanup?.();}
  if(/\p{L}/u.test(pageText))readablePages++;
  if(text.length+pageText.length+1>DRAFT_LIMIT)return result("TOO_LONG");
  text+=(text?"\n":"")+pageText.trim();
 }
 text=text.trim();
 if(!readablePages||!text)return result("UNREADABLE");
 if(/[\uFFFD\p{Cf}\p{Cs}]/u.test(text)||journeyTextError(text,{max:DRAFT_LIMIT,multiline:true}))return result("UNSUPPORTED_TEXT");
 return result(readablePages===pages?"READY":"PARTIAL",text);
}
