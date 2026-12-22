import {test} from "node:test";
import assert from "node:assert/strict";
import {displayPercent,resumePresentation} from "../src/utils/resumePresentation.js";
test("ready review derives real counts and preserves null unsupported metrics",()=>{
const vm=resumePresentation({status:"READY",reviewScore:40,roleCoverage:17,profileCoverage:0,checklist:[{found:true},{found:false},{found:true},{found:false},{found:false}],roleMentions:["SQL"],roleNotFound:["Git"],profileMentions:[],profileNotFound:["Java"]});
assert.equal(vm.found,2);assert.equal(vm.total,5);assert.equal(vm.roleFound,1);assert.equal(vm.declaredMissing,1);
assert.deepEqual(vm.metrics.map(m=>m.value),[40,17,0,null,null]);
});
test("empty or unsupported data does not fabricate score",()=>{
 assert.equal(resumePresentation({status:"TEXT_UNAVAILABLE"}).ready,false);
 assert.deepEqual(resumePresentation(null).metrics,[]);
 assert.equal(displayPercent(null),null);
 assert.equal(displayPercent(0),0);
 assert.equal(displayPercent(-1),null);
 assert.equal(displayPercent("62"),null);
});
