import test from "node:test";
import assert from "node:assert/strict";
import {mentorReview} from "../src/utils/projectIntelligence.js";
import {sourceEvidence,reviewedEvidenceRating} from "../src/utils/projectEvidenceRating.js";
const archive={fetchedAt:"2026-12-25T06:00:00Z",treeStatus:"COMPLETE",observed:["Documentation","Architecture / structure","Testing","Deployment"],sourceStatus:"CHECKED_ARCHIVE",sourceCandidates:32,sourceImplementationCount:22,sourceTestCount:10,sourceIndicators:["JAVA_IMPLEMENTATION","JAVA_WEB_HANDLER","JAVA_PERSISTENCE","JAVA_TEST_ASSERTION","JAVA_VALIDATION"],archiveCoverage:{commitSha:"a".repeat(40),meaningfulImplementation:18,meaningfulTests:7,eligibleCandidates:32},previousReview:{commitSha:"b".repeat(40),fetchedAt:"2026-12-22",meaningfulImplementation:17,meaningfulTests:6,indicators:["JAVA_IMPLEMENTATION"]}};
test("broader source coverage preserves unassessed evidence and counts",()=>{
 const source=sourceEvidence(archive);assert.equal(source.implementation,22);assert.equal(source.tests,10);assert.equal(source.coverage.meaningfulImplementation,18);
 for(const currentYear of ["1st Year","2nd Year","3rd Year","4th Year","unknown"]){
  const r=reviewedEvidenceRating(archive,{currentYear});assert.equal(r.score,undefined);assert.equal(r.rows.find(x=>x.id==="execution").status,"unknown");
 }
});
test("mentor provides at most three actionable tasks and specific evidence/role questions",()=>{
 const project={publicEvidence:archive,individualContribution:"Fictional contribution",status:"COMPLETED",techStack:["Java"]};
 const result=mentorReview(project,{currentYear:"3rd Year",dreamRole:"AI Engineer",weeklyHours:3});
 assert.equal(result.actions.length,3);assert.ok(result.actions.every(a=>a.why&&a.done&&a.effort));assert.ok(result.strengths.length<=5);assert.ok(result.questions.some(q=>q.includes("HTTP request")));
 assert.equal(result.comparison.priorImplementation,17);assert.ok(result.comparison.added.includes("JAVA_WEB_HANDLER"));
 assert.deepEqual(mentorReview({...project,completedImprovements:[result.actions[0].id]},{}).actions.map(a=>a.id).slice(0,2),mentorReview(project,{}).actions.map(a=>a.id).slice(0,2));
});
test("manual or failed archive stays unrated; incomplete review cannot be compared",()=>{
 assert.equal(mentorReview({},{}).assessment.score,undefined);
 const failed={...archive,sourceStatus:"ARCHIVE_UNAVAILABLE",sourceImplementationCount:0,sourceTestCount:0,sourceIndicators:[]};
 assert.equal(mentorReview({publicEvidence:failed},{}).sourceAssessment.hasSubstantiveCue,false);assert.equal(mentorReview({publicEvidence:failed},{}).comparison,null);
 const partial={...archive,sourceStatus:"ARCHIVE_PARTIAL",sourceIndicators:["JAVA_IMPLEMENTATION"]};
 const r=reviewedEvidenceRating(partial,{});assert.equal(r.rows.find(x=>x.id==="defensive").status,"unknown");
});

test("Django evidence is recognized and old zero or declaration-only snapshots stay honest",()=>{
 const django={...archive,sourceIndicators:["PY_IMPLEMENTATION","PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_URLS","PY_DJANGO_FORM","PY_DJANGO_VALIDATION","PY_VALIDATION","PY_DJANGO_TEST"]};
 const review=mentorReview({publicEvidence:django},{currentYear:"3rd Year",dreamRole:"Backend Engineer"});
 assert.ok(review.sourceAssessment.hasSubstantiveCue);assert.ok(review.staticEvidence.details.some(x=>x.title==="Django model declaration"));assert.ok(review.questions.some(x=>x.includes("Django URL")));
 const zero={...archive,sourceCandidates:0,sourceImplementationCount:0,sourceTestCount:0,sourceIndicators:[]};
 assert.equal(reviewedEvidenceRating(zero,{}).hasSubstantiveCue,false);assert.match(sourceEvidence(zero).explanation,/No eligible supported source/);
 const only={...archive,sourceIndicators:["PY_DJANGO_MODEL","PY_DJANGO_URLS"],sourceStatus:"INSUFFICIENT_SOURCE"};
 assert.equal(reviewedEvidenceRating(only,{}).score,undefined);assert.match(sourceEvidence(only).explanation,/substantive implementation/);
});
