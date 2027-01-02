"""Direct portfolio review and revision-bound in-session regression.
Actual local/hosted React entry; every API response and PDF is fictional.
Run from frontend: python tests/resumeDirectReviewBrowserSmoke.py [--hosted].
"""
import json, re, urllib.parse, sys
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumeAnalyzerBrowserSmoke as analyzer
import resumeReviewIntelligenceBrowserSmoke as intel
import resumePreviewBrowserSmoke as preview
import resumeReviewFlowBrowserSmoke as flow
import resumeResultPresentationBrowserSmoke as presentation
presentation.TABS=intel.TABS
PORT="/api/resume-portfolio"
A="a1234567-1234-4321-8123-123456789abc";B="b1234567-1234-4321-8123-123456789abc"
MAIN={"uploadedAt":"2026-12-23T12:00:00","fileName":"current.pdf"}
ROWS={A:{"recordId":A,"label":"Research version","fileName":"research.pdf","uploadedAt":"2026-12-25T12:00:00","textAvailable":True},B:{"recordId":B,"label":"Placement version","fileName":"placement.pdf","uploadedAt":"2026-12-26T12:00:00","textAvailable":True}}
REVIEWS=[];FILES=[];METADATA=[]
def fulfill(route,data,code=200):route.fulfill(status=code,content_type="application/json",body=json.dumps(data),headers={"Cache-Control":"no-store"})
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);p=u.path
    if p==preview.CURRENT:
        q=urllib.parse.parse_qs(u.query,keep_blank_values=True);role=q.get("targetRole",[None])[0]
        REVIEWS.append(("primary",role));base.NETWORK.append((req.method,p,u.query,req.post_data or ""))
        result=analyzer.fixture(role)
        if result.get("status")=="READY":result.update(MAIN)
        fulfill(route,result);return
    if p=="/api/resumes/"+urllib.parse.quote(base.STATE["account"]["email"],safe="") or urllib.parse.unquote(p)=="/api/resumes/"+base.STATE["account"]["email"]:
        if req.method=="GET":
            METADATA.append("primary");base.NETWORK.append((req.method,p,u.query,""))
            fulfill(route,{"email":base.STATE["account"]["email"],"resumeUrl":"/api/resumes/file","resumeFileName":MAIN["fileName"],"uploadedAt":MAIN["uploadedAt"]});return
    if p=="/api/resumes/file":
        assert not base.HOSTED
        FILES.append("primary");base.NETWORK.append((req.method,p,u.query,""))
        route.fulfill(status=200,content_type="application/pdf",body=intel.valid_pdf());return
    if p==PORT:
        assert not base.HOSTED and req.method=="GET"
        METADATA.append("archive-list");base.NETWORK.append((req.method,p,u.query,""))
        fulfill(route,list(ROWS.values()));return
    if p.startswith(PORT+"/"):
        assert not base.HOSTED
        key=p.split("/")[3]
        base.NETWORK.append((req.method,p,u.query,req.post_data or ""))
        if key not in ROWS:fulfill(route,{},404);return
        if req.method=="DELETE":
            del ROWS[key];route.fulfill(status=204);return
        if p.endswith("/file"):
            FILES.append(key);route.fulfill(status=200,content_type="application/pdf",body=intel.valid_pdf());return
        if p.endswith("/review"):
            q=urllib.parse.parse_qs(u.query,keep_blank_values=True);role=q.get("targetRole",[None])[0];REVIEWS.append((key,role))
            result=analyzer.fixture(role);result.update(uploadedAt=ROWS[key]["uploadedAt"],fileName=ROWS[key]["fileName"])
            if key==B:
                for t in result["catalogEvidence"]["terms"]:
                    if t["label"]=="Python":t["status"]="OBSERVED"
                result["profileMentions"]=["Java","SQL","Git","Python"];result["profileNotFound"]=[]
            fulfill(route,result);return
    return intel.respond(route,origin)
def overview(page,origin=None):
    if origin:analyzer.visit(page,origin,"dense","/resume-center")
    else:page.get_by_role("button",name="Back to Resume Center",exact=True).click()
    expect(page.get_by_role("heading",name="Resume Portfolio",exact=True)).to_be_visible()
    expect(page.get_by_role("navigation",name="Resume review mode")).to_have_count(0)
    expect(page.locator(".resume-overview-hero")).to_be_visible()
    expect(page.locator(".career-feature-header").get_by_role("heading",name="Resume Centre",exact=True)).to_be_visible()
