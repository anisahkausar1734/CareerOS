import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {describedContext,resumeContextModel,ownResumeProfile,ownResumeProjects,applicantDescriptionError,branchExample,partialResumeText,resumeComparisonData} from "../src/utils/resumeContext.js";
import {resumeCenterReview,resumeCenterReport} from "../src/utils/resumeCenterReview.js";
import {compareKnownTerms} from "../src/utils/atsReview.js";
const check=(id,status)=>({id,label:id,status,evidence:"Synthetic evidence",action:"Inspect original."});
const data={status:"READY",targetRole:"Backend Engineer",academicStage:"3rd Year",roleCoverage:40,roleMentions:["Java","SQL"],roleNotFound:["Python","REST APIs"],profileMentions:["Java"],profileNotFound:["Python"],documentEvidence:{hasPdf:true,pageCount:2,pagesWithUsableText:2,checks:[check("email","OBSERVED"),check("projects","NOT_DETECTED"),check("education","NOT_DETECTED"),check("skills","NOT_DETECTED"),check("action_wording","NOT_DETECTED"),check("result_wording","NOT_DETECTED"),check("research","OBSERVED")]}};
test("short descriptions recognize explicit practice cautiously and keep negatives/aspirations separate",()=>{
 const view=describedContext("I used Java and SQL. I have no Python experience. I want to learn React. We built a hackathon project with MongoDB. Kubernetes is mentioned.");
 assert.deepEqual(view.practiced,["Java","SQL"]);assert.ok(view.uncertain.includes("Python")&&view.uncertain.includes("React"));assert.ok(view.mentioned.includes("MongoDB")&&view.mentioned.includes("Kubernetes"));assert.ok(view.evidence.includes("competition")&&view.evidence.includes("project"));
 const ml=describedContext("I used Machine Learning. I have not done an internship; I built a project.");assert.ok(ml.practiced.includes("Machine Learning"));assert.ok(ml.uncertainEvidence.includes("internship"));assert.ok(ml.evidence.includes("project"));
 assert.deepEqual(describedContext("I used JavaScript. I am learning Java.").practiced,["JavaScript"]);
 const careful=describedContext("I have a project about Python. I have used Java. I have theoretical knowledge of SQL. My goal is to learn React. I am looking to practice Docker. I practiced C++.");
 assert.ok(careful.mentioned.includes("Python"));assert.ok(careful.evidence.includes("project"));assert.ok(careful.practiced.includes("Java")&&careful.practiced.includes("C++"));assert.ok(careful.uncertain.includes("SQL")&&careful.uncertain.includes("Docker"));assert.ok(!careful.practiced.includes("React"));

 assert.ok(applicantDescriptionError("x".repeat(751)));assert.deepEqual(describedContext("x".repeat(751)).practiced,[]);
});
test("own context strips identifying/private raw fields, recognizes legacy stage and keeps project counts self-reported",()=>{
 const profile=ownResumeProfile({fullName:"Not used",email:"not used",currentYear:"Third year",branch:"Mechanical Engineering",dreamRole:"Backend Engineer",nextGoal:"HIGHER_STUDIES",weeklyHours:0,skills:["Java","Python","Java"]});
 assert.equal(profile.year,"3rd Year");assert.equal(profile.application,"Higher studies");assert.equal(profile.hours,0);assert.deepEqual(profile.skills,["Java","Python"]);assert.equal(profile.email,undefined);assert.equal(profile.fullName,undefined);assert.equal(ownResumeProfile({}),null);
 const rows=ownResumeProjects([{status:"COMPLETED",projectName:"Secret title",individualContribution:"private raw contribution",achievements:"private result"},{status:"IN_PROGRESS"},{status:"ARCHIVED"}]);
 assert.deepEqual(rows,{active:2,complete:1,reviewed:0,withContribution:1,withOutcome:1});assert.doesNotMatch(JSON.stringify(rows),/Secret|private/);assert.equal(ownResumeProjects([{status:"invalid"}]),null);
});
test("exact PDF statuses, declared practice and unrecorded terms remain separate; no unassessed skill labelled missing",()=>{
 const profile=ownResumeProfile({currentYear:"3rd Year",skills:["Java","Python"],branch:"CSE"});
 const model=resumeContextModel({data,personal:true,profile,description:"I used React.",jd:"Java SQL Python React Docker"});
 const get=term=>model.terms.find(x=>x.term===term);
 assert.deepEqual([get("Python").practice,get("Python").pdf],["recorded","missing"]);
 assert.deepEqual([get("SQL").practice,get("SQL").pdf],["unrecorded","found"]);
 assert.deepEqual([get("React").practice,get("React").pdf],["described","unknown"]);
 assert.deepEqual([get("Docker").practice,get("Docker").pdf],["unrecorded","unknown"]);
 const temp=resumeContextModel({data,personal:false,profile,projects:{active:5},phase:"Recent graduate",branch:"Civil engineering",description:"I used React.",jd:"Python"});
 assert.equal(temp.profile,null);assert.equal(temp.projects,null);assert.equal(temp.branch,"Civil engineering");assert.equal(temp.careerPhase,"Recent graduate");assert.equal(temp.terms.find(t=>t.term==="Python").practice,"unspecified");
});
test("incomplete extraction leaves unmatched terms unassessed, preserves positive facts and never triggers missing-listing priority",()=>{
 const partial={...data,documentEvidence:{...data.documentEvidence,pagesWithUsableText:1,checks:data.documentEvidence.checks.map(c=>c.status==="NOT_DETECTED"?{...c,status:"NOT_ASSESSED"}:c)}};
 assert.equal(partialResumeText(partial),true);
 const view=resumeCenterReview(partial,"Industry internship",{personal:true,profile:ownResumeProfile({skills:["Python"]}),jd:"Python Java"});
 assert.deepEqual(view.roleMissing,[]);assert.deepEqual(view.profileMissing,[]);assert.ok(view.partialUndetected.includes("Python"));assert.ok(view.roleFound.includes("Java"));assert.equal(view.contextModel.terms.find(t=>t.term==="Python").pdf,"unknown");
 assert.ok(view.priorities.every(x=>x.id!=="listing-terms"&&x.id!=="role-terms"&&x.id!=="profile-terms"));
 const compared=compareKnownTerms(resumeComparisonData(partial),"Java Python");assert.deepEqual(compared.found,["Java"]);assert.deepEqual(compared.missing,[]);
});
test("actual role/application/stage/branch context yields distinct top three and truthful examples",()=>{
 const early=resumeCenterReview({...data,academicStage:"1st Year"},"General review / Not sure",{branch:"Mechanical Engineering",phase:"Current student",description:"I have not done a project."});
 const final=resumeCenterReview({...data,academicStage:"4th Year"},"Campus placement / graduate job",{branch:"CSE",phase:"Current student",description:"I built a project using Java."});
 const research=resumeCenterReview(data,"Research internship / fellowship",{branch:"Mechanical Engineering",description:"I conducted a research project."});
 assert.notDeepEqual(early.priorities.map(x=>x.id),final.priorities.map(x=>x.id));assert.ok(research.priorities.some(x=>x.id==="research-evidence"));
 for(const view of [early,final,research]){assert.equal(view.priorities.length,3);assert.ok(view.priorities.every(x=>x.why&&x.action&&x.example));}
 assert.ok(early.priorities.some(x=>/do not invent/.test(x.action)));assert.match(branchExample("Mechanical Engineering",""),/Modeled/);assert.match(branchExample("","Unreviewed custom role"),/Completed/);
 const personal=resumeCenterReview(data,"Industry internship",{personal:true,profile:ownResumeProfile({skills:["Python"]}),projects:{active:2,complete:1,reviewed:0,withContribution:1,withOutcome:1},jd:"Python",description:"I used Python. PRIVATE DESCRIPTION SENTENCE"});
 assert.ok(personal.priorities.some(x=>x.id==="listing-terms"));assert.ok(personal.priorities.some(x=>/saved portfolio/.test(x.action)));
 assert.doesNotMatch(resumeCenterReport(data,personal),/PRIVATE DESCRIPTION SENTENCE/);
});
test("context UI stays mode-scoped and includes optional source, why/how/example controls",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
 const own=page.split("function ReviewWorkspace")[1].split("function TemporaryWorkspace")[0],temp=page.split("function TemporaryWorkspace")[1].split("function ResumeModeWorkspace")[0];
 assert.match(own,/api\/student-profile/);assert.match(own,/api\/portfolio\/me/);assert.match(own,/controller.abort\(\)/);
 assert.doesNotMatch(temp,/axios\.get|api\/student-profile|api\/portfolio/);
 assert.match(temp,/Career stage \(optional\)/);assert.match(temp,/Branch \/ field \(optional\)/);assert.match(temp,/previewForm\(file,\{role,stage\}\)/);
 assert.match(page,/Context used for this review/);assert.match(page,/Example template:/);assert.match(page,/Terms you described as practiced/);assert.doesNotMatch(page,/localStorage|sessionStorage|form.append\("description"/);
});
