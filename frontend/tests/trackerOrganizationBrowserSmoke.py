"""Synthetic local/closed-hosted browser acceptance for organization controls; all API requests intercepted."""
import os,json,urllib.parse
from datetime import datetime,timedelta,timezone
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import applicationTrackerBrowserSmoke as tracker
today=datetime.now(timezone(timedelta(hours=5,minutes=30))).date().isoformat()
future=(datetime.now(timezone(timedelta(hours=5,minutes=30))).date()+timedelta(days=1)).isoformat()
a=tracker.row("organization-a","Fictional Lab","Research intern","SAVED","INTERNSHIP")
b=tracker.row("organization-b","Fictional Employer","Software role","APPLIED","JOB")
a.update(deadline=future,notes="PRIVATE_NOTES_SENTINEL");b.update(applicationDate=today,notes="OTHER_PRIVATE_SENTINEL")
partial=False
def respond(route,origin):
    global partial
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path=="/api/applications/organization-b/details" and req.method=="PUT" and partial:
        body=json.loads(req.post_data or "{}")
        assert body["expectedRevision"]==b["revision"] and body["archived"] is True
        assert req.headers.get("x-csrf-token")=="synthetic-csrf"
        tracker.calls.append((req.method,u.path,body,u.query));partial=False
        route.fulfill(status=409,content_type="application/json",body="{}");return
    if u.path=="/api/career/skill-gap/me" and req.method=="GET":
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"analysisStatus":"NO_TARGET","targetRole":""}));return
    if u.path=="/api/roadmap/me" and req.method=="GET":
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"status":"NO_TARGET","targetRole":"","milestones":[]}));return
    return tracker.respond(route,origin)

