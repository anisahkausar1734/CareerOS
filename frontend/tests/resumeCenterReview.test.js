import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {RESUME_ROLES,applicationGuidance,RESUME_CONTEXTS,normalizeReviewRole,resumeReviewParams,resumeStage,companyContextError,companyDescriptionError,currentResumePdf,mayReanalyzeResume,singleResumePdf,ownResumeUploadMode,resumeUploadNotice,UPLOAD_REVIEW_RETRY,resumeCenterReview,resumeCenterReport} from "../src/utils/resumeCenterReview.js";
const check=(id,status)=>({id,label:id,status,evidence:"Synthetic evidence "+id,action:"Review "+id});
const fixture={status:"READY",targetRole:"Backend Engineer",academicStage:"3rd Year",reviewScore:60,roleCoverage:40,roleMentions:["Java","C","SQL (relational)"],roleNotFound:["R","HTTP"],profileMentions:["Java"],profileNotFound:["C","Python"],checklist:[],documentEvidence:{hasPdf:true,pageCount:2,pagesWithUsableText:2,extractedCharacters:900,nonblankLines:20,actionLineCount:2,possibleResultLineCount:1,repeatedLineCount:2,checks:[check("email","OBSERVED"),check("education","NOT_DETECTED"),check("skills","NOT_DETECTED"),check("projects","NOT_DETECTED"),check("experience","NOT_DETECTED"),check("result_wording","NOT_DETECTED"),check("action_wording","NOT_DETECTED"),check("layout","NOT_ASSESSED"),check("ats","NOT_ASSESSED")]}};
test("role override uses recognized catalog only, blank general differs from profile",()=>{
 assert.equal(RESUME_ROLES.length,11);assert.deepEqual(resumeReviewParams(null),{});assert.deepEqual(resumeReviewParams(undefined),{});assert.deepEqual(resumeReviewParams(""),{targetRole:""});assert.deepEqual(resumeReviewParams("Backend Engineer"),{targetRole:"Backend Engineer"});assert.equal(normalizeReviewRole("arbitrary employer"),null);assert.deepEqual(resumeReviewParams("arbitrary employer"),{});
 assert.equal(companyContextError("Fictional Employer"),"");assert.ok(companyContextError("x".repeat(151)));
});
test("academic stage changes actual priorities using same extracted evidence",()=>{
 const results=["1st Year","2nd Year","3rd Year","4th Year"].map(academicStage=>resumeCenterReview({...fixture,academicStage}));
 assert.equal(results[0].priorities[0].id,"education");assert.equal(results[1].priorities[0].id,"projects");assert.equal(results[2].priorities[0].id,"projects");assert.equal(results[3].priorities[0].id,"result_wording");
 assert.notEqual(results[1].priorities.map(x=>x.id).join(),results[3].priorities.map(x=>x.id).join());assert.equal(resumeStage(null).label,"Academic year not recorded");assert.equal(resumeStage("Final Year").label,"Final year");
 assert.ok(results.every(x=>x.priorities.length===3&&x.strengths.every(c=>c.status==="OBSERVED")));
});
test("actual PDF facts preserved and ambiguous one-letter terms omitted from detection lists",()=>{
 const view=resumeCenterReview(fixture,"Industry internship");
 assert.deepEqual([view.metrics.pageCount,view.metrics.pagesWithUsableText,view.metrics.extractedCharacters],[2,2,900]);assert.equal(view.checks.length,39);assert.equal(view.checks.find(c=>c.id==="layout").status,"NOT_ASSESSED");assert.equal(view.checks.find(c=>c.id==="identity-manual").status,"NOT_ASSESSED");
 assert.deepEqual(view.roleFound,["Java","SQL (relational)"]);assert.deepEqual(view.roleMissing,["HTTP"]);assert.deepEqual(view.profileMissing,["Python"]);assert.deepEqual(view.ambiguousTerms,["C","R"]);
 assert.equal(view.roleKnown,true);const report=resumeCenterReport(fixture,view);assert.match(report,/Overall resume quality and employer ATS score: Not assessed/);assert.match(report,/Ambiguous short terms \(not assessed\): C, R/);assert.doesNotMatch(report,/\/\s*100|60%|40%|Fictional Employer/);
});
test("missing, scanned, unknown role and legacy preserve uncertainty",()=>{
 for(const status of ["RESUME_REQUIRED","TEXT_UNAVAILABLE","UNAVAILABLE"])assert.equal(resumeCenterReview({status}).ready,false);
 assert.equal(resumeCenterReview({status:"TEXT_UNAVAILABLE",documentEvidence:{hasPdf:true,pageCount:1,pagesWithUsableText:0}}).metrics.pagesWithUsableText,0);
 const legacy=resumeCenterReview({status:"READY",checklist:[{title:"Project or experience heading",found:true},{title:"Contact email",found:false,guidance:"Check contact"}]});
 assert.equal(legacy.legacy,true);assert.equal(legacy.metrics.pageCount,null);assert.equal(legacy.roleKnown,false);assert.equal(legacy.checks.find(c=>c.id==="projects").status,"NOT_ASSESSED");assert.equal(legacy.checks.find(c=>c.id==="experience").status,"NOT_ASSESSED");
 const unknown=resumeCenterReview({...fixture,targetRole:"Unreviewed role",roleCoverage:null});assert.equal(unknown.roleKnown,false);
 const noProjectNeeded=resumeCenterReview({...fixture,documentEvidence:{...fixture.documentEvidence,checks:[check("projects","NOT_DETECTED"),check("experience","OBSERVED")]}});
 assert.ok(noProjectNeeded.priorities.every(c=>c.id!=="projects"));
});
test("active review protects private actions, retains lifecycle and local ATS comparison",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
 assert.match(page,/getAccount\(\)===account/);assert.match(page,/request.current\?\.abort\(\)/);assert.match(page,/operation.current\?\.abort\(\)/);assert.match(page,/key=\{accountKey\(account\)\+":"\+sessionRevision\}/);
 assert.match(page,/currentResumePdf\(data\)/);assert.match(page,/TEXT_UNAVAILABLE/);assert.match(page,/params:resumeReviewParams\(role\)/);assert.match(page,/rolePending/);
 assert.match(page,/searchParams.get\("tab"\)==="ats"/);assert.match(page,/CompanyMatchPanel data=\{data\} view=\{view\}/);assert.doesNotMatch(page,/localStorage|sessionStorage|reviewScore|\/ 100|\/100|navigate\("\/ats"/);
});

