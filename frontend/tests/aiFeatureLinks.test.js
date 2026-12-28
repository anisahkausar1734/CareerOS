import test from "node:test";
import assert from "node:assert/strict";
import {aiFeaturePath} from "../src/utils/aiFeatureLinks.js";
test("actual supported feature links carry only one reviewed enum, never records or private text",()=>{
 for(const feature of ["COPILOT","SKILL_GAP","ROADMAP","HOME","INTERVIEW","TRACKER"]){
  const path=aiFeaturePath(feature);
  assert.equal(path,"/copilot?tab=guidance&aiFeature="+feature);
  const u=new URL(path,"https://example.test");
  assert.deepEqual([...u.searchParams.keys()],["tab","aiFeature"]);
 }
 for(const invalid of ["PROJECT","RESUME","abc","HOME&email=private","home","",null,undefined,{feature:"HOME"}])assert.equal(aiFeaturePath(invalid),null);
});
