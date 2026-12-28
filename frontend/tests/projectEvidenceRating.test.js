import test from "node:test";
import assert from "node:assert/strict";
import {reviewedEvidenceRating,sourceEvidence} from "../src/utils/projectEvidenceRating.js";
import {projectReview,nextProjects} from "../src/utils/projectIntelligence.js";
const demo={
 fetchedAt:"2026-12-25T00:00:00Z",treeStatus:"COMPLETE",manifestStatus:"CHECKED_SELECTED",manifestFiles:["pom.xml"],dependencySignals:["Spring Boot Web / MVC starter — pom.xml","Spring Data JPA starter — pom.xml","Thymeleaf template starter — pom.xml","Spring Boot test starter — pom.xml"],
 observed:["Documentation","Architecture / structure","Maintainability / dependencies","Testing","Deployment"],missing:["Code quality tooling","Security practice"],unassessed:["Scalability","Complexity"],
 sourceStatus:"CHECKED_SAMPLE",sourceCandidates:29,sourceImplementationCount:3,sourceTestCount:2,sourceSampleKinds:["Java web sample","Java test sample","Java data sample"],
 sourceIndicators:["JAVA_WEB_HANDLER","JAVA_IMPLEMENTATION","JAVA_PERSISTENCE","JAVA_WEB_TEST","JAVA_TEST_ASSERTION","JAVA_VALIDATION"]
};
test("source evidence is independent of year, not an overall grade",()=>{
 const results=["1st Year","2nd Year","3rd Year","4th Year","Unknown"].map(currentYear=>reviewedEvidenceRating(demo,{currentYear}));
 for(const result of results){assert.equal(result.score,undefined);assert.equal(result.rows.find(r=>r.id==="execution").status,"unknown");assert.ok(result.rows.every(r=>r.weight===undefined));assert.deepEqual(result,results[0]);}
});
test("absence of recognized tests or defensive cues never becomes failure",()=>{
 const weaker={...demo,sourceIndicators:["JAVA_IMPLEMENTATION","JAVA_WEB_HANDLER","JAVA_VALIDATION"]};
 const result=reviewedEvidenceRating(weaker,{currentYear:"4th Year"});
 assert.equal(result.rows.find(r=>r.id==="testSource").status,"unknown");
});
test("no source or unsupported source cannot support implementation assessment",()=>{
 for(const snapshot of [null,{...demo,sourceStatus:"NOT_REQUESTED"},{...demo,sourceStatus:"NO_SUPPORTED_SOURCE"},{...demo,sourceImplementationCount:0},{...demo,sourceIndicators:["MADE_UP"]}]){
  const result=reviewedEvidenceRating(snapshot,null);assert.equal(result.score,undefined);assert.equal(result.hasSubstantiveCue,false);
 }
});
test("partial source and tree never invent missing evidence",()=>{
 const source={...demo,treeStatus:"PARTIAL",sourceStatus:"RATE_LIMITED",sourceImplementationCount:1,sourceTestCount:0,sourceIndicators:["JAVA_IMPLEMENTATION"],observed:[],missing:["Documentation","Testing"]};
 const result=reviewedEvidenceRating(source,{currentYear:"3rd Year"});
 assert.ok(result.rows.every(r=>r.status!=="needs"));assert.equal(result.rows.find(r=>r.id==="testSource").status,"unknown");assert.equal(result.rows.find(r=>r.id==="documentation").status,"unknown");
});
test("PetClinic-style review grounds concrete actions in source rather than duplicate tools",()=>{
 const p={id:"p",projectName:"Fictional PetClinic-style app",status:"COMPLETED",techStack:["Java","SQL"],individualContribution:"Fictional",achievements:"Recorded result",completedImprovements:[],publicEvidence:demo};
 const profile={dreamRole:"AI Engineer",currentYear:"3rd Year",skills:["Python"],weeklyHours:3};
 const view=projectReview(p,profile);assert.equal(view.role,"AI/ML Engineer");assert.equal(view.sourceAssessment.hasSubstantiveCue,true);
 assert.match(view.actions.find(x=>x.id==="tests").title,/observed Java request test/);
 assert.match(view.actions.find(x=>x.id==="architecture").title,/observed web\/persistence/);
 assert.match(view.actions.find(x=>x.id==="security").title,/observed defensive/);
 assert.doesNotMatch(view.tech.title,/Consider JUnit/);
 const model=nextProjects(profile,[p]);assert.ok(model.ideas.some(x=>/classifier|error analysis/i.test(x.title)));assert.equal(sourceEvidence(demo).details.some(x=>x.id==="JAVA_WEB_TEST"),true);
});
test("portfolio level up prioritizes demonstrated sample gap without inferring mastery",()=>{
 const p={id:"p",projectName:"Toy app",status:"COMPLETED",techStack:["Java"],individualContribution:"Fictional",achievements:"Recorded",completedImprovements:["tests","readme"],publicEvidence:{...demo,sourceIndicators:["JAVA_IMPLEMENTATION"]}};
 const next=nextProjects({dreamRole:"Backend Engineer",currentYear:"3rd Year",weeklyHours:3,skills:["Java"]},[p]);
 assert.match(next.ideas[0].title,/Level up Toy app/);assert.equal(next.ideas[0].projectId,"p");
});
