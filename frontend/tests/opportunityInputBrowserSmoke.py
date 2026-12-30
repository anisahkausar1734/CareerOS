"""Synthetic loopback acceptance for shared Opportunity input design.
Run from frontend: CAREEROS_BROWSER_EXECUTABLE=/path/to/chromium python tests/opportunityInputBrowserSmoke.py [--hosted].
All API data fictional and mocked. No external calls, live profiles, or real provider requests.
"""
import json,os,re,sys,urllib.parse
from playwright.sync_api import sync_playwright,expect
import opportunityUpgradeBrowserSmoke as prior
import resumeCenterBrowserSmoke as base
import resumeReviewFlowBrowserSmoke as flow

TABS=("Explore Opportunities","Analyze an Opportunity")
# An older fictional posting makes the local date filter test observable.
prior.RESULTS[1]["postedAt"]="2026-12-10T12:00:00Z"
PROFILE_SYNC={"updated":False}
def respond(route,origin):
    request=route.request;url=urllib.parse.urlsplit(request.url)
    if PROFILE_SYNC["updated"] and url.path.startswith("/api/student-profile/"):
        assert request.method=="GET" and request.url.startswith(origin)
        prior.CALLS.append((request.method,url.path,url.query,request.post_data or ""))
        base.NETWORK.append((request.method,url.path,url.query,request.post_data or ""))
        prior.fulfill(route,dict(base.PROFILE,email=base.STATE["account"]["email"],targetRole="Backend Engineer",dreamRole="Backend Engineer",skills=["Java","SQL","Git","Python","Docker"],currentYear="4th Year",graduationYear=2028,degree="B.Tech",branch="CSE"));return
    return prior.respond(route,origin)

def tab(page,title):return page.get_by_role("tab",name=title,exact=True)
def choose_tab(page,title):
    ctrl=tab(page,title);expect(ctrl).to_be_visible();ctrl.click();expect(ctrl).to_have_attribute("aria-selected","true")
    for name in TABS:
        if name!=title:expect(tab(page,name)).to_have_attribute("aria-selected","false")
    expect(page.get_by_role("tabpanel")).to_have_count(1)

def visit(page,origin,path):
    page.goto(origin+path,wait_until="domcontentloaded")
    title="Internship Opportunities" if path=="/internships" else "Job Opportunities"
    expect(page.get_by_role("heading",name=title,exact=True)).to_be_visible(timeout=45000)
    expect(tab(page,TABS[0])).to_be_visible()
    profile=page.get_by_role("region",name="Your Career Profile")
    expect(profile).to_be_visible();profile.locator("summary").first.click()
    expect(profile.get_by_text("Backend Engineer",exact=True)).to_be_visible(timeout=30000)

def picker(page,name):return page.get_by_role("combobox",name=re.compile("^"+re.escape(name),re.I)).first

def assert_private(page,origin):
    assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
    assert not any("LOCAL_ONLY_" in q+b for _,_,q,b in prior.CALLS)
    flow.private_state(page,origin)

