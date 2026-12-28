# CareerOS — Career Copilot workspace

Apply only after **AIFreeCompatibility**. Existing local guidance remains available without a model. This does not authorize the external provider, a live account or deployment. Keep external AI disabled until separately verified and approved.

## Apply and check

```powershell
cd "$HOME\CareerOS-staging"
$patch = "$HOME\Downloads\CareerOS-CopilotRedesign-incremental.patch"
git apply --check $patch
if ($LASTEXITCODE -ne 0) { throw "Stop: confirm AIFreeCompatibility has been applied." }
git apply $patch
git diff --check
```

Backend changes require stopping the current backend with Ctrl+C and restarting in the same PowerShell terminal, preserving its existing synthetic environment. Do not enable external generation.

```powershell
cd "$HOME\CareerOS-staging\backend"
.\mvnw.cmd "-Dtest=GuidedPlanServiceTest,AiThreadServiceTest,AiFeatureContextTest,CentralAiProtocolTest,GroqAiProviderTest,CentralAiQuotaTest,CentralAiServiceTest,LocalPrivacyServiceTest,HostedPilotPolicyTest,InterviewPracticeStateTest,InterviewPracticeServiceTest,ApplicationOrganizationTest,ApplicationAdvancedDetailsTest,ApplicationResumeAssociationTest,ApplicationLifecycleTest,ScopedPortfolioTrackerTest,PrivateRecordInputValidationTest,ResumePortfolioServiceTest,ResumeDocumentEvidenceTest,AccountIsolationTests#guidedPlansPersistLocallyWithOwnerRevisionAndCsrf+centralAiIsOffByDefaultAndProtectedByActualMvc+privateInterviewPracticeUsesAuthoredKeysAndOwnerRevision+applicationOrganizationIsPrivateAndRevisionBound+advancedApplicationDetailsRemainPrivateRevisionBoundAndLinked+applicationResumeAssociationIsPrivateExactAndSeparateFromSubmission+applicationLifecycleDetailsArePrivateAndRevisionBound+privatePortfolioAndTrackerAreOwnedAndEditable+inputValidationRejectsMalformedJsonAndFormatsBeforeAnyMutation" test
.\mvnw.cmd spring-boot:run
```

Frontend terminal:
```powershell
cd "$HOME\CareerOS-staging\frontend"
node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
npm.cmd run build
```

Keep Vite running, or `npm.cmd run dev` if stopped. Refresh the website.

## Main changes

- Two balanced interaction modes, Guided and Conversation, with compact factual Career Context, real skill chips and edit links. Guided alone displays the connected progress indicator. No repeated profile confirmation or automatic model request.
- Guided priorities use actual recorded stage, goal and evidence; the student chooses and generates a structured local plan with realistic, optional actions and direct links to existing features.
- Distinguish actual recorded strengths, unavailable information and preparation suggestions. No applicant/recruiter/readiness claim, no fake deadlines or compulsory profile completion. A saved plan is explicitly private and retained on the server only if actual storage succeeds. Up to three plans per owner, each up to twelve tasks; one bounded account-incarnation document with revision CAS and no duplicate raw conversation/provider data. Adjust task priority, status (to do, in progress, completed, postponed), estimated effort, optional completion date, add a personal task or remove a task; changes persist only on explicit Save. Checked tasks are self-reported, never inferred mastery. Closed hosted plans remain session-only and are not sent to storage. The context comparison detects changes in actual saved profile, project status and application status/deadline/round evidence since explicit save or refresh; it is not a complete generation-time fingerprint and does not cover interview-only or roadmap-only changes. Unknown sources display unknown. Update plan refreshes current evidence and builds a new draft after a separate explicit action; it preserves the old saved plan until Save.
- Conversation embeds the existing central AI workspace and private named history. The Guided plan never sends plan contents to the model; follow-ups open Conversation mode and still need an explicit question/context preview. External generation stays unavailable by default and completely closed in hosted mode. Rule-based question guidance is a separate clearly labeled fallback, not general natural-language understanding. Every potential provider request still requires current account/operator checks, exact preview, adult confirmation, explicit consent and conservative quotas.
- Previous feature deep links and Insights access stay functional; Account Security links directly to the saved-response Conversation workspace and Guided plan management; switching modes never automatically generates a response or alters other student records.

## Verification

