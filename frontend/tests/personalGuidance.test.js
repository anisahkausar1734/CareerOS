import test from "node:test";
import assert from "node:assert/strict";
import {nextGoals,nextGoalLabel} from "../src/utils/nextGoals.js";
import {yearAwarePlan} from "../src/utils/yearAwarePlan.js";
import {guidanceForSituation,personalQuestion,profileSummary} from "../src/utils/situationGuidance.js";
import {guidanceTiming} from "../src/utils/guidanceTiming.js";
import {explorationDirections} from "../src/utils/careerExploration.js";
import {dashboardJourney} from "../src/utils/dashboardPresentation.js";

const student={currentYear:"1st Year",branch:"CSE",degree:"B.Tech",graduationYear:2029,exploring:true,skills:["Python"],weeklyHours:4,hasResume:false};
test("seven optional saved goal values select reusable plan actions with correct hosted destinations",()=>{
 assert.equal(nextGoals.length,7);assert.equal(nextGoalLabel(null),"Not specified");
 const expected=Object.fromEntries(nextGoals.map(g=>[g.id,"compare"]));
 for(const g of nextGoals){
   const p={...student,nextGoal:g.id};const plan=yearAwarePlan(p,{}, {hosted:true,calendarYear:2026});
   assert.equal(plan.actions[0].id,expected[g.id]);
   assert.equal(dashboardJourney(p,plan,{}, {hosted:true}).filter(x=>x.suggested).length,1);
   assert.equal(new Set(plan.actions.map(x=>x.path)).size,plan.actions.length);
 }
 assert.ok(yearAwarePlan({...student,nextGoal:"FIND_INTERNSHIP"},{},{hosted:true}).actions.some(a=>a.path==="/application-tracker"));
 assert.ok(yearAwarePlan({...student,nextGoal:"HIGHER_STUDIES"}).actions.some(a=>a.path==="/profile/edit"));
});
test("first-year uncertain natural-language situation goes to open exploration instead of irrelevant prep",()=>{
 const r=guidanceForSituation(student,{},{hosted:true,calendarYear:2026},"I don't know where to start, I'm still exploring");
 assert.equal(r.actions[0].path,"/roadmap?view=explore");assert.match(r.notes.join(" "),/first year/);assert.match(r.notes.join(" "),/2029/);
 assert.ok(personalQuestion(student).choices.some(p=>p.id==="compare"));
 assert.match(profileSummary(student).map(v=>v.join(": ")).join(" "),/Python/);
 assert.equal(explorationDirections().length,11);assert.ok(explorationDirections().every(d=>d.careerPaths&&d.task));
});
test("time-left uses calendar year only, distinguishes final year and unknown or stale dates, zero hrs pauses",()=>{
 const first=guidanceTiming(student,2026);assert.match(first.reason,/first year/);assert.match(first.graduation,/3 calendar years/);assert.match(first.graduation,/exact time remaining are not recorded/);
 const final=guidanceTiming({...student,currentYear:"4th Year",graduationYear:2026,weeklyHours:0},2026);assert.match(final.reason,/final year/);assert.match(final.graduation,/this calendar year/);assert.match(final.availability,/zero/);
 assert.match(guidanceTiming({...student,graduationYear:2024},2026).graduation,/has passed/);
 assert.match(guidanceTiming({...student,graduationYear:2026},2026).graduation,/need checking/);
 assert.match(guidanceTiming({...student,graduationYear:null},2026).graduation,/No expected/);
 assert.equal(guidanceForSituation({...student,weeklyHours:0},{},{},"","saved").kind,"pause");
});
test("selected roles and roadmap progress adapt saved learning goal; question and unsupported guidance are honest",()=>{
 const p={...student,exploring:false,dreamRole:"Backend Engineer",nextGoal:"LEARN_SKILLS"};
 const roadmap={status:"READY",completedCount:0,milestones:[{}]},skillGap={analysisStatus:"READY",saved:true,targetRole:"Backend Engineer"};
 assert.equal(yearAwarePlan(p,{roadmap}).actions[0].id,"gap");
 assert.equal(yearAwarePlan(p,{skillGap,roadmap}).actions[0].id,"roadmap");
 assert.equal(yearAwarePlan(p,{skillGap,roadmap:{...roadmap,completedCount:1}}).actions[0].id,"learn");
 assert.match(personalQuestion({...p,nextGoal:"PREPARE_PLACEMENTS"}).text,/prepare for placements/);
 const unsupported=guidanceForSituation({...p,dreamRole:"Civil Engineer"},{roadmap:{status:"UNSUPPORTED_ROLE"}} ,{},"","saved");
 assert.match(unsupported.notes.join(" "),/not currently have a reviewed role checklist/);
 assert.equal(unsupported.actions[0].path,"/roadmap?view=explore");
});
