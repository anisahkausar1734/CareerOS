# CareerOS – restricted invite-only feedback beta (candidate, NOT production authorization)

This is a separate, at-most-72-hour adult-only feedback workspace for 1–5 approved invited adults; intended first cohort 3–5 classmates. Do not use existing synthetic, staging, temporary integration or mail-validation account data. It does not enable public registration or the full product. All existing release modes remain as before. The new code must stay disabled until the operator completes the actual gates below and the user approves the limited scope.

## Limited working features
- Exact email-bound one-use private invitation, owned email verification and password recovery. Adult and versioned privacy consent recorded; no invite list, token or password exposed in URL, source, browser storage or logs. Generic nickname "Beta student"; low-data profile, declared skills, academic stage/target/goal/time only.
- Deterministic skill comparison, roadmap and checked milestones, curated learning resources, static Explorer and two fixed local Copilot prompts. Guidance is not verified capability, job readiness or employer decisions.
- Own data export/correction; password-confirmed withdrawal disables account and new authenticated requests immediately. Withdrawal is not physical deletion. Offline, separately approved quiesced exact-owner deletion, retention and backup reconciliation procedure in HOSTED-INVITE-BETA-DATA-LIFECYCLE.md. In-flight previously admitted requests may finish; operator stops all writers before deletion.
- No document/Resume uploads, project source, actual other-person data, recruiter communications, external AI, live job/internship lookup, GitHub API, profile phone/institution/studentID/social identifiers, persistent Explorer shortlist or arbitrary free-text Copilot. Other feature routes closed on server, not just UI.
- Render hosts beta, Atlas stores private records, Brevo receives necessary recipient/code only. Operator commits active beta data removal within 7 days of close; separate quota/tombstone and backup/mail metadata retention. Contact shown publicly before enrollment: use only a support address expressly approved for that display. Free hosting sleeps, cold start/session loss; no SLA or production assurance.

