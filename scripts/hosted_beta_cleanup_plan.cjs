"use strict";
// Pure validation and counts only: no database connection or delete methods.
const DB=/^careeros_hosted_beta_[a-z0-9_]{3,17}$/;
const OWNER=/^[0-9a-f]{24}$/;
const PERMITTED=Object.freeze({users:5,student_profiles:5,local_roadmap_completions:1250,account_tokens:200,beta_invitation_claims:5,auth_rate_windows:5000});
const EMPTY=new Set(["skill_gap_analysis","resumes","resume_portfolio","resume_builder_drafts","resume_analysis","resume_refinements","ats_analysis","roadmaps","career_insights","projects","applications","interview_sessions","interview_practice_sessions","career_ai_copilot_results","career_ai_conversations","career_guided_plans","career_progress_snapshots","career_explorer_saved","professional_records","career_notification_state","help_feedback_logs","learning_resources","learning_videos","project_blueprints","repository_evidence","repository_evidence_cache"]);
const OWNED=Object.freeze(["student_profiles","local_roadmap_completions","account_tokens"]);
const deny=code=>{throw new Error("BETA_CLEANUP_REFUSED:"+code);};
const validEmail=e=>typeof e==="string"&&e===e.trim().toLowerCase()&&e.length<=254&&/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(e);
const revision=v=>Number.isSafeInteger(v)&&v>=0;
const date=v=>typeof v==="string"&&Number.isFinite(Date.parse(v));
const id=v=>typeof v==="string"&&v.length>0&&v.length<=256;
function plan(inv,options){
 if(!inv||!options||!DB.test(options.expectedDb||"")||inv.database!==options.expectedDb)deny("WRONG_DATABASE");
 if(!OWNER.test(options.ownerId||"")||!revision(options.authVersion)||options.authVersion<1)deny("INVALID_PENDING_ID_OR_VERSION");
 if(!inv.counts||typeof inv.counts!=="object"||Array.isArray(inv.counts))deny("COUNTS_MISSING");
 for(const [collection,count] of Object.entries(inv.counts)){
  if(!Number.isSafeInteger(count)||count<0)deny("INVALID_COUNT");
  if(Object.hasOwn(PERMITTED,collection)){if(count>PERMITTED[collection])deny("COLLECTION_BOUND");}
  else if(!EMPTY.has(collection))deny("UNKNOWN_COLLECTION");
  else if(count!==0)deny("UNEXPECTED_STUDENT_DATA");
 }
 const counts=inv.counts;
 const rows=inv.rows;
 if(!rows||!Array.isArray(rows.users)||rows.users.length!==counts.users||rows.users.length===0)deny("USER_INVENTORY_MISMATCH");
 const byId=new Map(),emails=new Set();
 for(const u of rows.users){
  if(!OWNER.test(u.id||"")||!validEmail(u.email)||byId.has(u.id)||emails.has(u.email)||u.role!=="STUDENT"||u.ownershipSchema!==1||
   !revision(u.authVersion)||u.privacyVersion!=="beta-v1"||!date(u.consentAt)||u.adultAt!==u.consentAt||
   !((u.active===true&&u.pending===false)||(u.active===false&&u.pending===true)))deny("AMBIGUOUS_ACCOUNT");
  byId.set(u.id,u);emails.add(u.email);
 }
 const target=byId.get(options.ownerId);
 if(!target||target.active!==false||target.pending!==true||target.authVersion!==options.authVersion)deny("PENDING_ACCOUNT_MISMATCH");
 const selected={};
 for(const collection of OWNED){
  const items=rows[collection];
  if(!Array.isArray(items)||items.length!==(counts[collection]??0))deny("ROW_INVENTORY_MISMATCH");
  let matches=0;const seen=new Set(),profileOwners=new Set();
  for(const r of items){
   const key=collection==="account_tokens"?r.accountId:r.ownerAccountId;const u=byId.get(key);
   if(!id(r.id)||seen.has(r.id)||!u||u.email!==r.email)deny("UNBOUND_OR_MISMATCHED_ROW");
   seen.add(r.id);
   if(collection==="student_profiles"){if(profileOwners.has(key))deny("DUPLICATE_PROFILE");profileOwners.add(key);}
   if(key===target.id)matches++;
  }
  selected[collection]=matches;
 }
 return Object.freeze({status:"READ_ONLY_INVENTORY_OK",manualDeletionEligible:options.quiesced===true,
   pendingRecordCount:1,deleteCounts:Object.freeze({...selected,users:1}),
   retainCounts:Object.freeze({beta_invitation_claims:counts.beta_invitation_claims??0,auth_rate_windows:counts.auth_rate_windows??0}),
   note:"No rows were deleted. Verify maintenance and separately authorize exact manual removal."});
}
module.exports={plan,PERMITTED,EMPTY,OWNED};
