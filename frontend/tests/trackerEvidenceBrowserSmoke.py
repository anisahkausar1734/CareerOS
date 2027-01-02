"""Synthetic tracker evidence acceptance. All API requests intercepted, no real documents/accounts.
Run from frontend: python tests/trackerEvidenceBrowserSmoke.py [--hosted].
"""
import json, os, urllib.parse
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import applicationTrackerBrowserSmoke as tracker

PDF=b"%PDF-1.4\n% synthetic exact selected file\n%%EOF\n"
PRIMARY={"sourceType":"PRIMARY","recordId":None,"fileName":"fictional-primary.pdf","uploadedAt":"2026-12-26T12:00:00"}
EXTRA={"sourceType":"PORTFOLIO","recordId":"f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb","fileName":"fictional-research.pdf","uploadedAt":"2026-12-27T09:00:00"}
CHOICES=[dict(PRIMARY,versionToken="a"*64),dict(EXTRA,versionToken="b"*64)]
STATE={"selected":None,"submitted":None,"available":{"PRIMARY":True,"PORTFOLIO":True},"stale":False}
calls=[]
record=tracker.row("fictional-evidence","Fictional Lab","Research intern","APPLIED","INTERNSHIP")

def fulfill(route,status,data):
    route.fulfill(status=status,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data))

def respond(route,origin):
    req=route.request; u=urllib.parse.urlsplit(req.url); path=u.path;method=req.method
    if path.startswith("/api/applications/"+record["id"]+"/"):
        assert req.url.startswith(origin+"/")
        kind=path.split("/")[4]
        if kind in {"resume-association","requirements"}:
            assert not base.HOSTED,"Hosted must not call private evidence endpoints"
            body=json.loads(req.post_data or "null")
            query=urllib.parse.parse_qs(u.query)
            calls.append((method,path,body,query))
            if method!="GET":
                assert req.headers.get("x-csrf-token")=="synthetic-csrf"
                assert body["expectedRevision"]==record["revision"]
            if kind=="requirements" and method=="PUT":
                assert set(body)=={"expectedRevision","requirements"}
                record["requirements"]=body["requirements"];record["revision"]+=1;return fulfill(route,200,record)
            if path.endswith("/file"):
                slot=query["slot"][0].lower()
                assert int(query["expectedRevision"][0])==record["revision"]
                ref=STATE[slot]
                if not ref or not STATE["available"][ref["sourceType"]]:return fulfill(route,409,{})
                route.fulfill(status=200,content_type="application/pdf",body=PDF,headers={"Cache-Control":"no-store"});return
            if method=="GET":
                selected,submitted=STATE["selected"],STATE["submitted"]
                return fulfill(route,200,{"revision":record["revision"]-1 if STATE["stale"] else record["revision"],"selected":selected,"submitted":submitted,"selectedAvailable":bool(selected and STATE["available"][selected["sourceType"]]),"submittedAvailable":bool(submitted and STATE["available"][submitted["sourceType"]]),"choices":[c for c in CHOICES if STATE["available"][c["sourceType"]]]})
            if method=="PUT":
                action=body["action"]
                if action=="SELECT":
                    choice=next(c for c in CHOICES if c["versionToken"]==body["versionToken"] and c["sourceType"]==body["sourceType"] and c["recordId"]==body["recordId"])
                    assert set(body)=={"expectedRevision","action","sourceType","recordId","versionToken"}
                    STATE["selected"]={k:v for k,v in choice.items() if k!="versionToken"}
                else:
                    assert set(body)=={"expectedRevision","action"}
                    if action=="CLEAR_SELECTION":STATE["selected"]=None
                    elif action=="CLEAR_SUBMITTED":STATE["submitted"]=None
                    elif action in {"CONFIRM_SUBMITTED","REPLACE_SUBMITTED"}:
                        assert STATE["selected"] and STATE["available"][STATE["selected"]["sourceType"]]
                        assert bool(STATE["submitted"])==(action=="REPLACE_SUBMITTED")
                        STATE["submitted"]=dict(STATE["selected"],submittedConfirmedAt="2026-12-27T11:00:00Z")
                    else:raise AssertionError(action)
                record["revision"]+=1
                return fulfill(route,200,record)
    return tracker.respond(route,origin)

