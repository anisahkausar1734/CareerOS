#!/usr/bin/env python3
"""Synthetic HTTP integration: isolated loopback Mongo and two Java app processes.

No external URLs, provider calls, supplied database credentials, or live account data.
Uses only local executables and Python standard library. Outputs check labels/statuses,
never password, cookie, CSRF token, response body or server logs.
"""
from __future__ import annotations

import argparse
import http.client
import hashlib
import json
import os
from pathlib import Path
import secrets
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
from http.cookies import SimpleCookie
from urllib.parse import quote

HOST = "127.0.0.1"
A = "session-a@example.test"
B = "session-b@example.test"
COOKIE = "JSESSIONID"
MAX_BODY = 1_048_576


class CheckFailure(Exception):
    """Only fixed safe check names/status numbers belong in this exception."""


def check(condition, label):
    if not condition:
        raise CheckFailure(label)
    print("PASS " + label, flush=True)


def local_port():
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind((HOST, 0))
        p = s.getsockname()[1]
    if p in (27017, 8080):
        return local_port()
    return p


def clean_env():
    # Deliberately drop inherited cloud credentials, API keys, JVM agents, Spring
    # overrides, mail, Atlas, and proxy/remote connectivity settings.
    keys = ("PATH", "SystemRoot", "SYSTEMROOT", "WINDIR", "COMSPEC", "PATHEXT",
            "HOME", "USERPROFILE", "TEMP", "TMP", "TMPDIR", "LANG", "LC_ALL",
            "LD_LIBRARY_PATH")
    return {k: os.environ[k] for k in keys if k in os.environ}


def executable(name, label):
    candidate = shutil.which(str(name)) or str(name)
    path = Path(candidate).expanduser().resolve()
    if not path.is_file():
        raise CheckFailure(label + " executable not found")
    return str(path)


def start(cmd, env, *, cwd=None, fixture_marker=False):
    process = subprocess.Popen(cmd, env=env, stdin=subprocess.DEVNULL,
                               stdout=subprocess.PIPE if fixture_marker else subprocess.DEVNULL,
                               stderr=subprocess.STDOUT if fixture_marker else subprocess.DEVNULL,
                               shell=False, cwd=cwd)
    process.fixture_ready = None
    if fixture_marker:
        marker = threading.Event()
        process.fixture_ready = marker
        def drain():
            # Consume only the fixed readiness marker; discard every raw log line.
            # Never pass child output to stdout, files or user messages.
            for line in process.stdout:
                if b"CAREEROS_SESSION_FIXTURE_READY" in line:
                    marker.set()
            process.stdout.close()
        threading.Thread(target=drain, daemon=True).start()
    return process


def stop(process):
    if process and process.poll() is None:
        process.terminate()
        try:
            process.wait(timeout=12)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait(timeout=12)


def wait_mongo(process, port, timeout=25):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise CheckFailure("disposable local Mongo exited before startup")
        try:
            with socket.create_connection((HOST, port), timeout=0.5):
                time.sleep(0.25)
                if process.poll() is not None:
                    raise CheckFailure("disposable Mongo failed to claim its port")
                return
        except OSError:
            time.sleep(0.25)
    raise CheckFailure("disposable local Mongo did not become ready")


