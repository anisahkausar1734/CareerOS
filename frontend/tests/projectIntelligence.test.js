import test from "node:test";
import assert from "node:assert/strict";
import {projectReview,nextProjects,resumeProjectDraft,reviewDownload,improvementIds,canonicalProjectRole,manifestExplanation,IMPROVEMENTS} from "../src/utils/projectIntelligence.js";
import {searchFeatures,isFeaturePath} from "../src/utils/featureSearch.js";
const p={id:"fiction",projectName:"Toy tracker",status:"COMPLETED",techStack:["Java","SQL"],individualContribution:"Implemented validation",achievements:"One synthetic test passed",completedImprovements:["readme"],publicEvidence:{fetchedAt:"2026-12-24T00:00:00Z",observed:["Documentation"],missing:["Testing"],unassessed:["Scalability"]}};
test("public, self-reported, and unassessed signals remain distinct; prioritize concrete gaps",()=>{
 const view=projectReview(p,{dreamRole:"Backend Engineer",skills:["Java"],currentYear:"3rd Year",weeklyHours:3});
 assert.deepEqual(view.relevant,["Java","SQL"]);assert.deepEqual(view.observed,["Documentation"]);assert.deepEqual(view.missing,[]);assert.ok(view.unassessed.includes("Scalability")&&view.unassessed.includes("Testing"));
 assert.equal(view.actions[0].id,"tests");assert.equal(view.actions.at(-1).id,"readme");assert.match(view.tech.title,/Keep your current stack/);
 assert.equal(projectReview({...p,publicEvidence:null},null).hasEvidence,false);
 assert.equal(improvementIds({completedImprovements:["fake","tests"]})[0],"tests");
 assert.equal(IMPROVEMENTS.length,8);
});
test("all years, no goal, unfinished work, and zero hours",()=>{
 for(const currentYear of ["1st Year","2nd Year","3rd Year","4th Year"]) {
  const profile={currentYear,dreamRole:"Backend Engineer",weeklyHours:3,skills:["SQL"]};
  const next=nextProjects(profile,[]);assert.ok(next.ideas.length);assert.match(next.timing.reason,/year/i);
  const active=nextProjects(profile,[{...p,status:"IN_PROGRESS"}]);assert.match(active.ideas[0].title,/Finish or narrow Toy tracker/);
 }
 assert.match(nextProjects({exploring:true,skills:["Python"]},[]).ideas[0].title,/Python/);
 assert.equal(nextProjects({dreamRole:"Unsupported target"},[]).status,"unsupported");
 assert.equal(nextProjects({weeklyHours:0},[]).status,"paused");
 assert.equal(nextProjects(null,null).status,"unavailable");
});
test("next project avoids exact duplicates and seeks topics beyond completed recorded stack",()=>{
 const profile={dreamRole:"Backend Engineer",skills:["SQL"],weeklyHours:4,currentYear:"3rd Year"};
 const existing=[{...p,projectName:"Local study-task API"}];
 const suggestions=nextProjects(profile,existing);
 assert.ok(suggestions.ideas.length);assert.ok(suggestions.ideas.every(x=>x.title!=="Local study-task API"));
 assert.ok(suggestions.ideas[0].prerequisites.includes("Testing"));
});
test("resume handoff uses completed self-reported facts only, optional placeholders",()=>{
 assert.equal(resumeProjectDraft({...p,status:"IN_PROGRESS"}),null);
 const text=resumeProjectDraft(p);assert.match(text,/Implemented validation/);assert.match(text,/One synthetic test passed/);assert.doesNotMatch(text,/Documentation|Scalability|score/i);
 assert.match(resumeProjectDraft({...p,individualContribution:null,achievements:null}),/\[Describe what you personally implemented\]/);
});
test("one project search destination and legacy safe links remain valid",()=>{
 const results=searchFeatures("project");assert.equal(results.filter(x=>x.label==="Project Intelligence").length,1);
 assert.ok(isFeaturePath("/projects"));assert.ok(isFeaturePath("/project-intelligence"));assert.equal(isFeaturePath("https://example.test"),false);
});

