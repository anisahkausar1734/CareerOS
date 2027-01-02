"""Optional local-browser regression; every API request is intercepted; no mail or database."""
import os, json, socket, subprocess, time, urllib.request, urllib.parse
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

front = Path(__file__).resolve().parent.parent
with socket.socket() as sock:
    sock.bind(("127.0.0.1",0)); port=sock.getsockname()[1]
origin=f"http://127.0.0.1:{port}"
env=dict(os.environ,VITE_API_ORIGIN=origin)
server=subprocess.Popen(["node","node_modules/vite/bin/vite.js","--host","127.0.0.1","--port",str(port),"--strictPort"],
    cwd=front,env=env,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
EMAIL="mailbox@fixture-college.edu"
VERIFY="V"*43; RESET="R"*43
PASSWORD="SyntheticPass123!"; NEXT="SyntheticPass456!"
state={"registered":False,"verified":False,"signed":False,"password":PASSWORD}
calls=[]; unexpected=[]; errors=[]
account={"email":EMAIL,"fullName":"Mail validation","role":"STUDENT","emailVerified":True,"mailValidation":True}
def respond(route):
    req=route.request
    if not req.url.startswith(origin+"/"):
        unexpected.append(req.url);route.abort();return
    path=urllib.parse.urlparse(req.url).path
    if not path.startswith("/api/"):route.continue_();return
    calls.append((req.method,path));status=200;result={}
    if path=="/api/auth/csrf":result={"token":"mock-csrf","headerName":"X-CSRF-TOKEN"}
    elif path=="/api/auth/me":status=200 if state["signed"] else 401;result=account if state["signed"] else {}
    elif path=="/api/auth/signup":
        data=req.post_data_json
        assert data=={"email":EMAIL}
        state["registered"]=True
        status=201;result={"success":True}
    elif path=="/api/auth/verification/confirm":
        data=req.post_data_json
        if not state["registered"] or data["token"]!=VERIFY:status=400
        else:state.update(verified=True,password=data["newPassword"],signed=False)
    elif path=="/api/auth/login":
        data=req.post_data_json
        if state["verified"] and data["email"]==EMAIL and data["password"]==state["password"]:
            state["signed"]=True;result=account
        else:status=401
    elif path=="/api/auth/logout":state["signed"]=False;status=204
    elif path=="/api/auth/password/reset/request":
        result={"message":"If an eligible account exists and delivery is configured, a code can be sent."}
    elif path=="/api/auth/password/reset/confirm":
        data=req.post_data_json
        if data["token"]!=RESET:status=400
        else:state.update(password=data["newPassword"],signed=False)
    else:unexpected.append(req.method+" "+path);status=403
    route.fulfill(status=status,content_type="application/json",body=json.dumps(result) if status!=204 else "")
def report(text):print("PASS",text,flush=True)
try:
    for _ in range(100):
        try:
            with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(origin,timeout=.5) as response:
                if response.status==200:break
        except OSError:time.sleep(.2)
    else:raise RuntimeError("Local Vite test server not ready")
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE") or None,
            args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"],headless=True)
        context=browser.new_context(viewport={"width":1200,"height":900});context.route("**/*",respond)
        page=context.new_page();page.on("pageerror",lambda exc:errors.append(str(exc)))
        page.goto(origin+"/",wait_until="networkidle")
        page.get_by_role("link",name="Create an account",exact=True).click()
        page.get_by_label("Personal email").fill("a..b@example.test")
        expect(page.locator("input[name=password]")).to_have_count(0)
        before=len([p for m,p in calls if p=="/api/auth/signup"])
        page.get_by_role("button",name="Continue to verification",exact=True).click()
        expect(page.get_by_label("Personal email")).to_have_attribute("aria-invalid","true")
        assert len([p for m,p in calls if p=="/api/auth/signup"])==before
        page.get_by_label("Personal email").fill(EMAIL)
        page.get_by_role("button",name="Continue to verification",exact=True).click()
        page.wait_for_url("**/verify-email")
        expect(page.get_by_role("button",name="Request verification code")).not_to_be_visible()
        page.get_by_label("One-time code").fill(VERIFY)
        page.get_by_label("New password (at least 12 characters)").fill("é"*37)
        page.get_by_label("Confirm password").fill("é"*37)
        page.get_by_role("button",name="Verify and set password").click()
        expect(page.get_by_label("New password (at least 12 characters)")).to_have_attribute("aria-invalid","true")
        assert not state["verified"]
        page.get_by_label("One-time code").fill("INVALID")
        page.get_by_label("New password (at least 12 characters)").fill(PASSWORD)
        page.get_by_label("Confirm password").fill(PASSWORD)
        page.get_by_role("button",name="Verify and set password").click()
        expect(page.get_by_label("One-time code")).to_have_attribute("aria-invalid","true")
        assert not state["verified"]
        page.get_by_label("One-time code").fill(VERIFY)
        page.get_by_label("New password (at least 12 characters)").fill(PASSWORD)
        page.get_by_label("Confirm password").fill(PASSWORD)
        page.get_by_role("button",name="Verify and set password").click()
        page.wait_for_url(origin+"/");expect(page.get_by_role("button",name="Sign in")).to_be_visible()
        assert state["verified"];report("approved fictional signup and one-time verification form")
        def login(password):
            page.get_by_label("Email Address").fill(EMAIL)
            page.get_by_label("Password",exact=True).fill(password)
            page.get_by_role("button",name="Sign in").click()
        login(PASSWORD);page.wait_for_url("**/account-security")
        expect(page.get_by_text("Controlled email validation only")).to_be_visible()
        assert page.locator(".career-sidebar").count()==0
        assert page.get_by_role("button",name="Erase my local account").count()==0
        assert page.get_by_role("button",name="Dark mode").count()==1
        report("auth-only account security; no student workspace or privacy deletion UI")
        page.goto(origin+"/dashboard",wait_until="networkidle")
        page.wait_for_url("**/account-security")
        expect(page.get_by_text("Controlled email validation only")).to_be_visible()
        assert not any("/api/student-profile" in path for _,path in calls)
        report("direct student route redirects without a profile request")
        page.get_by_role("button",name="Sign out this session").click()
        page.wait_for_url(origin+"/")
        page.get_by_role("link",name="Forgot password?").click()
        page.get_by_label("Email",exact=True).fill(EMAIL)
        page.get_by_role("button",name="Request reset code").click()
        expect(page.get_by_role("status")).to_be_visible()
        page.get_by_label("One-time code").fill(RESET)
        page.get_by_label("New password (at least 12 characters)").fill(NEXT)
        page.get_by_label("Confirm password").fill(NEXT)
        page.get_by_role("button",name="Reset password",exact=True).click()
        page.wait_for_url(origin+"/")
        login(PASSWORD);expect(page.get_by_role("alert")).to_be_visible()
        login(NEXT);page.wait_for_url("**/account-security")
        expect(page.get_by_text("Controlled email validation only")).to_be_visible()
        report("local recovery form; prior password denied and new password accepted by mock")
        assert not errors and not unexpected,(errors,unexpected)
        report(f"{len(calls)} mocked requests; no actual email, student records, external requests or uncaught errors")
        browser.close()
finally:
    server.terminate()
    try:server.wait(timeout=5)
    except subprocess.TimeoutExpired:server.kill()
