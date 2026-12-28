import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {resumeContextModel,ownResumeProfile} from "../src/utils/resumeContext.js";
import {resumeCenterReview,resumeCenterReport} from "../src/utils/resumeCenterReview.js";
import {savedProjectEvidence,resumeProjectChoices,selectedResumeProject,resumeProjectInclusion,resumeScreeningSummary,splitResumePriorities,requirementError} from "../src/utils/resumeFinalReview.js";
const check=(id,status)=>({id,label:id,status,evidence:"Synthetic text signal",action:"Inspect actual evidence."});
const base={status:"READY",academicStage:"3rd Year",targetRole:"Backend Engineer",roleCoverage:25,roleMentions:["SQL","Java"],roleNotFound:["Python","Docker"],profileMentions:["Java"],profileNotFound:["Python"],documentEvidence:{hasPdf:true,pageCount:2,pagesWithUsableText:2,checks:[check("email","OBSERVED"),check("education","OBSERVED"),check("projects","NOT_DETECTED"),check("skills","NOT_DETECTED"),check("action_wording","NOT_DETECTED"),check("result_wording","OBSERVED"),check("link","OBSERVED"),check("certifications","OBSERVED")]}};
test("listing structure is only user-labeled: required/preferred/both/plain, never inferred or negated",()=>{
 const model=resumeContextModel({data:base,personal:true,profile:ownResumeProfile({skills:["Python","Java"]}),jd:"Java required; no C++ needed",required:"Python SQL",preferred:"SQL Docker"});
 const find=x=>model.terms.find(t=>t.term===x);
 assert.equal(find("Python").kind,"required");assert.equal(find("Python").source,"Required (you marked)");assert.equal(find("SQL").kind,"both");assert.equal(find("SQL").source,"Both (you marked; clarify)");assert.equal(find("Docker").kind,"preferred");assert.equal(find("Java").kind,"general");assert.equal(find("Java").source,"Listing mention");assert.equal(find("C++"),undefined);
 assert.equal(find("Python").pdf,"missing");assert.equal(find("Python").practice,"recorded");
 assert.ok(requirementError("x".repeat(1501)));assert.deepEqual(resumeContextModel({data:base,required:"no Python required"}).terms,[]);
 const partial=resumeContextModel({data:{...base,documentEvidence:{...base.documentEvidence,pagesWithUsableText:1}},required:"Python"});assert.equal(partial.terms.find(t=>t.term==="Python").pdf,"unknown");
});
test("user-marked required uncertainty precedes a preferred wording opportunity, not an eligibility verdict",()=>{
 const view=resumeCenterReview(base,"Industry internship",{personal:true,profile:ownResumeProfile({skills:["Python"]}),required:"Docker",preferred:"Python"});
 assert.ok(view.priorities.some(x=>x.label==="Verify a user-marked required term"));assert.ok(view.priorities.every(x=>x.label!=="Connect a relevant recorded skill to evidence"));
 const lanes=splitResumePriorities(view);assert.ok(lanes.build.some(x=>x.id==="target-review"&&x.conditional.includes("If not")));assert.equal(lanes.edit.length+lanes.build.length,3);
});
test("project choice requires explicit consent, minimizes loaded records and never infers PDF project presence",()=>{
 const choices=resumeProjectChoices([{id:"fixture",projectName:"Private sample project",status:"COMPLETED",techStack:["Python","Docker","SQL"],description:"secret text",individualContribution:"secret contribution",achievements:"secret result",githubUrl:"https://private.example.test"},{id:"planned",projectName:"Not selected",status:"PLANNED"},{id:"another",projectName:"Archived record",status:"ARCHIVED"}]);
 assert.equal(choices.length,1);assert.doesNotMatch(JSON.stringify(choices),/secret|https/);
 assert.equal(selectedResumeProject(choices,"fixture",false),null);assert.equal(selectedResumeProject(choices,"fixture",true,false),null);assert.equal(selectedResumeProject(choices,"",true),null);
 const selected=selectedResumeProject(choices,"fixture",true),suggestion=resumeProjectInclusion(selected,base);
 assert.deepEqual(suggestion.possibleSkills,["Python","Docker"]);assert.ok(suggestion.prompt.includes("has not verified"));assert.equal(suggestion.contributionRecorded,true);
 const partial=resumeProjectInclusion(selected,{...base,documentEvidence:{...base.documentEvidence,pagesWithUsableText:1}});assert.deepEqual(partial.possibleSkills,[]);
 const view=resumeCenterReview(base,"Industry internship",{personal:true,selectedProject:selected,projects:{complete:1,withContribution:1}});
 assert.ok(view.priorities.some(x=>x.action.includes("saved project you selected")));assert.doesNotMatch(resumeCenterReport(base,view),/Private sample project|secret/);
 assert.equal(resumeProjectInclusion(selected,{status:"RESUME_REQUIRED"}),null);
});
test("screening evidence and action lanes preserve recognized cues, no invented verdict or absent ability",()=>{
 const view=resumeCenterReview(base,"Industry internship",{personal:false,description:"I have not done a project."}),summary=resumeScreeningSummary(view),lanes=splitResumePriorities(view);
 assert.match(summary.scope,/no recruiter opinion/);assert.match(summary.links,/link-shaped text cue/);assert.ok(summary.prompts.length<=3);assert.ok(summary.prompts.some(p=>p.id==="credential"));assert.equal(lanes.edit.length+lanes.build.length,3);assert.ok(lanes.build.some(row=>row.id==="projects"&&row.conditional.startsWith("First check")));
 assert.equal(new Set([...lanes.edit,...lanes.build].map(x=>x.id)).size,3);assert.equal(resumeScreeningSummary({ready:false}),null);
 const partial=resumeScreeningSummary({...view,partial:true});assert.match(partial.scope,/unassessed/);
});
test("final controls stay browser-only and temporary never receives personal project controls or selection",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
 const own=page.split("function ReviewWorkspace")[1].split("function TemporaryWorkspace")[0],temp=page.split("function TemporaryWorkspace")[1].split("function ResumeModeWorkspace")[0];
 assert.match(own,/resumeProjectChoices\(raw\)/);assert.equal((own.match(/\/api\/portfolio\/me/g)||[]).length,1);assert.match(own,/selectedResumeProject\(projectChoices,selectedProjectId,projectConsent\)/);
 assert.doesNotMatch(temp,/ProjectSuggestion|selectedProjectId|resumeProjectChoices|axios\.get/);assert.match(temp,/previewForm\(file,\{role,stage\}\)/);
 assert.match(page,/Edit your Resume now/);assert.match(page,/Build real evidence next/);const presentation=readFileSync(new URL("../src/pages/ResumeReviewPresentation.jsx",import.meta.url),"utf8");assert.match(presentation,/Resume checklist score/);assert.match(presentation,/ReviewInterview/);assert.match(page,/Required skills or criteria \(optional\)/);assert.match(page,/Preferred skills or criteria \(optional\)/);assert.match(page,/Link check \(manual, not fetched\)/);
 assert.doesNotMatch(page,/localStorage|sessionStorage|form.append\("required|form.append\("preferred/);
});

