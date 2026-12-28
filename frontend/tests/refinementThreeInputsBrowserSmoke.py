"""Synthetic local/hosted UI; no real candidate files/provider calls."""
import json,re,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import refinementPdfBrowserSmoke as pdf
from refinementWorkflowBrowserSmoke import respond as old
DOC="Certification: Synthetic Credential\nResearch: Synthetic experiment\nCGPA: 8.5/10"
CALLS=[]
def respond(route,origin):
    u=urllib.parse.urlsplit(route.request.url)
    if u.path=="/api/portfolio/me":
        assert not base.HOSTED
        route.fulfill(status=200,content_type="application/json",body=json.dumps([{"id":"a1234567-1234-4321-8123-123456789abc","projectName":"Sample Portfolio Project","status":"COMPLETED","techStack":["SQL"],"individualContribution":"Built a fictional SQL query","achievements":"Tested with fictional data"}]));return
    if u.path=="/api/resume-analysis/preview/editable":
        assert "filename=\"candidate.pdf\"" in route.request.post_data
        assert not base.HOSTED;CALLS.append(u.path)
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"status":"READY","text":DOC,"pages":1,"readablePages":1,"fontFamily":"SANS","bodySize":11}));return
    return old(route,origin)
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(45000);page.on("dialog",lambda d:d.accept());page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.goto(origin+"/resume-refinement",wait_until="domcontentloaded",timeout=60000)
        expect(page.get_by_role("heading",name="Resume Refinement")).to_be_visible()
        req=page.get_by_label("Opportunity requirements (optional)");candidate=page.get_by_label("Candidate Information (optional)");preferences=page.get_by_label("Refinement Preferences (optional)")
        expect(req).to_have_attribute("placeholder","Paste the job description, eligibility criteria, responsibilities, placement circular or other opportunity requirements...")
        expect(candidate).to_have_attribute("placeholder","Mention any skills, projects, internships, achievements, certifications, research or experience not included in the resume...")
        expect(preferences).to_have_attribute("placeholder","Describe how you would like your resume refined, such as highlighting specific projects, keeping it to one page or preserving the existing layout...")
        page.get_by_role("button",name="Detailed Refinement").click()
        expect(page.get_by_text("Review Extracted Requirements",exact=True)).to_have_count(0)
        expect(page.get_by_label("Mandatory requirements — one per line",exact=True)).to_have_count(0)
        expect(page.get_by_label("Additional Eligibility Criteria (Optional)",exact=True)).to_have_count(0)
        page.get_by_role("button",name="Use pasted text").click()
        page.get_by_label("Original Resume text",exact=True).fill("Fictional Student\nProjects\n• Built a Python service\nEducation\nB.Tech")
        req.fill("Required qualifications:\nJava\nEligibility:\nMinimum CGPA 8/10\nHow to apply:\nSubmit PDF")
        review=page.locator(".refinement-extracted-review");expect(review).to_be_visible();expect(review).not_to_have_attribute("open","")
        review.get_by_text("Review Extracted Requirements",exact=True).click()
        row=review.locator(".refinement-requirement-entry").filter(has_text="Pasted opportunity listing").first
        expect(row.get_by_label("Requirement text")).to_have_value("Java")
        row.get_by_label("Classification").select_option("preferred")
        grade=review.locator("section").filter(has=page.get_by_role("heading",name="Eligibility",exact=True)).locator(".refinement-requirement-entry").first
        grade.get_by_label("Requirement text").fill("Minimum CGPA 7/10")
        review.get_by_label("Missing documented requirement").fill("Python or SQL")
        review.locator(".refinement-requirement-entry").last.locator("select").select_option("required");review.get_by_role("button",name="Add requirement",exact=True).click()
        submission=review.locator("section").filter(has=page.get_by_role("heading",name="Submission instructions",exact=True)).locator(".refinement-requirement-entry").first
        submission.get_by_role("button",name="Remove requirement").click();expect(review.get_by_text("Removed requirements (not used in comparison)")).to_be_visible()
        candidate.fill("I built a fictional tracker project\nCertification: Synthetic Course")
        if not base.HOSTED:
            page.get_by_role("button",name="Select my skills").click()
            page.get_by_role("group",name="Select recorded skills").get_by_label("SQL",exact=True).check()
            expect(page.get_by_role("button",name="Remove skill SQL")).to_be_visible()
            page.get_by_role("button",name="Select my projects").click();page.get_by_role("group",name="Select recorded projects").get_by_label("Sample Portfolio Project (recorded, not verified)",exact=True).check();expect(page.get_by_role("button",name="Remove project Sample Portfolio Project")).to_be_visible()
            page.get_by_label("Candidate supporting document (optional)").set_input_files({"name":"candidate.pdf","mimeType":"application/pdf","buffer":pdf.PDF})
            assert not CALLS;page.get_by_role("button",name="Read candidate document").click();expect(page.get_by_text("Candidate text loaded.",exact=False)).to_be_visible()
            assert len(CALLS)==1
        else:
            expect(page.get_by_role("button",name="Select my skills")).to_have_count(0)
            page.get_by_label("Candidate supporting document (optional)").set_input_files({"name":"candidate.txt","mimeType":"text/plain","buffer":DOC.encode()})
            page.get_by_role("button",name="Read candidate document").click()
        page.get_by_text("Review extracted candidate text",exact=True).click();expect(page.get_by_label("Extracted candidate information")).to_have_value(DOC)
        expect(candidate).to_have_value("I built a fictional tracker project\nCertification: Synthetic Course")
        expect(req).to_have_value("Required qualifications:\nJava\nEligibility:\nMinimum CGPA 8/10\nHow to apply:\nSubmit PDF")
        page.get_by_role("button",name="Start Resume Refinement").click();expect(page.get_by_role("heading",name="Your tailoring workspace")).to_be_visible()
        page.get_by_role("button",name="Find all suggested changes").click()
        if not base.HOSTED:
            project=page.locator(".refinement-proposal").filter(has_text="Consider project: Sample Portfolio Project");expect(project.get_by_role("button",name="Accept change")).to_be_disabled();expect(page.get_by_label("Current Resume text")).not_to_have_value(re.compile("Sample Portfolio Project"))
        cert=page.locator(".refinement-proposal").filter(has_text="Synthetic Credential").first;expect(cert).to_be_visible();expect(cert.get_by_role("button",name="Accept change")).to_be_disabled()
        cert.get_by_label(re.compile("I confirm these exact added facts")).check();cert.get_by_role("button",name="Accept change").click()
        expect(page.get_by_label("Current Resume text")).to_have_value(re.compile("Synthetic Credential"))
        page.get_by_role("button",name="Requirement match").click();expect(page.get_by_text("Mandatory literal-label groups: 1/1 before",exact=False)).to_be_visible()
        row=page.locator(".refinement-eligibility-row").filter(has_text="Academic score / CGPA:");expect(row).to_contain_text("SATISFIED");expect(row).to_contain_text("Supporting candidate document")
        expect(page.locator(".refinement-proposal").filter(has_text="Synthetic Credential")).to_have_count(0)
        base.check(True,"populated classified review, corrections/add/remove, isolated applicant document, selected skills and individually confirmed factual addition")
        page.get_by_role("button",name="Edit inputs").click()
        page.get_by_role("button",name="Remove candidate document").click();expect(page.get_by_label("Extracted candidate information")).to_have_count(0);expect(candidate).to_have_value("I built a fictional tracker project\nCertification: Synthetic Course")
        page.get_by_role("button",name="Someone else's Resume").click()
        expect(page.get_by_role("button",name="Select my skills")).to_have_count(0);expect(page.get_by_role("button",name="Select my projects")).to_have_count(0)
        expect(candidate).to_have_value("")
        page.set_viewport_size({"width":390,"height":844});page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark");assert page.evaluate("document.querySelector('#student-workspace-content').scrollWidth<=document.querySelector('#student-workspace-content').clientWidth+2")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,"candidate attachment removable without deleting manual text; external mode clears own sources, mobile charcoal")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Three inputs: {len(base.PASSES)} groups, {len(CALLS)} explicit candidate PDF calls",flush=True)
