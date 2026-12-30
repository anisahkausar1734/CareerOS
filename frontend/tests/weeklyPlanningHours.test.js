import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {parseWeeklyPlanningHours} from "../src/utils/weeklyPlanningHours.js";
import {buildCopilotPlan} from "../src/utils/copilotGuidedPlan.js";
test("hours/week conversion preserves optional blank, zero, exact decimal and integer minutes",()=>{
 for(const text of [""," "])assert.deepEqual(parseWeeklyPlanningHours(text),{minutes:undefined,error:""});
 for(const [text,minutes] of [["0",0],["10",600],["40",2400],["1.5",90],["1.25",75],[".1",6],["0.05",3],["1:20",80],["0:01",1],["40:00",2400]])assert.deepEqual(parseWeeklyPlanningHours(text),{minutes,error:""},text);
 for(const [text] of [["0.01"],["0.333333"],["40.1"],["40:01"],["1:60"],["1:2"],["-1"],["NaN"],["1e1"],["10.1234567"],["0x10"],["1,5"],["abc"]])assert.ok(parseWeeklyPlanningHours(text).error,text);
 // Every original integer minute is expressible without rounding.
 for(let minutes=0;minutes<=2400;minutes++){
  const clock=Math.floor(minutes/60)+":"+String(minutes%60).padStart(2,"0");
  assert.deepEqual(parseWeeklyPlanningHours(clock),{minutes,error:""},clock);
 }
});
test("local plan still receives exact integer minute budgets and blank uses saved profile availability",()=>{
 const profile={fullName:"Fictional",currentYear:"3rd Year",degree:"B.Tech",branch:"CSE",dreamRole:"Backend Engineer",weeklyHours:10,skills:["Java"],exploring:false};
 const evidence={projects:[],applications:[],resume:{status:"RESUME_REQUIRED"},skillGap:{analysisStatus:"ROLE_REQUIRED"}};
 const blank=buildCopilotPlan(profile,evidence,{priority:"prep",minutes:parseWeeklyPlanningHours("").minutes});
 assert.equal(blank.weeklyMinutes,600);
 const custom=buildCopilotPlan(profile,evidence,{priority:"prep",minutes:parseWeeklyPlanningHours("1:20").minutes});
 assert.equal(custom.weeklyMinutes,80);assert.ok(custom.tasks.every(t=>Number.isInteger(t.minutes)&&t.minutes>=0));assert.ok(custom.tasks.reduce((n,t)=>n+t.minutes,0)<=80);
 const paused=buildCopilotPlan(profile,evidence,{minutes:parseWeeklyPlanningHours("0").minutes});assert.equal(paused.status,"PAUSED");
});
test("UI labels hours/week, keeps task effort in minutes and rejects invalid input before generation",()=>{
 const source=readFileSync(new URL("../src/components/copilot/CopilotGuidedWorkspace.jsx",import.meta.url),"utf8");
 assert.match(source,/Optional planning time \(hrs\/week\)/);
 assert.match(source,/String\(profile.weeklyHours\):"Use saved or unspecified time"/);
 assert.match(source,/minutes:planningTime.minutes/);assert.match(source,/if\(planningTime.error\)\{setError/);
 assert.match(source,/Effort in minutes/);
 assert.doesNotMatch(source,/planning time \(minutes\/week\)/);
});
