// Only bounded numeric/font-family cues. No personal text, file names, or
// content is returned by the typography-only reader.
const familyCategory=raw=>{
 const f=String(raw||"").toLowerCase();
 if(/mono|courier/.test(f))return "MONO";
 if(/sans|arial|helvetica/.test(f))return "SANS";
 if(/serif|times|georgia/.test(f))return "SERIF";
 return null;
};
function dominant(map,total){
 const values=[...map.entries()].sort((a,b)=>b[1]-a[1]);
 return total>=10&&values.length&&values[0][1]>=total*.55?values[0][0]:null;
}
export function createTypographySampler(){
 const fonts=new Map(),sizes=new Map();let total=0,items=0,characters=0;
 // PDF.js style maps are per streamed content chunk; keep bounded font names only.
 let styles=Object.create(null);
 return {
  chunk(value){
   for(const [name,style] of Object.entries(value?.styles||{})){
    if(Object.keys(styles).length>=256)break;
    if(typeof name==="string"&&name.length<=100)styles[name]=familyCategory(style?.fontFamily);
   }
   for(const item of value?.items||[]){
    if(typeof item?.str!=="string")continue;
    items++;characters+=item.str.length;
    if(items>15000||characters>48000)throw Error("PDF_STYLE_LIMIT");
    const weight=Math.min(256,item.str.trim().length);total+=weight;
    if(total>48000)throw Error("PDF_STYLE_LIMIT");
    if(!weight)continue;
    const category=Object.hasOwn(styles,item.fontName)?styles[item.fontName]:null;
    const t=item.transform,height=Array.isArray(t)&&t.length>=4?Math.hypot(t[2],t[3]):NaN,size=Math.round(height);
    if(category)fonts.set(category,(fonts.get(category)||0)+weight);
    if(Number.isFinite(height)&&size>=10&&size<=13)sizes.set(size,(sizes.get(size)||0)+weight);
   }
  },
  result(){return {fontFamily:dominant(fonts,total)||"UNKNOWN",bodySize:dominant(sizes,total),heading:"LINE"};},
  resetPage(){styles=Object.create(null);}
 };
}
export async function collectPdfTypography(document,signal){
 const pages=document.numPages;
 if(!Number.isSafeInteger(pages)||pages<1||pages>10)throw Error("PDF_PAGE_LIMIT");
 const sampler=createTypographySampler();
 for(let index=1;index<=pages;index++){
  if(signal?.aborted)throw Error("PDF_CANCELLED");
  sampler.resetPage();
  const page=await document.getPage(index),reader=page.streamTextContent({includeMarkedContent:false}).getReader();
  try{
   while(true){
    if(signal?.aborted)throw Error("PDF_CANCELLED");
    const {value,done}=await reader.read();if(done)break;
    sampler.chunk(value);
   }
  }finally{await reader.cancel().catch(()=>{});page.cleanup?.();}
 }
 return sampler.result();
}
