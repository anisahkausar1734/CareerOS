import {test} from "node:test";
import assert from "node:assert/strict";
import {atsPresentation,compareKnownTerms,formatEvidencePercent,JD_LIMIT,resumeReviewEndpoint} from "../src/utils/atsReview.js";
const review={status:"READY",reviewScore:60,roleCoverage:17,profileCoverage:50,checklist:[{title:"Education heading",found:true},{title:"Skills heading",found:false},{title:"Project or experience heading",found:true},{title:"Contact email",found:true},{title:"Evidence/action wording",found:false}],roleMentions:["SQL","Backend language/runtime (Java/Python/Go)"],roleNotFound:["Git"],profileMentions:["JavaScript","C++"],profileNotFound:["Java","C","R","React"],strengths:["Education"],gaps:["Add skills heading"]};
test("only actual checklist and three sections are represented",()=>{
 const v=atsPresentation(review);assert.equal(v.document,60);assert.deepEqual(v.sections,{found:2,total:3});assert.equal(v.role,17);assert.equal(v.found,3);assert.equal(v.total,5);assert.equal(v.atsScore,undefined);assert.equal(resumeReviewEndpoint,"/api/resume-analysis/me");assert.equal(formatEvidencePercent(0),"0%");assert.equal(formatEvidencePercent(null),"Not assessed");
});
test("literal known job terms only, distinguish Java from JavaScript and C++ from C",()=>{
 const r=compareKnownTerms(review,"JavaScript, SQL, React, C++, Git and Kubernetes.");assert.deepEqual(r.found,["SQL","JavaScript","C++"]);assert.deepEqual(r.missing,["Git","React"]);assert.equal(r.knownMentioned,5);assert.deepEqual(r.ambiguous,[]);
 assert.deepEqual(compareKnownTerms(review,"JavaScript only").missing,[]);
 assert.deepEqual(compareKnownTerms(review,"Java required").missing,["Java"]);
 assert.deepEqual(compareKnownTerms(review,"C and R and Kubernetes only").found,[]);
});
test("unsupported and empty state, bounded job input and ambiguous terms",()=>{
 assert.equal(atsPresentation({status:"TEXT_UNAVAILABLE",reviewScore:100}).document,null);
 assert.equal(compareKnownTerms({status:"RESUME_REQUIRED"},"SQL"),null);
 assert.equal(compareKnownTerms(review,"x".repeat(JD_LIMIT+1)),null);
 assert.equal(compareKnownTerms(review," "),null);
 const conflict=compareKnownTerms({...review,profileNotFound:["SQL"]},"SQL");assert.deepEqual(conflict.ambiguous,["SQL"]);assert.equal(conflict.found.length,0);
});