## Gates before REAL classmate enrollment
1. Complete actual isolated hosted auth-only Brevo test with the owner's approved inbox: verify actual receipt, confirm ownership/login, reset actual receipt, old password denied; no other features/recipients. Free/no-billing and verified sender/privacy settings checked. Suspend and reconcile mail counts. Mock 201 is not email receipt.
2. User approves scope, 18+ participants, private invitation channel, privacy contact/notice, retention/support/deletion handling. Obtain participants’ informed acceptance individually; no public invitation. Review applicable Indian data protection obligations and provider terms (not a compliance claim): https://www.meity.gov.in/static/uploads/2025/11/c56ceae6c383460ca69577428d36828b.pdf and https://www.meity.gov.in/static/uploads/2025/11/53450e6e5dc0bfa85ebd78686cadad39.pdf .
3. Demonstrate actual isolated synthetic beta authorization, cross-owner denial, invite replay/expiry/recovery, own export/withdrawal, account revocation; perform actual quiesced deletion and encrypted disposable backup/restore drill described in lifecycle runbook. Offline tests are not Mongo/restore evidence. Do not enable if unable.
4. Separate temporary Free service, reviewed exact commit, no payment or overage. Recheck shared 750h/build/bandwidth (https://render.com/docs/free); auto-deploy off, no keepalive. Verify actual JDK17 package and preflight. Preserve existing closed pilot. Invite only after all gates reviewed and approved.

## Source apply/test locally
Exact predecessor 0fa39f65ffebcf99354a2ea408887b0dc6d44947. Patch CareerOS-InviteBetaCore-incremental.patch; in fresh PowerShell, stopped backend, no real provider credentials/config in test process:

    cd "$HOME\CareerOS-staging"
    $p="$HOME\Downloads\CareerOS-InviteBetaCore-incremental.patch"
    git apply --check $p
    if ($LASTEXITCODE -ne 0) { throw "Stop: exact beta predecessor required" }
    git apply $p
    git diff --check
    cd backend
    .\mvnw.cmd test "-Dtest=HostedBetaPolicyTest,HostedBetaWorkflowMvcTest,HostedBetaAccountServiceTest,HostedBetaDataLifecycleTest,HostedBetaMailLedgerTest,HostedValidationPolicyTest,HostedPilotPolicyTest,HostedIntegrationValidationMvcTest,HostedMailValidationWorkflowMvcTest,MailValidationWorkflowMvcTest,MailValidationPolicyTest,AuthRateStoreReadinessTest,BrevoMailTransportTest,CentralAiProtocolTest,CentralAiServiceTest"
    .\mvnw.cmd "-DskipTests" package
    $j=@(Get-ChildItem .\target\careeros-backend-*.jar -File)
    if ($LASTEXITCODE -ne 0 -or $j.Count -ne 1) { throw "Package failed" }
    if(-not ((& jar tf $j[0].FullName) -contains 'BOOT-INF/classes/interview-practice-bank.json')) { throw "JAR resource missing" }
    cd ..\frontend
    node --test (Get-ChildItem .\tests\*.test.js | ForEach-Object { $_.FullName })
    npm.cmd run build
    cd ..
    node --test scripts/test_hosted_beta_cleanup_plan.cjs

## Dedicated storage, invite secrets, release settings
New empty dedicated DB careeros_hosted_beta_smoke (prefix 21 ASCII bytes + suffix 3–17 lowercase letters/digits/underscore, max38). TLS Atlas SRV URI scoped to least-privilege database-specific readWrite user, exact cluster and Render outbound CIDRs, never 0.0.0.0/0. Include tls=true&w=majority&timeoutMS=5000&serverSelectionTimeoutMS=5000&connectTimeoutMS=5000&socketTimeoutMS=5000&maxPoolSize=8&minPoolSize=0 (no duplicate options). Do not use prior real/synthetic records. Prepare normal essential unique/TTL indexes (users.email, student_profiles.email, resumes.email, skill_gap_analysis.email, account_tokens.digest unique; account_tokens.expiresAt and auth_rate_windows.expiresAt TTL zero); mandatory metadata preflight. No paid backups: see lifecycle runbook.

Each personally approved email gets a unique random 32-byte token (64 lowercase hex); never choose a weak secret:

    $b=New-Object byte[] 32
    $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($b)
    $token=-join ($b | ForEach-Object {$_.ToString('x2')})
    $sha=[Security.Cryptography.SHA256]::Create()
    $digest=-join ($sha.ComputeHash([Text.Encoding]::ASCII.GetBytes($token)) | ForEach-Object {$_.ToString('x2')})
    $digest

Only digest in runtime config, email=digest pairs comma-separated. Raw token privately delivered to exact intended owner only after all gates, never in URLs/chat/screenshot/persistent browser. App reserves unique immutable email-bound claim containing hashed recipient and invite digest; exact replay or rotated token for the same recipient in same DB cannot create another account. A failed/ambiguous claim remains consumed; no auto retry or claim deletion shortcut. Current consent must be within the beta start/end time. An older beta account cannot serve as current invitation.

Use these runtime variables only after real gates, with actual assigned HTTPS Render URL. New mode never shares old app database. Do not mix with hosted-validation, mail-validation, session-validation or production:

    SPRING_PROFILES_ACTIVE=hosted-pilot,hosted-invite-beta
    CAREEROS_RELEASE_MODE=hosted-invite-beta
    CAREEROS_HOSTED_PILOT_ENABLED=true
    CAREEROS_HOSTED_PILOT_ORIGIN=https://<exact beta service>.onrender.com
    CAREEROS_HOSTED_PILOT_EMAILS=
    CAREEROS_HOSTED_SYNTHETIC_ACK=false
    MONGODB_URI=<private dedicated TLS majority URI>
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
    CAREEROS_BETA_ENABLED=true
    CAREEROS_BETA_STARTS_AT=<fixed UTC ISO>
    CAREEROS_BETA_EXPIRES_AT=<later <=72h, same fixed 30-day budget period>
    CAREEROS_BETA_INVITES=<email=digest,... secret runtime only>
    CAREEROS_BETA_CONTACT=<approved public support email>
    CAREEROS_BETA_OPERATOR_ACK=true
    CAREEROS_BETA_ADULTS_ONLY_ACK=true
    CAREEROS_BETA_PRIVACY_OPS_ACK=true
    CAREEROS_BETA_BACKUP_DRILL_ACK=true
    CAREEROS_BETA_MAIL_FREE_PLAN_ACK=true
    CAREEROS_BETA_MAIL_VERIFIED_SENDER_ACK=true
    CAREEROS_BETA_MAIL_PRIVACY_SETTINGS_ACK=true
    CAREEROS_BETA_MAIL_EXCLUSIVE_RUNTIME_ACK=true
    CAREEROS_BETA_MAIL_LEDGER_HANDOVER_ACK=true
    CAREEROS_BETA_MAIL_SENDER=<verified sender>
    CAREEROS_BETA_MAIL_API_KEY=<restricted transactional key>

RENDER_EXTERNAL_URL platform; exact origin/host, host-only Secure HttpOnly SameSite=Lax cookie and CSRF, no forwarded header trust. Keep /healthz for health check. All unused keys absent. Attestations are operator declarations, not proof. Do not set true to bypass incomplete tests.

## Durable email quota transfer
Stop ALL prior Brevo-enabled runtimes first, verify account usage, no queued/ambiguous mail, actual Free/no billing and sender/privacy. One provider-enabled caller at a time. Copy ONLY previous global mail quota BSON rows from authoritative source; preserve exact counts, expiry, IDs, no raw user records. App requires preseed, refuses missing/malformed rows; no global mail upsert/reset. Keys SHA256('mail-brevo-global-daily|<UTC epoch day start>|86400') and SHA256('mail-brevo-global-period|<epoch 30-day bucket start>|2592000'); expiresAt BSON Date bucket start+length+3600, integer count. Seed zero only independently verified absent. Initial day + period copied; preseed subsequent UTC-day buckets within <=72h (max3 additional days) at startup after checking prior absence, never overwrite old. Period is epoch-aligned 30 days, not calendar month.

    CAREEROS_BETA_LEDGER_STARTS_AT=<exact same Instant as CAREEROS_BETA_STARTS_AT>
    CAREEROS_BETA_LEDGER_PERIOD_START=<epoch 2592000-second floor UTC>
    CAREEROS_BETA_LEDGER_DAILY_COUNT=<actual charged initial day count>
    CAREEROS_BETA_LEDGER_PERIOD_COUNT=<actual charged period count>
    CAREEROS_BETA_LEDGER_MAX_ADDITIONAL_ATTEMPTS=<1..20, smallest approved>

Existing 20/day and 200/period absolute limits plus <=20 additional mail attempts across whole beta, >70s headroom before expiry; failed attempts charged. Confirm provider current Free limit and no queue/unknown; https://help.brevo.com/hc/en-us/articles/208580669-FAQs-What-are-the-limits-of-the-Free-plan . Public recovery requests could exhaust capped budget if invitation address is known; no DoS-proof claim. Stop if mismatch, ambiguous send/delivery, rate limit, expiry or exclusive handover uncertain. No retries/refunds/reset. Before any other caller resumes, suspend old runtime, verify settled state and reconcile every charged quota row back to authoritative source, preserve increases and any block/uncertainty, never restore a stale counter. If rollover/conflict, stop for explicit operator reconciliation.

## Actual close/recovery
After successful preflight and user approval, initial narrow UI lives at /beta. Keep original pilot untouched. No automatic provider call. Do not invite until hosted mail + privacy lifecycle + actual isolated synthetic feature checks proven. At expiry all beta routes deny (health remains liveness), suspend, revoke key/DB user after authorized reconciliation, and complete agreed active-data removal within 7 days. Early withdrawal immediate disable, no physical erase guarantee; operator quiesces every writer before exact owner-bound removal. Preserve claims through authority window, ensure restored backups cannot resurrect withdrawn accounts, tokens, invitations or reduce counters. No paid backup, no live restore. Detailed lifecycle guide is required.

Official references: https://render.com/docs/free , https://render.com/docs/outbound-ip-addresses , https://www.mongodb.com/docs/atlas/backup/cloud-backup/free-cluster-backup/ (optional paid subscription, do not activate). This is a free limited feedback beta candidate, not legal or public production clearance.
