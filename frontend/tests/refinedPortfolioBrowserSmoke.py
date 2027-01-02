"""Full-invite synthetic browser test for explicit canonical editable Resume saves.
Run on production bundle: python tests/refinedPortfolioBrowserSmoke.py --hosted.
No real account, PDF, database, external or provider calls.
"""
from datetime import datetime,timedelta,timezone
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.parse import urlsplit,unquote,parse_qs
import json,os
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base

FEATURES=["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw"]
ACCOUNT={**base.ACCOUNT,"success":True,"emailVerified":True}
base.STATE.update(account=ACCOUNT,auth=True,mode="ready")
TEXT="Fictional learner\nEducation\nExample university\nProjects\nBuilt Python task tool"
UPDATED=TEXT+"\nTested task handling"
STAMP="2027-01-02T12:00:00.123"
RECORDS={};WRITES=[];UNEXPECTED=[];ERRORS=[]
PRIMARY={"email":ACCOUNT["email"],"resumeUrl":"/api/resumes/file","resumeFileName":"primary.pdf","uploadedAt":"2026-12-23T00:00:00"}
class SPA(base.SPA):
    def end_headers(self):
        self.send_header("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'")
        super().end_headers()
server=ThreadingHTTPServer(("127.0.0.1",0),SPA);origin=f"http://127.0.0.1:{server.server_port}";Thread(target=server.serve_forever,daemon=True).start()
def metadata(rid,label,rev=1):
    return {"recordId":rid,"label":label,"kind":"REFINED","uploadedAt":STAMP,"updatedAt":STAMP,"refinementRevision":rev,"pageCount":None,"pagesWithUsableText":None,"textAvailable":True,"fileName":None}
