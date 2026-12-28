import test from "node:test";
import assert from "node:assert/strict";
import {journeyTextError,roleInputError,questionInputError,pdfSelectionError,pdfHeaderError,PDF_LIMIT} from "../src/utils/journeyInputs.js";
import {guidanceRequest} from "../src/utils/unifiedCopilot.js";
import {practiceSet} from "../src/utils/interviewBank.js";
import {compareKnownTerms} from "../src/utils/atsReview.js";
import {compareRequirements} from "../src/utils/internshipAnalysis.js";
import {resumeProjectDraft} from "../src/utils/projectIntelligence.js";
import {draftDownload,remainingPlaceholders} from "../src/utils/resumeRefinement.js";
import {filterLearningRows,learningRows} from "../src/utils/learningLibrary.js";

test("required role and question bounds accept Unicode and ordinary punctuation but reject control data",()=>{
 assert.equal(roleInputError("AI/ML Engineer – C++"),"");
 assert.equal(roleInputError("a".repeat(100)),"");
 for(const invalid of ["", " \u00a0 ", "a".repeat(101), "SQL\nPython", "a\u0000", "a\u0085", 123])assert.ok(roleInputError(invalid));
 assert.equal(questionInputError("How do I debug?\n\tUse Java."),"");
 assert.equal(questionInputError("x".repeat(500)),"");
 for(const invalid of [" ", "x".repeat(501), "bad\u0000", "bad\u007f"]) {
   assert.ok(questionInputError(invalid));assert.equal(guidanceRequest(invalid),null);
 }
 assert.equal(guidanceRequest("What is my roadmap?\n").question,"What is my roadmap?");
 assert.equal(practiceSet("Backend Engineer"+" ".repeat(100),"Beginner"),null);
 assert.ok(practiceSet("Backend Engineer","Beginner"));
 assert.equal(journeyTextError("",{max:100}),"");
});

test("browser-only comparisons refuse oversized or binary/control data without restricting normal multiline text",()=>{
 const review={status:"READY",roleMentions:["Python"],profileMentions:[],roleNotFound:[],profileNotFound:[]};
 const result={declaredMatched:["Python"],resumeReview:review};
 assert.equal(compareKnownTerms(review,"Python\nGit").knownMentioned,1);
 assert.equal(compareRequirements(result,"Python\nGit").length,1);
 for(const invalid of ["Python\u0000","x".repeat(5001),"  "]){
   assert.equal(compareKnownTerms(review,invalid),null);assert.equal(compareRequirements(result,invalid),null);
 }
 assert.equal(filterLearningRows(learningRows(),{query:"Python\u0000"}).length,0);
 assert.ok(filterLearningRows(learningRows(),{query:"Python"}).length);
});

test("project handoff placeholders cannot be downloaded unresolved",()=>{
 const draft=resumeProjectDraft({projectName:"Fictional study tracker",status:"COMPLETED",techStack:["Java"]});
 assert.equal(remainingPlaceholders(draft).length,2);assert.equal(draftDownload(draft),null);
 const resolved=draft.replace("[Describe what you personally implemented]","Implemented the local test fixture.")
   .replace("[Add an actual tested result or outcome if you have evidence]","Tested the empty-list case.");
 assert.ok(draftDownload(resolved));assert.equal(draftDownload("bad\u0000"),null);
});

test("PDF metadata and first-five-byte validation reject wrong or unreadable files before upload",async()=>{
 const file=(text,type="application/pdf")=>new Blob([text],{type});
 assert.equal(await pdfHeaderError(file("%PDF-1.7 synthetic")),"");
 assert.ok(await pdfHeaderError(file("not a PDF")));
 assert.ok(await pdfHeaderError(file("%PDF-","text/plain")));
 assert.ok(await pdfHeaderError(file("")));
 assert.ok(pdfSelectionError({size:PDF_LIMIT+1,type:"application/pdf"}));
 assert.equal(pdfSelectionError({size:PDF_LIMIT,type:"application/pdf"}),"");
 assert.ok(await pdfHeaderError({size:20,type:"application/pdf",slice(){throw Error("fixture")}}));
});
