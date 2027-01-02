import test from "node:test";
import assert from "node:assert/strict";
import {roadmapLearningHub,disciplineStarterResource} from "../src/utils/roadmapLearningHub.js";
import {validLearningUrl,topicOptions} from "../src/utils/learningLibrary.js";
import {learningCatalogue} from "../src/utils/learningCatalogue.js";
const step=(id,title,completed=false)=>({id,title,category:"foundation",description:"fixture",completed});
const plan=(milestones)=>({status:"READY",supportedRoles:["Backend Engineer"],planToken:"test",targetRole:"Backend Engineer",milestones});

test("selects first ordered unchecked milestone, not the server nextAction or preview week",()=>{
 const result=roadmapLearningHub({...plan([step("a","Practice SQL",true),step("b","Practice Testing"),step("c","Practice Python")]),nextAction:"Practice Python"},1);
 assert.equal(result.milestone.id,"b");
 assert.equal(result.topic,"Testing");
 assert.deepEqual(result.options,topicOptions("Testing").slice(0,2));
 assert.ok(result.options.every(o=>validLearningUrl(o.url)));
 assert.ok(result.options.length<=2);
});
test("unknown time allows optional current material, but explicit zero and complete states do not assign a recommendation",()=>{
 const pending=plan([step("a","Practice SQL")]);
 assert.equal(roadmapLearningHub(pending,null).status,"NEXT");
 assert.equal(roadmapLearningHub(pending,0).status,"PAUSED");
 assert.deepEqual(roadmapLearningHub(pending,0).options,[]);
 assert.equal(roadmapLearningHub(plan([step("a","Practice SQL",true)]),1).status,"COMPLETE");
 assert.equal(roadmapLearningHub({status:"UNSUPPORTED_ROLE",supportedRoles:[],milestones:[]},3).status,"UNAVAILABLE");
});
test("unknown or injected milestone does not become a link or skip to a later milestone",()=>{
 const result=roadmapLearningHub(plan([step("a","Practice https://example.test/private"),step("b","Practice SQL")]),1);
 assert.equal(result.milestone.id,"a");
 assert.equal(result.topic,null);
 assert.deepEqual(result.options,[]);
 assert.equal(roadmapLearningHub(plan([step("a","Practice SQL"),step("a","Practice Testing")]),1).status,"UNAVAILABLE");
});
test("discipline starters are fixed reviewed links and preserve existing catalogue",()=>{
 assert.equal(learningCatalogue.length,69);
 for(const topic of ["C","C++","C#"])assert.ok(learningCatalogue.some(row=>row.topic===topic));
 for(const discipline of ["electrical","mechanical","civil","chemical","biotech"]){
  const resource=disciplineStarterResource(discipline);
  assert.equal(new URL(resource.url).protocol,"https:");
  assert.match(resource.access,/free/i);
 }
 assert.equal(disciplineStarterResource("computing"),null);
 assert.equal(disciplineStarterResource("constructor"),null);
 assert.equal(disciplineStarterResource("https://example.test"),null);
});
