# CareerOS — Career Progress analytics

Apply only after **CopilotRedesign**. This measures recorded activity and comparable evidence, not employability, employer scores, proficiency or hiring predictions. External AI and opportunity search are not required.

## Apply

```powershell
cd "$HOME\CareerOS-staging"
$patch = "$HOME\Downloads\CareerOS-CareerProgressAnalytics-incremental.patch"
git apply --check $patch
if ($LASTEXITCODE -ne 0) { throw "Stop: confirm CopilotRedesign was applied." }
git apply $patch
git diff --check
```

Backend changes require restarting the existing backend in the same PowerShell terminal, preserving its synthetic environment. External AI remains disabled.

```powershell
cd "$HOME\CareerOS-staging\backend"
.\mvnw.cmd "-Dtest=CareerProgressMetricsTest,LocalProgressObservationServiceTest,GuidedPlanServiceTest,AiThreadServiceTest,AiFeatureContextTest,CentralAiProtocolTest,GroqAiProviderTest,CentralAiQuotaTest,CentralAiServiceTest,LocalPrivacyServiceTest,HostedPilotPolicyTest,InterviewPracticeStateTest,InterviewPracticeServiceTest,ApplicationOrganizationTest,ApplicationAdvancedDetailsTest,ApplicationResumeAssociationTest,ApplicationLifecycleTest,ScopedPortfolioTrackerTest,PrivateRecordInputValidationTest,ResumePortfolioServiceTest,ResumeDocumentEvidenceTest,AccountIsolationTests#progressObservationsAreExplicitOwnerOnlyAndCsrfProtected+guidedPlansPersistLocallyWithOwnerRevisionAndCsrf+centralAiIsOffByDefaultAndProtectedByActualMvc+privateInterviewPracticeUsesAuthoredKeysAndOwnerRevision+applicationOrganizationIsPrivateAndRevisionBound+advancedApplicationDetailsRemainPrivateRevisionBoundAndLinked+applicationResumeAssociationIsPrivateExactAndSeparateFromSubmission+applicationLifecycleDetailsArePrivateAndRevisionBound+privatePortfolioAndTrackerAreOwnedAndEditable+inputValidationRejectsMalformedJsonAndFormatsBeforeAnyMutation" test
.\mvnw.cmd spring-boot:run
```

Frontend:
```powershell
cd "$HOME\CareerOS-staging\frontend"
node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
npm.cmd run build
```

Keep Vite running (or `npm.cmd run dev` if stopped) and refresh.

## Evidence rules

- Current source records are separate from dated activities. A current status alone is not evidence of when a skill, milestone, interview, submission or project changed.
- Date windows use actual recorded dates, not assumed semester boundaries, retrospective scores or guessed past values. A changed role/purpose is new context, not reduced ability.
- Self-recorded skills, checked roadmap milestones, project status, authored objective practice answers, written self-review, document cues and application outcomes remain distinct. Unknown is not zero or a weakness.
- Source links lead to existing features rather than duplicate task editing. No automatic profile, application, plan or project edits. Report download is a minimal local text report; Print / Save as PDF uses browser printing with a print-only layout, excluding raw names, private record IDs, company/project details and document text. The user's chosen role/purpose/stage and aggregate evidence remain in the report.
- Historical snapshots are optional explicit local captures, up to twelve per account incarnation, immutable observations with server-created IDs, owner CAS, delete/export/erase integration. Each uses a sequential current read from actual sources (not a cross-collection transaction or a reconstructed achievement date). Compare only server observations of compatible definition, role/stage/goal/purpose and, for roadmap, exact milestone set. Source edits/deletions affect live current evidence; previously saved aggregate history is not silently rewritten and may be deleted individually or on account erasure. Old snapshots do not contain raw source record copies or private content. The Account Security page links to manage them. Hosted private snapshots remain closed.
- Optional central AI Career Progress guidance links to the existing consent workspace using an enum only. The separately selected safe feature context is the current GENERAL owner aggregate of allowlisted recorded counts, not the page's selected role, historic period, raw snapshot, document, source, notes or private project/application details. No page-open or refresh call. Existing 4,096-byte request envelope, 7,168 token reserve and operator/age/consent gates still apply; actual provider unverified.

## Verification

