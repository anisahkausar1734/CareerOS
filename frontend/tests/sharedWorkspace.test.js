import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {SEARCH_FEATURES,searchFeatures,isFeaturePath} from "../src/utils/featureSearch.js";
import {rememberWorkspaceScroll,workspaceScrollAction,resetWorkspaceScroll,safeScroll} from "../src/utils/workspaceScroll.js";
const read=p=>readFileSync(new URL("../src/"+p,import.meta.url),"utf8");
test("search only actual reviewed student feature paths and aliases, no arbitrary URL or unreleased feature",()=>{
 assert.equal(searchFeatures("ATS analysis")[0].path,"/resume-center?tab=ats");assert.equal(searchFeatures("resume draft")[0].path,"/resume-refinement");
 assert.equal(searchFeatures("progress tracker")[0].path,"/progress");assert.equal(searchFeatures("study courses")[0].path,"/resources");
 assert.deepEqual(searchFeatures(" "),[]);assert.deepEqual(searchFeatures("https://bad.test"),[]);assert.deepEqual(searchFeatures("mock interview"),[]);assert.equal(isFeaturePath("/admin"),false);assert.equal(isFeaturePath("/interview"),false);assert.equal(isFeaturePath("//outside.test"),false);
 assert.equal(isFeaturePath("/resume-center?tab=ats"),true);assert.equal(isFeaturePath("/resume-center?tab=bad"),false);
 assert.deepEqual(searchFeatures("ATS").map(x=>x.path),["/resume-center?tab=ats"]);
 assert.equal(SEARCH_FEATURES.filter(x=>x.path.includes("/resume-center")||x.path==="/ats").length,1);
 assert.doesNotMatch(read("components/Sidebar.jsx"),/to="\/ats"/);
 const routes=read("routes/AppRoutes.jsx");assert.match(routes,/path="\/ats"[\s\S]*?<ProtectedRoute>\s*<Navigate to=\{RESUME_ATS_PATH\} replace/);for(const {path} of SEARCH_FEATURES)assert.ok(routes.includes('path="'+path+'"'),path);
 assert.equal(new Set(SEARCH_FEATURES.map(x=>x.path)).size,SEARCH_FEATURES.length);
});
test("new route starts at top, query-only feature focus preserved, hashes explicit and back restores previous entry",()=>{
 resetWorkspaceScroll();
 assert.deepEqual(workspaceScrollAction({key:"a",pathname:"/skills",navigation:"PUSH"}),{kind:"position",y:0});
 rememberWorkspaceScroll("a",480);
 assert.deepEqual(workspaceScrollAction({key:"b",pathname:"/resources",navigation:"PUSH"}),{kind:"position",y:0});
 assert.deepEqual(workspaceScrollAction({key:"c",pathname:"/resources",navigation:"PUSH"}),{kind:"keep"});
 assert.deepEqual(workspaceScrollAction({key:"d",pathname:"/resources",hash:"#section",navigation:"PUSH"}),{kind:"anchor",hash:"#section"});
 assert.deepEqual(workspaceScrollAction({key:"a",pathname:"/skills",navigation:"POP"}),{kind:"position",y:480});
 resetWorkspaceScroll();assert.deepEqual(workspaceScrollAction({key:"a",pathname:"/skills",navigation:"POP"}),{kind:"position",y:0});assert.equal(safeScroll(-10),0);assert.equal(safeScroll(Infinity),0);
});
test("main scroll records bounded opaque entry keys",()=>{
 resetWorkspaceScroll();for(let i=0;i<45;i++)rememberWorkspaceScroll("entry"+i,i*2);
 assert.deepEqual(workspaceScrollAction({key:"entry0",pathname:"/dashboard",navigation:"POP"}),{kind:"position",y:0});
 assert.deepEqual(workspaceScrollAction({key:"entry44",pathname:"/roadmap",navigation:"POP"}),{kind:"position",y:88});
});
test("one shared signed-in header/sidebar on active pages, onboarding standalone, no duplicate legacy nav",()=>{
 const protectedRoute=read("components/ProtectedRoute.jsx");
 assert.match(protectedRoute,/account \? \(standalone \? children : <StudentWorkspace>/);
 const workspace=read("components/StudentWorkspace.jsx");
 assert.equal((workspace.match(/<Sidebar\b/g)||[]).length,1);
 assert.equal((workspace.match(/<HomeTopbar\b/g)||[]).length,1);
 assert.match(read("routes/AppRoutes.jsx"),/<ProtectedRoute standalone>\s*<ProfileSetupPage/);
 for(const path of ["pages/DashboardPage.jsx","pages/StudentProfilePage.jsx","pages/SkillGapPage.jsx","pages/LearningResourcesPage.jsx","pages/ATSPage.jsx","pages/RoadmapPage.jsx","pages/ResumeCenterPage.jsx","pages/ResumeRefinementPage.jsx","pages/CareerProgressPage.jsx","pages/CareerIntelligencePage.jsx","pages/CopilotPage.jsx","pages/AICareerMentor.jsx","pages/InterviewQuestionsPage.jsx","pages/AccountSecurityPages.jsx","components/private-records/RecordLayout.jsx","components/jobs/OpportunityPage.jsx","components/IntegrationPending.jsx"]){
   assert.doesNotMatch(read(path),/<(?:Sidebar|Topbar|HomeTopbar)\s*\/>/,path);
 }
 assert.match(workspace,/key=\{location.key\}/);assert.match(workspace,/content\.scrollTo/);assert.match(workspace,/scrollRestoration="manual"/);assert.doesNotMatch(workspace,/localStorage|sessionStorage/);
 const header=read("components/dashboard/HomeTopbar.jsx");assert.match(header,/searchFeatures\(query\)/);assert.match(header,/isFeaturePath\(path\)/);assert.match(header,/await logout\(\)/);assert.doesNotMatch(header,/axios|fetch\(/);
});

test("workspace owns independent scroll, accessible controls and no cross-session URL store",()=>{
 const workspace=read("components/StudentWorkspace.jsx"),css=read("styles/studentWorkspace.css"),header=read("components/dashboard/HomeTopbar.jsx");
 assert.match(css,/student-workspace\{position:fixed/);assert.match(css,/career-sidebar\{[^}]*overflow-y:auto/);assert.match(css,/student-workspace-content\{[^}]*overflow:auto/);assert.match(workspace,/canGoWorkspaceBack/);assert.match(workspace,/navigation=useNavigationType/);assert.match(header,/aria-controls="workspace-sidebar"/);assert.match(header,/aria-label="Back"/);assert.match(workspace,/aria-modal=/);assert.match(workspace,/inert=\{drawerOpen/);
});
