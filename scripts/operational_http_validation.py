#!/usr/bin/env python3
"""Disposable, loopback-only CareerOS operations smoke with tiny bounded concurrency.

No external URI or user-supplied account/credential/port is accepted; no requests
to the user's running app. Starts only the trusted local session-validation
artifact and local Mongo, discards raw responses/logs, and cleans up owned processes.
"""
from __future__ import annotations

import argparse
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
import http.client
import json
import os
from pathlib import Path
import secrets
import statistics
import tempfile
import time
from urllib.parse import quote

from session_http_validation import (
    HOST, A, B, COOKIE, MAX_BODY, CheckFailure, Client, check,
    clean_env, executable, local_port, start, stop, wait_app, wait_mongo,
)

# No caller-controlled path, concurrency or timeout. Two waves of no more than
# four simultaneous read requests; total 14 wave requests, no retries.
CONCURRENCIES = (1, 2, 4)
WAVES = 2
PROTECTED_PATHS = ("/api/auth/me", "/api/student-profile/" + quote(A, safe=""),
                   "/api/student-profile/" + quote(B, safe=""))
PATHS = frozenset(("/healthz", "/readyz", *PROTECTED_PATHS, "/api/privacy/export"))
ALLOWED_HEALTH = b"ok"
ALLOWED_READY = {200: b"ready", 503: b"unavailable"}
SENSITIVE_KEYS = frozenset(("password", "passwordHash", "ownerAccountId",
                            "authVersion", "digest", "token", "csrfToken",
                            "pdfBytes", "resumeText", "stackTrace", "trace"))


@dataclass(frozen=True)
class Response:
    status: int
    raw: bytes
    headers: dict
    duration_ms: float


def probe(port: int, path: str, cookie: str | None = None, timeout: float = 8) -> Response:
    """Fixed direct numeric loopback, no proxy/redirect or arbitrary URL support."""
    if type(port) is not int or not 1024 <= port <= 65535 or port in (8080,27017) or path not in PATHS:
        raise CheckFailure("refused nonfixture request")
    if cookie and (not isinstance(cookie, str) or any(c in cookie for c in "\r\n;")):
        raise CheckFailure("refused invalid fixture cookie")
    request_headers = {"Accept": "text/plain" if path in ("/healthz","/readyz") else "application/json"}
    if cookie:
        request_headers["Cookie"] = f"{COOKIE}={cookie}"
    conn = http.client.HTTPConnection(HOST, port, timeout=timeout)
    beginning = time.perf_counter()
    try:
        conn.request("GET", path, headers=request_headers)
        result = conn.getresponse()
        raw = result.read(MAX_BODY + 1)
        if len(raw) > MAX_BODY:
            raise CheckFailure("response exceeded fixture size limit")
        headers = {name.lower(): value for name, value in result.getheaders()
                   if name.lower() in ("content-type", "cache-control", "retry-after")}
        return Response(result.status, raw, headers, (time.perf_counter() - beginning) * 1000)
    except (OSError, TimeoutError, http.client.HTTPException):
        raise CheckFailure("loopback HTTP request failed") from None
    finally:
        conn.close()


def json_body(raw: bytes):
    try:
        return json.loads(raw)
    except (ValueError, UnicodeError):
        raise CheckFailure("expected JSON fixture response") from None


def sensitive_keys(value):
    if isinstance(value, dict):
        return any(k in SENSITIVE_KEYS or sensitive_keys(v) for k, v in value.items())
    if isinstance(value, list):
        return any(sensitive_keys(v) for v in value)
    return False


def assert_no_secret(response: Response, forbidden: tuple[str, ...]) -> None:
    if any(item.encode() in response.raw for item in forbidden if item):
        raise CheckFailure("response contained forbidden fixture data")
    if any(signature in response.raw.lower() for signature in
           (b"java.lang.", b"org.springframework.", b"mongodb://", b"mongodb+srv://",
            b"exception in thread", b"stacktrace")):
        raise CheckFailure("response disclosed internal implementation details")


def assert_identity(response: Response, email: str, forbidden: tuple[str, ...]) -> None:
    assert_no_secret(response, forbidden)
    if response.status != 200:
        raise CheckFailure("fixture identity/profile not available")
    doc = json_body(response.raw)
    if not isinstance(doc, dict) or doc.get("email") != email or sensitive_keys(doc):
        raise CheckFailure("fixture identity/profile echoed incorrect owner or private fields")