- **424/424 frontend tests** passed, including eight pure dated-evidence/comparability cases and exact snapshot/UI/AI scope validation. Focused ESLint and final production Vite build (2,439 modules) passed. Existing large-chunk warning remains.
- **136/136 targeted synthetic backend tests** passed: all previous128 plus 8 new, including ten actual authenticated MVC cases, authoritative evidence calculation/context isolation, snapshot ownership/CAS/storage bound/BSON conversion, stale deleted ID safety, allowlisted export, and hosted gate. All 491 main and 64 test sources compiled with Java 17 target using cloud Java 21. Integrated backend bytes exactly match validated isolated files.
- Actual Chromium **5 local +4 built-hosted groups** passed on the final integrated source: six current metric cards, real period/custom/category filters and alternate role, exact server snapshot comparison/capture/delete, minimal TXT/print report excluding individual private markers, unavailable sources not zero, mobile charcoal no overflow, enum-only optional progress AI route, privacy management link and closed-hosted restrictions. Actual synthetic dark desktop preview visually inspected. All API responses were intercepted fixtures.
- Exact forward/reverse patch application passed. No live student records, actual database, provider account, credentials, model/JSearch calls, spending, deployment or push. Optional external service, real Mongo runtime and production operations remain unverified. Historical data is limited to surviving source events/new explicit aggregate observations, no exact cross-record atomic snapshot or employer assessment.

## 37-section specification coverage

I = implemented in bounded supported scope; P = partial; D = deferred. No production release, actual external model quality or previously unrecorded historical dataset is claimed.

| # | Section | Scope | Boundary |
|---:|---|:---:|---|
| 1 | Objective | P | Actual growth evidence and reflection, no invented readiness or historical values. |
| 2 | Differentiation | I | Measurement layer separate from source task management and Copilot. |
| 3 | Header | I | Compact context, period controls and local report. |
| 4 | Career context | P | Current own profile and temporary role plus seven broad purpose selections; not all specialized opportunity taxonomies, no profile mutation. |
| 5 | Overview | I | Six actual compact counts/ratios, unknown and current vs period distinguished. |
| 6 | Readiness dimensions | P | Evidence sufficiency, not employer score. |
| 7 | Transparency | I | Defined denominators, source limitations and no fake grading. |
| 8 | Role/purpose | P | Reviewed role criteria and neutral unsupported domains. |
| 9 | Academic stage | P | Stage-aware priorities without gating student choices. |
| 10 | Profile | P | Current recorded skills/preferences, no historical learning inferred from edits. |
| 11 | Resume | P | Actual own saved document evidence/versions; incompatible scores not compared. |
| 12 | Projects | P | Actual portfolio statuses/review indicators, no inferred quality/authorship. |
| 13 | Roadmap | P | Actual current checked milestones, self-reported, no duplicate editing. |
| 14 | Skills | P | Recorded labels and reviewed role rubric, not proficiency or invented acquisition date. |
| 15 | Interview | P | Actual authored-session evidence, objective vs self-review distinct. |
| 16 | Applications | P | Actual tracked/dates/submissions/outcomes, pending not failures. |
| 17 | Copilot | P | Actual saved-plan summary; existing optional guidance. |
| 18 | Goals/milestones | P | Existing records reused; not another task manager. |
| 19 | Analytics | P | Meaningful dated activity, unavailable historic coverage distinct. |
| 20 | Reporting periods | P | 7/30/90/all/custom where supported; no assumed semester dates. |
| 21 | Timeline | P | Meaningful dated source events and category filter. |
| 22 | Strengths/gaps | P | Grounded recorded evidence and neutral contextual suggestions. |
| 23 | AI insights | P | Optional shared engine with explicit preview for current GENERAL aggregate only, not historical interpretation or page-selected purpose; no automatic calculation calls. |
| 24 | Next actions | I | Small set of actual source-linked guidance. |
| 25 | Reports | P | Explicit selected minimal text download and browser print / Save as PDF; no direct generated PDF file or external sharing. |
| 26 | Notifications | D | No unimplemented notification scheduling; source deadlines remain available. |
| 27 | Recognition | I | Real recorded milestones, no rankings or gamification. |
| 28 | AI cache/free | P | Existing exact preview/cache/limits/gates, no separate provider. |
| 29 | Data management | P | Existing aggregation plus up to 12 immutable explicit server-observed snapshots; no redundant automatic captures or fabricated event history. |
| 30 | Privacy | P | Owner scope and existing hosted/privacy gates; not real production approval. |
| 31 | Layout | I | Compact metrics, trends, source evidence, timeline and next actions. |
| 32 | Visual guidelines | I | Neutral light/charcoal, purple controls, semantic labels. |
| 33 | Empty states | I | Unknown/empty/recorded distinguished and actionable links. |
| 34 | Responsive/accessibility | I | Responsive, keyboard controls and labeled visuals. |
| 35 | Not another module | I | No duplicate CRUD, arbitrary scoring or AI calculation calls. |
| 36 | Acceptance | P | Synthetic verified routes and owner behavior, not actual production. |
| 37 | Final outcome | P | Practical measurement layer with explicitly limited history/semantic evidence. |
