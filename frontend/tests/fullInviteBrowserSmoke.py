"""Production-built full invite native workspace; all API traffic intercepted, no provider or real data."""
from datetime import datetime,timedelta,timezone
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.parse import urlsplit
import json,os
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base

FEATURES=["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw"]
ACCOUNT={**base.ACCOUNT,"success":True,"emailVerified":True}
PASSWORD="Fictional-evaluation-password"
INVITE="ab"*32
expiry=(datetime.now(timezone.utc)+timedelta(minutes=15)).isoformat()
server=ThreadingHTTPServer(("127.0.0.1",0),base.SPA);origin=f"http://127.0.0.1:{server.server_port}";Thread(target=server.serve_forever,daemon=True).start()
state={"signed":False,"signup":False,"withdrawn":False};calls=[];unexpected=[];errors=[]
base.STATE.update(account=ACCOUNT,auth=False,mode="missing")
def respond(route):
    req=route.request;url=urlsplit(req.url);path=url.path
    if f"{url.scheme}://{url.netloc}"!=origin:unexpected.append("outside");return route.abort()
    if not path.startswith("/api/"):return route.continue_()
    calls.append((req.method,path))
    def reply(value=None,status=200):route.fulfill(status=status,content_type="application/json",body="" if status==204 else json.dumps(value if value is not None else {}))
    if path=="/api/beta/status":return reply({"enabled":True,"release":"full-invite","expiresAt":expiry,"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES})
    if path=="/api/auth/me":return reply(ACCOUNT) if state["signed"] else reply({},401)
    if path=="/api/auth/csrf":return reply({"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"})
    if path=="/api/beta/signup":
        assert json.loads(req.post_data)=={"email":ACCOUNT["email"],"fullName":"Fictional Student","inviteToken":INVITE,"adult":True,"privacyVersion":"full-v1"}
        assert req.headers.get("x-csrf-token")=="synthetic-csrf";state["signup"]=True;return reply({},201)
    if path=="/api/auth/verification/confirm":
        assert state["signup"] and json.loads(req.post_data)=={"token":"a"*43,"newPassword":PASSWORD};return reply({})
    if path=="/api/auth/login":
        assert json.loads(req.post_data)=={"email":ACCOUNT["email"],"password":PASSWORD};state["signed"]=True;base.STATE["auth"]=True;return reply(ACCOUNT)
    if path=="/api/beta/withdraw":
        assert state["signed"] and json.loads(req.post_data)=={"currentPassword":PASSWORD,"confirmation":"WITHDRAW"};state["withdrawn"]=True;state["signed"]=False;return reply({})
    if path=="/api/privacy/export":assert state["signed"];return reply({"profile":"synthetic"})
    if path=="/api/resumes/upload":
        assert req.headers.get("x-careeros-own-resume")=="true";assert state["signed"];return base.response(route,origin)
    if path.startswith(("/api/ai/","/api/jobs/search","/api/internships/search","/api/project-evidence","/api/resume-analysis/preview")):
        unexpected.append(path);return reply({},403)
    if path in ["/api/career/skill-gap/me","/api/roadmap/me"]:return reply({"status":"NEEDS_PROFILE","message":"Synthetic"})
    if path=="/api/notifications/me":return reply({"revision":0,"observedAt":expiry,"today":"2027-01-02","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False})
    if path in ["/api/applications/me","/api/interview-practice/sessions","/api/copilot/plans","/api/career-progress/snapshots","/api/resume-portfolio"]:return reply([])
    if path=="/api/career-explorer/saved":return reply({"revision":0,"entries":[],"preferences":[]})
    if path=="/api/resources/me":return reply({"status":"READY","cards":[],"message":"Synthetic learning resources"})
    if path in ["/api/professional-records/me","/api/help-feedback/me","/api/interview-practice/bank","/api/career-progress/current","/api/opportunities/context"]:return reply({},503)
    if path.startswith("/api/") and not state["signed"]:unexpected.append(path);return reply({},401)
    return base.response(route,origin)
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=base.FLAGS)
    ctx=browser.new_context(viewport={"width":1366,"height":900},accept_downloads=True);ctx.route("**/*",respond);page=ctx.new_page();page.clock.install();page.on("pageerror",lambda e:errors.append(str(e)))
    page.goto(origin+"/register",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Create your account")).to_be_visible(timeout=30000)
    page.get_by_label("Display name",exact=True).fill("Fictional Student")
    page.get_by_label("Private invitation").fill(INVITE)
    page.get_by_label("Personal email").fill(ACCOUNT["email"])
    expect(page.locator("input[name=password]")).to_have_count(0)
    expect(page.get_by_role("button",name="Continue to verification")).to_be_disabled()
    page.get_by_text("Read privacy and evaluation details",exact=True).click()
    for material in ["Render and MongoDB Atlas","Brevo","within seven days","backups and email-delivery metadata"]:
        expect(page.locator(".auth-consents details")).to_contain_text(material)
    page.get_by_label("I confirm I am at least 18.",exact=True).check();page.get_by_label("I agree to the evaluation privacy notice",exact=False).check()
    page.get_by_role("button",name="Continue to verification").click()
    expect(page.get_by_role("heading",name="Verify email",exact=True)).to_be_visible()
    expect(page.get_by_role("button",name="Request verification code")).not_to_be_visible()
    expect(page.get_by_text("Use your invited email address.",exact=False)).to_be_visible()
    assert not any(path=="/api/auth/verification/request" for _,path in calls)
    page.get_by_label("One-time code").fill("a"*43);page.get_by_label("New password (at least 12 characters)").fill(PASSWORD);page.get_by_label("Confirm password").fill(PASSWORD)
    page.get_by_role("button",name="Verify and set password").click()
    expect(page.get_by_role("button",name="Sign in",exact=True)).to_be_visible()
    page.locator('input[name="email"]').fill(ACCOUNT["email"]);page.locator('input[name="password"]').fill(PASSWORD);page.get_by_role("button",name="Sign in",exact=True).click()
    expect(page).to_have_url(origin+"/dashboard")
    for path,title in [
      ("/copilot","Career Copilot"),("/career-explorer","Career Explorer"),("/roadmap","Career Roadmap"),("/resources","Learning Resources"),
      ("/project-intelligence","Project Intelligence"),("/application-tracker","Application Tracker"),("/interview-prep","Interview & Placement Prep"),
      ("/progress","Career Progress"),("/notifications","Notification Centre"),("/help-feedback","Help & Feedback"),("/profile","My Profile"),("/jobs","Job Opportunities"),("/internships","Internship Opportunities")]:
        page.goto(origin+path,wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name=title,exact=True)).to_be_visible(timeout=30000)
        expect(page.get_by_role("heading",name="Feature unavailable",exact=True)).to_have_count(0)
        print("PASS native route "+path,flush=True)
    page.goto(origin+"/resume-center",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Resume Centre",exact=True)).to_be_visible(timeout=30000)
    expect(page.get_by_text("Review another Resume",exact=True)).to_have_count(0)
    page.get_by_role("button",name="Add Resume",exact=True).click()
    expect(page.get_by_role("button",name="Browse PDF")).to_be_visible()
    page.get_by_label("Choose PDF").set_input_files({"name":"synthetic.pdf","mimeType":"application/pdf","buffer":base.PDF})
    expect(page.get_by_text("This is my own PDF.",exact=False)).to_be_visible()
    expect(page.get_by_role("button",name="Check name against my profile")).to_have_count(0)
    expect(page.get_by_role("button",name="Review this file temporarily")).to_have_count(0)
    assert not any(path=="/api/resumes/upload" for _,path in calls)
    page.get_by_label("This is my own PDF.",exact=False).check()
    # Button label differs by the existing resume workflow; click explicit Analyze only.
    upload=page.get_by_role("button",name="Upload & Review Resume",exact=True)
    expect(upload).to_be_enabled()
    upload.click()
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible(timeout=15000)
    assert any(path=="/api/resumes/upload" for _,path in calls)
    page.goto(origin+"/settings?section=privacy",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Evaluation data & privacy")).to_be_visible(timeout=30000)
    with page.expect_download():page.get_by_role("button",name="Download my selected data").click()
    page.get_by_label("Current password",exact=True).fill(PASSWORD);page.get_by_label("Type WITHDRAW",exact=True).fill("WITHDRAW")
    page.get_by_role("button",name="Withdraw evaluation access").click()
    expect(page.get_by_role("button",name="Sign in",exact=True)).to_be_visible()
    assert state["withdrawn"] and not unexpected and not errors
    print("PASS production full-invite native register/verify/sign-in, private own PDF consent/upload, no temporary review, data export/withdraw; no external calls",flush=True)
    ctx.close();browser.close()
server.shutdown()
