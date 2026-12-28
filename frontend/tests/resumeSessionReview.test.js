import test from "node:test";
import assert from "node:assert/strict";
import {primaryReviewRow,reviewKey,reviewRevision,sameReviewRecord,matchesReviewData,primaryMetadataRow,sessionReviewFor,freshReviewContext,makeSessionReview} from "../src/utils/resumeSessionReview.js";
const a="a1234567-1234-4321-8123-123456789abc",b="b1234567-1234-4321-8123-123456789abc";
const revision="2026-12-26T12:34:56.123",data={status:"READY",uploadedAt:revision,fileName:"example.pdf",documentEvidence:{hasPdf:true},targetRole:"Backend Engineer"};
const row={recordId:a,uploadedAt:revision,fileName:"example.pdf"};
test("session revision uses actual server timestamp, never localized display label or another record",()=>{
 assert.equal(reviewRevision(revision),revision);assert.equal(reviewRevision("26 Dec 2026"),null);
 assert.equal(sameReviewRecord(row,{...row,recordId:b}),false);
 assert.equal(sameReviewRecord(row,{...row,uploadedAt:"2026-12-26T12:34:56.124"}),false);
 assert.equal(sameReviewRecord(row,{...row,fileName:"other.pdf"}),false);
 assert.equal(sameReviewRecord(row,{...row,uploadedAt:null}),false);
 assert.equal(matchesReviewData(row,data),true);
 assert.equal(matchesReviewData(row,{...data,status:"RESUME_REQUIRED"}),false);
});
test("primary metadata is owner-scoped and must match exact saved document revision",()=>{
 const primary=primaryReviewRow(data),account={email:"fictional@example.test"};
 assert.equal(reviewKey(primary),"primary");
 assert.equal(primaryMetadataRow({email:"other@example.test",resumeUrl:"/api/resumes/file",uploadedAt:revision},account),null);
 const metadata=primaryMetadataRow({email:account.email,resumeUrl:"/api/resumes/file",uploadedAt:revision,resumeFileName:"example.pdf"},account);
 assert.equal(sameReviewRecord(primary,metadata),true);
 assert.equal(primaryMetadataRow({email:account.email,resumeUrl:"https://unknown.invalid",uploadedAt:revision},account),null);
});
test("capture exact evaluated browser-only context for this record and reject changed/missing revision",()=>{
 const context={...freshReviewContext(),role:"Backend Engineer",opportunity:"Industry internship",jd:"Fictional role",projectId:"p1"};
 const snapshot=makeSessionReview({row,data,context,profile:{skills:["Java"]},projects:{active:1},projectChoices:[{id:"p1"}],confirmed:["linux"],view:{ready:false}});
 assert.equal(snapshot.context.jd,"Fictional role");assert.deepEqual(snapshot.confirmed,["linux"]);assert.equal(snapshot.data.targetRole,"Backend Engineer");
 assert.equal(snapshot.score,null);assert.equal(sessionReviewFor({[a]:snapshot},row),snapshot);
 assert.equal(sessionReviewFor({[a]:snapshot},{...row,recordId:b}),null);
 assert.equal(sessionReviewFor({[a]:snapshot},{...row,uploadedAt:"2026-12-26T12:34:56.124"}),null);
 assert.equal(makeSessionReview({row:{...row,uploadedAt:null},data,context,view:{ready:false}}),null);
});
