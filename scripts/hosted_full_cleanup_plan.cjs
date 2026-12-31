"use strict";
// Pure validation and counts only: no database connection or delete methods.
const DB=/^careeros_hosted_full_[a-z0-9_]{3,17}$/;
const OWNER=/^[0-9a-f]{24}$/;
const PERMITTED=Object.freeze({users:5,student_profiles:5,resumes:5,resume_portfolio:15,resume_builder_drafts:5,skill_gap_analysis:5,local_roadmap_completions:1250,projects:250,applications:500,beta_owned_creation_limits:10,career_ai_copilot_results:50,interview_practice_sessions:60,career_guided_plans:5,career_progress_snapshots:5,career_explorer_saved:5,professional_records:5,help_feedback_logs:5,career_notification_state:5,account_tokens:200,beta_invitation_claims:5,auth_rate_windows:5000});
const SINGLETONS=new Set(["student_profiles","resumes","resume_builder_drafts","skill_gap_analysis","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","help_feedback_logs","career_notification_state"]);
const EMPTY=new Set(["resume_analysis","resume_refinements","ats_analysis","roadmaps","career_insights","interview_sessions","career_ai_conversations","repository_evidence","repository_evidence_cache"]);
const LEDGERS=Object.freeze({jsearch_request_budget:401,github_evidence_request_budget:1000,career_ai_quota:1});
const GLOBAL=Object.freeze({learning_resources:5000,learning_videos:5000,project_blueprints:1000,...LEDGERS});
const OWNED=Object.freeze(["account_tokens","beta_owned_creation_limits","applications","interview_practice_sessions","career_ai_copilot_results","career_notification_state","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","help_feedback_logs","resume_builder_drafts","resume_portfolio","resumes","projects","skill_gap_analysis","local_roadmap_completions","student_profiles"]);
const deny=code=>{throw new Error("FULL_CLEANUP_REFUSED:"+code);};
const validEmail=e=>typeof e==="string"&&e===e.trim().toLowerCase()&&e.length<=254&&/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(e);
const revision=v=>Number.isSafeInteger(v)&&v>=0;
const date=v=>typeof v==="string"&&Number.isFinite(Date.parse(v));
const id=v=>typeof v==="string"&&v.length>0&&v.length<=256;
const int=(v,max)=>revision(v)&&v<=max;
const day=v=>typeof v==="string"&&/^\d{4}-\d{2}-\d{2}$/.test(v)&&date(v)&&new Date(v).toISOString().slice(0,10)===v;
const utc=v=>typeof v==="string"&&/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{3})?Z$/.test(v)&&date(v)&&new Date(v).toISOString().replace(/\.000Z$/,"Z")===v.replace(/\.000Z$/,"Z");
const uuid=v=>typeof v==="string"&&/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(v);
const keys=(r,required,optional=[])=>r&&typeof r==="object"&&!Array.isArray(r)&&required.every(k=>Object.hasOwn(r,k))&&Object.keys(r).every(k=>required.includes(k)||optional.includes(k));
const pending=r=>(r.pendingId==null&&r.pendingAt==null)||(uuid(r.pendingId)&&utc(r.pendingAt));
function validateLedger(name,rows,count){
 if(!Array.isArray(rows)||rows.length!==count)deny("LEDGER_INVENTORY_MISMATCH");
 const seen=new Set();
 let days=0;
 for(const r of rows){
  if(!r||typeof r._id!=="string"||seen.has(r._id))deny("INVALID_PROVIDER_LEDGER");
  seen.add(r._id);
  let valid=false;
  if(name==="jsearch_request_budget"){
   if(r._id==="billing-cycle")valid=keys(r,["_id","start","end","count","blocked"],["pendingId","pendingAt"])&&utc(r.start)&&utc(r.end)&&Date.parse(r.start)%1000===0&&Date.parse(r.end)%1000===0&&Date.parse(r.end)-Date.parse(r.start)>=27*86400000&&Date.parse(r.end)-Date.parse(r.start)<=32*86400000&&int(r.count,200)&&typeof r.blocked==="boolean"&&pending(r)&&(!r.pendingAt||Date.parse(r.pendingAt)>=Date.parse(r.start)&&Date.parse(r.pendingAt)<Date.parse(r.end));
   else valid=++days<=400&&keys(r,["_id","count"])&&day(r._id)&&int(r.count,5);
  }else if(name==="github_evidence_request_budget"){
   valid=keys(r,["_id","count","blocked"],["pendingId","pendingAt"])&&utc(r._id)&&/^\d{4}-\d{2}-\d{2}T\d{2}:00:00Z$/.test(r._id)&&int(r.count,12)&&typeof r.blocked==="boolean"&&pending(r)&&(!r.pendingAt||Date.parse(r.pendingAt)>=Date.parse(r._id)&&Date.parse(r.pendingAt)<Date.parse(r._id)+3600000);
  }else if(name==="career_ai_quota"){
   valid=keys(r,["_id","revision","day","month","dailyRequests","monthlyRequests","dailyTokens","monthlyTokens","nextAllowedAt","spacingSeconds"],["blockedAt","pendingId","pendingAt"])&&r._id==="groq-copilot-v1"&&int(r.revision,1000000000)&&day(r.day)&&r.month===r.day.slice(0,7)&&int(r.dailyRequests,1000000)&&int(r.monthlyRequests,1000000)&&r.dailyRequests<=r.monthlyRequests&&int(r.dailyTokens,1000000000)&&int(r.monthlyTokens,1000000000)&&r.dailyTokens<=r.monthlyTokens&&utc(r.nextAllowedAt)&&r.spacingSeconds===90&&(r.blockedAt==null||utc(r.blockedAt))&&pending(r);
  }
  if(!valid)deny("INVALID_PROVIDER_LEDGER");
 }
}
function plan(inv,options){
 if(!inv||!options||!DB.test(options.expectedDb||"")||inv.database!==options.expectedDb)deny("WRONG_DATABASE");
 if(!OWNER.test(options.ownerId||"")||!revision(options.authVersion)||options.authVersion<1)deny("INVALID_PENDING_ID_OR_VERSION");
 if(!inv.counts||typeof inv.counts!=="object"||Array.isArray(inv.counts))deny("COUNTS_MISSING");
 for(const [collection,count] of Object.entries(inv.counts)){
  if(!Number.isSafeInteger(count)||count<0)deny("INVALID_COUNT");
  if(Object.hasOwn(PERMITTED,collection)){if(count>PERMITTED[collection])deny("COLLECTION_BOUND");}
  else if(Object.hasOwn(GLOBAL,collection)){if(count>GLOBAL[collection])deny("COLLECTION_BOUND");}
  else if(!EMPTY.has(collection))deny("UNKNOWN_COLLECTION");
  else if(count!==0)deny("UNEXPECTED_STUDENT_DATA");
 }
 const counts=inv.counts;
 const rows=inv.rows;
 if(!rows||!Array.isArray(rows.users)||rows.users.length!==counts.users||rows.users.length===0)deny("USER_INVENTORY_MISMATCH");
 const byId=new Map(),emails=new Set();
 for(const u of rows.users){
  if(!OWNER.test(u.id||"")||!validEmail(u.email)||byId.has(u.id)||emails.has(u.email)||u.role!=="STUDENT"||u.ownershipSchema!==1||
   !revision(u.authVersion)||u.privacyVersion!=="full-v1"||!date(u.consentAt)||u.adultAt!==u.consentAt||
   !((u.active===true&&u.pending===false)||(u.active===false&&u.pending===true)))deny("AMBIGUOUS_ACCOUNT");
  byId.set(u.id,u);emails.add(u.email);
 }
 for(const name of Object.keys(LEDGERS))validateLedger(name,rows[name]??[],counts[name]??0);
 const target=byId.get(options.ownerId);
 if(!target||target.active!==false||target.pending!==true||target.authVersion!==options.authVersion)deny("PENDING_ACCOUNT_MISMATCH");
 const selected={};
 for(const collection of OWNED){
  const items=rows[collection];
  if(!Array.isArray(items)||items.length!==(counts[collection]??0))deny("ROW_INVENTORY_MISMATCH");
  let matches=0;const seen=new Set(),ownerCounts=new Map();
  for(const r of items){
   const key=collection==="account_tokens"?r.accountId:r.ownerAccountId;const u=byId.get(key);
   if(!id(r.id)||seen.has(r.id)||!u||u.email!==r.email)deny("UNBOUND_OR_MISMATCHED_ROW");
   seen.add(r.id);
   if(collection==="beta_owned_creation_limits"&&(!["projects","applications"].includes(r.resource)||r.id!==`beta-create:${r.resource}:${key}`||!revision(r.count)||r.count>(r.resource==="projects"?50:100)))deny("INVALID_CREATION_LIMIT");
   const count=(ownerCounts.get(key)||0)+1;ownerCounts.set(key,count);
   const bound=SINGLETONS.has(collection)?1:collection==="resume_portfolio"?3:collection==="interview_practice_sessions"?12:collection==="career_ai_copilot_results"?10:collection==="local_roadmap_completions"?250:collection==="account_tokens"?40:collection==="beta_owned_creation_limits"?2:collection==="projects"?50:collection==="applications"?100:500;
   if(count>bound)deny("OWNER_COLLECTION_BOUND");
   if(key===target.id)matches++;
  }
  selected[collection]=matches;
 }
 return Object.freeze({status:"READ_ONLY_INVENTORY_OK",manualDeletionEligible:options.quiesced===true,
   pendingRecordCount:1,deleteCounts:Object.freeze({...selected,users:1}),
   retainCounts:Object.freeze({beta_invitation_claims:counts.beta_invitation_claims??0,auth_rate_windows:counts.auth_rate_windows??0,...Object.fromEntries(Object.keys(GLOBAL).map(k=>[k,counts[k]??0]))}),
   note:"No rows were deleted. Verify maintenance and separately authorize exact manual removal."});
}
module.exports={plan,PERMITTED,EMPTY,GLOBAL,OWNED,LEDGERS};
