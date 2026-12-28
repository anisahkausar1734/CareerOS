"""Synthetic browser of private help log, no delivery or external provider."""
import json, os, urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
URL="/api/help-feedback/me";ID="2026-12-28T00:00:00Z";views={};calls=[];conflict=False

def respond(route,origin):
 global conflict
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
 if path=="/api/notifications/me" and not base.HOSTED:
  if method!="GET":raise AssertionError("Unexpected notification mutation")
  data={"revision":0,"observedAt":ID,"today":"2026-12-28","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False};return route.fulfill(status=200,content_type="application/json",body=json.dumps(data))
 if not path.startswith(URL):return base.response(route,origin)
 assert not base.HOSTED and (method=="GET" or req.headers.get("x-csrf-token")=="synthetic-csrf")
 view=views.setdefault(base.STATE['account']['email'],{"revision":0,"entries":[]});body=json.loads(req.post_data or "null");calls.append((method,path,body))
 code=200
 if method=="POST":
  assert set(body)=={"expectedRevision","operationId","category","feature","title","description","steps","expectedBehavior","actualBehavior","frequency","rating","feedbackReason","technicalMetadata"}; assert body["expectedRevision"]==view["revision"]
  if conflict:conflict=False;code=409
  else:
   data={k:v for k,v in body.items() if k not in ("expectedRevision","operationId")};data.update(id=body['operationId'],createdAt=ID,updatedAt=ID,status="OPEN",followUps=[]);data['technicalMetadata']={"feature":body['feature'],"version":"help-log-v1"} if body['technicalMetadata'] else None
   view['entries'].append(data);view['revision']+=1
 elif method=="PUT":
  assert body['expectedRevision']==view['revision'];entry=next(x for x in view['entries'] if x['id']==path.split('/')[-1]);
  if body['closed'] is not None:entry['status']='CLOSED' if body['closed'] else 'OPEN'
  if body['followUp']:entry['followUps'].append({'text':body['followUp'],'at':ID})
  view['revision']+=1
 elif method=="DELETE":
  assert urllib.parse.parse_qs(u.query)['expectedRevision']==[str(view['revision'])];view['entries']=[x for x in view['entries'] if x['id']!=path.split('/')[-1]];view['revision']+=1
 elif method!="GET":raise AssertionError(method)
 route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(view if code==200 else {}))

def run(origin):
 global conflict
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900},permissions=["clipboard-read","clipboard-write"]);ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
  page.goto(origin+"/help-feedback",wait_until="domcontentloaded",timeout=90000);expect(page.get_by_role("heading",name="Help & Feedback")).to_be_visible(timeout=45000)
  nav=page.get_by_role("navigation",name="CareerOS navigation");expect(nav.get_by_role("link",name="Help & Feedback",exact=True)).to_be_visible();assert nav.get_by_role("link").all_text_contents().index("Help & Feedback") < nav.get_by_role("link").all_text_contents().index("Settings")
  page.get_by_label("Search help articles").fill("ATS");expect(page.get_by_text("Does CareerOS guarantee ATS compatibility?",exact=True)).to_be_visible();page.get_by_text("Does CareerOS guarantee ATS compatibility?",exact=True).click();expect(page.get_by_text("No. It can report supported text extraction",exact=False)).to_be_visible();page.get_by_label("Search help articles").fill("no-such-term");expect(page.get_by_text("No matching help articles.",exact=False)).to_be_visible();page.get_by_label("Search help articles").fill("")
  assert not calls;base.check(True,"actual searchable FAQ, exact supported route and no private log reads until chosen")
  page.get_by_role("button",name="Report a Bug",exact=False).click();expect(page.get_by_role("heading",name="Report a bug",exact=True)).to_be_visible()
  if base.HOSTED:
   expect(page.get_by_text("Closed pilot: private feedback saving",exact=False)).to_be_visible();expect(page.get_by_role("button",name="Save private report")).to_have_count(0);assert not calls
  else:
   page.get_by_label("Affected feature").select_option("RESUME_CENTER");page.get_by_label("Title",exact=True).fill("Fictional Resume issue");page.get_by_label("Describe the issue",exact=True).fill("Fictional error in a private synthetic form.");page.get_by_label("Steps to reproduce (optional)").fill("Open fictional form");page.get_by_label("Include reviewed technical metadata").check();expect(page.get_by_text("help-log-v1",exact=True)).to_be_visible()
   conflict=True;page.get_by_role("button",name="Save private report").click();expect(page.get_by_role("alert")).to_contain_text("Another session changed");expect(page.get_by_label("Title",exact=True)).to_have_value("Fictional Resume issue");page.get_by_role("button",name="Save private report").click();expect(page.get_by_role("status").filter(has_text="Saved privately")).to_be_visible();assert calls[-1][2]['operationId']==calls[-2][2]['operationId'];assert "Fictional Resume issue" in views[base.STATE['account']['email']]['entries'][0]['title']
   page.get_by_text("Fictional Resume issue",exact=True).click();page.get_by_label("Add follow-up (optional)").fill("Fictional follow-up");page.get_by_role("button",name="Save follow-up").click();expect(page.get_by_text("Fictional follow-up",exact=True)).to_be_visible();page.get_by_role("button",name="Copy report").click();expect(page.get_by_text("Copied your report",exact=False)).to_be_visible();assert "not delivered" in page.evaluate("navigator.clipboard.readText()")
   page.get_by_role("button",name="Close private record").click();expect(page.get_by_role("button",name="Reopen private record")).to_be_visible();page.get_by_role("button",name="Reopen private record").click();expect(page.get_by_role("button",name="Close private record")).to_be_visible()
   page.reload(wait_until="domcontentloaded",timeout=90000);expect(page.get_by_role("heading",name="Help & Feedback")).to_be_visible(timeout=45000);page.get_by_role("button",name="My Support Requests",exact=False).click();expect(page.get_by_text("Fictional Resume issue",exact=True)).to_be_visible(timeout=15000);page.get_by_text("Fictional Resume issue",exact=True).click();page.get_by_role("button",name="Delete",exact=True).click();expect(page.get_by_text("No private reports match this view.")).to_be_visible()
   assert not views[base.STATE['account']['email']]['entries'];base.check(True,"explicit private metadata, stable retry, persisted synthetic reload, follow-up/close/reopen/copy/delete")
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'");assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  base.check(True,"mobile charcoal and hosted gate; no third-party requests")
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print("Help and Feedback: "+str(len(base.PASSES))+" browser groups")
