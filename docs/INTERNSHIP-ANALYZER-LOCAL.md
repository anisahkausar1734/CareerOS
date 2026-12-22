# CareerOS — Internship Analyzer

Incremental patch after ATSPreparation. Restores the original Internship Analyzer's purple hero, current resume card, target role/company/custom requirements form, result metrics, strengths/missing terms, projects, company expectations and recommendations. Removes invented hiring probability, generic internship readiness or project-strength scores.

## Windows
Apply preceding patches in order through ATSPreparation. Stop both app servers with Ctrl+C, keeping the PowerShell windows open to preserve staging environment. At repo root after downloading:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-InternshipAnalyzer-incremental.patch"
git apply --check $patch
# Only after successful check:
git apply $patch
```
Backend:
```powershell
.\mvnw.cmd '-Dtest=AccountIsolationTests,LocalSkillGapServiceTests,LearningResourceServiceTest,LocalOpportunityServiceTest,JSearchJobProviderTest,PublicRepositoryEvidenceServiceTest,LocalCareerCopilotServiceTest,LocalInternshipAnalysisServiceTest' test
.\mvnw.cmd spring-boot:run
```
Frontend:
```powershell
npm run build
node --test tests/*.test.js
npm run dev
```

## Smoke test (fictional staging accounts)
From the sidebar open Internship Analyzer (/internship-analyzer). Enter a reviewed target e.g. AI Engineer Intern, optionally a company reference, and pasted text e.g. “Python, Git, SQL and Kubernetes.” Click Analyze Internship Requirements. Compare the weighted declared-role rubric to the separate unweighted role terms detected in your current private PDF. The result may show a PDF term which isn't declared or a declared skill which isn't in the PDF; neither proves actual ability. The custom comparison shows individual term statuses (Declared/Not declared/Not assessed and PDF Detected/Not detected/Not assessed). Terms not recognized from reviewed role/profile labels, grouped alternatives and one-character terms are not assessed. There is no custom JD fit score.

Switch target to Backend Developer and repeat. Your saved profile's target role remains unchanged, and the role comparison uses the newly selected target. Skill Gap/Roadmap/Learning links still use the goal saved in the actual profile. Enter an unsupported role and verify explicit unsupported state with no fabricated role score. Remove declared skills from a fictional profile and verify score not assessed, not zero. Without a usable PDF, resume term coverage is not assessed; upload a permitted fictional text PDF from Resume Center and analyze again. Switch to a second fictional account and compare; it sees only its own declared skills and resume review. No company eligibility, deadlines, compensation or recruiter expectations are verified. Use original public internship listings and review details yourself.

Custom job requirements limit is 5,000 characters. Company name is an optional local reference label (100 characters). These inputs are held in tab state, not stored or transmitted. Analyzing requires an explicit user click; editing inputs clears previous results. There is no automatic JSearch, GitHub, AI or employer communication.

## Implementation
New CSRF-protected authenticated POST /api/internship-analysis/me accepts only targetRole (1–100 characters). The server principal selects private records; browser-supplied email or company/JD data do not control the account. Existing RoleSkillRubric recognizes curated roles and common aliases, strips a trailing Intern/Internship suffix, compares normalized declared skills with foundations weighted 2 and specialization weighted 1. Selected role independently reuses the existing LocalResumeReviewService read-only extraction logic with a role override; original Resume Center continues using the saved role. No profile mutation, new storage or external API call. Missing/unsupported skill input yields null declared coverage, and missing/unreadable PDF yields null document-role coverage. Unweighted PDF term-mention coverage is distinct from weighted declared coverage.

Browser custom comparison matches exact normalized labels in the pasted text, with token boundaries (Java is not JavaScript), only for known rubric or declared profile terms. It compares those labels to already-derived declared and PDF status — no raw PDF text is sent to the frontend. Unknown requirements, alternatives and conflicting/absent evidence are explicitly not assessed. Project recommendations come from the reviewed role rubric; no actual project quality, employer fit, missing employer-required certifications or selection probability is computed. The former external internship-analyze route remains gated. Production privacy/release gates unchanged.

## Validation
Vite production build (2,307 modules) and 21 frontend Node tests passed. New frontend tests cover separate profile/PDF comparison, token boundaries, unsupported or unreadable evidence and bounded requirements. Backend synthetic tests use invented PDF text, mocked repositories and fictional signed-in accounts, not actual Atlas/student data. The separate Mongo-dependent context test remains excluded.
