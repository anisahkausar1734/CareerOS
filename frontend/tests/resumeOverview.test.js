import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {resumeDashboardScreen,resumeDashboardQuery,resumeOverviewModel,builderReviewContext} from "../src/utils/resumeOverview.js";
import {resumeCenterReview} from "../src/utils/resumeCenterReview.js";
const base={status:"READY",academicStage:"3rd Year",targetRole:"Backend Engineer",roleCoverage:30,roleMentions:["Java","SQL"],roleNotFound:["Git"],profileMentions:["Java"],profileNotFound:[],uploadedAt:"2026-12-25T12:00:00",documentEvidence:{hasPdf:true,pageCount:2,pagesWithUsableText:2,checks:[{id:"education",label:"Education",status:"OBSERVED",evidence:"Education cue",action:"Inspect actual details."}]}};
const model=(data,options={})=>resumeOverviewModel({data,view:resumeCenterReview(data),...options});
test("only known same-route views are parsed; temporary wins contradictory private tab parameters",()=>{
 for(const screen of ["overview","details","upload","temporary","temporary-result","result","portfolio-record","ats","builder"])assert.equal(resumeDashboardScreen(new URLSearchParams(resumeDashboardQuery(screen))),screen);
 assert.equal(resumeDashboardScreen("?view=temporary&tab=ats"),"temporary");assert.equal(resumeDashboardScreen("?view=details&view=temporary&tab=ats"),"temporary");assert.equal(resumeDashboardScreen("?tab=ats"),"ats");assert.equal(resumeDashboardScreen("?view=unknown&email=private"),"overview");
 assert.deepEqual(resumeDashboardQuery("upload"),{view:"details",focus:"upload"});assert.deepEqual(resumeDashboardQuery("unknown"),{});
});
test("actual current PDF, local extraction and role labels appear without fabricated scores",()=>{
 const summary=model(base);
 assert.equal(summary.document.value,"1 saved PDF");assert.equal(summary.hasPdf,true);assert.equal(summary.ready,true);assert.equal(summary.extraction.value,"Readable text");assert.equal(summary.extraction.caption,"Text evidence available; employer ATS not tested");assert.equal(summary.role.value,"2 terms detected");assert.equal(model({...base,roleMentions:["Python"]}).role.value,"1 term detected");assert.equal(summary.observed,1);assert.equal(summary.priorities.length,3);assert.ok(summary.uploadedLabel);
 assert.doesNotMatch(JSON.stringify(summary),/\d+%|\/100|eligibility score|hiring probability/);
 const partial=model({...base,documentEvidence:{...base.documentEvidence,pagesWithUsableText:1}});assert.equal(partial.extraction.value,"Partial text");assert.equal(partial.role.caption,"Reviewed labels in extracted pages");assert.match(partial.scope,/unassessed/);
 const scan=model({status:"TEXT_UNAVAILABLE",documentEvidence:{hasPdf:true,pageCount:1,pagesWithUsableText:0}});assert.equal(scan.document.value,"1 saved PDF");assert.equal(scan.extraction.value,"Text unavailable");assert.equal(scan.actualReview,false);assert.equal(scan.next.screen,"upload");
 const legacy=model({status:"TEXT_UNAVAILABLE"});assert.equal(legacy.hasPdf,true);
});
test("loading, unknown, confirmed empty, pilot gate and pending role remain distinct",()=>{
 assert.equal(model(null,{loading:true}).document.value,"Checking…");
 assert.equal(model(null).document.value,"Unavailable");assert.equal(model(null).next.screen,"details");
 const empty=model({status:"RESUME_REQUIRED",documentEvidence:{hasPdf:false}});assert.equal(empty.document.value,"No saved PDF");assert.equal(empty.extraction.value,"Not assessed");assert.equal(empty.next.screen,"upload");
 const pilot=model({status:"RESUME_REQUIRED"},{hosted:true});assert.equal(pilot.next.screen,"builder");
 const pending=model(base,{rolePending:true});assert.equal(pending.role.value,"Context changed");assert.equal(pending.actualReview,false);assert.deepEqual(pending.priorities,[]);
 assert.equal(model({...base,documentEvidence:{...base.documentEvidence,hasPdf:false}}).hasPdf,false);
});
test("overview shows only the actual own profile context, not placeholder identity or fake multiple versions",()=>{
 const profile={year:"3rd Year",branch:"Mechanical Engineering",role:"Backend Engineer",goal:"Find an internship",skills:["Java"],hours:0};
 assert.equal(model(base,{profile,profileStatus:"ready"}).profile,profile);assert.equal(model(base,{profile,profileStatus:"unavailable"}).profile,null);
 const page=readFileSync(new URL("../src/pages/ResumeOverview.jsx",import.meta.url),"utf8");
 assert.match(page,/Build, Analyze and Grow Your Resume/);assert.match(page,/onClick=\{open\("builder"\)\}/);assert.match(page,/Resume Portfolio/);assert.match(page,/Current Resume PDF/);assert.match(page,/PortfolioEvidenceScore/);assert.match(readFileSync(new URL("../src/pages/PortfolioEvidenceScore.jsx",import.meta.url),"utf8"),/Last review this session/);assert.match(page,/aria-label="Replace current PDF"/);assert.match(page,/aria-label="Delete current PDF"/);assert.match(page,/aria-label="Download current PDF"/);
 assert.doesNotMatch(page,/resume-overview-metrics|Resume Analysis|Your Resume Growth Plan|Quick insights|Skill Gap Analysis|Interview Prep|Career Roadmap/);
 for(const action of ["Upload &amp; Review Resume","ATS & job match","Review another Resume","Strengthen your Resume","Update profile &amp; skills","Open Project Intelligence"])assert.ok(page.includes(action));
 const routes=readFileSync(new URL("../src/routes/AppRoutes.jsx",import.meta.url),"utf8");for(const route of ["/skill-gap","/roadmap","/interview-prep","/project-intelligence","/resume-refinement","/profile/edit"])assert.ok(routes.includes('path="'+route+'"'),route);
 assert.doesNotMatch(page,/title:"Analyze Resume"|title:"Create or refine"/);assert.match(page,/action=\{!hosted\?"Add Resume":undefined\}/);
 assert.doesNotMatch(page,/\d+%|\/100|https?:\/\/|axios|fetch\(|localStorage|sessionStorage|AI-Powered/);
});
test("one mounted personal workspace and query-scoped temporary mode retain original privacy and detailed DOM is conditional",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
 const own=page.split("function ReviewWorkspace")[1].split("function TemporaryWorkspace")[0],temp=page.split("function TemporaryWorkspace")[1].split("function ResumeModeWorkspace")[0];
 assert.ok(own.indexOf("if(screen===\"overview\")return <ResumeOverview")>own.indexOf("axios.get(API_ORIGIN+\"/api/student-profile/"));
 assert.match(own,/if\(screen==="overview"\)return <ResumeOverview/);assert.match(own,/navigationType!=="PUSH"/);assert.match(own,/focusResumeTarget\(uploadRef.current\)/);assert.match(page,/closest\("#student-workspace-content"\)/);assert.match(page,/focus\(\{preventScroll:true\}\)/);
 assert.match(page,/mode==="mine"\?<ReviewWorkspace[^>]*screen=\{screen\}[^>]*\/>:<TemporaryWorkspace/);assert.doesNotMatch(temp,/axios\.get|\/api\/student-profile|\/api\/portfolio|Overview/);
 assert.match(own,/onMutation\(false\)/);assert.match(page,/resumeDashboardScreen\(params\)/);assert.match(page,/setSearchParams\(resumeDashboardQuery\(next\)\)/);
 assert.match(own,/searchParams.get\("tab"\)==="ats"/);
});

