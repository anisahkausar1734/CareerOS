# CareerOS — Career Intelligence overview

Frontend-only incremental patch on top of the previously delivered Copilot patch. The original 661-line Career Intelligence source supplied by Anisah informed the purple hero, Refresh Insights button, four evidence cards, colored Insight panels and Resume Insights bars. The old AI readiness/insight APIs stay gated.

## Windows
Complete all previous patches in order, through Copilot. At CareerOS repository root:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-CareerIntelligence-incremental.patch"
git apply --check $patch
# Only after successful check:
git apply $patch
```
Frontend terminal (stop old dev server with Ctrl+C if needed):
```powershell
npm run build
node --test tests/*.test.js
npm run dev
```
No backend source, database, or API configuration changed in this patch. The backend from the previously applied Copilot patch can keep running.

## Smoke test
Use a fictional staging account; open Career Intelligence from the sidebar/dashboard. You should see role and academic stage (when provided), resume document checklist, declared role coverage, self-reported roadmap milestones, completed portfolio projects, tracked opportunity status counts, skill details, and recommendations drawn from current local evidence. Click Refresh Insights after editing your profile, checking a roadmap milestone, replacing a PDF, or marking a project completed. The displayed data should reflect the latest inputs. Buttons lead to the corresponding reviewed pages: Skill Gap, Resume Center, Roadmap, Learning Resources, Portfolio, Tracker, Copilot, and manual opportunity search. The old dashboard roadmap cache path is also reconnected to the current local /api/roadmap/me endpoint, displaying actual 0% progress when no milestone is checked.

If a role is unsupported or a PDF is missing/unreadable, metrics show Not assessed rather than a fictional score. If one request fails, other available sections still display and failed portfolio/tracker requests show Not loaded rather than invented zeros. A truly empty successfully loaded list has zero records. Switch to a second fictional account to verify that its own list and rubric data appear.

## How it works
The browser loads five existing authenticated read-only resources in parallel: /api/career/skill-gap/me, /api/roadmap/me, /api/resume-analysis/me, /api/portfolio/me, and /api/applications/me. It uses the existing browser cookie/session interceptor, never localStorage identity, raw tokens or user-supplied account arguments. The page does not send private information externally or call legacy career analysis or insight generation routes. Refresh is an ordinary local GET reload and discards stale displayed data before recomputing. No automated JSearch, public repository/GitHub, Gemini or other provider requests occur. No writes, payments or deployments are performed.

The metrics remain separate: declared weighted skill-rubric coverage, resume literal document checklist and term mentions, self-reported roadmap progress, and portfolio/tracker status counts. No combined career readiness, actual ATS score, employer/recruiter opinion, project quality, hiring likelihood, or predicted placement timeline is calculated. No live vacancy information has been retrieved by this page; opening the opportunity pages does not run a search automatically.

## Verification
Vite production build (2,305 modules) succeeded; all 16 frontend Node tests passed, including three new Career Intelligence tests. Apply and reverse-apply checks succeeded against the exact Copilot baseline. Frontend tests cover the exact five scoped endpoint paths, independent request failures, valid zero vs unavailable, computed counts from synthetic records, unsupported role and unreadable PDF. No backend code changed; the prior Copilot synthetic backend suite remains the verified baseline. Windows visual and staging persistence smoke test remain.
