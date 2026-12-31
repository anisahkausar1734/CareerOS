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

test("Roadmap shortlist changes only one status, preserves private reflection, activity, preferences and other paths",async()=>{
 const {toggleRoadmapShortlist}=await import("../src/utils/careerExplorerUi.js");
 const existing={revision:4,entries:[{roleId:"software-engineer",status:"INTERESTED",activityTried:true,reflection:"My note"},{roleId:"mechanical-design",status:"EXPLORING",activityTried:false,reflection:"Other note"}],preferences:["work-with-data"]};
 const next=toggleRoadmapShortlist(existing,"software-engineer");
 assert.ok(next);assert.equal(next.entries[0].status,"SHORTLISTED");
 assert.equal(next.entries[0].reflection,"My note");assert.equal(next.entries[0].activityTried,true);
 assert.deepEqual(next.entries[1],existing.entries[1]);assert.deepEqual(next.preferences,existing.preferences);assert.equal(next.revision,4);
 assert.deepEqual(toggleRoadmapShortlist(next,"software-engineer"),existing);
 assert.equal(toggleRoadmapShortlist(existing,"backend-engineer").entries.at(-1).status,"SHORTLISTED");
 assert.equal(toggleRoadmapShortlist(existing,"not-real"),null);
});
