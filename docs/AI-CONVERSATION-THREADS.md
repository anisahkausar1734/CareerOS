# CareerOS — private saved AI conversations

Apply only after **AIFeatureCoverage**. This extends the existing disabled-by-default shared AI engine. It is not authorization to activate external AI, deploy publicly, or transmit actual student information. The account/provider prerequisites in `docs/CENTRAL-AI-LOCAL.md` remain unverified.

## Apply and check

```powershell
cd "$HOME\CareerOS-staging"
$patch = "$HOME\Downloads\CareerOS-AIConversationThreads-incremental.patch"
git apply --check $patch
if ($LASTEXITCODE -ne 0) { throw "Stop: confirm AIFeatureCoverage was applied first." }
git apply $patch
git diff --check
```

Backend changed. Stop the process with Ctrl+C and continue in the existing backend PowerShell terminal to preserve the existing synthetic environment. Keep external AI disabled.

```powershell
cd "$HOME\CareerOS-staging\backend"
.\mvnw.cmd "-Dtest=AiThreadServiceTest,AiFeatureContextTest,CentralAiProtocolTest,GroqAiProviderTest,CentralAiQuotaTest,CentralAiServiceTest,LocalPrivacyServiceTest,HostedPilotPolicyTest,InterviewPracticeStateTest,InterviewPracticeServiceTest,ApplicationOrganizationTest,ApplicationAdvancedDetailsTest,ApplicationResumeAssociationTest,ApplicationLifecycleTest,ScopedPortfolioTrackerTest,PrivateRecordInputValidationTest,ResumePortfolioServiceTest,ResumeDocumentEvidenceTest,AccountIsolationTests#centralAiIsOffByDefaultAndProtectedByActualMvc+privateInterviewPracticeUsesAuthoredKeysAndOwnerRevision+applicationOrganizationIsPrivateAndRevisionBound+advancedApplicationDetailsRemainPrivateRevisionBoundAndLinked+applicationResumeAssociationIsPrivateExactAndSeparateFromSubmission+applicationLifecycleDetailsArePrivateAndRevisionBound+privatePortfolioAndTrackerAreOwnedAndEditable+inputValidationRejectsMalformedJsonAndFormatsBeforeAnyMutation" test
.\mvnw.cmd spring-boot:run
```

Frontend terminal:

```powershell
cd "$HOME\CareerOS-staging\frontend"
node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
npm.cmd run build
```

Keep Vite running, or open `npm.cmd run dev` if stopped. Refresh CareerOS. No additional provider key, dependency, payment or job search credit is required.

## What this adds

- Named private saved conversations: create, rename, explicitly organize or remove existing saved responses, reorder and delete the conversation. Up to five per owner and four exact saved answer references per conversation; no copied answer text or stored raw earlier prompts. Use short neutral names without personal identifiers.
- Thread entries link existing answer versions. A deleted, hidden, changed or unavailable response cannot be silently reopened or transmitted from a stale reference. Edit or reselect deliberately. Deleting the conversation does not delete saved answers; deleting an answer leaves an unavailable reference which can be removed.
- The user can choose a thread for a new request, review bounded ordered exact prior excerpts, enter a short redacted summary (up to 400 characters), and explicitly confirm the selection. This is not unrestricted continuous context. No name, local record IDs, revisions, raw previous questions, full private documents or automatic conversation history go to an external provider.
- The server resolves every reference within the same current account incarnation and requires the exact revision. Ordered selected response versions, thread revision and owner-local collection revision, current input, feature, model/prompt version and summary are part of the exact local fingerprint/preview. Stale or invalid selections require a fresh preview. The existing single-answer follow-up remains available.
- Every potential model request still requires a fresh server-generated exact preview, adult confirmation, explicit consent, and all existing operator account/privacy/quota/reservation gates. No model call happens merely by opening, saving, refreshing, editing or deleting a thread. The closed hosted pilot does not expose the external workspace.
- Nothing automatically adds a question or answer to a thread after generation. The thread uses at most 250 characters from each selected answer (surrogate-safe truncation); the summary is transient, not a duplicate saved transcript. The student deliberately chooses to retain and organize a saved response. No full raw conversation transcript, arbitrary student document, auto model edit, auto submission, or external communication is retained or transmitted.
- Existing local deterministic features and all thirteen AI guidance scopes remain. All prior v1/v2/v3 history remains valid; the named context uses a separately versioned prompt. Deletion in CareerOS does not reverse earlier external processing.

The new owner-incarnation collection holds one bounded document with atomic revision compare-and-set updates and no duplicated answers. Private export includes only the explicitly allowlisted thread names, timestamps, versions and references, not provider payloads or raw internal records. The collection participates in existing account erasure; the existing local-only, single-instance erasure limitations and production gate remain unchanged. A deleted source answer is not disclosed through a thread. Independently saved later outputs might repeat an earlier excerpt, and local deletion never reverses external processing.

Private threads are an organizational layer, not a guarantee of unrestricted or human-equivalent memory. For each new question, select the useful conversation/answer and describe the necessary context; the exact outgoing excerpt is visible before you approve. Use neutral redacted questions and summaries, not names, contact details, private source, resumes or recruiter communications. The application cannot guarantee arbitrarily typed text is fully anonymized.

## Verification performed

- **403/403 frontend tests**, targeted ESLint and production Vite build passed (existing large-chunk warning remains).
- **115/115 exact targeted synthetic backend tests** passed, including eight authenticated MVC cases, owner/CSRF/caps/CAS/stale thread and preview, hosted gate, export and actual Mongo BSON conversion/mapping tests, plus the previous 109 tests. 482 main and 61 test sources compiled with Java 17 target on cloud Java 21. The initial test-only compatibility fixtures were corrected for the new controller/collection; no production safety changes were made to pass them. Final independently tested backend files are byte-identical.
- Actual Chromium **9 local and 1 built-hosted browser scenario groups** passed: three new groups demonstrate disabled local saved organization, exact order, explicit summary/consent, no automatic append, stale revision, repair, deletion with saved answers untouched; hosted groups confirm no private conversation API request; six previous groups cover existing exact feature and single-answer continuation paths. All requests were synthetic intercepted fixtures. Narrow charcoal viewport checked.
- Exact forward/reverse patch application passed. No actual student/provider account, live model/JSearch call, payment, real database, production enablement, push or deployment. No independent live multi-instance Mongo/erasure or model quality guarantee. Feedback telemetry/admin dashboard, raw transcript/automatic memory and broad AI content processing remain deliberately deferred.
