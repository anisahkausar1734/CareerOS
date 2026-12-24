#!/usr/bin/env bash
# Runs only inside the specifically approved public GitHub branch job.
# No app deployment, installed database service, credentials or archive uploads.
set -euo pipefail
umask 077

[[ "${GITHUB_ACTIONS:-}" == true && "${GITHUB_EVENT_NAME:-}" == push &&
   "${GITHUB_REPOSITORY:-}" == anisahkausar1734/CareerOS &&
   "${GITHUB_REF:-}" == refs/heads/validation-session ]] ||
  { echo "Not the isolated CI branch"; exit 1; }
[[ "${RUNNER_OS:-}" == Linux && "${RUNNER_ARCH:-}" == X64 ]] ||
  { echo "Expected standard x64 Linux runner"; exit 1; }
# Make no attempt to emulate inaccessible CPU topology or bypass an unsupported runtime.
source /etc/os-release
[[ "$ID" == ubuntu && "$VERSION_ID" == 24.04 && -r /sys/devices/system/cpu/possible ]] ||
  { echo "Supported Ubuntu 24.04 host with readable CPU topology is required"; exit 1; }
test "$(git rev-parse HEAD)" = "$GITHUB_SHA"
test -f scripts/session_http_validation.py
test -f docs/privacy-lifecycle.md
test -f backend/src/main/java/com/careeros/careeros_backend/service/ResumePrivacyLifecycle.java

workspace="$(pwd -P)"
temp="$(mktemp -d "${RUNNER_TEMP:?}/careeros-session.XXXXXX")"
trap 'rm -rf -- "$temp"' EXIT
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
python3 scripts/verify_mongo_noble_packages.py "$temp/Release" "$temp/Packages.gz" > "$temp/packages.tsv"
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

# Use the runner's published preinstalled JDK and Maven (no third-party actions).
# Build only the separate validation jar in a secret-free environment.
jdk="${JAVA_HOME_17_X64:?Runner JDK 17 unavailable}"
mvn="$(command -v mvn)"
test -x "$jdk/bin/java" && test -x "$jdk/bin/javac"
build_path="$jdk/bin:$(dirname "$mvn"):/usr/bin:/bin"
printf '<settings/>\n' > "$temp/maven-settings.xml"
(
  cd backend
  env -i PATH="$build_path" HOME="$temp/home" JAVA_HOME="$jdk" LANG=C.UTF-8 \
    "$mvn" -B -ntp -s "$temp/maven-settings.xml" \
    "-Dmaven.repo.local=$temp/maven-repo" -Psession-validation -DskipTests clean package
)
jar="$workspace/backend/target/careeros-backend-session-validation.jar"
test -f "$jar"
# The existing tested harness starts two disposable JVMs + a random loopback
# mongod; credentials generated inside the script, no external URIs accepted.
# Set temp location inside the trap-owned directory: no archive or test data
# is persisted as a workflow artifact or uploaded anywhere.
env -i PATH="$build_path" HOME="$temp/home" LANG=C.UTF-8 TMPDIR="$temp/fixture-tmp" \
  python3 -u scripts/session_http_validation.py --java "$jdk/bin/java" \
  --jar "$jar" --mongod "$mongod" --mongodump "$mongodump" --mongorestore "$mongorestore"