def run(origin):
    tracker.records[:]=[record]
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900},accept_downloads=True)
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.on("dialog",lambda dialog:dialog.accept())
        page.goto(origin+"/application-tracker",wait_until="domcontentloaded",timeout=90000)
        expect(page.get_by_role("heading",name="Your Priorities",exact=True)).to_be_visible(timeout=45000)
        page.get_by_role("button",name="My Applications",exact=True).click()
        page.get_by_role("button",name="Open application",exact=True).click()
        page.get_by_role("button",name="Opportunity requirements",exact=True).click()
        if base.HOSTED:
            expect(page.get_by_text("Private requirement text and context transfer are disabled",exact=False)).to_be_visible()
            page.get_by_role("button",name="Resume & documents",exact=True).click()
            expect(page.get_by_text("Private document association and download are disabled",exact=False)).to_be_visible()
            assert not calls
            base.check(True,"closed hosted never loads private requirements or Resume reference endpoints")
        else:
            page.get_by_label("Requirements and eligibility (optional)").fill("Known requirement: Python")
            expect(page.get_by_role("button",name="Analyze saved opportunity")).to_be_disabled()
            page.get_by_role("button",name="Save requirements",exact=True).click()
            expect(page.get_by_text("Opportunity requirements saved privately.",exact=True)).to_be_visible()
            expect(page.get_by_label("Requirements and eligibility (optional)")).to_have_value("Known requirement: Python")
            assert record["requirements"]=="Known requirement: Python" and record["revision"]==2
            base.check(True,"explicit dedicated requirements save preserves selected tab and exact revision")
            page.get_by_role("button",name="Resume & documents",exact=True).click()
            chooser=page.get_by_label("Choose a saved Resume")
            expect(chooser).to_be_visible(timeout=45000)
            chooser.select_option("a"*64)
            page.get_by_role("button",name="Select for preparation").click()
            submitted=page.locator(".tracker-resume-reference").filter(has_text="Submitted Resume reference")
            selected=page.locator(".tracker-resume-reference").filter(has_text="Selected Resume")
            expect(selected.get_by_text("fictional-primary.pdf",exact=True)).to_be_visible(timeout=45000)
            expect(submitted.get_by_text("No submitted Resume version recorded.")).to_be_visible()
            page.get_by_role("button",name="Confirm selected version was submitted").click()
            page.locator("dialog .career-confirmation-approve").click()
            expect(submitted.get_by_text("fictional-primary.pdf",exact=True)).to_be_visible(timeout=45000)
            chooser.select_option("b"*64)
            page.get_by_role("button",name="Select for preparation").click()
            expect(selected.get_by_text("fictional-research.pdf",exact=True)).to_be_visible(timeout=45000)
            expect(submitted.get_by_text("fictional-primary.pdf",exact=True)).to_be_visible()
            with page.expect_download() as download:submitted.get_by_role("button",name="Download exact version").click()
            assert download.value.path().read_bytes()==PDF
            assert record["status"]=="APPLIED"
            base.check(True,"preparation and submitted references independent; deliberate exact download; no status change")
            STATE["available"]["PRIMARY"]=False
            page.get_by_role("button",name="Refresh Resume availability").click()
            expect(submitted.get_by_text("Exact file unavailable")).to_be_visible()
            expect(submitted.get_by_role("button",name="Download exact version")).to_be_disabled()
            page.get_by_role("button",name="Record updated submitted version").click()
            page.locator("dialog .career-confirmation-approve").click()
            expect(submitted.get_by_text("fictional-research.pdf",exact=True)).to_be_visible(timeout=45000)
            selected.get_by_role("button",name="Clear selection").click()
            expect(selected.get_by_text("No Resume selected for preparation.")).to_be_visible(timeout=45000)
            expect(submitted.get_by_text("fictional-research.pdf",exact=True)).to_be_visible()
            STATE["stale"]=True
            page.get_by_role("button",name="Refresh Resume availability").click()
            expect(page.get_by_role("alert").filter(has_text="This application changed")).to_be_visible()
            expect(page.get_by_role("button",name="Select for preparation")).to_have_count(0)
            base.check(True,"changed/deleted source disabled; explicit replacement/clear; stale revision fails closed")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Tracker evidence: {len(base.PASSES)} browser groups; {len(calls)} intercepted private requests")