test("application type and stage jointly personalize practical priorities without requiring experience",()=>{
 const stage3={...fixture,academicStage:"3rd Year"};
 const paths=RESUME_CONTEXTS.map(context=>resumeCenterReview(stage3,context));
 assert.ok(new Set(paths.map(x=>x.priorities.map(p=>p.id).join(","))).size>=3);
 assert.match(applicationGuidance("Research internship / fellowship"),/Publications and posters are optional/i);
 assert.match(applicationGuidance("Research internship / fellowship"),/academic CV is requested/i);
 assert.match(applicationGuidance("Industry internship"),/advertised format and length/i);
 assert.ok(paths[2].priorities.some(x=>/research|experiment|coursework/i.test(x.action)));
 assert.match(applicationGuidance("Part-time role"),/actual hours and availability/i);
 assert.match(applicationGuidance("Higher studies"),/actual eligibility/);
 assert.match(applicationGuidance("Campus placement / graduate job"),/confirm each actual role/i);
 assert.notDeepEqual(resumeCenterReview({...stage3,academicStage:"1st Year"},"Research internship / fellowship").priorities.map(x=>x.id),paths[2].priorities.map(x=>x.id));
});

test("reanalyze only when the server confirms a current PDF, including legacy scans",()=>{
 for(const data of [null,{}, {status:"RESUME_REQUIRED"},{status:"UNAVAILABLE"},{status:"READY",documentEvidence:{hasPdf:false}}])assert.equal(mayReanalyzeResume(data),false);
 for(const data of [{status:"READY"},{status:"TEXT_UNAVAILABLE"},{status:"TEXT_UNAVAILABLE",documentEvidence:{hasPdf:true}},{documentEvidence:{hasPdf:true}},{uploadedAt:"2026-12-25"}]){
  assert.equal(currentResumePdf(data),true);assert.equal(mayReanalyzeResume(data),true);
  for(const options of [{loading:true},{documentUpdating:true},{hosted:true}])assert.equal(mayReanalyzeResume(data,options),false);
 }
});
test("drop and browse share the same single PDF metadata guard; no candidate on rejection",()=>{
 const pdf={name:"fictional.pdf",size:50,type:"application/pdf"};
 assert.deepEqual(singleResumePdf([pdf]),{file:pdf,error:""});
 for(const files of [[],[pdf,pdf],[{size:50,type:"text/plain"}],[{size:0,type:"application/pdf"}],[{size:2*1024*1024+1,type:"application/pdf"}]]){
  const result=singleResumePdf(files);assert.equal(result.file,null);assert.ok(result.error);
 }
});
test("upload selection is explicit and optional company notes remain browser-only",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
 assert.match(page,/showReanalyze&&<button/);assert.match(page,/onDrop=\{onFileDrop\}/);assert.match(page,/selectFiles\(e.target.files\)/);assert.match(page,/singleResumePdf\(files\)/);assert.match(page,/await pdfHeaderError\(candidate\)/);assert.match(page,/onClick=\{upload\}/);assert.match(page,/role="region" aria-label="PDF upload area"/);assert.match(page,/Browse PDF/);assert.match(page,/Retry review/);
 assert.match(page,/if\(!additional&&!\[400,403,413,409\].includes\(e.response\?\.status\)\)setData\(null\)/);
 assert.equal(companyDescriptionError("Small company building a learning app"),"");assert.ok(companyDescriptionError("x".repeat(501)));
 assert.doesNotMatch(page,/params:[^\n]*companyDescription|form.append\("company|localStorage|sessionStorage/);
});

test("own upload only creates initial or additional records; unknown state cannot replace",()=>{
 assert.equal(ownResumeUploadMode({status:"READY",documentEvidence:{hasPdf:true}}),"additional");
 assert.equal(ownResumeUploadMode({status:"TEXT_UNAVAILABLE"}),"additional");
 assert.equal(ownResumeUploadMode({status:"RESUME_REQUIRED",documentEvidence:{hasPdf:false}}),"initial");
 assert.equal(ownResumeUploadMode({status:"RESUME_REQUIRED",documentEvidence:{hasPdf:true}}),"additional");
 for(const state of [null,{status:"UNAVAILABLE"},{status:"READY",documentEvidence:{hasPdf:false}}])assert.equal(ownResumeUploadMode(state),null);
});
test("successful upload feedback uses the actual refreshed result and never claims review on failure",()=>{
 assert.equal(resumeUploadNotice({status:"READY",documentEvidence:{hasPdf:true}}),"Resume uploaded. Your review has been refreshed.");
 assert.equal(resumeUploadNotice({status:"TEXT_UNAVAILABLE",documentEvidence:{hasPdf:true}}),"Resume uploaded, but we couldn't read its text. Upload a text-based PDF for feedback.");
 for(const state of [false,null,{status:"RESUME_REQUIRED"},{status:"UNAVAILABLE"},{status:"READY",documentEvidence:{hasPdf:false}},{status:"TEXT_UNAVAILABLE",documentEvidence:{hasPdf:false}}])assert.equal(resumeUploadNotice(state),UPLOAD_REVIEW_RETRY);
});
