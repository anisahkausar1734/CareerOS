#!/usr/bin/env bash
# Runs only inside the specifically approved public GitHub branch job.
# No app deployment, installed database service, credentials or archive uploads.
set -euo pipefail
umask 077

[[ "${GITHUB_ACTIONS:-}" == true && "${GITHUB_EVENT_NAME:-}" == push &&
   "${GITHUB_REPOSITORY:-}" == anisahkausar1734/CareerOS &&
   "${GITHUB_REF:-}" == refs/heads/validation-email-allowlist ]] ||
  { echo "Not the isolated CI branch"; exit 1; }
[[ "${RUNNER_OS:-}" == Linux && "${RUNNER_ARCH:-}" == X64 ]] ||
  { echo "Expected standard x64 Linux runner"; exit 1; }
# Make no attempt to emulate inaccessible CPU topology or bypass an unsupported runtime.
source /etc/os-release
[[ "$ID" == ubuntu && "$VERSION_ID" == 24.04 && -r /sys/devices/system/cpu/possible ]] ||
  { echo "Supported Ubuntu 24.04 host with readable CPU topology is required"; exit 1; }
test "$(git rev-parse HEAD)" = "$GITHUB_SHA"
test -f scripts/hosted_full_cleanup_plan.cjs
test -f scripts/hosted_full_inventory_node.cjs
test -f backend/src/test/java/com/careeros/careeros_backend/service/HostedFullInviteMongoFixtureTest.java

workspace="$(pwd -P)"
temp="$(mktemp -d "${RUNNER_TEMP:?}/careeros-full.XXXXXX")"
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
python3 scripts/verify_full_provider_mongo_packages.py "$temp/Release" "$temp/Packages.gz" > "$temp/packages.tsv"
[[ "$(wc -l < "$temp/packages.tsv")" -eq 2 ]]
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
for executable in "$mongod" "$mongodump" "$mongorestore"; do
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

