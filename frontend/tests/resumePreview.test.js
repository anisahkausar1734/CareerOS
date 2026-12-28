import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {PREVIEW_ENDPOINT,PREVIEW_STAGES,previewForm,temporaryReview,previewNameCue,nameCueMessage,previewError} from "../src/utils/resumePreview.js";
import {resumeCenterReview} from "../src/utils/resumeCenterReview.js";
import {compareKnownTerms} from "../src/utils/atsReview.js";

const pdf=new File(["%PDF-1.7 fictional"],"Sensitive-filename.pdf",{type:"application/pdf"});
test("preview request contains only four approved fields and generic filename",()=>{
 const form=previewForm(pdf,{role:"Backend Engineer",stage:"2nd Year",company:"private",jd:"private",email:"someone@example.test"});
 assert.equal(PREVIEW_ENDPOINT,"/api/resume-analysis/preview");assert.deepEqual([...form.keys()],["file","targetRole","academicStage","checkProfileName"]);assert.equal(form.get("file").name,"resume.pdf");assert.equal(form.get("targetRole"),"Backend Engineer");assert.equal(form.get("academicStage"),"2nd Year");assert.equal(form.get("checkProfileName"),"false");
 const neutral=previewForm(pdf,{role:"invalid",stage:"invalid"});assert.equal(neutral.get("targetRole"),"");assert.equal(neutral.get("academicStage"),"Unknown");
 const name=previewForm(pdf,{role:"Backend Engineer",stage:"4th Year",checkProfileName:true});assert.equal(name.get("targetRole"),"");assert.equal(name.get("academicStage"),"Unknown");assert.equal(name.get("checkProfileName"),"true");
 assert.equal(PREVIEW_STAGES.length,5);
});
test("temporary result cannot accidentally use own profile labels, academic year or previous upload timestamp",()=>{
 const payload={nameCue:"NOT_REQUESTED",review:{status:"READY",targetRole:"Backend Engineer",academicStage:"4th Year",uploadedAt:"old",roleCoverage:50,roleMentions:["SQL"],roleNotFound:["REST APIs"],profileCoverage:100,profileMentions:["PrivateSkill"],profileNotFound:["PrivateMissing"],checklist:[]}};
 const result=temporaryReview(payload,{role:"Backend Engineer",stage:"1st Year"});
 assert.equal(result.academicStage,"1st Year");assert.equal(result.uploadedAt,null);assert.deepEqual(result.profileMentions,[]);assert.deepEqual(result.profileNotFound,[]);
 assert.equal(resumeCenterReview(result).stage.label,"First year");
 const comparison=compareKnownTerms(result,"SQL PrivateSkill PrivateMissing");assert.deepEqual(comparison.found,["SQL"]);assert.deepEqual(comparison.missing,[]);
 assert.equal(temporaryReview(payload,{role:""}),null);
 const general=temporaryReview({review:{...payload.review,targetRole:""}},{});
 assert.deepEqual(general.roleMentions,[]);assert.equal(general.roleCoverage,null);assert.equal(general.academicStage,"Unknown");
 assert.equal(resumeCenterReview(general).roleKnown,false);
 assert.equal(temporaryReview({review:{status:"RESUME_REQUIRED",targetRole:""}},{}),null);
});
test("name cue never verifies ownership; unsupported/error states remain tentative",()=>{
 assert.match(nameCueMessage("LIKELY_MATCH"),/not verified identity/);assert.match(nameCueMessage("NO_MATCH"),/still confirm/);assert.match(nameCueMessage("UNCERTAIN"),/could not be made/);assert.equal(previewNameCue("VERIFIED"),"UNCERTAIN");assert.match(previewError({response:{status:403}}),/unavailable/);assert.match(previewError({response:{status:429}}),/busy/);
});
test("My and temporary workspaces are exclusive with explicit independent permissions and no temporary account operations",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
 const temporary=page.split("function TemporaryWorkspace")[1].split("function ResumeModeWorkspace")[0];
 assert.doesNotMatch(temporary,/axios\.get|axios\.delete|\/api\/resumes\/|\/api\/student-profile|Download PDF|Download Report|setAccount|localStorage|sessionStorage/);
 assert.match(temporary,/!permitted\|\|busy/);assert.match(temporary,/previewForm\(file,\{role,stage\}\)/);assert.match(temporary,/I have permission to review this document/);assert.match(temporary,/personal=\{false\}/);
 assert.match(page,/!ownConfirmed\|\|!active\(\)/);assert.match(page,/This is my own resume/);assert.match(page,/previewForm\(file,\{checkProfileName:true\}\)/);assert.match(page,/onTemporary\(file\)/);assert.match(page,/mode==="mine"\?<ReviewWorkspace[^>]+\/>:<TemporaryWorkspace/);assert.match(page,/key=\{accountKey\(account\)\+":"\+sessionRevision\}/);
 assert.match(page,/nameRequest.current\?\.abort\(\)/);assert.match(temporary,/request.current\?\.abort\(\)/);
});
test("AI/ML coaching supplies practical evaluation guidance without demanding certificates or invented experience",()=>{
 const check=(id,status)=>({id,label:id,status,evidence:"Synthetic heading cue",action:"Review the original text."});
 const data={status:"READY",targetRole:"AI/ML Engineer",academicStage:"3rd Year",roleCoverage:0,documentEvidence:{checks:[check("email","OBSERVED"),check("projects","NOT_DETECTED"),check("certifications","NOT_DETECTED"),check("result_wording","NOT_DETECTED"),check("action_wording","NOT_DETECTED")]}};
 const view=resumeCenterReview(data,"Industry internship");assert.ok(view.priorities.some(x=>/dataset.*method\/model/i.test(x.action)));assert.ok(view.priorities.some(x=>/evaluation result.*baseline/i.test(x.action)));assert.ok(view.priorities.some(x=>/personally contributed/i.test(x.action)));assert.equal(new Set(view.priorities.map(x=>x.action)).size,3);assert.match(view.checks.find(c=>c.id==="certifications").action,/optional/);assert.ok(view.priorities.every(c=>!["certifications","competitions","activities","coursework"].includes(c.id)));assert.equal(view.checks.length,39);assert.equal(view.checks.find(c=>c.id==="competitions").status,"NOT_ASSESSED");
});
