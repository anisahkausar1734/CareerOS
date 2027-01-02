import test from "node:test";
import assert from "node:assert/strict";
import {profileGoals,toggleGoal,prioritizeGoal,goalShortcut} from "../src/utils/nextGoals.js";
test("ordered selections retain first primary, allow promotion/removal and uncertainty is exclusive",()=>{
 let goals=toggleGoal([],"LEARN_SKILLS");
 goals=toggleGoal(goals,"BUILD_PROJECTS");assert.deepEqual(goals,["LEARN_SKILLS","BUILD_PROJECTS"]);
 goals=prioritizeGoal(goals,"BUILD_PROJECTS");assert.deepEqual(goals,["BUILD_PROJECTS","LEARN_SKILLS"]);
 goals=toggleGoal(goals,"BUILD_PROJECTS");assert.deepEqual(goals,["LEARN_SKILLS"]);
 goals=toggleGoal(goals,"NOT_SURE");assert.deepEqual(goals,["NOT_SURE"]);
 goals=toggleGoal(goals,"FIND_INTERNSHIP");assert.deepEqual(goals,["FIND_INTERNSHIP"]);
 goals=toggleGoal(goals,"FIND_INTERNSHIP");assert.deepEqual(goals,[]);
});
test("legacy scalar fallback, consistent new list, malformed list never overrides primary",()=>{
 assert.deepEqual(profileGoals({nextGoal:"LEARN_SKILLS"}),["LEARN_SKILLS"]);
 assert.deepEqual(profileGoals({nextGoal:"LEARN_SKILLS",nextGoals:["LEARN_SKILLS","BUILD_PROJECTS"]}),["LEARN_SKILLS","BUILD_PROJECTS"]);
 for(const nextGoals of [["BUILD_PROJECTS","LEARN_SKILLS"],["LEARN_SKILLS","NOT_SURE"],["LEARN_SKILLS","LEARN_SKILLS"],["LEARN_SKILLS",null]]){
   assert.deepEqual(profileGoals({nextGoal:"LEARN_SKILLS",nextGoals}),["LEARN_SKILLS"]);
 }
 assert.deepEqual(profileGoals({nextGoal:null,nextGoals:[]}),[]);
 assert.equal(goalShortcut("FIND_INTERNSHIP"),"/internships");assert.equal(goalShortcut("NOT_SURE"),null);
});