def respond(route):
    req=route.request;u=urlsplit(req.url);path=unquote(u.path)
    if f"{u.scheme}://{u.netloc}"!=origin:UNEXPECTED.append(req.url);return route.abort()
    if not path.startswith("/api/"):return route.continue_()
    def reply(value,status=200):
        route.fulfill(status=status,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if status==204 else json.dumps(value))
    if path=="/api/beta/status":
        return reply({"enabled":True,"release":"full-invite","expiresAt":(datetime.now(timezone.utc)+timedelta(minutes=30)).isoformat(),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES})
    if path=="/api/auth/me":return reply(ACCOUNT)
    if path=="/api/resumes/"+ACCOUNT["email"]:return reply(PRIMARY)
    if path=="/api/notifications/me":return reply({"revision":0,"observedAt":"2027-01-02T00:00:00Z","today":"2027-01-02","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False})
    if path in ("/api/copilot/plans","/api/professional-records","/api/career-explorer/saved"):return reply([])
    if path=="/api/resume-portfolio" and req.method=="GET":return reply([row["metadata"] for row in RECORDS.values()])
    if path=="/api/resume-portfolio/refined" and req.method=="POST":
        assert req.headers.get("x-careeros-own-resume")=="true" and req.headers.get("x-csrf-token")=="synthetic-csrf"
        data=json.loads(req.post_data);assert set(data)=={"operationId","expectedRevision","label","text","template","fontFamily","bodySize","heading","approved"}
        assert data["approved"] is True and data["expectedRevision"] is None
        content={k:data[k] for k in ("text","template","fontFamily","bodySize","heading")}
        WRITES.append(("POST",content))
        same=next((v for v in RECORDS.values() if v["content"]==content),None)
        if same:return reply(same["metadata"])
        rid=data["operationId"];row={"metadata":metadata(rid,data["label"]),"content":content};RECORDS[rid]=row
        return reply(row["metadata"])
    if path.startswith("/api/resume-portfolio/") and path.endswith("/refined"):
        rid=path.split("/")[-2];row=RECORDS.get(rid)
        if not row:return reply({},404)
        if req.method=="GET":return reply(row)
        if req.method=="PUT":
            assert req.headers.get("x-careeros-own-resume")=="true" and req.headers.get("x-csrf-token")=="synthetic-csrf"
            data=json.loads(req.post_data);assert data["operationId"] is None and data["approved"] is True
            if data["expectedRevision"]!=row["metadata"]["refinementRevision"]:return reply({},409)
            content={k:data[k] for k in ("text","template","fontFamily","bodySize","heading")}
            WRITES.append(("PUT",content));row["metadata"]=metadata(rid,data["label"],data["expectedRevision"]+1);row["content"]=content
            return reply(row["metadata"])
        if req.method=="DELETE":
            assert parse_qs(u.query)=={"expectedRevision":[str(row["metadata"]["refinementRevision"])]}
            assert req.headers.get("x-csrf-token")=="synthetic-csrf"
            WRITES.append(("DELETE",rid));del RECORDS[rid];return reply(None,204)
    if req.method!="GET" or path.startswith(("/api/ai/","/api/jobs/search","/api/internships/search","/api/project-evidence","/api/resume-analysis/preview","/api/resumes/upload")):
        UNEXPECTED.append((req.method,path));return reply({},403)
    return base.response(route,origin)

def approve(page):
    final=page.get_by_role("button",name="Final Resume",exact=True)
    final.click()
    checks=["I checked every statement, qualification and individual contribution.","I checked names, contact details, dates, links, repetition and actual opportunity requirements.","I inspected the preview and will check printed page breaks and submission format."]
    for label in checks:page.get_by_label(label,exact=True).check()
    page.get_by_label("Approve this exact version for export.",exact=True).check()
    page.get_by_label("This is my own Resume. Save the approved text and layout privately.",exact=True).check()
def modal(page,title,button):
    panel=page.get_by_role("alertdialog",name=title,exact=True)
    expect(panel).to_be_visible(timeout=10000);panel.get_by_role("button",name=button,exact=True).click()
try:
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=base.FLAGS)
        ctx=browser.new_context(viewport={"width":390,"height":844},accept_downloads=True);ctx.route("**/*",respond);page=ctx.new_page();page.on("pageerror",lambda e:ERRORS.append(str(e)))
        page.goto(origin+"/resume-refinement",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible(timeout=30000)
        expect(page.get_by_role("button",name="Someone else's Resume",exact=True)).to_have_count(0)
        page.get_by_role("button",name="Use pasted text",exact=True).click()
        page.locator("#refinement-source-editor textarea").fill(TEXT)
        page.get_by_label("Document template",exact=True).select_option("MODERN")
        page.get_by_role("button",name="Start Resume Refinement",exact=True).click()
        expect(page.get_by_role("heading",name="Your tailoring workspace",exact=True)).to_be_visible()
        page.get_by_role("button",name="Final Resume",exact=True).click()
        expect(page.get_by_role("button",name="Save refined version",exact=True)).to_be_disabled()
        assert not WRITES
        approve(page)
        page.get_by_label("Version name",exact=True).fill("Internship version")
        page.get_by_role("button",name="Save refined version",exact=True).click()
        expect(page.get_by_text("Saved refined version: Internship version.",exact=False)).to_be_visible(timeout=15000)
        rid=next(iter(RECORDS));assert len(RECORDS)==1 and RECORDS[rid]["content"]["text"]==TEXT and RECORDS[rid]["content"]["template"]=="MODERN"
        page.get_by_role("button",name="Saved refined versions",exact=True).click()
        expect(page.get_by_role("button",name="Open saved refined version Internship version",exact=True)).to_be_visible()
        with page.expect_download() as download:page.get_by_role("button",name="Download saved refined text Internship version",exact=True).click()
        assert download.value.path().read_text()==TEXT
        page.get_by_role("link",name="Resume Center",exact=True).click()
        expect(page.get_by_role("heading",name="Resume Centre",exact=True)).to_be_visible(timeout=30000)
        refined=page.get_by_label("Saved refined resume Internship version",exact=True)
        expect(refined.get_by_text("Refined version · Editable text",exact=True)).to_be_visible()
        expect(refined.get_by_role("button",name="Review now",exact=True)).to_have_count(0)
        expect(refined.get_by_role("button",name="PDF",exact=True)).to_have_count(0)
        refined.get_by_role("link",name="Open refined version Internship version",exact=True).click()
        expect(page.get_by_role("textbox",name="Current Resume text",exact=True)).to_have_value(TEXT,timeout=30000)
        page.get_by_role("button",name="Preview Resume",exact=True).click()
        expect(page.get_by_role("dialog",name="Resume preview",exact=True).locator(".refinement-paper-modern")).to_be_visible()
        page.get_by_role("button",name="Close preview",exact=True).click()
        page.get_by_role("textbox",name="Current Resume text",exact=True).fill(UPDATED)
        expect(page.get_by_role("button",name="Update saved version",exact=True)).to_be_disabled()
        approve(page)
        page.get_by_role("button",name="Update saved version",exact=True).click()
        modal(page,"Update saved version?","Cancel")
        assert len(WRITES)==1
        page.get_by_role("button",name="Update saved version",exact=True).click()
        modal(page,"Update saved version?","Update version")
        expect(page.get_by_text("Open version: Internship version · revision 2",exact=True)).to_be_visible(timeout=15000)
        assert len(RECORDS)==1 and RECORDS[rid]["content"]["text"]==UPDATED and RECORDS[rid]["metadata"]["refinementRevision"]==2
        # Explicit save-as-new with identical text/style reuses the canonical record.
        page.get_by_label("This is my own Resume. Save the approved text and layout privately.",exact=True).check()
        page.get_by_role("button",name="Save as new version",exact=True).click()
        expect(page.get_by_label("This is my own Resume. Save the approved text and layout privately.",exact=True)).not_to_be_checked(timeout=15000)
        expect(page.get_by_text("Saved refined version: Internship version.",exact=False)).to_be_visible()
        assert len(RECORDS)==1 and len(WRITES)==3
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        page.set_viewport_size({"width":1440,"height":900})
        page.get_by_role("link",name="Resume Center",exact=True).click()
        refined=page.get_by_label("Saved refined resume Internship version",exact=True)
        expect(refined).to_be_visible(timeout=30000)
        refined.get_by_role("button",name="Delete refined version Internship version",exact=True).click();modal(page,"Delete refined version?","Cancel")
        assert len(RECORDS)==1
        refined.get_by_role("button",name="Delete refined version Internship version",exact=True).click();modal(page,"Delete refined version?","Delete version")
        expect(refined).to_have_count(0,timeout=15000)
        assert len(RECORDS)==0 and PRIMARY["resumeFileName"]=="primary.pdf" and len(WRITES)==4
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        assert not UNEXPECTED and not base.UNEXPECTED and not ERRORS,(UNEXPECTED,base.UNEXPECTED,ERRORS)
        print("PASS full-invite approved save/history/text download/Resume Centre reopen/style/update/cancel/dedup/CAS deletion; original untouched; mobile/desktop and zero provider calls",flush=True)
        ctx.close();browser.close()
finally:
    server.shutdown()
