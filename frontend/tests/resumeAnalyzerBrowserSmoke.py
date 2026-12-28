"""Synthetic browser acceptance for distinct evidence-based Resume analyzer panels.
Run from frontend: python tests/resumeAnalyzerBrowserSmoke.py [--hosted].
All PDF bytes and API results are fictional loopback mocks; no external service.
"""
import json, os, re, sys, urllib.parse
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumePreviewBrowserSmoke as preview
import resumeReviewFlowBrowserSmoke as flow
import resumeChecklistScoreBrowserSmoke as scoring
import resumeResultPresentationBrowserSmoke as presentation

TABS=("Overview","Section Review","ATS Analysis","Role Match","Company & Job Match","Skill Gaps","Recruiter View","Improvements")
presentation.TABS=TABS
CASE={"name":"dense"}
OBSERVED=["Java","SQL","Git","React","JavaScript","REST APIs","HTML","CSS","Docker","Testing","Statistics"]
ABSENT=["Python","Machine Learning","Data preprocessing","Linux","Accessibility","Networking","CI/CD","Android","Kotlin","Spring Boot","AWS"]
PROFILE_SKILLS=["Java","SQL","Git","Python"]
ROLE="Backend Engineer"

# Broad literal catalog independent of selected role/recorded skills. The
# positive-only fixture observations are not mastery or eligibility evidence.
def fixture(role=None,case=None,temporary=False,stage=None):
    case=case or CASE["name"]
    data=scoring.evidence_fixture(role,case if case in ("partial","scan","missing","legacy","error","malformed") else "dense")
    if case in ("missing","legacy","error","malformed"):return data
    coverage="PARTIAL" if case=="partial" else "UNKNOWN" if case=="unknown" else "UNAVAILABLE" if case=="scan" else "COMPLETE"
    data["catalogEvidence"]={"version":"literal-skills-v1","coverage":coverage,"terms":[{"label":label,"status":"OBSERVED" if coverage!="UNAVAILABLE" and label in OBSERVED else "NOT_DETECTED" if coverage=="COMPLETE" else "NOT_ASSESSED"} for label in OBSERVED+ABSENT]}
    role=data.get("targetRole") or ""
    if coverage!="UNAVAILABLE":
        if role=="AI/ML Engineer": data.update(roleMentions=["SQL","Git","Statistics"],roleNotFound=["Python","Machine Learning","Data preprocessing"])
        elif role=="":data.update(roleCoverage=None,roleMentions=[],roleNotFound=[])
        else:data.update(roleMentions=["SQL","Git","REST APIs","Testing"],roleNotFound=["Backend language/runtime (Java/Python/Go/C#/Node.js)","DSA"])
        data.update(profileMentions=[] if temporary else ["Java","SQL","Git"],profileNotFound=[] if temporary else ["Python"],profileCoverage=None if temporary else 75)
    if stage is not None:data["academicStage"]=stage
    if temporary:data["uploadedAt"]=None
    return data

def temp_fixture(fields):
    role=fields.get("targetRole","")
    return {"review":fixture(role,temporary=True,stage=fields.get("academicStage","Unknown")),"nameCue":"NOT_REQUESTED"}

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path.startswith("/api/student-profile/"):
        assert req.url.startswith(origin)
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        data=dict(base.PROFILE,skills=PROFILE_SKILLS,currentYear=base.STATE["year"])
        route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data));return
    if u.path==preview.CURRENT and CASE["name"]!="error":
        assert req.url.startswith(origin)
        q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        assert set(q)<={"targetRole"},q
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(fixture(q.get("targetRole",[None])[0])));return
    if u.path==preview.PREVIEW:
        preview.preview_response=temp_fixture
    return flow.respond(route,origin)

