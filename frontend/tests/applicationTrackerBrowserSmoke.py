"""Synthetic-only browser test of shared Application Tracker lifecycle; intercepts all API requests."""
import json, os, urllib.parse
from datetime import datetime, timedelta, timezone
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base

DAY=(datetime.now(timezone(timedelta(hours=5,minutes=30))).date()+timedelta(days=2)).isoformat()
NOW=datetime.now(timezone.utc).isoformat()
records=[]
calls=[]
conflict=False

def row(ident,company,role,status="SAVED",kind="INTERNSHIP"):
    return {"id":ident,"company":company,"role":role,"status":status,"opportunityType":kind,"priority":None,"notes":"","listingUrl":"","applicationDate":None,"deadline":DAY,"location":"","source":"","archived":False,"revision":1,"savedDate":DAY,"updatedDate":DAY,"tasks":[],"rounds":[],"offer":None,"statusHistory":[{"from":None,"to":status,"at":NOW}]}

def respond(route,origin):
    global conflict
    req=route.request; u=urllib.parse.urlsplit(req.url)
    if not u.path.startswith("/api/applications"):return base.response(route,origin)
    assert req.url.startswith(origin+"/")
    method,path=req.method,u.path
    data={};code=200;body=json.loads(req.post_data or "null")
    if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
    calls.append((method,path,body,u.query))
    if method=="GET" and path=="/api/applications/me":data=records
    elif method=="POST" and path=="/api/applications":
        assert "expectedRevision" not in body
        assert body["company"] and body["role"]
        record={**row("new-"+str(len(records)),body["company"],body["role"],body["status"],body["opportunityType"]),**body}
        records.append(record);data=record
    else:
        ident=path.split("/")[3]; item=next((r for r in records if r["id"]==ident),None)
        assert item is not None
        q=urllib.parse.parse_qs(u.query)
        expected=body["expectedRevision"] if path.endswith("/details") else int(q["expectedRevision"][0])
        if conflict or expected!=item.get("revision",0):code=409;conflict=False
        elif method=="PUT":
            before=item["status"]
            if path.endswith("/details"):
                copy=dict(body);copy.pop("expectedRevision");item.update(copy)
            else:item["status"]=q["status"][0]
            if before!=item["status"]:item["statusHistory"].append({"from":before,"to":item["status"],"at":NOW})
            item["revision"]+=1;data=item
        elif method=="DELETE":records.remove(item)
        else:raise AssertionError((method,path))
    route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data))

