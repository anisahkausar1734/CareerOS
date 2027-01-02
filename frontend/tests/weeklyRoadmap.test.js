import test from "node:test";
import assert from "node:assert/strict";
import {validRoadmap,milestoneDetails,groupMilestones,weeklyFocus,fourWeekFocus,roadmapProjects,roadmapOverview,effortLabel,roadmapYearNote} from "../src/utils/weeklyRoadmap.js";
import {guidanceTiming} from "../src/utils/guidanceTiming.js";
const milestone=(id,category,title,completed=false)=>({id,phase:1,category,title,description:"Tiny fictional practice task",completed});
const foundation=milestone("f","foundation","Practice SQL"),specialization=milestone("s","specialization","Practice Testing"),project=milestone("p","project","Build a role-relevant project"),review=milestone("r","review","Review and demonstrate your work");
const steps=[foundation,specialization,project,review];
const plan={status:"READY",targetRole:"Backend Engineer",planToken:"fixture",supportedRoles:["Backend Engineer"],milestones:steps};
test("valid server plan, unavailable states and malformed ready state",()=>{
 assert.equal(validRoadmap(plan),true);
 for(const status of ["PROFILE_REQUIRED","ROLE_REQUIRED","SKILLS_REQUIRED","UNSUPPORTED_ROLE"])assert.equal(validRoadmap({status,supportedRoles:[],milestones:[]}),true);
 for(const invalid of [{...plan,planToken:null},{...plan,milestones:[]},{...plan,milestones:[foundation,foundation]},{...plan,milestones:[{...foundation,completed:"yes"}]}])assert.equal(validRoadmap(invalid),false);
});
test("one hour never overspends or jumps a partially allocated prerequisite",()=>{
 const result=weeklyFocus(steps,1);
 assert.equal(result.budget,60);assert.equal(result.allocated,60);assert.equal(result.items.length,1);assert.equal(result.items[0].partial,true);assert.equal(result.items[0].step.id,"f");
});
test("two hours splits next specialization after foundation",()=>{
 const result=weeklyFocus(steps,2);assert.deepEqual(result.items.map(x=>[x.step.id,x.minutes,x.partial]),[["f",90,false],["s",30,true]]);assert.equal(result.allocated,120);
});
test("unknown, invalid, zero availability are not invented weekly commitments",()=>{
 for(const h of [null,undefined,-1,41,1.5,"3"]){const result=weeklyFocus(steps,h);assert.equal(result.status,"STARTER");assert.equal(result.budget,null);assert.equal(result.allocated,25);}
 assert.deepEqual(weeklyFocus(steps,0),{status:"PAUSED",budget:0,allocated:0,items:[]});
});
test("large budgets never overcommit or add imaginary work",()=>{
 const result=weeklyFocus(steps,40);assert.equal(result.allocated,510);assert.equal(result.budget,2400);
 assert.equal(result.items.length,4);
 for(let n=1;n<=40;n++){const focus=weeklyFocus(steps,n);assert.equal(focus.items.reduce((a,b)=>a+b.minutes,0),focus.allocated);assert.ok(focus.allocated<=60*n);}
});
test("recalculation respects only current returned checked milestones and role",()=>{
 const updated=[{...foundation,completed:true},specialization,project,review];
 assert.equal(weeklyFocus(updated,1).items[0].step.id,"s");
 assert.equal(weeklyFocus(steps,1).items[0].step.id,"f");
 const other=[milestone("other","foundation","Practice HTML")];assert.equal(weeklyFocus(other,1).items[0].step.id,"other");
 assert.equal(weeklyFocus(updated.map(s=>({...s,completed:true})),3).status,"COMPLETE");
});
test("groups preserve ordered ids and specific resource titles, not duplicated derived scores",()=>{
 assert.deepEqual(groupMilestones(steps).flatMap(s=>s.steps.map(x=>x.id)),["f","s","p","r"]);
 for(const step of steps){const detail=milestoneDetails(step);assert.ok(detail.criterion.length>25);assert.equal(new URL(detail.resourcePath,"https://example.test").searchParams.get("topic"),step.title.replace(/^Practice /,""));}
 const overview=roadmapOverview({...plan,milestones:[{...foundation,completed:true},specialization]}, {skills:["SQL","sql","Java"]});
 assert.deepEqual(overview.declared,["sql","Java"]);assert.equal(overview.foundations.length,1);assert.equal(overview.checked,1);assert.equal(roadmapOverview(plan,null).declared,null);
 assert.equal(effortLabel(90),"1h 30m");
});
test("all four study years, unknown and graduation timing do not reorder or promise dates",()=>{
 for(const [year,phrase] of [["1st Year","foundations"],["2nd Year","manageable project"],["3rd Year","internship"],["4th Year","timeline"],["Unknown","no academic-year deadline"]]){
  assert.ok(roadmapYearNote({currentYear:year}).includes(phrase));
  assert.ok(guidanceTiming({currentYear:year,graduationYear:2027,weeklyHours:2},2026).graduation.includes("2027"));
  assert.equal(weeklyFocus(steps,2).items[0].step.id,"f");
 }
 assert.ok(guidanceTiming({graduationYear:2025},2026).graduation.includes("has passed"));
});

