# CareerOS private-data lifecycle and release gates
**Engineering inventory and proposed privacy notice — not a legal-compliance claim or a live policy.** Current Render site is a closed fictional-data pilot; the mail and persistent-session validations are separate. No actual live student data or vendor copies were altered in this milestone.

## What is collected, why, and what is retained today

| Store / category | Purpose, scope and current handling | Retirement / gap |
| --- | --- | --- |
| users | Account email, chosen name, password hash, verification flag, immutable account ID, auth version. Account-scoped; email verification is not university identity. | Change password rotates account version. Account erasure is closed except dedicated synthetic single-process mode. No production account inactivity schedule. |
| student_profiles | Display name, academic preferences, skills, ordered optional goals (first is the main priority), optional college/branch/year, interests/time. Optional self-reported student ID and phone are not required for identity or guidance; users can clear them. | Explicit edit replaces those optional values with null. PDF-present status derives from current document, not old boolean. |
| resumes | One current PDF (max 2 MB, up to 10 pages), extracted text, sanitized private display basename, timestamp, owner; original storage URL not exposed. Rule-based review locally. | Explicit legacy replacement removes retired generated caches and replaces the current document; first-only upload conflicts if a private PDF already exists; explicit delete removes it and its text. No automatic broad purge. Old vendor assets/backups/downloads cannot be erased by Mongo deletion. |
| resume_analysis, resume_refinements, ats_analysis, career_insights, roadmaps | Retired generated or raw legacy material; not needed by current local review/roadmap. | Owner-scoped deletion on explicit valid upload/replace/delete; explicit cleanup also works without an existing PDF. May contain historical private text in backups/vendor systems. |
| skill_gap_analysis | Current reviewed declared-skills role rubric, older legacy AI-derived material. | Current rubric with resumeConsidered=false is preserved. Unknown/retired rubric rows are removed on explicit résumé cleanup. |
| local_roadmap_completions | Owner's selected milestones; genuinely saved progress. | Preserved by PDF cleanup. |
| projects, applications | User-entered portfolio and tracker, public links chosen by user. | Edit/delete individually; not cleared by PDF cleanup. |
| interview_sessions | Older gated mock-interview feature, potentially manually pasted résumé and transcript. | Separate manually entered records, not current PDF derivatives, preserved by PDF cleanup; selected history export only; future explicit legacy deletion/retention policy required. |
| account_tokens, auth_rate_windows | One-time hashed verification (30 min) and reset (15 min), auth/rate-window pseudonymous counters (10 min/1 hour, additional provider budgets). | Existing required expiry indexes; application denies expired token immediately; TTL monitor is asynchronous. No raw codes in export. |
| sessions | Default local/hosted in-memory server sessions; 8-hour absolute, at most 30-minute idle. Experimental strict Mongo sessions in separate profile only. | Logout/password change invalidate; experimental Mongo TTL and explicit hashed IDs tested independently, not released; future erasure must revoke/purge by immutable ID. |
| learning_resources, learning_videos, project_blueprints, repository_evidence, repository_evidence_cache, public job caches/budgets | Shared catalog/caches, not account-owned. Current manual GitHub request uses selected public repository URL, 30-min in-memory cache; generic job terms only, 12-hour in-memory cache. | Never blanket-delete shared stores under account/PDF deletion. Older retained provider payloads and actual external service terms need operator review. |
| Browser drafts / files | Resume Refinement editor/JD comparison and chat drafts in session memory; user-initiated downloaded reports/PDF/exports outside app. | No server draft retention; users control downloaded copies. |
| Mail/host/database / operator logs and backups | Controllers use auth and generic responses; provider processing only in configured modes. | Hosted pilot disables email, uploads, providers and privacy routes. Dedicated Brevo test had reviewed settings; provider retention/data-region/backup terms need verification before actual students. |

The JSON export is owner-scoped, bounded, and deliberately selective: no password hashes, raw tokens, session IDs, binary PDF, shared caches, raw/nested legacy provider payloads, or backups. The current PDF has a separate private download. This is not a complete legal access response or disaster-recovery export. The service now verifies the owner field of every projected row and refuses a mismatched/absent account rather than return partial private data.

## Explicit PDF cleanup semantics and limits

A *valid* PDF is checked before any retirement. Invalid/oversize PDF leaves old data untouched. For a valid request, the owner-scoped retired collections are deleted first, then PDF replaced/deleted, then narrowly update the profile flags, without whole-profile save. Other owners, portfolios, tracker, current local skill-gap results, roadmap milestones and manual interview history remain. If partial cleanup fails the request is not reported as successful; explicit retry is safe, including when PDF already absent. Same-process upload/delete serialize by bounded owner stripes, but this is **not cross-process transactional deletion**. Avoid parallel operators/older app instances writing the same database; legacy writers remain gated. There is no background mass purge. A production cleanup/retention worker needs separate review and versioned migration, tested on a disposable replica set.