# The tests below bind to the final page contract after source freeze.
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        context=browser.new_context(viewport={"width":1440,"height":900})
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.set_default_navigation_timeout(120000);page.set_default_timeout(15000);expect.set_options(timeout=12000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        visit(page,origin,"/jobs")
        # Compact shared identity and tab controls, no browser provider call.
        expect(page.get_by_text("3rd Year",exact=False).first).to_be_visible()
        expect(page.get_by_text("CSE",exact=False).first).to_be_visible()
        profile=page.get_by_role("region",name="Your Career Profile",exact=True)
        expect(profile.locator(".opportunity-profile-item").filter(has_text="Recorded skills").locator("strong")).to_have_text("4")
        expect(profile.locator(".opportunity-profile-item").filter(has_text="Recorded projects").locator("strong")).to_have_text("1")
        header=page.locator(".career-feature-header");assert header.bounding_box()["height"]<150
        expect(header.get_by_role("link",name="My Applications",exact=True)).to_have_attribute("href","/application-tracker")
        expect(page.get_by_role("tablist")).to_have_count(1)
        expect(page.get_by_role("tab")).to_have_count(2);expect(tab(page,"Recommended for Me")).to_have_count(0)
        expect(tab(page,TABS[0])).to_have_attribute("aria-selected","true")
        if os.environ.get("CAREEROS_OPPORTUNITY_LIGHT_PREVIEW"):page.screenshot(path=os.environ["CAREEROS_OPPORTUNITY_LIGHT_PREVIEW"],full_page=False)
        before=len(prior.CALLS)
        first=tab(page,TABS[0]);first.focus();first.press("ArrowRight")
        expect(tab(page,TABS[1])).to_have_attribute("aria-selected","true")
        tab(page,TABS[1]).press("End");expect(tab(page,TABS[1])).to_have_attribute("aria-selected","true")
        tab(page,TABS[1]).press("Home");expect(first).to_have_attribute("aria-selected","true")
        assert len(prior.CALLS)==before,prior.CALLS[before:]
        base.check(True,"compact real profile context and two accessible tabs with Arrow/Home/End and no API on switching")
        # Use the two typed catalog controls (role and location) in their
        # actual order. Options are local; only an explicit accepted search
        # may issue a generic catalog request.
        role=page.locator(".opportunity-combo input").nth(0)
        city=page.locator(".opportunity-combo input").nth(1)
        expect(role).to_have_value("");expect(city).to_have_value("")
        expect(page.locator(".opportunity-chip[aria-pressed=true]")).to_have_count(0)
        expect(page.get_by_role("button",name="Find Jobs",exact=True)).to_be_disabled()
        before=len(prior.CALLS)
        role.click();role_options=page.locator(".opportunity-combo").nth(0).get_by_role("option").all_text_contents()
        assert role_options==sorted(role_options,key=str.casefold),role_options
        role.fill("B");expect(page.get_by_role("option",name="Backend Engineer",exact=True)).to_be_visible()
        role_options=page.locator(".opportunity-combo").nth(0).get_by_role("option").all_text_contents()
        assert role_options==sorted(role_options,key=str.casefold),role_options
        role.fill("");role.press("Escape")
        city.click();city_options=page.locator(".opportunity-combo").nth(1).get_by_role("option").all_text_contents()
        assert city_options==sorted(city_options,key=str.casefold),city_options
        expect(page.get_by_role("option",name="Anywhere in India",exact=True)).to_be_visible()
        city.fill("H");expect(page.get_by_role("option",name="Hyderabad",exact=True)).to_be_visible()
        city.fill("");city.press("Escape");expect(city).to_have_value("");expect(role).to_have_value("")
        assert len(prior.CALLS)==before
        base.check(True,"both initial inputs blank; no suggested role selected; full and first-letter lists alphabetical without a provider request")
        if base.HOSTED:
            expect(role).to_be_visible();expect(city).to_be_visible()
            expect(page.get_by_role("button",name="Find Jobs",exact=True)).to_be_disabled()
            expect(page.get_by_role("combobox",name="Resume for Matching",exact=True)).to_have_count(0)
            base.check(True,"hosted synthetic mode cannot search or include a private PDF")
        else:
            expect(role).to_be_enabled();expect(city).to_be_enabled()
            before=len(prior.CALLS)
            role.fill("Back");expect(page.get_by_role("option",name="Backend Engineer",exact=True)).to_be_visible()
            role.press("ArrowDown");role.press("Enter");expect(role).to_have_value("Backend Engineer")
            city.fill("Hyd");expect(page.get_by_role("option",name="Hyderabad",exact=True)).to_be_visible()
            city.press("ArrowDown");city.press("Enter");expect(city).to_have_value("Hyderabad")
            choose_tab(page,TABS[1]);choose_tab(page,TABS[0]);expect(role).to_have_value("Backend Engineer");expect(city).to_have_value("Hyderabad")
            assert len(prior.CALLS)==before,prior.CALLS[before:]
            base.check(True,"typed role and city suggestions selected by keyboard, manual/explore preserve shared filters with zero requests")
            role.fill("LOCAL_ONLY_UNLISTED_ROLE");role.press("Tab")
            search=page.get_by_role("button",name="Find Jobs",exact=True)
            if search.is_enabled():search.click()
            assert prior.count("/api/jobs/search")==0
            expect(role).to_have_attribute("aria-invalid","true")
            role.fill("Back");role.press("ArrowDown");role.press("Enter")
            city.fill("LOCAL_ONLY_UNLISTED_CITY");city.press("Tab")
            if search.is_enabled():search.click()
            assert prior.count("/api/jobs/search")==0
            expect(city).to_have_attribute("aria-invalid","true")
            city.fill("Ind");city.press("ArrowDown");city.press("Enter");expect(city).to_have_value("Anywhere in India")
            base.check(True,"custom invalid typed role/location cannot trigger a provider request; clear catalog validation")
            # Retain established explicit private-PDF label evidence only.
            resume=page.get_by_role("combobox",name="Resume for Matching",exact=True);expect(resume).to_be_visible();resume.select_option("load")
            expect(resume.locator("option[value=primary]")).to_have_count(1)
            assert prior.count("/api/resume-analysis/me")==0
            resume.select_option("primary")
            expect(page.get_by_text("Selected Resume evidence is included locally.",exact=True)).to_be_visible()
            assert prior.count("/api/resume-analysis/me","GET")==1 and prior.count("/api/resumes/file")==0
            assert not any(m=="POST" and p.startswith("/api/resume") for m,p,_,_ in prior.CALLS)
            base.check(True,"selected existing PDF adds only explicit literal evidence GET, no new upload or raw private byte fetch")
            expect(search).to_be_enabled();search.click()
            expect(page.get_by_role("heading",name="2 of 2 retrieved jobs",exact=True)).to_be_visible(timeout=30000)
            assert prior.count("/api/jobs/search","POST")==1
            base.check(True,"valid explicit search calls only one mocked generic provider endpoint")
            before=len(prior.CALLS)
            page.locator(".opportunity-advanced > summary").click()
            page.get_by_label("Company (local)",exact=True).fill("Fictional Two")
            expect(page.get_by_role("heading",name="1 of 2 retrieved jobs",exact=True)).to_be_visible()
            page.get_by_label("Company (local)",exact=True).fill("")
            picker(page,"Posting date (local)").select_option("7")
            expect(page.get_by_role("heading",name="1 of 2 retrieved jobs",exact=True)).to_be_visible()
            picker(page,"Posting date (local)").select_option("")
            expect(page.get_by_role("heading",name="2 of 2 retrieved jobs",exact=True)).to_be_visible()
            picker(page,"Eligibility (local)").select_option("UNKNOWN");picker(page,"Eligibility (local)").select_option("")
            picker(page,"Evidence match score (local)").select_option("75");picker(page,"Evidence match score (local)").select_option("")
            picker(page,"Sort (local)").select_option("recent")
            city.fill("Hyd");city.press("ArrowDown");city.press("Enter")
            page.get_by_role("button",name="Backend Engineer · India",exact=True).click()
            expect(city).to_have_value("Anywhere in India")
            assert len(prior.CALLS)==before,prior.CALLS[before:]
            base.check(True,"retrieved company/date/eligibility/score/sort filters and recent-search restore stay local with zero additional API requests")
            before=len(prior.CALLS)
            role.fill("Software");role.press("ArrowDown");role.press("Enter")
            city.fill("Hyd");city.press("ArrowDown");city.press("Enter")
            page.get_by_role("button",name="Reset Filters",exact=True).click()
            expect(role).to_have_value("");expect(city).to_have_value("")
            assert len(prior.CALLS)==before
            base.check(True,"Reset Filters clears role and location without searching")
            before=len(prior.CALLS);PROFILE_SYNC["updated"]=True
            page.get_by_role("button",name="Sync profile",exact=True).click()
            expect(profile.locator(".opportunity-profile-item").filter(has_text="Recorded skills").locator("strong")).to_have_text("5")
            expect(profile.locator(".opportunity-profile-item").filter(has_text="Academic stage").locator("strong")).to_have_text("4th Year")
            for _ in range(40):
                if prior.count("/api/resume-analysis/me","GET",start=before)==1:break
                page.wait_for_timeout(100)
            assert prior.count("/api/resume-analysis/me","GET",start=before)==1
            expect(page.get_by_text("Selected Resume evidence is included locally.",exact=True)).to_be_visible()
            expect(resume).to_have_value("primary")
            assert prior.count("/api/jobs/search","POST")==1 and all(m=="GET" for m,_,_,_ in prior.CALLS[before:])
            PROFILE_SYNC["updated"]=False
            base.check(True,"explicit profile sync updates recorded year/skills and only re-reads same selected PDF revision, no provider search")
        choose_tab(page,TABS[1])
        expect(page.get_by_role("heading",name="Analyze an Opportunity",exact=True)).to_be_visible()
        expect(page.get_by_role("region",name="Your Career Profile")).to_have_count(0)
        expect(page.get_by_text("Paste a job or internship description to see how it matches your profile.",exact=True)).to_be_visible()
        expect(page.get_by_text("Check eligibility, skill gaps and what to improve before applying.",exact=True)).to_be_visible()
        if not base.HOSTED:
            before=len(prior.CALLS)
            page.get_by_role("button",name="Change matching Resume",exact=True).click()
            expect(tab(page,TABS[0])).to_have_attribute("aria-selected","true")
            expect(page.get_by_role("region",name="Your Career Profile")).to_be_visible()
            expect(page.get_by_role("combobox",name="Resume for Matching")).to_have_value("primary")
            assert len(prior.CALLS)==before
            choose_tab(page,TABS[1])
            expect(page.get_by_role("region",name="Your Career Profile")).to_have_count(0)
        base.check(True,"Analyze on Jobs hides entire profile card, shows two concise lines and retains selected matching Resume")
        page.get_by_label("Opportunity title",exact=True).fill("AI/ML Engineer")
        page.get_by_label("Opportunity requirements",exact=True).fill("Python required\nLOCAL_ONLY_MANUAL_OPPORTUNITY")
        before=len(prior.CALLS)
        choose_tab(page,TABS[0]);choose_tab(page,TABS[1])
        # A mode switch must not submit manual input. If the design retains its
        # draft, require verbatim restoration, never an automatic analysis.
        title=page.get_by_label("Opportunity title",exact=True)
        expect(title).to_have_value("AI/ML Engineer")
        expect(page.get_by_placeholder("Paste the job description, eligibility, responsibilities or placement circular…")).to_have_value("Python required\nLOCAL_ONLY_MANUAL_OPPORTUNITY")
        assert len(prior.CALLS)==before,prior.CALLS[before:]
        page.get_by_role("button",name="Analyze opportunity",exact=True).click()
        expect(page.locator("article").filter(has=page.get_by_role("heading",name="AI/ML Engineer",exact=True)).first).to_be_visible()
        assert len(prior.CALLS)==before
        assert_private(page,origin)
        base.check(True,"manual draft survives tab switches, explicit local analysis available without provider credits or outbound data")
        # Same actual input design on internships; narrow screen scroll and keyboard accessible.
        visit(page,origin,"/internships")
        expect(page.get_by_text("3rd Year",exact=False).first).to_be_visible()
        expect(page.get_by_text("CSE",exact=False).first).to_be_visible()
        profile=page.get_by_role("region",name="Your Career Profile",exact=True)
        expect(profile.locator(".opportunity-profile-item").filter(has_text="Recorded skills").locator("strong")).to_have_text("4")
        expect(profile.locator(".opportunity-profile-item").filter(has_text="Recorded projects").locator("strong")).to_have_text("1")
        header=page.locator(".career-feature-header");assert header.bounding_box()["height"]<150
        expect(header.get_by_role("link",name="My Applications",exact=True)).to_have_attribute("href","/application-tracker")
        role_i=page.locator(".opportunity-combo input").nth(0);city_i=page.locator(".opportunity-combo input").nth(1)
        expect(role_i).to_have_value("");expect(city_i).to_have_value("")
        expect(page.locator(".opportunity-chip[aria-pressed=true]")).to_have_count(0)
        expect(page.get_by_role("button",name="Find Internships",exact=True)).to_be_disabled()
        before=len(prior.CALLS)
        role_i.fill("B");expect(page.get_by_role("option",name="Backend Engineer",exact=True)).to_be_visible()
        roles_i=page.locator(".opportunity-combo").nth(0).get_by_role("option").all_text_contents()
        assert roles_i==sorted(roles_i,key=str.casefold),roles_i
        role_i.press("ArrowDown");role_i.press("Enter")
        city_i.fill("Ind");expect(page.get_by_role("option",name="Anywhere in India",exact=True)).to_be_visible()
        city_i.press("ArrowDown");city_i.press("Enter")
        assert len(prior.CALLS)==before
        base.check(True,"Internships also starts blank, alphabetical first-letter selection remains local")
        if not base.HOSTED:
            prior.RESULTS[0].update(title="Research Internship",employmentType="INTERN")
            prior.RESULTS[1].update(title="Software Internship",employmentType="INTERN")
            expect(page.get_by_role("button",name="Find Internships",exact=True)).to_be_enabled()
            page.get_by_role("button",name="Find Internships",exact=True).click()
            expect(page.get_by_role("heading",name="2 of 2 retrieved internships",exact=True)).to_be_visible(timeout=30000)
            before=len(prior.CALLS)
            page.get_by_role("combobox",name="Internship Type",exact=True).select_option("research")
            expect(page.get_by_role("heading",name="1 of 2 retrieved internships",exact=True)).to_be_visible()
            expect(page.get_by_role("heading",name="Research Internship",exact=True)).to_be_visible()
            page.get_by_role("combobox",name="Internship Type",exact=True).select_option("unknown")
            expect(page.get_by_role("heading",name="Software Internship",exact=True)).to_be_visible()
            page.get_by_role("combobox",name="Internship Type",exact=True).select_option("")
            assert len(prior.CALLS)==before and prior.count("/api/internships/search","POST")==1
            base.check(True,"internship category title filter preserves unknown category and incurs no additional search")
        page.set_viewport_size({"width":390,"height":844})
        page.get_by_role("button",name="Dark mode",exact=True).click()
        for mode in TABS:
            choose_tab(page,mode)
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2"),mode
            if mode==TABS[1]:
                expect(page.get_by_role("region",name="Your Career Profile")).to_have_count(0)
                expect(page.get_by_text("Paste a job or internship description to see how it matches your profile.",exact=True)).to_be_visible()
                expect(page.get_by_text("Check eligibility, skill gaps and what to improve before applying.",exact=True)).to_be_visible()
            else:
                expect(page.get_by_role("region",name="Your Career Profile")).to_be_visible()
        base.check(True,"Analyze on Internships hides profile and retains intro in mobile dark; Explore still shows it")
        choose_tab(page,TABS[0])
        if os.environ.get("CAREEROS_OPPORTUNITY_DARK_PREVIEW"):page.wait_for_timeout(350);page.screenshot(path=os.environ["CAREEROS_OPPORTUNITY_DARK_PREVIEW"],full_page=False)
        assert_private(page,origin)
        base.check(True,"shared internship header/profile context and both mobile dark tabs fit without page overflow")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Opportunity input {'hosted' if base.HOSTED else 'Vite'}: {len(base.PASSES)} groups; {len(prior.CALLS)} mocked API requests",flush=True)