test("final-year completed project with unrecorded evidence takes priority, local downloadable review is honest",()=>{
 const next=nextProjects({dreamRole:"Backend Engineer",currentYear:"4th Year",weeklyHours:4},[p]);
 assert.match(next.ideas[0].title,/Strengthen evidence/);assert.equal(next.ideas[0].projectId,p.id);
 assert.equal(next.ideas.length,1);assert.match(reviewDownload(p,null),/Not assessed: Scalability/);
 assert.match(reviewDownload(p,null),/No employer score/);
});

test("PetClinic-style declarations lead to concrete existing-test guidance, not duplicate tool advice",()=>{
 const demo={...p,publicEvidence:{fetchedAt:"2026-12-25",treeStatus:"COMPLETE",manifestStatus:"CHECKED_SELECTED",manifestFiles:["pom.xml"],dependencySignals:["Spring Boot parent — pom.xml","Spring Boot Web / MVC starter — pom.xml","Spring Data JPA starter — pom.xml","Thymeleaf template starter — pom.xml","Spring Boot test starter — pom.xml"],fileIndicators:["pom.xml","README filename","src/test/ path","Dockerfile"],observed:["Documentation","Testing","Architecture / structure","Deployment"],missing:["Code quality tooling","Security practice"],unassessed:["Scalability"]}};
 const profile={dreamRole:"AI Engineer",skills:["Python"],currentYear:"3rd Year",weeklyHours:4};
 const view=projectReview(demo,profile);assert.equal(view.role,"AI/ML Engineer");assert.equal(view.rawRole,"AI Engineer");
 assert.match(view.roleNote,/do not establish an ML workflow/);assert.notEqual(nextProjects(profile,[]).status,"unsupported");
 assert.ok(view.strengths.some(x=>x.title==="Persistence dependency declared"));assert.ok(view.strengths.some(x=>x.title==="Template engine declared"));
 assert.equal(view.actions[0].id,"tests");assert.match(view.actions.find(x=>x.id==="tests").title,/Run and extend existing/);assert.match(view.actions.find(x=>x.id==="tests").action,/controller test/);
 assert.match(view.actions.find(x=>x.id==="readme").title,/Validate existing/);assert.match(view.actions.find(x=>x.id==="architecture").action,/controller through validation/);
 assert.match(view.tech.title,/Reuse existing Spring/);assert.doesNotMatch(view.tech.title,/Consider JUnit/);
 assert.match(reviewDownload(demo,profile),/Spring Data JPA starter/);assert.equal(profile.dreamRole,"AI Engineer");
});
test("exact alias only and old/partial snapshots are honest",()=>{
 assert.equal(canonicalProjectRole("AI Engineer"),"AI/ML Engineer");assert.equal(canonicalProjectRole("AI Product Manager"),"AI Product Manager");
 for(const status of ["PARTIAL","RATE_LIMITED","BUDGET_UNAVAILABLE","TREE_UNAVAILABLE","FILENAME_ONLY"])assert.ok(manifestExplanation(status).length>15);
 const old=projectReview({...p,publicEvidence:{fetchedAt:"2026-12-24",observed:["Testing"],missing:[],unassessed:["Security practice"]}},null);
 assert.equal(old.manifestStatus,"FILENAME_ONLY");assert.equal(old.dependencySignals.length,0);assert.match(old.tech.title,/Reuse existing/);
 const partial=projectReview({...p,publicEvidence:{fetchedAt:"2026-12-24",manifestStatus:"PARTIAL",observed:[],missing:[],unassessed:["Testing"]}},null);
 assert.match(partial.actions.find(x=>x.id==="tests").title,/Check existing test setup/);assert.doesNotMatch(partial.tech.title,/JUnit/);
});
