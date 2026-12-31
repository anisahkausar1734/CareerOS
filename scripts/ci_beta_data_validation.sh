#!/usr/bin/env bash
# Runs only inside the specifically approved public GitHub branch job.
# No app deployment, installed database service, credentials or archive uploads.
set -euo pipefail
umask 077

[[ "${GITHUB_ACTIONS:-}" == true && "${GITHUB_EVENT_NAME:-}" == push &&
   "${GITHUB_REPOSITORY:-}" == anisahkausar1734/CareerOS &&
   "${GITHUB_REF:-}" == refs/heads/validation-beta-data ]] ||
  { echo "Not the isolated CI branch"; exit 1; }
[[ "${RUNNER_OS:-}" == Linux && "${RUNNER_ARCH:-}" == X64 ]] ||
  { echo "Expected standard x64 Linux runner"; exit 1; }
# Make no attempt to emulate inaccessible CPU topology or bypass an unsupported runtime.
source /etc/os-release
[[ "$ID" == ubuntu && "$VERSION_ID" == 24.04 && -r /sys/devices/system/cpu/possible ]] ||
  { echo "Supported Ubuntu 24.04 host with readable CPU topology is required"; exit 1; }
test "$(git rev-parse HEAD)" = "$GITHUB_SHA"
test -f scripts/hosted_beta_inventory.js
test -f scripts/hosted_beta_cleanup_plan.cjs
test -f backend/src/test/java/com/careeros/careeros_backend/service/HostedBetaMongoDrillTest.java

workspace="$(pwd -P)"
temp="$(mktemp -d "${RUNNER_TEMP:?}/careeros-beta.XXXXXX")"
pid=""
cleanup(){ if [[ -n "$pid" ]]; then kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; fi; rm -rf -- "$temp"; }
trap cleanup EXIT
mkdir -m 700 "$temp/gnupg" "$temp/home" "$temp/fixture-tmp"
export GNUPGHOME="$temp/gnupg"
repo='https://repo.mongodb.org/apt/ubuntu'
dist="$repo/dists/noble/mongodb-org/8.0"
fingerprint='4B0752C1BCA238C0B4EE14DC41DE058A4E7DCA05'
fetch() { curl --fail --silent --show-error --location --proto '=https' --proto-redir '=https' --tlsv1.2 --retry 2 --max-time 180 "$1" -o "$2"; }

fetch https://pgp.mongodb.com/server-8.0.asc "$temp/key.asc"
# Check all fingerprints before constructing the isolated keyring; no keyserver.
actual="$(gpg --batch --show-keys --with-colons "$temp/key.asc" | awk -F: '$1=="fpr"{print $10}')"
[[ "$actual" == "$fingerprint" ]] ||
  { echo "Unexpected MongoDB signing key; stop for review"; exit 1; }
gpg --batch --dearmor -o "$temp/key.gpg" "$temp/key.asc"
fetch "$dist/InRelease" "$temp/InRelease"
# Verify and extract the signed Release file. Explicit pin overrides neither
# signature failure nor key expiry; the key is not installed system-wide.
gpg --batch --no-default-keyring --keyring "$temp/key.gpg" --status-fd 1 \
  --output "$temp/Release" --decrypt "$temp/InRelease" > "$temp/gpg.status" 2>"$temp/gpg.log"
if grep -Eq '^\[GNUPG:\] (EXPKEYSIG|EXPSIG|REVKEYSIG|KEYEXPIRED|SIGEXPIRED|BADSIG|ERRSIG|NO_PUBKEY)( |$)' "$temp/gpg.status"; then
  echo "Unacceptable MongoDB signature status; stop"; exit 1
fi
grep -q "^\[GNUPG:\] VALIDSIG $fingerprint " "$temp/gpg.status"
fetch "$dist/multiverse/binary-amd64/Packages.gz" "$temp/Packages.gz"
python3 scripts/verify_beta_mongo_packages.py "$temp/Release" "$temp/Packages.gz" > "$temp/packages.tsv"
[[ "$(wc -l < "$temp/packages.tsv")" -eq 3 ]]
mkdir "$temp/mongo"
while IFS=$'\t' read -r digest filename; do
  # Filenames and hashes are verified constant pins; unpack only, do not
  # install or run maintainer scripts or start a system database service.
  deb="$temp/$(basename "$filename")"
  fetch "$repo/$filename" "$deb"
  printf '%s  %s\n' "$digest" "$deb" | sha256sum --check --status
  dpkg-deb --extract "$deb" "$temp/mongo"
done < "$temp/packages.tsv"

