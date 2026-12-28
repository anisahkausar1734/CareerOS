# Interview Prep: local validation guide

Prerequisite: all four Application Tracker increments, ending with **ApplicationTrackerOrganization**.

## Apply on your Windows staging checkout

Download the exact patch file to Downloads. Do not apply it twice; stop at any failed check.

```powershell
cd "$HOME\CareerOS-staging"
$patch = "$HOME\Downloads\CareerOS-InterviewPrepWorkspace-incremental.patch"
git apply --check $patch
if ($LASTEXITCODE -ne 0) { throw "Stop: confirm the ApplicationTrackerOrganization patch." }
git apply $patch
git diff --check
```

Backend changed. Stop the existing **backend** PowerShell process with Ctrl+C; continue in the same terminal to preserve its local test environment variables:

```powershell
cd "$HOME\CareerOS-staging\backend"
.\mvnw.cmd "-Dtest=InterviewPracticeStateTest,InterviewPracticeServiceTest,ApplicationOrganizationTest,ApplicationAdvancedDetailsTest,ApplicationResumeAssociationTest,ApplicationLifecycleTest,ScopedPortfolioTrackerTest,LocalPrivacyServiceTest,PrivateRecordInputValidationTest,HostedPilotPolicyTest,AccountIsolationTests#privateInterviewPracticeUsesAuthoredKeysAndOwnerRevision+applicationOrganizationIsPrivateAndRevisionBound+advancedApplicationDetailsRemainPrivateRevisionBoundAndLinked+applicationResumeAssociationIsPrivateExactAndSeparateFromSubmission+applicationLifecycleDetailsArePrivateAndRevisionBound+privatePortfolioAndTrackerAreOwnedAndEditable+inputValidationRejectsMalformedJsonAndFormatsBeforeAnyMutation" test
.\mvnw.cmd spring-boot:run
```

In the **frontend** terminal:

```powershell
cd "$HOME\CareerOS-staging\frontend"
node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
npm.cmd run build
npm.cmd run dev
```

If Vite is already running, do not start a second copy; refresh localhost:5173. No new package install, API key, model, payment, deployment or job-search credit is needed.

## Verify with fictional records

1. Open Interview Prep. Choose general/role, a reviewed category, difficulty, and guided or simulated practice. Unsupported combinations remain unavailable; there are 111 authored questions, not a generated infinite bank.
2. For objective aptitude, submit a genuine choice and inspect the explanation. Simulation UI withholds feedback until completion; this is educational practice, not proctored assessment. Written answers receive authored checkpoints and your explicit self-review, never a fabricated correctness score.
3. Continue an unfinished local session, open its exact historical review, and explicitly delete a session if desired. The local account retains up to 12 private sessions (20 questions max); private content is not stored in the closed hosted pilot. The bank itself is readable educational material.
4. Select an actual owned application/round from Tracker or Home, an actual owned project, or an exact saved Resume version. Missing/changed/foreign sources are unavailable. References are not independent immutable PDF copies and do not verify skills or ownership. No external project fetch or provider search runs.
5. Paste your own documented listing to guide preparation. Company names alone establish no proprietary questions, hiring criteria or known selection rounds. Raw opportunity text remains in browser memory, not in session history. A metadata-only recommendation does not transfer provider descriptions.
6. Open optional spoken-answer practice and explicitly grant microphone permission if comfortable using fictional words. Recording stays local to this browser page; stop/play/delete, two minutes/eight MiB maximum. No transcription, external service, accent/voice/appearance assessment or recording upload.
7. Check your practice plan and actual review flags; these are suggestions, not compulsory deadlines, verified skill levels, application changes, or interview success predictions.

See `docs/interview-prep-scope.md` for all 71 specification sections and remaining limitations. This increment is not permission to launch public real-student service.

## Verified in the isolated development checkout

- All **377/377 frontend tests** passed; focused lint and production build (2,421 modules) passed. Vite's existing large-bundle warning remains.
- **72/72 targeted backend tests** passed in the independent exact matching backend tree; all main and test sources compiled. Tests used real authenticated Spring MVC requests with synthetic mocked storage, canonical answer-key checks, owner/CAS/CSRF and release-gate tests, not the student database.
- Chromium, local Vite: **9 scenario groups** (5 practice plus 4 integration): guided objective feedback and exact continuation/review; simulation display; written self-review/notes/bookmark; linked selected Resume metadata; actual fake-device local audio capture and deletion; exact Tracker/Home/project links and foreign source rejection.
- Chromium, built closed hosted: **8 scenario groups** (5 practice plus 3 integration); same practice behaviors in volatile memory, no private session/Resume API calls, no extra provider calls; mobile charcoal overflow check. All audio used a fake browser media device, not a real microphone.
- No live MongoDB, actual student information, external job-search request, production rollout, paid service or real employer interview validation was performed. Browser responses are intercepted fixtures; the Java tests exercise state, controller authorization and mocked storage.

The catalog is intentionally limited. No semantic written-answer grading, employer-specific interview predictions, arbitrary coding execution, public private-data pilot, separate durable unlimited answer/flashcard bank, or background reminders are implemented. The weekly preparation checklist is workspace-memory only. Historic context references retain identity and exact recorded Resume timestamp, not immutable copied bytes; unavailable/changed sources remain unavailable. Legacy external-AI routes were not reopened.
