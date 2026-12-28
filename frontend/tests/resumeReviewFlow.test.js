import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {resumeDashboardScreen,resumeDashboardQuery,resumeResultAvailable,resumeTemporaryScreen,resumeResultScreen} from "../src/utils/resumeOverview.js";
const page=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
const own=page.split("function ReviewWorkspace")[1].split("function TemporaryWorkspace")[0],temp=page.split("function TemporaryWorkspace")[1].split("function ResumeModeWorkspace")[0];
test("dedicated result query screens remain account-mode safe; conflicting temporary always wins",()=>{
 assert.deepEqual(resumeDashboardQuery("result"),{view:"result"});assert.deepEqual(resumeDashboardQuery("temporary-result"),{view:"temporary-result"});
 assert.equal(resumeDashboardScreen("?view=result"),"result");assert.equal(resumeDashboardScreen("?tab=ats"),"ats");
 assert.equal(resumeDashboardScreen("?view=result&view=temporary-result&tab=ats"),"temporary-result");
 assert.equal(resumeDashboardScreen("?view=result&view=temporary&tab=ats"),"temporary");
 assert.equal(resumeTemporaryScreen("temporary-result"),true);assert.equal(resumeTemporaryScreen("result"),false);assert.equal(resumeResultScreen("temporary-result"),true);
 assert.equal(resumeResultAvailable({status:"READY",documentEvidence:{hasPdf:true}}),true);assert.equal(resumeResultAvailable({status:"TEXT_UNAVAILABLE"}),true);
 for(const response of [null,false,{status:"RESUME_REQUIRED"},{status:"READY",documentEvidence:{hasPdf:false}},{status:"UNAVAILABLE"}])assert.equal(resumeResultAvailable(response),false);
});
test("personal workflow selects a document locally first, ownership/context before explicit review and chosen upload override",()=>{
 const workflow=own.split('if(screen==="result")return <>')[1].split('return <>')[1];
 assert.ok(workflow.indexOf("<SavedDocumentChoices")<workflow.indexOf("<OwnershipChoices"));
 assert.ok(workflow.indexOf("<OwnershipChoices")<workflow.indexOf("<PurposeChoices"));
 assert.ok(workflow.indexOf("<PurposeChoices")<workflow.indexOf("<AtsInputPanel"));
 assert.ok(workflow.indexOf("<AtsInputPanel")<workflow.indexOf("<FinalInputSummary"));
 assert.match(workflow,/disabled=\{busy\|\|loading\}/);assert.doesNotMatch(workflow,/>Apply target role</);
 assert.match(own,/async function reviewExisting\(post=false\)/);assert.match(own,/load\(post,chosenOverride\)/);assert.match(own,/load\(false,chosenOverride\)/);assert.match(own,/if\(contextChoice===null\)setContext\(context\)/);
 assert.match(own,/resumeResultAvailable\(refreshed\)/);assert.match(workflow,/Review existing Resume/);assert.match(workflow,/onClick=\{\(\)=>reviewExisting\(false\)\}/);
 assert.match(own,/reviewedRevision!==contextRevision/);assert.match(page,/resumeDashboardScreen\(window.location.search\)!==origin/);assert.match(page,/getEpoch\(\)!==epoch/);assert.match(page,/addEventListener\("popstate",changed\)/);assert.match(page,/\["\/resume-center","\/resume","\/resume-analysis"\]\.includes/);
});
test("result-only screen has actionable evidence and collapsed technical counts, no picker or input forms",()=>{
 const result=own.split('if(screen==="result")return <>')[1].split('return <>')[0];
 assert.match(result,/Resume Review/);assert.match(result,/Edit review context/);assert.match(result,/Back to Resume Center/);assert.match(result,/ResumeReviewPresentation/);assert.match(result,/AtsResults/);assert.match(result,/TechnicalReviewDetails/);assert.doesNotMatch(result,/AtsInputPanel|type="file"|Apply target role|<textarea/);
 const hero=page.split("function ReviewResultHero")[1].split("function ReviewWorkspace")[0];
 assert.match(hero,/Start here:/);assert.match(hero,/Visible text cue:/);assert.doesNotMatch(hero,/Extracted characters|Pages with usable text|resume quality and employer ATS score/);
 const technical=page.split("function TechnicalReviewDetails")[1].split("function ReviewResultHero")[0];
 assert.match(technical,/<details/);assert.match(technical,/<summary>Technical review details/);assert.match(technical,/Extracted characters/);assert.match(technical,/Pages with usable text/);
});
test("temporary form and result preserve one isolated workspace, direct reload no own reads, prior edits invalidate result",()=>{
 const result=temp.split('if(screen==="temporary-result")return <>')[1].split('return <>')[0];
 const form=temp.split('if(screen==="temporary-result")return <>')[1].split('return <>')[1];
 assert.match(result,/Temporary resume review result/);assert.match(result,/Edit review context/);assert.doesNotMatch(result,/AtsInputPanel|type="file"|<textarea|Download PDF|Download Report/);
 assert.ok(form.indexOf("Choose a temporary PDF")<form.indexOf("<OwnershipChoices"));
 assert.ok(form.indexOf("<OwnershipChoices")<form.indexOf("<PurposeChoices"));
 assert.ok(form.indexOf("<PurposeChoices")<form.indexOf("<AtsInputPanel"));
 assert.ok(form.indexOf("<AtsInputPanel")<form.indexOf("<FinalInputSummary"));
 assert.match(temp,/previewForm\(file,\{role,stage\}\)/);assert.match(temp,/onResult\("temporary-result",screen,epoch\)/);assert.match(temp,/reviewedRevision!==contextRevision/);
 assert.doesNotMatch(temp,/axios\.get|axios\.delete|\/api\/resumes\/|\/api\/student-profile|\/api\/portfolio|localStorage|sessionStorage/);
 assert.match(page,/This temporary result was not saved/);assert.match(page,/Fresh general review loaded; no prior session report is available after a reload/);
});
test("overview dark controls explicitly retain charcoal and readable foreground",()=>{
 const css=readFileSync(new URL("../src/styles/resumeOverview.css",import.meta.url),"utf8");
 assert.match(css,/html\[data-career-theme="dark"\] \.resume-overview \.resume-overview-metric\{background:#1d1d1d!important;color:#f6f6f6!important/);
 assert.match(css,/html\[data-career-theme="dark"\] \.resume-overview \.resume-overview-tile\{background:#242424!important;color:#f6f6f6!important/);
 const overview=readFileSync(new URL("../src/pages/ResumeOverview.jsx",import.meta.url),"utf8");
 assert.match(overview,/onPortfolioReview\(primaryRow\)/);assert.match(overview,/onPortfolioReanalyze\(primaryRow\)/);assert.match(page,/const modeNav=screen!=="builder"&&screen!=="overview"\?<div className="resume-mode-navigation"><nav className="career-feature-tabs"/);
});

test("own Resume Analysis setup has the requested concise title without a studio eyebrow",()=>{
 assert.match(own,/<PageHeader icon=\{FileSearch\} title="Resume Analysis"[^>]*headingId="resume-center-view-heading" headingTabIndex=\{-1\}\/>\{modeNav\}/);
 assert.doesNotMatch(own,/>Resume studio<|Prepare your Resume review/);
 assert.match(temp,/<PageHeader icon=\{FileSearch\} title="Temporary resume review"[^>]*headingId="resume-center-view-heading" headingTabIndex=\{-1\}\/>\{modeNav\}/);
});
