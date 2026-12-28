import test from "node:test";
import assert from "node:assert/strict";
import {guidanceForSituation} from "../src/utils/situationGuidance.js";
const profile={fullName:"Synthetic Student",dreamRole:"Backend Developer",exploring:false,currentYear:"3rd Year",skills:["Java"],weeklyHours:4,hasResume:false};
const evidence={roadmap:{status:"READY",completedCount:0,milestones:[{}]},projects:[],applications:[]};
const guide=(text,options={},p=profile,e=evidence)=>guidanceForSituation(p,e,options,text);
test("situation intent selects existing plan action and two supporting steps",()=>{
 const r=guide("I have an interview coming up");
 assert.equal(r.kind,"recommendation");assert.equal(r.actions[0].path,"/interview-prep");assert.equal(r.actions.length,3);assert.equal(new Set(r.actions.map(x=>x.id)).size,3);
 assert.equal(guide("I'm looking for internships",{hosted:true}).actions[0].path,"/application-tracker");
 assert.equal(guide("I need a resume",{hosted:true}).actions[0].path,"/resume-center?view=builder");
 assert.equal(guide("I need a r\u00e9sum\u00e9",{hosted:true}).actions[0].path,"/resume-center?view=builder");
 assert.equal(guide("I want to build projects").actions[0].path,"/projects");
 assert.equal(guide("What is my roadmap?").actions[0].path,"/roadmap");
});
test("ambiguous or unfamiliar situation asks clarification, explicit optional topic works",()=>{
 for(const text of ["","I have projects and need an internship","unclear unrelated sentence","x".repeat(501)])assert.equal(guide(text).kind,"clarify");
 assert.equal(guidanceForSituation(profile,evidence,{},"","project").actions[0].id,"project");
 const r=guidanceForSituation(profile,evidence,{},"","saved");assert.equal(r.kind,"recommendation");
});
test("no profile, exploration, unsupported roles, missing data and zero time remain honest",()=>{
 assert.equal(guidanceForSituation(null,{},{},"Learn").actions[0].path,"/profile-setup");
 assert.equal(guidanceForSituation(null,{},{profileUnavailable:true},"Learn").actions[0].path,"/profile/edit");
 const p={...profile,currentYear:"1st Year",exploring:true,dreamRole:null};
 assert.equal(guide("What should I learn?",{},p).actions[0].path,"/career-explorer");
 const unsupported=guide("What skills should I learn?",{}, {...profile,dreamRole:"Civil Engineer"}, {roadmap:{status:"UNSUPPORTED_ROLE"}});
 assert.equal(unsupported.actions[0].path,"/career-explorer");assert.match(unsupported.notes.join(" "),/keep your goal/);
 assert.equal(guide("I need a break").kind,"pause");
 assert.equal(guide("I want a project",{}, {...profile,weeklyHours:0}).kind,"pause");
 assert.match(guide("I want a project",{},profile,{}).notes.join(" "),/unavailable/);
});
test("all academic years retain existing action factories and no fake scoring",()=>{
 for(const currentYear of ["1st Year","2nd Year","3rd Year","4th Year","Unknown"]){
   const r=guidanceForSituation({...profile,currentYear},evidence,{hosted:true},"","saved");
   assert.equal(r.actions.length,3);assert.ok(r.actions.every(a=>a.path.startsWith("/")&&a.minutes>=0));
   assert.ok(!("score" in r));
 }
});
