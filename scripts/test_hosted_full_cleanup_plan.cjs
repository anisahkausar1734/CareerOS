"use strict";
const {test}=require('node:test');
const assert=require('node:assert/strict');
const {plan,PERMITTED,EMPTY,OWNED}=require('./hosted_full_cleanup_plan.cjs');
const db='careeros_hosted_full_fixture',A='0123456789abcdef01234567',B='0123456789abcdef01234568';
const options={expectedDb:db,ownerId:A,authVersion:3,quiesced:true};
const user=(id,email,active,version)=>({id,email,active,pending:!active,role:'STUDENT',ownershipSchema:1,privacyVersion:'full-v1',authVersion:version,consentAt:'2026-12-30T00:00:00Z',adultAt:'2026-12-30T00:00:00Z'});
function fixture(){
 const counts={users:2,beta_invitation_claims:2,auth_rate_windows:8,learning_resources:1},rows={users:[user(A,'a@example.test',false,3),user(B,'b@example.test',true,1)]};
 for(const name of OWNED){const token=name==='account_tokens';rows[name]=[{id:'a',email:'a@example.test',[token?'accountId':'ownerAccountId']:A},{id:'b',email:'b@example.test',[token?'accountId':'ownerAccountId']:B}];counts[name]=2;if(name==="beta_owned_creation_limits"){for(const [i,id] of [A,B].entries())Object.assign(rows[name][i],{id:`beta-create:projects:${id}`,resource:"projects",count:1});}}
 return {database:db,counts,rows};
}
test('all full private collection families counted by exact owner and no records disclosed',()=>{
 const out=plan(fixture(),options);for(const k of OWNED)assert.equal(out.deleteCounts[k],1);
 assert.equal(out.retainCounts.beta_invitation_claims,2);assert.equal(out.retainCounts.auth_rate_windows,8);assert.equal(out.retainCounts.learning_resources,1);
 assert.equal(out.manualDeletionEligible,true);assert.equal(plan(fixture(),{...options,quiesced:false}).manualDeletionEligible,false);assert(!JSON.stringify(out).includes('example.test'));assert(!JSON.stringify(out).includes(A));
});
test('wrong namespace, legacy, AI, global provider cache or unknown refuses',()=>{
 assert.throws(()=>plan(fixture(),{...options,expectedDb:'careeros_hosted_beta_fixture'}),/WRONG_DATABASE/);
 for(const name of EMPTY){const f=fixture();f.counts[name]=1;assert.throws(()=>plan(f,options),/UNEXPECTED_STUDENT_DATA/);}
 const f=fixture();f.counts.unreviewed=0;assert.throws(()=>plan(f,options),/UNKNOWN_COLLECTION/);
});
test('each immutable owner binding, token-specific field, duplicate or stale rejects',()=>{
 for(const name of OWNED){const f=fixture();delete f.rows[name][0][name==='account_tokens'?'accountId':'ownerAccountId'];assert.throws(()=>plan(f,options),/UNBOUND_OR_MISMATCHED/);}
 let f=fixture();f.rows.resume_portfolio[0].email='b@example.test';assert.throws(()=>plan(f,options),/UNBOUND_OR_MISMATCHED/);
 f=fixture();f.rows.users[0].privacyVersion='beta-v1';assert.throws(()=>plan(f,options),/AMBIGUOUS_ACCOUNT/);
 assert.throws(()=>plan(fixture(),{...options,authVersion:2}),/PENDING_ACCOUNT_MISMATCH/);
});
test('row completeness, singleton and archive per-owner cap fail closed',()=>{
 let f=fixture();f.rows.resumes.pop();assert.throws(()=>plan(f,options),/ROW_INVENTORY_MISMATCH/);
 f=fixture();f.counts.resumes++;f.rows.resumes.push({...f.rows.resumes[0],id:'c'});assert.throws(()=>plan(f,options),/OWNER_COLLECTION_BOUND/);
 f=fixture();for(let i=0;i<3;i++){f.counts.resume_portfolio++;f.rows.resume_portfolio.push({...f.rows.resume_portfolio[0],id:'new-'+i});}assert.throws(()=>plan(f,options),/OWNER_COLLECTION_BOUND/);
 f=fixture();f.counts.projects=PERMITTED.projects+1;assert.throws(()=>plan(f,options),/COLLECTION_BOUND/);
});

