"""Synthetic loopback browser acceptance of opportunity discovery + manual handoffs.
Run from frontend with CAREEROS_BROWSER_EXECUTABLE, optionally --hosted.
All API data fictional, no external/provider calls or real Resume bytes.
"""
import json,re,sys,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumeDirectReviewBrowserSmoke as direct
import resumeReviewFlowBrowserSmoke as flow

TITLE="AI/ML Engineer"
COMPANY="LOCAL_ONLY_FICTIONAL_LAB"
TEXT="Required qualifications:\nJava or Python\nSQL\nGit\nMinimum CGPA 8.5 / 10\nPreferred qualifications:\nDocker\nResponsibilities:\nTest models\nLOCAL_ONLY_OPPORTUNITY_TEXT"
RESULTS=[{"id":"fictional-one","title":"Backend Engineer","company":"Fictional One","location":"India","workMode":"Remote","employmentType":"FULLTIME","remote":True,"source":"JSearch fictional fixture","publisher":"Fictional source","applyLink":"https://example.test/job/one","providerDescription":"Required qualifications:\nJava OR Python\nSQL","postedAt":"2026-12-25T12:00:00Z"},{"id":"fictional-two","title":"Software Engineer","company":"Fictional Two","location":"India","workMode":"Onsite","employmentType":"FULLTIME","remote":False,"source":"JSearch fictional fixture","publisher":"Fictional source","applyLink":"https://example.test/job/two","providerDescription":"Required qualifications:\nGit","postedAt":"2026-12-24T12:00:00Z"}]
CALLS=[]

def fulfill(route,data,code=200):route.fulfill(status=code,content_type="application/json",body=json.dumps(data),headers={"Cache-Control":"no-store"})
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path
    if urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))!=origin:
        base.UNEXPECTED.append(req.url);route.abort();return
    if path.startswith("/api/"):CALLS.append((req.method,path,u.query,req.post_data or ""))
    if path=="/api/opportunities/context":
        assert req.method=="GET";fulfill(route,{"configured":True,"roles":["Backend Engineer","Software Engineer","AI/ML Engineer"],"cities":["India","Hyderabad"],"suggestedRole":"Backend Engineer","declaredSkillCount":4,"hasProfile":True,"recognizedRole":True,"dailyAttemptCap":5,"providerMonthlyCap":200});return
    if path in ("/api/jobs/search","/api/internships/search"):
        assert not base.HOSTED and req.method=="POST"
        payload=req.post_data_json;assert set(payload)<={"role","city","workMode","employmentType","experience","dreamCompany"},payload
        assert payload["role"]=="Backend Engineer" and payload["city"]=="India" and not payload.get("dreamCompany"),payload
        fulfill(route,{"jobs":RESULTS,"source":"Synthetic search fixture","cacheHit":False,"fetchedAt":"2026-12-26T12:00:00Z"});return
    if path=="/api/applications" and req.method=="POST":
        payload=req.post_data_json;assert re.fullmatch(r"manual:[a-f0-9]{64}",payload.get("listingId", "")),payload
        assert {k:v for k,v in payload.items() if k!="listingId"}=={"company":"Fictional Tracker Lab","role":"AI/ML Engineer","status":"SAVED","listingUrl":None},payload
        fulfill(route,{"id":"fictional-saved"});return
    if path.startswith("/api/student-profile/"):
        base.NETWORK.append((req.method,path,u.query,req.post_data or ""));fulfill(route,dict(base.PROFILE,email=base.STATE["account"]["email"],targetRole="Backend Engineer",dreamRole="Backend Engineer",skills=["Java","SQL","Git","Python"],graduationYear=2028,degree="B.Tech",branch="CSE"));return
    return direct.respond(route,origin)

