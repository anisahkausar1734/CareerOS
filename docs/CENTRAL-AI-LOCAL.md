# CareerOS central AI foundation — controlled local validation

This document describes the first checkpoint. For the later optional contextual guidance and explicit selected-answer continuation, also read `docs/AI-CONTEXT-CONTINUITY.md`; all operator and provider prerequisites remain unchanged.

This milestone follows **InterviewPrepWorkspace**. It does not open the closed hosted pilot or authorize external processing of actual student data. Existing deterministic CareerOS guidance, Resume reviews, Project Intelligence, learning suggestions, opportunity eligibility and Interview Prep continue to work without AI.

## Apply on Windows

Download the exact patch to Downloads. Do not apply twice. Stop if the check fails.

```powershell
cd "$HOME\CareerOS-staging"
$patch = "$HOME\Downloads\CareerOS-CentralAIFoundation-incremental.patch"
git apply --check $patch
if ($LASTEXITCODE -ne 0) { throw "Stop: confirm the InterviewPrepWorkspace patch." }
git apply $patch
git diff --check
```

Backend changes require restarting the **existing backend PowerShell** process (Ctrl+C, same terminal so its local environment is retained). Default AI remains off. Do not set an actual provider key or enable the external feature yet.

```powershell
cd "$HOME\CareerOS-staging\backend"
.\mvnw.cmd "-Dtest=CentralAiProtocolTest,GroqAiProviderTest,CentralAiQuotaTest,CentralAiServiceTest,LocalPrivacyServiceTest,HostedPilotPolicyTest,InterviewPracticeStateTest,InterviewPracticeServiceTest,ApplicationOrganizationTest,ApplicationAdvancedDetailsTest,ApplicationResumeAssociationTest,ApplicationLifecycleTest,ScopedPortfolioTrackerTest,PrivateRecordInputValidationTest,AccountIsolationTests#centralAiIsOffByDefaultAndProtectedByActualMvc+privateInterviewPracticeUsesAuthoredKeysAndOwnerRevision+applicationOrganizationIsPrivateAndRevisionBound+advancedApplicationDetailsRemainPrivateRevisionBoundAndLinked+applicationResumeAssociationIsPrivateExactAndSeparateFromSubmission+applicationLifecycleDetailsArePrivateAndRevisionBound+privatePortfolioAndTrackerAreOwnedAndEditable+inputValidationRejectsMalformedJsonAndFormatsBeforeAnyMutation" test
.\mvnw.cmd spring-boot:run
```

Frontend terminal:

```powershell
cd "$HOME\CareerOS-staging\frontend"
node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
npm.cmd run build
```

Keep the existing Vite development process (or `npm.cmd run dev` if it stopped). Refresh `http://localhost:5173`.

## Current safe validation

1. Open Career Copilot / Guidance. Existing local guidance remains available. Optional external AI should say unavailable/not configured rather than pretending to use a model.
2. Verify a normal deterministic question still works. Navigation, mount, refresh and viewing saved information must never trigger a model request.
3. In the closed synthetic hosted build, the external AI path must stay closed, independent of configuration.
4. The provided mocked backend and browser tests exercise consent and exact data preview, cache, failure/previous-result preservation and private owner scope. They do not contact Groq.
5. Do not enter genuine secret, student, employer, copyrighted source or another person's data into an external prompt. No real key or provider call is required to validate this code.

## Future operator checklist (not permission to enable)

Before even one authorized live **fictional-data** test:

