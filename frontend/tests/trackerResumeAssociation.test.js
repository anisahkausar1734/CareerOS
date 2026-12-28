import test from "node:test";
import assert from "node:assert/strict";
import {validateResumeAssociationView,resumeAssociationAction,resumeDownloadParams} from "../src/utils/trackerResumeAssociation.js";
const primary={sourceType:"PRIMARY",recordId:null,fileName:"resume.pdf",uploadedAt:"2026-12-27"};
const archive={sourceType:"PORTFOLIO",recordId:"f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb",fileName:"selected-version.pdf",uploadedAt:"2026-12-26"};
const a={...primary,versionToken:"a".repeat(64)},b={...archive,versionToken:"b".repeat(64)};
const row={id:"fictional",revision:2};
const view={revision:2,selected:primary,submitted:null,selectedAvailable:true,submittedAvailable:false,choices:[a,b]};
test("select exact owner choice and omit any submitted/history fields",()=>{
 assert.equal(validateResumeAssociationView(view,row),"ready");
 assert.deepEqual(resumeAssociationAction(row,view,"SELECT",b),{expectedRevision:2,action:"SELECT",sourceType:"PORTFOLIO",recordId:archive.recordId,versionToken:b.versionToken});
 assert.equal(resumeAssociationAction(row,view,"SELECT",{...b,recordId:a.recordId}),null);
 assert.equal(resumeAssociationAction(row,view,"SELECT",{...b,versionToken:"c".repeat(64)}),null);
});
test("submission action independent and explicit; existing submission requires replace",()=>{
 assert.deepEqual(resumeAssociationAction(row,view,"CONFIRM_SUBMITTED"),{expectedRevision:2,action:"CONFIRM_SUBMITTED"});
 assert.equal(resumeAssociationAction(row,view,"REPLACE_SUBMITTED"),null);
 const prior={...view,submitted:archive,submittedAvailable:false};
 assert.deepEqual(resumeAssociationAction(row,prior,"CLEAR_SELECTION"),{expectedRevision:2,action:"CLEAR_SELECTION"});
 assert.deepEqual(resumeAssociationAction(row,prior,"REPLACE_SUBMITTED"),{expectedRevision:2,action:"REPLACE_SUBMITTED"});
 assert.deepEqual(resumeAssociationAction(row,prior,"CLEAR_SUBMITTED"),{expectedRevision:2,action:"CLEAR_SUBMITTED"});
 assert.equal(resumeAssociationAction(row,prior,"CONFIRM_SUBMITTED"),null);
});
test("unavailable stale/archived record never substitutes another PDF",()=>{
 const stale={...view,revision:1};
 assert.equal(validateResumeAssociationView(stale,row),"stale");
 assert.equal(resumeAssociationAction(row,stale,"SELECT",a),null);
 assert.equal(resumeDownloadParams(row,stale,"SELECTED"),null);
 const removed={...view,selectedAvailable:false,submitted:archive,submittedAvailable:true};
 assert.equal(resumeAssociationAction(row,removed,"CONFIRM_SUBMITTED"),null);
 assert.equal(resumeDownloadParams(row,removed,"SELECTED"),null);
 assert.deepEqual(resumeDownloadParams(row,removed,"SUBMITTED"),{slot:"SUBMITTED",expectedRevision:2});
 assert.equal(resumeAssociationAction({...row,archived:true},view,"SELECT",b),null);
});
test("malformed response and duplicate tokens fail closed",()=>{
 for(const data of [null,{...view,selected:null},{...view,choices:[a,a]},{...view,choices:[{...a,fileName:"../unsafe.pdf"}]},{...view,choices:[{...b,recordId:"--------------------"}]}])assert.equal(validateResumeAssociationView(data,row),"invalid");
 assert.equal(resumeAssociationAction(row,view,"AUTO_SUBMIT",b),null);
 assert.equal(resumeDownloadParams(row,view,"PRIMARY"),null);
});