def count(path,method=None,start=0):return sum(p==path and (method is None or m==method) for m,p,_,_ in CALLS[start:])
def privacy(page,origin):
    assert not base.UNEXPECTED and not base.ERRORS,(base.UNEXPECTED,base.ERRORS)
    assert all("LOCAL_ONLY_" not in q+b for _,_,q,b in CALLS),CALLS
    flow.private_state(page,origin)
    assert not any(m in ("POST","PUT","DELETE","PATCH") and p not in ("/api/jobs/search","/api/internships/search") for m,p,_,_ in CALLS),CALLS

def visit(page,origin,path="/jobs"):
    page.goto(origin+path,wait_until="domcontentloaded")
    title="Internship Opportunities" if path=="/internships" else "Job Opportunities"
    expect(page.get_by_role("heading",name=title,exact=True)).to_be_visible(timeout=45000)
    expect(page.get_by_text("Recorded skills",exact=False).first).to_be_visible(timeout=30000)

def enter_manual(page,origin):
    print("STEP open manual internship",flush=True)
    visit(page,origin,"/internships")
    page.get_by_role("navigation",name="Opportunity discovery").get_by_role("tab",name="Analyze an Opportunity",exact=True).click()
    print("STEP manual fields",flush=True)
    page.get_by_label("Opportunity title",exact=True).fill(TITLE)
    page.get_by_label("Company / organization (optional)",exact=True).fill(COMPANY)
    page.get_by_role("combobox",name=re.compile("^Opportunity type")).select_option("Research internship")
    page.get_by_label("Opportunity requirements",exact=True).fill(TEXT)
    print("STEP manual submit",flush=True)
    before=len(CALLS)
    page.get_by_role("button",name="Analyze opportunity",exact=True).click()
    card=page.locator("article").filter(has=page.get_by_role("heading",name=TITLE,exact=True)).first
    expect(card).to_be_visible(timeout=30000)
    print("STEP original description",flush=True)
    card.get_by_text("View original description",exact=True).click()
    expect(card.get_by_text(TEXT,exact=True)).to_be_visible()
    assert not any(m=="POST" for m,_,_,_ in CALLS[before:])
    return card


