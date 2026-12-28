import test from "node:test";
import assert from "node:assert/strict";
import {dashboardJourney} from "../src/utils/dashboardPresentation.js";
import {yearAwarePlan} from "../src/utils/yearAwarePlan.js";
const profile={currentYear:"4th Year",dreamRole:"Backend Developer",skills:["Java"],weeklyHours:2,hasResume:false};
const evidence={roadmap:{status:"READY",completedCount:1,milestones:[{},{}]},projects:[{status:"COMPLETED"},{status:"IN_PROGRESS"}],applications:[{}]};
test("journey presentation uses actual current-role milestones and counts and flags just the next recommended stage",()=>{
 const plan=yearAwarePlan(profile,evidence);
 const stages=dashboardJourney(profile,plan,evidence);
 assert.equal(stages.length,6);
 assert.equal(stages[2].status,"1 / 2 checked");
 assert.equal(stages[4].status,"1 tracked opportunity");
 assert.equal(stages[5].status,"1 completed project");
 assert.deepEqual(stages.filter(s=>s.suggested).map(s=>s.title),["Plan Your Path"]);
 assert.ok(stages.every(s=>!s.status.includes("%")&&s.path.startsWith("/")));
});
test("exploring, missing records, and real empty records are distinct",()=>{
 const p={...profile,exploring:true,dreamRole:null};
 const plan=yearAwarePlan(p,{});
 const stages=dashboardJourney(p,plan,{});
 assert.equal(stages[0].status,"Finding my direction");
 assert.equal(stages[1].status,"Choose a role when ready");
 assert.equal(stages[2].status,"Not loaded");
 assert.equal(stages[4].status,"Not loaded");
 assert.equal(stages[5].status,"Not loaded");
 assert.equal(stages.filter(s=>s.suggested).length,1);
 const empty=dashboardJourney(p,plan,{projects:[],applications:[]});
 assert.equal(empty[4].status,"0 tracked opportunities");
 assert.equal(empty[5].status,"0 completed projects");
});

test("Prepare stage reflects actual document state and offers the actual builder",()=>{
 const p={...profile,hasResume:true};
 const stage=(resume,hosted=false)=>dashboardJourney(p,yearAwarePlan(p,evidence),{...evidence,resume},{hosted})[3];
 assert.equal(stage(undefined).status,"Resume not assessed");
 assert.equal(stage({status:"RESUME_REQUIRED"}).status,"No current PDF");
 assert.equal(stage({status:"RESUME_REQUIRED"}).path,"/resume-center?view=builder");
 assert.equal(stage({status:"READY",documentEvidence:{hasPdf:true}}).status,"Resume review available");
 assert.equal(stage({status:"TEXT_UNAVAILABLE",documentEvidence:{hasPdf:true}}).status,"Current PDF saved");
 assert.equal(stage(undefined,true).path,"/resume-center?view=builder");
});