def verify_health(response: Response, expected: int) -> None:
    body = ALLOWED_HEALTH if expected == 200 else None
    if response.status != expected or body is None or response.raw.strip().lower() != body or "no-store" not in response.headers.get("cache-control","").lower():
        raise CheckFailure("unexpected liveness response")


def verify_ready(response: Response, expected: int) -> None:
    if response.status != expected or response.raw.strip().lower() != ALLOWED_READY[expected] or "no-store" not in response.headers.get("cache-control","").lower():
        raise CheckFailure("unexpected readiness response")
    assert_no_secret(response, (A, B))


def verify_admission(response: Response, forbidden: tuple[str, ...]) -> None:
    assert_no_secret(response, forbidden)
    if response.status != 503:
        raise CheckFailure("unexpected overload response")
    if response.headers.get("retry-after") != "1" or "no-store" not in response.headers.get("cache-control","").lower():
        raise CheckFailure("503 admission response missing Retry-After")
    if response.raw.strip().lower() != b"unavailable":
        raise CheckFailure("invalid overload response body")


def percentile(values: list[float], fraction: float) -> float:
    # Small sample nearest-rank; do not call this an SLA or robust benchmark.
    if not values:
        return 0.0
    ordered = sorted(values)
    import math
    return ordered[max(0, math.ceil(fraction * len(ordered)) - 1)]


def tiny_waves(port: int, clients: list[tuple[str, str]], passwords: tuple[str, ...]):
    if len(clients) != 2 or {email for email, _ in clients} != {A, B}:
        raise CheckFailure("only two fictional authenticated fixtures are allowed")
    admissions = 0
    for width in CONCURRENCIES:
        results = []
        def one(index: int) -> Response:
            email, cookie = clients[index % 2]
            other = B if email == A else A
            path = "/api/auth/me" if index % 4 < 2 else "/api/student-profile/" + quote(email, safe="")
            raw = probe(port, path, cookie)
            forbidden = (other, *passwords, *[c for _, c in clients])
            if raw.status == 503:
                verify_admission(raw, (A, B, *forbidden))
            else:
                assert_identity(raw, email, forbidden)
            return raw
        with ThreadPoolExecutor(max_workers=width) as pool:
            for n in range(WAVES):
                # A fresh batch never exceeds width; no sustained flood.
                results.extend(pool.map(one, range(n*width, (n+1)*width)))
        accepted = [r.duration_ms for r in results if r.status == 200]
        rejected = sum(r.status == 503 for r in results)
        admissions += rejected
        if not accepted:
            raise CheckFailure("no successful identity/profile response in bounded wave")
        print(f"PASS width={width} requests={len(results)} 200={len(accepted)} 503={rejected}"
              f" p50_ms={statistics.median(accepted):.1f} p95_ms={percentile(accepted,.95):.1f}",
              flush=True)
    if admissions == 0:
        print("OBSERVED no 503 admission response in bounded smoke; overload threshold not exercised", flush=True)
    else:
        print(f"OBSERVED {admissions} safe bounded 503 admission responses", flush=True)
    return admissions


def wait_readiness(port: int, expected: int, timeout: float = 12) -> None:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        result = probe(port, "/readyz", timeout=5)
        if result.status == expected:
            verify_ready(result, expected)
            return
        if result.status not in ALLOWED_READY:
            raise CheckFailure("unexpected readiness status while waiting")
        verify_ready(result, result.status)
        time.sleep(.5)
    raise CheckFailure("readiness did not reach expected state")


