# Invite-only beta: data lifecycle, private export and offline cleanup

This is a bounded adult-only invite beta, not public production. It is explicitly isolated from existing synthetic, student, and production databases. No paid backup, automatic deletion, admin/support role, or external file processing is introduced. Do not enable real beta until the operator has independently verified legal/privacy, backup, deletion and incident procedures and recorded their actual outcome. A configuration acknowledgement is not evidence of the procedure.

## What is actually retained

Only the dedicated database `careeros_hosted_beta_[a-z0-9_]{3,17}` is eligible. The beta creates:
- `users`: authentication credentials/hash, verified email/name supplied by the applicant, immutable account ID, account security state and explicit versioned adult/privacy consent.
- `student_profiles`: ownerAccountId + email, display name, degree, branch, academic year, optional graduation year, role/exploration, ordered optional goals (first is the main priority), weekly hours, bounded declared skills. No phone, institution, student ID, interests or Resume upload. Ordinary service defaults may exist as empty/null or harmless derived flags; these are not additional input fields.
- `local_roadmap_completions`: ownerAccountId + email, role and actual self-reported checked milestone ID.
- `account_tokens`: temporary verification/password-reset token records (accountId, not ownerAccountId); no export.
- `beta_invitation_claims`: one-use invite SHA-256 digest and recipient hash + timestamp. Retain until the beta invitation authority is irreversibly ended; deleting it early could reopen a consumed invitation. Hashes are pseudonymous, not anonymous.
- `auth_rate_windows`: bounded auth rate windows and preseeded global mail quotas. Do not delete/reset their counters during individual account cleanup or restore an older count.

Skill Gap is computed GET-only, not saved; Learning Resources and Explorer are read-only; the two supported local Copilot questions are deterministic, not recorded or sent externally. No private documents, projects, tracker, professional records, saved Explorer, notification/support, interview sessions or external AI records are allowed. A nonempty excluded collection in the dedicated DB is a blocker, not a license to delete it.

## Own export

Verified signed-in beta users can request `GET /api/privacy/export` while beta access is available. It returns only current own account metadata (email/name/verification, consent version/timestamps), the low-data profile, and checked roadmap milestones. Query and returned data both confirm immutable account binding. Unknown/unbound records or excessive rows fail closed. No credentials, tokens, invite hash, rate ledger, owner ID, unsupported fields, arbitrary copied legacy documents, uploads, provider payloads or third-party records. This JSON file is *not* a database backup. It may contain personal data; keep it private.

Before withdrawal, encourage a user who wants an export to use it. Withdrawal after confirmed password marks account inactive with `deletionPending=true` and increments authVersion; it revokes sign-in/session/token use. It does **not** certify physical erasure, backups deletion or provider-log deletion. A best-effort token cleanup is not a guarantee. Record the agreed operator handling time and explain how the person can reach the published support/privacy contact. No public request or automatic cleanup after beta expiry is implemented.

## Read-only removal inventory (must be independently drilled)

The read-only Java-driver operator test invokes `scripts/hosted_beta_cleanup_plan.cjs` through `scripts/hosted_beta_inventory_node.cjs`; neither has database write methods. The pure planner has synthetic Node tests:
```sh
node --test scripts/test_hosted_beta_cleanup_plan.cjs
```

The earlier mongosh adapter failed in mongosh 2.14.4 script transformation and is not the approved operator path. The replacement uses the same ordinary Mongo driver as the service, projected bounded inventory, and the existing pure planner. Use only after the new disposable synthetic drill passes. Never supply a credential or real identifier in chat, Git, a report, terminal recording or shared screenshot. Use an authorized read-only Mongo identity scoped to the exact beta database, with sufficient list/find permissions; no broad cluster admin. A permission or unexpected collection error is a hard stop.

1. Independently confirm a specific withdrawn account's immutable 24-hex ID and fresh post-withdrawal revision through an authorized private operational record. Confirm the actual dedicated database (not a guessed name).
2. Suspend/stop the hosted application, disable all application writers and wait for in-flight requests to drain; revoke runtime write access for the maintenance interval. Ensure there is no other app, cron, retry worker or concurrent operator writer. TTL expiry may change token/rate counts; an inconsistency means stop/re-inventory, not ignore it. Take and verify a quiesced encrypted backup as below. Explicit attestation is an operator assertion, **not** an automated proof that the DB is quiet.
3. In a private shell from repository root, set the following environment variables locally, using actual approved values; examples are placeholders and not valid production authorization:
   - CAREEROS_BETA_EXPECTED_DB = exact dedicated name
   - CAREEROS_BETA_PENDING_OWNER = exact withdrawn immutable ObjectId hex
   - CAREEROS_BETA_PENDING_VERSION = exact current integer authVersion
   - CAREEROS_BETA_MAINTENANCE = APP_STOPPED_WRITERS_REVOKED_BACKUP_VERIFIED (only after steps actually verified)