## Account deletion is intentionally not released

Old single-instance opt-in now fails startup unless the only profile and release mode are privacy-validation, explicit synthetic acknowledgement set, exact loopback bind and a dedicated non-default local Mongo port/database named careeros_privacy_validation_... with bounded timeouts, no mail/hosted/session/production mix or custom test addresses. Only reserved example.test accounts allowed. Auth, own profile, PDF and privacy endpoints only; no external provider endpoints. Regular local Atlas staging, hosted pilot, mail-validation and session-validation cannot erase an account. This is solely a disposable synthetic experiment; do not set it on a shared or real database.

Critical two-process failure modes remaining: (1) a previously admitted mutation can write a child record after erase completes; (2) a pending worker can pause after checking the old user, another finishes erase and a new same-email account registers, then stale worker deletes by email. Process locks and expiry/lease alone do not fence these. Before real erasure: migrate owner records to immutable account incarnation identifiers, ensure all owner mutations and erasure mark/finalization transactionally CAS-touch same active/pending user version, validate replica-set conflict/abort/retry, and use durable tombstones/owned-id batch cleanup. Tests must include paused write vs erase, overlapping workers, same-email re-registration, intentionally injected mid-operation failures, session/password token revocation, cross-owner isolation and backup reconciliation. Production distributed erase stays off. Do not restore deleted accounts/tokens/sessions from older snapshots.

## Privacy notice drafts (do not publish until operational decisions confirmed)

**Current synthetic pilot:** CareerOS is a private prototype for fictional student records. Do not enter real name, email, student ID, phone, résumé or personal information. We use a session cookie to sign in and store fictional profile, plan, project and application records in the pilot database. Suggestions are rule-based educational guidance, not university verification, hiring predictions or actual ATS assessment. Registration, uploads, provider searches, email recovery and hosted account export/erasure are unavailable. Contact the pilot operator for test-data requests (no public support contact configured).

**Possible future adult release:** We use a chosen account name and email for sign-in and security. Optional academic preferences and goals personalize guidance; do not include unnecessary identity or personal information. An uploaded résumé and extracted text are private to the account and used for local document guidance, not training external AI or forwarding to employers. General opportunity search terms and manually selected public GitHub repository references may be sent to their respective providers; no résumé is shared by these features. Explain verified processors/regions, itemized data and purposes, reviewed retention/backup table, correction/access/erasure/withdrawal methods, monitored grievance channel, security restrictions, and user choice before requesting permission. Do not insert unverified operator/contact/region promises. Proposed eligibility 18+ at first launch (minimal self-attestation only, no full DOB or government ID), no account creation for minors/unknown age until a reviewed parental-consent workflow. This screen alone is not age verification or legal compliance.

## Decisions and official sources (checked 24 Dec 2026)

