import test from "node:test";
import assert from "node:assert/strict";
import {emptyOrganization,tagAdditionError,organizationErrors,organizationPayload,visibleSelectedRows,archiveSelection} from "../src/utils/trackerOrganization.js";
test("bounded unique case insensitive tags, reminders, pin",()=>{
 const valid={tags:["Research","Summer"],pinned:true,reminderLeadDays:0};
 assert.equal(Object.values(organizationErrors(valid)).filter(Boolean).length,0);
 assert.match(tagAdditionError(valid.tags,"  research " ),/already/);
 assert.ok(tagAdditionError(valid.tags,"a".repeat(41)));
 assert.ok(tagAdditionError(valid.tags,"\u202Ehidden"));
 assert.ok(organizationErrors({...valid,tags:["X","x"]}).tags);
 assert.ok(organizationErrors({...valid,reminderLeadDays:31}).reminderLeadDays);
 assert.ok(organizationErrors({...valid,reminderLeadDays:1.5}).reminderLeadDays);
});
test("organization changes only, including explicit clear; legacy defaults omitted",()=>{
 assert.deepEqual(organizationPayload(emptyOrganization(),{}),{});
 assert.deepEqual(organizationPayload({tags:["A"],pinned:true,reminderLeadDays:2},{}),{tags:["A"],pinned:true,reminderLeadDays:2});
 assert.deepEqual(organizationPayload(emptyOrganization(),{tags:["A"],pinned:true,reminderLeadDays:2}),{tags:[],pinned:false,reminderLeadDays:null});
});
test("only selected visible matching archive-state rows, with no duplicate updates",()=>{
 const rows=[{id:"visible",archived:false,revision:1},{id:"archived",archived:true,revision:5},{id:"visible",archived:false,revision:1}];
 assert.deepEqual(visibleSelectedRows(["visible","archived","hidden","visible"],rows).map(r=>r.id),["visible","archived"]);
 assert.deepEqual(archiveSelection(["visible","archived","hidden"],rows,true).map(r=>r.id),["visible"]);
 assert.deepEqual(archiveSelection(["visible","archived","hidden"],rows,false).map(r=>r.id),["archived"]);
 assert.deepEqual(archiveSelection(["hidden"],rows,true),[]);
});