def record(page,label):return page.get_by_label("Saved resume "+label,exact=True)
def mainrow(page):return page.locator("section[aria-label='Resume Portfolio'] > div.resume-overview-saved")
def analyze_archive(page,label,role,app,subtype,requirements=False):
    record(page,label).get_by_role("button",name="Re-analyze "+label,exact=True).click()
    expect(page.get_by_role("heading",name="Resume Analysis",exact=True)).to_be_visible()
    selector=page.get_by_label("Saved portfolio Resume",exact=True);expect(selector).to_be_enabled()
    expect(selector).to_have_value(A if label=="Research version" else B)
    page.get_by_role("button",name=re.compile("^Specific opportunity")).click()
    page.get_by_label("Target role",exact=True).select_option(role)
    intel.category(page,app,subtype)
    if requirements:
        if page.locator("#resume-ats").get_attribute("open") is None:page.locator("#resume-ats > summary").click()
        page.get_by_text("Mark required vs preferred criteria (optional)",exact=True).click()
        page.get_by_label("Required skills or criteria (optional)").fill("Java OR Python\nLinux\nSQL")
        page.get_by_text("Documented academic eligibility (optional)",exact=True).click()
        page.get_by_label("Minimum CGPA or academic score",exact=True).fill("8.5")
        page.get_by_label("Actual CGPA or academic score",exact=True).fill("7.2")
        page.get_by_label(re.compile("I confirmed these are the documented")).check()
        page.get_by_label(re.compile("I confirm my actual academic")).check()
        page.get_by_text("Use a saved project (optional)",exact=True).click()
        page.get_by_label("Use one of my saved projects for this review").check()
        page.locator('label:has-text("Saved project") select').select_option("sample-project-1")
    page.get_by_role("button",name="Analyze selected Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Portfolio Resume Review",exact=True)).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(8)
def reopen(page,label,key,expected,score,with_context=False):
    card=record(page,label);expect(card.get_by_role("button",name="Open Review for "+label,exact=True)).to_be_enabled()
    prior=len(REVIEWS);meta=len(METADATA)
    card.get_by_role("button",name="Open Review for "+label,exact=True).click()
    expect(page.get_by_role("heading",name="Portfolio Resume Review",exact=True)).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(8)
    expect(intel.executive(page)).to_contain_text(expected)
    expect(page.get_by_text(re.compile("Last evaluated review in this signed-in session"))).to_be_visible()
    assert len(REVIEWS)==prior,"cached review was rerun"
    assert METADATA[meta:]==["archive-list"],METADATA[meta:]
    assert page.locator(".resume-result-score-ring").get_attribute("aria-label")==score
    if with_context:
        expect(intel.executive(page)).to_contain_text("A documented mandatory criterion is not satisfied")
        panel=presentation.select(page,"Role & Company Match");expect(panel).to_contain_text("At least one alternative detected")
        panel=presentation.select(page,"Skills & Projects");expect(panel.locator("article").filter(has_text="Linux")).to_contain_text("Confirmed practice gap")
        panel=presentation.select(page,"Interview Insights");expect(panel).to_contain_text("Fictional library prototype")
    page.get_by_role("button",name="View Original Resume",exact=True).click()
    expect(page.get_by_role("dialog",name="Original PDF").locator("iframe")).to_have_attribute("src",re.compile("^blob:"))
    assert FILES[-1]==key
    page.get_by_role("button",name="Close preview",exact=True).click()