test("creation limit owner and bounded values are checked",()=>{let f=fixture();f.rows.beta_owned_creation_limits[0].count=51;assert.throws(()=>plan(f,options),/INVALID_CREATION_LIMIT/);f=fixture();f.rows.beta_owned_creation_limits[0].resource="unknown";assert.throws(()=>plan(f,options),/INVALID_CREATION_LIMIT/);});


function providerFixture(){
 const f=fixture(),at="2026-12-30T09:02:03Z",pendingId="a1234567-1234-4234-8234-123456789abc";
 f.rows.jsearch_request_budget=[{_id:"billing-cycle",start:"2026-12-22T11:10:00Z",end:"2027-01-22T11:10:00Z",count:4,blocked:true,pendingId,pendingAt:at},{_id:"2026-12-30",count:1}];
 f.rows.github_evidence_request_budget=[{_id:"2026-12-30T09:00:00Z",count:2,blocked:false,pendingId,pendingAt:at}];
 f.rows.career_ai_quota=[{_id:"groq-copilot-v1",revision:2,day:"2026-12-30",month:"2026-12",dailyRequests:1,monthlyRequests:2,dailyTokens:7168,monthlyTokens:14336,nextAllowedAt:"2026-12-30T09:03:33Z",spacingSeconds:90,blockedAt:null,pendingId,pendingAt:at}];
 for(const k of ["jsearch_request_budget","github_evidence_request_budget","career_ai_quota"])f.counts[k]=f.rows[k].length;
 return f;
}
test("global quotas retained as aggregate-only counts, own AI results erased",()=>{
 const result=plan(providerFixture(),options);
 assert.equal(result.deleteCounts.career_ai_copilot_results,1);
 assert.equal(result.retainCounts.jsearch_request_budget,2);
 assert.equal(result.retainCounts.github_evidence_request_budget,1);
 assert.equal(result.retainCounts.career_ai_quota,1);
 assert(!JSON.stringify(result).includes("groq-copilot-v1"));
 assert(!JSON.stringify(result).includes("pendingId"));
});
test("unknown ledger fields, invalid timestamps/counts, or mismatched pending pairs refuse",()=>{
 for(const alter of [
 f=>f.rows.jsearch_request_budget[0].privateDescription="SECRET",
 f=>f.rows.jsearch_request_budget[1]._id="2026-02-30",
 f=>f.rows.jsearch_request_budget[1].count=6,
 f=>f.rows.jsearch_request_budget[0].end="2027-02-22T11:10:00Z",
 f=>delete f.rows.jsearch_request_budget[0].pendingAt,
 f=>f.rows.jsearch_request_budget[0].pendingId="not-uuid",
 f=>f.rows.jsearch_request_budget[0].pendingAt="2026-12-21T10:01:00Z",
 f=>f.rows.jsearch_request_budget[1].pendingId="a1234567-1234-4234-8234-123456789abc",
 f=>delete f.rows.github_evidence_request_budget[0].blocked,
 f=>delete f.rows.github_evidence_request_budget[0].pendingAt,
 f=>f.rows.github_evidence_request_budget[0].pendingAt="2026-12-30T10:01:00Z",
 f=>f.rows.career_ai_quota[0].monthlyRequests=0,
 f=>f.rows.career_ai_quota[0].spacingSeconds=60,
 f=>f.rows.career_ai_quota[0].month="2026-11",
 f=>f.rows.career_ai_quota[0].nextAllowedAt="not-date"
 ]){const f=providerFixture();alter(f);assert.throws(()=>plan(f,options),/INVALID_PROVIDER_LEDGER/);}
 const missing=providerFixture();missing.rows.career_ai_quota=[];assert.throws(()=>plan(missing,options),/LEDGER_INVENTORY_MISMATCH/);
});
test("maximum AI result rows per owner and unsupported thread persistence",()=>{
 const f=providerFixture();for(let i=0;i<10;i++)f.rows.career_ai_copilot_results.push({...f.rows.career_ai_copilot_results[0],id:"slot-"+i});f.counts.career_ai_copilot_results+=10;
 assert.throws(()=>plan(f,options),/OWNER_COLLECTION_BOUND/);
 const threads=fixture();threads.counts.career_ai_conversations=1;assert.throws(()=>plan(threads,options),/UNEXPECTED_STUDENT_DATA/);
});
