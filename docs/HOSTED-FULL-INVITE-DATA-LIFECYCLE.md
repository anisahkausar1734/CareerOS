# Full invite-only data lifecycle: operator readiness, not automated erasure

This is an expanded, private, adult-only, time-limited candidate, not public production or a legal-compliance certification. The separate namespace is `careeros_hosted_full_[a-z0-9_]{3,17}`, exact consent version `full-v1`, new verified STUDENT accounts only (immutable ObjectId, ownershipSchema 1). Never reuse restricted beta or ordinary staging databases. Never run synthetic erasure mode against this database.

## Exact inventory and evidence

All reviewed private child collections use **both** normalized `email` and string `ownerAccountId` equal to the immutable user ObjectId hex, except account_tokens uses string `accountId`. Do not query, delete or migrate by email alone.

| Collection | Stored data requiring deletion for the withdrawing owner |
| --- | --- |
| student_profiles | academic details, declared skills, optional personal contact and identifiers, progress flags |
| resumes | primary PDF bytes, extracted text, filename and upload metadata |
| resume_portfolio | up to three extra PDFs, extracted text, filename, label and record metadata |
| resume_builder_drafts | structured private draft/contact/education/projects and achievements |
| skill_gap_analysis | saved role and skill-gap report |
| local_roadmap_completions | role-scoped self-reported milestone checks |
| projects | project metadata, URLs, student contribution and embedded review observations |
| applications | roles/employers, private notes/tasks/rounds/requirements/contacts/communications/offers, selected/submitted Resume references |
| interview_practice_sessions | bounded private sessions, self-review and objective response evidence, selected source references |
| career_ai_copilot_results | up to ten owner-bound fixed slots, retained context-free AI reply and result metadata; hidden/failure tombstones also erased, no raw question/provider transcript or prompt stored |
| career_guided_plans | bounded plans and tasks |
| career_progress_snapshots | dated aggregate snapshots |
| career_explorer_saved | saved pathways, preference IDs and reflections |
| professional_records | certificates and achievements |
| help_feedback_logs | private unsent help log, not delivery to support |
| career_notification_state | reminder preferences and read/archive markers |
| beta_owned_creation_limits | exact owner-bound lifetime project/application creation counters, no content; no refund during active account |
| account_tokens | digest and expiry only; owner field is accountId, not ownerAccountId |
| users | exact pending incarnation, consent, and credentials; remove last |

No GridFS, independent file-store integration or uploaded document vendor is authorized under this candidate. The two PDF collections contain bytes directly; deleting one does not delete the other or independent Tracker/Interview references. Those same-owner references go with their enclosing record during full account erasure.

Six old email-only collections (`resume_analysis,resume_refinements,ats_analysis,roadmaps,career_insights,interview_sessions`) must be **empty**. Their legacy data cannot safely be attributed to this incarnation. The unsupported AI thread/continuity collection (`career_ai_conversations`) and old raw/cache collections `repository_evidence`, `repository_evidence_cache` must also be empty in this isolated candidate. Explicit GitHub static evidence is stored only in the owner's validated project observations, and provider searches do not persist provider descriptions/source material. JSearch cached listings are ephemeral; the student's explicitly saved tracker metadata remains private. Any nonempty unexpected collection, unknown collection even empty, unbound child, differing owner/email, malformed account, excessive count or duplicate singleton stops the plan. Never resolve such a blocker by silently changing ownership or dropping data.

