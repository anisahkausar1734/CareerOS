// Beta requests deliberately use same-origin relative endpoints only.
export const BETA_QUESTIONS=Object.freeze({skills:"Which skills should I learn next?",roadmap:"What should I do next in my roadmap?"});
export const BETA_FEATURES=Object.freeze(["profile","skill-gap","roadmap","learning","explorer","copilot","export","withdraw"]);
const api=Object.freeze({
 status:["GET","/api/beta/status"],csrf:["GET","/api/auth/csrf"],me:["GET","/api/auth/me"],login:["POST","/api/auth/login"],logout:["POST","/api/auth/logout"],
 signup:["POST","/api/beta/signup"],verifyRequest:["POST","/api/auth/verification/request"],verifyConfirm:["POST","/api/auth/verification/confirm"],resetRequest:["POST","/api/auth/password/reset/request"],resetConfirm:["POST","/api/auth/password/reset/confirm"],
 createProfile:["POST","/api/beta/profile"],loadProfile:["GET","/api/beta/profile"],updateProfile:["PUT","/api/beta/profile"],
 skills:["GET","/api/career/skill-gap/me"],roadmap:["GET","/api/roadmap/me"],progress:["POST","/api/roadmap/me/progress"],resources:["GET","/api/resources/me"],copilot:["POST","/api/copilot/me"],
 export:["GET","/api/privacy/export"],withdraw:["POST","/api/beta/withdraw"]
});
export class BetaError extends Error {
 constructor(status){super(status===401?"Sign-in is required or the account credentials were not accepted.":status===403?"This action is not available for the current beta account.":status===404?"The requested record is unavailable.":status===409?"Your information changed. Reload it before saving.":status===429?"Request limit reached. Wait before trying again.":status===400?"Check the information you entered.": "The request could not be confirmed.");this.status=status;}
}
export async function betaRequest(action,{body,fetcher=fetch}={}){
 if(!Object.hasOwn(api,action))throw new BetaError(403);
 const [method,path]=api[action];
 const headers={Accept:"application/json"};
 if(method!=="GET"){
  const csrf=await betaRequest("csrf",{fetcher});
  if(csrf?.headerName!=="X-CSRF-TOKEN"||typeof csrf.token!=="string"||!csrf.token||csrf.token.length>512)throw new BetaError(403);
  headers["X-CSRF-TOKEN"]=csrf.token;headers["Content-Type"]="application/json";
 }
 let response;
 try{response=await fetcher(path,{method,headers,credentials:"same-origin",cache:"no-store",redirect:"error",...(method!=="GET"?{body:JSON.stringify(body??{})}:{})});}
 catch{throw new BetaError(0);}
 if(!response.ok)throw new BetaError(response.status);
 if(response.status===204)return null;
 if(action==="export")return response.blob();
 try{return await response.json();}catch{throw new BetaError(0);}
}
export function validBetaStatus(s){
 return s?.enabled===true&&typeof s.expiresAt==="string"&&Number.isFinite(Date.parse(s.expiresAt))&&typeof s.privacyVersion==="string"&&s.privacyVersion.length>0&&s.privacyVersion.length<=100&&typeof s.contact==="string"&&s.contact.length>0&&s.contact.length<=300&&Array.isArray(s.features);
}
export function betaProfile(form){
 const skills=String(form.skills||"").split(",").map(x=>x.trim()).filter(Boolean);
 return {fullName:"Beta student",degree:"B.Tech",branch:form.branch||null,currentYear:form.currentYear||"Unknown",graduationYear:form.graduationYear?Number(form.graduationYear):null,dreamRole:form.dreamRole||null,exploring:!form.dreamRole,nextGoal:form.nextGoal||"",weeklyHours:form.weeklyHours===""?null:Number(form.weeklyHours),skills};
}
export function safeExternalLink(value){
 try{const u=new URL(value);return u.protocol==="https:"&&!u.username&&!u.password?u.href:null;}catch{return null;}
}
