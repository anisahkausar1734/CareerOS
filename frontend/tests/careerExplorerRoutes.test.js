import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {CAREER_CATALOG} from "../src/utils/careerExplorerCatalog.js";
import {careerScenarios,careerTargetRole} from "../src/utils/careerExplorer.js";
import {searchFeatures,isFeaturePath} from "../src/utils/featureSearch.js";
import {PLAN_PATHS} from "../src/utils/copilotPlanUi.js";
import {explorationDirections} from "../src/utils/careerExploration.js";
const read=p=>readFileSync(new URL("../"+p,import.meta.url),"utf8");
test("Explorer is a protected sidebar and search destination, legacy Roadmap remains",()=>{
 assert.equal(searchFeatures("career explorer")[0].path,"/career-explorer");
 assert.equal(isFeaturePath("/career-explorer"),true);
 assert.match(read("src/routes/AppRoutes.jsx"),/path="\/career-explorer" element=\{<ProtectedRoute><CareerExplorerPage\/>/);
 assert.match(read("src/components/Sidebar.jsx"),/to="\/career-explorer"/);
 assert.match(read("src/pages/RoadmapPage.jsx"),/<RoadmapExplorer supportedRoles=/);
 assert.ok(PLAN_PATHS.includes("/career-explorer"));assert.ok(PLAN_PATHS.includes("/roadmap?view=explore"));
});
test("Every supported Explorer role maps to the reviewed existing role exactly, independently of all other paths",()=>{
 const canonical=new Set(explorationDirections().map(r=>r.title));
 assert.deepEqual(new Set(CAREER_CATALOG.map(r=>r.supportedRole).filter(Boolean)),canonical);
 for(const role of CAREER_CATALOG)assert.equal(careerTargetRole(role.id),role.supportedRole||role.title);
 assert.equal(careerTargetRole("not-a-catalog-role"),null);
});
test("Saved Explorer frontend catalog and backend allowlisted identifiers cannot drift unnoticed",()=>{
 const code=read("../backend/src/main/java/com/careeros/careeros_backend/service/CareerExplorerData.java");
 const strings=section=>Array.from(section.matchAll(/"([a-z0-9-]+)"/g),m=>m[1]);
 const roles=code.match(/ROLES=Set\.of\(([^;]+)\);/)[1],prefs=code.match(/PREFERENCES=Set\.of\(([^;]+)\);/)[1];
 assert.deepEqual(new Set(strings(roles)),new Set(CAREER_CATALOG.map(c=>c.id)));
 assert.deepEqual(new Set(strings(prefs)),new Set(careerScenarios.map(c=>c.id)));
});