test("builder is a dedicated same-account Resume Center view, never an automatic upload",()=>{
 assert.deepEqual(resumeDashboardQuery("builder"),{view:"builder"});
 assert.equal(resumeDashboardScreen("?view=builder"),"builder");
 assert.equal(resumeDashboardScreen("?view=builder&view=temporary"),"temporary");
 const page=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
 const builder=page.split('if(screen==="builder")return <ResumeBuilder')[1].split('if(screen==="portfolio-record")')[0];
 assert.match(builder,/account=\{account\}/);assert.match(builder,/onOpen\("upload"\)/);assert.match(builder,/if\(generated instanceof File\)selectFiles\(\[generated\]\)/);assert.doesNotMatch(builder,/axios\.post|upload\(\)|localStorage|sessionStorage/);
 const sidebar=readFileSync(new URL("../src/components/Sidebar.jsx",import.meta.url),"utf8");
 assert.match(sidebar,/to="\/settings" icon=\{Settings\}/);
});

test("builder review handoff passes only recognized optional role and purpose",()=>{
 assert.deepEqual(builderReviewContext({targetRole:"AI/ML Engineer",purpose:"RESEARCH_INTERNSHIP",jd:"PRIVATE",company:"PRIVATE"}),{role:"AI/ML Engineer",application:"Research internship / fellowship"});
 assert.deepEqual(builderReviewContext({targetRole:"Unsupported role",purpose:"GRADUATE_JOB"}),{role:"",application:"Campus placement / graduate job"});
 assert.deepEqual(builderReviewContext({purpose:"__proto__"}),{role:"",application:"General review / Not sure"});
});
