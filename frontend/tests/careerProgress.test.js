import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {progressEndpoints,progressEvidence,progressPresentation} from "../src/utils/careerProgress.js";
const state=values=>Object.fromEntries(Object.entries(values).map(([k,v])=>[k,progressEvidence(k,v)]));
test("actual zero and partial progress are distinct from unavailable",()=>{
 const s=state({profile:{fullName:"Fictional Person",exploring:false,dreamRole:"Backend Developer",currentYear:"3rd Year"},skill:{analysisStatus:"READY",matchedSkills:["Java"]},roadmap:{status:"READY",milestones:[{completed:true},{completed:false},{completed:false}]},resume:{status:"READY",checklist:[{found:true},{found:false}]},projects:[{status:"COMPLETED"},{status:"IN_PROGRESS"}],applications:[{status:"SAVED"},{status:"APPLIED"},{status:"INTERVIEW"}]});
 const p=progressPresentation(s);
 assert.deepEqual([p.checked,p.total,p.execution],[1,3,33]);assert.deepEqual([p.detected,p.checkTotal],[1,2]);assert.deepEqual([p.projectDone,p.recorded,p.applied,p.tracked],[1,2,1,3]);assert.equal(p.matched,1);
 assert.equal(p.milestones.find(x=>x.key==="roadmap").done,false);
 const z=progressPresentation(state({roadmap:{status:"READY",milestones:[{completed:false}]},projects:[],applications:[],resume:{status:"RESUME_REQUIRED"}}));
 assert.deepEqual([z.checked,z.total,z.execution,z.recorded,z.tracked],[0,1,0,0,0]);assert.equal(z.detected,null);
 assert.equal(progressPresentation({}).execution,null);
});
test("unsupported/no roadmap milestones, invalid evidence, partial failure and profile missing are honest",()=>{
 const s=state({profile:{fullName:"Fictional",exploring:true},skill:{analysisStatus:"UNSUPPORTED_ROLE"},roadmap:{status:"READY",milestones:[]},projects:"malformed",applications:[]});
 const p=progressPresentation(s);assert.equal(p.role,"Finding my direction");assert.equal(p.total,0);assert.equal(p.execution,null);assert.equal(p.recorded,null);assert.equal(p.tracked,0);assert.deepEqual(p.unavailable,["projects"]);assert.equal(p.milestones.find(x=>x.key==="skill").done,false);
 const missing=progressPresentation({profile:{available:false,missing:true}});assert.equal(missing.role,"Not set");assert.equal(missing.milestones[0].path,"/profile-setup");assert.deepEqual(missing.unavailable,[]);
 const failed=progressPresentation({profile:{available:false},roadmap:progressEvidence("roadmap",{status:"READY",milestones:[{completed:true}]})});assert.equal(failed.execution,100);assert.deepEqual(failed.unavailable,["profile"]);
});
test("read only known account-scoped endpoints with encoded identity and real internal links",()=>{
 const paths=progressEndpoints("fake+person@example.test");
 assert.equal(paths.profile,"/api/student-profile/fake%2Bperson%40example.test");assert.equal(Object.keys(paths).length,6);assert.equal(paths.roadmap,"/api/roadmap/me");assert.equal(paths.skill,"/api/career/skill-gap/me");
 assert.deepEqual(progressPresentation({}).milestones.map(m=>m.path),["/profile/edit","/skill-gap","/roadmap","/resume-center","/projects","/application-tracker"]);
 const source=readFileSync(new URL("../src/pages/CareerProgressPage.jsx",import.meta.url),"utf8");
 assert.doesNotMatch(source,/api\/progress|axios\.(post|put|delete|patch)|careerReadiness|atsScore/);
 const routes=readFileSync(new URL("../src/routes/AppRoutes.jsx",import.meta.url),"utf8");
 assert.match(routes,/path="\/progress"\s+element=\{\s*<ProtectedRoute>\s*<CareerProgressPage/);
});
