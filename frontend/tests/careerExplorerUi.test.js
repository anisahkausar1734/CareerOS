import test from "node:test";
import assert from "node:assert/strict";
import {validExplorerView,explorerSavePayload,explorerReflectionError,changeCompareSelection,explorerError} from "../src/utils/careerExplorerUi.js";
const entry={roleId:"backend-engineer",status:"EXPLORING",activityTried:true,reflection:"Try a real API test."};
test("only exact known roles and preference IDs; bounded reflection and CAS payload",()=>{
 const v={revision:1,entries:[entry],preferences:["build-software"]};assert.ok(validExplorerView(v));
 assert.deepEqual(explorerSavePayload(v,1),{expectedRevision:1,entries:[entry],preferences:["build-software"]});
 assert.equal(validExplorerView({...v,entries:[entry,entry]}),false);assert.equal(validExplorerView({...v,preferences:["unknown"]}),false);
 assert.equal(validExplorerView({...v,entries:[{...entry,status:"CURRENT_TARGET"}]}),false);
 assert.equal(validExplorerView({...v,entries:[{...entry,roleId:"invalid-role"}]}),false);
 assert.equal(explorerSavePayload(v,-1),null);
 assert.ok(explorerReflectionError("x".repeat(401)));assert.ok(explorerReflectionError("bad\u202e"));assert.equal(explorerReflectionError("A line\nA second line"),"");
});
test("two to four comparison selection is bounded and no invalid IDs",()=>{
 const four=["backend-engineer","frontend-engineer","mechanical-design","data-analyst"];
 assert.equal(changeCompareSelection(four,"power-systems"),four);
 assert.deepEqual(changeCompareSelection(four,"frontend-engineer"),["backend-engineer","mechanical-design","data-analyst"]);
 assert.equal(changeCompareSelection(four,"invalid"),four);
 assert.doesNotMatch(explorerError({response:{status:409,data:{message:"private content"}}}),/private content/);
});
