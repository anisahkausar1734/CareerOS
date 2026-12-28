import test from "node:test";
import assert from "node:assert/strict";
import {resumeCenterReview} from "../src/utils/resumeCenterReview.js";
import {reviewIntelligence,opportunityLens} from "../src/utils/resumeReviewIntelligence.js";
import {OPPORTUNITIES,opportunitySelection,baseApplication} from "../src/utils/resumeOpportunity.js";
import {EMPTY_ELIGIBILITY} from "../src/utils/resumeAnalyzer.js";
import {resumeChecklistScore,overallResumeChecklist} from "../src/utils/resumeChecklistScore.js";
const cues=["usable_text","degree","institution","education_dates","email","skills","projects","education","research","action_wording","result_wording"];
const pdf={status:"READY",targetRole:"Backend Engineer",academicStage:"4th Year",roleCoverage:100,roleMentions:["Java","SQL","Git"],roleNotFound:[],profileMentions:["Java","SQL","Git"],profileNotFound:["Python"],documentEvidence:{hasPdf:true,pageCount:1,pagesWithUsableText:1,extractedCharacters:550,nonblankLines:12,checks:cues.map(id=>({id,status:"OBSERVED",evidence:"Observed cue",action:"Review"}))},catalogEvidence:{version:"literal-skills-v1",coverage:"COMPLETE",terms:[...["Java","SQL","Git"].map(label=>({label,status:"OBSERVED"})),{label:"Python",status:"NOT_DETECTED"},{label:"Linux",status:"NOT_DETECTED"}]}};
const context={personal:true,profile:{year:"4th Year",branch:"CSE",skills:["Java","SQL","Git","Python"]}};
const view=(kind=baseApplication("Industry internship"),extra={})=>resumeCenterReview(pdf,kind,{...context,...extra});
const model=(opportunity,subtype="",extra={})=>reviewIntelligence({data:pdf,view:view(baseApplication(opportunity)),application:baseApplication(opportunity),opportunity,subtype,purpose:"opportunity",...extra});
test("same PDF, different genuine opportunity guidance and interview focus; checklist does not acquire extra points",()=>{
 const internship=model("Industry internship","Core engineering"),research=model("Research internship / fellowship"),higher=model("Higher studies"),graduate=model("Campus placement / graduate job");
 assert.match(internship.lens.specialty,/measurement constraints/);
 assert.match(research.lens.prompt,/experiment|method/);
 assert.match(higher.lens.why,/Publications are optional/);
 assert.match(graduate.lens.interview,/tradeoff/);
 assert.equal(new Set([internship,research,higher,graduate].map(x=>x.questions[0].prompt)).size,4);
 const scores=["Industry internship","Research internship / fellowship","Higher studies","Campus placement / graduate job"].map(x=>overallResumeChecklist(view(x),resumeChecklistScore(view(x))).score);
 assert.equal(new Set(scores).size,1);
});
test("compact categories, dependent subtype validity, custom and freelance truthful base fallback",()=>{
 assert.equal(OPPORTUNITIES.length,13);
 assert.ok(OPPORTUNITIES.every(x=>typeof baseApplication(x.label)==="string"));
 assert.equal(opportunitySelection("Industry internship","Hackathon").subtype,"");
 assert.equal(opportunitySelection("Competition / technical program","Hackathon").subtype,"Hackathon");
 assert.equal(baseApplication("Other employment / freelance"),"General review / Not sure");
 assert.match(model("Other employment / freelance","Contract / freelance").lens.specialty,/deliverables/);
 for(const type of ["Scholarship / fellowship / grant","Competition / technical program","Student organization / leadership","Entrepreneurship / innovation","Professional development","Custom opportunity"]) assert.notEqual(model(type).lens.title,model("General review / Not sure").lens.title);
 const custom=model("Custom opportunity","",{customName:"Fictional design challenge",customDescription:"Describe a prototype"});
 assert.equal(custom.lens.customName,"Fictional design challenge");
 assert.equal(model("Industry internship","",{customName:"PRIVATE"}).lens.customName,"");
});
test("mandatory eligibility failure overrides high technical match; alternatives grouped, preferred excluded",()=>{
 const eligibility={...EMPTY_ELIGIBILITY,cgpaMin:"8.5",cgpaActual:"7.2",confirmedCriteria:true,confirmedActual:true};
 const result=model("Campus placement / graduate job","",{eligibility,required:"Java OR Python\nSQL\nGit\nLinux",preferred:"Python"});
 // Python explicitly appears in contradictory labels, group still requires clarification rather than forced failure.
 assert.equal(result.eligible.status,"NOT_SATISFIED");
 assert.equal(result.verdict.tone,"fail");assert.match(result.verdict.title,/not satisfied/);assert.equal(result.actions[0].category,"Confirm");
 const grouped=model("Industry internship","",{required:"Java OR Python\nSQL\nLinux",preferred:"Git"});
 assert.deepEqual(grouped.mandatory,{total:3,detected:2,absent:1,unknown:0});
 const unknown=model("Industry internship","",{eligibility:{...eligibility,confirmedActual:false}});
 assert.equal(unknown.verdict.title,"Confirm mandatory eligibility first");
 const conflict=model("Industry internship","",{required:"Python",preferred:"Python"});assert.equal(conflict.conflicts,1);assert.match(conflict.verdict.title,/Check the supplied/);
});
test("temporary review never consumes an unrelated saved project; real personal linked evidence only",()=>{
 const linked={id:"fictional",title:"Fictional project",skills:["Python"],contributionRecorded:true};
 const own=model("Industry internship","",{view:view("Industry internship",{selectedProject:linked})});
 assert.ok(own.questions.some(q=>q.category==="Explicitly linked project"));
 const temp=resumeCenterReview(pdf,"Industry internship",{personal:false,profile:context.profile,selectedProject:linked});
 const other=reviewIntelligence({data:pdf,view:temp,application:"Industry internship"});
 assert.ok(!other.questions.some(q=>q.prompt.includes(linked.title)));
 assert.ok(!other.docGap.some(g=>g.recorded||g.project));
 assert.equal(other.questions.some(q=>q.prompt.includes("Where did you actually use Java")),true);
});
test("unknown / partial evidence doesn't invent eligibility, technical absence, or readiness",()=>{
 const partial={...pdf,catalogEvidence:{...pdf.catalogEvidence,coverage:"PARTIAL",terms:[{label:"Java",status:"OBSERVED"},{label:"Linux",status:"NOT_ASSESSED"}]},documentEvidence:{...pdf.documentEvidence,pageCount:2,pagesWithUsableText:1}};
 const v=resumeCenterReview(partial,"Research internship / fellowship",context);
 const m=reviewIntelligence({data:partial,view:v,required:"Linux"});
 assert.equal(m.verdict.title,"Document evidence is limited");assert.equal(m.mandatory.unknown,1);
 assert.equal(overallResumeChecklist(v).available,false);
 assert.equal(opportunityLens("Industry internship","general",{label:"First year"}).stageKnown,true);
 assert.match(opportunityLens("Industry internship","general",{label:"First year"}).stageNote,/coursework/);
 assert.match(opportunityLens("Industry internship","general",{label:"Final year"}).stageNote,/relevant genuine evidence/);
});
