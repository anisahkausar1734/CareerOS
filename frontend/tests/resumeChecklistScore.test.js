import test from "node:test";
import assert from "node:assert/strict";
import {resumeChecklistScore,overallResumeChecklist,resumeReviewDimensions,usefulResumeHighlights,usefulResumeImprovements} from "../src/utils/resumeChecklistScore.js";
const check=(id,status="OBSERVED")=>({id,status});
const complete=()=>({ready:true,legacy:false,partial:false,roleKnown:true,stage:{label:"Final year"},metrics:{pageCount:1,pagesWithUsableText:1,extractedCharacters:1500,nonblankLines:30},checks:[check("usable_text"),check("degree"),check("institution"),check("education_dates","NOT_DETECTED"),check("email"),check("skills"),check("projects","NOT_DETECTED"),check("experience","NOT_DETECTED"),check("certifications","NOT_DETECTED")],roleFound:["Python","Git","SQL","Docker","Backend framework"],roleMissing:["Kubernetes","Cloud fundamentals"],profileFound:["Python","Git","SQL"],profileMissing:["Docker","React"],contextModel:{personal:true,terms:[],branch:"CSE"},priorities:[]});
test("contextual practiced terms and overall independent evidence calculations, without optional penalties",()=>{
 const v=complete();
 // Docker conflict between role and profile is not a known assessed cue.
 let score=resumeChecklistScore(v);
 assert.equal(score.assessed,4);assert.equal(score.found.length,3);assert.equal(score.unknown.length,1);assert.equal(score.score,75);
 assert.ok(score.available);assert.equal(score.scope,"Recorded or described practiced skills");
 const overall=overallResumeChecklist(v,score);assert.equal(overall.assessed,9);assert.equal(overall.found,7);assert.equal(overall.score,78);
 const dims=resumeReviewDimensions(v);assert.deepEqual(dims.education,{found:2,assessed:3});assert.deepEqual(dims.extraction,{found:1,assessed:1});
 const changed={...v,checks:v.checks.map(c=>["projects","experience","certifications"].includes(c.id)?{...c,status:"OBSERVED"}:c)};
 assert.equal(overallResumeChecklist(changed).score,78);
 assert.ok(score.roleTerms.every(t=>t.label!=="Backend framework"));
});
test("explicit required scope never blends broader role, preferred, practiced or ambiguous criteria",()=>{
 const v=complete();v.contextModel.terms=[{term:"Python",kind:"required",practice:"recorded"},{term:"Git",kind:"required",practice:"recorded"},{term:"SQL",kind:"required",practice:"recorded"},{term:"React",kind:"required",practice:"recorded"},{term:"Docker",kind:"both",practice:"recorded"},{term:"Kubernetes",kind:"preferred",practice:"unspecified"},{term:"MySQL",kind:"required",practice:"unspecified"}];
 v.profileFound.push("MySQL");const score=resumeChecklistScore(v,{requiredProvided:true});
 assert.equal(score.score,75);assert.equal(score.assessed,4);assert.equal(score.unknown.length,1);assert.ok(!score.terms.some(t=>t.label==="Docker"||t.label==="Kubernetes"));assert.equal(score.scope,"User-marked required terms");
 const inadequate=resumeChecklistScore({...v,contextModel:{...v.contextModel,terms:[{term:"Python",kind:"required",practice:"recorded"}]}},{requiredProvided:true});
 assert.equal(inadequate.score,null);assert.equal(inadequate.assessed,1);assert.equal(overallResumeChecklist(v,inadequate).score,null);
});
test("description acts only on actual reviewed cue, unknown unrecognized, broad vendor aliases and conflicts excluded",()=>{
 const v=complete();v.contextModel={personal:false,terms:[{term:"Python",kind:"context",practice:"described"},{term:"Git",kind:"context",practice:"described"},{term:"SQL",kind:"context",practice:"described"},{term:"Docker",kind:"context",practice:"described"},{term:"React",kind:"context",practice:"described"},{term:"MySQL",kind:"context",practice:"described"}]};v.roleFound.push("MySQL");
 const score=resumeChecklistScore(v);assert.equal(score.score,100);assert.equal(score.assessed,4);assert.equal(score.unknown.length,2);assert.equal(score.terms.find(t=>t.label==="MySQL").status,"unknown");
 assert.ok(!score.terms.some(t=>t.label==="Kubernetes"));assert.equal(overallResumeChecklist(v,score).score,89);
 const more={...v,contextModel:{...v.contextModel,terms:[...v.contextModel.terms,{term:"TensorFlow",kind:"context",practice:"described"}]}};
 assert.equal(resumeChecklistScore(more).score,null);
});
test("sparse, partial, legacy, unknown academic context, no role/practice and no independent evidence do not generate unsupported overall numbers",()=>{
 const v=complete();
 for(const changed of [{...v,partial:true},{...v,legacy:true},{...v,metrics:{...v.metrics,extractedCharacters:199}},{...v,metrics:{...v.metrics,nonblankLines:5}},{...v,metrics:{...v.metrics,pageCount:11,pagesWithUsableText:11}},{...v,metrics:null}]){
  assert.equal(resumeChecklistScore(changed).score,null);assert.equal(overallResumeChecklist(changed).score,null);
 }
 const beginner={...v,stage:{label:"First year"},contextModel:{personal:false,terms:[]},profileFound:[],profileMissing:[]};
 assert.equal(resumeChecklistScore(beginner).score,null);assert.equal(overallResumeChecklist(beginner).score,null);assert.deepEqual(resumeReviewDimensions(beginner).education,{found:2,assessed:3});
 const graduate={...v,stage:{label:"Academic year not recorded"}};
 assert.equal(resumeChecklistScore(graduate).score,75);assert.equal(overallResumeChecklist(graduate).score,null);assert.equal(resumeReviewDimensions(graduate).education,null);
 const unknown={...v,checks:v.checks.map(c=>["email","skills"].includes(c.id)?{...c,status:"NOT_ASSESSED"}:c)};
 assert.equal(overallResumeChecklist(unknown).score,null);
});
test("main highlights omit basic email and heading-only cues, improvements name practiced wording and truthful examples",()=>{
 const v=complete(),score=resumeChecklistScore(v);
 const highlights=usefulResumeHighlights(v,score);
 assert.ok(highlights.some(x=>x.detail.includes("Python")));assert.ok(!JSON.stringify(highlights).includes("Email"));
 const improvements=usefulResumeImprovements(v,score,"Backend Engineer");
 assert.ok(improvements.some(x=>x.detail.includes("React")&&x.example.includes("[feature]")));
 const empty={...v,roleKnown:false,roleFound:[],roleMissing:[],profileFound:[],profileMissing:[],contextModel:{personal:false,terms:[]}};
 assert.deepEqual(usefulResumeHighlights(empty),[]);assert.match(usefulResumeImprovements(empty)[0].detail,/real coursework/);
});
