# CareerOS — Public Project Intelligence

Incremental patch on top of the verified PortfolioTracker patch. The sidebar Project Portfolio opens the restored analyzer; use **My private portfolio** to access the separate project records. Old /project-intelligence and /project-intelligence/:projectId routes point to the analyzer; selecting Analyze public repo from an owned project pre-fills the saved link but does not fetch anything until Analyze Project is clicked. /projects remains the private portfolio. Application Tracker and previous features are unchanged.

## Windows
Stop backend and frontend with Ctrl+C in the existing PowerShell windows (keep the windows open so staging environment stays available). At repo root after downloading:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-ProjectIntelligence-incremental.patch"
git apply --check $patch
# Only when the check passes:
git apply $patch
```
Backend:
```powershell
.\mvnw.cmd '-Dtest=AccountIsolationTests,LocalSkillGapServiceTests,LearningResourceServiceTest,LocalOpportunityServiceTest,JSearchJobProviderTest,PublicRepositoryEvidenceServiceTest' test
.\mvnw.cmd spring-boot:run
```
Frontend:
```powershell
npm run build
npm run dev
```

## Staging smoke test
Sign in with your fictional staging account. Open Project Portfolio from the sidebar. Explicitly enter a public repository that you own or are permitted to review; do not use private URLs, access tokens, credentials or real student records. Optionally enter a demo URL — no server request is ever made to that URL. Click Analyze Project once. Confirm repository summary, default branch, language, observed manifest signals, evidence coverage (if tree complete), cards, strengths/improvement suggestions, and report download. Click Analyze again with identical URL: should indicate the cached report. Refresh evidence explicitly makes a new attempt under the same quota. The private portfolio remains accessible; analyze a saved record from there without updating or recreating it. Switching accounts never exposes private records or sends the email/student ID to GitHub. The shared cache contains only public repository evidence summaries. Closing the analyzer does not save the report to a private portfolio; download it if desired.

Invalid syntax (non-GitHub host, credentials, arbitrary paths/query/fragment or non-HTTPS) is rejected before any external request. A nonexistent or private project gives an unavailable message. If GitHub rate-limits requests, wait; there are no automatic retries, invented data, or payment prompt. A partial or oversized tree may still show positive signals but not overall coverage or inferred absence. An optional live link opens only on your explicit click.

## What this analyzer can and cannot say
The old app's project analyzer depended on external AI and repository analysis that was disabled until safe. The replacement keeps the visual structure: repository and stack summary, coverage dashboard, engineering assessment grid, observed signals, improvements, resume/career guidance, and an actionable review. Seven equal-weight categories check filename patterns only: architecture/source structure, code-quality tooling configuration, dependency/build manifests, documentation, test naming, security-policy/dependency-update filename, deployment/workflow filenames. On a complete inspected tree, coverage = detected categories / 7, rounded to a percentage. It is not a quality/production-readiness score. No evidence of complexity, scalability, running tests, security, employability, actual programming ability, code quality, work duration or developer seniority is inferred. A missing filename may reflect alternate conventions. Stack signals identify manifest names rather than framework/dependency contents. Arbitrary file paths are not returned in the report.

## API and safety boundary
- Anonymous GET only to fixed https://api.github.com/repos/{owner}/{repo} and /repos/{owner}/{repo}/git/trees/{default_branch}?recursive=1. The canonical repository must match the input and be public. Owner/repo parsed strictly from an exact HTTPS github.com root URL. No redirects, tokens, arbitrary URL fetches, source/blob contents, README text, live sites, commits, cloning, execution, personal-profile data or external AI.
- Spring Security requires the signed-in session and CSRF-protected explicit POST /api/project-evidence/analyze. The external client receives only the public repository identifier and branch metadata. No account or live URL is sent. The existing private portfolio records are not altered.
- Durable Mongo budget collection github_evidence_request_budget caps **12 external attempts per UTC hour** shared by all accounts and instances; reserve before each call, fail closed if Mongo limit cannot be checked. No more than 24 attempts across two adjacent UTC hour windows, below GitHub's documented 60/hour anonymous limit (other apps sharing the IP can still exhaust it). No token or subscriptions. Upstream 403/429 causes a one-hour local cooldown. Cache up to 50 public reports in memory for 30 minutes; refresh explicitly consumes the same bounded quota. Each response is capped at 2 MiB and 5,000 inspected tree entries, without crawling further. No raw provider responses or arbitrary paths are logged or stored.
- Source/terms: [GitHub get a tree](https://docs.github.com/en/rest/git/trees#get-a-tree), [GitHub rate limits](https://docs.github.com/en/rest/using-the-rest-api/rate-limits-for-the-rest-api), [GitHub API Terms section H](https://docs.github.com/en/site-policy/github-terms/github-terms-of-service#h-api-terms), [GitHub acceptable use](https://docs.github.com/en/site-policy/acceptable-use-policies/github-acceptable-use-policies). This limited educational review is not harvesting data for recruitment, resale or outreach; obey platform limits and permissions. No registered API token is required.
- Production privacy and loopback release gates remain unchanged. This is not a production deployment.

## Validation
Frontend Vite production build (2,302 modules) and all eight Node tests passed. Backend tests use synthetic repository/HTTP responses and fictional sessions only; no actual GitHub request during development, no student data or live Atlas. Run the synthetic command above; the separate Mongo-dependent contextLoads test is intentionally excluded. The first real public API check is the student's explicit staging action.
