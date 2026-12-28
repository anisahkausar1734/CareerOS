# CareerOS — free-tier AI compatibility correction

Apply only after **AIConversationThreads**. External generation remains disabled by default, and closed hosted remains closed. This correction is not authorization to create an account, enter a key, transmit student information, make a live request, spend or deploy.

## Apply

```powershell
cd "$HOME\CareerOS-staging"
$patch = "$HOME\Downloads\CareerOS-AIFreeCompatibility-incremental.patch"
git apply --check $patch
if ($LASTEXITCODE -ne 0) { throw "Stop: confirm AIConversationThreads was applied first." }
git apply $patch
git diff --check
```

Backend changed. Stop the existing backend with Ctrl+C and use its existing PowerShell terminal to preserve the synthetic configuration.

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

Keep Vite running, or run `npm.cmd run dev` if stopped. No new dependency, key, job-search credit, purchase or activation required.

## Why correct this now

The official public [Groq rate-limit table](https://console.groq.com/docs/rate-limits) currently lists GPT-OSS 20B with 10 requests/minute, 100/day, 8,000 tokens/minute and 200,000 tokens/day. This is a published table, not verification of your actual account. The old local reservation (8,192 input + 1,024 output = 9,216) exceeded 8,000, so an account with that actual cap could not enable generation even after other safeguards were satisfied.

Also, official [GPT-OSS reasoning documentation](https://console.groq.com/docs/reasoning) says this model does not support `reasoning_format`; use `include_reasoning:false`. Low reasoning effort is supported. Official [structured-output documentation](https://console.groq.com/docs/structured-outputs) includes this model's strict JSON schema support. Its [model card](https://console.groq.com/docs/model/openai/gpt-oss-20b) context capability is not the same thing as an account's quota.

## Corrected, bounded request policy

- Complete actual serialized JSON request (not only displayed messages) capped at 4,096 UTF-8 bytes, including all selected context and history, schema and controls. Oversized requests fail locally before spending a reservation or calling a provider and ask the student to shorten their question or omit context. No silent trimming after consent. The exact canonical wire SHA is included in the local consent/cache fingerprint alongside the selected record/history versions, model, prompt and displayed messages. Fixed schema/control fields contain no additional student data. Previous saved responses stay readable, but a pre-correction cache identity is not treated as a matching new wire envelope.
- Reserve 6,144 input tokens plus 1,024 total output/completion tokens, including possible hidden reasoning, conservatively before an attempted send. Combined reserve 7,168 fits within 8,000, leaving 832 token reserve headroom; the 2,048 allowance above wire bytes is an engineering margin for provider rendering, not a documented exact guarantee.
- The fixed provider request uses GPT-OSS-supported reasoning controls and the same strict response schema, no tools, redirects or automatic fallback/retry. Provider token usage is checked: prompt, completion and total counts must be present and consistent; optional reported reasoning count must fit the counted completion amount. Missing or malformed accounting after a 2xx response is ambiguous and blocks subsequent attempts pending review. Over-reservation also blocks; no quota is refunded.
- Exact preview and explicit age/consent, prior owner scope and revisions, cache/dedup, global/per-user/day/month quotas and minimum spacing remain (strengthened to 90 seconds to accommodate bounded provider processing before the next rolling-minute window). No request on open/refresh.

Actual hosted token rendering is not visible: OpenAI's public [Harmony format](https://developers.openai.com/cookbook/articles/openai-harmony) includes additional message/schema/template structure, and the provider may render it differently. The byte cap plus margin is conservative, not a mathematical proof for an unknown server-side implementation. Keep disabled if account accounting or actual provider behavior is unclear; any future fictional first request needs separate explicit authorization and actual post-request usage verification.

## Remaining operator requirements (not setup instructions)

Before a separately authorized fictional-data test, independently verify actual Groq Free status and no billing/upgrade, allowed model, current organization and project quota, minute request cap, combined token cap (or actually enforced split input/output limits in addition), day/month windows, capacity already consumed, no competing callers, ZDR/privacy/terms, and required Mongo index definitions. Unknown/missing/stale or insufficient settings fail closed. The account is not verified from the public table. The previous provider restrictions and age confirmation remain. Do not disclose secrets or change the live pilot.

See `docs/CENTRAL-AI-LOCAL.md`, [rate-limit semantics](https://console.groq.com/docs/rate-limits) and [project limits](https://console.groq.com/docs/projects). Rate headers cannot be treated as a fresh credit or automatically reset an ambiguous attempt; the request header in public documentation refers to daily requests and token header to minute tokens.

## Verification

- **405/405 frontend tests**, focused ESLint and Vite production build (2,430 modules) passed in integrated exact source. Existing large-chunk warning remains.
- **121/121 targeted backend synthetic tests** passed, including eight authenticated MVC cases, all prior115 and six additional cases: 8,000 combined/split cap, inclusive exact 4,096 UTF-8 wire bytes including escaping and schema, mixed-language V4 thread, no send/lease for oversized request, legacy quota spacing and ambiguous/inconsistent usage. All 482 main and 61 test sources compiled (Java 17 target on cloud Java 21). Independently tested backend files byte-identical.
- Actual Chromium all five local AI suites passed (14 groups across external consent, prior-answer continuity, five feature entries, seven V3 adapters, named threads), and integrated thread local3 + built-hosted1 independently passed. Correct accepted GPT-OSS20 fixture ID, safe preview/error validation and closed-hosted no request. All mocked/intercepted only, no actual model or actual student/provider database.
- Exact patch forward/reverse checks. No live account, keys, provider call, JSearch, spend, push/deploy or activation. The actual account and provider tokenizer/template/rendering remain unverified; never claim a public table establishes your account.
