"""Synthetic loopback-only acceptance: existing Tracker ↔ Analyze, explicit requirements persistence.
Run from merged frontend with CAREEROS_BROWSER_EXECUTABLE and optionally --hosted.
No real providers, applicant records, files, or external requests.
"""
import json,os,re,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumeReviewFlowBrowserSmoke as flow
import opportunityUpgradeBrowserSmoke as prior
from applicationTrackerBrowserSmoke import row

ORIGINAL="Mandatory: Python or Java\nMinimum CGPA 8.5 / 10\nLOCAL_ONLY_TRACKED_REQUIREMENTS"
UPDATED="Mandatory: SQL\nLOCAL_ONLY_UPDATED_REQUIREMENTS"
MANUAL="Mandatory: Git\nLOCAL_ONLY_NEW_REQUIREMENTS"
RECORDS=[];WRITES=[];FAIL_ATTACH={"value":False}

def fulfill(route,data,status=200):route.fulfill(status=status,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data))
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))!=origin:
        base.UNEXPECTED.append(req.url);route.abort();return
    if not u.path.startswith("/api/applications"):return prior.respond(route,origin)
    method,path=req.method,u.path
    if method=="GET" and path=="/api/applications/me":fulfill(route,RECORDS);return
    assert req.headers.get("x-csrf-token")=="synthetic-csrf"
    body=req.post_data_json;WRITES.append((method,path,body))
    if method=="POST" and path=="/api/applications":
        assert set(body)=={"company","role","status","listingId","listingUrl","opportunityType","location","source"},body
        assert body["status"]=="SAVED" and body["opportunityType"]=="JOB"
        assert re.fullmatch(r"manual:[a-f0-9]{64}",body["listingId"])
        created={**row("created-"+str(len(RECORDS)),body["company"],body["role"],"SAVED","JOB"),**body,"requirements":None};RECORDS.append(created);fulfill(route,created);return
    if method=="PUT" and path.endswith("/requirements"):
        assert not base.HOSTED and set(body)=={"requirements","expectedRevision"}
        record=next(x for x in RECORDS if x["id"]==path.split("/")[3])
        if FAIL_ATTACH["value"] or record["revision"]!=body["expectedRevision"]:fulfill(route,{},409);return
        record["requirements"]=body["requirements"];record["revision"]+=1;fulfill(route,record);return
    raise AssertionError((method,path))

def request_count(path=None,method=None):return sum((path is None or p==path) and (method is None or m==method) for m,p,_ in WRITES)
def no_disclosure(page,origin):
    assert not base.UNEXPECTED and not base.ERRORS,(base.UNEXPECTED,base.ERRORS)
    assert all("LOCAL_ONLY_" not in q+b for _,_,q,b in prior.CALLS)
    flow.private_state(page,origin)
    assert not any(m=="POST" and p in ("/api/jobs/search","/api/internships/search") for m,p,_,_ in prior.CALLS)
    for m,path,body in WRITES:
        if not (m=="PUT" and path.endswith("/requirements")):assert "LOCAL_ONLY_" not in json.dumps(body)

def open_detail(page,origin):
    page.goto(origin+"/application-tracker",wait_until="domcontentloaded",timeout=90000)
    expect(page.get_by_role("heading",name="Application Tracker",exact=True)).to_be_visible(timeout=45000)
    page.get_by_role("button",name="My Applications",exact=True).click()
    card=page.locator(".tracker-application").filter(has_text="Research intern")
    expect(card).to_be_visible(timeout=30000);card.get_by_role("button",name="Open application",exact=True).click()
    page.get_by_role("button",name="Opportunity requirements",exact=True).click()

def requirements_field(page):return page.get_by_placeholder("Paste the job description, eligibility, responsibilities or placement circular…")
def analyze(page,title):
    page.get_by_role("button",name="Analyze opportunity",exact=True).click()
    card=page.locator("article").filter(has=page.get_by_role("heading",name=title,exact=True)).first
    expect(card).to_be_visible(timeout=30000);return card

def manual_new(page,origin,title,consent=False):
    page.goto(origin+"/jobs?mode=analyze",wait_until="domcontentloaded",timeout=90000)
    expect(page.get_by_role("heading",name="Analyze an Opportunity",exact=True)).to_be_visible(timeout=45000)
    page.get_by_label("Opportunity title",exact=True).fill(title)
    page.get_by_label("Company / organization (optional)",exact=True).fill("Fictional New Lab")
    requirements_field(page).fill(MANUAL)
    card=analyze(page,title)
    opt=card.get_by_role("checkbox",name=re.compile("Also attach my supplied requirements"))
    if base.HOSTED:expect(opt).to_have_count(0)
    else:
        expect(opt).not_to_be_checked()
        if consent:opt.check()
    card.get_by_role("button",name="Save opportunity",exact=True).click()
    expect(card.get_by_text(re.compile("Saved to your tracker"))).to_be_visible(timeout=30000)
    return card