test("only matching selected saved repository evidence is reused, with no raw URL or unsupported quality claim",()=>{
 const row={id:"fixture",projectName:"Project",status:"COMPLETED",githubUrl:"https://github.com/example/demo",publicEvidence:{repositoryUrl:"https://github.com/EXAMPLE/demo/",fetchedAt:"2026-12-25T12:00:00Z",treeStatus:"COMPLETE",observed:["Documentation","Testing"],missing:[],unassessed:[],sourceStatus:"NOT_REQUESTED",sourceIndicators:["PRIVATE_RAW"],description:"private source"}};
 const evidence=savedProjectEvidence(row);
 assert.ok(evidence);assert.ok(evidence.observed.some(c=>c.id==="documentation"));assert.ok(evidence.observed.some(c=>c.id==="testFiles"));assert.doesNotMatch(JSON.stringify(evidence),/https|PRIVATE_RAW|private source/);
 assert.match(evidence.scope,/no code execution/);assert.equal(savedProjectEvidence({...row,githubUrl:"https://github.com/example/other"}),null);assert.equal(savedProjectEvidence({...row,publicEvidence:{...row.publicEvidence,fetchedAt:"invalid"}}),null);
 const choices=resumeProjectChoices([row]);assert.equal(selectedResumeProject(choices,"fixture",false),null);const selected=selectedResumeProject(choices,"fixture",true);assert.deepEqual(resumeProjectInclusion(selected,base).publicReview,evidence);
});
