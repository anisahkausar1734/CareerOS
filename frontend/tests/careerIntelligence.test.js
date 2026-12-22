import {test} from "node:test";
import assert from "node:assert/strict";
import {evidenceEndpoints,careerPresentation,formatPercent,loadCareerEvidence} from "../src/utils/careerIntelligence.js";
test("reads only the five existing scoped local endpoints, preserves partial success",async()=>{
 const calls=[];
 const evidence=await loadCareerEvidence(async path=>{calls.push(path);if(path===evidenceEndpoints.resume)throw Error("unavailable");if(path===evidenceEndpoints.projects||path===evidenceEndpoints.applications)return [];if(path===evidenceEndpoints.skill)return {analysisStatus:"ROLE_REQUIRED",currentSkills:[]};return {status:"ROLE_REQUIRED"};});
 assert.deepEqual(new Set(calls),new Set(Object.values(evidenceEndpoints)));assert.equal(evidence.resume.available,false);
 const vm=careerPresentation(evidence);assert.equal(vm.total,0);assert.equal(vm.completed,0);assert.equal(vm.metrics.skill,null);assert.equal(vm.metrics.review,null);assert.deepEqual(vm.unavailable,["resume"]);
});
test("separate actual metrics and counts, no fake readiness",()=>{
 const wrap=value=>({available:true,value});
 const vm=careerPresentation({skill:wrap({analysisStatus:"READY",targetRole:"Backend Engineer",currentSkills:["Java"],matchedSkills:["Java"],prioritySkills:["Git"],skillMatchPercentage:32}),roadmap:wrap({status:"READY",completionPercentage:0,milestones:[{completed:false}],completedCount:0,nextAction:"Practice Git"}),resume:wrap({status:"READY",reviewScore:60,profileCoverage:0,roleCoverage:17,academicStage:"3rd Year",checklist:[{found:true},{found:false}],gaps:["Add evidence"]}),projects:wrap([{status:"COMPLETED"},{status:"IN_PROGRESS"}]),applications:wrap([{status:"SAVED"},{status:"APPLIED"},{status:"INTERVIEW"}])});
 assert.equal(vm.role,"Backend Engineer");assert.deepEqual(vm.metrics,{skill:32,roadmap:0,review:60,role:17,declared:0});assert.equal(vm.completed,1);assert.equal(vm.total,3);assert.equal(vm.interview,1);assert.equal(vm.next,"Practice Git");assert.match(vm.summary,/not a combined career readiness/);assert.equal(vm.metrics.readiness,undefined);
});
test("unsupported role and unreadable resume suppress numeric signals; missing lists are not zero",()=>{
 const vm=careerPresentation({skill:{available:true,value:{analysisStatus:"UNSUPPORTED_ROLE",targetRole:"Unreviewed",skillMatchPercentage:80}},resume:{available:true,value:{status:"TEXT_UNAVAILABLE",reviewScore:60}}});
 assert.equal(vm.role,"Unreviewed");assert.equal(vm.metrics.skill,null);assert.equal(vm.metrics.review,null);assert.equal(vm.total,null);assert.equal(vm.recorded,null);assert.equal(formatPercent(null),"Not assessed");assert.equal(formatPercent(0),"0%");
});
