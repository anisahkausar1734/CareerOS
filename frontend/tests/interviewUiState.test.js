import test from "node:test";
import assert from "node:assert/strict";
import {emptyPractice,resumeChoices,resumeKey,validBank,ownedPracticeContext,practicePayload,sessionSummary,savedRevisionNotes,revisionNoteCount,practicedStats,upcomingInterviewRounds,makeVolatilePractice,volatileAction} from "../src/utils/interviewUiState.js";
const bank={version:"interview-practice-v1",questions:[{id:"apt-1",category:"APTITUDE",topic:"Aptitude",level:"Beginner",prompt:"Choose one.",kind:"OBJECTIVE",hint:"Think",checkpoints:["Explanation"],options:[{id:"a",label:"A"},{id:"b",label:"B"}]},{id:"hr-1",category:"HR",topic:"Teamwork",level:"Beginner",prompt:"Explain.",kind:"WRITTEN",hint:"Example",checkpoints:["Situation"],options:[]}]};
const resumes=resumeChoices({resumeFileName:"my.pdf",uploadedAt:"2026-12-27T12:00:00"},[{recordId:"f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb",fileName:"other.pdf",uploadedAt:"2026-12-26T11:00:00"}]);
test("only exact owned context IDs and selected Resume timestamp enter payload, not private text",()=>{
 const config={...emptyPractice(),source:"APPLICATION",applicationId:"own",roundId:"round-a",resumeKey:resumeKey(resumes[1]),role:"Engineer",requirements:"private raw text",company:"private company",useProfile:true};
 const records={profile:{currentYear:"3rd Year",skills:["private"]},applications:[{id:"own",rounds:[{id:"round-a"}]}],resumes};
 const context=ownedPracticeContext(config,records);
 assert.equal(context.applicationId,"own");assert.equal(context.roundId,"round-a");assert.equal(context.resumeRecordId,resumes[1].recordId);assert.equal(context.resumeUploadedAt,resumes[1].uploadedAt);assert.equal(context.studentStage,"3rd Year");
 const payload=practicePayload({config,context,bank,questionIds:["apt-1"],operationId:"operation"});
 assert.equal(JSON.stringify(payload).includes("private"),false);
 assert.equal(ownedPracticeContext({...config,applicationId:"foreign"},records),null);
 assert.equal(ownedPracticeContext({...config,roundId:"foreign"},records),null);
 assert.equal(ownedPracticeContext({...config,resumeKey:resumeKey({...resumes[1],uploadedAt:"stale"})},records),null);
});
test("bank rejects duplicate IDs and unauthorized question IDs",()=>{
 assert.equal(validBank(bank),true);
 assert.equal(validBank({...bank,questions:[bank.questions[0],bank.questions[0]]}),false);
 const config=emptyPractice(),context=ownedPracticeContext(config,{});
 assert.equal(practicePayload({config,context,bank,questionIds:["missing"],operationId:"operation"}),null);
});
test("volatile simulation scored only when concluded, objective and written remain separate",()=>{
 const config={...emptyPractice(),mode:"SIMULATION"},context=ownedPracticeContext(config,{});
 let s=makeVolatilePractice(bank,practicePayload({config,context,bank,questionIds:["apt-1","hr-1"],operationId:"operation"}));
 s=volatileAction(s,{expectedRevision:s.revision,action:"ANSWER",questionId:"apt-1",selectedOption:"a"},()=> "CORRECT");
 assert.equal(sessionSummary(s).objectiveCorrect,null);assert.equal(s.summary.answered,1);
 s=volatileAction(s,{expectedRevision:s.revision,action:"CONTINUE"});
 s=volatileAction(s,{expectedRevision:s.revision,action:"ANSWER",questionId:"hr-1",answer:"My actual account"});
 assert.equal(s.summary.writtenAnswered,1);assert.equal(s.responses[1].objectiveResult,"NOT_SCORED");
 s=volatileAction(s,{expectedRevision:s.revision,action:"COMPLETE"});
 assert.equal(s.summary.objectiveCorrect,1);assert.equal(s.summary.objectiveAnswered,1);assert.equal(s.summary.writtenAnswered,1);
 assert.deepEqual(practicedStats([s]),{questions:2,sessions:1,simulations:1});
 const unchanged=volatileAction(s,{expectedRevision:s.revision-1,action:"NOTE",questionId:"hr-1",note:"stale"});assert.equal(unchanged,s);
});
test("upcoming rounds only actual dated active interview records",()=>{
 const a={id:"a",rounds:[{id:"r",type:"TECHNICAL_INTERVIEW",status:"SCHEDULED",date:"2026-12-28"},{id:"other",type:"CODING_ASSESSMENT",status:"SCHEDULED",date:"2026-12-28"}]};
 assert.equal(upcomingInterviewRounds([a,{...a,id:"archived",archived:true}],"2026-12-27").length,1);
 assert.equal(upcomingInterviewRounds([a],"2026-12-29").length,0);
});

