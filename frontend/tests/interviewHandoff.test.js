import test from "node:test";
import assert from "node:assert/strict";
import {setAccount} from "../src/services/session.js";
import {interviewPrepPath,interviewSelection,openInterviewOpportunity,consumeInterviewHandoff,openInterviewResume,consumeInterviewResumeHandoff} from "../src/utils/interviewHandoff.js";
const a={id:"owned-app",rounds:[{id:"round-one"}]},p={id:"project-owned"};
test("exact allowlisted IDs select only records in the authorized lists, not arbitrary paths",()=>{
 assert.equal(interviewPrepPath({application:a.id,round:"round-one",project:p.id}),"/interview-prep?application=owned-app&round=round-one&project=project-owned");
 assert.equal(interviewPrepPath({application:"../foreign",round:"x",project:"foo/bar"}),"/interview-prep");
 assert.deepEqual(interviewSelection("?application=owned-app&round=round-one&project=project-owned",[a],[p]),{application:a,round:a.rounds[0],project:p,unavailable:false});
 assert.deepEqual(interviewSelection("?application=foreign&round=round-one&project=other",[a],[p]),{application:null,round:null,project:null,unavailable:true});
 assert.equal(interviewSelection("?application=owned-app&round=foreign",[a],[p]).unavailable,true);
});
test("manual listing handoff remains opaque and one-use, never accepts provider text",()=>{
 const account={email:"sample@example.test"};setAccount(account);
 const context={role:"Research Intern",company:"Example Lab",type:"INTERNSHIP",requirements:"Python or Java\nExplain evaluation",source:"manual"};
 let call;const nav=(...args)=>call=args;
 assert.equal(openInterviewOpportunity(nav,{...context,source:"provider"},account),false);
 assert.equal(openInterviewOpportunity(nav,{...context,source:"metadata"},account),false);
 assert.equal(openInterviewOpportunity(nav,{...context,source:"metadata",requirements:""},account),true);
 assert.equal(consumeInterviewHandoff(call[1].state.interviewOpportunityHandoffId,account).requirements,"");
 assert.equal(openInterviewOpportunity(nav,context,account),true);
 assert.equal(call[0],"/interview-prep");assert.equal(Object.keys(call[1].state).length,1);assert.ok(!JSON.stringify(call).includes(context.requirements));
 const id=call[1].state.interviewOpportunityHandoffId;
 assert.equal(consumeInterviewHandoff("forged",account),null);
 assert.deepEqual(consumeInterviewHandoff(id,account),{role:context.role,company:context.company,type:context.type,requirements:context.requirements});
 assert.equal(consumeInterviewHandoff(id,account),null);
 assert.equal(openInterviewOpportunity(nav,context,account),true);const id2=call[1].state.interviewOpportunityHandoffId;
 setAccount({...account});assert.equal(consumeInterviewHandoff(id2),null);
 assert.equal(openInterviewOpportunity(nav,{...context,requirements:"x".repeat(5001)}),false);
 setAccount(null);
});

test("Resume handoff is exact version metadata only, single use, distinct from listing handoff",()=>{
 const account={email:"owner@example.test"};setAccount(account);
 let call;const nav=(...args)=>call=args;
 const row={recordId:"primary",primary:true,uploadedAt:"2026-12-01T10:20:30",fileName:"private.pdf",text:"PRIVATE_TEXT"};
 assert.equal(openInterviewResume(nav,row,account),true);
 const id=call[1].state.interviewResumeHandoffId;
 assert.equal(consumeInterviewHandoff(id,account),null);
 assert.ok(!JSON.stringify(call).includes("private.pdf")&&!JSON.stringify(call).includes("PRIVATE_TEXT"));
 assert.deepEqual(consumeInterviewResumeHandoff(id,account),{resumeSource:"PRIMARY",resumeRecordId:null,resumeUploadedAt:row.uploadedAt});
 assert.equal(consumeInterviewResumeHandoff(id,account),null);
 assert.equal(openInterviewResume(nav,{...row,uploadedAt:null},account),false);
 setAccount(null);
});