Provider usage is global, **not** an owner record. Preserve `jsearch_request_budget` (maximum 400 UTC-day counters of 0–5, plus one verified 27–32 day billing interval counter 0–200, boolean blocked and optional paired pendingId UUID/pendingAt BSON Date inside the interval; day rows contain only ID/count), `github_evidence_request_budget` (max 1,000 canonical UTC hour rows, count 0–12 and explicit boolean blocked plus paired optional UUID/timestamp pre-call reservation), and `career_ai_quota` (max one fixed groq-copilot-v1 revision, UTC day/month, bounded daily/monthly request/token counters, 90-second spacing, next allowed time and optional pending/blocked timestamps). The read-only driver checks exact known keys and BSON-compatible types; no owner, provider description, listing, source, question, key, transcript or arbitrary unknown payload is allowed in these ledgers. A historical row missing newly required blocked state is a refusal to reconcile manually against actual provider state, not an opportunity to reset or infer zero. Bounds are inventory safety ceilings, not provider plan allowances. Provider preflight separately verifies active time windows, current attested floor, budget, blocking and pending reservation status; the inventory alone does not authorize a dispatch. No refunds, rollbacks or quota resets on account deletion, restore or migration.

Keep `beta_invitation_claims` (hashed tombstones) until invitation authority permanently ends; keep `auth_rate_windows` for monotonic security/mail quota accounting and TTL. Reviewed nonpersonal seed data in `learning_resources,learning_videos,project_blueprints` is shared, not owner-deleted. The inventory checks counts, not seed content; operator must independently ensure those collections hold only approved nonpersonal materials. Any real provider logs or prior vendor data are separate retention matters.

## Student actions and honest export

`GET /api/privacy/export` returns `careeros-full-data.json` for the exact active, verified, full-v1 owner: existing reviewed explicit field projections including invite/adult consent. It rechecks active account/version after child reads and includes only current immutable owner-bound records. It is a bounded selected JSON export, not a full BSON backup: passwords, owner/security identifiers, token digests, raw bytes, caches, disabled historical features, global quota ledgers, third-party provider and backup copies are omitted. Context-free AI reply export uses the existing typed answer projection and safe result metadata only; hidden/no-answer tombstones are excluded from this selected export but remain included in the operator erasure inventory. Conversation persistence remains unsupported. Download the primary and portfolio PDF files separately from their existing private account routes. Export may refuse if data exceeds the bounded size; operator must support a separate safe scoped access procedure, not hand over other users' backup.

Withdrawal marks this exact active account inactive, deletionPending=true and increments authVersion. Old sessions are refused and account token removal is best effort. This is not erasure. A separate operator must complete the pending request, respond accurately to the student, and keep an independent restricted withdrawal/backup-restoration ledger. No background deletion, raw identifying logs or destructive runtime flag.

## Read-only inventory: dry run first

Prerequisites: authorized operator, separately provisioned Mongo database **read-only** credential limited to the exact full DB, Node installed, backend test dependencies. Keep connection URI and pending owner ID/revision privately in environment variables; do not commit or share. The driver bridge is test-source only, refuses external destinations other than configured Atlas SRV with TLS and bounded timeout options; no delete/write API.

Set `CAREEROS_FULL_INVENTORY_OPERATOR=READ_ONLY_AUTHORIZED_FULL_INVENTORY`, `CAREEROS_FULL_INVENTORY_URI` (exact database path, tls=true, timeoutMS=5000, serverSelectionTimeoutMS=5000, connectTimeoutMS=5000, socketTimeoutMS=5000), `CAREEROS_FULL_EXPECTED_DB`, `CAREEROS_FULL_PENDING_OWNER` (24 lower-case hex), and `CAREEROS_FULL_PENDING_VERSION` (fresh actual revision). Leave maintenance unset for ordinary dry run. From backend:

    .\mvnw.cmd -Dtest=HostedFullInventoryOperatorTest test

Only aggregate counts and eligibility are returned. A refusal is a blocker, not permission to bypass the checks. Do not run this optional operator test as part of a normal automated build. The planner can be checked using synthetic fixtures from repository root:

    node --test scripts/test_hosted_full_cleanup_plan.cjs

## Quiesced manual removal, separately authorized

