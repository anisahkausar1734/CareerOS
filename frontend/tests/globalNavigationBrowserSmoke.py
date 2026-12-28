"""Actual signed-in synthetic browser shell: independent viewport scroll, history and drawer."""
import json,re,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
from refinementWorkflowBrowserSmoke import respond as old
def respond(route,origin):
    path=urllib.parse.urlsplit(route.request.url).path
    if path in ("/api/career/skill-gap/me","/api/roadmap/me","/api/applications/me"):
        route.fulfill(status=200,content_type="application/json",body=json.dumps([] if "applications" in path else {"status":"NOT_READY"}));return
    return old(route,origin)
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":650})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(20000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.on("dialog",lambda d:d.accept())
        page.goto(origin+"/resume-refinement",wait_until="domcontentloaded",timeout=90000)
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        nav=page.get_by_role("navigation",name="CareerOS navigation");scroll=nav.locator(".career-sidebar-scroll");content=page.locator("#student-workspace-content")
        back=page.get_by_role("button",name="Back",exact=True)
        expect(back).to_be_visible();expect(back).to_have_text("");assert page.locator(".home-search svg").count()==1;expect(page.get_by_role("button",name="Search features")).to_have_count(1);expect(nav).to_be_visible();expect(nav.get_by_role("button",name="Collapse sidebar")).to_be_visible()
        assert scroll.evaluate("(e)=>e.scrollHeight>e.clientHeight") and content.evaluate("(e)=>e.scrollHeight>e.clientHeight")
        scroll.evaluate("(e)=>e.scrollTop=100");content.evaluate("(e)=>e.scrollTop=250");page.wait_for_timeout(100)
        sb=scroll.evaluate("(e)=>e.scrollTop");main=content.evaluate("(e)=>e.scrollTop")
        assert sb>0 and main>0
        page.mouse.move(600,450);page.mouse.wheel(0,180);page.wait_for_timeout(200)
        assert content.evaluate("(e)=>e.scrollTop")>main and scroll.evaluate("(e)=>e.scrollTop")==sb
        main=content.evaluate("(e)=>e.scrollTop")
        page.mouse.move(110,300);page.mouse.wheel(0,100);page.wait_for_timeout(200)
        assert scroll.evaluate("(e)=>e.scrollTop")>sb and content.evaluate("(e)=>e.scrollTop")==main
        assert page.evaluate("window.scrollY")==0
        base.check(True,"actual wheel scroll independence and zero document scroll")
        page.get_by_role("button",name="Collapse sidebar").click();expect(nav).not_to_be_visible()
        assert content.bounding_box()["x"]<10
        expect(page.get_by_role("button",name="Expand sidebar")).to_have_attribute("aria-expanded","false")
        page.get_by_role("button",name="Expand sidebar").click();expect(nav).to_be_visible()
        assert content.bounding_box()["x"]>=200
        content.evaluate("(e)=>e.scrollTop=390");page.wait_for_timeout(150);saved=content.evaluate("(e)=>e.scrollTop")
        nav.get_by_role("link",name="Resume Centre",exact=True).click();page.wait_for_url("**/resume-center")
        expect(page.get_by_role("heading",name="Resume Portfolio")).to_be_visible()
        back.click();page.wait_for_url("**/resume-refinement");expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        page.wait_for_function("(y)=>Math.abs(document.querySelector('#student-workspace-content').scrollTop-y)<5",arg=saved)
        page.go_forward();page.wait_for_url("**/resume-center")
        page.get_by_role("searchbox",name="Search CareerOS features").fill("ATS")
        page.get_by_role("link",name="Resume Center · ATS check").click();page.wait_for_url("**/resume-center?tab=ats")
        back.click();page.wait_for_url("**/resume-center")
        assert urllib.parse.urlsplit(page.url).query==""
        page.go_forward();page.wait_for_url("**/resume-center?tab=ats")
        base.check(True,"desktop collapse/expand, real in-app Back and Forward including query state, main scroll restored")
        page.set_viewport_size({"width":390,"height":844})
        expect(nav).not_to_be_visible();assert page.locator(".home-search svg").count()==1;toggle=page.get_by_role("button",name="Expand sidebar")
        toggle.click();drawer=page.get_by_role("dialog",name="CareerOS menu");expect(drawer).to_be_visible()
        expect(page.get_by_role("button",name="Close sidebar",exact=True)).to_be_focused()
        page.keyboard.press("Shift+Tab");assert drawer.evaluate("(e)=>e.contains(document.activeElement)")
        page.keyboard.press("Escape");expect(drawer).to_have_count(0);expect(toggle).to_be_focused()
        toggle.click();drawer=page.get_by_role("dialog",name="CareerOS menu");expect(drawer).to_be_visible()
        # Click the unobscured part of the backdrop; the drawer itself is not dismissed on internal interaction.
        page.locator(".workspace-sidebar-backdrop").click(position={"x":380,"y":400});expect(drawer).to_have_count(0);expect(toggle).to_be_focused()
        toggle.click();page.get_by_role("navigation",name="CareerOS navigation").get_by_role("link",name="Resume Refinement",exact=True).click()
        page.wait_for_url("**/resume-refinement");expect(page.get_by_role("dialog",name="CareerOS menu")).to_have_count(0)
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        page.get_by_role("button",name="Dark mode",exact=True).click();expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
        expect(page.get_by_role("combobox",name="Target role / specialization (optional)")).to_have_attribute("placeholder","Select or type a role.")
        expect(page.get_by_role("combobox",name="Company/Organization (optional)")).to_have_attribute("placeholder","Select or type a company or organization.")
        assert page.evaluate("document.querySelector('#student-workspace-content').scrollWidth <= document.querySelector('#student-workspace-content').clientWidth+2")
        back.click();page.wait_for_url("**/resume-center?tab=ats")
        base.check(True,"mobile modal drawer, focus trap/Escape/backdrop, link navigation and dark content without horizontal overflow")
        # Full reload is a new in-memory history boundary. The safe Back cannot leave the app or go to authentication.
        page.goto(origin+"/resume-refinement",wait_until="domcontentloaded",timeout=90000);expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        back.click();page.wait_for_url("**/dashboard");expect(page.get_by_role("heading",name=re.compile("Welcome"))).to_be_visible()
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,"direct deep-link Back falls back to Home instead of external/login")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Global navigation: {len(base.PASSES)} groups, {len(base.NETWORK)} synthetic requests",flush=True)
