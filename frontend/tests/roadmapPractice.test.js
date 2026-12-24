import test from "node:test";
import assert from "node:assert/strict";
import {practiceSchedule,currentWeekIndex,nextPendingWeek,localPracticeChecked,carryForwardSchedule,reconcilePracticeSchedule,fourWeekTopics} from "../src/utils/roadmapPractice.js";
import {practiceQuiz} from "../src/utils/roadmapQuiz.js";
import {milestoneDetails} from "../src/utils/weeklyRoadmap.js";
const step=(id,category,title,completed=false)=>({id,category,title,description:"Synthetic practice",completed});
const steps=[step("f","foundation","Practice SQL"),step("s","specialization","Practice Testing"),step("p","project","Build a role-relevant project"),step("r","review","Review and demonstrate your work")];
const plan={status:"READY",targetRole:"Backend Engineer",milestones:steps};
test("every availability fits, ordered ids, distinct subtopics and one persisted final check per milestone",()=>{
 for(let hours=1;hours<=40;hours++){
  const schedule=practiceSchedule(plan,hours),items=schedule.weeks.flatMap(w=>w.items);
  assert.ok(schedule.weeks.every(w=>w.minutes<=hours*60&&w.minutes===w.items.reduce((sum,x)=>sum+x.minutes,0)));
  assert.equal(items.reduce((sum,x)=>sum+x.minutes,0),steps.reduce((sum,s)=>sum+milestoneDetails(s).minutes,0));
  assert.equal(new Set(items.map(x=>x.title)).size,items.length);
  assert.deepEqual(items.filter(x=>x.final).map(x=>x.step.id),["f","s","p","r"]);
  for(const id of ["f","s","p","r"])assert.equal(items.filter(x=>x.step.id===id&&x.final).length,1);
  assert.ok(items.every(x=>x.actions.length&&x.actions.every(Boolean)));
 }
});
test("checked milestone retains exact titles and positions, changes only authoritative boolean",()=>{
 const first=practiceSchedule(plan,1),after=practiceSchedule({...plan,milestones:steps.map(s=>s.id==="f"?{...s,completed:true}:s)},1);
 assert.deepEqual(after.weeks.map(w=>w.items.map(x=>[x.id,x.title,x.minutes])),first.weeks.map(w=>w.items.map(x=>[x.id,x.title,x.minutes])));
 assert.equal(after.weeks[0].items[0].step.completed,true);
 assert.equal(first.weeks[0].items[0].step.completed,false);
 assert.equal(first.weeks[0].items[0].final,false);
 assert.equal(first.weeks[1].items[0].final,true);
 assert.ok(first.weeks[0].items[0].title.includes("SELECT"));
 assert.ok(first.weeks[1].items[0].title.includes("Empty-result"));
 assert.equal(nextPendingWeek(after),1);
 assert.equal(currentWeekIndex(first,"2"),1);
 assert.equal(currentWeekIndex(first,"9999"),first.weeks.length-1);
 assert.equal(currentWeekIndex(first,"-10"),0);
});
test("time or profile change regenerates schedule but unknown/zero avoids fake dates",()=>{
 assert.notDeepEqual(practiceSchedule(plan,1).weeks,practiceSchedule(plan,2).weeks);
 assert.equal(practiceSchedule({...plan,targetRole:"Frontend Engineer",milestones:[step("a","foundation","Practice HTML")]},1).weeks[0].items[0].step.id,"a");
 assert.deepEqual(practiceSchedule(plan,0),{status:"PAUSED",budget:0,weeks:[]});
 for(const hours of [null,undefined,41,1.5]){const unknown=practiceSchedule(plan,hours);assert.equal(unknown.status,"STARTER");assert.equal(unknown.budget,null);assert.equal(unknown.weeks[0].minutes,25);}
 assert.equal(practiceSchedule({status:"ROLE_REQUIRED"},3).status,"UNAVAILABLE");
 const all=practiceSchedule({...plan,milestones:steps.map(s=>({...s,completed:true}))},1);assert.equal(nextPendingWeek(all),null);assert.equal(all.weeks[0].items[0].step.completed,true);
});
test("actual project is a role-specific weekly activity after preceding learning, no invented completion",()=>{
 const items=practiceSchedule(plan,1).weeks.flatMap(w=>w.items);
 const project=items.filter(x=>x.step.category==="project");assert.ok(project.every(x=>x.title.startsWith("Study-task CRUD API")&&x.idea.path==="/projects"&&!x.step.completed));
 assert.ok(items.indexOf(project[0])>items.findIndex(x=>x.step.id==="s"&&x.final));
 const frontend=practiceSchedule({...plan,targetRole:"Frontend Engineer"},2).weeks.flatMap(w=>w.items);
 assert.ok(frontend.some(x=>x.title.startsWith("Accessible study dashboard")));
});
test("quiz is relevant after full milestone, no partial score, answer and explanation valid",()=>{
 const items=practiceSchedule(plan,1).weeks.flatMap(w=>w.items);
 assert.equal(practiceQuiz(items[0]),null);
 const sql=practiceQuiz(items.find(x=>x.step.id==="f"&&x.final));assert.equal(sql.choices[sql.answer],"WHERE");
 const testing=practiceQuiz(items.find(x=>x.step.id==="s"&&x.final));assert.equal(testing.choices[testing.answer],"1, 10, 0, 11");
 for(const x of items.filter(x=>x.final)){const q=practiceQuiz(x);assert.ok(q.question&&q.explanation&&q.answer>=0&&q.answer<q.choices.length&&new Set(q.choices).size===q.choices.length);}
 assert.equal(practiceQuiz({final:true,step:{category:"foundation",title:"Unreviewed niche topic"}}),null);
});