def run(origin):
    global partial
    tracker.records[:]=[a,b]
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900},accept_downloads=True)
        ctx.route("**/*",lambda route:respond(route,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
        page.goto(origin+"/application-tracker?application=organization-a",wait_until="domcontentloaded",timeout=90000)
        expect(page.get_by_role("heading",name="Research intern",exact=True)).to_be_visible(timeout=45000)
        page.get_by_text("Organization & reminders (optional)",exact=True).click()
        page.get_by_label("Add tag",exact=True).fill("Research")
        page.get_by_role("button",name="Add tag",exact=True).click()
        page.get_by_label("Pin application",exact=True).check()
        page.get_by_label("In-app reminder lead days").fill("2")
        page.get_by_role("button",name="Save changes",exact=True).click()
        expect(page.get_by_text("Application updated.",exact=True)).to_be_visible(timeout=45000)
        assert a["tags"]==["Research"] and a["pinned"] is True and a["reminderLeadDays"]==2
        page.get_by_role("button",name="Back to tracker",exact=True).click()
        expect(page).to_have_url(origin+"/application-tracker")
        expect(page.get_by_role("heading",name="In-app reminders",exact=True)).to_be_visible()
        reminder=page.locator(".tracker-subcard").filter(has=page.get_by_role("heading",name="In-app reminders",exact=True))
        expect(reminder.get_by_text("Due "+future,exact=False)).to_be_visible()
        page.get_by_text("Optional weekly submission target",exact=True).click()
        before=len(tracker.calls)
        page.get_by_label("Optional personal target").fill("3")
        expect(page.get_by_text("3 target · 2 remaining.",exact=False)).to_be_visible()
        assert len(tracker.calls)==before
        page.get_by_role("button",name="Calendar",exact=True).click()
        page.get_by_role("button",name="Week",exact=True).click()
        expect(page.get_by_role("heading",name="Events this week",exact=True)).to_be_visible()
        assert page.locator(".tracker-day").count()==7
        base.check(True,"direct authorized detail, actual persisted tags/pin/lead days, session-only dated target and seven-day calendar")
        page.get_by_role("button",name="My Applications",exact=True).click()
        page.get_by_label("Pinned applications").select_option("pinned")
        expect(page.locator(".tracker-application")).to_have_count(1)
        page.get_by_label("Pinned applications").select_option("all")
        page.get_by_label("Filter by tag").select_option("Research")
        expect(page.locator(".tracker-application")).to_have_count(1)
        page.get_by_role("button",name="Remove tag filter Research").click()
        page.get_by_label("Select Research intern at Fictional Lab").check()
        expect(page.get_by_text("1 selected",exact=True)).to_be_visible()
        with page.expect_download() as csv:page.get_by_role("button",name="Export selected CSV",exact=True).click()
        content=csv.value.path().read_text()
        assert "Fictional Lab" in content and "Fictional Employer" not in content and "PRIVATE_NOTES_SENTINEL" not in content
        with page.expect_download() as ics:page.get_by_role("button",name="Export selected calendar",exact=True).click()
        calendar=ics.value.path().read_text()
        assert "DTSTART;VALUE=DATE:" in calendar and "Fictional Lab" in calendar and "Fictional Employer" not in calendar and "PRIVATE_NOTES_SENTINEL" not in calendar
        page.get_by_label("Search applications").fill("Software")
        expect(page.get_by_text("0 selected",exact=True)).to_be_visible()
        page.get_by_label("Search applications").fill("")
        expect(page.get_by_label("Select Research intern at Fictional Lab")).not_to_be_checked()
        page.get_by_role("button",name="Select visible",exact=True).click()
        expect(page.get_by_text("2 selected",exact=True)).to_be_visible()
        partial=True
        page.get_by_role("button",name="Archive selected (2)",exact=True).click()
        expect(page.get_by_role("alertdialog")).to_be_visible()
        page.get_by_role("alertdialog").get_by_role("button",name="Cancel",exact=True).click()
        assert a["archived"] is False and b["archived"] is False
        page.get_by_role("button",name="Archive selected (2)",exact=True).click()
        page.locator("dialog .career-confirmation-approve").click()
        expect(page.get_by_text("1 of 2 selected records archived.",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("alert").filter(has_text="1 changed records skipped")).to_be_visible()
        assert a["archived"] is True and b["archived"] is False
        expect(page.get_by_text("0 selected",exact=True)).to_be_visible()
        page.get_by_label("Archive filter").select_option("archived")
        page.get_by_role("button",name="Select visible",exact=True).click()
        page.get_by_role("button",name="Restore selected (1)",exact=True).click()
        page.locator("dialog .career-confirmation-approve").click()
        expect(page.get_by_text("1 of 1 selected records restored.",exact=True)).to_be_visible()
        assert a["archived"] is False and b["archived"] is False
        base.check(True,"exact filters and selection pruning, private safe selected downloads, partial CAS bulk conflict and restore")
        page.goto(origin+"/dashboard",wait_until="domcontentloaded",timeout=90000)
        home=page.get_by_role("region",name="Application priorities")
        expect(home).to_be_visible(timeout=45000)
        link=home.locator('a[href="/application-tracker?application=organization-a"]')
        expect(link).to_be_visible()
        link.click()
        expect(page.get_by_role("heading",name="Research intern",exact=True)).to_be_visible(timeout=45000)
        base.check(True,"Home uses actual loaded tracker priority and opens exact authorized application")

        page.goto(origin+"/application-tracker?application=foreign-unavailable",wait_until="domcontentloaded",timeout=90000)
        expect(page.get_by_text("The requested application is unavailable in this account.",exact=True)).to_be_visible(timeout=45000)
        page.get_by_role("button",name="Return to tracker",exact=True).click()
        expect(page).to_have_url(origin+"/application-tracker")
        page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
        expect(page.get_by_role("heading",name="Application Tracker",exact=True)).to_be_visible()
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        base.check(not base.ERRORS and not base.UNEXPECTED,"foreign deep link safe and mobile dark no overflow or external requests")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Tracker practical organization: {len(base.PASSES)} browser groups")
