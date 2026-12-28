import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {safeCatalogEvidence,literalResumeEvidence,analyzeListing,compareEligibility,EMPTY_ELIGIBILITY,roleDirections,skillEvidenceRows} from "../src/utils/resumeAnalyzer.js";
import {resumeCenterReview} from "../src/utils/resumeCenterReview.js";
import {resumeChecklistScore,overallResumeChecklist} from "../src/utils/resumeChecklistScore.js";
import {temporaryReview} from "../src/utils/resumePreview.js";
const catalog=(coverage="COMPLETE")=>({version:"literal-skills-v1",coverage,terms:[
 {label:"Java",status:"OBSERVED"},{label:"Python",status:"NOT_DETECTED"},{label:"SQL",status:"OBSERVED"},
 {label:"Linux",status:"NOT_DETECTED"},{label:"Git",status:"OBSERVED"},{label:"Docker",status:"OBSERVED"},
 {label:"JavaScript",status:"NOT_DETECTED"},{label:"React Native",status:"OBSERVED"},{label:"React",status:"NOT_DETECTED"},
 {label:"CAD",status:"OBSERVED"},{label:"C++",status:"OBSERVED"}]});
const data={status:"READY",targetRole:"",academicStage:"4th Year",catalogEvidence:catalog()};
const contextModel={personal:true,profile:{skills:["Python","SQL","Git","Docker"]},described:{practiced:[]},selectedProject:{skills:["Java","Docker"],publicReview:{observed:[]}}};
test("literal catalog is bounded exact, only positive on partial or unknown, rejects unexpected labels and raw content",()=>{
 const raw={...catalog("PARTIAL"),terms:[...catalog().terms,{label:"Fictional Person email@example.test",status:"OBSERVED"},{label:"Java",status:"NOT_DETECTED"}],rawText:"PRIVATE"};
 const result=safeCatalogEvidence(raw);
 assert.equal(result.terms.find(t=>t.label==="Python").status,"NOT_ASSESSED");
 assert.equal(result.terms.find(t=>t.label==="Java").status,"NOT_ASSESSED");
 assert.equal(result.terms.find(t=>t.label==="Git").status,"OBSERVED");
 assert.doesNotMatch(JSON.stringify(result),/PRIVATE|Fictional Person/);
 assert.equal(literalResumeEvidence({status:"TEXT_UNAVAILABLE",catalogEvidence:catalog()}).found.length,0);
 assert.equal(safeCatalogEvidence({...catalog(),terms:Array(201).fill({label:"Java",status:"OBSERVED"})}),null);
});
test("mandatory alternatives are one group, AND explicit, uncertain/unrecognized criteria remain manual; sources separate",()=>{
 const listing=analyzeListing(data,{contextModel},{required:"Java OR Python\nSQL AND Linux\nJava OR COBOL\nJavaScript\nC++\nReact Native",preferred:"Docker",responsibilities:"Maintain SQL APIs",jd:"Python, SQL\nTwo years of Java experience"});
 const [or,and,unclear,js,cpp,native,preferred,responsibility,general,duration]=listing.rows;
 assert.equal(or.kind,"Mandatory");assert.equal(or.relation,"OR");assert.equal(or.pdf,"At least one alternative detected");
 assert.deepEqual(or.terms.map(t=>[t.label,t.pdf,t.recorded,t.project]),[["Java","OBSERVED",false,true],["Python","NOT_DETECTED",true,false]]);
 assert.equal(and.relation,"AND");assert.equal(and.pdf,"Some listed labels not detected");
 assert.equal(unclear.relation,"uncertain");assert.equal(unclear.needsManual,true);
 assert.equal(js.terms.length,1);assert.equal(js.terms[0].label,"JavaScript");assert.equal(js.pdf,"Label not detected");
 assert.deepEqual(cpp.terms.map(t=>t.label),["C++"]);assert.deepEqual(native.terms.map(t=>t.label),["React Native"]);
 assert.equal(preferred.kind,"Preferred");assert.equal(responsibility.kind,"Responsibility");assert.equal(responsibility.needsManual,true);
 assert.equal(general.kind,"Unclassified");assert.equal(general.needsManual,true);assert.equal(duration.needsManual,true);
 const conflict=analyzeListing(data,{contextModel},{required:"Python",preferred:"Python"});
 assert.equal(conflict.rows[0].kind,"Needs clarification");assert.equal(conflict.rows[0].conflicting,true);
 const missing=analyzeListing({...data,catalogEvidence:catalog("PARTIAL")},{contextModel},{required:"Python OR Linux"});
 assert.equal(missing.rows[0].pdf,"Alternatives partly not assessed");
 const unknown=analyzeListing({...data,catalogEvidence:null},{contextModel},{required:"Java"});
 assert.equal(unknown.rows[0].pdf,"Not assessed");
});
test("mandatory academic failure cannot be hidden by technical coverage; same-scale and confirmed actual only",()=>{
 const entered={...EMPTY_ELIGIBILITY,batches:"2027, 2028",actualBatch:"2028",cgpaMin:"8",cgpaActual:"7.5",requiredScale:"10",actualScale:"10",degrees:"B.Tech, B.E.",actualDegree:"B.Tech",branches:"Electrical Engineering, CSE",actualBranch:"CSE",experienceMin:"1",experienceActual:"0",confirmedCriteria:true,confirmedActual:true};
 const result=compareEligibility(entered);
 assert.equal(result.status,"NOT_SATISFIED");
 assert.deepEqual(result.rows.map(r=>r.status),["SATISFIED","NOT_SATISFIED","SATISFIED","SATISFIED","NOT_SATISFIED"]);
 assert.equal(compareEligibility({...entered,confirmedActual:false}).status,"UNKNOWN");
 const uncertain=compareEligibility({...EMPTY_ELIGIBILITY,cgpaMin:"8",cgpaActual:"3.4",actualScale:"4",confirmedCriteria:true,confirmedActual:true});
 assert.equal(uncertain.rows[0].status,"UNKNOWN");
 assert.equal(compareEligibility({...EMPTY_ELIGIBILITY,cgpaMin:"11",cgpaActual:"9",confirmedCriteria:true,confirmedActual:true}).status,"UNKNOWN");
 const mismatch=compareEligibility({...EMPTY_ELIGIBILITY,degrees:"B.Tech",actualDegree:"B.E.",confirmedCriteria:true,confirmedActual:true});
 assert.equal(mismatch.rows[0].status,"NOT_SATISFIED");
 assert.equal(compareEligibility({...EMPTY_ELIGIBILITY,cgpaMin:"8",cgpaActual:"9",confirmedCriteria:true,confirmedActual:true}).status,"SATISFIED");
});
test("skill gaps require explicit confirmation; document wording and conflict distinct; temp never sees own evidence",()=>{
 const view={contextModel,roleFound:[],roleMissing:[]};
 const listing=analyzeListing(data,view,{required:"Java OR Python\nLinux"});
 const rows=skillEvidenceRows(data,view,listing,[]);
 assert.equal(rows.find(r=>r.label==="Python").gap,"DOCUMENTATION");
 assert.equal(rows.find(r=>r.label==="Linux").gap,"UNKNOWN");
 assert.equal(rows.find(r=>r.label==="Python").pdf,"NOT_DETECTED");
 const selected=skillEvidenceRows(data,view,listing,["linux","python"]);
 assert.equal(selected.find(r=>r.label==="Linux").gap,"CONFIRMED");
 assert.equal(selected.find(r=>r.label==="Python").gap,"CONFLICT");
 const temp={contextModel:{...contextModel,personal:false},roleFound:[],roleMissing:[]};
 const tempListing=analyzeListing(data,temp,{required:"Python"});
 assert.equal(tempListing.rows[0].terms[0].recorded,false);assert.equal(tempListing.rows[0].terms[0].project,false);
 assert.equal(skillEvidenceRows(data,temp,tempListing,[])[0].gap,"UNKNOWN");
});
test("untargeted pathways use actual overlaps separately from recorded labels, no forced unsupported branch",()=>{
 const directions=roleDirections(data,{contextModel});
 assert.ok(directions.length&&directions.every(d=>d.pdf.length||d.recorded.length));
 assert.ok(directions.some(d=>d.pdf.includes("Java")));
 assert.ok(directions.every(d=>!d.pdf.includes("Python")));
 assert.deepEqual(roleDirections({...data,catalogEvidence:catalog("UNAVAILABLE")},{contextModel:{personal:false,branch:"Civil Engineering"}}),[]);
 const review=temporaryReview({review:{...data,catalogEvidence:{...catalog(),rawText:"PRIVATE"},profileMentions:["Python"],profileCoverage:100,profileNotFound:["SQL"]}},{role:"",stage:"1st Year"});
 assert.equal(review.profileCoverage,null);assert.deepEqual(review.profileMentions,[]);
 assert.ok(review.catalogEvidence.terms.some(t=>t.label==="Java"));assert.doesNotMatch(JSON.stringify(review),/PRIVATE/);
});
test("document score uses actual literal evidence, not requirement/eligibility/profile claims or partial scans",()=>{
 const fixture={...data,documentEvidence:{hasPdf:true,pageCount:1,pagesWithUsableText:1,extractedCharacters:600,nonblankLines:10,checks:["usable_text","degree","institution","education_dates","email","skills"].map(id=>({id,status:"OBSERVED",evidence:"Observed cue",action:"Review"}))},profileMentions:["Python","SQL","Git","Docker"],profileNotFound:[]};
 const view=resumeCenterReview(fixture,"Campus placement / graduate job",{personal:true,profile:contextModel.profile});
 const score=resumeChecklistScore(view),overall=overallResumeChecklist(view,score);
 assert.equal(score.assessed,4);assert.equal(score.found.length,3);assert.equal(score.missing[0].label,"Python");
 assert.equal(overall.available,true);assert.equal(overall.found,8);assert.equal(overall.assessed,9);
 const partial=resumeCenterReview({...fixture,catalogEvidence:catalog("PARTIAL"),documentEvidence:{...fixture.documentEvidence,pageCount:2,pagesWithUsableText:1}},"Campus placement / graduate job",{personal:true,profile:contextModel.profile});
 assert.equal(overallResumeChecklist(partial).available,false);
 const scan=resumeCenterReview({...fixture,status:"TEXT_UNAVAILABLE"});assert.equal(overallResumeChecklist(scan).available,false);
 const code=readFileSync(new URL("../src/pages/ResumeCenterPage.jsx",import.meta.url),"utf8");
 assert.match(code,/resumeCenterReview\(data,context,\{personal:true,profile,projects,description,selectedProject:chosenProject\}\)/);
 assert.match(code,/resumeCenterReview\(data,context,\{personal:false,phase,branch,description\}\)/);
 assert.doesNotMatch(code,/axios[^\n]*(eligibility|companyDescription|responsibilities)/);
});