- **414/414 frontend tests** passed on the final exact source, targeted lint, and production Vite build (2,435 modules) passed. Existing large bundle warning remains.
- **128/128 targeted backend synthetic tests** passed (487 main and 62 test sources compiled with Java 17 target on cloud Java 21). Includes 9 authenticated MVC scenarios, actual BSON mapping, strict nested validation, owner-incarnation privacy/CAS, explicit progress/refresh, hosted deny and all previous quota/AI/Tracker/privacy cases. Tested backend bytes exactly match integrated patch.
- Actual Chromium: **15 local + 2 built-hosted scenario groups** passed. Three new local groups on byte-identical redesigned UI source verify actual compact profile/priority, plan generation without provider, state-preserving mode switch, owner-bound save/reload/task progress/stale rebuild/delete, and mobile no overflow; integrated new hosted2 verify no private plan/AI persistence. A concurrent integrated local navigation timed out during constrained cloud CPU, but independently executed identical new UI fixture passed. Twelve integrated prior groups verify AI consent/cache/deletion, direct Account Security navigation, all five earlier and seven newer feature links, exact selected record version/approval, and named conversations. All API responses were synthetic/intercepted. Actual dark desktop preview inspected against the provided equal-card reference.
- No actual student data, provider account, key, model/JSearch calls, payments, production Mongo, deployment or push. Exact forward/reverse patch checks passed. The actual model/free account, hosted token rendering, privacy and production release conditions remain unverified.

## 27-section specification coverage

I = implemented bounded scope; P = partial; D = deferred. All features remain subject to existing access and provider gates.

| # | Section | Scope | Boundary |
|---:|---|:---:|---|
| 1 | Objective | P | Unified factual Guided and optional Conversation; actual provider model quality unverified. |
| 2 | Existing design | I | Compact balanced modes/context, no repeated profile-confirmation questionnaire. |
| 3 | Header | I | Career Copilot title, practical description, actual links to saved conversations/plan and Insights. |
| 4 | Progress indicator | I | Guided only, profile/priority/action plan. |
| 5 | Context | P | Recorded available profile/skills and relevant local evidence; no unsupported fields inferred. |
| 6 | Welcome | I | Static factual personalized message, no quota usage. |
| 7 | Priorities | I | Stage/goal-aware shortlist and expandable broader priority options, explicit choice. |
| 8 | Modes | I | Separate Guided/Conversation, preserve current state when switching. |
| 9 | Natural language | P | Existing optional actual external model workflow; independent local rule-based fallback. No claim of unrestricted understanding while disabled. |
| 10 | Context-aware guidance | P | Uses available authorized summaries and existing safe provider adapters, not full raw Resume/project/listing histories. |
| 11 | Missing information | P | Optional context and missing evidence labels; no forced profile completion. |
| 12 | Academic stage | P | Year and goal-aware, all-branch neutral pathways, no invented specialty rubric. |
| 13 | Action plan | P | Structured deterministic next step/tasks/evidence and realistic recorded-time planning; not a live model-generated plan. |
| 14 | Presentation | I | Clear action card, priorities/steps, measured progress and actual links. |
| 15 | Feature integration | P | Existing routes and actual scoped links, not automatic writes or unrelated data duplication. |
| 16 | Task tracking | P | Explicit owner/CAS saved plan and task states, manual effort/date/priority/title/purpose/outcome/custom tasks/removal; no automatic proof of activity or unrelated record edit. |
| 17 | History/memory | P | Bounded existing private saved answers and named-thread reference organization; no raw transcript or automatic history send. |
| 18 | Follow-ups | P | Existing suggested local topic questions and explicit plan follow-up links; no automatic AI send or per-result semantic prompt matching. |
| 19 | Saved plans/cache | P | Explicitly stored local deterministic plan and existing owner-scoped external response cache; no auto regeneration. |
| 20 | Staleness | P | Bounded server save/refresh-time profile/project/application status comparison, no false generation-time or all-feature coverage; unknown distinct, two-phase refresh then explicit rebuild/save. |
| 21 | Multilingual | P | Existing external response language selector, model accuracy/availability unverified. Local rule-based guidance not a translator. |
| 22 | Visual layout | I | Responsive neutral charcoal/lavender design, existing theme and navigation. |
| 23 | Interactions | I | Direct priority selection, conditional saved plan and relevant edit actions, no redundant confirm flow. |
| 24 | Loading/errors | I | Existing distinct pending/failure/disabled/limits and saved content preservation. |
| 25 | Accuracy | I | Deterministic factual boundaries, no fake results/guarantees or autonomous changes. |
| 26 | Privacy/free | P | Existing provider disabled, exact preview/quotas, owner/CAS/erasure and export controls; actual provider account/real student release still unverified. |
| 27 | Final outcome | P | Practical integrated workspace; no claim full semantic AI, all external data, live capacity, advanced event automation or production readiness. |
