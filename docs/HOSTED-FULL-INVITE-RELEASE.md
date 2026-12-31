# Full invite-only CareerOS workspace — release candidate, not enrollment authorization

A separate, explicit `hosted-invite-full` release candidate for 1–5 personally invited adult classmates for at most 72 hours. Default disabled. It is **not** the old closed synthetic pilot and does not enlarge the existing restricted `/beta` mode. Ordinary local, closed hosted, narrow beta and operator validation modes remain independently gated. Do not expose real students until the applicable release evidence is complete and the owner approves deployment/enrollment. No public signup and no open-ended production availability.

## Working scope and intentional boundaries

The full native CareerOS shell is reused: sign-in, invitation registration, real-inbox verification/recovery, Home/Copilot local guidance & saved plans, Career Explorer and saved records, Skill Gap, Roadmap/Resources, Project Intelligence with own private project records and deterministic guidance, own Resume portfolio/review/builder/refinement, manual opportunity analysis, Application Tracker including owned resume references/details, Interview & Placement practice, professional records, progress snapshots, notifications and private Help & Feedback, My Profile and Settings. No unsupported grade, live company inference or guaranteed job outcome. Notifications are in-app when visited, not background push/email; feedback is private and not automatically delivered to an operator.

**External provider features still disabled:** Groq conversation/AI enhancements, GitHub evidence retrieval and live JSearch Jobs/Internships are separate future opt-ins; no phantom results, automatic search, or hidden provider calls. Ordinary deterministic alternatives remain useful. This is the complete reviewed **local/deterministic** workspace, not the final live-provider product.

Own private PDF upload requires affirmative ownership consent on each upload (`X-CareerOS-Own-Resume: true` plus authenticated owner/CSRF). Attestation is not identity proof. PDF bytes and extracted text remain owner-private in dedicated Atlas; parser size/page and concurrency limits remain. The original uploaded PDF is never rewritten; exact saved record/portfolio review and editable-saved extraction are supported. Full mode uses private authorized downloads rather than hosted blob preview; no raw temporary other-person/samples/third-party PDF or uploaded requirement/reference document processing. Paste only requirements you are allowed to use. Student ID and phone are not required/accepted in profile (student-controlled own resume contact details are allowed). Do not upload other people's documents, confidential recruiter/third-party data or credentials. No file contents/communications are sent externally. Review processor/privacy requirements before allowing any real data.

Project/app creation capped durably at 50/100 attempts per owner (including failed insert reservations, no refunds), bounded lists, exact immutable owner. Existing resume portfolio 3 additional PDF slots, interview practice bounded 12 etc. Parent delivery does not imply free tier can handle production load. Private aid records support export; raw PDF bytes are downloaded separately. Password-confirmed withdrawal immediately disables the exact account and invalidates future sessions. Quiesced, separately authorized exact-owner removal and backup reconciliation are documented in `HOSTED-FULL-INVITE-DATA-LIFECYCLE.md`; no unsafe runtime erase switch.

## Required actual release evidence (do not set attestations to bypass)

