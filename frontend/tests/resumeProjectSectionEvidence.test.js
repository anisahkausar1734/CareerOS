import test from "node:test";
import assert from "node:assert/strict";
import {projectSectionEvidence,projectRoleWording,projectRoleWithoutAction,projectWordingAdvice} from "../src/utils/resumeProjectSectionEvidence.js";
const summary=(overrides={})=>({lineCount:2,terms:["Python","SQL"],actionTerms:["Python"],actionLines:1,testingLines:0,numericResultLines:0,...overrides});
const result=(overrides={})=>({status:"READY",projectEvidence:{version:"project-section-cues-v1",status:"REVIEWABLE",textCoverage:"COMPLETE",boundary:"NEXT_RECOGNIZED_HEADING",entryMode:"UNCONFIRMED",summary:summary(),entries:[],...overrides}});
test("only bounded curated PDF evidence is accepted and guidance never claims ability",()=>{
 const model=projectSectionEvidence(result({summary:summary({terms:["Python","SQL","<script>private title</script>"]})}));
 assert.deepEqual(model.summary.terms,["Python","SQL"]);
 assert.deepEqual(projectRoleWording(model.summary,{roleKnown:true,roleFound:["Python","SQL","Backend framework","React"]}),["Python"]);
 assert.deepEqual(projectRoleWithoutAction(model.summary,{roleKnown:true,roleFound:["Python","SQL","Backend framework","React"]}),["SQL"]);
 const advice=projectWordingAdvice(model.summary).join(" ");
 assert.match(advice,/individual responsibility/);assert.match(advice,/If any testing/);assert.match(advice,/only if it exists/);
});
test("explicit entry counts must agree with section, incomplete extraction never implies entries",()=>{
 const a=summary({lineCount:1,terms:["Python"],actionTerms:["Python"]});
 const b=summary({lineCount:1,terms:["SQL"],actionTerms:[],actionLines:0});
 const payload={entryMode:"EXPLICIT_LABELS",entries:[a,b]};
 assert.equal(projectSectionEvidence(result(payload)).entries.length,2);
 assert.equal(projectSectionEvidence(result({...payload,textCoverage:"PARTIAL"})).entries.length,0);
 assert.equal(projectSectionEvidence(result({...payload,entries:[a]})),null);
 assert.equal(projectSectionEvidence(result({...payload,entries:[a,summary({lineCount:1,terms:["Docker"],actionTerms:[],actionLines:0})]})),null);
});
test("legacy, malformed, unavailable and mismatched signals remain non-assertive",()=>{
 assert.equal(projectSectionEvidence({status:"READY"}),null);
 assert.equal(projectSectionEvidence({status:"TEXT_UNAVAILABLE",projectEvidence:result().projectEvidence}),null);
 assert.equal(projectSectionEvidence(result({summary:summary({numericResultLines:2})})),null);
 assert.equal(projectSectionEvidence(result({summary:summary({terms:["SQL"],actionTerms:["Python"]})})),null);
 assert.equal(projectSectionEvidence(result({summary:summary({lineCount:121})})),null);
 assert.deepEqual(projectSectionEvidence(result({status:"AMBIGUOUS",boundary:"UNKNOWN"})),{status:"AMBIGUOUS",textCoverage:"COMPLETE",boundary:"UNKNOWN",summary:null,entries:[]});
});
