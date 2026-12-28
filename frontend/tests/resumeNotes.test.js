import {test} from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {newResumeDraft,newBuilderSection,emptyBuilderEntry,builderDraftError} from "../src/utils/resumeBuilder.js";
import {organizeResumeNotes,applyResumeNotes,noteProposalError,RESUME_NOTE_LIMIT} from "../src/utils/resumeNotes.js";

const parsed=s=>{const r=organizeResumeNotes(s);assert.equal(r.error,"");return r.items;};
test("labeled and explicit natural notes produce only source-backed editable category suggestions",()=>{
 const notes=parsed("Projects: Campus Tracker\n- Timetable app\n\nSkills: Java, SQL\n\nI participated in a university hackathon.\nI interned at a local company.\nI completed a Python course.\nI earned an AWS certification.\nI won a prize at a competition.");
 assert.deepEqual(notes.map(n=>n.destination),["PROJECTS","PROJECTS","SKILLS","HACKATHONS","INTERNSHIPS","COURSEWORK","CERTIFICATIONS","ACHIEVEMENTS"]);
 assert.equal(notes[0].title,"Campus Tracker");assert.equal(notes[1].source,"- Timetable app");assert.equal(notes[2].detail,"Java, SQL");
 assert.equal(notes[4].title,"");assert.equal(notes[4].detail,"I interned at a local company.");
 assert.equal(notes[5].detail,"I completed a Python course.");
 const mixed=parsed("Projects: Campus Tracker\nI interned at a local company.\nI participated in a university hackathon.");
 assert.deepEqual(mixed.map(n=>n.destination),["PROJECTS","INTERNSHIPS","HACKATHONS"]);assert.equal(notes[6].detail,"I earned an AWS certification.");
 assert.ok(notes.every(n=>n.source&&!n.selected));
});
test("aspirations, negation, unclear third-party stories and unknown labels remain unassigned",()=>{
 const notes=parsed("I want to intern at a company.\nI didn't earn a certification.\nMy friend participated in a hackathon.\nI interned at Example and completed a certification.\nCertifications: I plan to earn a certificate.\n\nMystery item: unusual idea\nSomething else");
 assert.ok(notes.every(n=>n.destination===""));
 assert.equal(notes[0].detail,"I want to intern at a company.");
 assert.match(noteProposalError(notes[0]),/Choose a section/);
 assert.ok(noteProposalError({...notes[0],destination:"SKILLS",detail:"I am learning Python"}));
});
test("selected additions append safely without overwriting or persisting raw source",()=>{
 const draft=newResumeDraft();draft.sections[2].entries[0]={...emptyBuilderEntry(),title:"Already recorded",bullets:["Existing actual work"]};
 const before=structuredClone(draft),notes=parsed("Project: Already recorded\nProject: New project\n\nSkills: Java, SQL, java\n\nI interned at Example.\n\nUnselected confidential marker");
 const ids=notes.slice(0,3).map(n=>n.id);
 const r=applyResumeNotes(draft,notes,ids);
 assert.deepEqual(draft,before);assert.equal(r.added,2);assert.equal(r.skipped,1);assert.equal(r.blocked,0);
 assert.equal(builderDraftError(r.draft),"");
 const project=r.draft.sections.find(s=>s.kind==="PROJECTS");
 assert.equal(project.entries.length,2);assert.deepEqual(project.entries[0].bullets,["Existing actual work"]);
 assert.equal(project.entries[1].title,"New project");
 assert.deepEqual(r.draft.sections.find(s=>s.kind==="SKILLS").entries[0].bullets,["Java","SQL"]);
 assert.doesNotMatch(JSON.stringify(r.draft),/Unselected confidential marker|I interned|source|basis|Project: New project/);
 const again=applyResumeNotes(r.draft,notes,ids);assert.equal(again.added,0);assert.equal(again.skipped,3);assert.deepEqual(again.draft,r.draft);
});
test("unknown text can be assigned and edited manually; separate internships, hackathons, certificates from actual statements",()=>{
 const draft=newResumeDraft(),notes=parsed("I interned at Example Lab.\nI participated in a city hackathon.\nI earned a certificate in SQL.\nAn unclear note");
 notes[3]={...notes[3],destination:"CUSTOM",title:"Volunteer event",detail:"My edited factual detail"};
 const r=applyResumeNotes(draft,notes,notes.map(n=>n.id));assert.equal(r.added,4);
 assert.deepEqual(r.draft.sections.slice(3).map(s=>s.title),["Internships","Hackathons","Certifications","Additional information"]);
 assert.deepEqual(r.draft.sections[3].entries[0].bullets,["I interned at Example Lab."]);
 assert.deepEqual(r.draft.sections[6].entries[0].bullets,["My edited factual detail"]);
 assert.doesNotMatch(JSON.stringify(r.draft),/An unclear note/);
});
test("bounded notes reject rather than truncate; hidden, capacity and invalid proposals do not silently mutate",()=>{
 assert.match(organizeResumeNotes("x".repeat(RESUME_NOTE_LIMIT+1)).error,/4,000/);
 assert.match(organizeResumeNotes("x".repeat(501)).error,/500/);
 assert.match(organizeResumeNotes("Project: A\u202eB").error,/control/);
 assert.match(organizeResumeNotes(Array.from({length:33},(_,i)=>"Note "+i).join("\n")).error,/32/);
 const draft=newResumeDraft(),notes=parsed("Projects: Existing hidden\nProjects: New public");
 draft.sections[2]={...draft.sections[2],hidden:true,entries:[{...emptyBuilderEntry(),title:"Existing hidden"}]};
 const result=applyResumeNotes(draft,notes,notes.map(n=>n.id));
 assert.equal(result.skipped,1);assert.equal(result.added,1);assert.equal(result.draft.sections[2].hidden,true);
 assert.equal(result.draft.sections[2].entries.length,1);
 assert.equal(result.draft.sections.at(-1).hidden,false);
 const capped={...draft,sections:Array.from({length:12},()=>newBuilderSection("EDUCATION"))};
 const blocked=applyResumeNotes(capped,notes,[notes[1].id]);assert.equal(blocked.blocked,1);assert.equal(blocked.added,0);assert.deepEqual(blocked.draft,capped);
 const invalid=applyResumeNotes(draft,[{...notes[0],destination:""}],[notes[0].id]);assert.equal(invalid.blocked,1);assert.deepEqual(invalid.draft,draft);
});
test("reference first, contact before notes, on-demand preview and raw notes outside backend/print",()=>{
 const page=readFileSync(new URL("../src/pages/ResumeBuilder.jsx",import.meta.url),"utf8");
 assert.ok(page.indexOf('Use a reference for style (optional)')<page.indexOf('Contact and summary'));
 assert.ok(page.indexOf('Contact and summary')<page.indexOf('<ResumeNotes key='));
 assert.ok(page.indexOf('<ResumeNotes key=')<page.indexOf('Build your sections'));
 assert.match(page,/applyResumeNotes\(draft,items,selectedIds\)/);
 assert.match(page,/axios\.put\(endpoint,\{draftId:saved.draftId,revision:saved.revision,draft\}/);
 const component=readFileSync(new URL("../src/pages/ResumeNotes.jsx",import.meta.url),"utf8");
 assert.match(component,/source\}/);assert.match(component,/Include this note/);
 assert.doesNotMatch(component,/axios|fetch\(|sessionStorage|localStorage|window.print/);
});