mongod="$temp/mongo/usr/bin/mongod"
mongodump="$temp/mongo/usr/bin/mongodump"
mongorestore="$temp/mongo/usr/bin/mongorestore"
mongosh="$temp/mongo/usr/bin/mongosh"
for executable in "$mongod" "$mongodump" "$mongorestore" "$mongosh"; do
  test -x "$executable"
  if ! ldd "$executable" > "$temp/ldd.txt" 2>&1; then
    grep -Eq "not a dynamic executable|statically linked" "$temp/ldd.txt" || { echo "Executable dependency inspection failed"; exit 1; }
  fi
  if grep -q 'not found' "$temp/ldd.txt"; then
    echo "Missing dependency for pinned Mongo executable; stop"; exit 1
  fi
done
"$mongod" --version | grep -E 'db version v8\.0\.40$'
"$mongodump" --version | grep -E 'mongodump version: 100\.20\.0$'
"$mongorestore" --version | grep -E 'mongorestore version: 100\.20\.0$'

"$mongosh" --version | grep -Fx '2.14.4'
# Start only a fresh disposable process, on a random loopback port, no external URI.
port=$(python3 - <<'PY'
import socket
with socket.socket() as s:
    s.bind(('127.0.0.1', 0)); p=s.getsockname()[1]
    assert 20000 < p < 65536
    print(p)
PY
)
mkdir -m 700 "$temp/db"
"$mongod" --bind_ip 127.0.0.1 --port "$port" --dbpath "$temp/db" --nounixsocket --setParameter diagnosticDataCollectionEnabled=false --logpath "$temp/mongod.log" &
pid=$!
source_db=careeros_hosted_beta_fixture
restore_db=careeros_hosted_beta_restore
uri="mongodb://127.0.0.1:$port/$source_db?directConnection=true"
restored="mongodb://127.0.0.1:$port/$restore_db?directConnection=true"
for attempt in {1..30}; do
  kill -0 "$pid" 2>/dev/null || { echo 'Disposable MongoDB failed to start'; exit 1; }
  if "$mongosh" "$uri" --norc --quiet --eval 'assert.equal(db.runCommand({ping:1}).ok,1)' >/dev/null 2>&1; then break; fi
  sleep 1
