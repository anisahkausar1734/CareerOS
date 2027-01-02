import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
const read = path => readFileSync(new URL("../src/" + path, import.meta.url), "utf8");
test("the CareerOS theme matches DashboardVisual and uses explicit opt-in classes", () => {
  const theme = read("styles/careerTheme.css");
  const home = read("pages/DashboardHome.css");
  assert.match(theme, /--career-canvas:\s*#f7f8fc/);
  assert.match(theme, /--career-brand:\s*#7367f0/);
  assert.match(home, /#f7f8fc/);
  assert.match(home, /#7367f0/);
  assert.match(read("index.css"), /careerTheme\.css/);
  for (const key of ["career-workspace", "career-content", "career-hero", "career-panel", "career-auth-page", "career-sidebar", "career-topbar"]) {
    assert.ok(theme.includes("." + key));
  }
});
test("active student pages opt into a common layout while shared record and opportunity views use the same panels", () => {
  for (const path of [
    "pages/ATSPage.jsx", "pages/CopilotPage.jsx",
    "pages/InterviewQuestionsPage.jsx",
    "pages/LearningResourcesPage.jsx", "pages/ResumeCenterPage.jsx",
    "pages/RoadmapPage.jsx", "pages/SkillGapPage.jsx", "pages/StudentProfilePage.jsx",
    "pages/AICareerMentor.jsx", "components/jobs/OpportunityPage.jsx",
    "components/private-records/RecordLayout.jsx", "components/IntegrationPending.jsx"
  ]) assert.match(read(path), /career-workspace|<PageShell\b/, path);
  assert.match(read("components/PageLayout.jsx"), /career-workspace/);
  assert.match(read("pages/CareerIntelligencePage.jsx"), /career-panel/);
  assert.match(read("pages/CopilotPage.jsx"), /CareerInsights/);
  assert.match(read("components/profile/StudentPlanForm.jsx"), /career-onboarding/);
  assert.match(read("components/AuthPageLayout.jsx"), /auth-form-panel/);
  assert.match(read("components/AuthPageLayout.jsx"), /AuthPageLayout/);
  assert.match(read("components/private-records/RecordLayout.jsx"), /career-panel/);
  assert.match(read("components/jobs/JobCard.jsx"), /career-panel/);
});
test("shared workspace has keyboard focus, reduced motion and sidebar/mobile layout breakpoints", () => {
  const css = read("styles/careerTheme.css");
  assert.match(css, /:focus-visible/);
  assert.match(css, /prefers-reduced-motion:reduce/);
  assert.match(css, /@media\(max-width:1023px\)/);
  assert.match(css, /\.career-workspace\s*\{\s*margin-left: 0;/);
  assert.match(css, /\.career-sidebar\s*\{\s*position: static;/);
});
