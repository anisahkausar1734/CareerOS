import {getDocument,GlobalWorkerOptions} from "pdfjs-dist";
import workerUrl from "pdfjs-dist/build/pdf.worker.min.mjs?url";
import {pdfSourceError} from "./refinementPdf.js";
import {collectBrowserPdfText} from "./browserResumePdfText.js";
import {collectPdfTypography} from "./pdfTypography.js";

// Bundled, same-origin worker, loaded only when a student explicitly reads a
// selected PDF. Never fetch URLs referenced by the PDF or render its contents.
GlobalWorkerOptions.workerSrc=workerUrl;
async function withLocalPdf(file,signal,collect){
 if(await pdfSourceError(file)||signal?.aborted)throw Error("PDF_INVALID");
 const bytes=new Uint8Array(await file.arrayBuffer());
 if(signal?.aborted)throw Error("PDF_CANCELLED");
 const task=getDocument({data:bytes,isEvalSupported:false,disableFontFace:true,useSystemFonts:false,useWorkerFetch:false,disableAutoFetch:true,disableStream:true,disableRange:true,stopAtErrors:true,enableXfa:false,useWasm:false,isImageDecoderSupported:false,isOffscreenCanvasSupported:false,maxImageSize:0});
 let timer,timedOut=false;
 const abort=()=>{void task.destroy().catch(()=>{});};
 signal?.addEventListener("abort",abort,{once:true});
 if(signal?.aborted)abort();
 try{
  const timeout=new Promise((_,reject)=>{timer=setTimeout(()=>{timedOut=true;abort();reject(Error("PDF_TIMEOUT"));},15000);});
  return await Promise.race([(async()=>{
   const document=await task.promise;
   // A PDF can encrypt content with an empty viewing password; reject any
   // encryption permission dictionary rather than bypass document restrictions.
   if(await document.getPermissions()!==null)throw Error("PDF_ENCRYPTED");
   return collect(document,signal);
  })(),timeout]);
 }catch(error){if(timedOut)throw Error("PDF_TIMEOUT",{cause:error});throw error;}
 finally{clearTimeout(timer);signal?.removeEventListener("abort",abort);await task.destroy().catch(()=>{});}
}

export const readOwnResumePdf=(file,signal)=>withLocalPdf(file,signal,collectBrowserPdfText);
export const readReferencePdfStyle=(file,signal)=>withLocalPdf(file,signal,collectPdfTypography);
