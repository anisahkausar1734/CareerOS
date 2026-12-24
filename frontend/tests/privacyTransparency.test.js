import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {optionalPrivateDetails} from "../src/utils/privacyDetails.js";
const src=path=>readFileSync(new URL("../src/"+path,import.meta.url),"utf8");

test("blank optional private fields serialize as explicit null, while entered values are preserved",()=>{
 assert.deepEqual(optionalPrivateDetails({phoneNumber:"  ",studentId:""}),{phoneNumber:null,studentId:null});
 assert.deepEqual(optionalPrivateDetails({phoneNumber:"  synthetic phone  ",studentId:"  fictional ID  "}),{phoneNumber:"synthetic phone",studentId:"fictional ID"});
 assert.deepEqual(optionalPrivateDetails({}),{phoneNumber:null,studentId:null});
 const form=src("components/profile/StudentPlanForm.jsx");
 assert.match(form,/\.\.\.optionalPrivateDetails\(form\)/);
 assert.match(form,/Clear both optional fields/);
 assert.match(form,/phoneNumber:"",studentId:""/);
 assert.match(form,/only after Save changes succeeds/);
 assert.match(form,/not verified/);
});

test("current PDF replace, delete, and legacy-only cleanup explain active database scope",()=>{
 const page=src("pages/ResumeCenterPage.jsx");
 assert.match(page,/if\(!window\.confirm\("This upload may replace/);
 assert.match(page,/if\(!window.confirm\(hasResume\?/);
 assert.match(page,/!IS_HOSTED_BUILD&&!hasResume&&data\?\.status==="RESUME_REQUIRED"/);
 assert.match(page,/Clear old résumé-related records/);
 assert.match(page,/PDF and its extracted text are stored in the configured CareerOS database/);
 assert.match(page,/Previously downloaded files, older backups, and prior third-party copies cannot be erased/);
 assert.match(page,/manually entered interview history are not erased/);
});

test("privacy records link only in allowed modes and honest export scope",()=>{
 const account=src("pages/AccountSecurityPages.jsx");
 assert.match(account,/\(IS_HOSTED_BUILD\|\|mailValidation\)\?/);
 assert.match(account,/!mailValidation&&<>/);
 assert.match(account,/Student-record export and erasure routes are closed/);
 assert.match(account,/Export and account erasure are disabled/);
 assert.match(account,/extracted résumé text where present/);
 assert.match(account,/original PDF bytes, shared caches and raw legacy provider payloads are excluded/);
 assert.match(account,/Browser-only résumé drafts and locally downloaded files are not in the database export/);
 assert.match(account,/separate disposable, loopback-only single-instance synthetic privacy-validation database/);
 assert.match(account,/No public student privacy request process or published retention schedule/);
 assert.match(account,/to="\/profile\/edit"/);
});

test("browser-only drafts, provider query, public repository, and outgoing links are disclosed",()=>{
 assert.match(src("pages/ResumeRefinementPage.jsx"),/browser memory and are not submitted to the server or any AI provider/);
 assert.match(src("components/jobs/OpportunityPage.jsx"),/chosen catalog role, location and selected work-mode, employment and experience filters to JSearch/);
 assert.match(src("components/jobs/OpportunityPage.jsx"),/Preferred company filtering stays within CareerOS/);
 assert.match(src("pages/ProjectIntelligence/ProjectIntelligencePage.jsx"),/public repository owner\/name you deliberately submit is sent to GitHub/);
 assert.match(src("pages/LearningResourcesPage.jsx"),/generic search term, your IP address, browser information and any cookies or sign-in/);
});
