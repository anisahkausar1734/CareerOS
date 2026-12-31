"""After signature verification, confirm signed index and exact reviewed DEB pins.

Read only public repository metadata; no external connection or user records.
"""
import gzip
import hashlib
from pathlib import Path
import sys

INDEX = "multiverse/binary-amd64/Packages.gz"
BASE = "dists/noble/mongodb-org/8.0/multiverse/binary-amd64/"
# Exact version, expected byte count and SHA-256 observed in the signed
# official MongoDB Noble amd64 index on 24 Dec 2026.
PINS = {
    ("mongodb-mongosh", "2.14.4"): (
        62085708, "64f0bcabf73ede5bd3d48406d74a692c48ef31f4a38bfb3937bc8c0a3796a848"
    ),
    ("mongodb-org-server", "8.0.40"): (
        43462740, "8a4520b77d85150f7cd9ef6142ff953a33720300c6104735760994813a16a057"
    ),
    ("mongodb-database-tools", "100.20.0"): (
        66021848, "ac3c856a55695615bdffe02bcfd8592108493a26a7a2bed5dd8709405f840d24"
    ),
}


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def parse_entries(text):
    for block in text.split("\n\n"):
        fields = {}
        for line in block.splitlines():
            if line and not line[0].isspace() and ": " in line:
                key, val = line.split(": ", 1)
                require(key not in fields, "Duplicate package index field")
                fields[key] = val
        if fields:
            yield fields


def verify(release_path, index_path):
    release = release_path.read_text(encoding="utf-8")
    section = False
    matches = []
    for line in release.splitlines():
        if line == "SHA256:":
            section = True
        elif section and not line.startswith((" ", "\t")):
            section = False
        elif section:
            parts = line.split()
            if len(parts) == 3 and parts[2] == INDEX:
                matches.append(parts[:2])
    require(len(matches) == 1, "Signed SHA-256 index entry missing/ambiguous")
    data = index_path.read_bytes()
    digest, size = matches[0]
    require(digest == hashlib.sha256(data).hexdigest() and size == str(len(data)),
            "Signed package index SHA-256/size mismatch")

    entries = list(parse_entries(gzip.decompress(data).decode("utf-8")))
    for (package, version), (size, digest) in PINS.items():
        matches = [row for row in entries
                   if row.get("Package") == package and row.get("Version") == version
                   and row.get("Architecture") == "amd64"]
        require(len(matches) == 1, "Pinned package missing/ambiguous in signed Noble index")
        row = matches[0]
        filename = BASE + f"{package}_{version}_amd64.deb"
        require(row.get("Filename") == filename and row.get("Size") == str(size)
                and row.get("SHA256") == digest, "Pinned package metadata changed")
        print(f"{digest}\t{filename}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("Usage: verify_mongo_noble_packages.py verified-Release Packages.gz")
    verify(Path(sys.argv[1]), Path(sys.argv[2]))