test("four-week plan allocates each milestone once and includes the weekly budget",()=>{
 for(let n=1;n<=40;n++){
  const month=fourWeekFocus(steps,n),week=weeklyFocus(steps,n);
  assert.equal(month.budget,240*n);
  assert.equal(month.weeks.length,4);
  assert.equal(month.allocated,month.items.reduce((sum,item)=>sum+item.minutes,0));
  assert.equal(month.allocated,month.weeks.reduce((sum,w)=>sum+w.allocated,0));
  assert.ok(month.weeks.every(w=>w.allocated<=w.budget));
  assert.ok(month.allocated<=month.budget);
  assert.equal(new Set(month.items.map(x=>x.step.id)).size,month.items.length);
  assert.deepEqual(month.items.flatMap(x=>x.slices.filter(s=>s.week===1).map(s=>[x.step.id,s.minutes])),week.items.map(x=>[x.step.id,x.minutes]));
  assert.ok(month.items.every(x=>x.minutes<=x.estimate));
 }
});
test("partial milestones split across weeks without advancing prerequisites prematurely",()=>{
 const month=fourWeekFocus(steps,1);
 assert.deepEqual(month.items.map(x=>[x.step.id,x.minutes,x.partial]),[["f",90,false],["s",120,false],["p",30,true]]);
 assert.deepEqual(month.items[0].slices,[{week:1,minutes:60},{week:2,minutes:30}]);
 assert.deepEqual(month.items[1].slices,[{week:2,minutes:30},{week:3,minutes:60},{week:4,minutes:30}]);
 assert.deepEqual(month.items[2].slices,[{week:4,minutes:30}]);
 assert.equal(month.items.some(x=>x.step.id==="r"),false);
});
test("monthly replan uses only saved checks for the current plan and role",()=>{
 const done=[{...foundation,completed:true},specialization,project,review];
 assert.equal(fourWeekFocus(done,1).items[0].step.id,"s");
 assert.equal(fourWeekFocus(steps,1).items[0].step.id,"f");
 assert.equal(fourWeekFocus([milestone("other","foundation","Practice HTML")],1).items[0].step.id,"other");
 for(const [hours,status,budget] of [[null,"STARTER",null],[0,"PAUSED",0],[41,"STARTER",null],[1.5,"STARTER",null]]){
  const value=fourWeekFocus(steps,hours);assert.equal(value.status,status);assert.equal(value.budget,budget);assert.equal(value.allocated,0);assert.equal(value.items.length,0);
 }
 const complete=fourWeekFocus(steps.map(s=>({...s,completed:true})),3);assert.equal(complete.status,"COMPLETE");assert.equal(complete.allocated,0);assert.deepEqual(complete.items,[]);
});
test("project scope is specific to reviewed role and waits for current learning, no automatic completion",()=>{
 const [idea]=roadmapProjects(plan);assert.equal(idea.title,"Study-task CRUD API");assert.deepEqual(idea.pending,["Practice SQL","Practice Testing"]);assert.equal(idea.remainingLearning,2);assert.equal(idea.checked,false);assert.equal(idea.path,"/projects");assert.ok(idea.task.includes("fictional"));
 const [updated]=roadmapProjects({...plan,milestones:[{...foundation,completed:true},specialization,project,review]});
 assert.deepEqual(updated.pending,["Practice Testing"]);assert.equal(updated.remainingLearning,1);assert.equal(updated.checked,false);
 const [finishedLearning]=roadmapProjects({...plan,milestones:[{...foundation,completed:true},{...specialization,completed:true},project,review]});assert.equal(finishedLearning.remainingLearning,0);assert.equal(finishedLearning.checked,false);
 const [finishedProject]=roadmapProjects({...plan,milestones:[{...project,completed:true},review]});assert.equal(finishedProject.checked,true);
 assert.deepEqual(roadmapProjects({...plan,status:"UNSUPPORTED_ROLE"}),[]);
 assert.deepEqual(roadmapProjects({...plan,targetRole:"Civil Engineer"}),[]);
 for(const role of ["Backend Engineer","Frontend Engineer","Full-stack Engineer","Software Engineer","AI/ML Engineer","Data Scientist","Data Analyst","Data Engineer","DevOps Engineer","Cybersecurity Engineer","Mobile Engineer"]){
  const [suggestion]=roadmapProjects({...plan,targetRole:role});
  assert.ok(suggestion.title&&suggestion.skills.length>1&&suggestion.criterion&&suggestion.path==="/projects");
 }
});
