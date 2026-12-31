"""Production-built beta page, synthetic API interception only; no external provider, email, database or credentials."""
from datetime import datetime,timedelta,timezone
from http.server import SimpleHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
from threading import Thread
from urllib.parse import urlsplit
import json,os
from playwright.sync_api import sync_playwright,expect

DIST=Path(__file__).resolve().parent.parent/"dist"
EMAIL="synthetic-beta@example.test"
PASSWORD="Fictional-beta-password"
INVITE="ab"*32
FEATURES=["profile","skill-gap","roadmap","learning","explorer","copilot","export","withdraw"]
class Static(SimpleHTTPRequestHandler):
    def __init__(self,*a,**kw):super().__init__(*a,directory=str(DIST),**kw)
    def do_GET(self):
        if self.path=="/beta":self.path="/index.html"
        super().do_GET()
    def log_message(self,*a):pass
server=ThreadingHTTPServer(("127.0.0.1",0),Static)
origin=f"http://127.0.0.1:{server.server_port}"
Thread(target=server.serve_forever,daemon=True).start()
state={"account":False,"profile":None,"signup":False,"completed":False}
calls=[];unexpected=[];errors=[]
expiry=(datetime.now(timezone.utc)+timedelta(minutes=10)).isoformat()
def respond(route):
    req=route.request;u=urlsplit(req.url);path=u.path
    if f"{u.scheme}://{u.netloc}"!=origin:unexpected.append("external");return route.abort()
    if not path.startswith("/api/"):return route.continue_()
    calls.append((req.method,path))
    body=json.loads(req.post_data or "{}")
    def reply(value=None,status=200):route.fulfill(status=status,content_type="application/json",body="" if status==204 else json.dumps(value if value is not None else {}))
    if req.method!="GET":assert req.headers.get("x-csrf-token")=="fixture-csrf"
    if path=="/api/beta/status":return reply({"enabled":True,"expiresAt":expiry,"privacyVersion":"beta-v1","contact":"operator@example.test","features":FEATURES})
    if path=="/api/auth/csrf":return reply({"token":"fixture-csrf","headerName":"X-CSRF-TOKEN"})
    if path=="/api/auth/me":return reply({"success":True,"email":EMAIL,"emailVerified":True}) if state["account"] else reply({},401)
    if path=="/api/beta/signup":
        assert body=={"fullName":"Beta student","email":EMAIL,"password":PASSWORD,"inviteToken":INVITE,"adult":True,"privacyVersion":"beta-v1"}
        state["signup"]=True;return reply({},201)
    if path=="/api/auth/verification/confirm":
        assert state["signup"] and body=={"token":"a"*43,"newPassword":PASSWORD};return reply({})
    if path=="/api/auth/login":
        assert body=={"email":EMAIL,"password":PASSWORD};state["account"]=True;return reply({"success":True,"email":EMAIL,"emailVerified":True})
    if not state["account"]:unexpected.append(path);return reply({},401)
    if path=="/api/beta/profile":
        if req.method=="GET":return reply(state["profile"]) if state["profile"] else reply({},404)
        assert req.method in ("POST","PUT") and set(body)=={"fullName","degree","branch","currentYear","graduationYear","dreamRole","exploring","nextGoal","weeklyHours","skills"}
        assert body["fullName"]=="Beta student" and body["skills"]==["Python","SQL"]
        state["profile"]=body;return reply(body)
    if path=="/api/career/skill-gap/me":return reply({"targetRole":"Backend Engineer","analysisStatus":"READY","prioritySkills":["Git"],"missingSkills":["Git"],"skillMatchPercentage":30,"scoreExplanation":"Fictional declared skills."})
    if path=="/api/roadmap/me/progress":
        assert body=={"planToken":"fixture-plan","milestoneId":"fixture-id","completed":True};state["completed"]=True
    if path in ("/api/roadmap/me","/api/roadmap/me/progress"):
        return reply({"message":"Synthetic plan","planToken":"fixture-plan","milestones":[{"id":"fixture-id","title":"Practice SQL","description":"Complete a fictional activity","completed":state["completed"]}]})
    if path=="/api/resources/me":return reply({"message":"Synthetic resources","cards":[{"title":"SQL reference","practice":"Practice joins","documentation":[{"label":"Learning link","url":"https://example.test/learning"}]}]})
    if path=="/api/copilot/me":
        assert body=={"question":"Which skills should I learn next?"};return reply({"response":"Practice Git first."})
    if path=="/api/privacy/export":return reply({"profile":"synthetic"})
    if path=="/api/beta/withdraw":
        assert body=={"currentPassword":PASSWORD,"confirmation":"WITHDRAW"};state["account"]=False;return reply({"message":"Beta access withdrawn."})
    unexpected.append(path);return reply({},403)
