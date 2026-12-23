# CareerOS privacy operations: pre-release requirements and synthetic recovery drill

## What the code patch changes
- Unless `careeros.privacy.single-instance-erase=true`, neither the global API serialization interceptor nor scheduled erasure retry is registered. An explicit true retains both, including the same shared lock used by erase/retry. Default-off service-level guard remains.
- Local enabled retry emits only aggregate unresolved count or a generic polling error, never account names, email, IDs, exception details or query payloads.
- Hosted Pilot continues to forbid PrivacyController, and its start-up policy rejects enabling single-instance erase. No hosted API/API permission changes.
- Synthetic tests: `LocalPrivacyModeTest` verifies missing/false/true configurations and request lock lifecycle; `LocalPrivacyServiceTest` tests disabled retry makes no persistence calls and enabled retry owns the lock.

## Remaining real-student release blockers
- Export is a selected JSON field set with bounded output, not complete database backup or guaranteed legal portability. The PDF is separately downloadable. Need a documented access/correction/deletion support flow, clear privacy notice/consent, age/eligibility decisions, provider review and operator escalation.
- Deleting/replacing stored PDF currently removes the PDF/text row and changes the profile flag; legacy resume_analysis, resume_refinements and ats_analysis rows or old provider objects may still exist. Current local review recomputes from current PDF. Do not silently purge historic data; plan explicit confirmation and scope including legacy derivatives, versioned backups and provider retention.
- The local erase job is not a multi-instance durable write fence. Do not enable in public production or another DB writer context; require account-incarnation fencing, durable jobs, retries and audited access. Document aggregate backlog monitoring and recovery. Do not report a pending deletion as completed.
- Record deletion tombstones by immutable account incarnation, securely and minimally, under a reviewed retention policy; a restore must not reactivate deleted accounts or reintroduce old credentials/tokens. No implementation or compliance guarantee in this patch.
- Set a documented backup schedule, RPO/RTO and measured restore tests; agree short retention (e.g. a 7-day rolling pilot policy only after review), encryption, access, and removal. No provider billing, no secrets in code or chat.

## Free, synthetic-only backup/restore drill (not executed)
Atlas M0 managed backup preview is billed and requires a payment method; do not activate it. Manual Database Tools are available, but M0 does not support `--oplog`, `--dumpDbUsersAndRoles`, restore `--oplogReplay`, `--restoreDbUsersAndRoles`, or `--preserveUUID`. A database-scoped dump under concurrent writes is not a point-in-time guarantee.

1. Approve and schedule a short maintenance period with the owner. Use only the separate hosted synthetic database, not staging/real students. Stop the app and all writers before backup; confirm none remain active. Use a short-lived database-specific read-only backup identity, narrow allowlist and TLS. Never use an app/admin account as a routine backup account. Never copy a credential-bearing URI into shell history, screenshot, issue, logs or chat. Install the official MongoDB Database Tools. Record exact server/FCV and tool versions; use same major version/FCV for drill.
2. On an authorized local device, create a folder outside the project and synced/shared folders, on an encrypted disk with restricted access. Name a new archive per run. The following PowerShell is a template, NOT an instruction to connect automatically. Substitute only the non-secret host, authorized backup username and protected folder; the tool prompts for the password. Confirm actual database name independently.

```powershell
$sourceDb="careeros_hosted_synthetic_pilot"
$sourceHost="YOUR-APPROVED-HOST.mongodb.net"
$backupUser="YOUR-APPROVED-READONLY-BACKUP-USER"
$backupDirectory="C:\PRIVATE-ENCRYPTED-FOLDER"
$archive=Join-Path $backupDirectory ("careeros-synthetic-"+(Get-Date -Format "yyyyMMdd-HHmmss")+".archive.gz")
mongodump --uri="mongodb+srv://$sourceHost/" --username="$backupUser" --authenticationDatabase="admin" --db="$sourceDb" --gzip --archive="$archive"
if ($LASTEXITCODE -ne 0) { throw "Backup failed; do not treat the output as valid" }
Get-FileHash -Algorithm SHA256 "$archive"
```

3. Capture a restricted manifest: non-secret schema/collection count and index inventory, backup date/time, tool/server/FCV versions, SHA-256, file size, source database and maintenance window. Never capture records, names, credentials or hashes in the report. Verify the file checksum before every restore. Restart the synthetic pilot only once the approved backup window ends.
4. Restore only into a fresh isolated test database on an approved matching-version local MongoDB test server, not Atlas. Bind a local test server to loopback with authentication and use an approved restore user. Confirm it has zero collections and is not connected to the live app. Choose a unique destination, do not use --drop, and do not use production URI. DB tools below prompt for the password.

```powershell
$drillDb="careeros_restore_drill_"+(Get-Date -Format "yyyyMMddHHmmss")
$restoreUser="YOUR-LOCAL-RESTORE-USER"
mongorestore --uri="mongodb://127.0.0.1:27017/" --username="$restoreUser" --authenticationDatabase="admin" --gzip --archive="$archive" --nsInclude="$sourceDb.*" --nsFrom="$sourceDb.*" --nsTo="$drillDb.*" --stopOnError
if ($LASTEXITCODE -ne 0) { throw "Restore failed; isolate the partial drill database and investigate" }
```

5. Compare aggregate collection/document counts, unique/TTL indexes, owner isolation and private synthetic account records to the manifest; check one synthetic PDF and a synthetic saved project/roadmap record. Restore tests must be disconnected from real email, outgoing search and GitHub. Never re-use real data to test. Measure duration and document actual recovery point. If checks fail, do not promote.
6. Before any future live restore: stop writers, keep target isolated, reconcile all completed/pending deletion tombstones since the backup, invalidate existing user sessions, revoke restored verification/reset tokens, preserve or reconcile current credential/version changes. If older password state cannot be reconciled safely, require verified recovery before unlocking accounts. Resume only after security validation and owner approval; partial restores remain quarantined. This is an operational requirement, not done by this patch.
7. Once the owner approves, remove the disposable drill database; retain only encrypted archives for the agreed time and remove expired archives, including replicas. Never use a destructive restore command against current live data. Keep credentials ephemeral and revoke when the drill is complete.

Official references:
- https://www.mongodb.com/docs/atlas/backup/cloud-backup/free-cluster-backup/
- https://www.mongodb.com/docs/database-tools/mongodump/mongodump-behavior/
- https://www.mongodb.com/docs/database-tools/mongorestore/mongorestore-behavior-access-usage/
- https://www.mongodb.com/docs/database-tools/mongorestore/
- India notification, 13 November 2025: https://www.meity.gov.in/static/uploads/2025/11/c56ceae6c383460ca69577428d36828b.pdf (key substantive provisions scheduled 18 months later, 13 May 2027)
- DPDP Rules 2025: https://www.meity.gov.in/static/uploads/2025/11/53450e6e5dc0bfa85ebd78686cadad39.pdf (many substantive rules have the same staged commencement). Not legal advice; no legal-compliance claim.