def run(args):
    jar = args.jar.expanduser().resolve()
    if not jar.is_file() or jar.suffix != ".jar":
        raise CheckFailure("trusted local validation jar missing")
    java = executable(args.java, "Java")
    mongod = executable(args.mongod, "MongoDB")
    env = clean_env()
    mongo_port, app_port = local_port(), local_port()
    while mongo_port == app_port:
        app_port = local_port()
    db = "careeros_session_validation_" + secrets.token_hex(8)
    mongo_uri = (f"mongodb://{HOST}:{mongo_port}/{db}"
                 "?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000")
    pwd_a, pwd_b = secrets.token_urlsafe(30), secrets.token_urlsafe(30)
    mongo = app = None
    with tempfile.TemporaryDirectory(prefix="careeros-operations-http-") as directory:
        db_path = Path(directory) / "db"
        db_path.mkdir()
        try:
            mongo_args = [mongod, "--bind_ip", HOST, "--port", str(mongo_port),
                          "--dbpath", str(db_path), "--setParameter",
                          "diagnosticDataCollectionEnabled=false", "--wiredTigerCacheSizeGB", "0.25"]
            if os.name != "nt":
                mongo_args.append("--nounixsocket")
            mongo = start(mongo_args, env, cwd=directory)
            wait_mongo(mongo, mongo_port)
            proc_env = dict(env, CAREEROS_SESSION_VALIDATION_PASSWORD_A=pwd_a,
                            CAREEROS_SESSION_VALIDATION_PASSWORD_B=pwd_b)
            began = time.perf_counter()
            app = start([java, "-Xms64m", "-Xmx384m", "-XX:MaxMetaspaceSize=192m",
                         "-XX:ActiveProcessorCount=2", "-jar", str(jar),
                         "--spring.profiles.active=session-validation",
                         "--careeros.release.mode=session-validation",
                         "--careeros.session-validation.enabled=true",
                         "--careeros.session-validation.synthetic-ack=true",
                         "--careeros.session-validation.accounts=" + A + "," + B,
                         "--careeros.session-validation.idle-seconds=120",
                         "--careeros.session-validation.seed=true",
                         "--careeros.hosted-pilot.enabled=false",
                         "--careeros.mail-validation.enabled=false",
                         "--careeros.auth.mailpit-enabled=false",
                         "--careeros.auth.allow-unverified-local=false",
                         "--careeros.privacy.single-instance-erase=false",
                         "--careeros.ops.readiness-enabled=true",
                         "--careeros.ops.admission-enabled=true",
                         "--server.address=" + HOST, "--server.port=" + str(app_port),
                         "--server.servlet.session.cookie.secure=false",
                         "--spring.mongodb.uri=" + mongo_uri],
                        proc_env, cwd=directory, fixture_marker=True)
            wait_app(app, app_port)
            print(f"PASS local JVM fixture boot_ms={(time.perf_counter()-began)*1000:.0f}", flush=True)
            verify_health(probe(app_port, "/healthz"), 200)
            wait_readiness(app_port, 200)
            check(True, "healthy dependency ready")
            guest = probe(app_port, "/api/auth/me")
            assert_no_secret(guest, (A, B, pwd_a, pwd_b))
            check(guest.status in (401, 403), "guest identity denied")
            alice, bob = Client(), Client()
            alice.login(app_port, A, pwd_a, "synthetic A login")
            bob.login(app_port, B, pwd_b, "synthetic B login")
            clients = [(A, alice.cookie), (B, bob.cookie)]
            passwords = (pwd_a, pwd_b)
            for email, cookie in clients:
                other = B if email == A else A
                own = probe(app_port, "/api/student-profile/" + quote(email, safe=""), cookie)
                assert_identity(own, email, (other, *passwords, alice.cookie, bob.cookie))
                cross = probe(app_port, "/api/student-profile/" + quote(other, safe=""), cookie)
                # HTTP denial, not access; response must never expose protected record fields.
                assert_no_secret(cross, (*passwords, alice.cookie, bob.cookie))
                check(cross.status in (403,404), "cross-account profile denied")
            tiny_waves(app_port, clients, passwords)
            check(probe(app_port, "/api/privacy/export", alice.cookie).status in (403,503),
                  "privacy export remains closed in fixture")
            stop(mongo)
            mongo = None
            verify_health(probe(app_port, "/healthz"), 200)
            wait_readiness(app_port, 503)
            check(True, "dependency outage not ready while JVM still live")
            denied = probe(app_port, "/api/auth/me", alice.cookie)
            assert_no_secret(denied, (A, B, *passwords, alice.cookie, bob.cookie))
            check(denied.status >= 400, "dependency outage does not serve cached authentication")
            print("PASS all bounded synthetic operational checks", flush=True)
        finally:
            stop(app)
            stop(mongo)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--jar", required=True, type=Path, help="locally built session-validation jar")
    ap.add_argument("--mongod", required=True, help="verified local Mongo executable; no URI accepted")
    ap.add_argument("--java", default="java", help="local Java executable")
    args = ap.parse_args()
    try:
        run(args)
    except CheckFailure as exc:
        print("FAIL " + str(exc), flush=True)
        return 1
    except Exception:
        # Never include raw subprocess/HTTP errors, paths, secrets or response content.
        print("FAIL operational fixture encountered an unexpected local exception", flush=True)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
