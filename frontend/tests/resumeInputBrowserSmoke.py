"""Document-first input acceptance. Fictional local interception only.
Run from frontend: python tests/resumeInputBrowserSmoke.py [--hosted].
"""
import json, urllib.parse, re, sys
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumeAnalyzerBrowserSmoke as analyzer
import resumePreviewBrowserSmoke as preview
import resumeReviewFlowBrowserSmoke as flow
import resumePortfolioFlowBrowserSmoke as portfolio
import resumeResultPresentationBrowserSmoke as presentation
UPLOAD_TEST={"mode":None,"count":0}
presentation.TABS=("Overview","Strengths","Recruiter & ATS","Role & Company Match","Resume Breakdown","Skills & Projects","Interview Insights","Improvements")
ARCHIVE="802427d5-8357-44c4-a625-3fd3332da6be"
PORT="/api/resume-portfolio"
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path=="/api/resumes/upload" and req.method=="POST" and UPLOAD_TEST["mode"]=="primary":
        assert not base.HOSTED
        UPLOAD_TEST["count"]+=1
        assert 'name="initialOnly"' in (req.post_data or "") and "true" in (req.post_data or "")
        assert req.headers.get("x-csrf-token")=="synthetic-csrf"
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        analyzer.CASE["name"]="dense";base.STATE["mode"]="ready"
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"resumeFileName":"resume.pdf","resumeUrl":"/api/resumes/file"}));return
    if u.path==PORT and req.method=="POST" and UPLOAD_TEST["mode"]=="conflict":
        assert not base.HOSTED
        UPLOAD_TEST["count"]+=1
        assert req.headers.get("x-csrf-token")=="synthetic-csrf"
        assert 'name="operationId"' in (req.post_data or "")
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        route.fulfill(status=409,content_type="application/json",body="{}");return
    if u.path==PORT and req.method=="GET":
        assert not base.HOSTED
        base.NETWORK.append((req.method,u.path,u.query,""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps([portfolio.fixture_metadata(ARCHIVE,"Fictional archive","archive.pdf",b"")]))
        return
    if u.path==PORT+"/"+ARCHIVE+"/review":
        assert not base.HOSTED and req.method=="GET"
        q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        base.NETWORK.append((req.method,u.path,u.query,""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps(analyzer.fixture(q.get("targetRole",[""])[0])))
        return
    return analyzer.respond(route,origin)
def choose(page,label):
    page.get_by_role("button",name=re.compile("^"+re.escape(label))).click()
def summary(page):return page.get_by_role("region",name="Analysis summary")
def assert_order(page):
    assert page.locator(".resume-input-number").all_text_contents()==["1","2","3","4","6","7"]
def general(page,origin):
    analyzer.visit(page,origin,"dense")
    expect(page.get_by_role("heading",name="Choose the document",exact=True)).to_be_visible()
    expect(page.get_by_role("button",name="Current saved Resume",exact=True)).to_have_attribute("aria-pressed","true")
    expect(page.get_by_label("Target role",exact=True)).to_have_count(0)
    expect(page.get_by_text("Documented academic eligibility (optional)",exact=True)).to_have_count(0)
    assert_order(page)
    expect(summary(page)).to_contain_text("General feedback")
    expect(summary(page)).to_contain_text("No selected role")
    page.get_by_role("button",name="Review existing Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible()
    expect(page.get_by_role("region",name="Analysis summary")).to_have_count(0)
    expect(page.get_by_role("tab")).to_have_count(8)
    base.check(True,"quick own current PDF, general default, context before final review; no duplicate input on result")
def target(page,origin):
    page.get_by_role("button",name="Edit review context",exact=True).click()
    choose(page,"Specific opportunity")
    page.get_by_label("Target role",exact=True).select_option("Backend Engineer")
    page.get_by_label("Application type",exact=True).select_option("Industry internship")
    page.get_by_label("Company (optional)").fill("LOCAL_ONLY_INPUT_COMPANY")

    if page.locator("#resume-ats").get_attribute("open") is None:page.locator("#resume-ats > summary").click()
    page.get_by_label("Job description (optional)").fill("Build REST APIs. LOCAL_ONLY_INPUT_LISTING")
    page.get_by_text("Mark required vs preferred criteria (optional)",exact=True).click()
    page.get_by_label("Required skills or criteria (optional)").fill("Java OR Python")
    page.get_by_text("Documented academic eligibility (optional)",exact=True).click()
    page.get_by_label("Minimum CGPA or academic score",exact=True).fill("8.5")
    page.get_by_label("Actual CGPA or academic score",exact=True).fill("7.2")
    page.get_by_label(re.compile("I confirmed these are the documented")).check()
    page.get_by_label(re.compile("I confirm my actual academic")).check()
    expect(summary(page)).to_contain_text("Backend Engineer")
    expect(summary(page)).to_contain_text("User-entered listing comparison")
    page.get_by_role("button",name="Review existing Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible()
    panel=presentation.select(page,"Role & Company Match")
    expect(panel).to_contain_text("At least one documented mandatory criterion is not satisfied")
    expect(panel).to_contain_text("At least one alternative detected")
    base.check(True,"targeted context, explicit alternative and confirmed same-scale eligibility genuinely affect result")
    page.get_by_role("button",name="Edit review context",exact=True).click()
    choose(page,"General feedback")
    expect(page.get_by_label("Company (optional)")).to_have_count(0)
    expect(summary(page)).to_contain_text("Not provided")
    choose(page,"Specific opportunity")
    expect(page.get_by_label("Company (optional)")).to_have_value("")

    if page.locator("#resume-ats").get_attribute("open") is None:page.locator("#resume-ats > summary").click()
    expect(page.get_by_label("Job description (optional)")).to_have_value("")
    page.get_by_text("Documented academic eligibility (optional)",exact=True).click()
    expect(page.get_by_label("Minimum CGPA or academic score",exact=True)).to_have_value("")
    choose(page,"General feedback")
    base.check(True,"switching away from opportunity discards hidden listing, company, role and eligibility inputs")
def archive(page,origin):
    choose(page,"Choose from portfolio")
    selector=page.get_by_label("Saved portfolio Resume",exact=True)
    expect(selector).to_be_enabled();selector.select_option(ARCHIVE)
    choose(page,"Review for a role")
    page.get_by_label("Target role",exact=True).select_option("AI/ML Engineer")
    expect(summary(page)).to_contain_text("archive.pdf")
    page.get_by_role("button",name="Analyze selected Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Portfolio Resume Review",exact=True)).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(8)
    assert any(p==PORT+"/"+ARCHIVE+"/review" and "AI%2FML" in q for _,p,q,_ in base.NETWORK)
    page.get_by_role("button",name="Edit review context",exact=True).click()
    expect(page.get_by_label("Saved portfolio Resume",exact=True)).to_have_value(ARCHIVE)
    base.check(True,"additional owned portfolio PDF selected and reviewed with actual role, no upload; edit remembers exact record")
def local_file_and_temporary(page,origin):
    choose(page,"Upload a new PDF")
    preview.choose_pdf(page)
    expect(page.get_by_text("Selected: synthetic.pdf",exact=True)).to_be_visible()
    expect(page.get_by_role("button",name="Upload & Review Resume",exact=True)).to_be_disabled()
    assert not preview.PREVIEWS and not any(m=="POST" and p in ("/api/resumes/upload",PORT) for m,p,q,r in base.NETWORK)
    page.get_by_role("button",name="Check name against my profile",exact=True).click()
    expect(page.get_by_role("button",name="Check name against my profile",exact=True)).to_be_enabled()
    assert preview.PREVIEWS[-1]=={"targetRole":"","academicStage":"Unknown","checkProfileName":"true"}
    assert not any(m=="POST" and p in ("/api/resumes/upload",PORT) for m,p,q,r in base.NETWORK)
    preview.check_own(page).check()
    expect(page.get_by_role("button",name="Upload & Review Resume",exact=True)).to_be_enabled()
    choose(page,"Current saved Resume")
    choose(page,"Upload a new PDF")
    expect(page.get_by_text("Selected: synthetic.pdf",exact=True)).to_have_count(0)
    expect(page.get_by_role("button",name="Upload & Review Resume",exact=True)).to_be_disabled()
    base.check(True,"local file selection does not upload; explicit name cue stays temporary, ownership required and source change discards file/consent")
    start=len(base.NETWORK)
    page.get_by_role("button",name="Someone else's Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible()
    expect(page.get_by_role("button",name="Someone else's Resume",exact=True)).to_have_attribute("aria-pressed","true")
    preview.choose_pdf(page)
    preview.permission(page).check()
    choose(page,"Review for a role")
    page.get_by_label("Target role",exact=True).select_option("AI/ML Engineer")
    page.get_by_role("button",name="Sample / reference Resume",exact=True).click()
    expect(page.get_by_text("Selected: synthetic.pdf",exact=True)).to_have_count(0)
    expect(page.get_by_label("Target role",exact=True)).to_have_count(0)
    expect(summary(page)).to_contain_text("Sample/reference")
    expect(page.get_by_role("button",name="Review temporarily",exact=True)).to_be_disabled()
    preview.choose_pdf(page)
    expect(page.get_by_role("button",name="Review temporarily",exact=True)).to_be_disabled()
    preview.permission(page).check()
    page.get_by_role("button",name="Review temporarily",exact=True).click()
    expect(page.get_by_role("heading",name="Temporary resume review result",exact=True)).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(8)
    assert preview.PREVIEWS[-1]=={"targetRole":"","academicStage":"Unknown","checkProfileName":"false"}
    assert not any(p in (preview.CURRENT,PORT,"/api/portfolio/me") or p.startswith("/api/student-profile/") and m!="GET" for m,p,q,r in base.NETWORK[start:])
    assert not any(m=="POST" and p in ("/api/resumes/upload",PORT) for m,p,q,r in base.NETWORK[start:])
    base.check(True,"other-to-sample identity switch clears local file, consent and context; sample neutral preview only no own records or saves")
    page.reload(wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Temporary review unavailable",exact=True)).to_be_visible()
    base.check(True,"temporary feedback cannot survive reload")
def independent(page,origin):
    analyzer.visit(page,origin,"dense",flow.FORM)
    expect(page.get_by_role("button",name="Review existing Resume",exact=True)).to_be_enabled()
    expect(page.get_by_text(re.compile(r"\d+ recorded projects"))).to_be_visible()
    start=len(base.NETWORK)
    page.get_by_role("button",name="Review a new PDF without my profile",exact=True).click()
    expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible()
    expect(summary(page)).to_contain_text("Independent review")
    expect(page.get_by_role("heading",name="Candidate context",exact=True)).to_have_count(0)
    preview.choose_pdf(page);preview.permission(page).check()
    page.get_by_label("Academic stage",exact=True).select_option("1st Year")
    page.get_by_label("Career stage (optional)",exact=True).select_option("Current student")
    page.get_by_label("Branch / field (optional)").fill("Civil Engineering")
    page.get_by_role("button",name="Review temporarily",exact=True).click()
    expect(page.get_by_role("heading",name="Temporary resume review result",exact=True)).to_be_visible()
    assert preview.PREVIEWS[-1]=={"targetRole":"","academicStage":"1st Year","checkProfileName":"false"}
    assert not any(p in (preview.CURRENT,PORT,"/api/portfolio/me","/api/resumes/upload") for m,p,q,r in base.NETWORK[start:])
    base.check(True,"explicit context-free independent own review uses manually selected stage and no saved review/project/portfolio reads or writes")
def upload_gate(page,origin):
    UPLOAD_TEST["mode"]="primary"
    analyzer.visit(page,origin,"missing",flow.FORM)
    preview.choose_pdf(page);preview.check_own(page).check()
    choose(page,"Review for a role")
    page.get_by_label("Target role",exact=True).select_option("Backend Engineer")
    page.get_by_label("Application type",exact=True).select_option("Scholarship / fellowship / grant")
    page.get_by_label("Opportunity subtype (optional)",exact=True).select_option("Merit scholarship")
    page.get_by_role("button",name="Upload & Review Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(8)
    expect(page.get_by_role("region",name="Opportunity-aware executive summary")).to_contain_text("Scholarship / funding review")
    expect(page.get_by_role("region",name="Opportunity-aware executive summary")).to_contain_text("Merit scholarship")
    assert UPLOAD_TEST["count"]==1
    page.get_by_role("button",name="Back to Resume Center",exact=True).click()
    UPLOAD_TEST["mode"]="conflict"
    analyzer.visit(page,origin,"dense",flow.FORM)
    choose(page,"Upload a new PDF");preview.choose_pdf(page);preview.check_own(page).check()
    page.get_by_role("button",name="Upload & Review Resume",exact=True).click()
    expect(page.get_by_role("alert").filter(has_text="your portfolio may be full")).to_be_visible()
    expect(page.get_by_role("heading",name="Resume Analysis",exact=True)).to_be_visible()
    assert UPLOAD_TEST["count"]==2
    base.check(True,"explicit own first upload retains initialOnly guard; additional duplicate/cap conflict stays on setup with actionable feedback")

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,timeout=30000,headless=True)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(30000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        if "--tail-only" in sys.argv:
            independent(page,origin);upload_gate(page,origin);flow.private_state(page,origin);browser.close();return
        general(page,origin);target(page,origin)
        if not base.HOSTED:archive(page,origin);local_file_and_temporary(page,origin);independent(page,origin);upload_gate(page,origin)
        else:
            assert page.locator("input[type=file]").count()==0
            assert not any(p==PORT for _,p,_,_ in base.NETWORK)
            base.check(True,"hosted pilot never shows private file selection or calls portfolio file APIs")
        analyzer.visit(page,origin,"dense",flow.FORM)
        page.set_viewport_size({"width":390,"height":844})
        for dark in (False,True):
            if dark:page.get_by_role("button",name="Dark mode",exact=True).click()
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
            expect(summary(page)).to_be_visible()
            choose(page,"Specific opportunity")
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
            choose(page,"General feedback")
        flow.private_state(page,origin)
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,"mobile light and charcoal dark fit, no private marker stored or external request")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume input flow: {len(base.PASSES)} groups, {len(base.NETWORK)} mock requests",flush=True)