class Client:
    def __init__(self, cookie=None):
        self.cookie = cookie

    def request(self, port, path, method="GET", payload=None, csrf=None,
                *, timeout=8):
        # Direct numeric loopback only; no proxy, no redirects, no arbitrary URL.
        if not path.startswith("/") or not isinstance(port, int):
            raise CheckFailure("invalid harness request")
        headers = {"Accept": "application/json"}
        if self.cookie:
            headers["Cookie"] = f"{COOKIE}={self.cookie}"
        if csrf:
            name, token = csrf
            if name.lower() != "x-csrf-token" or not isinstance(token, str):
                raise CheckFailure("unexpected CSRF response format")
            headers[name] = token
        data = None
        if payload is not None:
            headers["Content-Type"] = "application/json"
            data = json.dumps(payload).encode("utf-8")
        conn = http.client.HTTPConnection(HOST, port, timeout=timeout)
        try:
            conn.request(method, path, body=data, headers=headers)
            response = conn.getresponse()
            raw = response.read(MAX_BODY + 1)
            if len(raw) > MAX_BODY:
                raise CheckFailure("response exceeded fixture size limit")
            attrs = []
            for name, value in response.getheaders():
                if name.lower() == "set-cookie":
                    parsed = SimpleCookie()
                    parsed.load(value)
                    if COOKIE in parsed:
                        item = parsed[COOKIE]
                        attrs.append(item)
                        self.cookie = item.value or None
            doc = None
            if raw:
                try:
                    doc = json.loads(raw)
                except (ValueError, UnicodeError):
                    pass
            return response.status, doc, attrs
        finally:
            conn.close()

    def status(self, port, path, expected, label, method="GET", payload=None,
               csrf=None, timeout=8):
        status, doc, attrs = self.request(port, path, method, payload, csrf,
                                          timeout=timeout)
        accepted = (expected,) if isinstance(expected, int) else tuple(expected)
        check(status in accepted, label + f" (HTTP {status})")
        return doc, attrs

    def csrf(self, port):
        doc, _ = self.status(port, "/api/auth/csrf", 200, "CSRF endpoint")
        if not isinstance(doc, dict) or not isinstance(doc.get("token"), str):
            raise CheckFailure("CSRF token absent")
        return doc.get("headerName"), doc["token"]

    def identity(self, port, expected, label):
        doc, _ = self.status(port, "/api/auth/me", 200, label)
        check(isinstance(doc, dict) and doc.get("email") == expected,
              label + " matches synthetic identity")

    def login(self, port, email, password, label, *, csrf=None):
        token = csrf if csrf else self.csrf(port)
        old = self.cookie
        doc, attrs = self.status(port, "/api/auth/login", 200, label, "POST",
                                 {"email": email, "password": password}, token)
        check(isinstance(doc, dict) and doc.get("email") == email
              and doc.get("emailVerified") is True, label + " verified")
        check(bool(old) and bool(self.cookie) and self.cookie != old,
              label + " rotates session cookie")
        valid = [item for item in attrs if item.value == self.cookie]
        check(bool(valid) and bool(valid[-1]["httponly"])
              and valid[-1]["samesite"].lower() == "lax"
              and valid[-1]["path"] == "/" and not valid[-1]["domain"]
              and not valid[-1]["max-age"] and not valid[-1]["expires"]
              and not valid[-1]["secure"],
              label + " HttpOnly/SameSite=Lax/path=/ host-only session cookie (HTTP loopback)")
        return old


def wait_app(process, port, *, keepalive=None, timeout=120):
    deadline = time.monotonic() + timeout
    heartbeat = 0
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise CheckFailure("validation Java instance exited before startup")
        if keepalive and time.monotonic() >= heartbeat:
            for client, other_port, expected in keepalive:
                status, data, _ = client.request(other_port, "/api/auth/me")
                if status != 200 or not isinstance(data, dict) or data.get("email") != expected:
                    raise CheckFailure("active session was lost during other instance startup")
            heartbeat = time.monotonic() + 4
        try:
            status, _, _ = Client().request(port, "/healthz", timeout=1)
            if status == 200 and (process.fixture_ready is None or process.fixture_ready.is_set()):
                return
        except (OSError, TimeoutError, http.client.HTTPException):
            pass
        time.sleep(0.5)
    raise CheckFailure("validation Java instance did not become ready")


def profile(client, port, account, label):
    doc, _ = client.status(port, "/api/student-profile/" + quote(account, safe=""),
                           200, label)
    check(isinstance(doc, dict) and doc.get("email") == account,
          label + " belongs to signed-in account")


