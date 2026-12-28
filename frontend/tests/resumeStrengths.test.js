import test from "node:test";
import assert from "node:assert/strict";
import {resumeStrengths} from "../src/utils/resumeStrengths.js";
import {resumeCenterReview} from "../src/utils/resumeCenterReview.js";
import {opportunityLens} from "../src/utils/resumeReviewIntelligence.js";
const check=id=>({id,status:"OBSERVED",evidence:"Recognized cue",action:"Check actual work"});
const data={status:"READY",targetRole:"Backend Engineer",roleCoverage:50,roleMentions:["Java","SQL"],roleNotFound:[],academicStage:"3rd Year",documentEvidence:{hasPdf:true,pageCount:1,pagesWithUsableText:1,extractedCharacters:550,nonblankLines:12,checks:["usable_text","projects","action_wording","result_wording"].map(check)},catalogEvidence:{version:"literal-skills-v1",coverage:"COMPLETE",terms:[{label:"Java",status:"OBSERVED"},{label:"SQL",status:"OBSERVED"},{label:"Python",status:"NOT_DETECTED"}]}};
test("actual literal role cues and contribution signals become constructive distinct strengths, not ability or outcomes",()=>{
 const view=resumeCenterReview(data,"Industry internship");
 const result=resumeStrengths(data,view,{lens:opportunityLens("Industry internship","role",view.stage)});
 assert.equal(result.cards.length,2);
 assert.match(result.cards[0].detail,/Java, SQL/);assert.match(result.cards[0].detail,/not verified proficiency/);
 assert.match(result.cards[1].detail,/location|relationship/);
 assert.match(result.focus,/actual|real/);
 assert.ok(!JSON.stringify(result.cards).includes("Python"));
 assert.equal(result.context.length,0);
});
test("email, isolated section headings and generic skill slogans alone cannot be promoted to strengths",()=>{
 const sparse={...data,roleMentions:[],roleCoverage:null,documentEvidence:{...data.documentEvidence,checks:["email","education","projects","experience"].map(check)},catalogEvidence:{version:"literal-skills-v1",coverage:"COMPLETE",terms:[{label:"Communication",status:"OBSERVED"},{label:"Teamwork",status:"OBSERVED"}]}};
 const view=resumeCenterReview(sparse);
 const result=resumeStrengths(sparse,view);
 assert.equal(result.cards.length,0);assert.equal(result.hasEvidence,false);assert.match(result.encouragement,/not a judgment/);
});
test("personal overlap and explicitly linked evidence labeled separately, no raw project title or other applicant account context",()=>{
 const profile={year:"3rd Year",skills:["Java","PRIVATE_PROFILE"]},selectedProject={id:"p",title:"PRIVATE_PROJECT",skills:["Java"],contributionRecorded:true,resultRecorded:true};
 const own=resumeCenterReview(data,"Industry internship",{personal:true,profile,selectedProject});
 const result=resumeStrengths(data,own,{personal:true});
 assert.equal(result.context.length,2);assert.match(result.context[0].source,/self-reported/);assert.match(result.context[1].detail,/not been independently verified/);
 assert.doesNotMatch(JSON.stringify(result),/PRIVATE_PROJECT|PRIVATE_PROFILE/);
 const other=resumeStrengths(data,own,{personal:false});
 assert.equal(other.context.length,0);
 assert.deepEqual(other.cards,result.cards);
});
test("partial evidence keeps only observed positive cues; scanned or unreadable gives neutral actionable prompt",()=>{
 const partial={...data,catalogEvidence:{version:"literal-skills-v1",coverage:"PARTIAL",terms:[{label:"Java",status:"OBSERVED"},{label:"SQL",status:"NOT_ASSESSED"}]},documentEvidence:{...data.documentEvidence,pageCount:2,pagesWithUsableText:1}};
 const result=resumeStrengths(partial,resumeCenterReview(partial));
 assert.equal(result.complete,false);assert.match(result.scope,/unknown areas are not weaknesses/);assert.match(result.cards[0].detail,/Java/);assert.doesNotMatch(result.cards[0].detail,/SQL/);
 const scan={...data,status:"TEXT_UNAVAILABLE"};const unavailable=resumeStrengths(scan,resumeCenterReview(scan));assert.equal(unavailable.cards.length,0);assert.equal(unavailable.context.length,0);assert.match(unavailable.encouragement,/not a judgment/);
});
