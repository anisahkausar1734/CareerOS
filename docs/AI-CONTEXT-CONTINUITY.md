# CareerOS — AI context and continuity

Apply only after **CentralAIFoundation**. This independent milestone extends the same disabled-by-default external AI engine; it does not authorize setup, activation, public deployment or transmission of actual student information. Follow the operator prerequisites in `docs/CENTRAL-AI-LOCAL.md`; none of the actual Free account, model, quota or provider data-control settings have been independently verified.

## Apply and check

```powershell
cd "$HOME\CareerOS-staging"
$patch = "$HOME\Downloads\CareerOS-AIContextContinuity-incremental.patch"
git apply --check $patch
if ($LASTEXITCODE -ne 0) { throw "Stop: confirm the CentralAIFoundation patch." }
git apply $patch
git diff --check
```

Backend changed. Stop the existing backend process with Ctrl+C. Continue in its existing PowerShell window so the local synthetic environment is preserved; AI must remain disabled.

```powershell
cd "$HOME\CareerOS-staging\backend"
.\mvnw.cmd "-Dtest=AiFeatureContextTest,CentralAiProtocolTest,GroqAiProviderTest,CentralAiQuotaTest,CentralAiServiceTest,LocalPrivacyServiceTest,HostedPilotPolicyTest,InterviewPracticeStateTest,InterviewPracticeServiceTest,ApplicationOrganizationTest,ApplicationAdvancedDetailsTest,ApplicationResumeAssociationTest,ApplicationLifecycleTest,ScopedPortfolioTrackerTest,PrivateRecordInputValidationTest,AccountIsolationTests#centralAiIsOffByDefaultAndProtectedByActualMvc+privateInterviewPracticeUsesAuthoredKeysAndOwnerRevision+applicationOrganizationIsPrivateAndRevisionBound+advancedApplicationDetailsRemainPrivateRevisionBoundAndLinked+applicationResumeAssociationIsPrivateExactAndSeparateFromSubmission+applicationLifecycleDetailsArePrivateAndRevisionBound+privatePortfolioAndTrackerAreOwnedAndEditable+inputValidationRejectsMalformedJsonAndFormatsBeforeAnyMutation" test
.\mvnw.cmd spring-boot:run
```

Frontend terminal:

```powershell
cd "$HOME\CareerOS-staging\frontend"
node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
npm.cmd run build
```

Leave the running Vite server open (or `npm.cmd run dev` if stopped) and refresh. No additional dependency, provider key, payment or job-search credit is required.

## How this stage works

- The five local feature-page links from Home, Skill Gap Analysis, Career Roadmap, Interview Prep and Application Tracker open the same Career Copilot optional AI workspace, already scoped to the selected feature. Only an allowlisted feature enum is transferred in the URL, not personal text or record IDs. The links are absent in the closed hosted synthetic pilot.
- Nothing is generated on open, reload, feature switch, profile edit or opening saved guidance. The existing deterministic reports, actual scores, eligibility and learning/checklist state are unchanged.
- The user may choose to include selected bounded factual context with the existing optional profile selection; this is not automatic. In Tracker or Interview, the user explicitly selects an available own record at its actual saved revision. The server resolves its own data; raw application text, company/recruiter identity, interview answers, notes, Resume PDF, code, secrets, provider listing text and outsider information are not transmitted.
- A follow-up may explicitly include a previous private saved answer at its exact revision and a student-written short summary. The previous answer is bounded to a small excerpt, not a full unlimited history. Both are visible in the exact preview. No previous raw question or complete conversation is automatically sent or retained as prompt content. The previous selected answer is not treated as verified facts.
- Each new request, including follow-ups and explicit regeneration, remains subject to the same adult confirmation and exact per-request consent. A profile/reference/prior-answer change invalidates the consent preview. Fresh context makes a different cache identity; older saved valid guidance is historical and remains available unless explicitly deleted.
- The same fixed Groq adapter, strict schema, no tools/redirects/application retries, unique owner fingerprint index requirement, conservative global and own quota reservations, pending/unknown hold, explicit operator re-review, owner scope, result revision and privacy deletion/export rules remain. Feature labels and related internal IDs participate in cache identity where applicable, but record IDs do not go to the provider.
- Resume and Project Intelligence remain local deterministic evidence tools. No generic external adapter processes their documents, sources or descriptions. There is no full named conversational thread store, no unrestricted memory, no model-generated scores, no automated edits/submission/communication and no claim of model quality validation.

See `docs/central-ai-coverage.md` for the cumulative individual 38-section scope and remaining limitations.

### Exact allowed feature context

The separate optional profile choice remains limited to reviewed academic-stage, canonical role/skill labels, goal and weekly availability. The feature-specific adapter is another independent opt-in, and can return NOT_AVAILABLE rather than presenting missing records as zero.

| Scope | Actual server-derived context, if explicitly included |
|---|---|
| Career Copilot | General guidance and optional limited profile only. |
| Skill Gap Analysis | Recognized target role, reviewed rubric version, weighted **declared** coverage, foundation/later gap counts and up to six reviewed foundation labels. This is not observed proficiency. |
| Career Roadmap | Recognized matching target role, current local plan version, actual checked/total milestone count. Checks are self-reported; no inferred mastery or new deadline. |
| CareerOS Dashboard | Own recorded application aggregate/status counts, including unknown/unrecognized values, and available roadmap summary. No live search, private record names, interview predictions or exact deadline details. |
| Application Tracker | Explicit exact own application/revision, actual supported status/type/priority/archive flags, presence of a deadline and bounded task/round counts. No company, role free text, employer notes or documents. |
| Interview Prep | Explicit exact own saved practice/revision, practice mode/status and actual bounded authored question/answer/skip/self-review counts; objective correctness only for the reviewed authored bank with legitimate reveal. No written answers, notes, hidden simulation feedback or new grading. |

The preview binds the current deterministic facts, selected exact record revision, chosen historical answer revision, prior excerpt and summary, language, prompt version and feature scope. If current records change before the request is authorized, a fresh preview is required. The engine rechecks exact context again immediately before any potential provider send. Context is not sent automatically from local UI reads, and no raw context can be supplied as an arbitrary provider payload. V1 saved answers remain readable and deletable; this v2 extension does not rewrite their content.

## Verification performed

- All **394/394 frontend tests**, focused lint and production Vite build (2,428 modules) passed; existing large-chunk warning remains.
- All **96/96 exact targeted backend tests** passed on the final rerun in the independent byte-identical backend checkout. 480 main and 60 test sources compiled (Java 17 target on cloud Java 21); this includes 88 prior engine/Interview/Tracker regressions and eight new contextual protocol/cache, exact-source and continuity cases. The first new fixture run required correcting synthetic profile ownership and using real record objects; no production code was weakened.
- Actual Chromium: **7 local and 3 built-hosted browser scenario groups** passed with intercepted synthetic responses only. Checked all five actual feature links on desktop and narrow charcoal, exact enum routing/no automatic generation, explicit selected own Tracker/Interview revision and prior answer/summary, stale revision rejection, feature/query reset, cached and failed regeneration preserving old result, account privacy navigation, and closed-hosted zero AI endpoint requests.
- No live external model, real user records, provider account or actual database/infrastructure verification, API key, payment, JSearch request, production release or push. The exact prior provider/DB-index/consent prerequisites remain mandatory; leave external processing disabled until separately authorized and verified.

This is a useful context-aware extension, not a complete conversational assistant or automatic AI analysis of every page. Future Resume/Project adapters must use independently reviewed bounded non-content evidence and exact owned versions, never raw PDF or code, and optional conversation threads need a separate retention/privacy design.
