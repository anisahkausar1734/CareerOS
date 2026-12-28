import {test} from "node:test";
import assert from "node:assert/strict";
import {MENTOR_ENDPOINT,mentorSuggestions,mentorRequest,mentorMessage} from "../src/utils/mentor.js";
test("original suggestions use bounded supported local questions",()=>{
 assert.equal(mentorSuggestions.length,6);assert.equal(MENTOR_ENDPOINT,"/api/copilot/me");
 assert.equal(mentorRequest(mentorSuggestions[3]).question,"Practice interview questions");
 assert.equal(mentorRequest("How can I practice communication skills?").question,"Practice interview questions");
 assert.equal(mentorRequest(mentorSuggestions[0]).question,"How can I improve my resume ATS checklist?");
 assert.equal(mentorRequest("How to improve ATS Score").extra.path,"/resume-center?tab=ats");
 assert.equal(mentorRequest("What is my roadmap?").question,"What is my roadmap?");
 assert.equal(mentorRequest(""),null);assert.equal(mentorRequest("x".repeat(501)),null);
});
test("response keeps only safe links and appends general speaking practice without invented assessment",()=>{
 const data={response:"Local evidence.",supported:true,evidence:["Current rubric"],links:[{label:"Unsafe",path:"https://evil.test"},{label:"Skill Gap",path:"/skill-gap"}]};
 const msg=mentorMessage(data,mentorRequest(mentorSuggestions[3]));
 assert.equal(msg.text,"Local evidence.");assert.match(msg.exercise,/does not grade speaking ability/);
 assert.deepEqual(msg.links,[{label:"Skill Gap",path:"/skill-gap"},{label:"Interview Prep",path:"/interview-prep"}]);
 assert.equal(mentorMessage(data,mentorRequest(mentorSuggestions[0])).links.at(-1).path,"/resume-center?tab=ats");
 assert.equal(mentorMessage({...data,supported:false},mentorRequest(mentorSuggestions[3])).exercise,"");
 assert.equal(mentorMessage(null,{}),null);
});
