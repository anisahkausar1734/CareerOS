import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {resumeCenterReview} from "../src/utils/resumeCenterReview.js";
import {presentationGroups,presentationStatus,presentationGlance,REVIEW_GROUPS} from "../src/utils/resumeReviewPresentation.js";
const observed=id=>({id,status:"OBSERVED",evidence:"Recognized text pattern.",action:"Verify actual work."});
const missing=id=>({...observed(id),status:"NOT_DETECTED"});
const unknown=id=>({...observed(id),status:"NOT_ASSESSED"});
test("all actual and manual criteria are each grouped once, optional absences are neutral",()=>{
 const view=resumeCenterReview({status:"READY",documentEvidence:{checks:[observed("education"),missing("projects"),missing("experience"),missing("publications"),missing("skills"),unknown("certifications")]}});
 const groups=presentationGroups(view),grouped=groups.flatMap(g=>g.checks.map(x=>x.id));
 assert.equal(grouped.length,view.checks.length);assert.equal(new Set(grouped).size,view.checks.length);
 assert.deepEqual([...grouped].sort(),view.checks.map(x=>x.id).sort());
 assert.equal(groups.length,REVIEW_GROUPS.length);
 assert.equal(presentationStatus(missing("projects")),"Optional · Not detected");
 assert.equal(presentationStatus(missing("experience")),"Optional · Not detected");
 assert.equal(presentationStatus(missing("publications")),"Optional · Not detected");
 assert.equal(presentationStatus(missing("result_wording")),"Optional · Not detected");
 assert.equal(presentationStatus(missing("skills")),"Needs evidence");
 assert.equal(presentationStatus(unknown("skills")),"Not assessed");
 assert.equal(presentationStatus(unknown("identity-manual")),"Check manually");
 assert.equal(presentationStatus(observed("repeated_lines")),"Review repeated wording");
 assert.equal(presentationStatus(missing("repeated_lines")),"No repeat cue detected");
});
test("glance only reports actually observed section labels, not activity numbers or absent skills",()=>{
 const view={checks:[{...observed("education"),label:"Education"},{...unknown("projects"),label:"Projects"},{...missing("skills"),label:"Skills"},{...observed("research"),label:"Research work"},{...observed("degree"),label:"Degree"}]};
 assert.deepEqual(presentationGlance(view),["Education","Research work"]);
 assert.deepEqual(presentationGlance({checks:[]}),[]);
 assert.deepEqual(presentationGroups({checks:[]}),[]);
});
test("result UI uses accessible tabs and preserves actual role/ATS/growth without document input or API",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeReviewPresentation.jsx",import.meta.url),"utf8");
 for(const label of ["Overview","Strengths","Recruiter & ATS","Role & Company Match","Resume Breakdown","Skills & Projects","Interview Insights","Improvements","Resume checklist score","ReviewExecutive","ReviewActions","Your review at a glance","Section-wise summary"])assert.ok(page.includes(label));
 assert.match(page,/role="tablist"/);assert.match(page,/aria-selected/);assert.match(page,/role="tabpanel"/);assert.match(page,/hidden=\{selected!==i\}/);
 for(const key of ["ArrowLeft","ArrowRight","Home","End"])assert.ok(page.includes(key));
 assert.match(page,/aria-expanded=\{openGroup===g.id\}/);assert.match(page,/setOpenGroup\(openGroup===g.id\?"":g.id\)/);assert.match(page,/hidden=\{openGroup!==g.id\}/);assert.match(page,/technicalPanel/);assert.match(page,/rolePanel/);assert.match(page,/atsPanel/);assert.match(page,/projectPanel/);assert.match(page,/companyPanel/);assert.match(page,/gapPanel/);assert.match(page,/recruiterPanel/);assert.match(page,/sourcePanel/);assert.match(page,/ContextStrip/);
 assert.doesNotMatch(page,/axios|localStorage|sessionStorage|fetch\(|\/100|<input|<textarea/);
});

test("eight tabs consolidate all evidence panels, keyboard wrap and correct overview shortcuts",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeReviewPresentation.jsx",import.meta.url),"utf8");
 assert.match(page,/const TABS=\["Overview","Strengths","Recruiter & ATS","Role & Company Match","Resume Breakdown","Skills & Projects","Interview Insights","Improvements"\]/);
 assert.match(page,/i===TAB\.STRENGTHS[\s\S]*?ResumeStrengths/);assert.match(page,/TAB_ICONS/);assert.match(page,/aria-hidden="true"><Icon size=\{17\}/);
 assert.match(page,/i===TAB\.ATS[\s\S]*?recruiterPanel[\s\S]*?atsPanel/);
 assert.match(page,/i===TAB\.ROLE[\s\S]*?rolePanel[\s\S]*?companyPanel[\s\S]*?sourcePanel\}\{contextPanel\}/);
 assert.match(page,/i===TAB\.SKILLS[\s\S]*?gapPanel[\s\S]*?projectPanel/);
 assert.match(page,/i===TAB\.INTERVIEW[\s\S]*?ReviewInterview/);assert.match(page,/ReviewActions[\s\S]*?improvementPanel/);
 assert.match(page,/tab:TAB\.ATS/);assert.match(page,/tab:TAB\.ROLE/);assert.match(page,/tab:TAB\.IMPROVEMENTS/);
 assert.match(page,/\(index\+1\)%TABS.length/);assert.match(page,/\(index\+TABS.length-1\)%TABS.length/);
 assert.match(page,/tabIndex=\{selected===i\?0:-1\} hidden=\{selected!==i\}/);
});
