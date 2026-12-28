# CareerOS — safe AI feature coverage

Apply only after **AIContextContinuity**. This extends the existing disabled-by-default central engine and is not authorization to activate it, transmit real student information or deploy. The operator prerequisites in `docs/CENTRAL-AI-LOCAL.md` still apply; no actual provider Free account, quotas, model, index or privacy configuration has been independently verified.

## Apply and test

```powershell
cd "$HOME\CareerOS-staging"
$patch = "$HOME\Downloads\CareerOS-AIFeatureCoverage-incremental.patch"
git apply --check $patch
if ($LASTEXITCODE -ne 0) { throw "Stop: confirm AIContextContinuity was applied first." }
git apply $patch
git diff --check
```

Backend changed. Stop the existing backend with Ctrl+C and continue in the same PowerShell terminal so the local synthetic environment is preserved. Keep AI disabled.

```powershell
cd "$HOME\CareerOS-staging\backend"
.\mvnw.cmd "-Dtest=AiFeatureContextTest,CentralAiProtocolTest,GroqAiProviderTest,CentralAiQuotaTest,CentralAiServiceTest,LocalPrivacyServiceTest,HostedPilotPolicyTest,InterviewPracticeStateTest,InterviewPracticeServiceTest,ApplicationOrganizationTest,ApplicationAdvancedDetailsTest,ApplicationResumeAssociationTest,ApplicationLifecycleTest,ScopedPortfolioTrackerTest,PrivateRecordInputValidationTest,ResumePortfolioServiceTest,ResumeDocumentEvidenceTest,AccountIsolationTests#centralAiIsOffByDefaultAndProtectedByActualMvc+privateInterviewPracticeUsesAuthoredKeysAndOwnerRevision+applicationOrganizationIsPrivateAndRevisionBound+advancedApplicationDetailsRemainPrivateRevisionBoundAndLinked+applicationResumeAssociationIsPrivateExactAndSeparateFromSubmission+applicationLifecycleDetailsArePrivateAndRevisionBound+privatePortfolioAndTrackerAreOwnedAndEditable+inputValidationRejectsMalformedJsonAndFormatsBeforeAnyMutation" test
.\mvnw.cmd spring-boot:run
```

Frontend terminal:

```powershell
cd "$HOME\CareerOS-staging\frontend"
node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
npm.cmd run build
```

Keep Vite running or use `npm.cmd run dev` if stopped. Refresh the website. No new provider key, dependency, payment or job search credit is necessary.

## What this safely adds

All external suggestions remain separate from actual local evidence, eligibility, grades, portfolio records, PDF and project editing. The same exact outgoing preview and adult/per-request approval remain required; opening the page, selecting a reference, applying a filter, refreshing, viewing saved advice or using deterministic analysis does not generate anything. The closed hosted synthetic pilot does not expose the links.

- Resume Center/Refinement: optional exact own saved Resume reference, selected deliberately; only local document review availability, bounded page/readable-page counts and approved fixed neutral text-cue statuses are provided if available (e.g., section or action-wording cues). Temporary review and unrelated documents cannot be selected as own context.
- Create Resume: generic structure guidance, no transfer of current editable draft or notes. The student stays in control of changes and factual claims.
- Project Intelligence: optional exact own project reference; safe bounded recorded status, recognized declared technology count and up to twelve curated self-reported technology labels, recorded improvement-check count and saved source-coverage availability/counts where valid, not source code, README, identity, repository URL or free-text descriptions.
- Jobs, Internships and Analyze an Opportunity: generic feature-specific guidance, optionally minimized profile labels; no automatic query, external job search, provider listing disclosure, candidate/employer information or changes to actual assessment.
- Previous central Copilot context and explicit one-answer follow-up continuity remain; older historical results remain readable. Context and ownership are rechecked against the exact approved preview before any possible call. V3 adds a local-only exact saved timestamp reference for Resume and Project; the Project saved review identity is also bound locally. Neither local reference identifiers, timestamps nor snapshot hash are in the outgoing model payload. The new selectors load only actual available own references on explicit request; they do not select a document automatically. V1/V2 prompts and historical answers remain compatible. A known archived or incomplete record is not promoted into verified expertise. The existing Skill Gap adapter now reports unavailable when there are no recorded skills rather than inventing zero coverage.

This does not create a model-driven Resume generator, rewrite claims, score capabilities, rank employer eligibility, analyze arbitrary repository source or fetch opportunities. The user may ask a redacted, non-sensitive question and must review the exact outgoing data. It is not possible to guarantee arbitrary typed prose is anonymized by a simple local filter. Do not put names, contact details, credentials, recruiter data, raw documents or other people's information into the question or summary.

The existing engine continues to enforce the same account scope, adult confirmation, strict result schema, durable reservation/deduplication, usage limits, no retry and no paid fallback. New context does not change the persisted deterministic records or their existing owner/deletion/export policy. The independent saved AI response history remains private and can be deleted; no entire raw conversation is stored. See `docs/central-ai-coverage.md` for the complete 38-section product matrix.

## Verification performed

- **400/400** complete frontend tests, focused ESLint and production Vite build (2,428 modules) passed. Existing large-chunk warning remains.
- **109/109** exact targeted synthetic backend cases passed in the independent byte-identical backend checkout (480 main and 60 test sources compiled with Java 17 target on cloud Java 21), including eight real authenticated MVC regression cases, prior central/Tracker/Interview/privacy/hosted protections and new Resume/Project adapters.
- Actual Chromium passed **6 local + 1 built-hosted browser scenario groups**: four new groups exercise all seven real entry links, temporary Resume isolation, selected exact saved Resume version/staleness, actual backend field-shaped preview and explicit consent, selected project evidence, generic builder, no raw draft/context; one built-hosted group confirms all seven links hidden and zero AI requests. Two previous actual browser groups independently confirm prior exact owned references and selected-answer continuity, no auto-generation after feature changes. No external model, JSearch, user database, keys, payment, real account, production enablement, deployment or push was used.
