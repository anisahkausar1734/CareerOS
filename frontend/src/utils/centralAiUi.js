// Presentation validators only. The backend is authoritative for consent,
// context minimization, account scope, request fingerprints and provider limits.
export const AI_LANGUAGES=Object.freeze(['ENGLISH','HINDI','TELUGU','MIXED']);
export const AI_V2_FEATURES=Object.freeze(['COPILOT','SKILL_GAP','ROADMAP','HOME','INTERVIEW','TRACKER']);
export const AI_V3_FEATURES=Object.freeze(['RESUME_CENTER','RESUME_REFINEMENT','RESUME_CREATE','PROJECT_INTELLIGENCE','JOBS','INTERNSHIPS','OPPORTUNITY_ANALYZE','PROGRESS','EXPLORER']);
export const AI_FEATURES=Object.freeze([...AI_V2_FEATURES,...AI_V3_FEATURES]);
export const AI_VERSION_FEATURES=Object.freeze(['RESUME_CENTER','RESUME_REFINEMENT','PROJECT_INTELLIGENCE']);
export const AI_GENERIC_FEATURES=Object.freeze(['RESUME_CREATE','JOBS','INTERNSHIPS','OPPORTUNITY_ANALYZE','EXPLORER']);
const UUID=/^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/;
const hasBadControls=v=>[...v].some(c=>{const n=c.codePointAt(0);return n<=8||n===11||n===12||n>=14&&n<=31||n>=127&&n<=159||n>=0x202a&&n<=0x202e||n>=0x2066&&n<=0x2069||n>=0xd800&&n<=0xdfff||/\p{Cf}/u.test(c);});
const plain=(v,max,{empty=false}={})=>typeof v==='string'&&v.length<=max&&(empty||v.trim().length>0)&&!hasBadControls(v);
export const ACTIVE_AI_MODEL='openai/gpt-oss-20b';
const model=v=>typeof v==='string'&&v.length>=1&&v.length<=100&&/^[A-Za-z0-9._/-]+$/.test(v);
const stamp=v=>typeof v==='string'&&v.length<=50&&/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?(?:Z|[+-]\d{2}:\d{2})$/.test(v)&&Number.isFinite(Date.parse(v));
export const normalizeAiQuestion=v=>typeof v==='string'?v.replace(/\r\n?/g,'\n').trim():'';
export function aiQuestionError(question){
 if(typeof question!=='string'||!normalizeAiQuestion(question))return 'Enter a career question.';
 if(question.length>800)return 'Use at most 800 characters.';
 if(normalizeAiQuestion(question).split('\n').length>5)return 'Use at most five lines.';
 if(hasBadControls(question))return 'Remove unsupported control characters.';
 // This detects only simple obvious identifiers. Deliberately do not claim
 // complete PII detection or automatically redact/rewrite the user message.
 const copy=question.normalize('NFKC');
 if(/(?:\b(?:aadhaar|aadhar|passport|pan card|student id|roll number)\b|(?:^|\n)\s*(?:name|email|phone|address|resume|contact)\s*:|<[^>]{1,300}>)/iu.test(copy)||/(?:https?:\/\/|www\.|[\w.+-]+@[\w.-]+\.[A-Za-z]{2,})/iu.test(copy)||/(?:^|[^\p{L}\p{N}])(?:\+\d{1,3}[ .-]?)?(?:\d[ .-]?){9,14}\d(?![\p{L}\p{N}])/u.test(copy))return 'Remove personal contact details, identifiers and links before external AI processing.';
 return '';
}
const extensionKeys=['feature','includeFeatureContext','referenceId','referenceRevision','priorResultId','priorRevision','priorSummary','referenceVersion','threadId','threadRevision','threadSummary'];
const identifier=v=>typeof v==='string'&&v.length<=128&&/^[A-Za-z0-9._-]+$/.test(v)&&v!=='.'&&v!=='..';
const revision=(v,min)=>Number.isSafeInteger(v)&&v>=min&&v<=1_000_000_000;
const absent=v=>v===undefined||v===null;
// Preserve exact saved LocalDateTime spelling; never reconstruct from browser timezone.
export function validAiReferenceVersion(v){
 if(typeof v!=="string"||v.length>40)return false;
 const m=v.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2})(?:\.(\d{1,9}))?)?$/);if(!m)return false;
 const [year,month,day,hour,minute,second]=m.slice(1,7).map(n=>Number(n||0));if(year<1||month<1||month>12||hour>23||minute>59||second>59)return false;
 const leap=year%4===0&&(year%100!==0||year%400===0),days=[31,leap?29:28,31,30,31,30,31,31,30,31,30,31];
 return day>=1&&day<=days[month-1];
}

