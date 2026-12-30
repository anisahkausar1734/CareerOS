"""Synthetic mobile clarity regression: native disclosures, action order and safe navigation.
Run from frontend: python tests/featureClarityBrowserSmoke.py
Optional --hosted uses the existing built hosted fixture; no real records/provider requests.
"""
import os
from playwright.sync_api import sync_playwright, expect
import uiAuditMatrix as matrix
import resumeCenterBrowserSmoke as base

def reveal(region):
    summary=region.locator("summary").first
    expect(summary).to_be_visible()
    details=summary.locator("..")
    if not details.evaluate("el=>el.open"):
        summary.click()
    expect(details).to_have_attribute("open","")

def before(page,first,second):
    a=page.get_by_text(first,exact=True).first
    b=page.get_by_text(second,exact=True).first
    expect(a).to_be_visible()
    expect(b).to_be_visible()
    assert a.evaluate("(el,other)=>Boolean(el.compareDocumentPosition(other)&Node.DOCUMENT_POSITION_FOLLOWING)",b.element_handle()),(first,second)

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE",base.CHROMIUM),args=base.FLAGS,headless=True)
        ctx=browser.new_context(viewport={"width":320,"height":844},is_mobile=True,has_touch=True,device_scale_factor=2,reduced_motion="reduce")
        ctx.route("**/*",lambda r:matrix.respond(r,origin))
        page=ctx.new_page()
        page.on("pageerror",lambda e:matrix.errors.append(str(e)))
        matrix.scenario="populated"
        def visit(path,title):
            matrix.current=path
            page.goto(origin+path,wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name=title,exact=True).first).to_be_visible(timeout=45000)
            page.evaluate("document.documentElement.dataset.careerTheme='dark'")
        visit("/jobs","Job Opportunities")
        profile=page.get_by_role("region",name="Your Career Profile",exact=True)
        expect(profile.get_by_text("Backend Engineer",exact=True)).not_to_be_visible()
        reveal(profile)
        expect(profile.get_by_text("Backend Engineer",exact=True)).to_be_visible()
        page.get_by_role("tab",name="Analyze an Opportunity",exact=True).click()
        expect(page.get_by_role("heading",name="Analyze an Opportunity",exact=True)).to_be_visible()
        expect(profile).not_to_be_visible()
        page.get_by_role("tab",name="Explore Opportunities",exact=True).click()
        expect(profile).to_be_visible()
        print("PASS mobile opportunity modes and explicit matching disclosure",flush=True)
        visit("/career-explorer","Career Explorer")
        choices=page.get_by_role("region",name="Choose how to explore")
        expect(choices.get_by_role("button")).to_have_count(0)
        reveal(choices)
        expect(choices.get_by_role("button")).to_have_count(6)
        page.get_by_role("button",name="Compare careers (0)",exact=True).click()
        expect(page.get_by_role("heading",name="Compare career paths",exact=True)).to_be_visible()
        print("PASS mobile navigation and optional exploration modes",flush=True)
        visit("/copilot","Career Copilot")
        guided=page.get_by_role("region",name="Guided mode workspace")
        context=guided.get_by_role("region",name="Your Career Context")
        expect(context.get_by_text("Backend Engineer",exact=True)).not_to_be_visible()
        reveal(context)
        expect(context.get_by_text("Backend Engineer",exact=True)).to_be_visible()
        page.locator('[aria-label="Copilot interaction modes"]').get_by_role("button",name="Conversation mode",exact=False).click()
        expect(page.get_by_role("region",name="Conversation mode workspace")).to_be_visible()
        expect(page.get_by_role("button",name="Ask Copilot",exact=True)).to_be_visible()
        print("PASS compact Copilot context, guided and conversation modes",flush=True)
        visit("/roadmap","Career Roadmap")
        # The checklist precedes plan context; its cards and controls remain available.
        before(page,"Weekly checklist","Your plan, at your pace")
        print("PASS active roadmap before contextual metrics",flush=True)
        visit("/resources","Learning Resources")
        filters=page.get_by_text("More filters",exact=True)
        expect(page.get_by_label("Difficulty",exact=True)).not_to_be_visible()
        filters.click()
        page.get_by_label("Difficulty",exact=True).select_option("FOUNDATION")
        expect(page.get_by_text("More filters · Active",exact=True)).to_be_visible()
        print("PASS searchable resources and explicit filter disclosure",flush=True)
        visit("/resume-center?view=builder","Create Resume")
        before(page,"Start your Resume","Choose a layout")
        print("PASS resume builder source before design",flush=True)
        assert not matrix.errors and not matrix.unexpected and not base.UNEXPECTED,(matrix.errors,matrix.unexpected,base.UNEXPECTED)
        assert all(method=="GET" for _,method,_ in matrix.calls)
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