with sync_playwright() as pw:
    browser=pw.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"])
    ctx=browser.new_context(viewport={"width":390,"height":844},accept_downloads=True);ctx.route("**/*",respond);page=ctx.new_page();page.clock.install();page.on("pageerror",lambda e:errors.append(str(e)))
    page.goto(origin+"/beta",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="CareerOS beta workspace")).to_be_visible(timeout=30000)
    page.get_by_role("button",name="Use invitation").click()
    page.get_by_label("Your email").fill(EMAIL)
    page.get_by_label("Password",exact=True).fill(PASSWORD)
    page.get_by_label("Private invitation code").fill(INVITE)
    register=page.get_by_role("button",name="Register with invitation")
    expect(register).to_be_disabled()
    page.get_by_label("I confirm I am at least 18 years old.").check()
    page.get_by_label("I have read the limited beta scope",exact=False).check()
    register.click()
    expect(page.get_by_text("If the invitation",exact=False)).to_be_visible()
    page.get_by_label("One-time code").fill("a"*43)
    page.get_by_label("Choose new password").fill(PASSWORD)
    page.get_by_role("button",name="Confirm code").click()
    expect(page.get_by_text("Code confirmed.",exact=False)).to_be_visible()
    page.get_by_label("Your email").fill(EMAIL)
    page.get_by_label("Password",exact=True).fill(PASSWORD)
    page.get_by_role("button",name="Sign in to beta").click()
    expect(page.get_by_text(EMAIL,exact=True)).to_be_visible()
    page.get_by_role("button",name="Load my profile").click()
    page.get_by_label("Engineering branch").select_option("Computer Science / IT")
    page.get_by_label("Academic year").select_option("3rd Year")
    page.get_by_label("Career role",exact=False).select_option("Backend Engineer")
    page.get_by_label("Current skills",exact=False).fill("Python, SQL")
    page.get_by_role("button",name="Save profile").click()
    expect(page.get_by_text("Profile saved.",exact=False)).to_be_visible()
    page.get_by_role("button",name="Skill gap",exact=True).click()
    page.get_by_role("button",name="Analyze my declared skills").click()
    expect(page.get_by_text("30% declared role-rubric",exact=False)).to_be_visible()
    page.get_by_role("button",name="Roadmap",exact=True).click()
    page.get_by_role("button",name="Load my roadmap").click()
    milestone=page.get_by_role("checkbox",name="Practice SQL",exact=False)
    milestone.click();expect(milestone).to_be_checked()
    page.get_by_role("button",name="Learning resources",exact=True).click()
    page.get_by_role("button",name="Load my resources").click()
    expect(page.get_by_text("SQL reference",exact=True)).to_be_visible()
    page.get_by_role("button",name="Career explorer",exact=True).click()
    page.get_by_label("Search career roles").fill("backend")
    expect(page.get_by_text("Backend Engineer",exact=True)).to_be_visible()
    page.get_by_role("button",name="Local guidance",exact=True).click()
    page.get_by_role("button",name="Which skills should I learn next?").click()
    expect(page.get_by_text("Practice Git first.",exact=True)).to_be_visible()
    page.get_by_role("button",name="My data").click()
    with page.expect_download():page.get_by_role("button",name="Download my data").click()
    page.get_by_label("Current password").fill(PASSWORD)
    page.get_by_label("Type WITHDRAW to confirm").fill("WITHDRAW")
    page.get_by_role("button",name="Withdraw beta access").click()
    expect(page.get_by_text("Withdrawal recorded.",exact=False)).to_be_visible()
    expect(page.get_by_role("button",name="My profile")).to_have_count(0)
    before=len(calls);page.clock.fast_forward(11*60*1000)
    expect(page.get_by_role("heading",name="Beta is not available")).to_be_visible()
    assert len(calls)==before and not unexpected and not errors
    print("PASS beta synthetic mobile signup, verify, login, own profile, skillgap, roadmap, resources, explorer, local guidance, export, withdraw, expiry and no external calls",flush=True)
    ctx.close();browser.close()
server.shutdown()
