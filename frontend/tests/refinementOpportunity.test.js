import test from "node:test";
import assert from "node:assert/strict";
import {classifyOpportunity,documentedCriteria,requirementReview,eligibilityReview,candidateEvidence,opportunityContext,opportunityLinkError} from "../src/utils/refinementOpportunity.js";
import {builderToText,textRequirementComparison} from "../src/utils/refinementWorkflow.js";
import {mergeBuilderProfile,newResumeDraft} from "../src/utils/resumeBuilder.js";
const listing="Required qualifications:\nJava or Python\nGraduation batch: 2027 or 2028\nMinimum CGPA 8 / 10\nAllowed degrees: B.Tech or B.E.\nAllowed branches: CSE or IT\nPreferred qualifications:\nDocker\nResponsibilities:\nMaintain APIs\nHow to apply:\nSubmit PDF";
test("classified source heading, alternatives, preferred, submission and exact academic cues",()=>{
 const c=classifyOpportunity(listing);
 assert.deepEqual(c.groups.preferred,["Docker"]);assert.deepEqual(c.groups.submission,["Submit PDF"]);
 const docs=documentedCriteria(c.lines);assert.equal(docs.length,4);assert.deepEqual(docs.map(v=>v.field),["batches","cgpaMin","degrees","branches"]);
 const comparison=textRequirementComparison({jd:listing},"Python","Python Docker",null,null);
 assert.equal(comparison.current.found,1);assert.equal(comparison.current.total,1);
 assert.equal(comparison.rows.find(r=>r.source==="Java or Python").relation,"OR");
 assert.equal(opportunityContext({jd:listing}).submission,"Submit PDF");
});
test("source-backed candidate self report, unknown scale, explicit same-scale failure and profile conflict",()=>{
 const original="Fictional Candidate\nGraduation year: 2028\nCGPA: 7.5/10\nDegree: B.Tech\nBranch: CSE";
 const rows=eligibilityReview({jd:listing},original,{graduationYear:2028,branch:"CSE"},true).rows;
 assert.deepEqual(rows.map(r=>r.status),["SATISFIED","NOT_SATISFIED","SATISFIED","SATISFIED"]);
 const conflict=eligibilityReview({jd:listing},original,{graduationYear:2026,branch:"IT"},true);
 assert.equal(conflict.rows[0].status,"REQUIRES_CONFIRMATION");
 assert.equal(conflict.rows[3].status,"REQUIRES_CONFIRMATION");
 assert.equal(eligibilityReview({jd:listing},original,null,false,{"condition-1":{actual:"8.5",actualScale:"10"}}).rows[1].status,"REQUIRES_CONFIRMATION");
 assert.equal(eligibilityReview({jd:listing},original,null,false,{"condition-1":{actual:"8.5",actualScale:"10",confirmed:true}}).rows[1].status,"SATISFIED");
 assert.equal(eligibilityReview({jd:"Minimum CGPA 8"},"CGPA: 9/10",null,false).rows[0].status,"REQUIRES_CONFIRMATION");
 assert.equal(eligibilityReview({jd:"Minimum CGPA 3 / 4"},"CGPA: 9/10",null,false).rows[0].status,"REQUIRES_CONFIRMATION");
});
test("natural explicit requirements, ambiguity, experience and external isolation",()=>{
 const c={jd:"Applicants must graduate in 2027\nAt least 2 years of relevant experience\nMust be authorized to work in India\nCGPA 8/10 preferred\nBachelor's degree or equivalent"};
 const result=eligibilityReview(c,"Relevant experience: 1 years",{graduationYear:2027,branch:"CSE"},false);
 assert.equal(result.rows[0].status,"UNKNOWN");
 assert.equal(result.rows[1].status,"NOT_SATISFIED");
 assert.equal(result.rows[2].status,"REQUIRES_CONFIRMATION");
 assert.equal(candidateEvidence("",{graduationYear:2027},false).actualBatch.length,0);
 assert.equal(classifyOpportunity("Python is required but Java preferred").groups.jd.length,1);
 assert.equal(opportunityLinkError("https://example.org/jobs"),"");assert.ok(opportunityLinkError("javascript:alert(1)"));assert.ok(opportunityLinkError("https://user:pass@example.org"));
});

