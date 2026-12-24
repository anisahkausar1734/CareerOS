"""No Mongo/Java needed: exercise the harness using a disposable loopback HTTP fixture."""
import json
import threading
import time
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import quote

import operational_http_validation as h


class Fixture(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def do_GET(self):
        cookie = self.headers.get("Cookie", "")
        email = h.A if cookie == "JSESSIONID=fixture-a" else h.B if cookie == "JSESSIONID=fixture-b" else None
        with self.server.lock:
            self.server.active += 1
            self.server.peak = max(self.server.peak, self.server.active)
            if self.path in h.PROTECTED_PATHS:
                self.server.requests += 1
        try:
            time.sleep(.01)
            status, raw = 404, b""
            retry = False
            if self.path == "/healthz": status, raw = 200, b"ok"
            elif self.path == "/readyz":
                if self.headers.get("Accept") != "text/plain": status, raw = 406, b""
                else:
                    status = 503 if self.server.outage else 200
                    raw = b"unavailable" if self.server.outage else b"ready"
            elif self.path in h.PROTECTED_PATHS:
                if not email: status, raw = 401, b""
                elif self.path not in ("/api/auth/me", "/api/student-profile/" + quote(email, safe="")):
                    status, raw = 403, b""
                elif self.server.admit_once:
                    with self.server.lock:
                        if self.server.requests == 2:
                            status, raw, retry = 503, b"unavailable", True
                        else:
                            status, raw = 200, json.dumps({"email": email}).encode()
                else:
                    status, raw = 200, json.dumps({"email": email}).encode()
            self.send_response(status)
            self.send_header("Content-Type", "text/plain" if self.path in ("/healthz","/readyz") or retry else "application/json")
            self.send_header("Cache-Control", "no-store")
            if retry:
                self.send_header("Retry-After", "1")
            self.send_header("Content-Length", str(len(raw)))
            self.end_headers()
            self.wfile.write(raw)
        finally:
            with self.server.lock:
                self.server.active -= 1


class HarnessTest(unittest.TestCase):
    def setUp(self):
        self.server = ThreadingHTTPServer((h.HOST, 0), Fixture)
        self.server.lock = threading.Lock()
        self.server.active = self.server.peak = self.server.requests = 0
        self.server.outage = self.server.admit_once = False
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.port = self.server.server_address[1]

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=2)

    def test_loopback_health_readiness_and_outage(self):
        h.verify_health(h.probe(self.port, "/healthz"), 200)
        h.wait_readiness(self.port, 200)
        self.server.outage = True
        h.wait_readiness(self.port, 503)
        h.verify_health(h.probe(self.port, "/healthz"), 200)

    def test_bounded_wave_count_and_concurrency_and_both_identities(self):
        clients = [(h.A,"fixture-a"), (h.B,"fixture-b")]
        self.assertEqual(0, h.tiny_waves(self.port, clients, ("fake-a-secret","fake-b-secret")))
        self.assertEqual(14, self.server.requests)
        self.assertLessEqual(self.server.peak, 4)

    def test_mock_admission_response_counted_without_retry(self):
        self.server.admit_once = True
        self.assertEqual(1,h.tiny_waves(self.port,[(h.A,"fixture-a"),(h.B,"fixture-b")],("fake-secret",)))
        self.assertEqual(14,self.server.requests)
        self.assertLessEqual(self.server.peak,4)

    def test_rejects_nonfixture_paths_ports_and_cookies_before_http(self):
        for port, path, cookie in [(self.port, "https://example.test", None),
                                    (8080, "/healthz", None),
                                    ("https://example.test", "/healthz", None),
                                    (self.port, "/healthz", "bad\r\n")]:
            with self.assertRaises(h.CheckFailure):
                h.probe(port, path, cookie)
        self.assertEqual(0, self.server.requests)

    def test_admission_contract_and_leak_refusal(self):
        good = h.Response(503,b"unavailable",{"retry-after":"1","cache-control":"no-store"},10)
        h.verify_admission(good, ("fake-secret",))
        for bad in (h.Response(503,b"unavailable",{},10),
                    h.Response(503,b"fake-secret",{"retry-after":"1"},10),
                    h.Response(503,b"{\"trace\":\"private\"}",{"retry-after":"1"},10)):
            with self.assertRaises(h.CheckFailure): h.verify_admission(bad,("fake-secret",))
        wrong = h.Response(200,json.dumps({"email":h.B}).encode(),{},1)
        exposed = h.Response(200,json.dumps({"email":h.A,"ownerAccountId":"private"}).encode(),{},1)
        for bad in (wrong,exposed):
            with self.assertRaises(h.CheckFailure): h.assert_identity(bad,h.A,(h.B,))

    def test_unready_and_liveness_cache_contract(self):
        for response in (h.Response(200,b"ready",{},1),h.Response(200,b"other",{"cache-control":"no-store"},1)):
            with self.assertRaises(h.CheckFailure): h.verify_ready(response,200)


if __name__ == "__main__":
    unittest.main()