# Only a fresh disposable loopback instance, never a user-supplied URI.
start_mongo(){
port=$(python3 - <<'PY'
import socket
with socket.socket() as s:
    s.bind(('127.0.0.1',0)); p=s.getsockname()[1]; assert 20000<p<65536; print(p)
PY
)
mkdir -m 700 "$temp/$1"
"$mongod" --bind_ip 127.0.0.1 --port "$port" --dbpath "$temp/$1" --nounixsocket --setParameter diagnosticDataCollectionEnabled=false --logpath "$temp/mongod.log" &
pid=$!
python3 - "$port" <<'PY'
import socket,sys,time
port=int(sys.argv[1]);
for _ in range(30):
    try:
        with socket.create_connection(('127.0.0.1',port),1): break
    except OSError: time.sleep(1)
else: raise SystemExit('Disposable MongoDB did not start')
PY
kill -0 "$pid"
}
start_mongo auth-db
# Same actual fixture method as the local compatibility drill; no mongosh transformations.
jdk="${JAVA_HOME_17_X64:?Runner JDK 17 unavailable}"
mvn="$(command -v mvn)"
node_dir="$(dirname "$(command -v node)")"
build_path="$jdk/bin:$(dirname "$mvn"):$node_dir:/usr/bin:/bin"
printf '<settings/>\n' > "$temp/maven-settings.xml"
require_executed(){
  python3 - "$1" <<'CHECK_XML'
import sys, xml.etree.ElementTree as ET
from pathlib import Path
name=sys.argv[1]
report=Path("backend/target/surefire-reports/TEST-"+name+".xml")
root=ET.parse(report).getroot()
assert int(root.get("tests",0))>0
assert all(int(root.get(k,0))==0 for k in ("skipped","errors","failures"))
print("PASS non-skipped Maven test report: "+name)
CHECK_XML
}
phase(){ (
  cd backend
  env -i PATH="$build_path" HOME="$temp/home" JAVA_HOME="$jdk" LANG=C.UTF-8 GITHUB_ACTIONS=true GITHUB_REF="$GITHUB_REF" GITHUB_REPOSITORY="$GITHUB_REPOSITORY" CAREEROS_FULL_FIXTURE_MODE=PUBLIC_CI_DISPOSABLE_TEST_ONLY CAREEROS_FULL_FIXTURE_PHASE="$1" CAREEROS_FULL_FIXTURE_PORT="$port" \
  "$mvn" -B -ntp -s "$temp/maven-settings.xml" "-Dmaven.repo.local=$temp/maven-repo" -Dtest=HostedFullInviteMongoFixtureTest test
); require_executed com.careeros.careeros_backend.service.HostedFullInviteMongoFixtureTest; }
(
 cd backend
 env -i PATH="$build_path" HOME="$temp/home" JAVA_HOME="$jdk" LANG=C.UTF-8 MONGODB_URI="mongodb://127.0.0.1:$port/careeros_audit_context?directConnection=true&serverSelectionTimeoutMS=3000" \
 "$mvn" -B -ntp -s "$temp/maven-settings.xml" "-Dmaven.repo.local=$temp/maven-repo" -DfailIfNoTests=true test
)
require_executed com.careeros.careeros_backend.CareerosBackendApplicationTests
# Run actual passwordless signup, verification and reset with real Mongo repositories,
# not the deliberately skipped opt-in fixture in the general full suite.
(
 cd backend
 env -i PATH="$build_path" HOME="$temp/home" JAVA_HOME="$jdk" LANG=C.UTF-8 GITHUB_ACTIONS=true GITHUB_REF="$GITHUB_REF" GITHUB_REPOSITORY="$GITHUB_REPOSITORY" CAREEROS_AUDIT_MONGO_PORT="$port" \
 "$mvn" -B -ntp -s "$temp/maven-settings.xml" "-Dmaven.repo.local=$temp/maven-repo" -Dtest=PasswordlessMongoReleaseFixtureTest -DfailIfNoTests=true test
)
require_executed com.careeros.careeros_backend.service.PasswordlessMongoReleaseFixtureTest
kill "$pid"; wait "$pid"; pid=""
start_mongo quota-db
(
 cd backend
 env -i PATH="$build_path" HOME="$temp/home" JAVA_HOME="$jdk" LANG=C.UTF-8 GITHUB_ACTIONS=true GITHUB_REF="$GITHUB_REF" GITHUB_REPOSITORY="$GITHUB_REPOSITORY" CAREEROS_FULL_FIXTURE_MODE=PUBLIC_CI_DISPOSABLE_TEST_ONLY CAREEROS_FULL_PROVIDER_FIXTURE_PORT="$port" \
 "$mvn" -B -ntp -s "$temp/maven-settings.xml" "-Dmaven.repo.local=$temp/maven-repo" -Dtest=HostedFullProviderMongoQuotaTest test
)
require_executed com.careeros.careeros_backend.service.HostedFullProviderMongoQuotaTest
kill "$pid"; wait "$pid"; pid=""
start_mongo data-db
phase seed
# Quiesced application writers; AES256-CBC PBKDF2 with independent encrypt-then-MAC HMAC key.
# Never persist plaintext archive. Both random secrets remain in restricted ephemeral files.
openssl rand -hex 32 > "$temp/archive-passphrase"
openssl rand 32 > "$temp/archive-hmac.key"
"$mongodump" --uri="mongodb://127.0.0.1:$port/careeros_hosted_full_fixture?directConnection=true" --db=careeros_hosted_full_fixture --archive --gzip | openssl enc -aes-256-cbc -salt -pbkdf2 -iter 200000 -pass file:"$temp/archive-passphrase" -out "$temp/fixture.bson.gz.enc"
sha256sum "$temp/fixture.bson.gz.enc" > "$temp/archive.sha256"
sha256sum -c "$temp/archive.sha256"
python3 - "$temp" <<'PY'
import hashlib,hmac,pathlib,sys
p=pathlib.Path(sys.argv[1]); archive=p/'fixture.bson.gz.enc'
assert 0<archive.stat().st_size<=2*1024*1024
mac=hmac.new((p/'archive-hmac.key').read_bytes(),archive.read_bytes(),hashlib.sha256).digest()
(p/'archive.hmac').write_bytes(mac)
PY
phase withdraw
# Authenticate archive before any restore. New empty namespace; no --drop, no app reactivation.
python3 - "$temp" <<'PY'
import hashlib,hmac,pathlib,sys
p=pathlib.Path(sys.argv[1]); archive=p/'fixture.bson.gz.enc'
assert 0<archive.stat().st_size<=2*1024*1024
mac=hmac.new((p/'archive-hmac.key').read_bytes(),archive.read_bytes(),hashlib.sha256).digest()
assert hmac.compare_digest(mac,(p/'archive.hmac').read_bytes())
print('PASS encrypted archive HMAC verified before restore')
PY
openssl enc -d -aes-256-cbc -pbkdf2 -iter 200000 -pass file:"$temp/archive-passphrase" -in "$temp/fixture.bson.gz.enc" | "$mongorestore" --uri="mongodb://127.0.0.1:$port/?directConnection=true" --archive --gzip --nsInclude='careeros_hosted_full_fixture.*' --nsFrom='careeros_hosted_full_fixture.*' --nsTo='careeros_hosted_full_restore.*' --stopOnError
phase finalize
sha256sum -c "$temp/archive.sha256"
echo 'PASS release candidate: complete Maven suite, actual Mongo invitation and email-allowlisted mailbox-controller consent, passwordless signup and recovery, encrypted restore, withdrawal and all 18 exact owner collections, provider ledger reconciliation; no real data or provider'
