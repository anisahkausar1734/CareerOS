const test=require("node:test"),assert=require("node:assert/strict");
const {plan}=require("./hosted_beta_cleanup_plan.cjs");
const A="0123456789abcdef01234567",B="0123456789abcdef01234568",DB="careeros_hosted_beta_smoke",AT="2026-12-28T00:00:00Z";
const user=(id,email,active,pending,authVersion)=>({id,email,role:"STUDENT",ownershipSchema:1,active,pending,authVersion,privacyVersion:"beta-v1",consentAt:AT,adultAt:AT});
const fixture=()=>({database:DB,counts:{users:2,student_profiles:2,local_roadmap_completions:2,account_tokens:1,beta_invitation_claims:2,auth_rate_windows:3,skill_gap_analysis:0,resumes:0},rows:{
 users:[user(A,"a@example.test",false,true,3),user(B,"b@example.test",true,false,0)],
 student_profiles:[{id:"profile-a",email:"a@example.test",ownerAccountId:A},{id:"profile-b",email:"b@example.test",ownerAccountId:B}],
 local_roadmap_completions:[{id:"road-a",email:"a@example.test",ownerAccountId:A},{id:"road-b",email:"b@example.test",ownerAccountId:B}],
 account_tokens:[{id:"token-a",email:"a@example.test",accountId:A}]
}});
const options={expectedDb:DB,ownerId:A,authVersion:3,quiesced:true};
test("exact owner pending dry-run only counts, preserves other account and invite/rate ledgers",()=>{
 const result=plan(fixture(),options);assert.equal(result.manualDeletionEligible,true);assert.deepEqual(result.deleteCounts,{student_profiles:1,local_roadmap_completions:1,account_tokens:1,users:1});assert.deepEqual(result.retainCounts,{beta_invitation_claims:2,auth_rate_windows:3});assert(!JSON.stringify(result).includes(A));assert(!JSON.stringify(result).includes("example.test"));assert.equal(plan(fixture(),{...options,quiesced:false}).manualDeletionEligible,false);
});
test("wrong database, unknown collection and any persisted nonbeta data refuse",()=>{
 const w=fixture();w.database="careeros";assert.throws(()=>plan(w,options),/WRONG_DATABASE/);
 for(const key of ["resumes","projects","skill_gap_analysis","career_explorer_saved","career_ai_copilot_results"]){const f=fixture();f.counts[key]=1;assert.throws(()=>plan(f,options),/UNEXPECTED_STUDENT_DATA/);}
 const f=fixture();f.counts.unreviewed=0;assert.throws(()=>plan(f,options),/UNKNOWN_COLLECTION/);
});
test("unbound, mismatched foreign email, duplicate profile, missing data and stale revision refuse",()=>{
 const f=fixture();f.rows.student_profiles[0].ownerAccountId=null;assert.throws(()=>plan(f,options),/UNBOUND_OR_MISMATCHED_ROW/);
 const cross=fixture();cross.rows.account_tokens[0].accountId=B;assert.throws(()=>plan(cross,options),/UNBOUND_OR_MISMATCHED_ROW/);
 const duplicate=fixture();duplicate.rows.student_profiles[1]={id:"p2",email:"a@example.test",ownerAccountId:A};assert.throws(()=>plan(duplicate,options),/DUPLICATE_PROFILE/);
 assert.throws(()=>plan(fixture(),{...options,authVersion:2}),/PENDING_ACCOUNT_MISMATCH/);
 const count=fixture();count.counts.student_profiles=3;assert.throws(()=>plan(count,options),/ROW_INVENTORY_MISMATCH/);
});
test("active/nonpending, invalid beta consent/src schema and collection caps refuse",()=>{
 assert.throws(()=>plan(fixture(),{...options,ownerId:B,authVersion:1}),/PENDING_ACCOUNT_MISMATCH/);
 const f=fixture();f.rows.users[0].privacyVersion=null;assert.throws(()=>plan(f,options),/AMBIGUOUS_ACCOUNT/);
 const capped=fixture();capped.counts.auth_rate_windows=5001;assert.throws(()=>plan(capped,options),/COLLECTION_BOUND/);
});
