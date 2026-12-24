import test from "node:test";
import assert from "node:assert/strict";
import {yearAwarePlan} from "../src/utils/yearAwarePlan.js";
import {guidanceForSituation,personalQuestion} from "../src/utils/situationGuidance.js";
import {graduationYearText,parseGraduationYear} from "../src/utils/graduationYear.js";
const p={dreamRole:"Backend Engineer",exploring:false,skills:["Java"],currentYear:"4th Year",nextGoal:"PREPARE_PLACEMENTS",weeklyHours:4};
const roadmap={status:"READY",targetRole:"Backend Engineer",completedCount:0,milestones:[{}]},saved={analysisStatus:"READY",targetRole:"Backend Engineer",saved:true};
test("initial selected role: gap → roadmap → resources across all years and goals, no fake saved progress",()=>{
 for(const currentYear of ["1st Year","2nd Year","3rd Year","4th Year","Unknown"]){
  for(const nextGoal of ["LEARN_SKILLS","PREPARE_PLACEMENTS","FIND_INTERNSHIP","HIGHER_STUDIES"]){
   const plan=yearAwarePlan({...p,currentYear,nextGoal},{roadmap,skillGap:{...saved,saved:false}},{hosted:true});
   assert.deepEqual(plan.actions.map(a=>a.path),["/skill-gap","/roadmap","/resources"]);
  }
 }
 assert.equal(yearAwarePlan(p,{roadmap,skillGap:{...saved,targetRole:"Frontend Engineer"}}).actions[0].id,"gap");
 assert.equal(yearAwarePlan(p,{roadmap:{...roadmap,completedCount:1},skillGap:{...saved,saved:false}}).actions[0].id,"gap");
 assert.equal(yearAwarePlan(p,{roadmap,skillGap:{analysisStatus:"SKILLS_REQUIRED"}}).actions[0].id,"gap");
 const beginnerProgress={roadmap:{...roadmap,completedCount:1},skillGap:{analysisStatus:"SKILLS_REQUIRED",targetRole:"Backend Engineer"}};
 assert.equal(yearAwarePlan(p,beginnerProgress).actions[0].id,"learn");
 assert.match(guidanceForSituation(p,beginnerProgress,{},"","saved").notes.join(" "),/has not been assessed/);
});
test("current saved report moves to roadmap, completed current milestones move to resources, missing evidence never counts",()=>{
 assert.deepEqual(yearAwarePlan(p,{roadmap,skillGap:saved}).actions.slice(0,2).map(a=>a.id),["roadmap","learn"]);
 assert.equal(yearAwarePlan(p,{roadmap:{...roadmap,completedCount:1},skillGap:saved}).actions[0].id,"learn");
 assert.equal(yearAwarePlan(p,{roadmap:{...roadmap,completedCount:null},skillGap:saved}).actions[0].id,"roadmap");
 assert.equal(yearAwarePlan(p,{roadmap:{...roadmap,milestones:[],completedCount:0},skillGap:saved}).actions[0].id,"roadmap");
 assert.equal(yearAwarePlan(p,{roadmap}).actions[0].id,"gap");
});
test("undecided interest is optional and remains local, unsupported roles are honest, direct urgent actions remain accessible",()=>{
 const exploring={...p,exploring:true,dreamRole:null};
 assert.equal(yearAwarePlan(exploring).actions[0].path,"/roadmap?view=explore");
 assert.match(personalQuestion(exploring).interestHint,/optional/);
 assert.equal(personalQuestion(p).interestHint,undefined);
 assert.equal(guidanceForSituation(exploring,{},{},"I like robotics").actions[0].path,"/roadmap?view=explore");
 assert.equal(yearAwarePlan(p,{skillGap:{analysisStatus:"UNSUPPORTED_ROLE"}}).actions[0].id,"compare");
 assert.equal(guidanceForSituation(p,{roadmap},{hosted:true},"I have an interview coming up").actions[0].path,"/interview-prep");
 assert.equal(guidanceForSituation(p,{roadmap},{hosted:true},"I'm looking for an internship").actions[0].path,"/application-tracker");
 assert.equal(guidanceForSituation({...p,weeklyHours:0},{},{}, "", "saved").kind,"pause");
});
test("graduation year uses four digits, optional blank, existing backend range, not a number spinner",()=>{
 assert.equal(graduationYearText("20x28"),"2028");assert.equal(graduationYearText(1900),"1900");
 for(const value of ["1900",2028,2100])assert.deepEqual(parseGraduationYear(value),{value:Number(value),error:""});
 assert.deepEqual(parseGraduationYear(""),{value:null,error:""});
 for(const value of ["202","2101","1899","2028.5","abcd"])assert.ok(parseGraduationYear(value).error);
});