done
"$mongosh" "$uri" --norc --quiet --eval 'assert.equal(db.runCommand({ping:1}).ok,1); assert.equal(db.version(),"8.0.40")'
# No actual hosted capability is enabled. Build/test only the real service on loopback.
jdk="${JAVA_HOME_17_X64:?Runner JDK 17 unavailable}"
mvn="$(command -v mvn)"
build_path="$jdk/bin:$(dirname "$mvn"):/usr/bin:/bin"
printf '<settings/>\n' > "$temp/maven-settings.xml"
phase(){ (
  cd backend
  env -i PATH="$build_path" HOME="$temp/home" JAVA_HOME="$jdk" LANG=C.UTF-8 GITHUB_ACTIONS=true GITHUB_REF="$GITHUB_REF" GITHUB_REPOSITORY="$GITHUB_REPOSITORY" CAREEROS_BETA_DRILL_PHASE="$1" CAREEROS_BETA_DRILL_PORT="$port" \
  "$mvn" -B -ntp -s "$temp/maven-settings.xml" "-Dmaven.repo.local=$temp/maven-repo" -Dtest=HostedBetaMongoDrillTest test
); }
phase seed
"$mongosh" "$uri" --norc --quiet --eval '
assert.equal(db.getName(),"careeros_hosted_beta_fixture");assert.equal(db.users.countDocuments(),2);
for(const n of ["users","student_profiles","resumes","skill_gap_analysis"]) db.getCollection(n).createIndex({email:1},{unique:true});
db.account_tokens.createIndex({digest:1},{unique:true});for(const n of ["account_tokens","auth_rate_windows"])db.getCollection(n).createIndex({expiresAt:1},{expireAfterSeconds:0});
assert.equal(db.users.countDocuments({isActive:true}),2);'
# All application/test writers have exited. No plaintext archive is persisted.
# GPG symmetric AES256 with ephemeral random key; encrypted archive is never uploaded.
openssl rand -hex 32 > "$temp/archive-passphrase"
"$mongodump" --uri="$uri" --db="$source_db" --archive --gzip | gpg --batch --yes --pinentry-mode loopback --passphrase-file "$temp/archive-passphrase" --symmetric --cipher-algo AES256 --output "$temp/fixture.bson.gz.gpg"
sha256sum "$temp/fixture.bson.gz.gpg" > "$temp/archive.sha256"
sha256sum -c "$temp/archive.sha256"
phase withdraw
# Fresh withdrawal version is authoritative; all writers are now stopped.
export CAREEROS_BETA_EXPECTED_DB="$source_db" CAREEROS_BETA_PENDING_OWNER=0123456789abcdef01234567 CAREEROS_BETA_PENDING_VERSION=3 CAREEROS_BETA_MAINTENANCE=APP_STOPPED_WRITERS_REVOKED_BACKUP_VERIFIED
# Verify encrypted archive can actually restore to a NEW fixture DB before marking inventory maintenance proof.
"$mongosh" "$restored" --norc --quiet --eval 'assert.equal(db.getName(),"careeros_hosted_beta_restore");assert.equal(db.getCollectionNames().length,0);'
gpg --batch --yes --pinentry-mode loopback --passphrase-file "$temp/archive-passphrase" --decrypt "$temp/fixture.bson.gz.gpg" | "$mongorestore" --uri="mongodb://127.0.0.1:$port/?directConnection=true" --archive --gzip --nsInclude="$source_db.*" --nsFrom="$source_db.*" --nsTo="$restore_db.*" --stopOnError
"$mongosh" "$restored" --norc --quiet --eval '
assert.equal(db.users.countDocuments(),2); assert.equal(db.student_profiles.countDocuments(),2);assert.equal(db.local_roadmap_completions.countDocuments(),2);assert.equal(db.beta_invitation_claims.countDocuments(),2);assert.equal(db.auth_rate_windows.findOne({_id:"fixture-mail-period"}).count,5);assert.equal(db.users.countDocuments({isActive:true}),2);
for(const [n,k] of [["users","email"],["student_profiles","email"],["account_tokens","digest"],["resumes","email"],["skill_gap_analysis","email"]])assert(db.getCollection(n).getIndexes().some(i=>i.key[k]===1&&i.unique===true));
for(const n of ["account_tokens","auth_rate_windows"])assert(db.getCollection(n).getIndexes().some(i=>i.key.expiresAt===1&&i.expireAfterSeconds===0));
print("PASS encrypted archive restore, actual indexes and historical active-account resurrection risk");'
inventory(){ "$mongosh" "$1" --norc --quiet --eval 'load("scripts/hosted_beta_inventory.js")'; }
refuse(){ local log="$temp/refusal.log"; echo "Checking expected refusal: $2"; if inventory "$1" > "$log" 2>&1; then echo 'Expected inventory refusal'; cat "$log"; exit 1; fi; if ! grep -q "BETA_CLEANUP_REFUSED:$2" "$log"; then cat "$log"; exit 1; fi; echo "PASS refusal: $2"; }
refuse "$restored" TARGET_CONFIG
CAREEROS_BETA_PENDING_VERSION=2 refuse "$uri" PENDING_ACCOUNT_MISMATCH
"$mongosh" "$uri" --norc --quiet --eval 'db.createCollection("unreviewed_fixture")' >/dev/null
refuse "$uri" UNKNOWN_COLLECTION
"$mongosh" "$uri" --norc --quiet --eval 'db.unreviewed_fixture.drop()' >/dev/null
"$mongosh" "$uri" --norc --quiet --eval 'db.local_roadmap_completions.insertOne({_id:"unbound",email:"nobody@example.test",ownerAccountId:"0123456789abcdef01234567"})' >/dev/null
refuse "$uri" UNBOUND_OR_MISMATCHED_ROW
"$mongosh" "$uri" --norc --quiet --eval 'assert.equal(db.local_roadmap_completions.deleteOne({_id:"unbound"}).deletedCount,1);assert.equal(db.auth_rate_windows.updateOne({_id:"fixture-mail-period",count:5},{$inc:{count:1}}).modifiedCount,1)' >/dev/null
inventory "$uri" | tee "$temp/inventory.log"
grep -q '"manualDeletionEligible":true' "$temp/inventory.log"
# Actual exact scoped synthetic deletion; source and restore names cannot be changed.
"$mongosh" "$uri" --norc --quiet --file scripts/beta_fixture_exact_delete.js
# Independent protected fixture ledger: source withdrawal at version 3, consumed claims, count 6.
# Never attach an app to historical restore. Remove resurrected token(s), reconcile pending version,
# preserve claim rows and monotonic counters, then run same exact-owner cleanup.
"$mongosh" "$restored" --norc --quiet --eval '
assert.equal(db.getName(),"careeros_hosted_beta_restore");assert.equal(db.users.updateOne({_id:ObjectId("0123456789abcdef01234567"),authVersion:2,isActive:true},{$set:{isActive:false,deletionPending:true},$inc:{authVersion:1}}).modifiedCount,1);
assert.equal(db.account_tokens.deleteMany({}).acknowledged,true);assert.equal(db.auth_rate_windows.updateOne({_id:"fixture-mail-period",count:5},{$set:{count:6}}).modifiedCount,1);'
CAREEROS_BETA_EXPECTED_DB="$restore_db" inventory "$restored" | grep -q '"manualDeletionEligible":true'
CAREEROS_BETA_EXPECTED_DB="$restore_db" "$mongosh" "$restored" --norc --quiet --file scripts/beta_fixture_exact_delete.js
sha256sum -c "$temp/archive.sha256"
echo 'PASS actual beta data drill: synthetic owner isolation, withdrawal, encrypted restore, scoped deletion, reconciliation; no provider or live data'
