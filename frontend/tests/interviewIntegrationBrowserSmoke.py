"""Synthetic loopback browser check of actual Tracker / Home to Interview Prep links.
No real backend, real records, microphone or external API. All calls intercepted."""
import os,json,urllib.parse
from pathlib import Path
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import applicationTrackerBrowserSmoke as tracker
bank=json.loads((Path(__file__).resolve().parents[2]/"backend/src/main/resources/interview-practice-bank.json").read_text())
bank["questions"]=[{k:v for k,v in q.items() if k in {"id","category","topic","level","role","prompt","kind","hint","checkpoints","options"}} for q in bank["questions"]]
row=tracker.row("practice-owned","Fictional Engineering","Backend Developer","INTERVIEW","JOB")
row.update(rounds=[{"id":"technical-round","title":"Recorded technical round","type":"TECHNICAL_INTERVIEW","date":tracker.DAY,"status":"SCHEDULED","notes":"PRIVATE_ROUND_NOTE"}],reminderLeadDays=7,requirements=None if base.HOSTED else "Required: REST APIs and SQL")
project={"id":"fictional-project","projectName":"Fictional campus application","techStack":["Java","SQL"],"description":"A fictional project"}
calls=[]
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path
    if urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))!=origin:
        base.UNEXPECTED.append(req.url);route.abort();return
    if path.startswith("/api/interview-practice"):
        calls.append((req.method,path))
        assert req.method=="GET" and path in ["/api/interview-practice/bank","/api/interview-practice/sessions"]
        if base.HOSTED:assert path.endswith("/bank")
        data=bank if path.endswith("/bank") else []
        route.fulfill(status=200,content_type="application/json",body=json.dumps(data));return
    if path=="/api/portfolio/me":
        route.fulfill(status=200,content_type="application/json",body=json.dumps([project]));return
    if path in ["/api/career/skill-gap/me","/api/roadmap/me"]:
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"status":"NO_TARGET","analysisStatus":"NO_TARGET","targetRole":"","milestones":[]}));return
    return tracker.respond(route,origin)

def run(origin):
    tracker.records[:]=[row]
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        context=browser.new_context(viewport={"width":1366,"height":900});context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        def selected():
            expect(page.get_by_role("heading",name="Choose your practice",exact=True)).to_be_visible(timeout=45000)
            expect(page.get_by_label("Choose an owned application")).to_have_value(row["id"])
            expect(page.get_by_label("Recruitment round (optional)")).to_have_value("technical-round")
        page.goto(origin+"/application-tracker?application=practice-owned",wait_until="domcontentloaded",timeout=90000)
        expect(page.get_by_role("heading",name="Backend Developer",exact=True)).to_be_visible(timeout=45000)
        page.get_by_role("button",name="Recruitment rounds",exact=True).click()
        page.get_by_role("button",name="Prepare for this round",exact=True).click()
        selected()
        assert "PRIVATE_ROUND_NOTE" not in page.url
        assert "Required:" not in page.url
        base.check(True,"Tracker actual recorded round opens the exact own application and round without starting practice")
        page.goto(origin+"/dashboard",wait_until="domcontentloaded",timeout=90000)
        home=page.get_by_role("region",name="Application priorities")
        expect(home).to_be_visible(timeout=45000)
        home.locator('a[href="/interview-prep?application=practice-owned&round=technical-round"]').click()
        selected()
        base.check(True,"Home due recorded interview opens same exact preparation context")
        page.goto(origin+"/interview-prep?application=not-owned&round=technical-round",wait_until="domcontentloaded",timeout=90000)
        expect(page.get_by_text("Some requested preparation sources are unavailable in this account.",exact=False)).to_be_visible(timeout=45000)
        base.check(not base.ERRORS and not base.UNEXPECTED,"foreign context unavailable; no interview writes or external calls")
        if not base.HOSTED:
            page.goto(origin+"/interview-prep?project=fictional-project",wait_until="domcontentloaded",timeout=90000)
            expect(page.get_by_label("Choose your project")).to_have_value(project["id"],timeout=45000)
            base.check(True,"exact owned project defense selected, not automatically started")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Interview integration: {len(base.PASSES)} browser groups")