1. Separate actual hosted Brevo auth-only validation: genuine receipt, verification/login, reset receipt, old password denied, new password accepted. Only approved owner inbox. Quiesce and reconcile quota, actual Free/no-billing/sender and privacy controls. Previous mocked tests are not email receipt.
2. Explicit owner acceptance of full data scope, invitation-only adult cohort, public support/privacy contact, retention/withdrawal handling, processors Render/Atlas/Brevo, no public launch, no spend. Confirm students individually understand notice and own-data restrictions. Review applicable legal/processor obligations; no compliance claim.
3. Actual version-matched full synthetic data drill on supported Mongo major/version: full owner export/withdrawal, private PDF bytes and references, all 17 private child collections, encrypted backup/new-empty restore, exact-owner deletion and surviving other account, retained invitation tombstones and monotonic ledger. The previous restricted beta drill is not full coverage. Operator manual deletion and recovery plan must be practiced and agreed. Never run deletion against actual students simply to test. Local Mongo7 compatibility is not Mongo8/Atlas release evidence; exact Atlas-backed operation remains to be reviewed.
4. Free-only separate temporary service, enough remaining shared hours/build/bandwidth and storage, verified actual JDK17 package/index preflight, no automatic deploy or keepalive. Original pilot remains untouched. No real student records copied from staging or previous validation modes. Application HTTP full mode denies until startup actually observes essential indexes, known bounded collections, invited current-window account metadata and copied preseeded mail ledger. Public `/healthz` is liveness only. Require `CAREEROS_FULL_INVITE_PREFLIGHT_OK`, check expiry and actual route capability. Do not admit real users just because health or mocked tests pass.
5. Full actual synthetic hosted smoke (native UI invitation/login, own uploads with only fictional user-supplied PDF, each reviewed feature's create/edit/delete, owner isolation, export and withdrawal, offline provider gates, session expiry/free cold start) on isolated database before real enrollment. An actual production legal/security/reliability review remains outside this small feedback candidate.

## Runtime settings (ONLY after operator gates, never in Git/chat)

Use dedicated database `careeros_hosted_full_smoke` or exact prefix `careeros_hosted_full_` plus 3–17 lowercase letters/digits/underscore (max38 ASCII bytes). Atlas least-privilege DB-specific readWrite identity, restrict cluster/outbound Render CIDRs, no broad admin or 0.0.0.0/0. Exact TLS SRV URI with `tls=true&w=majority&timeoutMS=5000&serverSelectionTimeoutMS=5000&connectTimeoutMS=5000&socketTimeoutMS=5000&maxPoolSize=8&minPoolSize=0`; no separate legacy URI/DB overrides. Required unique users.email, student_profiles.email, resumes.email, skill_gap_analysis.email, account_tokens.digest and TTL zero account_tokens.expiresAt/auth_rate_windows.expiresAt. Preseed authoritative quota rows (below). Do not import old real/synthetic accounts. Full privacy version `full-v1`, previous restricted beta consent cannot be reused. Invitations are high-entropy one-use email-bound SHA256 digests; same consumed invitation/account cannot be recreated after withdrawal or reset. No raw token in URL/source/logs. See existing `HOSTED-INVITE-BETA.md` for secure CSPRNG and actual mail ledger handover steps; these remain shared under `CAREEROS_BETA_*` configuration, despite distinct full release mode.

    SPRING_PROFILES_ACTIVE=hosted-pilot,hosted-invite-full
    CAREEROS_RELEASE_MODE=hosted-invite-full
    CAREEROS_HOSTED_PILOT_ENABLED=true
    CAREEROS_HOSTED_PILOT_ORIGIN=https://<exact dedicated service>.onrender.com
    CAREEROS_HOSTED_PILOT_EMAILS=
    CAREEROS_HOSTED_SYNTHETIC_ACK=false
    CAREEROS_BETA_ENABLED=false
    CAREEROS_FULL_INVITE_ENABLED=true
    CAREEROS_FULL_INVITE_PRIVACY_REVIEW_ACK=true
    CAREEROS_FULL_INVITE_FULL_DATA_DRILL_ACK=true
    CAREEROS_FULL_INVITE_DETERMINISTIC_FEATURES_ACK=true
    CAREEROS_FULL_INVITE_HOSTED_EMAIL_DRILL_ACK=true
    CAREEROS_FULL_INVITE_OPERATOR_RETENTION_ACK=true
    CAREEROS_OPS_ADMISSION_ENABLED=true
    CAREEROS_OPS_PREFLIGHT_ON_START=true
    CAREEROS_OPS_MAX_INFLIGHT=4
    CAREEROS_OPS_NEW_CSRF_SESSIONS_PER_MINUTE=20
    CAREEROS_AUTH_ALLOW_UNVERIFIED_LOCAL=false
    CAREEROS_AUTH_MAILPIT_ENABLED=false
    CAREEROS_PRIVACY_SINGLE_INSTANCE_ERASE=false
    CAREEROS_MAIL_VALIDATION_ENABLED=false
    CAREEROS_AI_ENABLED=false
    JSEARCH_FREE_PLAN_CONFIRMED=false

Full mode shares already-reviewed invitation and Brevo quota declarations, all mandatory: `CAREEROS_BETA_STARTS_AT`, `_EXPIRES_AT` fixed UTC within at most72h and same epoch-aligned 30-day period; `_INVITES` exact ≤5 approved actual lowercase email=unique64hex digest; `_CONTACT`, `_OPERATOR_ACK`, `_ADULTS_ONLY_ACK`, `_PRIVACY_OPS_ACK`, `_BACKUP_DRILL_ACK`, `_MAIL_FREE_PLAN_ACK`, `_MAIL_VERIFIED_SENDER_ACK`, `_MAIL_PRIVACY_SETTINGS_ACK`, `_MAIL_EXCLUSIVE_RUNTIME_ACK`, `_MAIL_LEDGER_HANDOVER_ACK`, `_MAIL_SENDER`, `_MAIL_API_KEY`. Retain exact existing mail handover variables `_LEDGER_STARTS_AT`, `_LEDGER_PERIOD_START`, `_LEDGER_DAILY_COUNT`, `_LEDGER_PERIOD_COUNT`, `_LEDGER_MAX_ADDITIONAL_ATTEMPTS`. Actual preseed typed daily/period rows and subsequent dates; shared absolute 20/day, 200/epoch-30-day with max20 extra per whole invite window; account verification and reset each consume an attempt, including failed dispatch. Stop other Brevo runtimes, no refunds/reset/retries on unknown, no overlap, reconcile counts back before resuming. Disable unused keys/flags. Platform `RENDER_EXTERNAL_URL` must exactly match configured HTTPS. Keep default secure cookies/session and no forwarded trust. Old modes unchanged. At close/expiry suspend, reconcile ledger, revoke access, arrange approved active records removal within 7 days and separate processor/backups per agreed retention; no promise of instantaneous physical erasure.

## Separate live-provider stage toward full product

User asked for actual GitHub, JSearch and Groq eventually. Do not simply enable existing local flags on this candidate; current full policy rejects AI/JSearch enabled even with otherwise valid flags. The next release increment must use a **distinct per-provider** server-side capability and actual verified operator/provider evidence, not one blanket hosted exception:
- GitHub: fixed HTTPS official public repository API, only explicit reviewed user-authorized public repo, no private repos/credentials, safe bounded source/README restrictions, existing 12 HTTP/hour ledger plus durable 403/429 blocking across restarts, separate time-boxed shared quota authority. No raw code retention or execution.
- JSearch: exact curated generic role and city query only; no student profile/JD/Resume/organization-person context, user explicit search; actual free plan and current cycle quota/floor, no overages/retries, no raw listing storage unless rights verified; separate provider description consent/terms.
- Groq: actual verified Free/no billing limits and ZDR/provider terms, adult explicit exact context preview/consent before each dispatch, initially context-free and then separately reviewed minimized context, never raw Resume or another person's data, no external autonomous actions; same immutable model/version/cache, durable per-user/global quota and unknown/429 handling with verified cross-day continuity. No automatic generation or paid fallback. Any persisted AI result/thread must be explicitly added to full data inventory/export/deletion scope and actual drills before release.

The actual isolated hosted validation console is the supported current external smoke (`HOSTED-PILOT-PREP.md` and prior hosted validation guide); it uses fictional fixtures, never real student data. A successful provider fixture verifies transport, not privacy rights, production safety or general output quality. Provider activation requires separate source/testing and owner decision. Keep full flags off until approved.
