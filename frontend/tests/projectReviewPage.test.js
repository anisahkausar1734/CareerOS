import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
const source=p=>readFileSync(new URL(p,import.meta.url),"utf8");
test("review uses the existing explicit protected SPA route, not an API forwarding wildcard",()=>{
 const front=source("../src/routes/AppRoutes.jsx");
 const backend=source("../../backend/src/main/java/com/careeros/careeros_backend/config/SpaRoutes.java");
 assert.match(front,/path="\/project-intelligence\/:projectId"\s+element=\{<ProtectedRoute><ProjectIntelligencePage \/><\/ProtectedRoute>\}/);
 assert.match(backend,/"\/project-intelligence\/\{projectId\}"/);
 assert.match(backend,/return "forward:\/index\.html"/);
 assert.doesNotMatch(backend,/@GetMapping\([^\n]*"\/\*\*"/);
});
test("review branch loads only owned selected record first and renders no editor or duplicate portfolio",()=>{
 const page=source("../src/pages/ProjectIntelligence/ProjectIntelligencePage.jsx");
 assert.match(page,/if\(!validProjectId\(projectId\)\)/);
 assert.match(page,/axios\.get\(endpoint\+"\/"\+encodeURIComponent\(projectId\)/);
 assert.match(page,/if\(data\?\.id!==projectId\)/);
 assert.match(page,/if\(reviewMode\)return <RecordLayout title="Project Review"/);
 const branch=page.split('if(reviewMode)return <RecordLayout title="Project Review"')[1].split('return <RecordLayout title="Project Intelligence"')[0];
 assert.match(branch,/Back to Project Intelligence/);assert.match(branch,/<Review project=\{project\}/);assert.doesNotMatch(branch,/<form|Your private portfolio/);
 assert.match(page,/if\(focusReview&&path\)\{navigate\(path\);return;\}/);
});