4. Use a dedicated read-only Atlas identity, privately set `CAREEROS_BETA_INVENTORY_URI` (never in Git, shell command arguments, or a screenshot), with `tls=true&timeoutMS=5000&serverSelectionTimeoutMS=5000&connectTimeoutMS=5000&socketTimeoutMS=5000`, exact dedicated database path and no unsafe TLS overrides. Set `CAREEROS_BETA_INVENTORY_OPERATOR=READ_ONLY_AUTHORIZED_BETA_INVENTORY`. From `backend` run:
```powershell
.\mvnw.cmd test "-Dtest=HostedBetaInventoryOperatorTest"
```
Requires Node on PATH. Ordinary tests skip this entry unless explicitly opted in. Clear private URI and operator environment variables immediately after.
The driver adapter checks actual selected DB name; never changes to a different DB. It validates all at-most-five invited users are beta-v1 Student accounts with consent and distinct IDs/email, exact inactive pending target and version, owner binding of profile/milestone/token rows, bounded counts, no unknown collection, and excluded collections empty. It prints only counts and readiness for separate manual review, no personal data. Any refusal, nonempty disallowed data, unmatched owner, unknown collection or cap is a hard stop. Escalate privately to investigate; do not broaden a filter.

## Manual, exact-owner physical removal (operator-only, after specific authorization)

**Do not run as part of startup, deployment, API, migration, or background service. Do not execute just because this document exists.** The inventory tool is read-only. The synthetic Java fixture tests exact owner deletion semantics; no automated operator deletion utility is exposed. The following manual commands still require a separate actual authorized operator procedure; do not use the previous mongosh load adapter. A separately authorized operator may perform the following sequence in a private, isolated maintenance shell only after the synthetic drill and a real, verified withdrawal/deletion request. Keep a minimal restricted audit ledger of request approval/time, maintenance verification, result counts and failure status; avoid raw account identifiers in routine logs. If required, keep the mapping separately protected until backups and pending deletion are reconciled.

- Rerun the read-only inventory with the maintenance attestation and require `manualDeletionEligible:true`. Retain its exact expected per-collection counts privately. Use a dedicated, narrowly scoped maintenance-writer identity (not app credentials), selected exact beta DB and fresh read-only preflight immediately before removal.
- Reacquire the target with the exact immutable ID, revision and pending consent state, and require exactly one result. Prefer using in-memory `target` and never print it. Check its verified identity privately; never substitute an email search for the immutable ID.
```js
const expectedDb = process.env.CAREEROS_BETA_EXPECTED_DB;
const owner = process.env.CAREEROS_BETA_PENDING_OWNER;
const version = Number(process.env.CAREEROS_BETA_PENDING_VERSION);
if (db.getName() !== expectedDb || !/^careeros_hosted_beta_[a-z0-9_]{3,17}$/.test(expectedDb) ||
    !/^[0-9a-f]{24}$/.test(owner) || !Number.isSafeInteger(version) || version < 1 ||
    process.env.CAREEROS_BETA_MAINTENANCE !== "APP_STOPPED_WRITERS_REVOKED_BACKUP_VERIFIED")
  throw Error("Refuse cleanup target");
const userFilter = {_id:ObjectId(owner),role:"STUDENT",ownershipSchema:1,betaPrivacyVersion:"beta-v1",
                    isActive:false,deletionPending:true,authVersion:version};
const target = db.users.findOne(userFilter,{_id:1,email:1});
if (!target || db.users.countDocuments(userFilter) !== 1) throw Error("Pending account changed");
const ownChild = {email:target.email,ownerAccountId:owner};
const ownToken = {email:target.email,accountId:owner};
// With the application stopped, confirm all matching counts equal fresh read-only
// inventory and no row shares this email or owner ID except the exact conjunction.
for (const [name,key,query] of [["account_tokens","accountId",ownToken],["local_roadmap_completions","ownerAccountId",ownChild],["student_profiles","ownerAccountId",ownChild]]) {
  const c=db.getCollection(name);
  const ambiguous={$and:[{$or:[{email:target.email},{[key]:owner}]},{$nor:[query]}]};
  if(c.countDocuments(ambiguous)!==0)throw Error("Ambiguous ownership; stop");
  // Check c.countDocuments(query) against the separately recorded expected count.
  // The operator must verify this before proceeding, without printing target details.
}
```