def no_session(cookie, port, label):
    Client(cookie).status(port, "/api/auth/me", (401, 403), label)


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--jar", required=True, type=Path,
                    help="trusted local backend jar built with -Psession-validation")
    ap.add_argument("--mongod", required=True, help="local MongoDB server executable; no URI is accepted")
    ap.add_argument("--java", default="java", help="local Java executable")
    ap.add_argument("--mongodump", help="optional verified local Database Tools mongodump executable")
    ap.add_argument("--mongorestore", help="optional verified local Database Tools mongorestore executable")
    args = ap.parse_args()
    jar = args.jar.expanduser().resolve()
    if not jar.is_file() or jar.suffix != ".jar":
        raise CheckFailure("local validation jar not found")
    java = executable(args.java, "Java")
    mongod = executable(args.mongod, "MongoDB")
    if bool(args.mongodump)!=bool(args.mongorestore):
        raise CheckFailure("supply both local backup tool executables or neither")
    dump=executable(args.mongodump,"mongodump") if args.mongodump else None
    restore=executable(args.mongorestore,"mongorestore") if args.mongorestore else None
    env = clean_env()
    db_port = local_port()
    a_port = local_port()
    while a_port == db_port:
        a_port = local_port()
    b_port = local_port()
    while b_port in (db_port, a_port):
        b_port = local_port()
    db = "careeros_session_validation_" + secrets.token_hex(8)
    uri = (f"mongodb://{HOST}:{db_port}/{db}"
           "?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000")
    pwd_a = secrets.token_urlsafe(30)
    pwd_b = secrets.token_urlsafe(30)
    new_a = secrets.token_urlsafe(30)
    mongo = instance_a = instance_b = None
    with tempfile.TemporaryDirectory(prefix="careeros-session-http-") as directory:
        db_path = Path(directory) / "db"
        db_path.mkdir()

        def app(port, *, seed=False, database_uri=uri):
            proc_env = dict(env)
            if seed:
                proc_env.update(CAREEROS_SESSION_VALIDATION_PASSWORD_A=pwd_a,
                                CAREEROS_SESSION_VALIDATION_PASSWORD_B=pwd_b)
            return start([java, "-Xms64m","-Xmx384m","-XX:MaxMetaspaceSize=192m","-XX:ActiveProcessorCount=2","-jar", str(jar),
                          "--spring.profiles.active=session-validation",
                          "--careeros.release.mode=session-validation",
                          "--careeros.session-validation.enabled=true",
                          "--careeros.session-validation.synthetic-ack=true",
                          "--careeros.session-validation.accounts=" + A + "," + B,
                          "--careeros.session-validation.idle-seconds=45",
                          "--careeros.session-validation.seed=" + str(seed).lower(),
                          "--careeros.hosted-pilot.enabled=false",
                          "--careeros.mail-validation.enabled=false",
                          "--careeros.auth.mailpit-enabled=false",
                          "--careeros.auth.allow-unverified-local=false",
                          "--careeros.privacy.single-instance-erase=false",
                          "--server.address=" + HOST,
                          "--server.port=" + str(port),
                          "--server.servlet.session.cookie.secure=false",
                          "--spring.mongodb.uri=" + database_uri], proc_env, cwd=directory, fixture_marker=seed)

        try:
            print("Starting disposable loopback Mongo and isolated validation instances", flush=True)
            mongo_args=[mongod,"--bind_ip",HOST,"--port",str(db_port),"--dbpath",str(db_path),
                        "--setParameter","diagnosticDataCollectionEnabled=false","--wiredTigerCacheSizeGB","0.25"]
            if os.name!="nt":mongo_args.append("--nounixsocket")
            mongo = start(mongo_args, env, cwd=directory)
            wait_mongo(mongo, db_port)
            instance_a = app(a_port, seed=True)
            wait_app(instance_a, a_port)
            # Before a fixture login, prove public session endpoints aren't
            # accidentally permissive without auth or CSRF.
            no_session(None, a_port, "anonymous identity denied")
            alice = Client()
            pre_token = alice.csrf(a_port)
            pre_cookie = alice.cookie
            check(bool(pre_cookie), "anonymous CSRF creates a session cookie")
            alice.status(a_port, "/api/auth/login", (401,403), "login without CSRF denied",
                         "POST", {"email": A, "password": pwd_a})
            alice.login(a_port, A, pwd_a, "account A signs in", csrf=pre_token)
            no_session(pre_cookie, a_port, "pre-login cookie cannot be replayed")
            alice.identity(a_port, A, "A authenticated immediately after login")
            alice.status(a_port, "/api/auth/password/change", (401,403),
                         "pre-login CSRF token cannot change credentials", "POST",
                         {"currentPassword": pwd_a, "newPassword": new_a}, pre_token)
            alice.identity(a_port, A, "A authenticated at instance 1")
            profile(alice, a_port, A, "A profile read")
            alice.status(a_port, "/api/student-profile/" + quote(B, safe=""),
                         (403, 404), "A cannot read B profile")
            # Ensure startup mode is closed beyond named fixture endpoints.
            for path, label in (("/api/auth/signup", "signup"),
                                ("/api/auth/verification/request", "verification"),
                                ("/api/auth/password/reset/request", "recovery")):
                alice.status(a_port, path, (403, 503), label + " closed in validation",
                             "POST", {"email": A}, alice.csrf(a_port))
            alice.status(a_port, "/api/student-profile", (403, 503),
                         "profile writes closed in validation", "POST", {}, alice.csrf(a_port))
            for path, label in (("/api/privacy/export", "private export"),
                                ("/api/resumes/file", "PDF download"),
                                ("/api/portfolio/me", "portfolio"),
                                ("/api/opportunities/context", "opportunities")):
                alice.status(a_port, path, (403, 503), label + " closed in validation")
            # Start independent JVM; use same DB and the original cookie.
            instance_b = app(b_port)
            wait_app(instance_b, b_port, keepalive=[(alice, a_port, A)])
            alice.identity(b_port, A, "same cookie authenticates at instance 2")
            profile(alice, b_port, A, "A profile survives instance switch")
            # The CSRF token obtained on instance 1 must be recognized by 2.
            cross_token = alice.csrf(a_port)
            alice.status(b_port, "/api/auth/password/change", (400, 409),
                         "instance 2 accepts instance 1 CSRF (bad current password rejected)",
                         "POST", {"currentPassword": secrets.token_urlsafe(30),
                                  "newPassword": new_a}, cross_token)
            old_a_cookie = alice.cookie

            bob = Client()
            bob.login(b_port, B, pwd_b, "account B signs in")
            bob.identity(a_port, B, "B authenticated at instance 1")
            profile(bob, a_port, B, "B profile read")
            bob.status(b_port, "/api/student-profile/" + quote(A, safe=""),
                       (403, 404), "B cannot read A profile")
            # Restart only instance 1. Keep the original session warm on 2.
            stop(instance_a)
            instance_a = app(a_port)
            wait_app(instance_a, a_port, keepalive=[(alice, b_port, A), (bob, b_port, B)])
            alice.identity(a_port, A, "original A cookie survives JVM restart")
            profile(alice, a_port, A, "A profile survives restart")

            old_b_cookie = bob.cookie
            bob.status(a_port, "/api/auth/logout", 204, "logout accepted on other instance",
                       "POST", {}, bob.csrf(b_port))
            no_session(old_b_cookie, b_port, "logout revoked cookie at instance 2")
            no_session(old_b_cookie, a_port, "logout revoked cookie at restarted instance 1")
            alice.identity(a_port, A, "logging out B does not log out A")

            # Independent A session; change the password with first cookie and
            # verify both old sessions revoked on both processes.
            alice_other = Client()
            alice_other.login(b_port, A, pwd_a, "second independent A login")
            other_cookie = alice_other.cookie
            alice.status(a_port, "/api/auth/password/change", 200,
                         "password change accepted with correct current password",
                         "POST", {"currentPassword": pwd_a, "newPassword": new_a}, alice.csrf(b_port))
            for old_cookie in (old_a_cookie, other_cookie):
                no_session(old_cookie, a_port, "old A cookie rejected at instance 1 after password change")
                no_session(old_cookie, b_port, "old A cookie rejected at instance 2 after password change")

            bad = Client()
            bad.status(a_port, "/api/auth/login", 401, "old password rejected",
                       "POST", {"email": A, "password": pwd_a}, bad.csrf(a_port))
            renewed = Client()
            renewed.login(a_port, A, new_a, "new password signs in")
            renewed.identity(b_port, A, "new A session accepted by second instance")
            idle_cookie = renewed.cookie
            print("Waiting for configured 45-second idle expiry without touching session", flush=True)
            time.sleep(48)
            no_session(idle_cookie, b_port, "idle-expired cookie rejected at instance 2")
            no_session(idle_cookie, a_port, "idle-expired cookie rejected at instance 1")

            if dump and restore:
                source_active=Client();source_active.login(a_port,A,new_a,"active source session before backup")
                active_backup_cookie=source_active.cookie
                # Freeze all synthetic writers before the backup. Never back up live auth sessions/tokens.
                stop(instance_b);stop(instance_a);instance_b=instance_a=None
                archive=Path(directory)/"fixture.archive.gz"
                local_uri=f"mongodb://{HOST}:{db_port}/"
                def tool(command,label):
                    result=subprocess.run(command,env=env,cwd=directory,stdin=subprocess.DEVNULL,
                                          stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,timeout=60)
                    check(result.returncode==0,label)
                tool([dump,"--uri="+local_uri,"--db="+db,"--gzip","--archive="+str(archive),
                      "--excludeCollection=careeros_session_validation","--excludeCollection=account_tokens",
                      "--excludeCollection=auth_rate_windows"],"quiesced scoped synthetic backup completed")
                def checksum():
                    with archive.open("rb") as f:return hashlib.sha256(f.read()).hexdigest()
                before=checksum()
                check(archive.stat().st_size>0 and checksum()==before,"backup archive nonempty and SHA256 verified")
                restored_db="careeros_session_validation_restore_"+secrets.token_hex(8)
                tool([restore,"--uri="+local_uri,"--gzip","--archive="+str(archive),
                      "--nsInclude="+db+".*","--nsFrom="+db+".*","--nsTo="+restored_db+".*",
                      "--stopOnError"],"restored backup into new isolated namespace (no drop)")
                restored_uri=(local_uri+restored_db+"?serverSelectionTimeoutMS=2000&connectTimeoutMS=2000&socketTimeoutMS=2000")
                instance_a=app(a_port,database_uri=restored_uri);wait_app(instance_a,a_port)
                no_session(active_backup_cookie,a_port,"restore must not revive active source sessions")
                restored_a=Client();restored_a.login(a_port,A,new_a,"restored A accepts changed password")
                profile(restored_a,a_port,A,"restored A own profile found")
                restored_a.status(a_port,"/api/student-profile/"+quote(B,safe=""),(403,404),"restore preserves account isolation")
                restored_b=Client();restored_b.login(a_port,B,pwd_b,"restored B authenticates")
                profile(restored_b,a_port,B,"restored B own profile found")
                stop(instance_a);instance_a=None
                instance_a=app(a_port);wait_app(instance_a,a_port)
                instance_b=app(b_port);wait_app(instance_b,b_port)
                check(True,"returned to original disposable fixture DB for outage check")

            outage = Client()
            outage.login(a_port, A, new_a, "fresh A session for DB outage check")
            outage.identity(b_port, A, "fresh session works before database outage")
            stop(mongo)
            try:
                status, data, _ = outage.request(b_port, "/api/auth/me", timeout=25)
            except (TimeoutError, OSError, http.client.HTTPException):
                raise CheckFailure("database outage yielded no HTTP response; fail-closed status not proven")
            check(status in (401, 403) or 500 <= status <= 599,
                  f"database outage denies protected identity (HTTP {status})")
            check(not isinstance(data, dict) or data.get("email") != A,
                  "database outage did not return previous private identity")
            print("PASS all live HTTP checks (absolute 8h expiry covered separately by unit/codec tests; not time-waited here)", flush=True)
        finally:
            stop(instance_b)
            stop(instance_a)
            stop(mongo)


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        print("STOPPED synthetic validation; child cleanup requested", file=sys.stderr)
        sys.exit(130)
    except CheckFailure as error:
        print("FAIL " + str(error), file=sys.stderr)
        sys.exit(1)
    except Exception:
        # Avoid printing raw exceptions that may include response data or values.
        print("FAIL local integration harness encountered an unexpected error; review the last safe check label", file=sys.stderr)
        sys.exit(1)