export function aiPriorSummaryError(summary){
 const normalized=normalizeAiQuestion(summary);
 if(!normalized)return 'Write a short summary you want to send with this follow-up.';
 if(summary.length>400)return 'Use at most 400 characters for the follow-up summary.';
 return aiQuestionError(summary);
}
export function aiRequestPayload(config){
 if(!config||!UUID.test(config.operationId||'')||aiQuestionError(config.question)||!AI_LANGUAGES.includes(config.language)||typeof config.includeProfile!=='boolean'||typeof config.regenerate!=='boolean')return null;
 const base={operationId:config.operationId,question:normalizeAiQuestion(config.question),language:config.language,includeProfile:config.includeProfile,regenerate:config.regenerate};
 const extended=extensionKeys.some(k=>!absent(config[k]));
 if(!extended)return Object.freeze(base);
 if(!AI_FEATURES.includes(config.feature)||typeof config.includeFeatureContext!=='boolean')return null;
 const refId=config.referenceId??null,refRevision=config.referenceRevision??null,refVersion=config.referenceVersion??null,v3=AI_V3_FEATURES.includes(config.feature);
 if(!v3){
  if(refVersion!==null||(refId===null)!==(refRevision===null))return null;
  if(config.includeFeatureContext&&["TRACKER","INTERVIEW"].includes(config.feature)&&refId===null)return null;
  if(refId!==null&&(!config.includeFeatureContext||!["TRACKER","INTERVIEW"].includes(config.feature)||!identifier(refId)||!revision(refRevision,config.feature==="TRACKER"?0:1)||(config.feature==="INTERVIEW"&&!UUID.test(refId))))return null;
 }else if(config.feature==="PROGRESS"){
  if(refId!==null||refRevision!==null||refVersion!==null)return null;
 }else if(AI_GENERIC_FEATURES.includes(config.feature)){
  if(config.includeFeatureContext||refId!==null||refRevision!==null||refVersion!==null)return null;
 }else if(AI_VERSION_FEATURES.includes(config.feature)){
  if(refRevision!==null)return null;
  if(config.includeFeatureContext){if(!validAiReferenceVersion(refVersion)||!(config.feature==="PROJECT_INTELLIGENCE"?identifier(refId):refId==="PRIMARY"||UUID.test(refId||"")))return null;}
  else if(refId!==null||refVersion!==null)return null;
 }else return null;
 const priorId=config.priorResultId??null,priorRevision=config.priorRevision??null,priorSummary=config.priorSummary??null;
 const continuity=[priorId,priorRevision,priorSummary].filter(v=>v!==null).length;
 if(continuity!==0&&(continuity!==3||!UUID.test(priorId||'')||!revision(priorRevision,1)||aiPriorSummaryError(priorSummary)))return null;
 const threadId=config.threadId??null,threadRevision=config.threadRevision??null,threadSummary=config.threadSummary??null;
 const threadCount=[threadId,threadRevision,threadSummary].filter(v=>v!==null).length;
 if(threadCount!==0&&(threadCount!==3||continuity!==0||!UUID.test(threadId||'')||!revision(threadRevision,1)||aiPriorSummaryError(threadSummary)))return null;
 return Object.freeze({...base,feature:config.feature,includeFeatureContext:config.includeFeatureContext,referenceId:refId,referenceRevision:refRevision,...(v3?{referenceVersion:refVersion}:{}),priorResultId:priorId,priorRevision,priorSummary:priorSummary===null?null:normalizeAiQuestion(priorSummary),...(threadCount===3?{threadId,threadRevision,threadSummary:normalizeAiQuestion(threadSummary)}:{})});
}
export function validAiStatus(value){
 return !!value&&typeof value.enabled==='boolean'&&value.provider==='GroqCloud'&&(value.enabled?value.model===ACTIVE_AI_MODEL:value.model===null)&&plain(value.message,500,{empty:true})&&value.retainedLimit===10;
}
const opaqueToken=v=>typeof v==='string'&&v.length>=16&&v.length<=4096&&/^[A-Za-z0-9_.~-]+$/.test(v);
export function validAiPreview(value,expectedPayload){
 const request=aiRequestPayload(expectedPayload);if(!request||!value)return false;
 const echo=value;
 const legacy=!Object.hasOwn(request,'feature');
 const exact=Object.keys(request).every(k=>echo[k]===request[k]);
 const safeLegacy=!legacy||extensionKeys.every(k=>k==='feature'?absent(echo[k])||echo[k]==='COPILOT':k==='includeFeatureContext'?absent(echo[k])||echo[k]===false:absent(echo[k]));
 return exact&&safeLegacy&&(Object.hasOwn(request,"referenceVersion")||absent(echo.referenceVersion))&&(['threadId','threadRevision','threadSummary'].every(k=>Object.hasOwn(request,k)||absent(echo[k])))&&value.provider==='GroqCloud'&&value.model===ACTIVE_AI_MODEL&&plain(value.systemInstruction,16000)&&plain(value.userPayload,16000)&&opaqueToken(value.previewToken)&&stamp(value.expiresAt)&&typeof value.cached==='boolean';
}
export function aiGenerationPayload(preview,expectedPayload,{adultConfirmed=false,consent=false}={}){
 const request=aiRequestPayload(expectedPayload);
 if(!request||adultConfirmed!==true||consent!==true||!validAiPreview(preview,request)||Date.parse(preview.expiresAt)<=Date.now())return null;
 return Object.freeze({...request,previewToken:preview.previewToken,adultConfirmed:true,consent:true});
}
const list=(value,maxCount,maxItem)=>Array.isArray(value)&&value.length<=maxCount&&value.every(x=>plain(x,maxItem));
export function validAiResult(value){
 if(!value||!UUID.test(value.id||'')||!Number.isSafeInteger(value.revision)||value.revision<1||!['SUCCEEDED','IN_PROGRESS','FAILED','UNKNOWN'].includes(value.status)||value.provider!=='GroqCloud'||!model(value.model)||!stamp(value.updatedAt)||typeof value.cacheHit!=='boolean'||!plain(value.message,500,{empty:true}))return false;
 if(!absent(value.feature)||!absent(value.promptVersion)){if(!AI_FEATURES.includes(value.feature)||!["copilot-safe-v1","copilot-safe-v2","copilot-safe-v3","copilot-safe-v4"].includes(value.promptVersion)||value.promptVersion==="copilot-safe-v1"&&value.feature!=="COPILOT"||value.promptVersion==="copilot-safe-v2"&&!AI_V2_FEATURES.includes(value.feature)||value.promptVersion==="copilot-safe-v3"&&!AI_V3_FEATURES.includes(value.feature))return false;}
 if(value.generatedAt!==null&&!stamp(value.generatedAt))return false;
 if(value.status==='SUCCEEDED'&&(value.generatedAt===null||!value.answer))return false;
 if(value.answer===null)return value.status!=='SUCCEEDED';
 // Failed/unknown regeneration may preserve prior valid content.
 return !!value.answer&&plain(value.answer.answer,6000)&&list(value.answer.nextSteps,12,1000)&&list(value.answer.uncertainties,12,1000);
}
export function aiErrorMessage(error){
 const status=typeof error==='number'?error:error?.response?.status??error?.status;
 return ({
  400:'Check your question and consent details, then prepare a fresh preview.',
  401:'Your session changed. Sign in again to continue.',
  403:'External AI is unavailable for this account or environment.',
  404:'That private AI result is no longer available.',
  409:'The request or context changed. Refresh the preview or saved result before trying again.',
  413:'This request exceeds the allowed size. Shorten your question or include less optional context, then prepare a fresh preview. Your saved results remain available.',
  429:'The current AI request limit has been reached. Your saved results remain available.',
  503:'External AI is temporarily unavailable. Your saved results remain available.'
 })[status]||'Could not complete this AI request. Your saved results remain available.';
}

// Reject unexpected context even when the server's echo is valid. The exact
// legacy system instruction + context-free user payload are displayed verbatim.
export function contextFreePreview(value,request){
 if(!validAiPreview(value,request))return false;
 try{const p=JSON.parse(value.userPayload);return p&&Object.keys(p).length===3&&p.question===request.question&&p.language===request.language&&p.context&&typeof p.context==="object"&&!Array.isArray(p.context)&&Object.keys(p.context).length===0;}catch{return false;}
}
