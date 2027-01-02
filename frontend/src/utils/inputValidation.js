// Browser-side usability checks only. The server remains authoritative.
import {normalizeRepository} from "./repositoryEvidence.js";
import {containsControl} from "./journeyInputs.js";
const clean=value=>typeof value==="string"?value.trim():"";
export const normalizeEmail=value=>clean(value).toLowerCase();
export function textError(value,{label="Field",required=false,max=150,multiline=false}={}){
 if(value!=null&&typeof value!=="string")return label+" must be text.";
 const s=clean(value),raw=value??"";
 if(containsControl(raw,multiline)||/[\uD800-\uDFFF]/u.test(raw))return label+" contains unsupported control characters.";
 if(!s)return required?label+" is required.":"";
 if(s.length>max)return label+" must be at most "+max+" characters.";
 return "";
}
export function labelError(value,options={}){
 const error=textError(value,options),s=clean(value);
 return error||(!s||/[\p{L}\p{Nd}]/u.test(s)?"":(options.label||"Field")+" must contain at least one letter or digit.");
}
export function emailError(value){
 const s=normalizeEmail(value);
 if(!s)return "Enter your email address.";
 if(s.length>254||!/^([a-z0-9._+%-]+)@([a-z0-9.-]+)$/i.test(s))return "Enter a valid email address, such as name@example.com.";
 const [local,domain]=s.split("@"),labels=domain.split(".");
 if(local.length>64||local.startsWith(".")||local.endsWith(".")||local.includes("..")||labels.length<2||
    labels.some(x=>!(/^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$/i.test(x)))||!(/^[a-z]{2,63}$/i.test(labels.at(-1))))
   return "Enter a valid email address, such as name@example.com.";
 return "";
}
export function nameError(value,{required=true,max=150}={}){
 const error=textError(value,{label:"Display name",required,max}),s=clean(value);
 if(error)return error;
 if(!s)return "";
 if(!/\p{L}/u.test(s))return "Display name must contain at least one letter.";
 return "";
}
export function phoneError(value){
 if(value!=null&&typeof value!=="string")return "Phone number must be text.";
 if(typeof value==="string"&&containsControl(value))return "Phone number contains unsupported control characters.";
 const s=clean(value);if(!s)return "";
 const message="Enter a 10-digit Indian phone number (optionally +91), or an international number with +country code and 7–15 digits.";
 if(s.length>32||!/^\+?[0-9]+(?:[ -][0-9]+)*$/.test(s))return message;
 const digits=s.replace(/[^0-9]/g,"");
 if(!s.startsWith("+"))return digits.length===10&&/[1-9]/.test(digits)?"":message;
 if(!/^\+[1-9]/.test(s)||digits.length<7||digits.length>15)return message;
 return digits.startsWith("91")&&(digits.length!==12||!/[1-9]/.test(digits.slice(2)))?message:"";
}
export function studentIdError(value){
 const s=clean(value);if(!s)return "";
 return /^[A-Za-z0-9._/-]{1,40}$/.test(s)&&/[A-Za-z0-9]/.test(s)?"":"Use 1–40 letters, digits or . _ / - for the optional student ID.";
}
export function passwordError(value,{newPassword=true}={}){
 if(typeof value!=="string"||!value.length)return "Enter your password.";
 if(/[\uD800-\uDFFF]/u.test(value)||newPassword&&containsControl(value))return "Password contains unsupported characters.";
 if(newPassword&&(!value.trim()||[...value].length<12))return "Use at least 12 characters and include nonblank text.";
 if(new TextEncoder().encode(value).length>72)return "Password must be at most 72 UTF-8 bytes (some characters use multiple bytes).";
 return "";
}
export function codeError(value){return /^[A-Za-z0-9_-]{43}$/.test(clean(value))?"":"Enter the 43-character one-time code from the mailbox.";}
export function integerError(value,{label="Value",min=0,max=Number.MAX_SAFE_INTEGER,optional=true}={}){
 const s=String(value??"").trim();
 if(!s)return optional?"":label+" is required.";
 if(!/^[0-9]+$/.test(s)||!Number.isSafeInteger(Number(s))||Number(s)<min||Number(s)>max)return label+" must be a whole number from "+min+" to "+max+".";
 return "";
}
export function httpsUrlError(value,{label="Link",max=3500,optional=true}={}){
 if(value!=null&&typeof value!=="string")return label+" must be text.";
 if(typeof value==="string"&&(containsControl(value)||/[\uD800-\uDFFF]/u.test(value)))return label+" contains unsupported characters.";
 const s=clean(value);if(!s)return optional?"":label+" is required.";
 if(s.length>max)return label+" must be at most "+max+" characters.";
 if(containsControl(s)||/\s|\\/.test(s)||/%(?![0-9a-f]{2})/i.test(s))return label+" must be a valid HTTPS link without spaces or malformed characters.";
 try{
  const authority=s.match(/^https:\/\/([^/?#]+)(?:[/?#]|$)/i)?.[1];
  if(!authority||authority.includes("@")||authority.includes("%")||authority.includes("[")||authority.includes("]"))throw Error();
  const address=authority.match(/^([A-Za-z0-9.-]+)(?::([0-9]+))?$/);
  if(!address)throw Error();
  const host=address[1].toLowerCase(),port=address[2];
  if(port!=null&&(!Number.isInteger(Number(port))||Number(port)<1||Number(port)>65535))throw Error();
  if(host.length>253||!host.includes(".")||/^[0-9.]+$/.test(host)||host.split(".").some(x=>!(/^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$/i.test(x)))||/\.(local|localhost|internal)$/.test(host))throw Error();
  const u=new URL(s);
  if(u.protocol!=="https:"||u.username||u.password||u.hostname.toLowerCase()!==host)throw Error();
  return "";
 }catch{return label+" must be a valid public HTTPS link without embedded credentials.";}
}
export function githubUrlError(value,{optional=true}={}){
 const s=clean(value);if(!s&&optional)return "";
 const normalized=typeof value==="string"&&!containsControl(value)?normalizeRepository(s):null,owner=normalized?.split("/")[3];
 return normalized&&owner&&!owner.endsWith("-")&&!owner.includes("--")?"":"Use an exact HTTPS GitHub repository URL, such as https://github.com/owner/repo (no query, fragment or subpage).";
}
export function listError(values,{label="Items",maxItems=12,maxLength=80}={}){
 if(!Array.isArray(values)||values.length>maxItems)return "Use up to "+maxItems+" "+label.toLowerCase()+".";
 if(values.some(v=>labelError(v,{label:"Each "+label.toLowerCase().replace(/s$/,""),required:true,max:maxLength})))return "Each "+label.toLowerCase().replace(/s$/,"")+" must contain 1–"+maxLength+" characters without control characters.";
 const keys=values.map(v=>clean(v).replace(/\s+/g," ").toLowerCase());
 if(new Set(keys).size!==keys.length)return "Remove duplicate "+label.toLowerCase()+".";
 return "";
}
export function fieldErrorProps(id,issue){return {id,"aria-invalid":issue?true:undefined,"aria-describedby":issue?id+"-error":undefined};}
