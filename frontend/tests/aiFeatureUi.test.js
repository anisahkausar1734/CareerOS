import test from "node:test";
import assert from "node:assert/strict";
import {aiFeatureSelector,aiFeaturePath,aiOwnedReferences,exactAiReference,exactAiPrior,eligiblePriorAnswer,aiReferenceKey} from "../src/utils/aiFeatureUi.js";
test("only approved exact feature selectors; links never contain record IDs or user text",()=>{
 assert.equal(aiFeaturePath("TRACKER"),"/copilot?tab=guidance&aiFeature=TRACKER");
 assert.equal(aiFeatureSelector("RESUME"),null);assert.equal(aiFeaturePath("tracker"),null);assert.equal(aiFeaturePath("TRACKER&referenceId=private"),null);
 assert.equal(aiFeaturePath("__proto__"),null);
});
test("select only actual owned reference metadata at exact revision; legacy tracker 0",()=>{
 const a={id:"own-a",role:"Fictional role",company:"Fictional company",requirements:"PRIVATE"};
 const b={id:"own-b",role:"Fictional role",revision:4};
 const refs=aiOwnedReferences("TRACKER",[a,b,{...b,id:"../foreign"},{...b,revision:5}]);
 assert.deepEqual(refs,[{id:"own-a",revision:0,label:"Fictional role · Fictional company"},{id:"own-b",revision:4,label:"Fictional role"}]);
 assert.equal(JSON.stringify(refs).includes("PRIVATE"),false);
 assert.equal(exactAiReference(refs,"own-b",3),null);assert.equal(exactAiReference(refs,"own-b",4),refs[1]);
 assert.equal(aiReferenceKey(refs[0]),JSON.stringify(["own-a",0]));
 assert.deepEqual(aiOwnedReferences("HOME",[a]),[]);
});
test("interview reference requires UUID plus valid positive revision",()=>{
 const id="f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb";
 assert.equal(aiOwnedReferences("INTERVIEW",[{id,revision:0,context:{role:"Engineer"}},{id:"invalid",revision:1}]).length,0);
 assert.equal(aiOwnedReferences("INTERVIEW",[{id,revision:1,context:{role:"Engineer"},status:"COMPLETED",mode:"GUIDED"}]).length,1);
});
test("prior continuation accepts one exact valid saved answer; unavailable/in-progress rejected",()=>{
 const r={id:"owned",revision:3,status:"SUCCEEDED",generatedAt:"2026-12-27T00:00:00Z",answer:{answer:"Fictional response"}};
 assert.equal(eligiblePriorAnswer(r),true);assert.equal(eligiblePriorAnswer({...r,status:"FAILED"}),true);assert.equal(eligiblePriorAnswer({...r,status:"IN_PROGRESS"}),false);assert.equal(eligiblePriorAnswer({...r,answer:null}),false);
 assert.equal(exactAiPrior([r],"owned",3),r);assert.equal(exactAiPrior([r],"owned",2),null);assert.equal(exactAiPrior([r],"other",3),null);
});