def run(origin):
    global conflict
    records.extend([row("job-1","Fictional Engineering","Mechanical graduate","APPLIED","JOB"),row("legacy","Fictional Institute","Research role","SAVED",None)])
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        context=browser.new_context(viewport={"width":1366,"height":900},accept_downloads=True)
        context.route("**/*",lambda r:respond(r,origin))
        page=context.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
        page.goto(origin+"/application-tracker",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Application Tracker",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("heading",name="Your Priorities")).to_be_visible(timeout=45000)
        expect(page.get_by_role("dialog")).to_have_count(0)
        page.get_by_role("button",name="Add Application",exact=True).click()
        modal=page.get_by_role("dialog");expect(modal).to_be_visible()
        modal.get_by_role("button",name="Save application",exact=True).click()
        expect(modal.get_by_text("Company",exact=False).last).to_be_visible()
        assert not any(m=="POST" for m,_,_,_ in calls)
        modal.get_by_label("Company or organization").fill("Fictional Research Lab")
        modal.get_by_label("Role or position").fill("Research intern")
        modal.get_by_label("Opportunity type").select_option("INTERNSHIP")
        modal.get_by_label("Application deadline (optional)").fill(DAY)
        modal.get_by_role("button",name="Save application",exact=True).click()
        expect(modal).to_have_count(0)
        expect(page.get_by_text("Application saved. No application was submitted.")).to_be_visible()
        base.check(len(records)==3,"validated explicit Add dialog persists one typed application")
        page.get_by_role("button",name="My Applications",exact=True).click()
        page.get_by_role("button",name="Internships",exact=True).click()
        expect(page.get_by_text("Fictional Engineering",exact=False)).to_have_count(0)
        card=page.locator(".tracker-application").filter(has_text="Research intern")
        expect(card).to_be_visible()
        card.get_by_role("button",name="Open application").click()
        page.get_by_role("button",name="Tasks (0)",exact=True).click()
        page.get_by_role("button",name="Add task",exact=True).click()
        page.get_by_label("Task title").fill("Review methodology")
        page.get_by_label("Task due date").fill(DAY)
        page.get_by_role("button",name="Recruitment rounds",exact=True).click()
        page.get_by_role("button",name="Add round",exact=True).click()
        page.get_by_label("Round title").fill("Research interview")
        page.get_by_label("Round type").select_option("TECHNICAL_INTERVIEW")
        page.get_by_label("Round status").select_option("SCHEDULED")
        page.get_by_label("Scheduled date").fill(DAY)
        page.get_by_role("button",name="Offer",exact=True).click()
        page.get_by_role("button",name="Add offer details").click()
        page.get_by_label("Compensation / stipend (as stated)").fill("₹12000/month")
        page.get_by_role("button",name="Save changes",exact=True).click()
        expect(page.get_by_text("Application updated.",exact=True)).to_be_visible()
        item=records[-1]
        assert item["tasks"][0]["title"]=="Review methodology" and item["rounds"][0]["title"]=="Research interview" and item["offer"]["compensation"]=="₹12000/month"
        base.check(item["revision"]==2,"tasks, round and offer saved together with expected revision")
        page.get_by_role("button",name="Back to tracker").click()
        page.get_by_role("button",name="Application Board",exact=True).click()
        board=page.locator(".tracker-column").filter(has_text="Research intern")
        board.get_by_role("combobox",name="Update status for Research intern at Fictional Research Lab").select_option("APPLIED")
        expect(page.get_by_text("Status updated.",exact=True)).to_be_visible()
        assert item["statusHistory"][-1]["to"]=="APPLIED" and item["revision"]==3
        base.check(True,"board status updates same row and records actual transition")
        page.get_by_role("button",name="Calendar",exact=True).click()
        expect(page.get_by_role("heading",name="Calendar",exact=True)).to_be_visible()
        # A due date crossing a month boundary may require next month.
        if page.locator(".tracker-calendar-event").count()==0:page.get_by_role("button",name="Next month").click()
        expect(page.locator(".tracker-calendar-event").filter(has_text="Review methodology")).to_be_visible()
        with page.expect_download() as download:page.get_by_role("button",name="Export calendar").click()
        assert "BEGIN:VCALENDAR" in download.value.path().read_text()
        page.get_by_role("button",name="Offers",exact=True).click()
        expect(page.get_by_text("₹12000/month",exact=True)).to_be_visible()
        page.get_by_role("button",name="Application Insights",exact=True).click()
        expect(page.get_by_role("heading",name="Application Insights",exact=True)).to_be_visible()
        page.get_by_role("button",name="My Applications",exact=True).click()
        card=page.locator(".tracker-application").filter(has_text="Research intern")
        card.get_by_role("button",name="Open application").click()
        page.get_by_label("Role or position").fill("Research intern changed")
        conflict=True
        page.get_by_role("button",name="Save changes",exact=True).click()
        expect(page.get_by_role("alert").filter(has_text="This record changed")).to_be_visible()
        assert item["role"]=="Research intern"
        page.get_by_role("button",name="Refresh record").click()
        page.locator("dialog .career-confirmation-approve").click()
        card=page.locator(".tracker-application").filter(has_text="Research intern")
        card.get_by_role("button",name="Open application").click()
        page.get_by_role("button",name="Archive",exact=True).click()
        expect(page.get_by_text("Application archived.",exact=True)).to_be_visible()
        page.get_by_label("Archive filter").select_option("archived")
        card=page.locator(".tracker-application").filter(has_text="Research intern")
        card.get_by_role("button",name="Open application").click()
        page.get_by_role("button",name="Restore",exact=True).click()
        expect(page.get_by_text("Application restored.",exact=True)).to_be_visible()
        assert item["archived"] is False
        base.check(True,"calendar/offer/insights, conflict recovery and archive/restore use one shared source")
        page.get_by_label("Archive filter").select_option("")
        page.set_viewport_size({"width":390,"height":844})
        page.evaluate("document.documentElement.dataset.careerTheme='dark'")
        expect(page.get_by_role("heading",name="Application Tracker",exact=True)).to_be_visible()
        assert page.evaluate("document.documentElement.scrollWidth <= window.innerWidth + 3")
        base.check(not base.ERRORS and not base.UNEXPECTED,"mobile dark no page overflow, runtime errors or external requests")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Application Tracker: {len(base.PASSES)} browser groups; {len(calls)} strict mocked tracker requests",flush=True)