test("four-week summary includes selected week, deduplicates topics and includes scheduled project",()=>{
 const small=practiceSchedule(plan,1),focus=fourWeekTopics(small,0);
 assert.equal(focus.topics[0].title,"Practice SQL");assert.deepEqual(focus.topics[0].actions,["SELECT and filtering","Joins on fictional tables","Empty-result and edge-case checks"]);
 assert.equal(focus.topics.filter(t=>t.title==="Practice SQL").length,1);
 assert.ok(focus.topics.some(t=>t.title==="Study-task CRUD API"));
 const wide=practiceSchedule(plan,10),oneWeek=fourWeekTopics(wide,0);
 assert.equal(wide.weeks.length,1);assert.equal(oneWeek.topics.length,4);assert.equal(oneWeek.hasReviewTime,true);
});
test("carry unchecked practice first, preserve old checklist and cap every upcoming allocation",()=>{
 const original=practiceSchedule(plan,1),carried=carryForwardSchedule(plan,original,0,new Set());
 assert.equal(carried.activeIndex,1);assert.deepEqual(carried.weeks[0],original.weeks[0]);
 assert.equal(carried.weeks[1].items[0].title,original.weeks[0].items[0].title);
 assert.equal(carried.weeks[1].items[0].carried,true);
 assert.ok(carried.weeks.slice(1).every(w=>w.minutes<=60));
 assert.deepEqual(carried.weeks.slice(1).flatMap(w=>w.items).filter(x=>x.final).map(x=>x.step.id),["f","s","p","r"]);
});
test("carry honors actual saved checks and local unit ticks without completing milestones",()=>{
 const original=practiceSchedule(plan,1),local=new Set(original.weeks[0].items[0].unitKeys);
 assert.equal(localPracticeChecked(original.weeks[0].items[0],local),true);
 const carried=carryForwardSchedule(plan,original,0,local);
 assert.equal(carried.weeks[1].items[0].title,"Practice SQL — Empty-result and edge-case checks");
 assert.equal(carried.weeks[1].items[0].final,true);assert.equal(carried.weeks[1].items[0].step.completed,false);
 assert.ok(carried.weeks[1].items[1].title.startsWith("Practice Testing"));
 const updated={...plan,milestones:steps.map(x=>x.id==="f"?{...x,completed:true}:x)};
 const hydrated=reconcilePracticeSchedule(updated,carried);
 assert.equal(hydrated.weeks[0].items[0].step.completed,true);
 const future=carryForwardSchedule(updated,hydrated,1,local);
 assert.equal(future.activeIndex,2);assert.equal(future.weeks[2].items[0].step.id,"s");
 assert.ok(future.weeks.slice(2).flatMap(w=>w.items).every(x=>x.step.id!=="f"));
 assert.equal(carryForwardSchedule({...plan,milestones:steps.map(x=>({...x,completed:true}))},original,0,new Set()),null);
 assert.equal(carryForwardSchedule(plan,practiceSchedule(plan,0),0,new Set()),null);
 assert.equal(carryForwardSchedule(plan,practiceSchedule(plan,null),0,new Set()),null);
});
