"""Loopback-only synthetic workspace smoke, no real account or provider."""
import json,re,urllib.parse,subprocess,shutil
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumeReviewIntelligenceBrowserSmoke as intel
import resumeDirectReviewBrowserSmoke as direct

def respond(route,origin):
    u=urllib.parse.urlsplit(route.request.url)
    if u.path=="/api/student-profile/"+base.ACCOUNT["email"]:
        base.NETWORK.append((route.request.method,u.path,u.query,""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps(base.PROFILE));return
    if u.path=="/api/resume-analysis/preview/editable-saved":
        q=urllib.parse.parse_qs(u.query);assert q["recordId"]==[direct.A] and q["revision"]==[direct.ROWS[direct.A]["uploadedAt"]]
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"status":"READY","text":"Fictional Candidate\nEducation\nB.Tech","fontFamily":"SANS","bodySize":11,"pages":1,"readablePages":1}));return
    return direct.respond(route,origin)

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.set_default_timeout(20000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.goto(origin+"/resume-refinement")
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        text="Fictional Candidate\nProjects\n• Built Python service\n• Built Python service\nEducation\nB.Tech\nTechnical Skills\nPython"
        page.get_by_role("button",name="Use pasted text").click()
        page.get_by_label("Original Resume text",exact=True).fill(text)
        page.get_by_role("button",name="Detailed Refinement").click()
        page.get_by_label("Application type",exact=True).select_option("Industry internship")
        page.get_by_label("Opportunity requirements (optional)",exact=True).fill("Required qualifications:\nPython or Java\nSQL")
        if not base.HOSTED:
            page.get_by_role("button",name="Select my skills").click()
            page.get_by_role("group",name="Select recorded skills").get_by_label("SQL",exact=True).check()
        page.get_by_role("button",name="Start Resume Refinement").click()
        expect(page.get_by_role("heading",name="Your tailoring workspace")).to_be_visible()
        page.get_by_label("What should change next?").fill("Remove duplicate bullets")
        page.get_by_role("button",name="Suggest changes").click()
        proposal=page.locator(".refinement-proposal").filter(has_text="Remove exact repeated bullets")
        expect(proposal).to_be_visible()
        proposal.get_by_role("button",name="Accept change").click()
        expect(page.get_by_label("Current Resume text")).to_have_value(text.replace("• Built Python service\n• Built Python service","• Built Python service"))
        page.get_by_role("button",name="Undo last refinement").click()
        expect(page.get_by_label("Current Resume text")).to_have_value(text)
        page.get_by_role("button",name="Requirement match").click()
        expect(page.get_by_text("Mandatory literal-label groups: 1/2 before · 1/2 now.",exact=False)).to_be_visible()
        base.check(True,"supported edits, explicit approval, undo and grouped OR match")
        page.get_by_role("button",name="Preview Resume").click()
        expect(page.get_by_role("dialog",name="Resume preview")).to_be_visible()
        page.keyboard.press("Escape")
        expect(page.get_by_role("dialog",name="Resume preview")).to_have_count(0)
        page.get_by_role("button",name="Final Resume",exact=True).click()
        expect(page.get_by_role("button",name="Print / Save as PDF")).to_be_disabled()
        for label in ("I checked every statement","I checked names","I inspected the preview"):
            page.get_by_label(re.compile(label)).check()
        page.get_by_label("Approve this exact version for export.").check()
        expect(page.get_by_role("button",name="Print / Save as PDF")).to_be_enabled()
        with page.expect_download() as d:page.get_by_role("button",name="Download editable text").click()
        assert d.value.path().read_text()==text
        if shutil.which("pdftotext"):
            extracted=subprocess.run(["pdftotext","-","-"],input=page.pdf(print_background=True),check=True,capture_output=True).stdout.decode()
            assert "Fictional Candidate" in extracted and "Built Python service" in extracted and "Final submission checklist" not in extracted,extracted
            base.check(True,"actual browser print produces selectable Resume text, not workspace controls")
        page.get_by_label("Current Resume text").fill(text+"\nSmall edit")
        expect(page.get_by_role("button",name="Print / Save as PDF")).to_be_disabled()
        base.check(True,"preview on demand, approval-required real text download, edits invalidate approval")
        page.set_viewport_size({"width":390,"height":844})
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        page.on("dialog",lambda d:d.accept())
        page.get_by_role("button",name="Edit inputs").click()
        page.get_by_role("button",name="Someone else's Resume").click()
        expect(page.get_by_role("button",name="Use pasted text")).to_be_disabled()
        expect(page.get_by_role("button",name="Select my skills")).to_have_count(0)
        expect(page.get_by_role("button",name="Choose saved Resume")).to_have_count(0)
        expect(page.get_by_role("button",name="Start Resume Refinement")).to_be_disabled()
        page.get_by_label(re.compile("I have permission")).check()
        page.get_by_role("button",name="Use pasted text").click()
        page.get_by_label("Original Resume text").fill("Different fictional candidate\nEducation\nB.Tech")
        count=len(base.NETWORK)
        page.get_by_role("button",name="Start Resume Refinement").click()
        expect(page.get_by_text("Authorized external Resume",exact=True)).to_be_visible()
        assert len(base.NETWORK)==count and not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,"mobile charcoal, external consent and no private account fetch or persistence")
        if not base.HOSTED:
            page.set_viewport_size({"width":1440,"height":900})
            direct.overview(page,origin)
            direct.analyze_archive(page,"Research version","AI/ML Engineer","Research internship / fellowship","Academic research internship")
            page.get_by_role("button",name="Refine This Resume").click()
            expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
            expect(page.get_by_label("Application type",exact=True)).to_have_value("Research internship / fellowship")
            expect(page.get_by_label("Opportunity subtype (optional)",exact=True)).to_have_value("Academic research internship")
            expect(page.locator(".refinement-file-box")).to_contain_text("research.pdf")
            page.get_by_role("button",name="Start Resume Refinement").click()
            expect(page.get_by_label("Extracted Resume text",exact=True)).to_contain_text("Fictional Candidate")
            page.get_by_label(re.compile("I reviewed the extracted text")).check()
            page.get_by_role("button",name="Continue refinement").click()
            expect(page.get_by_role("heading",name="Your tailoring workspace")).to_be_visible()
            direct.ROWS[direct.A]["uploadedAt"]="2026-12-27T12:00:00"
            page.get_by_role("button",name="Check source freshness").click()
            expect(page.get_by_text(re.compile("Source records changed"))).to_be_visible()
            base.check(True,"exact archived review handoff, retained opportunity, changed source detected")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Refinement {'hosted' if base.HOSTED else 'local'}: {len(base.PASSES)} groups, {len(base.NETWORK)} mocked requests",flush=True)
