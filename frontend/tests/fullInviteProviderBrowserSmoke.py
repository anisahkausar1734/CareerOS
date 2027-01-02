"""Production browser provider controls with entirely synthetic intercepted API. Never consumes provider quota."""
from datetime import datetime,timedelta,timezone
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.parse import urlsplit
import json,os
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
FEATURES=["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw","provider-groq-history"]
ACCOUNT={**base.ACCOUNT,"success":True,"emailVerified":True}
REPO="https://github.com/fictional-owner/fictional-repo"
PROJECT={"id":"p1","projectName":"Fictional project","description":"Synthetic coursework","status":"COMPLETED","techStack":["Java"],"individualContribution":"Implemented a fictional example","githubUrl":REPO,"completedImprovements":[],"publicEvidence":None}
def stamp(seconds=0):return (datetime.now(timezone.utc)+timedelta(seconds=seconds)).isoformat().replace("+00:00","Z")
server=ThreadingHTTPServer(("127.0.0.1",0),base.SPA);origin=f"http://127.0.0.1:{server.server_port}";Thread(target=server.serve_forever,daemon=True).start()
state={"provider":"provider-jsearch","jobs":0,"github":0,"generation":0,"preview":None,"saved":None};calls=[];errors=[];unexpected=[]
base.STATE.update(account=ACCOUNT,auth=True,mode="missing")
def respond(route):
    req=route.request;url=urlsplit(req.url);path=url.path;method=req.method
    if f"{url.scheme}://{url.netloc}"!=origin:unexpected.append("outside");return route.abort()
    if not path.startswith("/api/"):return route.continue_()
    calls.append((method,path));body=json.loads(req.post_data or "{}") if method in ("POST","PUT") else {}
    def reply(value=None,status=200):route.fulfill(status=status,content_type="application/json",body="" if status==204 else json.dumps(value if value is not None else {}))
    if path=="/api/beta/status":return reply({"enabled":True,"release":"full-invite","expiresAt":stamp(900),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES+([state["provider"]] if state["provider"] else [])})
    if path=="/api/auth/me":return reply(ACCOUNT)
    if path=="/api/auth/csrf":return reply({"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"})
    if path=="/api/opportunities/context":return reply({"configured":state["provider"]=="provider-jsearch","roles":["Software Engineer","Backend Engineer"],"cities":["India","Hyderabad"],"suggestedRole":"Backend Engineer","dailyAttemptCap":5,"providerMonthlyCap":200})
    if path in ("/api/jobs/search","/api/internships/search"):
        assert state["provider"]=="provider-jsearch" and req.headers.get("x-careeros-provider-consent")=="jsearch" and req.headers.get("x-csrf-token")=="synthetic-csrf"
        assert body["role"] in ("Software Engineer","Backend Engineer") and body["city"] in ("India","Hyderabad") and body["dreamCompany"]==""
        assert set(body)=={"role","city","workMode","employmentType","experience","dreamCompany"}
        state["jobs"]+=1;return reply({"jobs":[],"cacheHit":False,"fetchedAt":stamp()})
    if path=="/api/portfolio/me":return reply([PROJECT])
    if path=="/api/portfolio/me/p1":return reply(PROJECT)
    if path=="/api/project-evidence/analyze":
        assert state["provider"]=="provider-github" and req.headers.get("x-careeros-provider-consent")=="github" and req.headers.get("x-csrf-token")=="synthetic-csrf"
        assert body["projectId"]=="p1" and body["repositoryUrl"]==REPO and body["inspectSource"] is True and body["inspectArchive"] is True
        state["github"]+=1;return reply({},403)
    if path=="/api/ai/copilot/status":return reply({"enabled":state["provider"]=="provider-groq","provider":"GroqCloud","model":"openai/gpt-oss-20b" if state["provider"]=="provider-groq" else None,"message":"Synthetic status","retainedLimit":10})
    if path=="/api/ai/copilot/preview":
        assert state["provider"]=="provider-groq" and set(body)=={"operationId","question","language","includeProfile","regenerate"} and body["includeProfile"] is False and body["regenerate"] is False
        state["preview"]=body
        return reply({**body,"feature":"COPILOT","includeFeatureContext":False,"systemInstruction":"Synthetic system instruction","userPayload":json.dumps({"question":body["question"],"language":body["language"],"context":{}}),"previewToken":"synthetic-preview-token","provider":"GroqCloud","model":"openai/gpt-oss-20b","expiresAt":stamp(180),"cached":False})
    if path=="/api/ai/copilot/generate":
        assert state["provider"]=="provider-groq" and body=={**state["preview"],"previewToken":"synthetic-preview-token","adultConfirmed":True,"consent":True}
        assert req.headers.get("x-csrf-token")=="synthetic-csrf" and not req.headers.get("x-careeros-provider-consent")
        state["generation"]+=1
        state["saved"]={"id":"6fa33b1d-70fd-4c91-89b8-7f8411b1c952","revision":1,"status":"SUCCEEDED","provider":"GroqCloud","model":"openai/gpt-oss-20b","feature":"COPILOT","promptVersion":"copilot-safe-v1","generatedAt":stamp(),"updatedAt":stamp(),"answer":{"answer":"Synthetic career advice","nextSteps":["Practice a fictional example."],"uncertainties":[]},"cacheHit":False,"message":""}
        return reply(state["saved"])
    if path=="/api/ai/copilot/results":return reply([state["saved"]] if state["saved"] else [])
    if path.startswith("/api/ai/"):unexpected.append(path);return reply({},403)
    if path in ["/api/career/skill-gap/me","/api/roadmap/me"]:return reply({"status":"NEEDS_PROFILE","message":"Synthetic"})
    if path in ["/api/applications/me","/api/copilot/plans","/api/professional-records/me","/api/interview-practice/sessions"]:return reply([])
    return base.response(route,origin)
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=base.FLAGS)
    ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",respond);page=ctx.new_page();page.on("pageerror",lambda e:errors.append(str(e)))
    # A closed provider window must not silently change a student's chosen tab.
    state["provider"]=None
    for path,title,button in [("/jobs","Job Opportunities","Find Jobs"),("/internships","Internship Opportunities","Find Internships")]:
        page.goto(origin+path,wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name=title,exact=True)).to_be_visible(timeout=30000)
        expect(page.get_by_role("tab",name="Explore Opportunities")).to_have_attribute("aria-selected","true")
        expect(page.get_by_text("Live search is currently unavailable.",exact=True)).to_be_visible()
        expect(page.get_by_role("button",name=button,exact=True)).to_be_disabled()
        page.goto(origin+path+"?mode=analyze",wait_until="domcontentloaded")
        expect(page.get_by_role("tab",name="Analyze an Opportunity")).to_have_attribute("aria-selected","true",timeout=30000)
        expect(page.locator("#opp-panel-manual")).to_be_visible()
        page.get_by_role("tab",name="Explore Opportunities").click()
        expect(page.locator("#opp-panel-search")).to_be_visible()
    assert state["jobs"]==0
    print("PASS provider-off direct Jobs/Internships Explore default, explicit Analyze deep links, no search dispatch",flush=True)
    state["provider"]="provider-jsearch"
    page.goto(origin+"/jobs",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Job Opportunities",exact=True)).to_be_visible(timeout=30000)
    page.locator(".opportunity-combo input").nth(0).fill("Backend Engineer")
    page.locator(".opportunity-combo input").nth(1).fill("India")
    find=page.get_by_role("button",name="Find Jobs",exact=True)
    expect(find).to_be_disabled()
    job_consent=page.get_by_label("I authorize this exact JSearch request once.")
    job_consent.check();expect(find).to_be_enabled()
    page.locator(".opportunity-combo input").nth(1).fill("Hyderabad");expect(find).to_be_disabled()
    job_consent.check();find.click()
    expect(find).to_be_disabled();assert state["jobs"]==1
    print("PASS JSearch explicit exact filter consent, edit invalidation, one mocked dispatch",flush=True)
    state["provider"]="provider-github";page.goto(origin+"/project-intelligence/p1",wait_until="domcontentloaded")
    gh=page.get_by_role("button",name="Check public GitHub evidence",exact=True)
    expect(gh).to_be_visible(timeout=30000);expect(gh).to_be_disabled()
    page.get_by_label("I own this project's record",exact=False).check();expect(gh).to_be_enabled();gh.click()
    expect(page.get_by_text("Public repository review is unavailable",exact=False)).to_be_visible(timeout=15000)
    assert state["github"]==1
    print("PASS GitHub saved owning project and URL consent; 403 blocks repeat",flush=True)
    state["provider"]="provider-groq";page.goto(origin+"/copilot?tab=guidance&mode=conversation&aiFeature=COPILOT",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Career Copilot",exact=True)).to_be_visible(timeout=30000)
    check=page.get_by_role("button",name="Check external AI availability")
    if not check.is_visible():page.get_by_text("Optional external AI guidance",exact=True).click()
    check.click()
    page.get_by_label("General career question").fill("How can I practice software design?")
    preview=page.get_by_role("button",name="Preview exact request",exact=True);preview.click()
    expect(page.get_by_text("Synthetic system instruction",exact=True)).to_be_visible()
    gen=page.get_by_role("button",name="Authorize and generate",exact=True);expect(gen).to_be_disabled()
    page.get_by_label("I confirm I am at least 18 years old.").check();expect(gen).to_be_disabled()
    page.get_by_label("I reviewed these exact messages",exact=False).check();gen.click()
    expect(page.get_by_text("Synthetic career advice",exact=True)).to_be_visible()
    assert state["generation"]==1
    state["provider"]=None;page.goto(origin+"/copilot?tab=guidance&mode=conversation&aiFeature=COPILOT",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Career Copilot",exact=True)).to_be_visible(timeout=30000)
    load=page.get_by_role("button",name="Load saved responses")
    if not load.is_visible():page.get_by_text("Optional external AI guidance",exact=True).click()
    expect(page.get_by_role("button",name="Preview exact request")).to_have_count(0)
    load.click();page.get_by_role("button",name="Open saved response",exact=False).click()
    expect(page.get_by_text("Synthetic career advice",exact=True)).to_be_visible()
    assert state["generation"]==1 and not unexpected and not errors
    print("PASS Groq exact context-free preview, adult+consent, one mocked generation, expired-provider read-only saved result; zero external traffic",flush=True)
    ctx.close();browser.close()
server.shutdown()