def visit(page,origin,case,path=flow.FORM):
    CASE["name"]=case
    base.STATE["mode"]=case if case in ("scan","missing","legacy","error","malformed") else "ready"
    flow.visit(page,origin,path)
    heading={flow.FORM:"Resume Analysis",flow.RESULT:"Resume Review",flow.TEMP:"Temporary resume review",flow.TEMP_RESULT:"Temporary resume review result"}.get(path)
    if heading:expect(page.get_by_role("heading",name=heading,exact=True)).to_be_visible(timeout=45000)

def choose_role(page,role):
    t=page.get_by_label("Target role",exact=True);expect(t).to_be_enabled(timeout=45000);t.select_option(role)

def review(page,origin):
    control=page.get_by_role("button",name="Review existing Resume",exact=True)
    expect(control).to_be_enabled(timeout=45000);control.click()
    expect(page).to_have_url(origin+flow.RESULT,timeout=45000)
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible(timeout=30000)

def privacy(page,origin):
    flow.private_state(page,origin)
    assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
    scoring.no_other_scores(page)

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.set_default_navigation_timeout(120000);page.set_default_timeout(60000);expect.set_options(timeout=30000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        if "--temp-only" not in sys.argv:
            visit(page,origin,"dense")
            choose_role(page,ROLE)
            review(page,origin)
            expect(page.get_by_role("tab")).to_have_count(8)
            overview=page.get_by_role("tab",name="Overview",exact=True)
            expect(overview).to_have_attribute("aria-selected","true")
            overview.focus();overview.press("ArrowRight")
            expect(page.get_by_role("tab",name="Section Review",exact=True)).to_have_attribute("aria-selected","true")
            page.get_by_role("tab",name="Section Review",exact=True).press("End")
            expect(page.get_by_role("tab",name="Improvements",exact=True)).to_have_attribute("aria-selected","true")
            page.get_by_role("tab",name="Improvements",exact=True).press("Home")
            expect(overview).to_have_attribute("aria-selected","true")
            for title in TABS:presentation.select(page,title)
            privacy(page,origin)
            base.check(True,"eight distinct analyzer tabs, keyboard navigation and one active region; no external data or hiring grade")
            presentation.full_sections(page)
            base.check(True,"single-open section review with technical metrics collapsed until explicit expansion")
            page.get_by_role("button",name="Edit review context",exact=True).click()
            expect(page).to_have_url(origin+flow.FORM)
            choose_role(page,ROLE)
            page.get_by_label("Company (optional)").fill("LOCAL_ONLY_FICTIONAL_COMPANY")
            if page.locator("#resume-ats").get_attribute("open") is None:page.locator("#resume-ats > summary").click()
            page.get_by_label("Job description (optional)").fill("Unclassified: AWS desirable. LOCAL_ONLY_LISTING")
            page.get_by_text("Mark required vs preferred criteria (optional)",exact=True).click()
            page.get_by_label("Required skills or criteria (optional)").fill("Java or Python\nSQL\nGit\nREST APIs\nLinux")
            page.get_by_label("Preferred skills or criteria (optional)").fill("React\nAccessibility")
            page.get_by_placeholder("Copy actual stated responsibilities, one per line").fill("Build REST APIs and test them. LOCAL_ONLY_RESPONSIBILITY")
            page.get_by_text("Documented academic eligibility (optional)",exact=True).click()
            for label,value in (("Allowed graduation years","2028, 2029"),("Actual graduation year","2028"),("Minimum CGPA or academic score","8.5"),("Actual CGPA or academic score","7.2"),("Allowed degrees","B.Tech, B.E."),("Actual degree","B.Tech"),("Allowed branches","CSE, ECE"),("Actual branch","CSE")):
                page.get_by_label(label,exact=True).fill(value)
            # Entered values alone must not create a confirmed eligibility conclusion.
            review(page,origin)
            panel=presentation.select(page,"Company & Job Match")
            eligibility=panel.get_by_role("region",name="Academic eligibility comparison")
            expect(eligibility).to_contain_text("Eligibility needs confirmation or more information")
            assert "Not satisfied" not in eligibility.inner_text()
            panel.get_by_role("button",name="Edit opportunity context",exact=True).click()
            expect(page).to_have_url(re.compile(re.escape(origin+"/resume-center")+r"\?(?:view=details|tab=ats)"))
            if page.get_by_label(re.compile("I confirmed these are the documented mandatory criteria")).is_hidden():page.get_by_text("Documented academic eligibility (optional)",exact=True).click()
            page.get_by_label(re.compile("I confirmed these are the documented mandatory criteria")).check()
            page.get_by_label(re.compile("I confirm my actual academic and experience values")).check()
            review(page,origin)
            panel=presentation.select(page,"Company & Job Match")
            eligibility=panel.get_by_role("region",name="Academic eligibility comparison")
            expect(eligibility).to_contain_text("At least one documented mandatory criterion is not satisfied")
            eligibility_rows=eligibility.locator("article")
            expect(eligibility_rows.filter(has_text="Academic score / CGPA")).to_contain_text("Not satisfied")
            for label in ("Graduation batch","Degree","Branch / field"):
                expect(eligibility_rows.filter(has_text=label)).to_contain_text("Satisfied")
            expect(eligibility).to_contain_text("A technical match cannot override a mandatory failure")
            base.check(True,"actual independently confirmed CGPA below minimum remains mandatory failure despite passing graduation/degree/branch and technical wording")
            rows=panel.locator("article[aria-label^='Requirement ']")
            group=rows.filter(has=page.get_by_text("Java or Python",exact=True))
            expect(group).to_contain_text("At least one alternative detected")
            expect(group).to_contain_text("Mandatory")
            py=group.locator("li").filter(has=page.get_by_text("Python",exact=True))
            expect(py).to_contain_text("Not detected in PDF")
            expect(py).to_contain_text("In saved profile (self-reported)")
            java=group.locator("li").filter(has=page.get_by_text("Java",exact=True))
            expect(java).to_contain_text("Detected in PDF")
            react=rows.filter(has=page.get_by_text("React",exact=True)).first
            expect(react).to_contain_text("Preferred")
            expect(rows.filter(has_text="LOCAL_ONLY_RESPONSIBILITY")).to_contain_text("Responsibility")
            expect(rows.filter(has_text="LOCAL_ONLY_LISTING")).to_contain_text("Unclassified")
            base.check(True,"literal Java OR Python grouped once, profile-only Python never promoted to PDF proof; preferred, responsibility and unclassified kept separate")
            gap=presentation.select(page,"Skill Gaps")
            entries=gap.locator("article")
            python_row=entries.filter(has=page.get_by_text("Python",exact=True))
            expect(python_row).to_contain_text("Document wording gap")
            linux_row=entries.filter(has=page.get_by_text("Linux",exact=True))
            expect(linux_row).to_contain_text("Practice unknown")
            linux_row.get_by_role("checkbox").check()
            expect(linux_row).to_contain_text("Confirmed practice gap")
            python_row.get_by_role("checkbox").check()
            expect(python_row).to_contain_text("Conflicting evidence; clarify")
            python_row.get_by_role("checkbox").uncheck()
            expect(python_row).to_contain_text("Document wording gap")
            base.check(True,"unknown isn't a skill gap; explicit confirmation produces a real practice gap, contradicting existing self-report remains conflict")
            recruiter=presentation.select(page,"Recruiter View")
            expect(recruiter).to_contain_text("Simulated recruiter first pass")
            expect(recruiter).to_contain_text("Practice interview questions")
            improvements=presentation.select(page,"Improvements")
            expect(improvements).to_contain_text("Check eligibility first.")
            privacy(page,origin)
            base.check(True,"recruiter view is explicitly simulated, improvements prioritizes confirmed eligibility failure; private input not sent or stored")
            # General review uses catalog evidence independently from chosen role.
            visit(page,origin,"dense");choose_role(page,"");review(page,origin)
            role=presentation.select(page,"Role Match")
            directions=role.get_by_role("region",name="Explore supported role directions")
            expect(directions).to_contain_text("Detected PDF starter terms:")
            direction_rows=directions.locator("article")
            assert direction_rows.count()>=2
            assert any("Java" in direction_rows.nth(i).inner_text() for i in range(direction_rows.count()))
            assert any("React" in direction_rows.nth(i).inner_text() for i in range(direction_rows.count()))
            base.check(True,"no target role uses real cross-role starter overlap instead of guessing a career or inventing readiness")
            # Partial catalog preserves positive observations but no negative eligibility inference.
            visit(page,origin,"partial");choose_role(page,ROLE);review(page,origin)
            panel=presentation.select(page,"Overview")
            scoring.unavailable(page)
            panel=presentation.select(page,"Company & Job Match")
            expect(panel.get_by_text("Five evidence sources",exact=True)).to_be_visible()
            expect(panel).to_contain_text("Partial usable text; unmatched terms unknown")
            base.check(True,"partial PDF catalog keeps positive cues but suppresses unsupported score and negatives")
            visit(page,origin,"scan",flow.RESULT)
            expect(page.get_by_role("heading",name="We could not read the PDF text",exact=True)).to_be_visible()
            assert not re.search(r"\b\d+\s*(?:%|/\s*100)",page.locator("main").inner_text())
            base.check(True,"scanned document cannot generate a score or literal absence claim")
            visit(page,origin,"dense",flow.RESULT)
            page.set_viewport_size({"width":390,"height":844})
            light=presentation.tab_contrast(page)
            page.get_by_role("button",name="Dark mode",exact=True).click()
            page.wait_for_timeout(350)
            dark=presentation.tab_contrast(page)
            for name in TABS:
                presentation.select(page,name)
                assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2"),name
            privacy(page,origin)
            base.check(True,f"all eight tabs mobile light/dark fit and contrast {light:.2f}/{dark:.2f}; no browser private data leakage")
        if not base.HOSTED:
            page.set_viewport_size({"width":1440,"height":900})
            start=len(base.NETWORK);visit(page,origin,"dense",flow.TEMP)
            choose_role(page,"AI/ML Engineer")
            page.get_by_label("Academic stage",exact=False).select_option("1st Year")
            preview.choose_pdf(page)
            expect(page.locator("#temporary-file-feedback")).to_contain_text("PDF selected.")
            approval=preview.permission(page);approval.check();expect(approval).to_be_checked()
            submit=page.get_by_role("button",name="Review temporarily",exact=True)
            expect(submit).to_be_enabled();submit.focus();submit.press("Enter")
            expect(page).to_have_url(origin+flow.TEMP_RESULT,timeout=45000)
            panel=presentation.select(page,"Company & Job Match")
            expect(panel).to_contain_text("Manual context only; this account's saved fields are not used.")
            panel=presentation.select(page,"Skill Gaps")
            expect(panel.get_by_text(re.compile("Saved profile label"))).to_have_count(0)
            panel=presentation.select(page,"Company & Job Match")
            expect(panel).to_contain_text("Not assessed. No documented mandatory")
            assert not flow.n_api(preview.CURRENT,start=start) and not flow.n_api("/api/portfolio/me",start=start)
            assert not base.uploads()
            assert preview.PREVIEWS[-1]=={"targetRole":"AI/ML Engineer","academicStage":"1st Year","checkProfileName":"false"},preview.PREVIEWS[-1]
            privacy(page,origin)
            page.reload(wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name="Temporary review unavailable",exact=True)).to_be_visible()
            base.check(True,"temporary manual context has no own profile/project/resume evidence, no save or reload leak")
        else:
            visit(page,origin,"dense",flow.TEMP)
            assert page.locator("input[type=file]").count()==0 and not preview.PREVIEWS
            base.check(True,"hosted closed pilot still prohibits temporary uploads")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume analyzer {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API requests",flush=True)
