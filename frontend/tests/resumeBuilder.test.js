import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {newResumeDraft,newBuilderSection,emptyBuilderEntry,builderDraftError,builderEnvelope,visibleBuilderSections,moveBuilderItem,mergeBuilderProfile,builderProjectChoices,addBuilderProjects,builderGuidance,builderHasContent,builderReferenceError,builderReferenceMagicError,builderListingComparison,builderReviewWarnings,BUILDER_TEMPLATES,BUILDER_PURPOSES,BUILDER_KINDS} from "../src/utils/resumeBuilder.js";
const id="a1234567-1234-4321-8123-123456789abc";
test("structured draft shape, bounds and exact revision envelope",()=>{
 const d=newResumeDraft();assert.equal(builderDraftError(d),"");assert.equal(Object.keys(BUILDER_TEMPLATES).length,3);assert.equal(Object.keys(BUILDER_PURPOSES).length,7);assert.equal(Object.keys(BUILDER_KINDS).length,12);
 assert.equal(builderEnvelope({draftId:null,revision:0,draft:null,updatedAt:null}).draft,null);
 assert.equal(builderEnvelope({draftId:id,revision:1,draft:d}).revision,1);assert.equal(builderEnvelope({draftId:id,revision:0,draft:d}),null);
 assert.ok(builderDraftError({...d,contact:{...d.contact,phone:"0000000000"}}));assert.ok(builderDraftError({...d,targetRole:"---"}));
 assert.ok(builderDraftError({...d,contact:{...d.contact,email:"not-email"}}));assert.ok(builderDraftError({...d,contact:{...d.contact,links:[{label:"bad",url:"http://example.com"}]}}));
 assert.ok(builderDraftError({...d,summary:"x".repeat(1201)}));assert.ok(builderDraftError({...d,sections:Array.from({length:13},()=>newBuilderSection("CUSTOM"))}));
 assert.ok(builderDraftError({...d,sections:[d.sections[0],d.sections[0]]}));assert.ok(builderDraftError({...d,sections:[{...d.sections[0],entries:[{...emptyBuilderEntry(),bullets:Array(9).fill("x")}]}]}));
 assert.equal(builderHasContent(d),false);
});
test("only explicitly selected real profile fields fill empty draft; phone opt-in and no IDs/sensitive extras",()=>{
 const d=newResumeDraft(),p={fullName:"Synthetic Student",email:"student@example.test",phoneNumber:"9876543210",collegeName:"Synthetic College",degree:"B.Tech",branch:"CSE",graduationYear:2028,dreamRole:"Backend Engineer",skills:["Java","Python","SQL","Git"],studentId:"PRIVATE ID",currentYear:"3rd Year"};
 const selected=mergeBuilderProfile(d,p,["contact","education","skills","goal"]);
 assert.equal(selected.contact.name,p.fullName);assert.equal(selected.contact.email,p.email);assert.equal(selected.contact.phone,"");assert.equal(selected.targetRole,p.dreamRole);
 assert.equal(selected.sections.find(s=>s.kind==="EDUCATION").entries[0].subtitle,p.collegeName);assert.deepEqual(selected.sections.find(s=>s.kind==="SKILLS").entries[0].bullets,p.skills);
 assert.doesNotMatch(JSON.stringify(selected),/PRIVATE ID/);
 const phone=mergeBuilderProfile(d,p,["phone"]);assert.equal(phone.contact.phone,p.phoneNumber);assert.equal(phone.contact.name,"");assert.equal(phone.targetRole,"");
 const edited={...selected,contact:{...selected.contact,name:"Edited name"}};assert.equal(mergeBuilderProfile(edited,p).contact.name,"Edited name");
 assert.equal(builderDraftError(selected),"");assert.equal(builderHasContent(selected),true);
});
test("selected owned projects only, real text, no raw external or grade, no overwrite",()=>{
 const choices=builderProjectChoices([{id:"project-1",projectName:"Fictional Project",status:"COMPLETED",techStack:["Java","SQL"],individualContribution:"Implemented feature.\r\nRan a test.",achievements:"Observed actual result.",githubUrl:"https://github.com/example/secret",repositoryQualityScore:100},{id:"project-2",projectName:"Archived",status:"ARCHIVED"}]);
 assert.equal(choices.length,1);assert.deepEqual(choices[0].bullets,["Implemented feature.\nRan a test.","Observed actual result."]);assert.doesNotMatch(JSON.stringify(choices),/https|secret|100/);
 const d=newResumeDraft();assert.equal(addBuilderProjects(d,choices,[]),d);const next=addBuilderProjects(d,choices,["project-1"]);assert.equal(next.sections.find(s=>s.kind==="PROJECTS").entries[0].title,"Fictional Project");
 assert.equal(addBuilderProjects(next,choices,["project-1"]),next);assert.equal(builderDraftError(next),"");
});
test("hidden and empty sections do not enter printable document; order follows actual draft",()=>{
 const d=newResumeDraft(),edu={...d.sections[0],entries:[{...emptyBuilderEntry(),title:"Actual degree"}]},skills={...d.sections[1],entries:[{...emptyBuilderEntry(),title:"Actual skills",bullets:["Java"]}]};
 const draft={...d,sections:[edu,{...skills,hidden:true},d.sections[2]]};assert.deepEqual(visibleBuilderSections(draft).map(s=>s.kind),["EDUCATION"]);
 const moved=moveBuilderItem([edu,skills],0,1);assert.deepEqual(moved.map(s=>s.kind),["SKILLS","EDUCATION"]);assert.deepEqual(visibleBuilderSections({...d,sections:moved}).map(s=>s.kind),["SKILLS","EDUCATION"]);
 assert.match(builderGuidance("RESEARCH_INTERNSHIP","1st Year"),/Coursework/);assert.match(builderGuidance("CAMPUS_PLACEMENT","4th Year"),/Prioritize/);
 const listing=builderListingComparison("Use Java and SQL",draft,["Java","SQL","C"]);assert.deepEqual(listing,[{term:"Java",recorded:true},{term:"SQL",recorded:false}]);assert.ok(builderReviewWarnings(draft).length>0);
});
test("local reference validates allowed MIME and genuine signatures, no SVG/HTML or oversized file",async()=>{
 const pdf=new File(["%PDF-1.4"],"sample.pdf",{type:"application/pdf"}),fake=new File(["<html>"],"sample.pdf",{type:"application/pdf"});
 assert.equal(builderReferenceError(pdf),"");assert.equal(await builderReferenceMagicError(pdf),"");assert.ok(await builderReferenceMagicError(fake));
 assert.ok(builderReferenceError(new File(["x"],"x.svg",{type:"image/svg+xml"})));assert.ok(builderReferenceError(new File(["x"],"x.webp",{type:"image/webp"})));
 assert.ok(builderReferenceError({type:"application/pdf",size:6*1024*1024}));
});
test("builder uses only owner draft API, print-only portal and explicit confirmation, no automatic PDF upload",()=>{
 const src=readFileSync(new URL("../src/pages/ResumeBuilder.jsx",import.meta.url),"utf8"),css=readFileSync(new URL("../src/styles/resumeBuilder.css",import.meta.url),"utf8");
 assert.match(src,/createPortal\(<div className="resume-builder-print"/);assert.match(src,/window.print\(\)/);assert.match(src,/confirmedDraft===JSON.stringify\(draft\)/);assert.match(src,/contact.name.trim\(\)&&<h1>/);assert.match(src,/onAnalyze\?\.\(undefined,\{purpose:draft.purpose,targetRole:draft.targetRole\}\)/);
 assert.match(src,/draftId:saved.draftId,revision:saved.revision,draft/);assert.match(src,/params:\{draftId:saved.draftId,revision:saved.revision\}/);assert.match(src,/getAccount\(\)===account/);
 assert.match(src,/builderReferenceMagicError/);assert.match(src,/URL.revokeObjectURL/);assert.match(src,/sandbox=""/);assert.doesNotMatch(src,/localStorage|sessionStorage|\/api\/resumes\/upload|fetch\(|window.open/);
 assert.match(css,/body:has\(>\.resume-builder-print\)>:not\(\.resume-builder-print\)\{display:none!important/);assert.match(css,/@page resume-builder-page/);
});
