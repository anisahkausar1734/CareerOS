"""Real React opportunity form, synthetic local/hosted responses only."""
import re,urllib.parse
from playwright.sync_api import sync_playwright,expect
import opportunityUpgradeBrowserSmoke as prior
import resumeCenterBrowserSmoke as base

def respond(route,origin):
    request=route.request
    path=urllib.parse.urlsplit(request.url).path
    if request.url.startswith(origin) and path.startswith("/api/student-profile/"):
        prior.fulfill(route,dict(base.PROFILE,email=base.STATE["account"]["email"],dreamRole="Backend Engineer",targetRole="Backend Engineer",currentYear="3rd Year",branch="CSE",graduationYear=2028,skills=["JavaScript","React","Python","SQL","Git"]))
        return
    return prior.respond(route,origin)
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        context=browser.new_context(viewport={"width":1280,"height":900})
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.set_default_timeout(30000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        for path in ["/jobs","/internships"]:
            page.goto(origin+path,wait_until="domcontentloaded",timeout=90000)
            page.get_by_role("tab",name="Analyze an Opportunity").click()
            page.get_by_label("Opportunity title",exact=True).fill("Backend Engineer")
            page.get_by_label("Opportunity requirements",exact=True).fill("Required skills:\nNode.js\nNext.js\nNo Python needed\nSQL\nGit\nEligibility:\nGraduation year: 2028\nBachelor's degree or equivalent")
            page.get_by_role("button",name="Analyze opportunity",exact=True).click()
            card=page.locator("article").filter(has=page.get_by_role("heading",name="Backend Engineer",exact=True)).first
            expect(card).to_be_visible(timeout=45000)
            expect(card.get_by_text("Eligibility requires confirmation",exact=True)).to_be_visible()
            expect(card.get_by_text(re.compile("Possible eligibility conditions need clarification"))).to_be_visible()
            if card.get_by_role("button",name="View details",exact=True).count():card.get_by_role("button",name="View details",exact=True).click()
            expect(card.get_by_text("Node.js · Not recorded · Confirm I still need to learn this",exact=True)).to_be_visible()
            expect(card.locator("div.mt-2.border").filter(has=page.get_by_text("No Python needed",exact=True)).get_by_text("Unclassified · Needs clarification",exact=True)).to_be_visible()
            expect(card.locator("div.mt-2.border").filter(has=page.get_by_text("Next.js",exact=True)).get_by_text("Mandatory · Needs clarification",exact=True)).to_be_visible()
            assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
            assert not any(x[1] in ("/api/jobs/search","/api/internships/search") or x[0]!="GET" for x in prior.CALLS),prior.CALLS
            print(f"PASS {path}: precise technology labels, negated requirement and unresolved eligibility, zero provider requests",flush=True)
        context.close()
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