def archived(page,origin):
    overview(page,origin)
    expect(record(page,"Research version").get_by_role("button",name="Review now for Research version")).to_be_visible()
    analyze_archive(page,"Research version","Backend Engineer","Research internship / fellowship","Laboratory / R&D internship",True)
    expect(intel.executive(page)).to_contain_text("Research opportunity review")
    score_a=page.locator(".resume-result-score-ring").get_attribute("aria-label")
    gap=presentation.select(page,"Skills & Projects");gap.locator("article").filter(has_text="Linux").get_by_role("checkbox").check()
    overview(page)
    analyze_archive(page,"Placement version","AI/ML Engineer","Campus placement / graduate job","Campus placement")
    expect(intel.executive(page)).to_contain_text("Placement / graduate job review")
    score_b=page.locator(".resume-result-score-ring").get_attribute("aria-label")
    assert score_a!=score_b,(score_a,score_b)
    overview(page)
    reopen(page,"Research version",A,"Research opportunity review",score_a,True);overview(page)
    reopen(page,"Placement version",B,"Placement / graduate job review",score_b);overview(page)
    previous_skills=analyzer.PROFILE_SKILLS
    analyzer.PROFILE_SKILLS=["C"]
    page.get_by_role("button",name=re.compile("^Review another Resume")).click()
    expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible()
    expect(page.locator("#temporary-file-feedback")).to_contain_text("Select one PDF")
    preview.choose_pdf(page)
    preview.permission(page).check()
    page.get_by_role("button",name="Review temporarily",exact=True).click()
    expect(page.get_by_role("heading",name="Temporary resume review result",exact=True)).to_be_visible()
    overview(page)
    reopen(page,"Research version",A,"Research opportunity review",score_a,True);overview(page)
    analyzer.PROFILE_SKILLS=previous_skills
    base.check(True,"temporary review never entered the portfolio, and cached result retains evaluated context after recorded profile changed")
    base.check(True,"two different owner PDFs reopen exact prior role/type/subtype, scores/eligibility/project and confirmed gap without reanalysis; original route exact")
    # Cached review is served only if record metadata still matches, including a change since the overview list.
    expect(record(page,"Research version").get_by_role("button",name="Open Review for Research version")).to_be_visible()
    old=len(REVIEWS);ROWS[A]["uploadedAt"]="2026-12-27T01:00:00"
    record(page,"Research version").get_by_role("button",name="Open Review for Research version").click()
    expect(page.get_by_role("alert").filter(has_text="document could not be confirmed or has changed")).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(0);assert len(REVIEWS)==old
    overview(page)
    expect(record(page,"Research version").get_by_role("button",name="Review now for Research version")).to_be_visible()
    # A current saved PDF without session snapshot opens directly and explicitly fresh general.
    record(page,"Research version").get_by_role("button",name="Review now for Research version").click()
    expect(page.get_by_role("tab")).to_have_count(8)
    assert REVIEWS[-1]==(A,"")
    expect(intel.executive(page)).to_contain_text("General resume review")
    overview(page)
    record(page,"Placement version").get_by_role("button",name="Delete Placement version").click()
    page.locator("dialog .career-confirmation-approve").click()
    expect(record(page,"Placement version")).to_have_count(0)
    base.check(True,"changed revision evicts stale snapshot, fresh general direct review explicit; deleted archive removed")
