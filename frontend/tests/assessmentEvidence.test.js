import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {completedPracticeLink,ownedCompletedSession,completedPracticeEvidence,practiceTopicEvidence} from "../src/utils/assessmentEvidence.js";
const bank=JSON.parse(readFileSync(new URL("../../backend/src/main/resources/interview-practice-bank.json",import.meta.url),"utf8"));
const id="12345678-1234-4abc-8abc-123456789abc",other="12345678-1234-4abc-8abc-123456789abd",third="12345678-1234-4abc-8abc-123456789abe";
const summary={total:3,objectiveAnswered:2,objectiveCorrect:1,writtenAnswered:1,selfReviewed:1};
const session=(key,role,status="COMPLETED",version=bank.version)=>({id:key,context:{role,level:"Beginner"},status,mode:"GUIDED",bankVersion:version,summary});
test("only exact owned completed UUID session links; malformed foreign or in-progress IDs do not open",()=>{
 const rows=[session(id,"Backend Engineer"),session(other,"Backend Engineer","IN_PROGRESS")];
 assert.equal(completedPracticeLink(id),"/interview-prep?session="+id);
 assert.equal(completedPracticeLink("https://evil.test"),null);
 assert.deepEqual(ownedCompletedSession("?session="+id,rows),{requested:true,id});
 for(const q of ["?session="+other,"?session="+third,"?session=invalid","?session="+id+"&session="+id])assert.deepEqual(ownedCompletedSession(q,rows),{requested:true,id:null});
 assert.deepEqual(ownedCompletedSession("?project=x",rows),{requested:false,id:null});
});
test("relevant completed session counts stay per session, role aliases and general distinct; missing not zero",()=>{
 const general=session(other,""),foreign=session(third,"Frontend Engineer");
 const out=completedPracticeEvidence([session(id,"Backend Developer"),general,foreign,session(id,"Backend Engineer")],"Backend Engineer");
 assert.equal(out.length,2);assert.equal(out[0].scope,"CURRENT_ROLE");assert.equal(out[0].objectiveCorrect,1);assert.equal(out[1].scope,"GENERAL");
 assert.equal(completedPracticeEvidence(null),null);
 const unknown=completedPracticeEvidence([{...session(id,"Backend Engineer"),bankVersion:"obsolete",summary:{total:3,objectiveAnswered:2,objectiveCorrect:2,writtenAnswered:1,selfReviewed:2}}])[0];
 assert.equal(unknown.objectiveCorrect,null);assert.equal(unknown.writtenSelfReviewed,null);
});
test("topic rows use recorded exact objective outcomes, not skipped or unscored answers; no averaging levels",()=>{
 const q=bank.questions.find(q=>q.id==="apt-pct-1"),second=bank.questions.find(q=>q.id==="apt-prob-1"),written=bank.questions.find(q=>q.id==="hr-intro-1");
 const detail={status:"COMPLETED",bankVersion:bank.version,questions:[q,second,written],responses:[
  {questionId:q.id,state:"ANSWERED",selectedOption:q.correctOption,objectiveResult:"CORRECT"},
  {questionId:second.id,state:"SKIPPED",selectedOption:null,objectiveResult:null},
  {questionId:written.id,state:"ANSWERED",selfReview:"OK",objectiveResult:"NOT_SCORED"}]};
 const result=practiceTopicEvidence(detail);assert.equal(result.unavailable,0);assert.equal(result.rows.length,3);
 assert.deepEqual(result.rows[0],{category:"APTITUDE",topic:q.topic,level:q.level,objectiveTotal:1,assessed:1,correct:1,notScored:0,writtenAnswered:0,writtenSelfReviewed:0});
 assert.equal(result.rows[1].assessed,0);assert.equal(result.rows[1].notScored,1);
 assert.equal(result.rows[2].writtenSelfReviewed,1);assert.equal(result.rows[2].assessed,0);
 assert.equal(practiceTopicEvidence({...detail,status:"IN_PROGRESS"}),null);
 assert.equal(practiceTopicEvidence({...detail,bankVersion:"legacy"}),null);
 const changed=practiceTopicEvidence({...detail,questions:[{...q,prompt:"changed definition"},second,written]});assert.equal(changed.unavailable,1);assert.equal(changed.rows.length,2);
});
