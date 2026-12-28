"""Synthetic loopback-only review UI; PDF extraction response mocked at existing API."""
import json,re,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import refinementPdfBrowserSmoke as pdf
LISTING="Required qualifications:\nPython or Java\nGraduation batch: 2027 or 2028\nMinimum CGPA 8 / 10\nAllowed branches: CSE or IT\nPreferred qualifications:\nDocker\nResponsibilities:\nMaintain APIs\nHow to apply:\nSubmit PDF"
CALLS=[]
MODE={"status":"READY"}
def respond(route,origin):
    path=urllib.parse.urlsplit(route.request.url).path
    if path=="/api/resume-analysis/preview/editable":
        assert not base.HOSTED and route.request.method=="POST"
        assert b"%PDF-" in route.request.post_data_buffer and "filename=\"requirements.pdf\"" in route.request.post_data
        CALLS.append(path)
        status=MODE["status"]
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"status":status,"text":LISTING if status in ("READY","PARTIAL") else "","fontFamily":"SANS","bodySize":11,"pages":2 if status=="PARTIAL" else 1,"readablePages":1}))
        return
    return pdf.respond(route,origin)
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(20000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.on("dialog",lambda d:d.accept())
        page.goto(origin+"/resume-refinement")
        expect(page.get_by_role("heading",name="Resume Refinement")).to_be_visible()
        expect(page.get_by_text("Readable structure, relevant evidence, clear contribution and next steps.",exact=False)).to_have_count(0)
        expect(page.get_by_text("Use these fields only to classify or supplement exact documented lines.",exact=False)).to_have_count(0)
        if base.HOSTED: # no PDF read in closed synthetic hosted build
            assert "application/pdf" not in page.get_by_label("Supporting document (optional)",exact=True).get_attribute("accept")
            browser.close();return
        page.get_by_role("button",name="Use pasted text").click()
        page.get_by_label("Original Resume text",exact=True).fill("Fictional Student\nGraduation year: 2028\nCGPA: 7.5/10\nBranch: CSE\nProjects\n• Built Python app")
        req=page.get_by_label("Opportunity requirements (optional)",exact=True)
        expect(req).to_be_visible();expect(page.locator(".refinement-requirements-composer").first).to_contain_text("Attach document");expect(page.locator(".refinement-requirements-composer").first).to_contain_text("Add link");expect(req).to_have_attribute("placeholder","Paste the job description, eligibility criteria, responsibilities, placement circular or other opportunity requirements...");expect(page.get_by_label("Refinement Preferences (optional)")).to_have_attribute("placeholder","Describe how you would like your resume refined, such as highlighting specific projects, keeping it to one page or preserving the existing layout...");expect(page.locator(".refinement-expand-button")).to_have_count(0);assert req.evaluate("(e)=>getComputedStyle(e).resize")== "vertical";expect(page.get_by_label("Minimum academic score",exact=True)).to_have_count(0)
        page.get_by_role("button",name="Detailed Refinement").click()
        expect(page.get_by_text("Enter other explicit eligibility criteria",exact=True)).to_have_count(0)
        expect(page.get_by_label("Allowed graduation years",exact=True)).to_have_count(0)
        expect(page.get_by_label("I supplied the actual documented criteria",exact=True)).to_have_count(0)
        expect(page.get_by_label("Additional Eligibility Criteria (Optional)",exact=True)).to_have_count(0);expect(page.get_by_label("Mandatory requirements — one per line",exact=True)).to_have_count(0)
        page.get_by_role("button",name="Add link").click();page.get_by_label("Official opportunity link (optional)").fill("https://example.org/opportunity")
        expect(page.get_by_role("link",name="Open listing in new tab")).to_have_attribute("href","https://example.org/opportunity");expect(page.locator(".refinement-attachment-row")).to_contain_text("example.org");expect(req).to_have_attribute("placeholder","Paste additional opportunity requirements...")
        req.fill("Fictional placement listing")
        page.get_by_label("Supporting document (optional)",exact=True).set_input_files({"name":"opportunity.pdf","mimeType":"application/pdf","buffer":pdf.PDF})
        assert not CALLS
        page.get_by_role("button",name="Read document").click();expect(page.locator(".refinement-attachment-row")).to_contain_text("opportunity.pdf");expect(req).to_have_value("Fictional placement listing")
        page.get_by_text("Review extracted document text",exact=True).click();expect(page.get_by_label("Extracted opportunity requirements")).to_have_value(LISTING)
        assert len(CALLS)==1
        MODE["status"]="PARTIAL"
        page.get_by_label("Supporting document (optional)",exact=True).set_input_files({"name":"partial.pdf","mimeType":"application/pdf","buffer":pdf.PDF})
        page.get_by_role("button",name="Read document").click()
        expect(page.get_by_text("Complete readable text was not available.",exact=False)).to_be_visible()
        expect(req).to_have_value("Fictional placement listing");assert len(CALLS)==2
        req.fill("Fictional placement listing\nEligibility:\nNo active backlogs\nMinimum availability: 3 months")
        page.get_by_role("button",name="Remove opportunity document").click();expect(page.get_by_label("Extracted opportunity requirements")).to_have_count(0);expect(req).to_have_value("Fictional placement listing\nEligibility:\nNo active backlogs\nMinimum availability: 3 months")
        page.get_by_label("Supporting document (optional)",exact=True).set_input_files({"name":"text.txt","mimeType":"text/plain","buffer":LISTING.encode()})
        page.get_by_role("button",name="Read document").click();expect(page.locator(".refinement-attachment-row")).to_contain_text("text.txt");expect(req).to_have_value("Fictional placement listing\nEligibility:\nNo active backlogs\nMinimum availability: 3 months");assert len(CALLS)==2
        page.get_by_label("Improve formatting and structure",exact=True).check()
        page.get_by_role("button",name="Start Resume Refinement").click()
        expect(page.get_by_role("heading",name="Your tailoring workspace")).to_be_visible()
        expect(page.get_by_text("A documented mandatory eligibility criterion is not satisfied.",exact=False)).to_be_visible()
        page.get_by_role("button",name="Requirement match").click()
        expect(page.get_by_text("Mandatory literal-label groups: 1/1 before",exact=False)).to_be_visible()
        row=page.locator(".refinement-eligibility-row").filter(has_text="Academic score / CGPA:")
        expect(row).to_contain_text("NOT SATISFIED")
        expect(row).to_contain_text("Original Resume text")
        row.get_by_text("Confirm or correct this condition").click()
        row.get_by_label("Actual applicant value").fill("8.5");expect(row).to_contain_text("REQUIRES CONFIRMATION")
        row.get_by_role("button",name="Confirm these values").click();expect(row).to_contain_text("SATISFIED")
        expect(row).not_to_contain_text("NOT SATISFIED")
        expect(page.get_by_role("heading",name="Eligibility Assessment")).to_be_visible()
        backlog=page.locator(".refinement-eligibility-row").filter(has_text="Active backlogs:")
        expect(backlog).to_contain_text("INSUFFICIENT INFORMATION")
        backlog.get_by_text("Confirm or correct this condition").click();backlog.get_by_label("Actual applicant value").fill("0");backlog.get_by_role("button",name="Confirm these values").click();expect(backlog).to_contain_text("SATISFIED")
        availability=page.locator(".refinement-eligibility-row").filter(has_text="Availability:")
        availability.get_by_text("Confirm or correct this condition").click();availability.get_by_role("button",name="Skip for now").click();expect(availability).to_contain_text("Clarification skipped")
        page.get_by_text("Add a documented eligibility condition",exact=True).click();page.get_by_label("Documented condition",exact=True).fill("Must present original work");page.get_by_role("button",name="Add condition",exact=True).click()
        manual=page.locator(".refinement-eligibility-row").filter(has_text="Must present original work");expect(manual).to_contain_text("REQUIRES CONFIRMATION");manual.get_by_text("Confirm or correct this condition").click();manual.get_by_role("button",name="Remove from comparison").click();expect(manual).to_have_count(0)
        expect(page.get_by_text("1 condition(s) removed from comparison.",exact=False)).to_be_visible()
        expect(page.get_by_text("A documented mandatory eligibility criterion is not satisfied.",exact=False)).to_have_count(0)
        base.check(True,"actual listing upload selected explicitly, complete versus partial text, no link fetch, supported OR and academic comparison, correction requires confirmation")
        page.get_by_role("button",name="Edit inputs").click()
        page.set_viewport_size({"width":390,"height":844})
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
        expect(req).to_be_visible();expect(page.locator(".refinement-requirements-composer").first).to_contain_text("Attach document");expect(page.locator(".refinement-requirements-composer").first).to_contain_text("Add link");expect(req).to_have_value("Fictional placement listing\nEligibility:\nNo active backlogs\nMinimum availability: 3 months");expect(page.locator(".refinement-expand-button")).to_have_count(0)
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        assert not any("example.org/opportunity" in str(r) for r in base.NETWORK)
        base.check(True,"mobile charcoal and no external fetch")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Refinement opportunity: {len(base.PASSES)} groups, {len(CALLS)} explicit PDF extraction calls",flush=True)
