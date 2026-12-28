import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {assessOpportunity} from "../src/utils/opportunityAssessment.js";
import {mentions} from "../src/utils/refinementWorkflow.js";
import {analyzeListing} from "../src/utils/resumeAnalyzer.js";
import {eligibilityReview,classifyOpportunity} from "../src/utils/refinementOpportunity.js";
const profile={skills:["JavaScript","React","Python","SQL","Git"],graduationYear:2028,dreamRole:"Backend Engineer"};
const assess=listing=>assessOpportunity({listing,profile,role:"Backend Engineer"});
test("dotted and hyphenated technology labels cannot silently become different recorded skills",()=>{
 const result=assess("Required skills:\nNode.js\nNodeJS\nNext.js\nReact-native\nReact.js\nExpress.js\nSQL\nGit");
 const get=source=>result.requirements.find(r=>r.source===source);
 assert.deepEqual(get("Node.js").terms.map(t=>t.label),["Node.js"]);
 assert.equal(get("Node.js").credit,0);
 assert.equal(get("NodeJS").duplicate,true);
 assert.equal(get("Next.js").credit,null);
 assert.deepEqual(get("Next.js").terms,[]);
 assert.equal(get("React-native").terms[0].label,"React Native");
 assert.equal(get("React-native").credit,0);
 assert.equal(get("React.js").credit,1);
 assert.equal(get("Express.js").credit,0);
 assert.equal(assess("Required skills:\nNode.js.").requirements[0].terms[0].label,"Node.js");
 for(const source of ["Next.js","non-Python","Unknown.React"])assert.equal(analyzeListing(null,null,{required:source}).rows[0].needsManual,true);
 assert.equal(analyzeListing(null,null,{required:"NodeJS"}).rows[0].terms[0].label,"Node.js");
 assert.equal(mentions("Worked with React-native.","React"),false);
 assert.equal(mentions("Worked with Node.js.","Node.js"),true);
 assert.equal(mentions("Worked with Next.js.","JS"),false);
});
test("explicit negated requirement cannot become mandatory credit; actual no-backlog restriction remains",()=>{
 for(const line of ["No Python needed","Python not needed","No requirement for Python","Python not essential","No Python experience required","Python is not mandatory"]){
  const row=assess("Required skills:\n"+line).requirements[0];assert.equal(row.kind,"jd",line);assert.equal(row.credit,null,line);
  assert.equal(analyzeListing(null,null,{required:line}).rows[0].needsManual,true,line);
 }
 const preferred=assess("Required skills:\nPython is a plus").requirements[0];assert.equal(preferred.kind,"preferred");assert.equal(preferred.credit,1);
 assert.equal(analyzeListing(null,null,{required:"Python is a plus"}).rows[0].needsManual,true);
 assert.equal(classifyOpportunity("No active backlogs").groups.required.length,1);
 assert.equal(classifyOpportunity("No more than 1 active backlog").groups.required.length,1);
 assert.equal(eligibilityReview({jd:"No active backlogs"},"",null,false,{},"Active backlogs: 0").status,"SATISFIED");
});
test("unresolved possible eligibility prevents 'satisfied', but cannot hide a real blocking condition",()=>{
 const ambiguous="Bachelor's degree or equivalent";
 const result=assess("Required skills:\nPython\nSQL\nGit\nEligibility:\nGraduation year: 2028\n"+ambiguous);
 assert.equal(result.eligibility.status,"UNKNOWN");assert.equal(result.eligibility.blocking,false);assert.equal(result.eligibility.possibleUnknownRows.length,1);assert.equal(result.rankStatus,"REVIEW_MANDATORY_CONDITIONS");
 assert.match(result.why.join(" "),/Possible eligibility conditions/);
 const blocked=assess("Required skills:\nPython\nSQL\nGit\nEligibility:\nGraduation year: 2027\n"+ambiguous);
 assert.equal(blocked.eligibility.status,"NOT_SATISFIED");assert.equal(blocked.eligibility.blocking,true);
 const unclear=eligibilityReview({jd:"Eligibility:\nGraduation year: 2028\nExceptions may apply"},"",profile,true);
 assert.equal(unclear.status,"UNKNOWN");assert.equal(unclear.possibleUnknownRows.length,1);
 const resolved=eligibilityReview({jd:"Eligibility:\nGraduation year: 2028\n"+ambiguous},"",profile,true,{"condition-1":{confirmed:true,actual:"Confirmed equivalent",manualStatus:"SATISFIED"}});
 assert.equal(resolved.status,"SATISFIED");
});
test("independently recalculated 24 objective practice answers; stable bank and written items ungraded",()=>{
 const {questions}=JSON.parse(readFileSync(new URL("../../backend/src/main/resources/interview-practice-bank.json",import.meta.url)));
 assert.equal(questions.length,140);assert.equal(new Set(questions.map(q=>q.id)).size,140);
 const dice=Array.from({length:6},(_,a)=>Array.from({length:6},(_,b)=>a+b+2)).flat();
 const expected={
 "apt-pct-1":"₹"+800*(1-.15),"apt-ratio-1":"3/5","apt-avg-1":String(9*4-6-8-10),"apt-time-1":1/(1/6+1/3)+" hours",
 "apt-prob-1":"1/"+(dice.length/dice.filter(v=>v===7).length),"apt-logic-1":"None of these color claims must follow","apt-seq-1":String(17+9),
 "apt-rate-1":"13⅓ km/h","apt-bayes-1":"3/4","apt-comb-1":String(6*5*4/(3*2)),"apt-mixture-1":100*(200*.2+300*.4)/500+"%",
 "apt-expect-1":"−₹"+(35-90/3),"apt-verbal-2":"The list of tasks is ready.","apt-verbal-3":"Registration alone is insufficient to establish a seat.",
 "apt-table-2":String((12+18+15)/3),"apt-table-3":[[18/24,"Team A"],[20/30,"Team B"]].sort((a,b)=>b[0]-a[0])[0][1],"apt-table-4":"33⅓%","apt-order-2":"X, Y, Z",
 "apt-logic-2":"It has not been approved.","apt-quant-2":"₹"+500*1.2*.8,"apt-quant-3":"₹"+(1000*(1+.06*2)).toLocaleString("en-US"),
 "apt-code-2":String([2,5,3].reduce((sum,n)=>sum+n,0)),"apt-code-3":String([1,2,3,4,5].filter(n=>n%2===0).length),"apt-code-4":String(1+2+3)};
 const objective=questions.filter(q=>q.kind==="OBJECTIVE");assert.equal(objective.length,24);
 for(const q of objective)assert.equal(q.options.find(o=>o.id===q.correctOption)?.label,expected[q.id],q.id);
 assert.ok(questions.filter(q=>q.kind==="WRITTEN").every(q=>!q.correctOption));
});
