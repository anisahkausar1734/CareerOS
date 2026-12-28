"""Synthetic actual frontend Strengths and icon navigation acceptance.
Run: python tests/resumeStrengthsBrowserSmoke.py [--hosted].
All files and API responses are fictional loopback mocks.
"""
import json, re, urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumeAnalyzerBrowserSmoke as analyzer
import resumeReviewIntelligenceBrowserSmoke as intel
import resumePreviewBrowserSmoke as preview
import resumeReviewFlowBrowserSmoke as flow
import resumeResultPresentationBrowserSmoke as presentation
TABS=("Overview","Strengths","Recruiter & ATS","Role & Company Match","Resume Breakdown","Skills & Projects","Interview Insights","Improvements")
presentation.TABS=TABS
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path==preview.CURRENT and analyzer.CASE["name"]=="sparse":
        q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        data=analyzer.fixture(q.get("targetRole",[""])[0],case="dense")
        data["catalogEvidence"]={"version":"literal-skills-v1","coverage":"COMPLETE","terms":[]}
        data["roleMentions"]=[];data["roleNotFound"]=[];data["roleCoverage"]=None;data["profileMentions"]=[];data["profileNotFound"]=[]
        for chk in data["documentEvidence"]["checks"]:
            if chk["id"] not in ("email","education","projects","usable_text","skills"):chk["status"]="NOT_DETECTED"
        base.NETWORK.append((req.method,u.path,u.query,""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps(data));return
    return intel.respond(route,origin)
def choose(page,origin):
    analyzer.visit(page,origin,"dense")
    page.get_by_role("button",name=re.compile("^Review for a role")).click()
    page.get_by_label("Target role",exact=True).select_option("Backend Engineer")
    page.get_by_label("Application type",exact=True).select_option("Industry internship")
    if not base.HOSTED:
        page.get_by_text("Use a saved project (optional)",exact=True).click()
        page.get_by_label("Use one of my saved projects for this review").check()
        page.locator('label:has-text("Saved project") select').select_option("sample-project-1")
    page.get_by_role("button",name="Review existing Resume",exact=True).click()
    expect(page.get_by_role("tab")).to_have_count(8)
def strength_panel(page):return presentation.select(page,"Strengths").get_by_role("region",name="Strengths to build on")
def all_tabs(page):
    expect(page.get_by_role("tab")).to_have_count(8)
    assert page.locator('[role=tab] .resume-tab-icon[aria-hidden=true] svg').count()==8
    overview=page.get_by_role("tab",name="Overview",exact=True)
    overview.focus();overview.press("ArrowRight")
    expect(page.get_by_role("tab",name="Strengths",exact=True)).to_have_attribute("aria-selected","true")
    page.get_by_role("tab",name="Strengths",exact=True).press("ArrowRight")
    expect(page.get_by_role("tab",name="Recruiter & ATS",exact=True)).to_have_attribute("aria-selected","true")
    page.get_by_role("tab",name="Recruiter & ATS",exact=True).press("End")
    expect(page.get_by_role("tab",name="Improvements",exact=True)).to_have_attribute("aria-selected","true")
    page.get_by_role("tab",name="Improvements",exact=True).press("ArrowRight")
    expect(overview).to_have_attribute("aria-selected","true")
    overview.press("ArrowLeft")
    expect(page.get_by_role("tab",name="Improvements",exact=True)).to_have_attribute("aria-selected","true")
    page.get_by_role("tab",name="Improvements",exact=True).press("Home")
    expect(overview).to_have_attribute("aria-selected","true")
    for name in TABS:presentation.select(page,name)
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin));page=ctx.new_page();page.set_default_timeout(30000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        choose(page,origin);all_tabs(page)
        panel=strength_panel(page)
        expect(panel).to_contain_text("Role-related wording you can build on")
        expect(panel).to_contain_text("SQL")
        expect(panel).to_contain_text("not verified proficiency")
        expect(panel).to_contain_text(re.compile("contribution",re.I))
        expect(panel).to_contain_text("Your next step for this opportunity")
        expect(panel).not_to_contain_text("Fictional library prototype")
        if not base.HOSTED:
            expect(panel).to_contain_text("Your explicitly linked project provides context")
            expect(panel).to_contain_text("not been independently verified")
        panel.get_by_role("button",name="Practice explaining evidence",exact=True).click()
        expect(page.get_by_role("tab",name="Interview Insights",exact=True)).to_have_attribute("aria-selected","true")
        base.check(True,"eight accessible Lucide icon tabs, meaningful observed role/contribution cues, private selected project only as labeled context, actual interview link")
        # Sparse and limited review, only observed positive wording or neutral prompts.
        analyzer.visit(page,origin,"sparse",flow.RESULT)
        panel=strength_panel(page)
        expect(panel).to_contain_text("No meaningful positive wording cues were established yet")
        expect(panel).to_contain_text("not a judgment of your abilities")
        expect(panel.locator(".resume-strength-card")).to_have_count(0)
        analyzer.visit(page,origin,"partial",flow.RESULT)
        panel=strength_panel(page)
        expect(panel).to_contain_text("unknown areas are not weaknesses")
        expect(panel).to_contain_text("Java")
        analyzer.visit(page,origin,"scan",flow.RESULT)
        expect(page.get_by_role("heading",name="We could not read the PDF text",exact=True)).to_be_visible()
        expect(page.get_by_text(re.compile("No meaningful strengths can be assessed.*does not reflect your abilities"))).to_be_visible()
        expect(page.get_by_role("tab")).to_have_count(0)
        base.check(True,"sparse/partial/unreadable evidence has neutral constructive guidance, no fabricated achievement or score")
        if not base.HOSTED:
            analyzer.visit(page,origin,"dense",flow.TEMP)
            expect(page.locator("#temporary-file-feedback")).to_contain_text("Select one PDF")
            page.wait_for_timeout(200)
            preview.choose_pdf(page);expect(page.locator("#temporary-file-feedback")).to_contain_text("PDF selected.");preview.permission(page).check()
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            expect(page.get_by_role("heading",name="Temporary resume review result",exact=True)).to_be_visible()
            panel=strength_panel(page)
            expect(panel).to_contain_text("Technical or domain wording detected")
            expect(panel).not_to_contain_text("Your explicitly linked project")
            expect(panel).not_to_contain_text("Your recorded profile")
            expect(panel).not_to_contain_text("Fictional library prototype")
            base.check(True,"temporary strengths only use that PDF and manual opportunity context, no private account project or profile leakage")
        analyzer.visit(page,origin,"dense",flow.RESULT)
        expect(page.get_by_role("tab")).to_have_count(8)
        light_desktop=presentation.tab_contrast(page);all_tabs(page)
        page.set_viewport_size({"width":390,"height":844})
        light=presentation.tab_contrast(page)
        for name in TABS:
            presentation.select(page,name)
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2"),name
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
        dark=presentation.tab_contrast(page)
        for name in TABS:
            presentation.select(page,name)
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2"),name
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        flow.private_state(page,origin)
        base.check(True,f"eight responsive tabs fit mobile light and charcoal dark with measured text contrast {light:.2f}/{dark:.2f}, desktop light {light_desktop:.2f}")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Strengths {'hosted' if base.HOSTED else 'local'}: {len(base.PASSES)} groups, {len(base.NETWORK)} mocked requests",flush=True)
