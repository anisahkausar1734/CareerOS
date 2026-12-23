import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {yearAwarePlan} from "../src/utils/yearAwarePlan.js";
import {dashboardJourney} from "../src/utils/dashboardPresentation.js";
import {explorationDirections,explorationPair} from "../src/utils/careerExploration.js";

const years=["1st Year","2nd Year","3rd Year","4th Year","unknown"];
const profile={dreamRole:"Backend Engineer",skills:["Java"],hasResume:false,weeklyHours:3};
const cases=[{}, {roadmap:{status:"READY",completedCount:0,milestones:[{}]},projects:[],applications:[]},{roadmap:{status:"UNSUPPORTED_ROLE"},projects:[{}],applications:[{}]}];
const routes=readFileSync(new URL("../src/routes/AppRoutes.jsx",import.meta.url),"utf8");
const dashboard=readFileSync(new URL("../src/pages/DashboardPage.jsx",import.meta.url),"utf8");
const roadmap=readFileSync(new URL("../src/pages/RoadmapPage.jsx",import.meta.url),"utf8");

test("all years while exploring go to the roadmap, not interview prep",()=>{
 for(const currentYear of years){
  const p={...profile,currentYear,exploring:true,dreamRole:null};
  const plan=yearAwarePlan(p);
  const journey=dashboardJourney(p,plan);
  assert.equal(plan.actions[0].id,"compare");
  assert.equal(plan.actions[0].path,"/roadmap?view=explore");
  assert.equal(journey[0].path,plan.actions[0].path);
  assert.equal(journey[0].suggested,true);
 }
 assert.match(dashboard,/to=\{next.path\}/);
 assert.match(dashboard,/to=\{a.path\}/);
 assert.match(dashboard,/plan.exploring\?"\/roadmap\?view=explore":"\/roadmap"/);
 assert.match(roadmap,/search\.get\("view"\)==="explore"/);
 assert.match(roadmap,/showExplore && <>/);
 assert.match(roadmap,/<RoadmapExplorer supportedRoles=/);
});

test("suggested journey link matches the exact action, and suggested links exist for every state",()=>{
 for(const currentYear of years)for(const evidence of cases)for(const skills of [[],["Java"]])for(const hasResume of [false,true]){
  const p={...profile,currentYear,skills,hasResume};
  const plan=yearAwarePlan(p,evidence);
  const journey=dashboardJourney(p,plan,evidence);
  assert.equal(journey.filter(s=>s.suggested).length,1);
  assert.equal(journey.find(s=>s.suggested).path,plan.actions[0].path);
  for(const item of [...journey,...plan.actions]){
   assert.ok(routes.includes('path="'+item.path.split("?")[0]+'"'),item.path);
   if(item.path==="/interview-prep")assert.ok(item.id==="prep"||item.title==="Prepare & Optimize");
  }
  assert.equal(new Set(plan.actions.map(a=>a.path)).size,plan.actions.length);
 }
});

test("compare two supported distinct directions and actionable starter tasks without fake scores",()=>{
 const all=explorationDirections();
 assert.equal(all.length,11);
 assert.equal(new Set(all.map(d=>d.title)).size,11);
 assert.ok(all.every(d=>d.task&&d.foundations&&d.description&&!('score' in d)));
 const options=explorationDirections(["Backend Engineer","Data Analyst","unknown"]);
 assert.equal(options.length,2);
 assert.deepEqual(explorationPair(options,"Data Analyst","Data Analyst").map(d=>d.title),["Data Analyst","Backend Engineer"]);
 assert.deepEqual(explorationPair([],null,null),[]);
});
