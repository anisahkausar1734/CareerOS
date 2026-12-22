import {test} from "node:test";
import assert from "node:assert/strict";
import {levels,supportedPracticeRoles,resolvePracticeRole,practiceSet} from "../src/utils/interviewBank.js";
test("all reviewed role-level combinations have real distinct authored practice cards",()=>{
 const all=new Set();
 for(const role of supportedPracticeRoles)for(const level of levels){
   const first=practiceSet(role,level,0),second=practiceSet(role,level,1);
   assert.equal(first.role,role);assert.equal(first.level,level);
   assert.equal(first.questions.length,3);assert.equal(new Set(first.questions.map(q=>q.id)).size,3);
   assert.notDeepEqual(first.questions.map(q=>q.id),second.questions.map(q=>q.id));
   const ids=new Set();
   for(let round=0;round<first.setCount;round++)for(const q of practiceSet(role,level,round).questions){
       ids.add(q.id);all.add(q.id);assert.ok(q.question.length>30);assert.ok(q.hint.length>10);assert.ok(q.checkpoints.length>=2);assert.ok(q.checkpoints.every(c=>c.length>35));
   }
   assert.equal(ids.size,4);
 }
 assert.equal(all.size,72); // 6 authored role families x 3 levels x 4 cards, plus full-stack curated blend
});
test("aliases and role-specific content, difficulty is not relabeled",()=>{
 assert.equal(resolvePracticeRole("AI Engineer Intern").label,"AI/ML Engineer");
 assert.equal(resolvePracticeRole("Full stack developer").label,"Full-stack Developer");
 assert.equal(practiceSet("Backend Developer","Beginner").questions[0].topic,"HTTP");
 assert.equal(practiceSet("Frontend Developer","Beginner").questions[0].topic,"HTML");
 assert.equal(practiceSet("Data Analyst","Advanced").questions[0].topic,"Experiments");
 assert.equal(practiceSet("Data Scientist","Advanced").questions[0].topic,"Causal inference");
 assert.notDeepEqual(practiceSet("AI Engineer","Beginner").questions.map(q=>q.id),practiceSet("AI Engineer","Advanced").questions.map(q=>q.id));
});
test("unsupported roles, invalid difficulty and invalid rounds never fabricate a set",()=>{
 for(const role of ["Unknown role","",null,"Cybersecurity Engineer","backend developer at fictional company"])assert.equal(practiceSet(role,"Beginner"),null);
 assert.equal(practiceSet("Backend Developer","Expert"),null);
 assert.equal(practiceSet("Backend Developer","Beginner",-1),null);
 assert.deepEqual(practiceSet("Backend Developer","Beginner",4).questions,practiceSet("Backend Developer","Beginner",0).questions);
});