def primary(page,origin):
    overview(page,origin)
    expect(mainrow(page).get_by_role("button",name="Review now",exact=True)).to_be_visible()
    mainrow(page).get_by_role("button",name="Review now",exact=True).click()
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(8)
    expect(intel.executive(page)).to_contain_text("General resume review")
    assert REVIEWS[-1]==("primary","")
    page.get_by_role("button",name="Re-analyze",exact=True).click()
    expect(page.get_by_role("button",name="Current saved Resume",exact=True)).to_have_attribute("aria-pressed","true")
    page.get_by_role("button",name=re.compile("^Review for a role")).click()
    page.get_by_label("Target role",exact=True).select_option("AI/ML Engineer")
    intel.category(page,"Higher studies","Doctoral program")
    page.get_by_role("button",name="Review existing Resume",exact=True).click()
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible()
    expect(intel.executive(page)).to_contain_text("Academic / higher studies review")
    overview(page)
    expect(mainrow(page).get_by_role("button",name="Open Review",exact=True)).to_be_enabled()
    prior=len(REVIEWS);meta=len(METADATA)
    mainrow(page).get_by_role("button",name="Open Review",exact=True).click()
    expect(page.get_by_role("tab")).to_have_count(8)
    expect(intel.executive(page)).to_contain_text("Academic / higher studies review")
    assert len(REVIEWS)==prior and [x for x in METADATA[meta:] if x=="primary"]==["primary"],(REVIEWS[prior:],METADATA[meta:])
    if not base.HOSTED:
        page.get_by_role("button",name="View Original Resume",exact=True).click()
        expect(page.get_by_role("dialog",name="Original PDF").locator("iframe")).to_have_attribute("src",re.compile("^blob:"))
        assert FILES[-1]=="primary"
        page.get_by_role("button",name="Close preview",exact=True).click()
    else:expect(page.get_by_role("button",name="View Original Resume",exact=True)).to_have_count(0)
    overview(page)
    base.check(True,"primary direct fresh review, separate targeted setup, last exact scope reopened using only owner metadata (hosted file gate retained)")
    page.go_back(wait_until="domcontentloaded")
    expect(page.get_by_text(re.compile("This record was not selected in the current session"))).to_be_visible()
    expect(page.get_by_role("tab")).to_have_count(0)
    overview(page)
    page.reload(wait_until="domcontentloaded")
    expect(mainrow(page).get_by_role("button",name="Review now",exact=True)).to_be_visible()
    assert "portfolio-record" not in page.url
    base.check(True,"browser Back into an unbound record is safe; reload loses volatile report rather than claiming historical analysis saved")
    base.STATE["account"]=base.ACCOUNT_B
    MAIN.update(uploadedAt="2026-12-26T04:00:00",fileName="other-user.pdf")
    ROWS.clear()
    page.reload(wait_until="domcontentloaded")
    expect(mainrow(page).get_by_role("button",name="Review now",exact=True)).to_be_visible()
    expect(mainrow(page)).to_contain_text("other-user.pdf")
    expect(mainrow(page)).not_to_contain_text("Higher studies")
    base.check(True,"different signed-in fictional account never inherits cached result or original record")
def landing_options(page,origin):
    overview(page,origin)
    options=page.get_by_role("region",name="Other review options")
    expect(options.get_by_role("button")).to_have_count(2 if base.HOSTED else 3)
    expect(options.get_by_role("button",name=re.compile("^Resume Refinement"))).to_be_visible()
    cols=page.locator(".resume-overview-secondary-actions").evaluate("(node)=>getComputedStyle(node).gridTemplateColumns.split(' ').length")
    assert cols==(2 if base.HOSTED else 3),cols
    page.set_viewport_size({"width":390,"height":844})
    assert page.locator(".resume-overview-secondary-actions").evaluate("(node)=>getComputedStyle(node).gridTemplateColumns.split(' ').length")==1
    expect(page.get_by_role("navigation",name="Resume review mode")).to_have_count(0)
    page.get_by_role("button",name="Dark mode",exact=True).click()
    expect(page.locator(".resume-overview-hero")).to_be_visible()
    assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
    assert page.locator(".career-feature-header").evaluate("(h)=>Boolean(h.compareDocumentPosition(document.querySelector('.resume-overview-hero')) & Node.DOCUMENT_POSITION_FOLLOWING)")
    options.get_by_role("button",name=re.compile("^Resume Refinement")).click()
    expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
    assert urllib.parse.urlsplit(page.url).path=="/resume-refinement"
    base.check(True,"shared header before landing hero, three local/two closed hosted cards on desktop and one mobile column; genuine Resume Refinement route")
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(30000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        if "--landing-only" in sys.argv:
            landing_options(page,origin);assert not base.ERRORS and not base.UNEXPECTED;(browser.close());return
        if not base.HOSTED:archived(page,origin)
        primary(page,origin)
        flow.private_state(page,origin)
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        expect(page.get_by_role("navigation",name="Resume review mode")).to_have_count(0)
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.get_by_role("navigation",name="Resume review mode")).to_have_count(0)
        expect(page.locator(".resume-overview-hero")).to_be_visible()
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        expect(page.locator(".career-feature-header").get_by_role("heading",name="Resume Centre",exact=True)).to_be_visible()
        assert page.locator("main .career-feature-header h1").count()==1
        base.check(True,"shared header and landing hero with redundant Overview strip absent in both themes; mobile fits, no leaked private context")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Direct saved review {'hosted' if base.HOSTED else 'local'}: {len(base.PASSES)} groups, {len(base.NETWORK)} mocked requests",flush=True)
