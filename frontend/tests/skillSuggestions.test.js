import test from "node:test";
import assert from "node:assert/strict";
import {normalizeSkills,suggestSkills,addSkill} from "../src/utils/skillSuggestions.js";
test("suggests after one character across disciplines, excludes existing case-insensitively",()=>{
 assert.ok(suggestSkills("p").includes("Python"));
 assert.ok(suggestSkills("a").includes("AutoCAD"));
 assert.ok(!suggestSkills("j",[" JAVA "]).includes("Java"));
 assert.deepEqual(suggestSkills(""),[]);
 assert.ok(suggestSkills("c").length<=8);
});
test("custom skills and existing array are normalized, removable, safely bounded",()=>{
 assert.deepEqual(normalizeSkills([" Java ","java","CAD","",null,"Python"]),["Java","CAD","Python"]);
 assert.deepEqual(addSkill(["Java"],"  Robotics  control ").values,["Java","Robotics control"]);
 assert.ok(addSkill(["Java"],"JAVA").error);
 assert.ok(addSkill([], "x".repeat(81)).error);
 const eighty=Array.from({length:80},(_,i)=>"skill "+i);
 assert.ok(addSkill(eighty,"extra").error);
 assert.equal(normalizeSkills([...eighty,"extra"]).length,80);
});

test("technology tags retain custom entries and cap to portfolio limit, profile stays at 80",()=>{
 const values=Array.from({length:30},(_,i)=>"Tech "+i);
 assert.equal(addSkill(values,"New",30,"technology").error,"You can add up to 30 technologies.");
 assert.equal(addSkill(["React"],"react",30,"technology").error,"That technology is already added.");
 assert.deepEqual(addSkill([],"Custom tool",30,"technology").values,["Custom tool"]);
 assert.equal(normalizeSkills([...values,"Another"],30).length,30);
 assert.equal(normalizeSkills([...values,"Another"]).length,31);
});
