import test from "node:test";
import assert from "node:assert/strict";
import {yearAwarePlan,resumePresence} from "../src/utils/yearAwarePlan.js";
const profile={dreamRole:"Backend Developer",exploring:false,skills:["Java"],weeklyHours:4,hasResume:false};
const evidence={roadmap:{status:"READY",completedCount:0,milestones:[{}]},projects:[],applications:[]};
test("all four years get the same initial learning sequence with different year context",()=>{
 const plans=["1st Year","2nd Year","3rd Year","4th Year"].map(currentYear=>yearAwarePlan({...profile,currentYear},evidence));
 plans.forEach(p=>{assert.equal(p.actions.length,3);assert.equal(new Set(p.actions.map(a=>a.id)).size,3);assert.ok(p.actions.every(a=>a.path.startsWith("/")))});
 plans.forEach(p=>assert.deepEqual(p.actions.map(a=>a.id),["gap","roadmap","learn"]));assert.notEqual(plans[0].timing.reason,plans[3].timing.reason);
});
test("exploration uses interests and not fake role plans",()=>{
 const p=yearAwarePlan({...profile,currentYear:"3rd Year",exploring:true,interests:["robotics"]},evidence);
 assert.equal(p.goal,"Finding my direction");assert.equal(p.actions[0].id,"compare");assert.match(p.actions[0].reason,/robotics/);assert.ok(!p.actions.some(a=>["gap","roadmap"].includes(a.id)));
});
test("unknown year, missing profile and unsupported role remain honest",()=>{
 assert.equal(yearAwarePlan(null),null);
 const p=yearAwarePlan({...profile,currentYear:"unknown",weeklyHours:null},{roadmap:{status:"UNSUPPORTED_ROLE"}});
 assert.equal(p.year,"Unknown");assert.equal(p.actions[0].id,"compare");assert.equal(p.hours,null);
});
test("availability caps suggestions and zero pauses, no compulsory tasks",()=>{
 const p=yearAwarePlan({...profile,currentYear:"4th Year",weeklyHours:1},evidence);
 assert.ok(p.actions.reduce((s,a)=>s+a.minutes,0)<=60);
 assert.ok(yearAwarePlan({...profile,weeklyHours:0},evidence).actions.every(a=>a.minutes===0));
});
test("current evidence changes roadmap priority without assuming mastery",()=>{
 const current={...evidence,skillGap:{analysisStatus:"READY",saved:true,targetRole:"Backend Engineer"}};
 const p=yearAwarePlan({...profile,currentYear:"2nd Year"},current);
 assert.equal(p.actions[0].id,"roadmap");
 const done=yearAwarePlan({...profile,currentYear:"2nd Year"}, {...current,roadmap:{status:"READY",completedCount:1,milestones:[{}]}});
 assert.equal(done.actions[0].id,"learn");
});

test("Resume actions use current document evidence and the actual builder, never a stale profile flag",()=>{
 const student={...profile,currentYear:"3rd Year",exploring:true,hasResume:true};
 const pick=(review,p=student,opts={})=>yearAwarePlan(p,{...evidence,resume:review},{...opts,priority:"resume"}).actions[0];
 assert.equal(resumePresence({status:"RESUME_REQUIRED",documentEvidence:{hasPdf:false}}),"ABSENT");
 assert.equal(pick({status:"RESUME_REQUIRED"}).path,"/resume-center?view=builder");
 assert.match(pick({status:"RESUME_REQUIRED"}).title,/Create a first Resume draft/);
 assert.equal(pick({status:"READY",documentEvidence:{hasPdf:true}},{...student,hasResume:false}).path,"/resume-center");
 assert.equal(pick({status:"TEXT_UNAVAILABLE",documentEvidence:{hasPdf:true}},{...student,hasResume:false}).title,"Review your Resume");
 assert.equal(resumePresence(undefined),"UNKNOWN");assert.equal(resumePresence({status:"RESUME_REQUIRED",uploadedAt:"stale"}),"UNKNOWN");
 assert.equal(pick(undefined).path,"/resume-center");assert.match(pick(undefined).reason,/could not be confirmed/);
 assert.equal(pick(undefined,student,{hosted:true}).path,"/resume-center?view=builder");
});
