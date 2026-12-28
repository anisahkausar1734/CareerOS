import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {DRAFT_LIMIT,JD_LIMIT,VERSION_LIMIT,CONTEXT_LIMIT,insertTemplate,remainingPlaceholders,refinementComparison,textChanges,saveVersion,draftDownload} from "../src/utils/resumeRefinement.js";
const review={status:"READY",roleMentions:["SQL","Backend language (Java/Python/Go)","C++"],roleNotFound:["Git","Java"],profileMentions:["JavaScript"],profileNotFound:["C","React"]};
test("literal known role/declared term comparison, not an ATS score or arbitrary requirements",()=>{
 const r=refinementComparison(review,"SQL, Java, JavaScript, C++, React, Kubernetes","Implemented JavaScript and C++ tasks with SQL.");
 assert.deepEqual(r.found,["SQL","C++","JavaScript"]);
 assert.deepEqual(r.missing,["Java","React"]);
 assert.deepEqual(r.draftFound,["SQL","C++","JavaScript"]);
 assert.deepEqual(r.draftMissing,["Java","React"]);
 assert.equal(r.knownMentioned,5);assert.equal(r.score,undefined);
 assert.deepEqual(refinementComparison(review,"Java required","JavaScript").draftFound,[]);
 assert.equal(refinementComparison({status:"RESUME_REQUIRED"},"Java","Java"),null);
 assert.equal(refinementComparison(review,"x".repeat(JD_LIMIT+1),"Java"),null);
 assert.equal(refinementComparison(review,"Java","x".repeat(DRAFT_LIMIT+1)),null);
});
test("conflicting evidence is never counted as confirmed draft match",()=>{
 const r=refinementComparison({...review,profileNotFound:["SQL"]},"SQL","SQL");
 assert.deepEqual(r.ambiguous,["SQL"]);assert.deepEqual(r.draftFound,[]);assert.deepEqual(r.draftMissing,[]);
});
test("templates are labelled placeholders rather than invented accomplishments; safe plain text export",()=>{
 const template=insertTemplate("My own text",0);
 assert.match(template,/^My own text\n• Implemented/);
 assert.equal(remainingPlaceholders(template).length,3);
 assert.equal(draftDownload(template),null);
 assert.equal(draftDownload("  "),null);
 assert.equal(insertTemplate("x".repeat(DRAFT_LIMIT),0),null);
 assert.equal(insertTemplate("",99),null);
 const honest="Implemented a fictional example feature.\nTested two fictional cases.";
 assert.deepEqual(draftDownload(honest),{filename:"careeros-refined-resume.txt",type:"text/plain;charset=utf-8",text:honest});
 assert.equal(draftDownload("x".repeat(DRAFT_LIMIT+1)),null);
});
test("line comparison does not treat duplicate or moved identical lines as new achievement",()=>{
 assert.deepEqual(textChanges("A\nA\nB","A\nB\nC"),{added:1,removed:1,beforeLines:3,afterLines:3,changed:true});
 assert.deepEqual(textChanges("A\nB","B\nA"),{added:0,removed:0,beforeLines:2,afterLines:2,changed:true});
 assert.equal(textChanges("x".repeat(DRAFT_LIMIT+1),"A"),null);
});
test("session snapshots are immutable and bounded",()=>{
 const first=saveVersion([],"Baseline","",1);
 assert.deepEqual(first,[{id:1,text:"Baseline",label:"Draft"}]);
 let versions=first;
 for(let id=2;id<=8;id++)versions=saveVersion(versions,"Draft "+id,"Fictional role",id);
 assert.equal(versions.length,VERSION_LIMIT);assert.equal(versions[0].id,3);assert.equal(versions.at(-1).text,"Draft 8");
 assert.equal(first.length,1);assert.equal(saveVersion(versions,"Again","",8),null);assert.equal(saveVersion(versions,"A","x".repeat(CONTEXT_LIMIT+1),9),null);assert.equal(saveVersion(versions," ","",9),null);
});
test("workspace only reads own reviewed evidence and never writes private draft or calls legacy endpoint",()=>{
 const source=readFileSync(new URL("../src/pages/ResumeRefinementPage.jsx",import.meta.url),"utf8");
 assert.match(source,/axios\.get\(API_ORIGIN\+path/);
 assert.match(source,/post\(EDITABLE_ENDPOINT,form\)/);assert.match(source,/post\(EDITABLE_SAVED_ENDPOINT,null/);
 assert.doesNotMatch(source,/axios\.(put|delete|patch)|localStorage|sessionStorage|\/api\/resume-refinement|\/api\/resume-pdf/);
 assert.match(source,/key=\{account\.email\}/);
 assert.match(source,/URL\.revokeObjectURL/);
 assert.match(source,/approval!==draft/);
 const routes=readFileSync(new URL("../src/routes/AppRoutes.jsx",import.meta.url),"utf8");
 assert.match(routes,/path="\/resume-refinement"\s+element=\{<ProtectedRoute><ResumeRefinementPage/);
});
