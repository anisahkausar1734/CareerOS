import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
const src=p=>readFileSync(new URL("../src/"+p,import.meta.url),"utf8");
test("shorter onboarding, local guidance and auth copy preserves required disclosures",()=>{
 const profile=src("components/profile/StudentPlanForm.jsx"),auth=src("pages/AccountSecurityPages.jsx"),copilot=src("pages/CopilotPage.jsx");
 assert.match(profile,/Only your display name is required/);
 assert.match(profile,/Nothing is uploaded or added automatically/);
 assert.match(auth,/approved Brevo testing receives the recipient email, purpose and one-time code/);
 assert.match(auth,/Never share a code or use a real student’s email/);
 assert.match(auth,/Changing the password signs out existing sessions/);
 assert.match(copilot,/not generative AI\. Repeat the topic for follow-ups/);
 assert.match(copilot,/Choose a suggested question or type your own/);
});
test("shorter default role, roadmap, repository and Resume copy retains review boundaries and actual persistence",()=>{
 const gap=src("pages/SkillGapPage.jsx"),road=src("pages/RoadmapPage.jsx"),project=src("pages/ProjectIntelligence/ProjectIntelligencePage.jsx"),resume=src("pages/ResumeOverview.jsx");
 assert.doesNotMatch(gap,/<p className="text-sm skill-development-muted">Practise at your own pace\.<\/p>/);
 assert.match(gap,/Not a proficiency assessment/);
 assert.match(gap,/no repository access, live job-market feed, external AI or hiring prediction/);
 assert.match(road,/Whole milestone checks stay saved and visible/);
 assert.match(road,/Partial ticks, quiz answers and carry-forward history are session-only/);
 assert.match(road,/No completion dates or time spent are tracked/);
 for(const detail of ["8 MiB compressed","32 MiB expanded","300 eligible files","hash-verified root README","commands never run","links are never followed","No raw contents retained","12 requests/hour"])assert.ok(project.includes(detail),detail);
 assert.match(resume,/Files are never sent automatically/);
});
