"""Actual production-built React UI against intercepted synthetic API fixtures.
No backend, provider, real mailbox, credentials, or external network."""
from datetime import datetime, timedelta, timezone
from http.server import SimpleHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
from threading import Thread
from urllib.parse import urlsplit
import json, os
from playwright.sync_api import sync_playwright,expect

DIST=Path(__file__).resolve().parent.parent/"dist"
ACCESS="ab"*32
ACCOUNT="validation@example.test"
PASSWORD="Fictional-only-password"
QUESTION="A fictional third-year CSE student knows basic Python. What three steps should they take to prepare for a backend internship?"
def stamp():return (datetime.now(timezone.utc)+timedelta(minutes=3)).isoformat()
class Static(SimpleHTTPRequestHandler):
    def __init__(self,*args,**kwargs):super().__init__(*args,directory=str(DIST),**kwargs)
    def do_GET(self):
        if self.path=="/hosted-validation":self.path="/index.html"
        super().do_GET()
    def log_message(self,*args):pass

server=ThreadingHTTPServer(("127.0.0.1",0),Static)
origin=f"http://127.0.0.1:{server.server_port}"
Thread(target=server.serve_forever,daemon=True).start()
with sync_playwright() as pw:
    for provider in ["jsearch","github","groq","mail"]:
        browser=pw.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"])
        ctx=browser.new_context(viewport={"width":390,"height":844} if provider=="mail" else {"width":1366,"height":900})
        page=ctx.new_page()
        page.clock.install()
        calls=[]; errors=[]; unexpected=[]; state={"preview":None,"saved":None}
        page.on("pageerror",lambda error:errors.append(str(error)))
        def respond(route):
            req=route.request; url=urlsplit(req.url); path=url.path
            if f"{url.scheme}://{url.netloc}"!=origin:
                unexpected.append("outside");return route.abort()
            if not path.startswith("/api/"):return route.continue_()
            calls.append(path)
            def reply(value=None,status=200):route.fulfill(status=status,content_type="application/json",body="" if status==204 else json.dumps(value or {}))
            if req.headers.get("x-careeros-validation-access")!=ACCESS:return reply({},403)
            body=json.loads(req.post_data or "{}")
            if req.method=="POST":assert req.headers.get("x-csrf-token")=="fictional-csrf"
            if path=="/api/hosted-validation/capabilities":return reply({"provider":provider,"mode":"mail" if provider=="mail" else "integration","account":ACCOUNT,"expiresAt":stamp()})
            if path=="/api/auth/csrf":return reply({"headerName":"X-CSRF-TOKEN","token":"fictional-csrf"})
            if path=="/api/auth/login":
                assert body=={"email":ACCOUNT,"password":PASSWORD}
                return reply({"success":True,"email":ACCOUNT,"emailVerified":True})
            if path=="/api/auth/logout":return reply(status=204)
            if path=="/api/auth/signup" and provider=="mail":
                assert body=={"fullName":"Mail validation","email":ACCOUNT,"password":PASSWORD}
                return reply({},201)
            if path=="/api/auth/password/reset/request" and provider=="mail":
                assert body=={"email":ACCOUNT};return reply({})
            if path=="/api/auth/password/reset/confirm" and provider=="mail":
                assert body=={"token":"a"*43,"newPassword":PASSWORD};return reply({})
            if path=="/api/jobs/search" and provider=="jsearch":
                assert body=={"role":"Software Engineer","city":"India","workMode":"","employmentType":"","experience":"","dreamCompany":""}
                return reply({"jobs":[{}],"cacheHit":False,"fetchedAt":stamp()})
            if path=="/api/project-evidence/analyze" and provider=="github":
                assert body=={"repositoryUrl":"https://github.com/gabrielecirulli/2048","refresh":False,"projectId":None,"inspectSource":True,"inspectArchive":True}
                return reply({"repositoryUrl":body["repositoryUrl"],"treeStatus":"READY","sourceStatus":"READY","archiveCoverage":{"scopeCoverage":{"totalRegularFiles":34,"candidateSourceFiles":7,"inspectedUniqueFiles":7}}})
            if path=="/api/ai/copilot/status" and provider=="groq":return reply({"enabled":True,"model":"openai/gpt-oss-20b"})
            if path=="/api/ai/copilot/preview" and provider=="groq":
                assert set(body)=={"operationId","question","language","includeProfile","regenerate"}
                assert body["question"]==QUESTION and body["language"]=="ENGLISH" and body["includeProfile"] is False and body["regenerate"] is False
                state["preview"]=body
                return reply({**body,"includeFeatureContext":False,"feature":"COPILOT","systemInstruction":"Synthetic instruction only","userPayload":json.dumps({"question":QUESTION}),"previewToken":"synthetic-token","expiresAt":stamp(),"provider":"GroqCloud","model":"openai/gpt-oss-20b","cached":False})
            if path=="/api/ai/copilot/generate" and provider=="groq":
                assert body=={**state["preview"],"previewToken":"synthetic-token","adultConfirmed":True,"consent":True}
                state["saved"]={"id":"synthetic-result","status":"SUCCEEDED","generatedAt":stamp(),"answer":{"answer":"Fictional guidance only","nextSteps":["Practice"],"uncertainties":[]}}
                return reply(state["saved"])
            if path=="/api/ai/copilot/results" and provider=="groq":return route.fulfill(status=200,content_type="application/json",body=json.dumps([state["saved"]]))
            unexpected.append(path);return reply({},403)
        ctx.route("**/*",respond)
        page.goto(origin+"/hosted-validation",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="CareerOS hosted validation console")).to_be_visible(timeout=30000)
        assert not calls
        page.get_by_label("Operator validation access secret",exact=False).fill("c"*64)
        page.get_by_role("button",name="Unlock validation console").click()
        expect(page.get_by_role("alert")).to_be_visible()
        expect(page.get_by_role("button",name="Sign in",exact=True)).to_have_count(0)
        page.get_by_label("Operator validation access secret",exact=False).fill(ACCESS)
        page.get_by_role("button",name="Unlock validation console").click()
        expect(page.get_by_text(ACCOUNT,exact=True)).to_be_visible()
        assert calls.count("/api/hosted-validation/capabilities")==2
        assert not any(x.startswith(("/api/jobs","/api/project-evidence","/api/ai/")) for x in calls)
        for other,label in [("jsearch","JSearch: fixed public search"),("github","GitHub: fixed public repository"),("groq","Groq: fictional context-free question")]:
            expect(page.get_by_role("heading",name=label)).to_have_count(0)
        page.get_by_label("Approved test account password").fill(PASSWORD)
        page.get_by_role("button",name="Sign in",exact=True).click()
        expect(page.get_by_text("Signed in and verified.",exact=True)).to_be_visible()
        if provider=="jsearch":
            page.get_by_role("button",name="Run one jobs search").click()
            expect(page.get_by_text("Jobs: 1 listings",exact=False)).to_be_visible()
            expect(page.get_by_role("button",name="Run one jobs search")).to_be_disabled()
        elif provider=="github":
            page.get_by_role("button",name="Review public repository once").click()
            expect(page.get_by_text("Regular files",exact=True)).to_be_visible()
        elif provider=="groq":
            page.get_by_role("button",name="Check AI availability").click()
            page.get_by_role("button",name="Prepare exact preview").click()
            expect(page.get_by_text("Synthetic instruction only",exact=True)).to_be_visible()
            gen=page.get_by_role("button",name="Authorize and generate once")
            expect(gen).to_be_disabled()
            page.get_by_label("I confirm I am at least 18 years old.").check()
            expect(gen).to_be_disabled()
            page.get_by_label("I reviewed both exact messages",exact=False).check()
            gen.click()
            expect(page.get_by_text("Fictional guidance only",exact=True)).to_be_visible()
            page.get_by_role("button",name="Load saved responses",exact=False).click()
            page.get_by_role("button",name="Open saved response",exact=False).click()
            assert calls.count("/api/ai/copilot/generate")==1
        else:
            page.get_by_label("Initial password for new test account").fill(PASSWORD)
            page.get_by_role("button",name="Create test account and request verification").click()
            expect(page.get_by_text("Signup request completed.",exact=False)).to_be_visible()
            page.get_by_role("button",name="Request password reset code").click()
            page.get_by_label("Code purpose").select_option("reset")
            page.get_by_label("One-time code from approved inbox").fill("a"*43)
            page.get_by_label("Choose the new password",exact=False).fill(PASSWORD)
            page.get_by_label("Confirm password",exact=True).fill(PASSWORD)
            page.get_by_role("button",name="Confirm password reset").click()
            expect(page.get_by_text("Code confirmed.",exact=False)).to_be_visible()
        if provider=="groq":
            before=len(calls)
            page.clock.fast_forward(4*60*1000)
            expect(page.get_by_role("button",name="Unlock validation console")).to_be_visible()
            expect(page.get_by_text(ACCOUNT,exact=True)).to_have_count(0)
            expect(page.get_by_text("Fictional guidance only",exact=True)).to_have_count(0)
            expect(page.get_by_role("alert")).to_contain_text("Validation expired")
            assert len(calls)==before
        else:
            page.get_by_role("button",name="Lock console and forget access").click()
            expect(page.get_by_role("button",name="Unlock validation console")).to_be_visible()
        assert page.get_by_label("Operator validation access secret",exact=False).input_value()==""
        assert not errors and not unexpected
        print("PASS hosted validation console synthetic", provider,flush=True)
        ctx.close()
        browser.close()
server.shutdown()
