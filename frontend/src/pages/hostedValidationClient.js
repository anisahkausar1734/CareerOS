// Deliberately independent of the ordinary application API client/session state.
// No generic URL, retry, persistent token, cross-origin request, or redirect.
export const VALIDATION_ACCESS = "X-CareerOS-Validation-Access";
export const VALIDATION_QUESTION = "A fictional third-year CSE student knows basic Python. What three steps should they take to prepare for a backend internship?";
export const REPOSITORY = "https://github.com/gabrielecirulli/2048";
export const SEARCH = Object.freeze({role:"Software Engineer",city:"India",workMode:"",employmentType:"",experience:"",dreamCompany:""});
export const GITHUB = Object.freeze({repositoryUrl:REPOSITORY,refresh:false,projectId:null,inspectSource:true,inspectArchive:true});
export const validAccess = value => typeof value === "string" && /^[0-9a-f]{64}$/.test(value);
export function fixedAiRequest(operationId) {
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(operationId)) throw new Error("Invalid operation.");
  return {operationId,question:VALIDATION_QUESTION,language:"ENGLISH",includeProfile:false,regenerate:false};
}
const ACTIONS = Object.freeze({
  capabilities:["GET","/api/hosted-validation/capabilities"],
  csrf:["GET","/api/auth/csrf"],
  me:["GET","/api/auth/me"],
  login:["POST","/api/auth/login"],
  logout:["POST","/api/auth/logout"],
  signup:["POST","/api/auth/signup"],
  requestVerification:["POST","/api/auth/verification/request"],
  confirmVerification:["POST","/api/auth/verification/confirm"],
  requestReset:["POST","/api/auth/password/reset/request"],
  confirmReset:["POST","/api/auth/password/reset/confirm"],
  jobs:["POST","/api/jobs/search"],
  internships:["POST","/api/internships/search"],
  github:["POST","/api/project-evidence/analyze"],
  aiStatus:["GET","/api/ai/copilot/status"],
  aiPreview:["POST","/api/ai/copilot/preview"],
  aiGenerate:["POST","/api/ai/copilot/generate"],
  aiResults:["GET","/api/ai/copilot/results"],
});
export class ValidationRequestError extends Error {
  constructor(status, dispatched=true){
    super(status===429?"Request limit reached. Stop and review the provider and ledger.":status===401?"Account or validation access was not accepted.":status===403?"This request is not permitted in the current validation mode.":status===400?"Request was rejected. Check the selected action and credentials.":"Request could not be confirmed. Review the operator ledger before any new provider attempt.");
    this.status=status;this.dispatched=dispatched;
  }
}
export async function validationRequest(access, action, body, fetcher=fetch) {
  if (!validAccess(access)||!Object.hasOwn(ACTIONS,action)) throw new ValidationRequestError(403,false);
  const [method,path]=ACTIONS[action];
  const headers={Accept:"application/json",[VALIDATION_ACCESS]:access};
  if(method==="POST"){
    // Login/verification/reset can invalidate the prior CSRF session; always fetch a fresh token.
    const csrf=await validationRequest(access,"csrf",undefined,fetcher);
    if(csrf?.headerName!=="X-CSRF-TOKEN"||typeof csrf.token!=="string"||!csrf.token||csrf.token.length>512) throw new ValidationRequestError(403,false);
    headers["X-CSRF-TOKEN"]=csrf.token;
    headers["Content-Type"]="application/json";
  }
  let response;
  try { response=await fetcher(path,{method,headers,credentials:"same-origin",cache:"no-store",redirect:"error",...(method==="POST"?{body:JSON.stringify(body??{})}:{})}); }
  catch { throw new ValidationRequestError(0); }
  if(!response.ok) throw new ValidationRequestError(response.status);
  if(response.status===204)return null;
  try {return await response.json();}catch{throw new ValidationRequestError(0);}
}
export function validCapabilities(value) {
  return value && ((value.mode==="integration" && ["jsearch","github","groq"].includes(value.provider)) || (value.mode==="mail" && value.provider==="mail")) && typeof value.account==="string" && value.account.length<=254 && value.account.includes("@")
    && typeof value.expiresAt==="string" && Number.isFinite(Date.parse(value.expiresAt));
}
export function validPreview(preview,request) {
  // Never generate on a preview with changed fixture or any added personal context.
  return preview?.operationId===request.operationId && preview.question===VALIDATION_QUESTION && preview.language==="ENGLISH"
    && preview.includeProfile===false && preview.regenerate===false && preview.includeFeatureContext===false
    && ["COPILOT",null,undefined].includes(preview.feature)
    && [preview.referenceId,preview.referenceRevision,preview.referenceVersion,preview.priorResultId,preview.priorRevision,preview.priorSummary,preview.threadId,preview.threadRevision,preview.threadSummary].every(v=>v==null)
    && typeof preview.systemInstruction==="string" && typeof preview.userPayload==="string"
    && typeof preview.previewToken==="string" && preview.previewToken.length>0 && preview.previewToken.length<=512
    && Number.isFinite(Date.parse(preview.expiresAt));
}
