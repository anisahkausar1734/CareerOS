"""Synthetic local/static browser regression for retired Analyzer destinations."""
from playwright.sync_api import sync_playwright,expect
import opportunityUpgradeBrowserSmoke as prior
import resumeCenterBrowserSmoke as base
import resumeReviewFlowBrowserSmoke as flow

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda r:prior.respond(r,origin));page=ctx.new_page()
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.goto(origin+"/jobs",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Job Opportunities",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("link",name="Internship Analyzer",exact=True)).to_have_count(0)
        page.goto(origin+"/internship-analyzer",wait_until="domcontentloaded")
        expect(page).to_have_url(origin+"/internships?mode=analyze")
        expect(page.get_by_role("heading",name="Analyze an Opportunity",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("region",name="Your Career Profile")).to_have_count(0)
        page.go_back(wait_until="domcontentloaded")
        expect(page).to_have_url(origin+"/jobs")
        base.check(True,"old route replace-redirects to authenticated consolidated analysis; browser Back returns to previous page")
        page.goto(origin+"/company-readiness",wait_until="domcontentloaded")
        expect(page).to_have_url(origin+"/internships?mode=analyze")
        expect(page.get_by_role("heading",name="Analyze an Opportunity",exact=True)).to_be_visible(timeout=45000)
        page.reload(wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Analyze an Opportunity",exact=True)).to_be_visible(timeout=45000)
        page.get_by_role("tab",name="Explore Opportunities",exact=True).click()
        expect(page).to_have_url(origin+"/internships")
        expect(page.get_by_role("region",name="Your Career Profile")).to_be_visible()
        page.get_by_role("tab",name="Analyze an Opportunity",exact=True).click()
        expect(page).to_have_url(origin+"/internships?mode=analyze")
        base.check(True,"second legacy alias and direct query reload open Analyze; normal Explore and Analyze switch without a new workspace")
        search=page.get_by_role("searchbox",name="Search CareerOS features")
        search.fill("internship analyzer")
        link=page.get_by_text("Internships · Analyze an Opportunity",exact=True)
        expect(link).to_be_visible();link.click()
        expect(page).to_have_url(origin+"/internships?mode=analyze")
        expect(page.get_by_role("heading",name="Analyze an Opportunity",exact=True)).to_be_visible()
        page.get_by_label("Opportunity title",exact=True).fill("Fictional internship")
        page.get_by_label("Opportunity requirements",exact=True).fill("Python required")
        page.get_by_role("button",name="Analyze opportunity",exact=True).click()
        expect(page.get_by_role("heading",name="Fictional internship",exact=True)).to_be_visible()
        assert not any(path in ("/api/jobs/search","/api/internships/search","/api/internship-analysis/me") for _,path,_,_ in prior.CALLS),prior.CALLS
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        flow.private_state(page,origin)
        base.check(True,"global search legacy phrase maps to actual new manual form; analysis works without any JSearch or retired endpoint")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Retired Analyzer {'hosted' if base.HOSTED else 'Vite'}: {len(base.PASSES)} groups; {len(prior.CALLS)} mocked API requests",flush=True)