Use only exact filters above. Delete **one collection at a time**, with explicit per-collection count agreement and acknowledged result, in this order: account_tokens, local_roadmap_completions, student_profiles. Use `deleteMany(ownToken)` for tokens and `deleteMany(ownChild)` for the other two; check acknowledged deletedCount agrees and count is now zero. Never issue an unfiltered delete, email-only delete, drop, cross-DB operation or a command deleting invitation/rate ledgers. If any prior step failed, do not remove the user row. After all child counts are zero and exact pending target filter still matches once, delete **only** `db.users.deleteOne({...userFilter,email:target.email})` and verify acknowledged deletedCount=1, exact ID/email absent and all exact child matches remain zero. A partial failure leaves inactive/deletionPending user, with no renewed account access; record partial and re-inventory before retry. Never auto-reactivate or reopen a consumed invitation.

A physical active-database removal is not expiry/deletion of backups, third-party mail logs or other processors. Retain invite claims only for the approved short invitation authority window; the independent rate ledger must retain its actual accounting through its configured UTC budget period. At beta close revoke all invitations, retire the dedicated active data DB within seven days after the beta closes (an explicit operator commitment required before enrollment), preserve only independently required bounded quota accounting per the existing window, and remove eligible backup copies/processor records through their documented procedure. No arbitrary claim of complete erasure.

## Free backup, restore and withdrawal reconciliation drill

Use a disposable local replica/test DB with synthetic data and the same Mongo major version/feature compatibility as the actual Atlas tier. Verify that exact tier and current Database Tools compatibility before operating; do not install or purchase anything automatically. Atlas-managed Free backup is not presumed available: the optional managed M0 backup requires a payment method. The manual alternative is a private quiesced BSON archive; Free tier does not support oplog replay. No paid service or card should be required for this drill.

- Build fictional beta account/profile/milestone records and an already pending withdrawn account, invite claim tombstone and current quota counters. Verify the read-only planner against the fixture; confirm wrong DB/unbound/unknown collections and stale pending version refuse. Stop writers for an actual consistent archive; avoid concurrent operations and do not use admin DB or `--oplog`.
- Use official Mongo Database Tools on a trusted private machine with encryption at rest, restrictive permissions and prompt/config-file credential handling. Configure a private YAML file (Mongo documented `--config` supports URI/password) scoped only to the disposable database; never put credentials in argv, chat, source or logs. No plain archive on a shared folder. Example only:
```sh
mongodump --config=/private/fixture-readonly.yml --db=careeros_hosted_beta_smoke --archive=/private/encrypted/fixture.bson.gz --gzip
# Verify the archive checksum privately and retain a timestamp/hash, not contents.
sha256sum /private/encrypted/fixture.bson.gz
mongorestore --config=/private/fixture-restore.yml --archive=/private/encrypted/fixture.bson.gz --gzip --nsInclude='careeros_hosted_beta_smoke.*' --nsFrom='careeros_hosted_beta_smoke.*' --nsTo='careeros_hosted_beta_restore.*'
```
Restore to a NEW EMPTY synthetic destination, never live or another student's database; confirm target before restore. No `--drop`, oplog replay, automatic restart or live restore. Gzip is compression, NOT encryption: archive directory must genuinely be encrypted/private. Securely dispose of fixture archive/config and destination when the drill is finished, with explicit authorization.
- Compare record counts, essential unique/TTL indexes, representative fictional ownership binding, profile and checked milestones, and verify pending-account refusal. Measure backup/restore elapsed and record results (no personal data). A backup drill is successful only if actual restore and validation complete.
- A historical restore can resurrect withdrawn users, credential hashes, authVersion values, consumed invites, tokens and older mail counts. Never serve a restored archive directly. Keep runtime and mail disabled; revoke existing sessions, invalidate token records, rotate access credentials, reconcile every withdrawal against an independent protected deletion ledger, preserve consumed invite claim tombstones and monotonic real mail quotas, and require new independently verified enrollment before any reopening. The safest short beta recovery is a closed restore for audit, then a new isolated beta authority if authorized. Do not erase quota rows or roll back real provider counts; no paid fallback.
- Account privacy/export, active-database deletion, backup retention/removal and processor retention are distinct. Confirm retention dates, restricted access, actual restore and secure deletion separately before launch. Report any missing drill as blocked rather than successful.

Official provider documentation reviewed:
- https://www.mongodb.com/docs/database-tools/mongodump/
- https://www.mongodb.com/docs/database-tools/mongorestore/
- https://www.mongodb.com/docs/database-tools/mongorestore-behavior-access-usage/
- https://www.mongodb.com/docs/atlas/backup/cloud-backup/free-cluster-backup/
- https://www.mongodb.com/docs/atlas/reference/free-shared-limitations/