test("revision note shortcuts use only saved notes associated with existing questions",()=>{
 const config=emptyPractice(),context=ownedPracticeContext(config,{});
 let s=makeVolatilePractice(bank,practicePayload({config,context,bank,questionIds:["apt-1","hr-1"],operationId:"operation"}));
 assert.equal(revisionNoteCount(s),0);
 assert.deepEqual(savedRevisionNotes(s),[]);
 s=volatileAction(s,{expectedRevision:s.revision,action:"NOTE",questionId:"hr-1",note:"  Review teamwork  "});
 assert.equal(revisionNoteCount(s),1);
 assert.equal(s.responses[1].note,"Review teamwork");
 assert.deepEqual(savedRevisionNotes(s).map(({question,index})=>[question.id,index]),[["hr-1",1]]);
 assert.equal(sessionSummary({questionIds:s.questionIds,summary:s.summary}).savedNoteCount,1);
 assert.equal(sessionSummary({questionIds:s.questionIds,summary:{total:2}}).savedNoteCount,null);
 assert.equal(sessionSummary({questionIds:s.questionIds,summary:{total:2,savedNoteCount:3}}).savedNoteCount,null);
 s=volatileAction(s,{expectedRevision:s.revision,action:"COMPLETE"});
 s=volatileAction(s,{expectedRevision:s.revision,action:"NOTE",questionId:"hr-1",note:"   "});
 assert.equal(revisionNoteCount(s),0);
 assert.deepEqual(savedRevisionNotes(s),[]);
});

test("volatile skip atomically advances, preserves notes, wraps and completes with no missed questions",()=>{
 const extra={...bank.questions[1],id:"hr-2"},b={...bank,questions:[...bank.questions,extra]},config=emptyPractice(),context=ownedPracticeContext(config,{});
 let s=makeVolatilePractice(b,practicePayload({config,context,bank:b,questionIds:["apt-1","hr-1","hr-2"],operationId:"skip"}));
 const change=(action,questionId,extra={})=>{s=volatileAction(s,{expectedRevision:s.revision,action,questionId,...extra});};
 change("REVISIT","hr-2");change("NOTE","hr-2",{note:"Remember this"});change("BOOKMARK","hr-2",{bookmark:true});
 change("SKIP","hr-2");
 assert.equal(s.currentIndex,0);assert.equal(s.status,"IN_PROGRESS");assert.equal(s.summary.skipped,1);
 assert.equal(s.responses[2].note,"Remember this");assert.equal(s.responses[2].bookmarked,true);
 const unchanged=s;
 change("SKIP","hr-2");assert.equal(s,unchanged);
 change("REVISIT","hr-2");const revisited=s;change("SKIP","hr-2");assert.equal(s,revisited);
 change("ANSWER","hr-2",{answer:"Actual explanation"});assert.equal(s.summary.skipped,0);
 change("REVISIT","apt-1");change("SKIP","apt-1");assert.equal(s.currentIndex,1);
 change("SKIP","hr-1");assert.equal(s.status,"COMPLETED");assert.equal(s.summary.unanswered,0);
 assert.equal(s.summary.skipped,2);assert.equal(s.summary.answered,1);assert.ok(s.completedAt);assert.equal(s.canContinue,false);
 const completed=s;change("SKIP","hr-1");assert.equal(s,completed);
});
test("volatile one-question simulation skip finishes without scoring or requesting more actions",()=>{
 const config={...emptyPractice(),mode:"SIMULATION"},context=ownedPracticeContext(config,{});
 let s=makeVolatilePractice(bank,practicePayload({config,context,bank,questionIds:["apt-1"],operationId:"one-skip"}));
 s=volatileAction(s,{expectedRevision:s.revision,action:"SKIP",questionId:"apt-1"});
 assert.equal(s.status,"COMPLETED");assert.equal(s.summary.skipped,1);assert.equal(s.summary.objectiveAnswered,0);
 assert.equal(s.responses[0].objectiveResult,null);assert.ok(s.completedAt);
});
