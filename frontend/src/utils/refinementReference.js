import {builderReferenceMagicError} from "./resumeBuilder.js";
const MAX_PIXELS=8_000_000;
const sizesAllowed=(width,height)=>Number.isInteger(width)&&Number.isInteger(height)&&width>0&&height>0&&width<=4096&&height<=4096&&width*height<=MAX_PIXELS;
// Reject giant compressed images before native browser image decoding.
export function referenceImageDimensions(bytes,type){
 const v=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength);
 if(type==="image/png"){
  if(bytes.length<24||v.getUint32(8)!==13||v.getUint32(12)!==0x49484452)return null;
  return {width:v.getUint32(16),height:v.getUint32(20)};
 }
 if(type!=="image/jpeg")return null;
 let i=2;
 while(i+4<=bytes.length){
  if(bytes[i++]!==0xff)return null;
  while(bytes[i]===0xff)i++;
  const marker=bytes[i++];if(marker===0xd9||marker===0xda)return null;
  if(i+2>bytes.length)return null;
  const length=v.getUint16(i);if(length<2||i+length>bytes.length)return null;
  if([0xc0,0xc1,0xc2,0xc3,0xc5,0xc6,0xc7,0xc9,0xca,0xcb,0xcd,0xce,0xcf].includes(marker)){
   if(length<8)return null;
   return {height:v.getUint16(i+3),width:v.getUint16(i+5)};
  }
  i+=length;
 }
 return null;
}
export async function prepareRefinementReference(file,signal){
 if(!file||file.size>2*1024*1024)throw Error("Choose a reference no larger than 2 MB.");
 const error=await builderReferenceMagicError(file);if(error)throw Error(error);
 if(signal?.aborted)throw Error("REFERENCE_CANCELLED");
 if(file.type==="application/pdf"){
  const {readReferencePdfStyle}=await import("./browserResumePdf.js");
  const style=await readReferencePdfStyle(file,signal);
  return {name:file.name,type:file.type,style};
 }
 const bytes=new Uint8Array(await file.arrayBuffer());
 if(signal?.aborted)throw Error("REFERENCE_CANCELLED");
 const dims=referenceImageDimensions(bytes,file.type);
 if(!dims||!sizesAllowed(dims.width,dims.height))throw Error("Choose a redacted image up to 4096 pixels on each side and 8 megapixels.");
 let encoded="";
 for(let i=0;i<bytes.length;i+=8192)encoded+=String.fromCharCode(...bytes.subarray(i,i+8192));
 const url="data:"+file.type+";base64,"+btoa(encoded);
 const image=new Image();let timer;const cancel=()=>{image.src="";};
 signal?.addEventListener("abort",cancel,{once:true});
 try{
  image.src=url;
  await Promise.race([image.decode(),new Promise((_,reject)=>{timer=setTimeout(()=>reject(Error("Choose a readable redacted image.")),10000);})]);
  if(signal?.aborted)throw Error("REFERENCE_CANCELLED");
  const width=image.naturalWidth,height=image.naturalHeight;
  if(!sizesAllowed(width,height)||!((width===dims.width&&height===dims.height)||(width===dims.height&&height===dims.width)))throw Error("Choose a readable redacted image.");
  return {name:file.name,type:file.type,url,style:null};
 }catch(err){if(signal?.aborted)throw Error("REFERENCE_CANCELLED",{cause:err});throw Error("Choose a readable redacted image.",{cause:err});}
 finally{clearTimeout(timer);signal?.removeEventListener("abort",cancel);image.src="";}

}