def extras(page,origin):
    visit(page,origin,"/internships")
    page.get_by_role("navigation",name="Opportunity discovery").get_by_role("tab",name="Analyze an Opportunity",exact=True).click()
    page.get_by_label("Opportunity title",exact=True).fill(TITLE)
    page.get_by_label("Company / organization (optional)",exact=True).fill("Fictional Tracker Lab")
    page.get_by_role("combobox",name=re.compile("^Opportunity type")).select_option("Research internship")
    page.get_by_label("Opportunity requirements",exact=True).fill("Required qualifications:\nPython or Java\nSQL")
    document="Eligibility:\nMinimum CGPA 8.5 / 10\nLOCAL_ONLY_TENTATIVE_DOCUMENT"
    before=len(CALLS)
    page.get_by_label("Attach a document (optional)",exact=False).set_input_files({"name":"fictional-criteria.txt","mimeType":"text/plain","buffer":document.encode()})
    page.get_by_role("button",name="Read document",exact=True).click()
    expect(page.get_by_text("Document text is ready. Review it before analyzing.",exact=True)).to_be_visible()
    expect(page.get_by_role("textbox",name=re.compile("^Review extracted requirements"))).to_have_value(document)
    assert len(CALLS)==before
    page.get_by_role("button",name="Analyze opportunity",exact=True).click()
    card=page.locator("article").filter(has=page.get_by_role("heading",name=TITLE,exact=True)).first
    expect(card).to_be_visible()
    card.get_by_text("View original description",exact=True).click()
    expect(card.get_by_text(re.compile("LOCAL_ONLY_TENTATIVE_DOCUMENT")).first).to_be_visible()
    row=card.locator("article").filter(has=page.get_by_text("Academic score / CGPA",exact=True))
    expect(row).to_be_visible()
    row.get_by_text("Confirm or update this condition",exact=True).click()
    row.get_by_label("Your actual value",exact=True).fill("7.2")
    row.get_by_label("Scale / unit",exact=True).fill("10")
    row.get_by_role("button",name="Confirm value",exact=True).click()
    expect(card.get_by_text("Mandatory condition not satisfied",exact=False).first).to_be_visible()
    assert count("/api/applications","POST")==0 and not count("/api/jobs/search") and not count("/api/internships/search")
    base.check(True,"attached TXT read locally and exact CGPA confirmation makes documented mandatory failure without provider/API transfer")
    if not base.HOSTED:
        card.get_by_role("button",name="Save opportunity",exact=True).click()
        expect(card.get_by_text("Saved to your tracker.",exact=False)).to_be_visible()
        assert count("/api/applications","POST")==1
        base.check(True,"explicit tracker save sends only listing metadata, never listing text/academic values or auto-application")
    page.set_viewport_size({"width":390,"height":844})
    page.get_by_role("button",name="Dark mode",exact=True).click()
    assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
    assert not base.UNEXPECTED and not base.ERRORS,(base.UNEXPECTED,base.ERRORS)
    assert all("LOCAL_ONLY_" not in q+b for _,_,q,b in CALLS)
    flow.private_state(page,origin)
    base.check(True,"manual opportunity card fits mobile dark without overflow or private browser storage")

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_navigation_timeout(120000);page.set_default_timeout(15000);expect.set_options(timeout=12000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        if "--extras-only" in sys.argv:
            extras(page,origin);browser.close();return
        if "--manual-only" not in sys.argv:
            visit(page,origin)
            assert not count("/api/jobs/search") and not count("/api/resume-analysis/me")
            if base.HOSTED:
                expect(page.get_by_role("button",name="Find Jobs",exact=True)).to_be_disabled()
                expect(page.get_by_role("combobox",name="Resume for Matching",exact=True)).to_have_count(0)
                base.check(True,"hosted synthetic mode blocks live search/private Resume inclusion but manual opportunity remains available")
            else:
                print("STEP select own Resume",flush=True)
                profile=page.get_by_role("region",name="Your Career Profile");profile.locator("summary").first.click()
                resume=page.get_by_role("combobox",name="Resume for Matching",exact=True);expect(resume).to_be_visible();resume.select_option("load")
                expect(resume.locator("option[value=primary]")).to_have_count(1)
                assert not count("/api/resume-analysis/me")
                resume.select_option("primary");expect(page.get_by_text("Selected Resume evidence is included locally.",exact=True)).to_be_visible()
                assert count("/api/resume-analysis/me","GET")==1 and not count("/api/resumes/file")
                base.check(True,"private Resume label evidence requires explicit own PDF selection, no raw file or implicit review fetch")
                page.locator(".opportunity-combo input").nth(0).fill("Backend Engineer");page.locator(".opportunity-combo input").nth(1).fill("India");search=page.get_by_role("button",name="Find Jobs",exact=True);expect(search).to_be_enabled();search.click()
                expect(page.get_by_role("heading",name="2 of 2 retrieved jobs",exact=True)).to_be_visible(timeout=30000)
                assert count("/api/jobs/search","POST")==1
                page.get_by_text("More Filters",exact=True).click()
                before=len(CALLS)
                page.get_by_label("Company (local)",exact=True).fill("Fictional Two")
                expect(page.get_by_role("heading",name="1 of 2 retrieved jobs",exact=True)).to_be_visible()
                page.get_by_role("combobox",name=re.compile(r"^Sort \(local\)")).select_option("recent")
                page.get_by_label("Company (local)",exact=True).fill("")
                expect(page.get_by_role("heading",name="2 of 2 retrieved jobs",exact=True)).to_be_visible()
                page.get_by_role("combobox",name=re.compile(r"^Eligibility \(local\)")).select_option("UNKNOWN")
                page.get_by_role("combobox",name=re.compile(r"^Eligibility \(local\)")).select_option("")
                assert len(CALLS)==before,(before,CALLS[before:])
                base.check(True,"single explicit generic catalog search; company/sort/eligibility local filters make zero extra API calls")
                listing=page.locator("article").filter(has=page.get_by_role("heading",name="Backend Engineer",exact=True)).first
                listing.get_by_role("button",name="View details",exact=True).click()
                expect(listing.get_by_role("button",name="Analyze Resume for this opportunity",exact=True)).to_have_count(0)
                expect(listing.get_by_role("button",name="Tailor Resume",exact=True)).to_have_count(0)
                base.check(True,"retrieved provider description is not automatically carried into Resume forms")
        card=enter_manual(page,origin)
        base.check(True,"manual opportunity analysis preserves exact original user-entered requirements, no provider credit/request")
        before=len(CALLS)
        print("STEP analysis handoff",flush=True)
        card.get_by_role("button",name="Analyze Resume for this opportunity",exact=True).click()
        expect(page).to_have_url(origin+"/resume-center?view=details")
        expect(page.get_by_role("heading",name="Resume Analysis",exact=True)).to_be_visible(timeout=45000)
        banner=page.get_by_role("region",name="Opportunity imported into review")
        expect(banner).to_contain_text(TITLE)
        expect(page.get_by_label("Company (optional)",exact=True)).to_have_value(COMPANY)
        expect(page.locator("#resume-job-description")).to_have_value(TEXT)
        expect(page.get_by_label("Target role",exact=True)).to_have_value(TITLE)
        expect(page.get_by_label("Application type",exact=True)).to_have_value("Research internship / fellowship")
        assert not any(m!="GET" for m,_,_,_ in CALLS[before:]) and not any(urllib.parse.parse_qs(q).get("targetRole")==[TITLE] for _,path,q,_ in CALLS[before:] if path=="/api/resume-analysis/me")
        privacy(page,origin)
        base.check(True,"analysis prefilled editable selected opportunity/type/role and exact raw listing without starting chosen-role review or uploading")
        page.reload(wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Resume Analysis",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("region",name="Opportunity imported into review")).to_have_count(0)
        assert TEXT not in page.locator("main").inner_text()
        listing=page.locator("#resume-job-description")
        assert not listing.count() or listing.input_value()==""
        base.check(True,"analysis handoff is one-use volatile; page reload cannot recover transferred text")
        card=enter_manual(page,origin)
        before=len(CALLS)
        print("STEP refinement handoff",flush=True)
        card.get_by_role("button",name="Tailor Resume",exact=True).click()
        expect(page).to_have_url(origin+"/resume-refinement")
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_label("Opportunity requirements (optional)",exact=True)).to_have_value(TEXT)
        expect(page.get_by_label("Company/Organization (optional)",exact=True)).to_have_value(COMPANY)
        expect(page.get_by_label("Target role / specialization (optional)",exact=True)).to_have_value(TITLE)
        expect(page.get_by_label("Application type",exact=True)).to_have_value("Research internship / fellowship")
        assert not any(m!="GET" for m,_,_,_ in CALLS[before:]) and not any(path.startswith("/api/resumes/") or path=="/api/resume-portfolio" or path=="/api/resume-analysis/me" for _,path,_,_ in CALLS[before:])
        privacy(page,origin)
        base.check(True,"refinement prefilled context only, no private resume selection/read/refinement mutation automatically initiated")
        page.reload(wait_until="domcontentloaded")
        expect(page.get_by_label("Opportunity requirements (optional)",exact=True)).to_have_value("")
        expect(page.get_by_label("Company/Organization (optional)",exact=True)).to_have_value("")
        privacy(page,origin)
        base.check(True,"refinement reload clears opportunity content; only opaque route marker survives, no raw data or external requests")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Opportunity upgrade {'hosted' if base.HOSTED else 'Vite'}: {len(base.PASSES)} groups, {len(CALLS)} mocked API requests",flush=True)