test("opportunity-specific dynamic conditions, same explicit unusual scale, applicant source separation",()=>{
 const jd="Eligibility:\nNo active backlogs\nMinimum availability: 3 months\nTeam size: 2 to 4\nMust be an enrolled student\nCertification: AWS Cloud Practitioner\nMinimum CGPA 6/7\nPortfolio must show original work";
 const original="Active backlogs: 1\nAvailability: 4 months\nTeam size: 3\nStudent status: enrolled\nCertification: AWS Cloud Practitioner\nCGPA: 6.1/7";
 const result=eligibilityReview({jd,jdSource:"document"},original,{branch:"CSE",graduationYear:2027},false);
 assert.deepEqual(result.rows.map(r=>r.status),["NOT_SATISFIED","SATISFIED","SATISFIED","SATISFIED","SATISFIED","SATISFIED","REQUIRES_CONFIRMATION"]);
 assert.equal(result.status,"NOT_SATISFIED");assert.equal(result.rows[0].provenance,"Uploaded opportunity document (user supplied)");
 assert.equal(eligibilityReview({jd:"Minimum availability: 3 months"},"Availability: 12 weeks",null,false).rows[0].status,"REQUIRES_CONFIRMATION");
 assert.equal(eligibilityReview({jd:"Minimum CGPA 6/7"},"CGPA: 8/10",null,false).rows[0].status,"REQUIRES_CONFIRMATION");
 assert.equal(eligibilityReview({additional:"Team size: 2 to 4"},"",null,false,{},"Team size: 2").rows[0].status,"SATISFIED");
 assert.equal(eligibilityReview({additional:"Team size: 2 to 4"},"",null,false,{},"Team size: 2").rows[0].candidates[0].source,"Additional applicant information");
});
test("arbitrary documented conditions, skip/remove/adjudication, additions and carried review criteria",()=>{
 const context={jd:"Eligibility:\nMust present original work",resultCriteria:"Maximum 1 active backlog"};
 const original="Active backlogs: 0";
 let result=eligibilityReview(context,original,null,false);
 assert.equal(result.rows.length,2);assert.equal(result.rows[0].status,"REQUIRES_CONFIRMATION");assert.equal(result.rows[1].status,"SATISFIED");
 result=eligibilityReview(context,original,null,false,{"condition-0":{actual:"Original project contribution",manualStatus:"PARTIALLY_DEMONSTRATED",confirmed:true}});
 assert.equal(result.rows[0].status,"PARTIALLY_DEMONSTRATED");
 result=eligibilityReview(context,original,null,false,{"condition-0":{skipped:true}});
 assert.equal(result.rows[0].status,"UNKNOWN");assert.equal(result.status,"UNKNOWN");
 result=eligibilityReview(context,original,null,false,{"condition-0":{removed:true}});
 assert.equal(result.omitted,1);assert.equal(result.rows.length,1);assert.equal(result.status,"UNKNOWN");
 const legacy=eligibilityReview({eligibility:{batches:"2028",actualBatch:"2028",confirmedCriteria:true,confirmedActual:true}},"Graduation year: 2028",null,false);
 assert.equal(legacy.rows[0].status,"SATISFIED");assert.equal(legacy.rows[0].id,"legacy-batches");
 const unconfirmed=eligibilityReview({jd:"Bachelor's degree or equivalent"},"",null,false,{"condition-0":{actual:"Not a bachelor",manualStatus:"NOT_SATISFIED",confirmed:true}});
 assert.equal(unconfirmed.status,"UNKNOWN");
});

test("separately attached document and pasted listing both contribute; removal does not retain its criteria",()=>{
 const context={jd:"Mandatory requirements:\nPython",documentText:"Eligibility:\nMinimum CGPA 8/10"};
 const before=textRequirementComparison(context,"Python","Python",null,null);assert.equal(before.current.found,1);
 assert.equal(eligibilityReview(context,"CGPA: 7/10",null,false).rows[0].provenance,"Uploaded opportunity document (user supplied)");
 assert.equal(eligibilityReview({...context,documentText:""},"CGPA: 7/10",null,false).rows.length,0);
 assert.equal(textRequirementComparison({...context,documentText:""},"Python","Python",null,null).current.found,1);
});

