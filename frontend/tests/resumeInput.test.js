import test from "node:test";
import assert from "node:assert/strict";
import {sourceKind,isTargeted,isOpportunity,purposeFromContext,inputSummary,emptyOpportunity,REVIEW_PURPOSES} from "../src/utils/resumeInput.js";
import {GENERAL_CONTEXT} from "../src/utils/resumeCenterReview.js";
test("document source defaults favor a real existing PDF or explicit new upload; archive never wins silently",()=>{
 assert.equal(sourceKind("auto",{hasResume:true}),"current");
 assert.equal(sourceKind("auto",{hasResume:true,upload:true}),"new");
 assert.equal(sourceKind("auto"),"new");
 assert.equal(sourceKind("archive",{hasResume:true}),"archive");
});
test("general and exploration hide target requirements, opportunity has actual criteria only",()=>{
 assert.equal(REVIEW_PURPOSES.length,4);assert.equal(isTargeted("general"),false);assert.equal(isTargeted("explore"),false);assert.equal(isTargeted("role"),true);assert.equal(isOpportunity("role"),false);assert.equal(isOpportunity("opportunity"),true);
 assert.equal(purposeFromContext("",GENERAL_CONTEXT),"general");assert.equal(purposeFromContext("Backend Engineer",GENERAL_CONTEXT),"role");assert.equal(purposeFromContext("","Research internship / fellowship"),"opportunity");
});
test("summary never implies hidden opportunity criteria or personal project information are used",()=>{
 const summary=inputSummary({personal:false,kind:"sample",purpose:"general",role:"Backend Engineer",listing:true,eligibility:true,project:true,description:true});
 const lookup=Object.fromEntries(summary.map(x=>[x.label,x.value]));
 assert.match(lookup.Applicant,/Sample\/reference/);assert.match(lookup["Role & opportunity"],/No selected role/);assert.equal(lookup["Specific requirements"],"Not provided");assert.match(lookup.Eligibility,/Not assessed/);assert.equal(lookup["Other context"],"Applicant description");
});
test("independent review is temporary; target and explicit project selection labeled separately",()=>{
 const get=args=>Object.fromEntries(inputSummary(args).map(x=>[x.label,x.value]));
 assert.match(get({personal:false,kind:"independent"}).Applicant,/Independent review/);
 const targeted=get({personal:true,purpose:"opportunity",role:"Backend Engineer",listing:true,eligibility:true,project:true});
 assert.match(targeted["Role & opportunity"],/Backend Engineer/);assert.match(targeted["Specific requirements"],/User-entered/);assert.match(targeted.Eligibility,/confirmed/);assert.match(targeted["Other context"],/Explicit project/);
 assert.notEqual(emptyOpportunity().eligibility,emptyOpportunity().eligibility);
});
