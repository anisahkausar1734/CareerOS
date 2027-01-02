import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import axios from "axios";
import {yearAwarePlan} from "../src/utils/yearAwarePlan.js";
import {dashboardJourney} from "../src/utils/dashboardPresentation.js";
import {configureClient,setAccount,getAccount} from "../src/services/session.js";
const source=path=>readFileSync(new URL("../src/"+path,import.meta.url),"utf8");
const sample={dreamRole:"Backend Engineer",skills:["Java"],weeklyHours:2,hasResume:false};
const data={roadmap:{status:"READY",completedCount:0,milestones:[{}]},projects:[],applications:[]};
test("all year and role states get actual usable hosted actions, never blocked search or upload",()=>{
 for(const currentYear of ["1st Year","2nd Year","3rd Year","4th Year","Unknown"])
 for(const exploring of [true,false]){
  const p={...sample,currentYear,exploring,dreamRole:exploring?null:sample.dreamRole};
  const plan=yearAwarePlan(p,data,{hosted:true});
  assert.equal(plan.actions.length,3);
  assert.ok(plan.actions.every(a=>!["/resume-center","/jobs","/internships"].includes(a.path)));
  const journey=dashboardJourney(p,plan,data,{hosted:true});
  assert.equal(journey.find(x=>x.suggested).path,plan.actions[0].path);
  assert.equal(journey[4].path,"/application-tracker");
 }
 assert.equal(yearAwarePlan({...sample,currentYear:"4th Year"},data,{hosted:true}).actions[0].id,"gap");
 assert.equal(yearAwarePlan({...sample,currentYear:"4th Year"},data,{priority:"resume"}).actions[0].path,"/resume-center");
 assert.equal(yearAwarePlan({...sample,currentYear:"4th Year"},{...data,resume:{status:"RESUME_REQUIRED"}},{priority:"resume"}).actions[0].path,"/resume-center?view=builder");
 assert.equal(yearAwarePlan({...sample,currentYear:"4th Year"},data,{priority:"opportunity"}).actions[0].path,"/jobs");
});
test("hosted controls explain pilot restriction before selecting/pasting private data and offer local alternatives",()=>{
 assert.match(source("pages/ResumeCenterPage.jsx"),/IS_HOSTED_BUILD\?<p role="note"/);
 assert.match(source("pages/ResumeCenterPage.jsx"),/if\(hostedFeatureUnavailable\("resume-private"\)\|\|!file/);
 assert.match(source("pages/AccountSecurityPages.jsx"),/Export and account erasure are disabled/);
 assert.match(source("pages/ProjectIntelligence/ProjectIntelligencePage.jsx"),/Public repository review is disabled/);
 assert.match(source("components/jobs/OpportunityPage.jsx"),/Live search is currently unavailable\./);
 assert.match(source("components/jobs/OpportunityPage.jsx"),/to="\/application-tracker"/);
 assert.match(source("pages/LoginPage.jsx"),/Closed pilot\. Use your approved synthetic account/);
});
test("profile recovery and single source of document/progress evidence",()=>{
 const profile=source("pages/StudentProfilePage.jsx");
 assert.match(profile,/error.response\?\.status===404\?"missing":"error"/);
 assert.match(profile,/to="\/profile-setup"/);
 assert.match(profile,/navigate\("\/progress"\)/);
 assert.doesNotMatch(profile,/profile\.(skillGapCompleted|roadmapCompleted|resumeAnalysisCompleted|interviewCompleted|applicationsStarted)/);
 assert.doesNotMatch(profile,/<ResumeCard/);
 assert.match(source("components/profile/StudentPlanForm.jsx"),/if\(edit\)nav\("\/profile-setup"/);
 assert.match(source("routes/AppRoutes.jsx"),/<Navigate to=\{INTERNSHIP_ANALYZE_PATH\} replace/);
});
test("late 401 from previous session cannot clear a new account; current 401 still signs out",async()=>{
 const old=globalThis.window;
 globalThis.window={location:{origin:"http://localhost:8080"}};
 try{
  let rejectOld;const oldAccount={email:"old@example.test"},newAccount={email:"new@example.test"};
  const client=configureClient(axios.create({adapter:config=>new Promise((_,reject)=>{rejectOld=()=>reject(new axios.AxiosError("Unauthorized","ERR_BAD_REQUEST",config,null,{status:401,data:{}}))})}));
  setAccount(oldAccount);
  const first=client.get("/api/portfolio/me").catch(e=>e);
  while(!rejectOld)await new Promise(r=>setTimeout(r,0));
  setAccount(newAccount);rejectOld();await first;
  assert.equal(getAccount(),newAccount);
  rejectOld=null;
  const second=client.get("/api/portfolio/me").catch(e=>e);
  while(!rejectOld)await new Promise(r=>setTimeout(r,0));
  rejectOld();await second;assert.equal(getAccount(),null);
 }finally{globalThis.window=old;setAccount(null)}
});
test("failed collections, stale search query and obsolete project response are handled explicitly",()=>{
 for(const page of ["ProjectIntelligence/ProjectIntelligencePage","ApplicationTrackerPage"]){
  const text=source("pages/"+page+".jsx");
  assert.match(text,/setLoadFailed\(true\)/);
  assert.match(text,/Records unavailable\. Refresh to retry/);
  assert.match(text,/refreshed\?/);
 }
 assert.match(source("components/jobs/OpportunityPage.jsx"),/searchRole:payload.role,searchLocation:payload.city/);
 assert.match(source("components/jobs/OpportunityPage.jsx"),/result.searchRole.*result.searchLocation/);
 assert.match(source("pages/ProjectIntelligence/ProjectIntelligencePage.jsx"),/getAccount\(\)===account/);
 assert.match(source("pages/ProjectIntelligence/ProjectIntelligencePage.jsx"),/report\?\.projectId===project.id/);
 assert.match(source("pages/InterviewQuestionsPage.jsx"),/profile\?\.dreamRole&&!profile\.exploring/);
 assert.match(source("utils/interviewPreparation.js"),/if\(!set\)return unsupported/);
});