- Confirm the provider's current actual account tier is **Free**, no auto-upgrade, no payment/postpaid use, and the configured project/organization allowance is verified, including organization-global and project limit windows. Do not rely on a public example table. A paid Developer plan is pay-as-you-go; a project key alone does not prove organization-wide available capacity. Configure conservative limits below the actual verified quota, and if external competing callers or quota reset behavior are unknown, keep disabled.
- Confirm the reviewed model is currently available to that Free account. Groq's [current model catalog](https://console.groq.com/docs/models) distinguishes production and preview/enterprise entries. Public catalog status and pricing do **not** prove free-account eligibility. Do not automatically substitute a different model or provider.
- Review [Groq Data Controls](https://console.groq.com/docs/your-data) in the actual organization. Their documentation describes optional Zero Data Retention, temporary reliability/abuse retention otherwise (up to 30 days or legal requirement), US data location, and usage metadata collection. Verify Zero Data Retention is actually enabled for the inference endpoint before activation. App-side deletion does not independently prove deletion by a processor. Review applicable privacy/data processing and transfer obligations before real-student processing.
- Review current [Groq service terms](https://console.groq.com/docs/legal/services-agreement) and [AI use policy](https://console.groq.com/docs/legal/ai-policy); access age is 18+. Academic year is not proof of adulthood. This feature is opt-in only for a user explicitly confirming adulthood for the request. No actual eligibility/consent was verified.
- Review [rate limits](https://console.groq.com/docs/rate-limits), [project settings](https://console.groq.com/docs/projects), [billing information](https://console.groq.com/docs/billing-faqs), [chat generation](https://console.groq.com/docs/text-chat), [structured outputs](https://console.groq.com/docs/structured-outputs), and [tool choice](https://console.groq.com/docs/tool-use/local-tool-calling) for the exact chosen model and enabled tier. No assistant tool execution, browser search, code execution, file retrieval, remote connectors, or alternate paid fallback is permitted.
- Obtain separately approved synthetic first-run permission, define a short review window, use a dedicated restricted key, never paste it into chat or frontend source, and check actual usage after the deliberately authorized request. Stop on any 429, unexpected charge, uncertain provider privacy, ambiguous failure or mismatched account limits; never automatically retry or upgrade.

Operator attestations are not independent verification. This change does not certify provider availability, privacy-law compliance, zero cost for an arbitrary account or production readiness. No external AI access or actual provider account changes have been made.

## Configuration contract (reference only; leave disabled today)

The backend's dotted properties use the Spring environment mechanism. Do not enter values until the operator checklist is independently completed. Defaults are fail-closed; missing/stale/invalid information means unavailable. Existing Gemini settings do not activate this engine, and the legacy generation methods remain hard disabled.

| Property prefix `careeros.ai.` | Meaning |
|---|---|
| `enabled` | Explicit loopback-only local enablement, off by default; hosted/production/validation modes remain closed. |
| `free-account-verified`, `no-billing-verified`, `zdr-verified`, `terms-verified`, `dedicated-org-verified`, `window-safety-verified` | Separate current operator attestations. They are not verified by contacting the provider. |
| `model`, `key` | Only reviewed `openai/gpt-oss-20b` model accepted by this implementation. Backend secret only; no default live key/model. Actual availability on the operator's Free account remains unknown. |
| `verified-at` | Exact current UTC-day verification instant. Must be renewed with actual account information; stale/unknown reset windows fail closed. |
| `daily-request-cap`, `monthly-request-cap`, `user-daily-request-cap` | Verified actual capacity, additionally restricted to local ceilings of 10/day, 100/month and 2/user/day. Lower actual limits take precedence. |
| `verified-minute-token-mode`, `verified-minute-token-cap`, `verified-minute-input-cap`, `verified-minute-output-cap` | Explicitly confirm combined-only or additionally enforced split account/model limits. Set explicitly to `combined` or `split`; combined mode requires the verified combined cap and no split cap values; split mode additionally requires actual input and output caps. The app spaces global attempts at least 90 seconds apart. Unknown accounting mode disables external generation. |
| `daily-token-cap`, `monthly-token-cap` | Actual conservative local token budgets; reserve 6,144 input + 1,024 output for every attempted send, no refund. The complete serialized outgoing JSON must be at most 4,096 UTF-8 bytes, including fixed messages, nested JSON, schema and controls; input reservation includes a conservative 2,048-token rendering margin. Max completion tokens includes hidden reasoning, bounded at 1,024. This is a local conservative budget, not a certified provider-side exact token count. |
| `baseline-daily-requests`, `baseline-monthly-requests`, `baseline-daily-tokens`, `baseline-monthly-tokens` | Verified already consumed capacity from the actual account/window; not guessed or reset by browser navigation. |
| `unblock-reviewed-at` | Only after a deliberate operator review of an acknowledged 429 or unresolved durable pending attempt. Never set automatically. |

The local AI data layer additionally verifies a standard non-sparse, non-partial **unique compound index** on `career_ai_copilot_results` with `email`, `ownerAccountId`, `fingerprint` and existing standard zero-second TTL index on `auth_rate_windows.expiresAt`. It does not create indexes automatically or sample private database records; missing/invalid index definitions keep generation unavailable. Do not change Atlas or any active database now. A dedicated isolated synthetic database and explicit later index setup/validation would be required before a live test.

A private account can retain up to 10 result slots. No raw prompts, profile snapshots, documents, conversation transcripts or provider errors are stored as result content. Historical generated answer, prompt version/model, response status, dates and bounded dedup metadata are retained until explicit deletion/account erasure; no automatic timed retention TTL is claimed for saved answers. Deleting an ambiguous/unknown result clears its private answer but retains a minimal within-cap dedup tombstone to prevent repeating an uncertain request. This may eventually require operator review or account erasure rather than blindly clearing uncertain records. A new input/context gets its own fingerprint; previous valid results remain historical. Later versioned scoped guidance, selected prior answers and bounded named conversations use the same owner-private result store and exact per-request preview; no automatic transcript retention or automatic history transmission.

The provider request is server-owned JSON with a fixed HTTPS endpoint, explicit `tool_choice:none`, GPT-OSS-supported `include_reasoning:false`, low reasoning effort, no tools, no redirects, no output execution, bounded response/time and strict validation. The application does not automatically retry; an unresolved quota reservation remains durable and blocks another attempt pending separate operator review. This is not a claim of live multi-instance production reliability or provider billing certainty. The current release remains closed to actual student processing.

## Verified development result

- **384/384 frontend Node tests** passed, including exact preview/request binding, text and schema validators, local fallback and legacy privacy transparency. Focused ESLint and final Vite production build (2,424 modules) passed; the existing large JS bundle warning remains.
- **88/88 targeted Java tests** passed in the byte-identical independent backend checkout (479 main and 59 test sources compiled with Java 17 target on the cloud Java runtime). Includes 16 new tests for default-off policy, consent and canonical context, exact index definitions, fixed mock Groq transport and strict output, durable quota/pending reservation, cache/CAS and ambiguous failure, owner scope, private export, authenticated MVC and hosted defenses, plus all previous 72 Tracker/Interview regressions.
- Actual Chromium on local synthetic Vite: **4 groups** passed: disabled-default local Copilot and saved plain text; exact data preview with two adult/consent checks, changed/expired request rejection; matching cache and failed same-ID regeneration retaining the prior answer, revision-bound deletion; Account Security privacy link without an automatic AI request. Built closed-hosted: **1 group** passed, local guidance and zero external AI endpoint requests, mobile charcoal layout check. All browser endpoints were intercepted; the backend HTTP adapter used synthetic fixtures, not Groq.
- No live external provider or actual account/billing/retention/model-availability validation. Mongo index definition, quota semantics and owner storage were tested with mocked/shape checks, not a real production Mongo deployment. Exact forward and reverse incremental patch checks passed.

Idempotency is bounded by the retained result record and operation history. A successful explicit deletion releases its slot; an old still-valid preview submitted manually after that deletion is not an exactly-once permanent tombstone. The UI never automatically repeats it, previews expire after five minutes and conservative durable quota limits still apply. An uncertain/ambiguous result, in contrast, retains a minimal hidden fingerprint tombstone and halts further sends pending operator review. Do not treat the feature as a production distributed-service certification.

The full 38-section scope is in `docs/central-ai-coverage.md`. The strongest next work after separate approved account/privacy validation is genuine model-quality and provider-limit testing with fictional inputs, then individually reviewed minimized feature-specific adapters and bounded conversation continuity. Do not transmit existing Resume, project, recruiter or interview data by simply reusing the generic Copilot endpoint.

For the subsequent minimized Resume/Project/opportunities and draft-specific guidance stage, see `docs/AI-FEATURE-COVERAGE.md`.

For the next bounded named conversation organization stage, see `docs/AI-CONVERSATION-THREADS.md`.

See `docs/AI-FREE-COMPATIBILITY.md` for the corrected free-tier envelope, reasoning controls, and verified synthetic regressions.