- India's Digital Personal Data Protection Act 2023, sections 2(f), 6, 9, 11–14: child means under 18; future verifiable parent/guardian consent obligations and rights/withdrawal/grievance processes need qualified review. First-year B.Tech can include minors. Notice should be accessible, include itemized purposes and required language options; do not claim legal compliance or publish an unstaffed grievance contact. [Act](https://www.meity.gov.in/static/uploads/2024/02/Digital-Personal-Data-Protection-Act-2023.pdf).
- 13 Nov 2025 commencement notification G.S.R.843(E) and final DPDP Rules G.S.R.846(E) phase core Act provisions and Rules 3, 5–16 etc. to 13 May 2027. Rules 6/8 security measures and specified records/one-year retention must be scoped with qualified review; not a blanket indefinite or universal short-retention promise. Rule 7 breach notice and detailed Board update within 72 hours unless extended; Rule 14 future published grievance period no longer than 90 days. Establish staffed private grievance/incident process, supported retention categories/legal holds/backup expiration, deletion ledger access and restoration reconciliation; no compliance badge. [Commencement notification](https://www.meity.gov.in/static/uploads/2025/11/c56ceae6c383460ca69577428d36828b.pdf), [Rules](https://www.meity.gov.in/static/uploads/2025/11/53450e6e5dc0bfa85ebd78686cadad39.pdf).
- Brevo transactional logs/previews can be retained; published minimum customizable logs one month, select Never store previews for credentials/PIN and verify actual settings. Disable tracking of authentication communications; verify location/data protection terms. [Retention documentation](https://help.brevo.com/hc/en-us/articles/4415743225746-Configure-a-custom-retention-period-for-your-transactional-logs-and-email-previews), [tracking guidance](https://help.brevo.com/hc/en-us/articles/37114682102162-About-email-tracking-pixels-and-the-CNIL-recommendation-in-Brevo).
- Atlas M0 managed backup preview requires billing/payment method; no paid option is authorized. Keep disabled, evidence from local manual synthetic BSON drill does not prove production encryption/retention/recovery. [Atlas Free Cluster Backup](https://www.mongodb.com/docs/atlas/backup/cloud-backup/free-cluster-backup/).

Next actual release blockers: cross-process mutation/deletion fencing and account-incarnation migration, external historical data review, verified retention/deletion/recovery schedules, privacy request/rights/age eligibility and support process, actual production sender/domain, supported infrastructure/TLS validated under load, version-matched backup/restore and incident response. None of these claims is a launch approval.

### Additional private resume versions (local only)

The separate `resume_portfolio` collection holds at most three additional
explicitly saved PDFs per immutable account (each same 2 MB / 10-page /
100,000-character extraction bounds), plus the separate existing primary
`resumes` record. No old primary migration, no promotion, no automatic history,
no temporary document saving. Each additional record stores a user-entered
label, opaque operation/record UUID, date, PDF and extracted text and page
metadata and sanitized private basename, but no raw path or filename, description, job listing, generated score
or review cache. Current review recomputes on request from that PDF and current
own profile/selected role. Primary-only features and profile flags are unchanged.

Exact owner's metadata list, download and deletion only. Deleting a version
removes its PDF/text from the active database, cannot remove downloads or
backup copies, and does not delete the primary or other versions. A retry of
the same active operation returns that record only if label and PDF match; a separate explicit upload of identical PDF bytes returns the existing additional record without changing its label or creating a slot. Upload of the identical current primary PDF is a conflict, not a replacement; likewise first-only primary upload rejects identical bytes already saved as an additional version (legacy explicitly requested replacement behavior unchanged);
after explicit deletion the previous operation is no longer retained. Clients
must discard completed/deleted operation IDs rather than retry them. No
distributed erasure/mutation fencing or production retention guarantee.

Account JSON export includes each own additional version's label, sanitized basename, opaque UUID,
date, extraction metadata and text; PDF bytes require separate download.
Synthetic erasure inventory includes `resume_portfolio` and verifies it empty
before deleting the account. The route is blocked in hosted, mail, session and
privacy validation modes. Future backup/restore and erasure reconciliation
must include this collection; no new backup, external processor or public
release was enabled.

The filename is a private display field only: path components, control characters and unsafe punctuation are stripped or replaced, a bounded .pdf basename is used, and legacy values are sanitized on read/export. Download attachment names remain generic. Temporary reviews do not persist or return a filename.

### Editable Resume builder draft (local only)

One explicitly saved, private structured draft per immutable account in
`resume_builder_drafts`: a bounded server-validated JSON document of editable
contact fields, selected template/purpose, target-role text, summary, ordered
sections and entries. No raw PDF, reference Resume, company/job description,
generated score, provider data, profile mutation or automatic save/upload.
Maximum 24,000 text characters and 128 KiB encoded JSON, with field and array
limits. Draft content is never automatically sent to a third party; public HTTPS
links are syntax-checked only and not fetched.

Revision compare-and-set plus a random draft incarnation ID prevent stale
overwrites and stale deletes after re-creation. A failed conflict requires
refresh and an explicit user decision. No upsert; one internal owner slot is
unique. Deletion removes the draft from the active database, not already
downloaded copies/backups. Account JSON export includes validated draft fields
and revision/date; never internal IDs or raw unrecognized data. Synthetic
erasure checks include the collection; hosted/mail/session/privacy validation
routes remain closed. Distributed erasure/backup reconciliation remain release
blockers. Drafts are separate from the primary and additional saved PDFs.

### Application Tracker lifecycle foundation (local only)

The existing private `applications` collection is extended without destructive
migration. New records have revision 1; legacy null/missing revision acts as
revision 0 without inventing old dates, priority, opportunity type or stages.
Explicit student updates record only actual status transitions (from/to/UTC
timestamp); no employer outcome or intermediate stage is inferred. Up to
100 transitions are retained; the limit rejects a further transition rather
than silently erasing history. The record stores optional type, priority,
deadline, location, source, archived flag, up to 30 tasks, 20 recruitment
rounds and optional bounded offer details. Dates/terms remain user-entered
and unknown fields are not fabricated.

Modern details edits, status changes and deletion use the returned
`expectedRevision` (0 for an old row), exact owner scope and atomic CAS with
no upsert. Stale conflicts require refresh. Legacy base-only edits/status
calls without a revision still use a server read-current CAS and preserve
omitted lifecycle fields; they cannot detect an older client-side snapshot,
so modern clients must send the revision. Old unbound compatibility remains
restricted to existing accounts. No distributed account-erasure fence.

Account export includes allowlisted lifecycle scalars and validated bounded
nested history/task/round/offer fields; no raw provider values or unknown
nested values. Account erasure already includes applications. Archive is
not deletion; explicit record deletion removes its private history/tasks/
rounds/offer from the active database, not prior exports/backups. No
automatic JSearch, employer contact, email/calendar notifications, raw
requirement/documents, immutable submitted Resume snapshots, or fabricated
hiring predictions were added in this foundation.

### Application Resume references and requirements (local only)

Selecting or confirming a Resume records owner-scoped metadata and a
version token bound to exact saved PDF bytes, account incarnation, source,
upload time and safe name. It does **not** add a PDF copy. Current selection
and student-confirmed submission are independent; replacing or clearing the
submitted metadata requires a distinct explicit action. No status change,
employer communication, automatic substitution or proof of submission is
inferred. An unavailable or changed PDF cannot be downloaded through the
reference, even if its timestamp is unchanged. Legacy PDFs without upload
time cannot be selected. All reference reads and mutations require the
verified owner; edits use the same application revision CAS. The existing
local owner Resume mutex is not a distributed transaction or erasure fence.

General application JSON does not expose reference metadata or private
version tokens. The explicit private association endpoint returns safe
metadata plus scoped current choice tokens; downloads verify the selected
slot, current revision and exact bytes on the same read. Account export
projects safe metadata and optional student-entered requirements (bounded
5000 characters), not raw PDFs, tokens, private owner IDs or inferred
provider requirements. Application/account erasure removes its metadata;
deleting a primary/additional PDF makes its prior references unavailable
rather than silently retaining the removed file. Existing backup retention
limits still apply. Both new endpoint families and requirements persistence
are disabled in the closed hosted pilot; normal synthetic tracker CRUD
remains available. No live deployment or provider was contacted.

### Expanded private application details (local only)

Opportunity specifics, saved contact notes, communication summaries, follow-up
checkmarks, explicitly recorded responses, round reflections and structured
offer terms are optional student-entered records. No external verification,
employer outreach, email sending, calendar actions, provider contact scraping,
offer prediction or take-home calculation occurs. Dates of recorded events
cannot be future dates (India); scheduled follow-ups and start/end dates can
be future. Email and HTTPS syntax, three-letter uppercase currency format
(not verified ISO membership), period/basis, decimal strings and field counts
are bounded. Existing application status is never inferred from an offer or
contact. A contact or recruitment round with a retained reference cannot be
removed until the student explicitly clears or removes that reference in the
same revision-checked edit.

New fields are unavailable in the closed synthetic hosted pilot (including
direct ordinary details/creation requests); hosted responses omit their
contents if unexpectedly present. Legacy rows default to no recorded details,
and omitted updates preserve existing values. The same application owner and
revision CAS covers every typed detail change. Account JSON export is private
and explicitly allowlists these bounded student-entered fields; it excludes
unknown nested keys, raw provider objects, owner IDs, credentials and private
Resume tokens/files. User-facing share exports should omit private contact
and communication text. Application/account erasure removes the parent
record and all of these fields; no separate collection or retention copy.

### Application organization settings

Optional private tags (up to ten distinct 40-character labels), pin status
and reminder lead days (0–30 or unset) use the same per-record owner and
revision checks. The lead time only organizes known dated tracker events
on screen; no background notifications, calendar or email actions are
created. Omitted settings preserve existing values; explicit removal
empties the tags, unpins, or clears the lead time. The existing closed
synthetic hosted tracker supports these non-document settings and still
redacts/blocks local-only contact, communication, requirement and Resume
reference data. Account export includes validated organization fields;
deleting a record removes them with it.

### Local Interview Practice sessions

The new reviewed practice bank is authored educational content, not real
employer questions. Private sessions store a bounded versioned question-ID
list, independent selected context labels and verified own record references,
answers, explicit self-review, bookmarks/notes and current progress. No raw
resume/project/requirements are copied; a reference retained in history is
not proof of current availability or an immutable PDF snapshot. Objective
results use only the server's authored keys; written answers are never
scored by the app. Simulation withholds objective result/key from session
views and account export until explicit completion. This is a practice aid,
not a proctored examination; public learning prompts are independently
available. A later bank version cannot silently change older questions.

The application uses a fixed 12-session per-account slot cap, at most 20
questions and 64KiB serialized state per session. Revision CAS and account
incarnation checks guard updates/deletes; new records require exact owner
binding and never adopt legacy unbound data. Account export explicitly
decodes bounded typed session data and never returns raw storage JSON,
internal slot, owner ID or answer key. Owner's explicit deletion removes
the active record; account erasure includes the collection. Existing
single-process erasure guard is not a multi-instance production fence,
and backup/export copies have their own retention limits. Hosted synthetic
pilot permits public practice bank only, not private session persistence.
Browser-only practice is not durable history. No external AI, API, grading
service, notifications, employer contact or real deployment added.

### Local optional external Copilot AI

Default off. Only one reviewed GroqCloud chat-completions adapter, model
allowlist and server-owned versioned schema, no tools/browser/code execution,
no redirects, no automatic model lookup, no fallback provider or retry.
An operator must separately verify current Free (no billing) account,
dedicated organization capacity/no competing callers, actual quotas and
compatible window safety, applicable terms/age and zero-data-retention
settings. A configuration attestation is not provider-account verification;
if any real condition changes, disable immediately. Real-student/hosted and
validation-only release modes cannot generate. The student must confirm
adult status and consent to each exact, short-lived server preview. The
bounded question may still contain identifiers not detectable by simple
pattern checks; users must not include personal/confidential material.
Only optional recognized stage/role/self-reported known skills, goal and
weekly availability are sent; raw profile, Resume, project, application or
interview records are not sent or retained as prompts. No automatic memory.

Ten fixed private result/fingerprint slots bound storage. Saved validated
answer and safe generation metadata survive refresh; no raw question,
complete prompt/context, provider transcripts, API keys or tool outputs
are stored. User may delete ordinary records, and account erasure includes
the collection. Unknown or crash-interrupted requests are never automatically
reclaimed/retried: explicit delete removes content but retains minimal
noncontent dedup metadata until account erase; tombstones may consume the
finite slot capacity. No timed TTL for saved results is claimed. Ordinary
result deletion clears the retained operation history; idempotency is
bounded to retained records, not exactly-once after explicit deletion.
Owner account export includes only validated saved output and selected
metadata, not fingerprints/operation IDs/hidden tombstones. The operational
global quota and pseudonymous TTL-bounded per-user allowance are not
personalized response archives.

Before a provider call the actual unique compound owner/fingerprint index
and existing auth-rate-window TTL index must be observed. Atomic durable
global request/day/month reservations charge conservative token bounds
before sending; no refunds. A global pending ID prevents process crashes
or ambiguous completion from automatically reopening the outbound path.
Operator review must explicitly reverify actual capacity before unblocking.
These controls do not prove production multi-instance erasure, live free
account availability or legal compliance. Provider settings, data locations,
terms and billing must be verified in the dedicated console. No provider
request, real key, production data or paid service was used in this build.

#### Explicit AI answer continuation and feature guidance (v2)

One selected own saved response may be referenced by exact result ID and
revision together with a student-confirmed bounded summary. The exact
outgoing preview shows at most 400 characters of the prior successful
answer, whether the excerpt was truncated, its historical feature, and
the student's summary. No prior question or automatic conversation history
is retained/sent. Changed/deleted/foreign prior results require a new
preview; in-progress results cannot be selected. The six reviewed feature
adapters are Copilot, Skill Gap, Roadmap, Home, Interview and Tracker.
Feature context is a separate explicit choice. Selected Interview/Tracker
records require exact own ID/revision and send only reviewed counts/status
facts. Scope IDs/revisions bind the local fingerprint, never the outgoing
payload. Profile-derived skill gap and roadmap do not use stale exploring
role labels. Unavailable evidence is not assumed zero; no private names,
raw resumes/source/project/requirements, written interview answers,
employer communications, URLs or credentials are forwarded. Resume and
Project external document adapters remain deferred.

Current v2 fingerprints canonically bind feature/model/prompt, language,
exact preview and selected local identities/revisions; v1 result history
remains readable/deletable/exportable and old v1 calls retain their original
fingerprint. The same explicit consent, unique owner/fingerprint index,
durable pending quota, bounded storage/delete and operator Free/ZDR/terms
verification apply. This provides selected-answer continuity, not a claim
of automatic persistent conversation threads or live external validation.
