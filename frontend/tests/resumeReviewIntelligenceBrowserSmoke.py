"""Synthetic browser acceptance for opportunity-aware eight-tab review.
Run from frontend: python tests/resumeReviewIntelligenceBrowserSmoke.py [--hosted].
Every API response/PDF is fictional and intercepted; no live service or real data.
"""
import json, re, urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumeAnalyzerBrowserSmoke as analyzer
import resumeInputBrowserSmoke as inputs
import resumePreviewBrowserSmoke as preview
import resumeReviewFlowBrowserSmoke as flow
import resumeResultPresentationBrowserSmoke as presentation
import resumeChecklistScoreBrowserSmoke as scoring
TABS=("Overview","Strengths","Recruiter & ATS","Role & Company Match","Resume Breakdown","Skills & Projects","Interview Insights","Improvements")
presentation.TABS=TABS
FILE_CALLS=[]
PROJECT={"id":"sample-project-1","projectName":"Fictional library prototype","status":"COMPLETED","techStack":["Java","SQL"],"individualContribution":"Fictional task","achievements":"Fictional recorded result"}
def valid_pdf():
    content=b"BT /F1 12 Tf 72 720 Td (Fictional student practice PDF) Tj ET"
    items=[b"<< /Type /Catalog /Pages 2 0 R >>",b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",b"<< /Length "+str(len(content)).encode()+b" >>\nstream\n"+content+b"\nendstream"]
    body=b"%PDF-1.4\n"; offsets=[0]
    for i,item in enumerate(items,1):offsets.append(len(body));body+=f"{i} 0 obj\n".encode()+item+b"\nendobj\n"
    xref=len(body);body+=b"xref\n0 6\n0000000000 65535 f \n"
    for n in offsets[1:]:body+=f"{n:010d} 00000 n \n".encode()
    return body+b"trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n"+str(xref).encode()+b"\n%%EOF\n"
PDF=valid_pdf()
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path in ("/api/resumes/file",inputs.PORT+"/"+inputs.ARCHIVE+"/file"):
        assert not base.HOSTED and req.method=="GET"
        FILE_CALLS.append(u.path)
        base.NETWORK.append((req.method,u.path,u.query,""))
        route.fulfill(status=200,content_type="application/pdf",body=PDF,headers={"Cache-Control":"no-store"});return
    if u.path=="/api/portfolio/me" and req.method=="GET":
        base.NETWORK.append((req.method,u.path,u.query,""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps([PROJECT]));return
    return inputs.respond(route,origin)
def edit(page):
    page.get_by_role("button",name="Edit review context",exact=True).click()
    expect(page.get_by_role("heading",name="Resume Analysis",exact=True)).to_be_visible()
def category(page,value,subtype=None):
    page.get_by_label("Application type",exact=True).select_option(value)
    if subtype is not None:page.get_by_label("Opportunity subtype (optional)",exact=True).select_option(subtype)
def review(page):
    page.get_by_role("button",name="Review existing Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(8)
def executive(page):
    return page.get_by_role("region",name="Opportunity-aware executive summary")
def preview_original(page,path=None):
    prior=len(FILE_CALLS)
    btn=page.get_by_role("button",name="View Original Resume",exact=True)
    expect(btn).to_be_visible()
    expect(page.get_by_role("dialog",name="Original PDF")).to_have_count(0)
    btn.click()
    dlg=page.get_by_role("dialog",name="Original PDF")
    expect(dlg).to_be_visible()
    expect(dlg.locator("iframe")).to_have_attribute("src",re.compile("^blob:"))
    expect(dlg.get_by_role("link",name="Open in browser PDF viewer")).to_have_attribute("href",re.compile("^blob:"))
    if path:assert FILE_CALLS[prior:]==[path]
    else:assert len(FILE_CALLS)==prior
    dlg.get_by_role("button",name="Close preview").press("Escape")
    expect(dlg).to_have_count(0)
    expect(btn).to_be_focused()
    assert page.locator("dialog iframe").count()==0
def choose_setup(page,origin):
    analyzer.visit(page,origin,"dense")
    category(page,"Industry internship","Core engineering")
    choose=page.get_by_role("button",name=re.compile("^Review for a role"));choose.click()
    page.get_by_label("Target role",exact=True).select_option("Backend Engineer")
    if not base.HOSTED:
        page.get_by_text("Use a saved project (optional)",exact=True).click()
        page.get_by_label("Use one of my saved projects for this review").check()
        page.locator('label:has-text("Saved project") select').select_option("sample-project-1")
    review(page)
    expect(executive(page)).to_contain_text("Internship review")
    expect(executive(page)).to_contain_text("Core engineering")
    expect(executive(page)).to_contain_text("measurement constraints")
    expect(executive(page)).to_contain_text("Key findings and next steps")
    assert 3<=executive(page).locator("ol li").count()<=5
    page.get_by_text("Screening readiness: what was actually assessed",exact=True).click()
    expect(executive(page)).to_contain_text("Human review needed")
    ring=page.locator(".resume-result-score-ring").get_attribute("aria-label")
    if not base.HOSTED:preview_original(page,"/api/resumes/file")
    else:expect(page.get_by_role("button",name="View Original Resume",exact=True)).to_have_count(0)
    base.check(True,"own selected internship/subtype, actual executive and six screening stages; authorized original on demand (hosted hidden)")
    overview=page.get_by_role("tab",name="Overview",exact=True);overview.focus();overview.press("ArrowRight")
    expect(page.get_by_role("tab",name="Strengths",exact=True)).to_have_attribute("aria-selected","true")
    page.get_by_role("tab",name="Strengths",exact=True).press("ArrowRight")
    expect(page.get_by_role("tab",name="Recruiter & ATS",exact=True)).to_have_attribute("aria-selected","true")
    page.get_by_role("tab",name="Recruiter & ATS",exact=True).press("End")
    expect(page.get_by_role("tab",name="Improvements",exact=True)).to_have_attribute("aria-selected","true")
    page.get_by_role("tab",name="Improvements",exact=True).press("Home")
    expect(overview).to_have_attribute("aria-selected","true")
    for name in TABS:presentation.select(page,name)
    panel=presentation.select(page,"Resume Breakdown")
    triggers=panel.locator("section.resume-result-group button[aria-expanded]")
    assert triggers.count()==7
    triggers.nth(0).click();triggers.nth(1).click()
    expect(triggers.nth(0)).to_have_attribute("aria-expanded","false")
    expect(triggers.nth(1)).to_have_attribute("aria-expanded","true")
    assert panel.locator("section.resume-result-group li.resume-review-signal").count()==39
    panel=presentation.select(page,"Recruiter & ATS")
    expect(panel).to_contain_text("Simulated recruiter first pass")
    expect(panel).to_contain_text("ATS document evidence")
    panel=presentation.select(page,"Skills & Projects")
    expect(panel).to_contain_text("Skill gaps vs. document gaps")
    if not base.HOSTED:
        panel.get_by_text("Use a saved project (optional)",exact=True).click()
        expect(panel).to_contain_text("Fictional library prototype")
    interview=presentation.select(page,"Interview Insights")
    expect(interview).to_contain_text("Detected skill")
    if not base.HOSTED:expect(interview).to_contain_text("Fictional library prototype")
    expect(interview).to_contain_text("no review data transferred")
    base.check(True,"eight keyboard-accessible tabs, all evidence panels retained, one-open 39-check breakdown and actual role/project interview prompts")
    edit(page);category(page,"Research internship / fellowship")
    expect(page.get_by_label("Opportunity subtype (optional)",exact=True)).to_have_value("")
    category(page,"Research internship / fellowship","Laboratory / R&D internship")
    review(page)
    expect(executive(page)).to_contain_text("Research opportunity review")
    expect(executive(page)).to_contain_text("methods")
    expect(executive(page)).to_contain_text("Laboratory / R&D internship")
    assert page.locator(".resume-result-score-ring").get_attribute("aria-label")==ring
    edit(page);category(page,"Higher studies","Doctoral program")
    review(page)
    expect(executive(page)).to_contain_text("Academic / higher studies review")
    expect(executive(page)).to_contain_text("different length and structure")
    assert page.locator(".resume-result-score-ring").get_attribute("aria-label")==ring
    panel=presentation.select(page,"Interview Insights");expect(panel).to_contain_text("study further")
    edit(page);category(page,"Campus placement / graduate job","Campus placement")
    review(page);expect(executive(page)).to_contain_text("Placement / graduate job review")
    assert page.locator(".resume-result-score-ring").get_attribute("aria-label")==ring
    base.check(True,"same PDF research, higher studies and placement visibly change guidance and interview focus without altering document checklist score")
def eligibility(page):
    edit(page);page.get_by_role("button",name=re.compile("^Specific opportunity")).click()
    page.get_by_label("Target role",exact=True).select_option("Backend Engineer")
    if page.locator("#resume-ats").get_attribute("open") is None:page.locator("#resume-ats > summary").click()
    page.get_by_text("Mark required vs preferred criteria (optional)",exact=True).click()
    page.get_by_label("Required skills or criteria (optional)").fill("Java OR Python\nSQL\nGit")
    page.get_by_text("Documented academic eligibility (optional)",exact=True).click()
    page.get_by_label("Minimum CGPA or academic score",exact=True).fill("8.5")
    page.get_by_label("Actual CGPA or academic score",exact=True).fill("7.2")
    page.get_by_label(re.compile("I confirmed these are the documented")).check()
    page.get_by_label(re.compile("I confirm my actual academic")).check()
    review(page)
    expect(executive(page)).to_contain_text("A documented mandatory criterion is not satisfied")
    panel=presentation.select(page,"Role & Company Match")
    expect(panel).to_contain_text("At least one alternative detected")
    expect(panel).to_contain_text("At least one documented mandatory criterion is not satisfied")
    panel=presentation.select(page,"Improvements")
    expect(panel.get_by_role("region",name="Prioritized action plan")).to_contain_text("Verify the mandatory criteria")
    base.check(True,"confirmed academic failure wins over matching technical words; role+company details and prioritized confirm action retained")
    edit(page);category(page,"Custom opportunity")
    page.get_by_label("Custom opportunity name (optional)").fill("LOCAL_ONLY_CUSTOM_NAME")
    page.get_by_label("Custom opportunity description (optional)").fill("LOCAL_ONLY_CUSTOM_DESCRIPTION")
    review(page)
    expect(executive(page)).to_contain_text("LOCAL_ONLY_CUSTOM_NAME")
    executive(page).get_by_text("Custom opportunity description (not verified)",exact=True).click()
    expect(executive(page)).to_contain_text("LOCAL_ONLY_CUSTOM_DESCRIPTION")
    edit(page);category(page,"Competition / technical program","Hackathon")
    expect(page.get_by_label("Custom opportunity name (optional)")).to_have_count(0)
    review(page);expect(executive(page)).to_contain_text("Competition / technical program review")
    expect(executive(page)).not_to_contain_text("LOCAL_ONLY_CUSTOM_NAME")
    expect(executive(page)).to_contain_text("Participation is different from placing or winning")
    base.check(True,"custom opportunity local context rendered as user-supplied, cleared on category change; competition guidance is distinct")
def archive_and_temp(page,origin):
    analyzer.visit(page,origin,"dense")
    page.get_by_role("button",name="Choose from portfolio",exact=True).click()
    selector=page.get_by_label("Saved portfolio Resume",exact=True)
    expect(selector).to_be_enabled();selector.select_option(inputs.ARCHIVE)
    category(page,"Other employment / freelance","Contract / freelance")
    page.get_by_role("button",name="Analyze selected Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Portfolio Resume Review",exact=True)).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(8)
    expect(executive(page)).to_contain_text("Employment / freelance review")
    expect(executive(page)).to_contain_text("Contract / freelance")
    preview_original(page,inputs.PORT+"/"+inputs.ARCHIVE+"/file")
    base.check(True,"archived owner-specific review and original PDF, selected employment subtype preserved")
    analyzer.visit(page,origin,"dense",flow.TEMP)
    expect(page.locator("#temporary-file-feedback")).to_contain_text("Select one PDF")
    page.wait_for_timeout(250)
    start=len(base.NETWORK)
    page.locator("input[type=file]").set_input_files({"name":"fictional.pdf","mimeType":"application/pdf","buffer":PDF})
    expect(page.locator("#temporary-file-feedback")).to_contain_text("PDF selected.")
    preview.permission(page).check()
    category(page,"Industry internship","Software / IT")
    category(page,"Student organization / leadership")
    expect(page.get_by_label("Opportunity subtype (optional)",exact=True)).to_have_value("")
    expect(page.get_by_text("Selected: fictional.pdf",exact=True)).to_be_visible()
    category(page,"Student organization / leadership","Student club")
    page.get_by_label("Academic stage",exact=True).select_option("1st Year")
    page.get_by_role("button",name="Review temporarily",exact=True).click()
    expect(page.get_by_role("heading",name="Temporary resume review result",exact=True)).to_be_visible()
    expect(executive(page)).to_contain_text("Student organization / leadership review")
    expect(executive(page)).to_contain_text("prior work experience")
    panel=presentation.select(page,"Interview Insights")
    expect(panel).not_to_contain_text("Fictional library prototype")
    expect(panel.get_by_role("button",name=re.compile("Open Interview Prep"))).to_have_count(0)
    preview_original(page)
    assert not any(p in (preview.CURRENT,inputs.PORT,"/api/portfolio/me","/api/resumes/upload") for _,p,_,_ in base.NETWORK[start:])
    page.reload(wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Temporary review unavailable",exact=True)).to_be_visible()
    expect(page.get_by_role("button",name="View Original Resume",exact=True)).to_have_count(0)
    base.check(True,"temporary candidate stage and club context, no own evidence or original API request; volatile original and result clear on reload")
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(30000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        choose_setup(page,origin);eligibility(page)
        if not base.HOSTED:archive_and_temp(page,origin)
        analyzer.visit(page,origin,"partial",flow.RESULT)
        scoring.unavailable(page)
        expect(executive(page)).to_contain_text("Document evidence is limited")
        analyzer.visit(page,origin,"scan",flow.RESULT)
        expect(page.get_by_role("heading",name="We could not read the PDF text",exact=True)).to_be_visible()
        expect(page.get_by_text("Resume checklist score",exact=True)).to_have_count(0)
        base.check(True,"partial and scanned document never add unsupported score")
        analyzer.visit(page,origin,"dense",flow.RESULT)
        page.set_viewport_size({"width":390,"height":844})
        light=presentation.tab_contrast(page)
        page.get_by_role("button",name="Dark mode",exact=True).click()
        dark=presentation.tab_contrast(page)
        for title in TABS:
            presentation.select(page,title)
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2"),title
        flow.private_state(page,origin)
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,f"all eight light/dark mobile tabs fit; measured tab contrast {light:.2f}/{dark:.2f}; private context absent from network/storage")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Review Intelligence {'hosted' if base.HOSTED else 'local'}: {len(base.PASSES)} groups, {len(base.NETWORK)} mock requests",flush=True)
