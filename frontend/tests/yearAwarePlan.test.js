import test from "node:test";
import assert from "node:assert/strict";
import {yearAwarePlan} from "../src/utils/yearAwarePlan.js";
const profile={dreamRole:"Backend Developer",exploring:false,skills:["Java"],weeklyHours:4,hasResume:false};
const evidence={roadmap:{status:"READY",completedCount:0,milestones:[{}]},projects:[],applications:[]};
test("all four years get 3 distinct actionable routes, with differing priorities",()=>{
 const plans=["1st Year","2nd Year","3rd Year","4th Year"].map(currentYear=>yearAwarePlan({...profile,currentYear},evidence));
 plans.forEach(p=>{assert.equal(p.actions.length,3);assert.equal(new Set(p.actions.map(a=>a.id)).size,3);assert.ok(p.actions.every(a=>a.path.startsWith("/")))});
 assert.equal(plans[0].actions[0].id,"roadmap");assert.equal(plans[2].actions[0].id,"project");assert.equal(plans[3].actions[0].id,"resume");assert.notDeepEqual(plans[0].actions.map(a=>a.id),plans[1].actions.map(a=>a.id));
});
test("exploration uses interests and not fake role plans",()=>{
 const p=yearAwarePlan({...profile,currentYear:"3rd Year",exploring:true,interests:["robotics"]},evidence);
 assert.equal(p.goal,"Still exploring");assert.equal(p.actions[0].id,"compare");assert.match(p.actions[0].reason,/robotics/);assert.ok(!p.actions.some(a=>["gap","roadmap"].includes(a.id)));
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
 const p=yearAwarePlan({...profile,currentYear:"2nd Year"},evidence);
 assert.equal(p.actions[0].id,"roadmap");
 const done=yearAwarePlan({...profile,currentYear:"2nd Year"}, {...evidence,roadmap:{status:"READY",completedCount:1,milestones:[{}]}});
 assert.equal(done.actions[0].id,"project");
});