1. Confirm the request against the pending current immutable account and its consent version; preserve an independent private request ledger. Stop the application, revoke all app/writer credentials or enforce actual write suspension, drain in-flight requests, verify zero writers; do **not** rely on a UI button or mere attestation.
2. Complete encrypted/checksummed backup and new-empty **synthetic** restore drill under restricted access. Recheck exact target DB and fresh pending revision. Only after these checks set `CAREEROS_FULL_MAINTENANCE=APP_STOPPED_WRITERS_REVOKED_BACKUP_VERIFIED` and rerun the read-only inventory. It must report manualDeletionEligible=true and exact expected counts.
3. Only a separately authorized operator with temporary exact-DB write access may execute scoped removals. Use a fixed collection allowlist from this document; remove child rows by exact normalized email AND immutable ID string, token rows by email AND accountId. Use the current plan's counts; verify acknowledged result and count=0 for each child. Remove token records first, references and dependent private records next, then PDF/draft/profile/project evidence and other scoped children. Do not remove shared seed data, claim tombstones, global provider quota ledgers and security/mail rate windows, or any other account.
4. Remove the user row **last** only after all children are verified zero, using exact BSON ObjectId, normalized email, `ownershipSchema=1,isActive=false,deletionPending=true,authVersion=<exact pending revision>,betaPrivacyVersion=full-v1`. Verify exactly one acknowledged deletion and zero scoped remnants. A partial failure leaves the pending inactive row; stop, record aggregate progress and re-inventory. Never use email-only deletion, collection drop, broad database deletion, raw collection dumps into chat, or automated account reactivation.
5. Independently verify all other synthetic accounts remain untouched; reconcile the restricted withdrawal ledger, close or report outstanding copies accurately; writer access only resumes after review.

This candidate intentionally ships no destructive full-database script. A successful synthetic action is not evidence of actual operator backup/restore/deletion readiness.

## Backup, restore and retained copies

Atlas Free managed backup may require billing setup, which is not authorized. Use supported MongoDB Database Tools and a compatible disposable server for a private manual BSON archive during quiescence, encrypt with separately controlled key, checksum, minimum-access storage, and defined expiration policy. Restore only into a NEW empty synthetic namespace; compare counts and required indexes, check exact owner isolation, PDF and structured reference integrity. Never restore a full private database over an active service. A restore resurrects old account state and token digests: before any application connection, delete/revoke old tokens and invalidate sessions, reconcile the independent withdrawal ledger (never re-enable withdrawn owners), preserve claimed invitation tombstone history and monotonic security/mail/provider quota accounting, including blocked/pending reservation state, ensure no deleted data reappears. Practice and record an actual drill before inviting real students. Existing provider mail logs/backups cannot be claimed removed merely because live Mongo rows are gone. Establish operator/support contact, retention schedule, deletion procedure and processor/legal review; no guarantee of public-production compliance, background erasure or free-tier uptime is made.

Primary references: [MongoDB mongodump](https://www.mongodb.com/docs/database-tools/mongodump/), [mongorestore](https://www.mongodb.com/docs/database-tools/mongorestore/), [Atlas free limitations](https://www.mongodb.com/docs/atlas/reference/free-shared-limitations/), [free-cluster backup](https://www.mongodb.com/docs/atlas/backup/cloud-backup/free-cluster-backup/). Verify current limits and actual free account before operation.


## Provider release caveat

Even a successful inventory over correctly typed provider ledgers is not evidence that actual free-tier usage is known. Restore must preserve the greater verified real provider usage and durable charges, reconcile pending/blocked requests before re-enabling, and never erase a pending/blocked state just to restart. Actual provider account exclusivity, cost/limits, privacy terms, explicit consent and no automatic paid fallback are independently required. Disable provider dispatch before backup, maintenance, restore or unresolved ledger discrepancy; do not copy provider descriptions, private prompt material, secrets or raw repository data into maintenance logs. No provider traffic or actual database read/write was performed in the synthetic test suite.
