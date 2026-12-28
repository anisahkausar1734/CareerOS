# Central AI integration: staged coverage of the 38-section vision

This tracks **CentralAIFoundation, AIContextContinuity, AIFeatureCoverage and AIConversationThreads and AIFreeCompatibility and CareerProgressAnalytics**, not an authorization to enable a third-party provider in production. CareerOS's existing local deterministic features remain available. The external AI provider is disabled by default and unavailable in the closed hosted synthetic pilot. No real provider request, account, student record, key, payment or deployment was used to develop this change.

I = implemented in the bounded first scope; P = partially implemented; D = deferred. The purpose of this matrix is to distinguish actual functionality from future plans.

| # | Product section | Scope | Boundary |
|---:|---|:---:|---|
| 1 | Objective | P | Hybrid architecture includes explicit optional Copilot and thirteen additional feature scopes; existing deterministic functions remain the source of recorded measurements. |
| 2 | Providers/models | P | One fixed reviewed Groq chat endpoint with GPT-OSS-supported reasoning controls, explicitly configured supported model and no paid fallback; no active account/provider verified, no automatic switch. |
| 3 | Shared AI engine | P | One bounded backend orchestration for all fourteen reviewed scopes, shared provider/quota/preview/cache and server-owned context adapters. |
| 4 | Hybrid intelligence | I | Deterministic auth, persistence, evidence, comparisons, eligibility, search and progress retained; external suggestions cannot mutate records. |
| 5 | Personalization | P | Optional minimized profile and separately explicit feature context, exact per-call preview; only safe canonical labels, validated counts/statuses and selected owned references, never full profiles/raw documents/records. |
| 6 | Academic stage | P | Recorded valid year/goal context if explicitly selected; no automatically inferred experience or proficiency. |
| 7 | Natural language | P | Actual model-backed question only after authorized explicit invocation, otherwise existing local guidance; no live model quality validation. |
| 8 | Multilingual | P | Bounded response language selection if supported; no guaranteed Telugu/Hindi translation accuracy or live verification. |
| 9 | Durable responses | P | Private bounded saved v1/v2/v3/v4 results per feature plus named owner-only conversation indexes of selected exact existing responses; no complete generated document or raw transcript archive. |
| 10 | Cache | P | Owner-scoped feature-aware cache, exact reference/prior revision included; no external on view/reload, failure preserves saved results. |
| 11 | Fingerprints | P | Canonical owner, feature, prompt/schema/model/language, question, explicit context and selected prior/record/thread revisions and ordered references; provider never receives local IDs; v1 compatibility retained. |
| 12 | Regeneration | P | Explicit permission and limits, no automatic refresh/regeneration; last valid result preserved. |
| 13 | Metadata | P | Minimal result identity, feature, prompt/schema version, timestamps and status plus private named thread and exact references; no raw prompt/summary/IDs logged or copied into result content. |
| 14 | Resume AI | P | Explicit optional Resume Center and Refinement guidance may use selected exact owned saved-document version and minimized non-content evidence; Builder supports generic structure guidance. No raw/extracted PDF content, third-party Resume, editable draft transfer, automatic rewriting or grading. |
| 15 | Project AI | P | Explicit optional selected owned project with validated revision and safe canonical technical/evidence summary; deterministic static review stays authoritative. No names, descriptions, repository URLs, README, source/code, demo execution or quality score. |
| 16 | Roadmap AI | P | Optional explicit guidance on actual recognized role, current plan version and recorded milestone count/completion; never regenerates/mutates the actual roadmap, invents deadlines or gives readiness scores. |
| 17 | Skill-gap AI | P | Optional guidance on current reviewed role rubric, weighted declared coverage and bounded priority gap labels/counts; no capability inference or change to deterministic report. |
| 18 | Opportunities AI | P | Explicit generic Jobs, Internships or manual opportunity guidance scoped by selected feature and optional minimized profile; never sends provider listings or private opportunity content, never searches JSearch or changes deterministic assessment/eligibility. |
| 19 | Tracker AI | P | Optional selected exact owned application ID/revision local-only; minimized status/type/priority/task/round counts and deadline-presence, no company/name/link/raw requirements/notes/communication. No send/submit/status automation. |
| 20 | Interview AI | P | Optional selected exact private practice-session ID/revision; actual bounded authored/answered/skipped/self-review counts, objective correctness only if reveal allowed. No raw answers or unsupported grading, recordings or predictions. |
| 21 | Dashboard AI | P | Optional guidance from explicit recorded application aggregate/status counts and available current roadmap summary. The separate Career Progress scope can optionally include a current GENERAL allowlisted aggregate only, not saved historical snapshots, actual selected report period or private records; no automatic request or replacement of deterministic analytics. |
| 22 | AI Assistant | P | Separate optional central Copilot panel, feature-specific local entry links with enum-only context, no hidden record fetch until explicitly chosen; existing deterministic guidance retained. |
| 23 | Conversational memory | P | Named private owner-scoped threads (up to five) with up to four explicitly selected ordered existing saved answers at exact revisions; use selected thread only with its confirmed bounded summary and exact preview. Single-answer mode retained. No duplicate answer storage, raw prompt transcript, automatic all-history send or unrestricted memory. |
| 24 | Prompts | P | Central versioned v1/v2/v3/v4 server instructions per fourteen reviewed features; selected historical AI answers and user summary treated as untrusted, not instructions or verified facts. |
| 25 | Validation | P | Bounded validated output schema, safe text rendering, no action/tool execution; model factual correctness not mechanically guaranteed. |
| 26 | Usage | P | Complete serialized envelope limit, conservative bounded input and total completion/reasoning reservation compatible with the public 8K combined limit, explicit combined/split account-mode verification, no automatic retries or paid fallback; actual provider account quotas and wrapper overhead remain unverified. |
| 27 | Concurrency | P | Durable dedup/reservation/state safeguards for first feature; no claim of production load/SLA validation. |
| 28 | Failure | I | Existing local functionality remains accessible, explicit failure and prior saved result retention, no fabricated success. |
| 29 | UI | P | Current central opt-in panel with fourteen feature scopes, exact owner-reference and prior-response or named-thread selectors, explicit preview/consent/history and compact page links; hosted links absent. |
| 30 | Transparency | I | Separate deterministic vs external suggestions, recorded vs unverified context, no employer guarantee or automatic actions. |
| 31 | Privacy | P | Backend-only credential configuration, explicit adult per-call control and minimized context, owner and hosted gates, deletion/export; provider and legal release review still required. |
| 32 | Accuracy | P | No model result treated as a verified fact or used to calculate eligibility/hiring probability; prompts/validation reduce but do not eliminate hallucinations. |
| 33 | Student control | P | Explicit per-call scope/record/prior-answer or thread choice and consent, private thread naming/ordering/removal, prior saved response review/deletion; no automatic edits. |
| 34 | Feedback | D | No model training or private-content telemetry; broader feedback workflow deferred. |
| 35 | Administration | D | Environment/operator configuration only; no public administration UI or exposure of credentials/private prompts. |
| 36 | Architecture | P | Same central service/fixed provider/schema, reviewed server context adapters, v1/v2/v3/v4 metadata support, owner persistence/gates and shared limits. Further features remain separate authorization work. |
| 37 | Acceptance | P | Synthetic backend/browser and exact patch checks; live provider model quality, account quota, independent production Mongo and operations need separate verification. |
| 38 | Final outcome | P | Safe first step toward hybrid intelligence; feature-wide AI cannot responsibly be claimed complete. |

## Why additional modules remain disabled

External AI integration sends information to a distinct provider. Even a free API does not mean privacy, model availability or operational risk is solved. Resume PDFs, repositories, private recruiter messages, uploaded outsider documents, interview recordings and account credentials are deliberately excluded. A student must be able to see and authorize the exact data sent for a particular feature; the app cannot infer adulthood from academic year. The existing fully working local tools continue to be the source of actual evidence and status. Further AI enhancement, especially actual Resume/draft or opportunity content, deeper project evidence and unrestricted transcript memory, requires a separate minimized source contract, provider terms/data controls review, strict schema, owner history/version lifecycle, no auto-regeneration and synthetic verification.
