"""Actual local/closed-hosted feature entry links, synthetic-only. No external or generation requests."""
import os,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import interviewIntegrationBrowserSmoke as fixtures
import externalAiCopilotBrowserSmoke as ai

entries=[
 ("/dashboard","Optional AI next-step guidance","HOME"),
 ("/skill-gap","AI guidance","SKILL_GAP"),
 ("/roadmap","AI guidance","ROADMAP"),
 ("/interview-prep","AI guidance","INTERVIEW"),
 ("/application-tracker","AI guidance","TRACKER")
]
def respond(route,origin):
    path=urllib.parse.urlsplit(route.request.url).path
    if path.startswith(ai.AI+"/"):
        assert route.request.method=="GET" and path in {ai.AI+"/status",ai.AI+"/results"}
        return ai.respond(route,origin)
    return fixtures.respond(route,origin)
def run(origin):
    ai.S["enabled"]=False
    fixtures.tracker.records[:]=[fixtures.row]
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin))
        page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        scope={"HOME":"CareerOS Dashboard","SKILL_GAP":"Skill Gap Analysis","ROADMAP":"Career Roadmap","INTERVIEW":"Interview Prep","TRACKER":"Application Tracker"}
        for path,label,feature in entries:
            page.goto(origin+path,wait_until="domcontentloaded",timeout=90000)
            link=page.get_by_role("link",name=label,exact=True)
            if base.HOSTED:
                expect(link).to_have_count(0)
                continue
            expect(link).to_be_visible(timeout=45000)
            page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
            assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
            page.set_viewport_size({"width":1366,"height":900})
            assert link.get_attribute("href")=="/copilot?tab=guidance&aiFeature="+feature
            link.click()
            expect(page).to_have_url(origin+"/copilot?tab=guidance&aiFeature="+feature)
            expect(page.get_by_role("heading",name="Optional external AI guidance",exact=True)).to_be_visible(timeout=45000)
            expect(page.get_by_text("External AI unavailable",exact=True)).to_be_visible(timeout=45000)
            expect(page.get_by_text("Feature scope: "+scope[feature],exact=True)).to_be_visible()
            assert not any(method!="GET" for method,*_ in ai.calls)
        base.check(not base.ERRORS and not base.UNEXPECTED,"five actual feature links preserve exact feature only and open disabled guidance without automatic generation; closed hosted links absent")
        if base.HOSTED:assert not ai.calls
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"AI feature entry: {len(base.PASSES)} browser groups")
