import assert from "node:assert/strict";
import test from "node:test";
import {applyProposal,sectionBlocks,proposals,textRequirementComparison,checklist,builderToText,offerRefinement,peekRefinement,takeRefinement,mentions} from "../src/utils/refinementWorkflow.js";
import {newResumeDraft} from "../src/utils/resumeBuilder.js";
const text="Student\nProjects\n• Actual Python work\n• Actual Python work\nEducation\nB.Tech\nTechnical Skills\nPython  ";
test("exact duplicate and formatting suggestions preserve facts, stale proposals and locks",()=>{
 const list=proposals(text,{opportunity:"Research internship / fellowship"});
 const dedup=list.find(p=>p.label.includes("repeated"));
 assert.ok(dedup);assert.equal(dedup.after.split("Actual Python work").length,2);
 assert.equal(applyProposal(text+"\nEdit",dedup),null);
 assert.ok(!proposals(text,{locked:["Projects"]}).some(p=>p.label.includes("repeated")));
 assert.ok(proposals(text,{opportunity:"Research internship / fellowship"}).some(p=>p.label.includes("Prioritize")));
 assert.deepEqual(proposals(text,{request:"do not reorder",onlySelected:true}),[]);
 assert.equal(sectionBlocks("__proto__\nProjects")[0].heading,"");
});
test("recorded facts require explicit approval; unsupported skills and exact OR distinction",()=>{
 const opts={profile:{skills:["SQL","Python"]},relevantTerms:["SQL"],projects:[{title:"Library",subtitle:"SQL",bullets:["Built search"]}]};
 const p=proposals(text,opts).find(p=>p.label==="Consider recorded skill: SQL");
 assert.ok(p.factual);assert.equal(applyProposal(text,p),null);assert.ok(applyProposal(text,p,true).includes("SQL"));assert.ok(!p.after.includes("Docker"));
 const result=textRequirementComparison({required:"Python or Java\nSQL\nDocker",preferred:"Go",eligibility:{confirmedActual:true,confirmedCriteria:true,cgpaMin:"8.5",cgpaActual:"7.2",requiredScale:"10",actualScale:"10"}},text,p.after,null,opts.profile,opts.projects);
 assert.equal(result.baseline.found,1);assert.equal(result.current.found,2);assert.equal(result.current.total,3);assert.equal(result.eligibility.status,"NOT_SATISFIED");assert.ok(!mentions("JavaScript","Java"));
});
test("builder copy excludes hidden content; no unsupported grade; unresolved placeholder blocked",()=>{
 const draft=newResumeDraft();draft.contact.name="Fictional";draft.sections[0].entries[0].title="Hidden private";draft.sections[0].hidden=true;
 assert.equal(builderToText(draft),"Fictional");assert.ok(checklist("Name\n[add result]").issues.length);
});
test("volatile handoff bound to actual account and consumes once",()=>{
 const a={email:"a@example.test"},b={email:"b@example.test"};
 offerRefinement(a,{row:{recordId:"primary"}});assert.equal(peekRefinement(b),null);assert.equal(peekRefinement(a).row.recordId,"primary");assert.ok(takeRefinement(a));assert.equal(peekRefinement(a),null);
});

test("candidate notes and document propose exact classified factual additions separately from preferences",()=>{
 const notes="Certification: AWS Cloud Practitioner\nI built a fictional tracker project\nI hope to win a prize";
 const document="Research: Synthetic experiment\nNot yet certified";
 const list=proposals(text,{notes,candidateDocument:document});
 const cert=list.find(r=>r.label.includes("AWS Cloud Practitioner"));assert.ok(cert&&cert.factual);
 assert.equal(applyProposal(text,cert),null);assert.ok(applyProposal(text,cert,true).includes("Certifications\n• AWS Cloud Practitioner"));
 assert.ok(list.some(r=>r.source==="Supporting candidate document (user supplied)"&&r.after.includes("Research\n• Synthetic experiment")));
 assert.ok(!list.some(r=>r.after.includes("I hope to win")||r.after.includes("Not yet certified")));
 assert.ok(!proposals(text,{request:"Add a fake qualification",onlySelected:true}).some(r=>r.factual));
});