def run(origin):
    RECORDS.append({**row("tracked-1","Fictional Lab","Research intern","SAVED","INTERNSHIP"),"revision":7,"location":"Hyderabad","source":"College circular","requirements":ORIGINAL,"listingUrl":"https://example.test/opportunity","notes":"PRIVATE_TRACKER_NOTE"})
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE",base.CHROMIUM),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900});ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_navigation_timeout(120000);page.set_default_timeout(20000);expect.set_options(timeout=20000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        if not base.HOSTED:
            open_detail(page,origin)
            expect(page.get_by_label("Requirements and eligibility (optional)")).to_have_value(ORIGINAL)
            page.get_by_role("button",name="Analyze saved opportunity",exact=True).click()
            expect(page).to_have_url(origin+"/internships?mode=analyze")
            expect(page.get_by_role("region",name="Imported tracker application")).to_contain_text("Fictional Lab")
            expect(page.get_by_label("Opportunity title",exact=True)).to_have_value("Research intern")
            expect(page.get_by_label("Company / organization (optional)",exact=True)).to_have_value("Fictional Lab")
            expect(page.get_by_label("Location (optional)",exact=True)).to_have_value("Hyderabad")
            expect(requirements_field(page)).to_have_value(ORIGINAL)
            expect(page.get_by_role("combobox",name=re.compile("^Opportunity type"))).to_have_value("")
            expect(page.get_by_role("heading",name="Research intern",exact=True)).to_have_count(0)
            assert WRITES==[];no_disclosure(page,origin)
            base.check(True,"tracker opens existing Analyze workspace with exact user text and metadata only; no role subtype, duplicate or automatic analysis")
            page.get_by_label("Opportunity title",exact=True).fill("Different role")
            changed=analyze(page,"Different role")
            expect(changed.get_by_role("button",name="Update saved requirements",exact=True)).to_have_count(0)
            expect(changed.get_by_role("button",name="Save opportunity",exact=True)).to_have_count(0)
            assert WRITES==[]
            page.get_by_label("Opportunity title",exact=True).fill("Research intern")
            requirements_field(page).fill(UPDATED)
            card=analyze(page,"Research intern")
            update=card.get_by_role("button",name="Update saved requirements",exact=True);expect(update).to_be_disabled()
            card.get_by_role("checkbox",name=re.compile("Save this user-supplied text")).check()
            update.click();expect(card.get_by_text(re.compile("Updated saved requirements"))).to_be_visible()
            assert WRITES==[("PUT","/api/applications/tracked-1/requirements",{"requirements":UPDATED,"expectedRevision":7})]
            assert len(RECORDS)==1 and RECORDS[0]["revision"]==8 and RECORDS[0]["requirements"]==UPDATED and RECORDS[0]["notes"]=="PRIVATE_TRACKER_NOTE"
            base.check(True,"changed identity blocks update; same tracked record explicit consent makes one revision-checked PUT, no duplicate or other field overwrite")
            page.reload(wait_until="domcontentloaded",timeout=90000)
            expect(page.get_by_role("heading",name="Analyze an Opportunity",exact=True)).to_be_visible(timeout=45000)
            expect(page.get_by_role("region",name="Imported tracker application")).to_have_count(0)
            expect(requirements_field(page)).to_have_value("")
            base.check(True,"reload cannot recover one-use transferred listing")
            open_detail(page,origin)
            page.get_by_role("button",name="Refine Resume for this opportunity",exact=True).click()
            expect(page).to_have_url(origin+"/resume-refinement")
            expect(page.get_by_label("Opportunity requirements (optional)",exact=True)).to_have_value(UPDATED)
            expect(page.get_by_label("Company/Organization (optional)",exact=True)).to_have_value("Fictional Lab")
            assert request_count()==1;no_disclosure(page,origin)
            base.check(True,"tracker refinement reuses private context, no new write, no automatic private document selection")
        before=len(WRITES);manual_new(page,origin,"Default metadata role")
        assert len(WRITES)==before+1 and WRITES[-1][0]=="POST"
        assert RECORDS[-1]["requirements"] is None
        base.check(True,"ordinary manual Save remains metadata-only without opting in; hosted also cannot attach text")
        if not base.HOSTED:
            before=len(WRITES);manual_new(page,origin,"Consented requirements role",consent=True)
            assert len(WRITES)==before+2 and WRITES[-2][0]=="POST" and WRITES[-1]==("PUT","/api/applications/"+RECORDS[-1]["id"]+"/requirements",{"requirements":MANUAL,"expectedRevision":1})
            assert RECORDS[-1]["requirements"]==MANUAL
            base.check(True,"new explicit opt-in attaches only supplied text after actual metadata create response ID/revision")
            FAIL_ATTACH["value"]=True;before=len(WRITES)
            card=manual_new(page,origin,"Attachment conflict role",consent=True)
            expect(card.get_by_text(re.compile("requirements could not be attached"))).to_be_visible()
            expect(card.get_by_role("button",name="Save opportunity",exact=True)).to_be_disabled()
            assert len(WRITES)==before+2 and RECORDS[-1]["requirements"] is None
            base.check(True,"partial attach failure reports metadata saved and text unsaved, blocks duplicate save")
        else:assert request_count(method="PUT")==0
        no_disclosure(page,origin);browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Tracked opportunity flow {'hosted' if base.HOSTED else 'Vite'}: {len(base.PASSES)} groups; {len(WRITES)} synthetic tracker writes",flush=True)
