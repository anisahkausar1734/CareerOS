import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {mentorReview} from "../src/utils/projectIntelligence.js";
import {interviewEvidenceGroups,interviewStageGuidance,projectStatusLabel} from "../src/utils/projectInterviewEvidence.js";
const evidence={fetchedAt:"2026-12-25T06:00:00Z",treeStatus:"COMPLETE",observed:["Documentation","Architecture / structure","Testing","Deployment","Security practice"],sourceStatus:"CHECKED_ARCHIVE",sourceCandidates:13,sourceImplementationCount:10,sourceTestCount:3,sourceIndicators:["PY_IMPLEMENTATION","PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_VALIDATION","PY_VALIDATION","PY_DJANGO_TEST","PY_TEST_ASSERTION"],archiveCoverage:{commitSha:"a".repeat(40),meaningfulImplementation:5,meaningfulTests:2,eligibleCandidates:13},previousReview:{commitSha:"b".repeat(40),fetchedAt:"2026-12-20",indicators:["PY_IMPLEMENTATION"],meaningfulImplementation:3,meaningfulTests:1}};
const project={id:"p1",status:"COMPLETED",projectName:"Fictional library",description:"Synthetic book records",techStack:["Python","Django"],individualContribution:"Implemented a validation example",achievements:"Recorded a synthetic example",publicEvidence:evidence};
const profile={currentYear:"3rd Year",dreamRole:"Backend Engineer",weeklyHours:3};
const get=(r,id)=>r.criteria.find(c=>c.id===id);
test("twelve review areas cover all eighteen actionable interview checks, no universal hiring score",()=>{
 const r=mentorReview(project,profile);assert.equal(interviewEvidenceGroups.length,12);assert.equal(r.criteria.length,18);
 const flattened=interviewEvidenceGroups.flatMap(g=>g.ids);
 assert.equal(new Set(flattened).size,18);assert.deepEqual([...flattened].sort(),r.criteria.map(c=>c.id).sort());
 assert.ok(r.criteria.every(c=>c.evidence&&c.next&&c.action));
 assert.equal(get(r,"purpose").status,"recorded");assert.equal(get(r,"ownership").status,"recorded");
 assert.equal(get(r,"security").status,"unknown");assert.equal(get(r,"performance").status,"unknown");assert.equal(get(r,"originality").status,"unknown");
 assert.equal(get(r,"tests").status,"observed");assert.match(get(r,"tests").evidence,/no test was executed/i);
 assert.equal(get(r,"ml").status,"conditional");
 assert.equal(get(r,"demo").status,"observed");assert.match(get(r,"demo").evidence,/startup and deployment were not attempted/i);
 assert.ok(r.questions.some(q=>q.includes("Django URL")));assert.ok(r.questions.at(-1).includes("personally implement"));
 assert.ok(r.comparison.added.includes("PY_DJANGO_TEST"));
});
test("missing and partial evidence are distinguished and only three actionable priorities are selected",()=>{
 const partial={...evidence,treeStatus:"PARTIAL",sourceStatus:"ARCHIVE_PARTIAL",observed:[],missing:[],sourceIndicators:["PY_IMPLEMENTATION"],sourceTestCount:0};
 const r=mentorReview({...project,description:"",individualContribution:"",achievements:"",publicEvidence:partial},profile);
 assert.equal(get(r,"purpose").status,"unknown");assert.equal(get(r,"ownership").status,"needs");assert.equal(get(r,"results").status,"needs");
 assert.equal(get(r,"tests").status,"unknown");assert.equal(get(r,"correctness").status,"unknown");assert.equal(get(r,"docs").status,"unknown");
 assert.equal(r.actions.length,3);assert.ok(r.actions.some(a=>["architecture","tests","security","deployment"].includes(a.id)));
 assert.ok(r.actions.every(a=>a.focus&&a.criterionIds.length&&a.action&&a.done));
 assert.deepEqual(mentorReview({...project,description:"",individualContribution:"",achievements:"",publicEvidence:partial,completedImprovements:[r.actions[0].id]},profile).actions.map(a=>a.id),r.actions.map(a=>a.id));
});
test("domain-specific ML missing evaluation is actionable; manual project and unsupported paths are not failures",()=>{
 const ml={...evidence,sourceIndicators:["PY_IMPLEMENTATION","PY_ML_WORKFLOW"],sourceTestCount:0};
 const result=mentorReview({...project,techStack:["Python","PyTorch"],publicEvidence:ml},{currentYear:"4th Year",dreamRole:"AI/ML Engineer"});
 assert.equal(get(result,"ml").status,"unknown");assert.ok(result.actions.some(a=>a.criterionIds.includes("ml")));
 assert.ok(result.actions.some(a=>/baseline|held-out/.test(a.action)));
 const manual=mentorReview({status:"PLANNED",techStack:[]},null);assert.equal(manual.assessment.score,undefined);assert.equal(get(manual,"security").status,"conditional");assert.equal(get(manual,"role").status,"conditional");
 assert.equal(get(manual,"results").status,"conditional");assert.equal(get(manual,"implementation").status,"unknown");assert.equal(get(manual,"originality").status,"unknown");
});
test("stage-specific expectations and capitalized enum labels without schema change",()=>{
 for(const [year,match] of [["1st Year",/First year/],["2nd Year",/Second year/],["3rd Year",/Third year/],["4th Year",/Final year/]])assert.match(interviewStageGuidance({currentYear:year,weeklyHours:0}),match);
 assert.match(interviewStageGuidance({currentYear:"1st Year",weeklyHours:0}),/availability is zero/);
 assert.equal(projectStatusLabel("PLANNED"),"Planned");assert.equal(projectStatusLabel("IN_PROGRESS"),"In progress");assert.equal(projectStatusLabel("COMPLETED"),"Completed");assert.equal(projectStatusLabel("ARCHIVED"),"Archived");assert.equal(projectStatusLabel("__proto__"),"Unspecified");
});
test("muted semantic badge colors maintain at least 4.5 contrast in both themes",()=>{
 const css=readFileSync(new URL("../src/styles/projectReviewEvidence.css",import.meta.url),"utf8");
 const lum=hex=>{let h=hex.slice(1);if(h.length===3)h=h.split("").map(x=>x+x).join("");return [0,2,4].map(i=>parseInt(h.slice(i,i+2),16)/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4).reduce((n,v,i)=>n+v*[.2126,.7152,.0722][i],0)};
 const combos=[...css.matchAll(/--project-evidence-bg:(#[0-9a-f]+);--project-evidence-ink:(#[0-9a-f]+);/gi)];assert.equal(combos.length,10);
 for(const [,bg,fg] of combos){const a=lum(bg),b=lum(fg);assert.ok((Math.max(a,b)+.05)/(Math.min(a,b)+.05)>=4.5,bg+" "+fg);}
});

test("neutral counts cover every interview check and never imply a score",()=>{
 const results=["1st Year","2nd Year","3rd Year","4th Year","Unknown"].map(currentYear=>mentorReview(project,{...profile,currentYear}));
 for(const r of results){
  const assessment=r.assessment;assert.equal(assessment.criteria.length,18);assert.equal(Object.values(assessment.counts).reduce((a,b)=>a+b,0),18);
  assert.equal(assessment.score,undefined);assert.equal(assessment.earned,undefined);assert.equal(r.rating,undefined);
  assert.ok(assessment.counts.observed>0&&assessment.counts.recorded>0&&assessment.counts.unknown>0);
  assert.equal(get(r,"ownership").status,"recorded");assert.equal(get(r,"security").status,"unknown");
 }
 assert.deepEqual(results[0].assessment.counts,results[3].assessment.counts);
 const mlEvidence={...evidence,sourceIndicators:["PY_IMPLEMENTATION","PY_ML_WORKFLOW","PY_EVALUATION","PY_TEST_ASSERTION"]};
 assert.equal(get(mentorReview({...project,techStack:["Python","PyTorch"],publicEvidence:mlEvidence},{...profile,dreamRole:"AI/ML Engineer"}),"ml").status,"observed");
 const exploring=mentorReview(project,{...profile,exploring:true,dreamRole:null});assert.equal(get(exploring,"role").status,"conditional");
 const sparse=mentorReview({...project,publicEvidence:{...evidence,sourceStatus:"ARCHIVE_PARTIAL",observed:[],missing:[],sourceIndicators:["PY_IMPLEMENTATION"],sourceTestCount:0}},profile);
 assert.equal(get(sparse,"tests").status,"unknown");assert.equal(get(sparse,"correctness").status,"unknown");
});
test("backend FastAPI evidence and repository HTML metadata never imply a user interface",()=>{
 const fastapi={...evidence,primaryLanguage:"HTML",dependencySignals:["FastAPI — pyproject.toml","SQLAlchemy — pyproject.toml","Pydantic — pyproject.toml"],sourceIndicators:["PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY","PY_PYDANTIC_SCHEMA","PY_SQLALCHEMY_MODEL","PY_SERVICE","PY_FASTAPI_TEST","PY_IMPLEMENTATION","PY_WEB_HANDLER","PY_PERSISTENCE","PY_VALIDATION","PY_TEST_ASSERTION"],missing:["Security practice","Code quality tooling"]};
 const r=mentorReview({...project,techStack:["Python","FastAPI"],publicEvidence:fastapi},profile);
 assert.equal(get(r,"usability").status,"conditional");assert.equal(get(r,"performance").status,"unknown");assert.ok(r.questions.some(q=>/FastAPI/i.test(q)));assert.equal(get(r,"tests").status,"observed");assert.ok(r.unassessed.includes("Security practice")||r.observed.includes("Security practice"));
});
test("optional README structural cues inform purpose and documentation without claiming functionality",()=>{
 const reviewed={...project,description:"",publicEvidence:{...evidence,archiveCoverage:{...evidence.archiveCoverage,readmeStatus:"CHECKED",readmeSignals:["PURPOSE","SETUP","FEATURES"],readmeSections:3}}};
 const r=mentorReview(reviewed,profile);
 assert.equal(get(r,"purpose").status,"observed");assert.equal(get(r,"docs").status,"observed");assert.equal(r.assessment.score,undefined);
 const absent=mentorReview({...reviewed,publicEvidence:{...reviewed.publicEvidence,archiveCoverage:{...evidence.archiveCoverage,readmeStatus:"NO_ROOT_README"}}},profile);
 assert.equal(get(absent,"purpose").status,"unknown");assert.equal(absent.assessment.score,undefined);
 for(const status of ["PARTIAL","UNREADABLE","UNAVAILABLE","NOT_ASSESSED"]){const x=mentorReview({...reviewed,publicEvidence:{...reviewed.publicEvidence,archiveCoverage:{...evidence.archiveCoverage,readmeStatus:status,readmeSignals:["PURPOSE","SETUP"]}}},profile);assert.equal(get(x,"purpose").status,"unknown");assert.equal(get(x,"docs").status,"unknown");}
});
test("same small implementation has different beginner vs advanced expectations and concrete tasks",()=>{
 const r=["1st Year","2nd Year","3rd Year","4th Year",null].map(currentYear=>mentorReview(project,{...profile,currentYear}));
 assert.deepEqual(r[0].assessment.counts,r[3].assessment.counts);
 assert.equal(r[4].assessment.year,"Unknown");
 assert.equal(new Set(r.slice(0,4).map(x=>x.actions.map(a=>a.done).join(" "))).size,4);
 assert.ok(r[0].actions.some(a=>a.done.includes("small workflow")));
 assert.ok(r[3].actions.some(a=>a.done.includes("failure/recovery")));
 const weak=mentorReview({...project,publicEvidence:undefined,individualContribution:""},{...profile,currentYear:"4th Year"});
 assert.ok(weak.actions.some(a=>a.done.includes("small workflow")));assert.equal(weak.assessment.score,undefined);
});
