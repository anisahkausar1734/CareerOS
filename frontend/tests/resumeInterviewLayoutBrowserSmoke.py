"""Unified Resume/Interview headers, actual routes and accessible tabs; API fixtures only."""
import os
import resumeCenterBrowserSmoke as base
import resumeDirectReviewBrowserSmoke as review
import refinementThreeInputsBrowserSmoke as refinement
import createResumeBrowserSmoke as notes
import interviewIntegrationBrowserSmoke as interview
from playwright.sync_api import sync_playwright,expect

def validate(page,title):
    header=page.locator("main .career-feature-header").first
    expect(header.get_by_role("heading",name=title,exact=True)).to_be_visible(timeout=45000)
    assert page.locator("main .career-feature-header").count()==1
    assert header.locator(".career-feature-icon svg").count()==1
    assert header.locator(".career-feature-heading-copy > p").count()==1
    geom=header.evaluate("""e=>({icon:e.querySelector('.career-feature-icon').getBoundingClientRect().width,
      h:Number.parseFloat(getComputedStyle(e.querySelector('h1')).fontSize),
      display:getComputedStyle(e).display,heading:getComputedStyle(e.querySelector('h1')).color})""")
    assert 42<=geom["icon"]<=48 and 25<=geom["h"]<=33 and geom["display"]=="flex",geom
    return geom

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        sections=[
          ("/resume-center","Resume Centre",review.respond),
          ("/resume-center?view=details","Resume Analysis",review.respond),
          ("/resume-center?view=builder","Create Resume",notes.respond),
          ("/resume-refinement","Resume Refinement",refinement.respond),
          ("/interview-prep","Interview & Placement Prep",interview.respond)]
        if not base.HOSTED:sections.insert(2,("/resume-center?view=temporary","Temporary resume review",review.respond))
        active=[review.respond]
        ctx=browser.new_context(viewport={"width":1440,"height":900});ctx.route("**/*",lambda r:active[0](r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        for path,title,respond in sections:
            active[0]=respond
            page.set_viewport_size({"width":1440,"height":900})
            page.goto(origin+path,wait_until="domcontentloaded",timeout=90000)
            if page.locator("html").get_attribute("data-career-theme")=="dark":page.get_by_role("button",name="Dark mode",exact=True).click()
            light=validate(page,title)
            if title=="Resume Centre":
                expect(page.get_by_role("heading",name="Build, Analyze and Grow Your Resume",exact=True,level=2)).to_be_visible()
                assert page.locator("main .career-feature-header").evaluate("(node)=>Boolean(node.compareDocumentPosition(document.querySelector('.resume-overview-hero'))&Node.DOCUMENT_POSITION_FOLLOWING)")
            if title in ("Resume Analysis","Temporary resume review"):
                mode=page.get_by_role("navigation",name="Resume review mode")
                expect(mode).to_be_visible()
                assert page.locator("main .career-feature-header").evaluate("(node)=>Boolean(node.compareDocumentPosition(document.querySelector('nav[aria-label=\"Resume review mode\"]')) & Node.DOCUMENT_POSITION_FOLLOWING)")
                assert page.locator("#resume-center-view-heading").get_attribute("tabindex")=="-1"
            if title=="Interview & Placement Prep":
                tabs=page.get_by_role("navigation",name="Interview Prep views")
                expect(tabs).to_have_class("career-feature-tabs prep-tabs")
                tabs.get_by_role("button",name="Question Bank").click()
                expect(tabs.get_by_role("button",name="Question Bank")).to_have_attribute("aria-current","page")
                expect(page.get_by_role("heading",name="Question and answer bank")).to_be_visible(timeout=45000)
            page.get_by_role("button",name="Dark mode",exact=True).click()
            expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
            dark=validate(page,title);assert light["heading"]!=dark["heading"],(light,dark)
            page.set_viewport_size({"width":390,"height":844})
            validate(page,title)
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3"),title+" overflow"
            base.check(True,"shared header light/dark/mobile "+title)
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print("Unified resume/interview layout:",len(base.PASSES),"groups",flush=True)
