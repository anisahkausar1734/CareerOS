"""Production full-invite Resume Portfolio project-section panel (synthetic API).
Run after npm build: python tests/resumeProjectEvidenceBrowserSmoke.py --hosted
Backend PDF extraction is covered independently by ResumeProjectSectionEvidenceTest.
"""
from datetime import datetime,timedelta,timezone
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.parse import urlsplit,unquote
import json,os
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base

FEATURES=["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw"]
ACCOUNT={**base.ACCOUNT,"success":True,"emailVerified":True}
base.STATE.update(account=ACCOUNT,auth=True,mode="ready")
RECORD="11111111-1111-4111-8111-111111111111"
ARCHIVE={"recordId":RECORD,"label":"Fictional archive","fileName":"fictional.pdf","uploadedAt":"2027-01-02T12:00:00.123","pageCount":1,"pagesWithUsableText":1,"textAvailable":True}
def summary(terms,actions,line_count,action_count,test_count,result_count):
    return {"lineCount":line_count,"terms":terms,"actionTerms":actions,"actionLines":action_count,"testingLines":test_count,"numericResultLines":result_count}
def project_result():
    if state["mode"]=="ambiguous":
        return {"version":"project-section-cues-v1","status":"AMBIGUOUS","textCoverage":"PARTIAL","boundary":"UNKNOWN","entryMode":"UNCONFIRMED","summary":None,"entries":[]}
    return {"version":"project-section-cues-v1","status":"REVIEWABLE","textCoverage":"COMPLETE","boundary":"NEXT_RECOGNIZED_HEADING","entryMode":"EXPLICIT_LABELS",
        "summary":summary(["Python","SQL"],["Python"],3,2,1,1),
        "entries":[summary(["Python"],["Python"],2,2,1,1),summary(["SQL"],[],1,0,0,0)]}
class SPA(base.SPA):
    def end_headers(self):
        self.send_header("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'")
        super().end_headers()
server=ThreadingHTTPServer(("127.0.0.1",0),SPA);origin=f"http://127.0.0.1:{server.server_port}";Thread(target=server.serve_forever,daemon=True).start()
calls=[];unexpected=[];errors=[];state={"mode":"ready"}
def respond(route):
    req=route.request;u=urlsplit(req.url);path=unquote(u.path)
    if f"{u.scheme}://{u.netloc}"!=origin:unexpected.append(req.url);return route.abort()
    if not path.startswith("/api/"):return route.continue_()
    calls.append((req.method,path,req.post_data))
    def reply(value,status=200):route.fulfill(status=status,content_type="application/json",body=json.dumps(value))
    if path=="/api/beta/status":
        return reply({"enabled":True,"release":"full-invite","expiresAt":(datetime.now(timezone.utc)+timedelta(minutes=15)).isoformat(),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES})
    if path=="/api/auth/me":return reply(ACCOUNT)
    if req.method!="GET" or path.startswith(("/api/ai/","/api/jobs/search","/api/internships/search","/api/project-evidence","/api/resume-analysis/preview","/api/resumes/upload")):unexpected.append(path);return reply({},403)
    if path=="/api/resumes/"+ACCOUNT["email"]:return reply({"email":ACCOUNT["email"],"resumeUrl":"/api/resumes/file","resumeFileName":"primary.pdf","uploadedAt":"2026-12-23T00:00:00"})
    if path=="/api/resume-portfolio":return reply([ARCHIVE])
    if path=="/api/resume-portfolio/"+RECORD+"/review":
        result=base.fixture("");result.update(uploadedAt=ARCHIVE["uploadedAt"],fileName=ARCHIVE["fileName"],projectEvidence=project_result())
        return reply(result)
    if path=="/api/notifications/me":return reply({"revision":0,"observedAt":"2027-01-02T00:00:00Z","today":"2027-01-02","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False})
    if path in ("/api/copilot/plans","/api/professional-records","/api/career-explorer/saved"):return reply([])
    return base.response(route,origin)
def open_archive(page):
    page.goto(origin+"/resume-center",wait_until="domcontentloaded")
    expect(page.get_by_role("button",name="Review now for Fictional archive",exact=True)).to_be_visible(timeout=30000)
    page.get_by_role("button",name="Review now for Fictional archive",exact=True).click()
    expect(page.get_by_role("heading",name="Portfolio Resume Review",exact=True)).to_be_visible(timeout=30000)
    page.get_by_role("tab",name="Skills & Projects",exact=True).click()
    return page.get_by_role("region",name="Projects in this Resume",exact=True)
try:
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=base.FLAGS)
        ctx=browser.new_context(viewport={"width":390,"height":844});ctx.route("**/*",respond);page=ctx.new_page();page.on("pageerror",lambda e:errors.append(str(e)))
        for width in (390,1440):
            state["mode"]="ready"
            page.set_viewport_size({"width":width,"height":844})
            panel=open_archive(page);expect(panel).to_be_visible()
            expect(panel.get_by_text("Python, SQL",exact=True)).to_be_visible()
            expect(panel.get_by_text("Testing or evaluation wording: 1 line(s) detected",exact=True).first).to_be_visible()
            expect(panel.get_by_text("Project entry 1 · review wording",exact=True)).to_be_visible()
            panel.get_by_text("Project entry 1 · review wording",exact=True).click()
            expect(panel.get_by_text("Action wording: 2 line(s) detected",exact=True).last).to_be_visible()
            expect(page.get_by_role("region",name="Use a saved project (optional)")).to_have_count(0)
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
        state["mode"]="ambiguous"
        page.set_viewport_size({"width":390,"height":844})
        panel=open_archive(page);expect(panel.get_by_text("The project section could not be reliably identified",exact=False)).to_be_visible()
        expect(panel.get_by_text("Project entry 1 · review wording",exact=True)).to_have_count(0)
        ctx.close();browser.close()
        assert not unexpected and not base.UNEXPECTED and not errors and not base.ERRORS,(unexpected,base.UNEXPECTED,errors,base.ERRORS,calls)
        assert all(method=="GET" and raw is None for method,path,raw in calls),calls
        print("PASS full-invite saved archive: independent project panel, explicit entry evidence, ambiguous fallback, no saved-project dependency, 390px and 1440px, zero provider/writes",flush=True)
finally:
    server.shutdown()