test("one review model corrects classifications and removal for actual comparison and submission",()=>{
 const source={jd:"Required qualifications:\nPython\nEligibility:\nMinimum CGPA 8/10\nHow to apply:\nSubmit PDF",documentText:"Preferred qualifications:\nDocker"};
 const review=requirementReview(source);
 assert.deepEqual(review.rows.map(r=>r.kind),["required","eligibility","submission","preferred"]);
 assert.equal(review.rows[3].provenance,"Uploaded opportunity document (user supplied)");
 const edited={...source,requirementEdits:{"listing-0":{kind:"preferred"},"listing-1":{text:"Minimum CGPA 7/10",kind:"eligibility"},"listing-2":{removed:true}},requirementAdditions:[{kind:"required",text:"Java or SQL"}]};
 assert.equal(textRequirementComparison(edited,"SQL","SQL",null,null).current.total,1);
 assert.equal(eligibilityReview(edited,"CGPA: 7.5/10",null,false).rows[0].status,"SATISFIED");
 assert.equal(opportunityContext(edited).submission,"");
 assert.equal(requirementReview(edited).rows.find(r=>r.id==="listing-1").original,"Minimum CGPA 8/10");
 const removed={...edited,requirementEdits:{"listing-1":{removed:true}}};assert.equal(eligibilityReview(removed,"CGPA: 6/10",null,false).rows.length,0);
});
test("candidate document is applicant evidence, not an employer condition",()=>{
 const context={jd:"Eligibility:\nMinimum CGPA 8/10"};
 const checked=eligibilityReview(context,"",null,false,{},"","CGPA: 8.5/10\nCertification: AWS");
 assert.equal(checked.rows[0].status,"SATISFIED");assert.equal(checked.rows[0].candidates[0].source,"Supporting candidate document (user supplied)");
 assert.equal(eligibilityReview({},"",null,false,{},"","CGPA: 8.5/10").rows.length,0);
});


test("Create Resume handoff retains explicit graduation-year evidence and reveals profile conflict",()=>{
 const oldProfile={fullName:"Synthetic Student",email:"student@example.test",collegeName:"Synthetic College",degree:"B.Tech",branch:"CSE",graduationYear:2028,skills:[]};
 const original=builderToText(mergeBuilderProfile(newResumeDraft(),oldProfile));
 assert.match(original,/B\.Tech · CSE · Synthetic College · Graduation year: 2028/);
 const currentProfile={...oldProfile,graduationYear:2027};
 const candidates=candidateEvidence(original,currentProfile,true).actualBatch;
 assert.deepEqual(candidates,[{value:"2027",scale:"",source:"Recorded profile"},{value:"2028",scale:"",source:"Original Resume text"}]);
 const row=eligibilityReview({jd:"Eligibility:\nGraduation batch: 2027"},original,currentProfile,true).rows[0];
 assert.equal(row.actual,"");assert.equal(row.status,"REQUIRES_CONFIRMATION");
 assert.equal(eligibilityReview({jd:"Eligibility:\nGraduation batch: 2027"},original,null,false).rows[0].status,"NOT_SATISFIED");
});

test("explicit labelled inline education facts preserve their own fields; unrelated text is not reclassified",()=>{
 const original="Synthetic Student\nEducation\nDegree: B.Tech · Branch: CSE · CGPA: 7.5/10 · Graduation year: 2028\n\nProjects\nDemo record · Graduation year: 2029 · Branch: ECE\nReferences\nReference record · CGPA: 9/10";
 const candidates=candidateEvidence(original,{degree:"MBA",branch:"ECE",graduationYear:2027},false);
 assert.deepEqual(candidates.actualDegree,[{value:"B.Tech",scale:"",source:"Original Resume text"}]);
 assert.deepEqual(candidates.actualBranch,[{value:"CSE",scale:"",source:"Original Resume text"}]);
 assert.deepEqual(candidates.actualBatch,[{value:"2028",scale:"",source:"Original Resume text"}]);
 assert.deepEqual(candidates.cgpaActual,[{value:"7.5",scale:"10",source:"Original Resume text"}]);
 assert.equal(candidateEvidence("Education\nB.Tech · CSE · Synthetic College",null,false).actualDegree.length,0);
 assert.equal(candidateEvidence("Education\nB.Tech · CSE · Synthetic College",null,false).actualBranch.length,0);
});
