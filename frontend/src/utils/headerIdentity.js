function chosenName(value,email){
 if(typeof value!=="string")return null;
 const name=value.trim().replace(/\s+/gu," ");
 if(!name||name.length>150||! /\p{L}/u.test(name)||(typeof email==="string"&&name.toLowerCase()===email.toLowerCase())||/^[^\s@]+@[^\s@]+\.[^\s@]+$/u.test(name))return null;
 return name;
}
function graphemes(value){
 return typeof Intl.Segmenter==="function"?Array.from(new Intl.Segmenter(undefined,{granularity:"grapheme"}).segment(value),x=>x.segment):Array.from(value);
}
export function displayIdentity(account,profileName){
 const name=account?(chosenName(profileName,account.email)||chosenName(account.fullName,account.email)||"Student"):"Student";
 const first=graphemes(name).find(x=>/\p{L}/u.test(x))||"S";
 return {name,initial:graphemes(first.toLocaleUpperCase())[0]||"S"};
}
// Cache only the name for the exact active session object. Late old-session reads cannot win.
export function createProfileNameCache(){
 let owner=null,profileName=null,loaded=false,activeToken=null;
 const listeners=new Set(),notify=()=>listeners.forEach(fn=>fn());
 function reset(next){owner=next||null;profileName=null;loaded=false;activeToken=null;notify()}
 function publish(expected,profile){
  if(!expected||expected!==owner||profile?.email!==expected.email)return false;
  profileName=chosenName(profile.fullName,expected.email);loaded=true;activeToken=null;notify();return true;
 }
 async function ensure(expected,read){
  if(!expected||expected!==owner||loaded||activeToken)return;
  const token={};activeToken=token;
  try{
   const profile=await read(expected.email);
   if(owner===expected&&activeToken===token){if(!publish(expected,profile))activeToken=null}
  }catch(error){
   if(owner===expected&&activeToken===token){activeToken=null;if(error?.response?.status===404)loaded=true}
  }
 }
 return {reset,publish,ensure,getSnapshot:()=>profileName,subscribe:fn=>{listeners.add(fn);return()=>listeners.delete(fn)}};
}
