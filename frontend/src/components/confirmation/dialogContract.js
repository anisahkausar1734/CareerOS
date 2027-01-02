// Keep operation names separate from explanatory text; never discard a consequence.
export function confirmationOptions(input){
 if(typeof input==="object"&&input!==null){
  return {title:String(input.title||"Confirm action"),message:String(input.message||""),details:String(input.details||""),confirmLabel:String(input.confirmLabel||"Continue"),danger:!!input.danger,notice:!!input.notice};
 }
 const text=String(input||"Continue?");
 const mark=text.indexOf("?");
 const title=mark>=0&&mark<116?text.slice(0,mark+1):"Confirm action";
 const message=title==="Confirm action"?text:text.slice(mark+1).trim();
 const lower=text.toLowerCase();
 const verb=[
  [/^(permanently )?delete\b/,"Delete",true],
  [/^clear\b/,"Clear",true],
  [/^remove\b/,"Remove",true],
  [/^(discard|leave without)\b/,"Discard",true],
  [/^reload\b/,"Reload",false],
  [/^replace\b/,"Replace",false],
  [/^restore\b/,"Restore",false],
  [/^archive\b/,"Archive",false],
  [/^finish\b/,"Finish practice",false],
  [/^start\b/,"Start draft",false],
  [/^switch\b/,"Switch",false],
  [/^record\b/,"Record status",false],
 ].find(([rx])=>rx.test(lower));
 return {title,message,details:"",confirmLabel:verb?.[1]||"Continue",danger:!!verb?.[2],notice:false};
}

/** Promise resolution must be one-shot: a second click/escape/unmount never executes again. */
export function onceDecision(resolve,finalize){
 let settled=false;
 return (value)=>{
  if(settled)return;
  settled=true;
  let allowed=value===true;
  try{allowed=finalize(allowed)===true;}catch{allowed=false;}
  resolve(allowed);
 };
}
