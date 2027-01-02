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

test("owned PDF save, delete and legacy-only cleanup explain active database scope",()=>{
 const page=src("pages/ResumeCenterPage.jsx");
 assert.match(page,/Save it privately in my portfolio when I review it/);
 assert.match(page,/form.append\("initialOnly",replacing\?"false":"true"\)/);assert.match(page,/form.append\("expectedUploadedAt",replacementRow.uploadedAt\)/);
 assert.match(page,/if\(!\(await confirmAction\(hasResume\?/);
 assert.match(page,/!hostedFeatureUnavailable\("resume-private"\)&&!hasResume&&data\?\.status==="RESUME_REQUIRED"/);
 assert.match(page,/Clear old resume-related records/);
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
 assert.match(account,/extracted resume text where present/);
 assert.match(account,/original PDF bytes, shared caches and raw legacy provider payloads are excluded/);
 assert.match(account,/Browser-only resume drafts and locally downloaded files are not in the database export/);
 assert.match(account,/separate disposable, loopback-only single-instance synthetic privacy-validation database/);
 assert.match(account,/No public student privacy request process or published retention schedule/);
 assert.match(account,/to="\/profile\/edit"/);
});

test("browser-only drafts, provider query, public repository, and outgoing links are disclosed",()=>{
 assert.match(src("pages/ResumeRefinementPage.jsx"),/Working text, notes and requirements stay in browser memory/);
 assert.match(src("pages/ResumeRefinementPage.jsx"),/Explicitly saving an approved own refined version stores only its text and layout, never notes or requirements; nothing goes to an AI provider/);
 assert.match(src("pages/RefinedResumeSave.jsx"),/No original PDF, notes, opportunity requirements or profile evidence is stored with it/);
 assert.match(src("pages/AccountSecurityPages.jsx"),/explicitly saved refined Resume text, layout and revision/);
 assert.match(src("components/jobs/OpportunityPage.jsx"),/Only necessary search parameters are sent to the external opportunity provider/);
 assert.match(src("components/jobs/OpportunityPage.jsx"),/Filters only the currently retrieved listings, not every vacancy from that company\. No search request is made/);
 assert.match(src("pages/ProjectIntelligence/ProjectIntelligencePage.jsx"),/public repository owner\/name you deliberately submit is sent to GitHub/);
 assert.match(src("pages/LearningResourcesPage.jsx"),/No personal profile, private roadmap or search text you enter is attached/);
 assert.match(src("pages/LearningResourcesPage.jsx"),/only a generic, reviewed topic phrase/);
 assert.match(src("pages/LearningResourcesPage.jsx"),/your IP address, browser information and any cookies or sign-in/);
});
