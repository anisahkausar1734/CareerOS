# CareerOS — Local Career Copilot

Incremental patch after the verified ResumeCenterUI patch. The original Copilot page source provided by Anisah (367 lines) informed the restored purple hero, all five original suggested questions, textarea, Ask button and conversation cards. The separate old Gemini service remains disabled.

## Windows
Stop backend and frontend with Ctrl+C in their existing PowerShell windows and keep the windows open to preserve the staging environment. At repository root after downloading:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-Copilot-incremental.patch"
git apply --check $patch
# Only if the check passes:
git apply $patch
```
Backend:
```powershell
.\mvnw.cmd '-Dtest=AccountIsolationTests,LocalSkillGapServiceTests,LearningResourceServiceTest,LocalOpportunityServiceTest,JSearchJobProviderTest,PublicRepositoryEvidenceServiceTest,LocalCareerCopilotServiceTest' test
.\mvnw.cmd spring-boot:run
```
Frontend:
```powershell
npm run build
node --test tests/*.test.js
npm run dev
```

## What to test
Use a fictional staging account. Open Career Copilot from the sidebar (/copilot). Select an original suggested question; the textarea is filled but the question is not submitted until Ask Copilot is clicked. Each response identifies the local evidence used and provides buttons to appropriate reviewed pages. Change profile role or declared skills and ask again; the new answer uses current records, not the previous history. Ask about your roadmap, resume checklist, projects, applications or interview practice. Unsupported questions (e.g. “What is the capital of France?”) get an explicit unsupported response; no invented fact. Empty or overlong input is blocked. Switch to another fictional account: its current role/evidence should differ. Refresh/navigate away or Clear conversation to discard the in-memory messages. Don't enter credentials or sensitive content.

Original five questions:
- Why am I not getting interviews?
- What skills should I learn next?
- How can I reach my dream company?
- How strong is my profile?
- What projects should I build?

“What skills” uses the current role rubric and highest-priority missing terms. “Dream company” provides preparation steps based on the target role, not unverified hiring criteria. “Profile” summarizes actual rubric coverage, resume checklist and self-reported completed projects without a combined score. “Projects” uses reviewed role-based suggestions and private portfolio counts. “Interviews” shows only the current status counts and document checklist; no explanation of recruiter decisions is invented. Explicit roadmap, resume, tracker and interview practice topics are also supported. Each question is independent; repeat the topic in follow-up prompts.

## Implementation boundary
The former backend called Gemini with account profile, application history and user messages. It remains gated and is **not** reused. New POST /api/copilot/me is student-session and CSRF protected; response uses no-store. The client sends only the question (max 500 characters). The signed-in server principal selects the account, not supplied email, ID, or history. The rules select only the relevant existing local services; no external API call, search, model, provider key, database write or server-side chat history. The frontend keeps at most 40 transient message bubbles, not localStorage. Fixed internal links only. On errors the UI reports failure instead of fabricating guidance. The service is not general AI, company research, recruiter diagnosis, hiring likelihood or current factual search. It does not apply, contact employers or change profile/portfolio/roadmap data.

## Validation
Vite production build (2,304 modules) and all thirteen frontend Node tests passed, including restoration of the five exact suggestions, allowed action navigation and error handling. Synthetic backend MVC and service tests use fictional accounts and repository doubles; skip the separate Mongo-dependent context test. No real student information, external model/provider requests, deployment or GitHub changes were made. Windows staging smoke test remains.
