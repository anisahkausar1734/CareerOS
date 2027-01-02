"""Synthetic browser entry. Mocked API at loopback only; actual PDF fixture parsed separately by ResumeEditableSourceTest/MVC."""
import base64, json, re, urllib.parse, shutil, subprocess
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumeReviewIntelligenceBrowserSmoke as intel
import resumeDirectReviewBrowserSmoke as direct
from refinementWorkflowBrowserSmoke import respond as previous
PDF=intel.valid_pdf()
TEXT="Fictional student practice PDF\nEducation\nTest coursework"
MODE={"status":"READY","saved":"all"}
CALLS=[]
def respond(route,origin):
    u=urllib.parse.urlsplit(route.request.url);path=u.path
    if MODE["saved"]!="all" and path=="/api/resume-portfolio":
        route.fulfill(status=200,content_type="application/json",body=json.dumps([] if MODE["saved"]=="primary" else [direct.ROWS[direct.A]]));return
    if MODE["saved"]=="archive" and path.startswith("/api/resumes/") and path!="/api/resumes/file":
        route.fulfill(status=404,content_type="application/json",body="{}");return
    if path in ("/api/resume-analysis/preview/editable","/api/resume-analysis/preview/editable-saved"):
        assert not base.HOSTED and route.request.method=="POST"
        if path.endswith("editable"):
            assert b"%PDF-1.4" in route.request.post_data_buffer
            assert "filename=\"resume.pdf\"" in route.request.post_data
            assert not u.query
        else:
            q=urllib.parse.parse_qs(u.query)
            assert q["recordId"]==[direct.A] and q["revision"]==[direct.ROWS[direct.A]["uploadedAt"]],q
        CALLS.append(path)
        status=MODE["status"]
        raw={"status":status,"text":TEXT if status in ("READY","PARTIAL") else "","fontFamily":"SERIF","bodySize":12,"pages":2 if status=="PARTIAL" else 1,"readablePages":0 if status=="UNREADABLE" else 1}
        route.fulfill(status=200,content_type="application/json",body=json.dumps(raw));return
    if path=="/api/resume-builder/draft":
        assert route.request.method=="GET" and not base.HOSTED
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"draftId":"a2345678-1234-4234-9234-123456789abc","revision":1,"updatedAt":"2026-12-26T14:00:00Z","draft":{"title":"Created Fictional Resume","template":"MODERN","purpose":"GENERAL","targetRole":"","contact":{"name":"Fictional Student","email":"","phone":"","location":"","headline":"","links":[]},"summary":"Fictional builder project","sections":[]}}));return
    return previous(route,origin)
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        context=browser.new_context(viewport={"width":1440,"height":900})
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.set_default_timeout(30000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.on("dialog",lambda d:d.accept())
        page.goto(origin+"/resume-refinement")
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        expect(page.locator(".refinement-header").get_by_role("link",name="Resume Center")).to_have_count(0)
        upload=page.get_by_label("Choose Resume PDF")
        reference=page.get_by_label("Reference Resume format")
        if base.HOSTED:
            expect(upload).to_have_count(0);expect(reference).to_have_count(0)
            expect(page.get_by_role("button",name="Choose saved Resume")).to_have_count(0)
            base.check(not CALLS,"closed hosted does not expose extraction, reference or saved source")
            browser.close();return
        # Reproduce the exact primary-only chooser issue and the archive-only 404 case.
        page.get_by_role("button",name="Detailed Refinement").click()
        expect(page.get_by_label("Candidate stage (optional)")).to_have_count(0)
        expect(page.locator(".refinement-file-box")).to_contain_text("Drag and drop your resume here");expect(page.locator(".refinement-file-box")).to_contain_text("PDF · Up to 2 MB · Maximum 10 pages")
        expect(page.get_by_label("Candidate context (optional)",exact=True)).to_have_count(0)
        area=page.get_by_label("Opportunity requirements (optional)",exact=True)
        expect(area).to_have_attribute("rows","2"); expect(area).to_have_attribute("maxlength","5000")
        expect(page.get_by_label("Refinement Preferences (optional)")).to_have_attribute("maxlength","1000")
        expect(page.get_by_role("button",name="Expand Opportunity requirements (optional)")).to_have_count(0)
        expect(area).to_have_attribute("placeholder","Paste the job description, eligibility criteria, responsibilities, placement circular or other opportunity requirements...")
        expect(page.get_by_label("Refinement Preferences (optional)")).to_have_attribute("placeholder","Describe how you would like your resume refined, such as highlighting specific projects, keeping it to one page or preserving the existing layout...")
        assert area.evaluate("(e)=>getComputedStyle(e).resize")== "vertical"
        # Native Chromium resize handle retains the ability to enlarge the input.
        area.scroll_into_view_if_needed(); before=area.bounding_box(); page.mouse.move(before["x"]+before["width"]-4,before["y"]+before["height"]-4); page.mouse.down();page.mouse.move(before["x"]+before["width"]-4,before["y"]+before["height"]+75,steps=8);page.mouse.up();assert area.bounding_box()["height"]>before["height"]
        MODE["saved"]="primary"
        choose=page.get_by_role("button",name="Choose saved Resume")
        choose.click()
        expect(page.locator(".refinement-file-box")).to_contain_text(direct.MAIN["fileName"])
        expect(page.locator(".refinement-file-box")).not_to_contain_text("No Resume selected")
        expect(page.get_by_role("group",name="Saved Resume choices")).to_have_count(0)
        expect(page.get_by_text("Choose another file",exact=True)).to_be_visible()
        template=page.get_by_label("Document template",exact=True)
        expect(template).to_have_value("ORIGINAL")
        for choice in ("CLASSIC_ACADEMIC","MODERN","ORIGINAL","REFERENCE","ORIGINAL"):
            template.select_option(choice);expect(template).to_have_value(choice)
        expect(reference).to_have_count(0)
        assert not CALLS
        assert page.locator(".refinement-upload").bounding_box()["height"]<180
        expect(page.locator(".refinement-template-card")).to_have_count(0)
        assert page.get_by_label("Candidate Information (optional)",exact=True).bounding_box()["y"] < page.locator(".refinement-template-inline").bounding_box()["y"] < page.get_by_text("How would you like your Resume refined?",exact=True).bounding_box()["y"]
        assert page.get_by_label("Candidate Information (optional)",exact=True).bounding_box()["y"] < page.get_by_text("How would you like your Resume refined?",exact=True).bounding_box()["y"]
        expect(page.get_by_text("3. Optional evidence and preferences",exact=True)).to_have_count(0)
        MODE["saved"]="archive"
        choose.click()
        expect(page.locator(".refinement-file-box")).to_contain_text("research.pdf")
        expect(page.get_by_role("group",name="Saved Resume choices")).to_have_count(0)
        assert not CALLS
        template.select_option("MODERN")
        MODE["saved"]="all"
        base.check(True,"single primary or archive-only saved source selects immediately; compact layout, template round-trip, evidence and requirements order")
        upload.set_input_files({"name":"invalid.pdf","mimeType":"application/pdf","buffer":b"invalid content"})
        expect(page.get_by_text("The file does not have a PDF header.",exact=True)).to_be_visible()
        upload.set_input_files({"name":"fictional.pdf","mimeType":"application/pdf","buffer":PDF})
        expect(page.locator(".refinement-file-box")).to_contain_text("fictional.pdf")
        expect(template).to_have_value("MODERN")
        template.select_option("CLASSIC_ACADEMIC");template.select_option("ORIGINAL");template.select_option("MODERN")
        expect(page.get_by_role("button",name="Edit extracted text")).to_be_enabled()
        expect(page.get_by_label("Original Resume text")).to_have_count(0)
        expect(page.get_by_label("Reference Resume format")).to_have_count(0)
        assert not CALLS
        page.get_by_role("button",name="Start Resume Refinement").click()
        expect(page.get_by_label("Extracted Resume text",exact=True)).to_contain_text("Fictional student practice PDF")
        expect(page.get_by_label("Original Resume text")).to_have_count(0)
        assert len(CALLS)==1
        page.get_by_role("button",name="Edit extracted text").click()
        expect(page.get_by_label("Original Resume text")).to_have_value(TEXT)
        page.get_by_role("button",name="Hide text editor").click()
        expect(page.get_by_label("Original Resume text")).to_have_count(0)
        assert len(CALLS)==1
        expect(template).to_have_value("MODERN")
        template.select_option("ORIGINAL");template.select_option("CLASSIC_ACADEMIC");template.select_option("ORIGINAL")
        expect(page.get_by_role("button",name="Start Resume Refinement")).to_be_disabled()
        page.get_by_label(re.compile("I reviewed the extracted text")).check()
        page.get_by_role("button",name="Continue refinement").click()
        expect(page.get_by_text(re.compile("Prioritize the most relevant genuine evidence"))).to_be_visible()
        page.get_by_role("button",name="Preview Resume").click()
        paper=page.locator("dialog .refinement-paper-original")
        expect(paper).to_be_visible()
        assert "Georgia" in paper.evaluate("(e)=>getComputedStyle(e).fontFamily")
        assert abs(float(paper.evaluate("(e)=>getComputedStyle(e).fontSize").replace("px",""))-16)<1
        page.keyboard.press("Escape")
        if shutil.which("pdftotext"):
            original_pdf=page.pdf(print_background=True)
            value=subprocess.run(["pdftotext","-","-"],input=original_pdf,check=True,capture_output=True).stdout.decode()
            assert "Fictional student practice PDF" in value and "Start Resume Refinement" not in value
        base.check(True,"real PDF-file input, explicit extraction, confirmation, actual original-style preview and selectable print output")
        page.get_by_role("button",name="Edit inputs").click()
        page.get_by_label("Document template",exact=True).select_option("REFERENCE")
        expect(reference).to_be_visible()
        expect(page.get_by_role("button",name="Continue refinement")).to_be_disabled()
        count=len(CALLS)
        # A synthetic one-pixel PNG is enough to check local-only preview and style controls.
        png=base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNoKEgAAALEAVECMwqQAAAAAElFTkSuQmCC")
        page.get_by_label("I have permission to use this redacted reference for style only.").check()
        reference.set_input_files({"name":"redacted-reference.png","mimeType":"image/png","buffer":png})
        expect(page.get_by_alt_text("Local reference layout")).to_be_visible()
        page.get_by_label("Reference font family").select_option("MONO")
        page.get_by_label("Reference body size").select_option("10")
        page.get_by_label("Reference heading style").select_option("ACCENT")
        page.get_by_role("button",name="Continue refinement").click()
        page.get_by_role("button",name="Preview Resume").click()
        paper=page.locator("dialog .refinement-paper-reference");expect(paper).to_be_visible()
        assert "Courier" in paper.evaluate("(e)=>getComputedStyle(e).fontFamily")
        assert abs(float(paper.evaluate("(e)=>getComputedStyle(e).fontSize").replace("px",""))-13.333)<1
        assert len(CALLS)==count
        page.keyboard.press("Escape")
        if shutil.which("pdftotext"):assert page.pdf(print_background=True)!=original_pdf
        base.check(True,"reference image is never uploaded, chosen typography changes actual rendered/printed template")
        page.get_by_role("button",name="Edit inputs").click()
        page.get_by_label("Document template",exact=True).select_option("ORIGINAL")
        expect(reference).to_have_count(0)
        page.get_by_label("Document template",exact=True).select_option("REFERENCE")
        expect(page.get_by_alt_text("Local reference layout")).to_have_count(0)
        page.get_by_role("button",name="Someone else's Resume").click()
        page.get_by_text("Candidate details (optional)",exact=True).click()
        expect(page.get_by_label("Candidate stage (optional)")).to_be_visible()
        expect(page.get_by_label("Candidate Information (optional)",exact=True)).to_be_visible()
        page.get_by_label("Candidate stage (optional)").select_option("First year")
        expect(page.get_by_label("Candidate Information (optional)",exact=True)).to_be_disabled()
        expect(upload).to_be_disabled();expect(page.get_by_label("Original Resume text")).to_have_count(0)
        expect(page.get_by_role("button",name="Choose saved Resume")).to_have_count(0)
        page.get_by_label(re.compile("I have permission")).check()
        page.get_by_label("Candidate Information (optional)",exact=True).fill("Fictional external context")
        MODE["status"]="UNREADABLE";upload.set_input_files({"name":"scan.pdf","mimeType":"application/pdf","buffer":PDF})
        page.get_by_role("button",name="Edit extracted text").click()
        expect(page.get_by_text(re.compile("No readable text was found"))).to_be_visible()
        expect(page.get_by_label("Original Resume text")).to_have_value("")
        MODE["status"]="PARTIAL";page.locator(".refinement-upload").evaluate("(element,bytes)=>{const dt=new DataTransfer();dt.items.add(new File([new Uint8Array(bytes)],'partial.pdf',{type:'application/pdf'}));element.dispatchEvent(new DragEvent('drop',{bubbles:true,cancelable:true,dataTransfer:dt}));}",list(PDF))
        page.get_by_role("button",name="Edit extracted text").click()
        expect(page.get_by_text(re.compile("Only some pages had readable text"))).to_be_visible()
        expect(page.get_by_role("button",name="Start Resume Refinement")).to_be_disabled()
        page.get_by_label(re.compile("I have permission")).uncheck()
        expect(page.get_by_label("Original Resume text")).to_have_count(0)
        page.get_by_role("button",name="My Resume").click()
        expect(page.get_by_label("Candidate stage (optional)")).to_have_count(0)
        expect(page.get_by_label("Candidate context (optional)",exact=True)).to_have_count(0)
        page.get_by_role("button",name="Someone else's Resume").click()
        page.get_by_text("Candidate details (optional)",exact=True).click()
        expect(page.get_by_label("Candidate stage (optional)")).to_have_value("")
        expect(page.get_by_label("Candidate Information (optional)",exact=True)).to_have_value("")
        base.check(True,"external permission required, unreadable fallback, drag-and-drop partial extraction, revoke clears text, own/external context isolated")
        MODE["status"]="READY"
        direct.overview(page,origin)
        direct.analyze_archive(page,"Research version","AI/ML Engineer","Research internship / fellowship","Academic research internship")
        page.get_by_role("button",name="Refine This Resume").click()
        expect(page.locator(".refinement-file-box")).to_contain_text("research.pdf")
        expect(page.get_by_label("Original Resume text")).to_have_count(0)
        previous_count=len(CALLS)
        page.get_by_role("button",name="Choose saved Resume").click()
        expect(page.get_by_role("group",name="Saved Resume choices").get_by_role("button",name=re.compile("research.pdf"))).to_have_count(0)
        page.get_by_role("group",name="Saved Resume choices").get_by_role("button",name=re.compile("placement.pdf")).click()
        expect(page.locator(".refinement-file-box")).to_contain_text("placement.pdf")
        page.get_by_role("button",name="Choose saved Resume").click()
        page.get_by_role("group",name="Saved Resume choices").get_by_role("button",name=re.compile("research.pdf")).click()
        expect(page.locator(".refinement-file-box")).to_contain_text("research.pdf")
        expect(page.get_by_role("group",name="Saved Resume choices")).to_have_count(0)
        assert len(CALLS)==previous_count
        page.get_by_role("button",name="Edit extracted text").click()
        expect(page.get_by_label("Original Resume text")).to_have_value(TEXT)
        assert len(CALLS)==previous_count+1
        expect(page.get_by_label("Application type")).to_have_value("Research internship / fellowship")
        assert page.locator(".refinement-opportunity-fields").evaluate("(e)=>{const a=e.querySelector('select');const b=e.querySelector('input[role=combobox]');return a.getBoundingClientRect().bottom<=b.getBoundingClientRect().top;}")
        expect(page.get_by_text("Choose a broad opportunity only if useful.",exact=False)).to_have_count(0)
        page.set_viewport_size({"width":390,"height":844})
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,"exact saved archive revision text and context, mobile charcoal, inline saved selection and visual field order")
        page.get_by_role("button",name="Choose created Resume").click()
        expect(page.locator(".refinement-file-box")).to_contain_text("Created Fictional Resume")
        expect(page.get_by_role("button",name="Copy saved draft: Created Fictional Resume")).to_have_count(0)
        expect(page.get_by_label("Original Resume text")).to_have_count(0)
        page.get_by_role("button",name="Edit Resume text").click()
        expect(page.get_by_label("Original Resume text")).to_have_value(re.compile("Fictional Student"))
        expect(page.get_by_label("Document template",exact=True)).to_have_value("MODERN")
        assert len(CALLS)==previous_count+1
        base.check(True,"created Resume shows inside chooser; text editor stays optional and no PDF extraction is triggered")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Refinement PDF {'hosted' if base.HOSTED else 'local'}: {len(base.PASSES)} groups, {len(CALLS)} extraction calls",flush=True)
