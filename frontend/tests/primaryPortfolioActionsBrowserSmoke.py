"""Synthetic full-invite primary PDF actions + read-only scores. No provider requests."""
from datetime import datetime,timedelta,timezone
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.parse import urlsplit,unquote,parse_qs
import json,os
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumeChecklistScoreBrowserSmoke as score
FEATURES=["profile","resume-private","resume-builder","resume-refinement","notifications","projects","copilot-plans"]
ACCOUNT={**base.ACCOUNT,"success":True}
base.STATE.update(account=ACCOUNT,auth=True,mode="ready")
STAMP="2027-01-02T12:00:00.123"
CURRENT={"file":"current.pdf","stamp":STAMP}
ADDITIONAL={"recordId":"550e8400-e29b-41d4-a716-446655440000","label":"Archive","fileName":"archive.pdf","uploadedAt":STAMP,"pageCount":2,"pagesWithUsableText":2,"textAvailable":True}
REFINED={"recordId":"550e8400-e29b-41d4-a716-446655440001","label":"Refined","kind":"REFINED","uploadedAt":STAMP,"updatedAt":STAMP,"refinementRevision":1,"pageCount":None,"pagesWithUsableText":None,"textAvailable":True,"fileName":None}
WRITES=[];ERRORS=[];UNEXPECTED=[];READS=[]
server=ThreadingHTTPServer(("127.0.0.1",0),base.SPA);origin=f"http://127.0.0.1:{server.server_port}";Thread(target=server.serve_forever,daemon=True).start()
def respond(route):
    req=route.request;u=urlsplit(req.url);path=unquote(u.path);method=req.method
    if f"{u.scheme}://{u.netloc}"!=origin:UNEXPECTED.append(req.url);return route.abort()
    if not path.startswith("/api/"):return route.continue_()
    def reply(value,status=200):route.fulfill(status=status,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if status==204 else json.dumps(value))
    if path=="/api/beta/status":return reply({"enabled":True,"release":"full-invite","expiresAt":(datetime.now(timezone.utc)+timedelta(minutes=30)).isoformat(),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES})
    if path=="/api/auth/me":return reply(ACCOUNT)
    if path.startswith("/api/student-profile/"):return reply({**base.PROFILE,"skills":["SQL","Docker","Git","REST APIs"]})
    if path=="/api/resume-portfolio":return reply([ADDITIONAL,REFINED])
    if path=="/api/resume-analysis/me" and method=="GET":
        role=parse_qs(u.query,keep_blank_values=True).get("targetRole",[None])[0]
        READS.append((path,role))
        if not CURRENT["file"]:
            base.STATE["mode"]="missing";data=base.fixture(role);base.STATE["mode"]="ready";return reply(data)
        data=score.evidence_fixture(role,"dense");data.update(fileName=CURRENT["file"],uploadedAt=CURRENT["stamp"]);return reply(data)
    if path=="/api/resume-portfolio/"+ADDITIONAL["recordId"]+"/review" and method=="GET":
        role=parse_qs(u.query,keep_blank_values=True).get("targetRole",[None])[0]
        READS.append((path,role));data=score.evidence_fixture(role,"sparse");data.update(fileName=ADDITIONAL["fileName"],uploadedAt=STAMP);return reply(data)
    if path=="/api/resumes/"+ACCOUNT["email"]:
        if method=="GET":return reply({"resumeFileName":CURRENT["file"],"uploadedAt":CURRENT["stamp"],"resumeUrl":"/api/resumes/file"} if CURRENT["file"] else {},200 if CURRENT["file"] else 404)
        if method=="DELETE":
            expected=parse_qs(u.query).get("expectedUploadedAt",[])
            assert expected and req.headers.get("x-csrf-token")=="synthetic-csrf"
            WRITES.append(("DELETE",expected[0]))
            if expected[0]!=CURRENT["stamp"]:return reply({},409)
            CURRENT["file"]="";return reply(None,204)
    if path=="/api/resumes/upload" and method=="POST":
        raw=req.post_data or "";assert 'name="expectedUploadedAt"' in raw and STAMP in raw and 'name="initialOnly"' in raw and "false" in raw
        assert req.headers.get("x-careeros-own-resume")=="true" and req.headers.get("x-csrf-token")=="synthetic-csrf"
        WRITES.append(("REPLACE",STAMP));CURRENT.update(file="replacement.pdf",stamp="2027-01-02T12:00:01.123");return reply({})
    if path in ("/api/notifications/me","/api/portfolio/me","/api/copilot/plans","/api/professional-records","/api/career-explorer/saved"):
        if path=="/api/notifications/me":return reply({"revision":0,"observedAt":"2027-01-02T00:00:00Z","today":"2027-01-02","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False})
        return reply([])
    if path=="/api/auth/csrf":return reply({"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"})
    UNEXPECTED.append((method,path));return reply({},403)
def modal(page,title,button):
    dialog=page.get_by_role("alertdialog",name=title,exact=True)
    expect(dialog).to_be_visible();dialog.get_by_role("button",name=button,exact=True).click()
def current(page):return page.locator(".resume-overview-portfolio-record").filter(has=page.get_by_role("button",name="Delete current PDF"))
try:
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ["CAREEROS_BROWSER_EXECUTABLE"],headless=True,args=base.FLAGS)
        context=browser.new_context(viewport={"width":390,"height":844});context.route("**/*",respond);page=context.new_page();page.on("pageerror",lambda e:ERRORS.append(str(e)))
        page.goto(origin+"/resume-center",wait_until="domcontentloaded")
        expect(current(page)).to_be_visible(timeout=30000)
        expect(current(page).get_by_text("General evidence review")).to_be_visible()
        expect(current(page).locator(".resume-overview-record-score strong")).to_have_text("78%",timeout=10000)
        expect(page.get_by_label("Saved resume Archive").get_by_text("Not assessed",exact=True)).to_be_visible(timeout=10000)
        assert not WRITES
        page.get_by_role("button",name="Delete current PDF").click();modal(page,"Delete current Resume?","Cancel");assert not WRITES
        page.get_by_role("button",name="Replace current PDF").click();expect(page.get_by_text("Replacing your current Resume PDF",exact=True)).to_be_visible()
        page.locator("input[type=file]").set_input_files({"name":"replacement.pdf","mimeType":"application/pdf","buffer":base.PDF})
        page.get_by_label("This is my own PDF.",exact=False).check()
        replace=page.get_by_role("button",name="Replace & Review Resume",exact=True);expect(replace).to_be_enabled()
        replace.click();modal(page,"Replace current Resume?","Cancel");assert not WRITES
        replace.click();modal(page,"Replace current Resume?","Replace Resume")
        expect(page.get_by_text("replacement.pdf",exact=False).first).to_be_visible(timeout=10000)
        page.goto(origin+"/resume-center",wait_until="domcontentloaded");expect(current(page)).to_be_visible(timeout=20000)
        expect(current(page).get_by_text("replacement.pdf",exact=True)).to_be_visible()
        assert WRITES==[("REPLACE",STAMP)]
        CURRENT["stamp"]="2027-01-02T12:00:02.123"
        page.get_by_role("button",name="Delete current PDF").click();modal(page,"Delete current Resume?","Delete Resume")
        expect(page.get_by_text("Deletion was not confirmed.",exact=False)).to_be_visible()
        assert CURRENT["file"]=="replacement.pdf"
        page.get_by_role("button",name="Retry review",exact=True).click();expect(current(page)).to_be_visible(timeout=10000)
        page.set_viewport_size({"width":1440,"height":900})
        page.get_by_role("button",name="Delete current PDF").click();modal(page,"Delete current Resume?","Delete Resume")
        expect(page.get_by_text("No saved resume yet",exact=True)).to_be_visible(timeout=10000)
        expect(page.get_by_label("Saved resume Archive")).to_be_visible();expect(page.get_by_label("Saved refined resume Refined")).to_be_visible()
        assert WRITES==[("REPLACE",STAMP),("DELETE","2027-01-02T12:00:01.123"),("DELETE","2027-01-02T12:00:02.123")],WRITES
        assert not ERRORS and not UNEXPECTED,(ERRORS,UNEXPECTED)
        print("PASS current score/insufficient archive; replacement consent and CAS; delete cancellation, stale denial, exact removal; additional/refined unchanged")
        browser.close()
finally:server.shutdown()
