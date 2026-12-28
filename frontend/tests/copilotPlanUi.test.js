import test from "node:test";
import assert from "node:assert/strict";
import {COPILOT_PRIORITIES,buildCopilotPlan} from "../src/utils/copilotGuidedPlan.js";
import {validCopilotPlan,validSavedCopilotPlan,copilotPlanCompletion,validCopilotDate,planErrorMessage} from "../src/utils/copilotPlanUi.js";
const profile={currentYear:"3rd Year",dreamRole:"Backend Developer",exploring:false,skills:["Java"],weeklyHours:5,nextGoal:"FIND_INTERNSHIP"};
test("all 25 priority choices fit local persisted plan contract with and without profile, hosted, zero time and unsupported fields",()=>{
 for(const p of [null,profile,{currentYear:"1st Year",exploring:true,weeklyHours:0},{currentYear:"4th Year",dreamRole:"Aerospace Engineer",exploring:false,skills:[],nextGoal:"PREPARE_PLACEMENTS"}])for(const hosted of [false,true])for(const priority of COPILOT_PRIORITIES) assert.ok(validCopilotPlan(buildCopilotPlan(p,{},{priority:priority.id,hosted}).plan),priority.id);
});
test("exact task status, date, route and duplicate IDs fail closed; optional unknown time accepted",()=>{
 const plan=buildCopilotPlan(profile,{},{priority:"interviews"}).plan,t=plan.tasks[0];assert.ok(t);
 assert.ok(validCopilotPlan({...plan,tasks:[{...t,minutes:null,dueDate:null}]}));
 for(const patch of [{path:"https://example.test"},{priority:"NOW"},{status:"DONE"},{dueDate:"2026-02-29"},{minutes:241}])assert.equal(validCopilotPlan({...plan,tasks:[{...t,...patch}]}),false);
 assert.equal(validCopilotPlan({...plan,tasks:[t,t]}),false);
 assert.equal(validCopilotDate("2024-02-29"),true);
 const completion=copilotPlanCompletion({...plan,tasks:[{...t,status:"COMPLETED",minutes:20},{...t,id:"other",status:"POSTPONED",minutes:30},{...t,id:"third",minutes:null}]});
 assert.deepEqual(completion,{total:3,completed:1,minutes:0,unestimated:1});
 assert.ok(validSavedCopilotPlan({id:"f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb",revision:1,createdAt:"2026-12-27T00:00:00Z",updatedAt:"2026-12-27T00:00:00Z",contextStatus:"STALE",plan}));
 assert.match(planErrorMessage({response:{status:409,data:{error:"secret"}}}),/revision|changed/i);
});
