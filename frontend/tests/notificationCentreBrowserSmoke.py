"""Actual shared header + Notifications route; fictional loopback-only source and CAS state."""
import os,json,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
endpoint="/api/notifications/me"
prefs={"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"}
def fixture(id,category,title,due,path,recordId=None,occurred=None):
 return {"id":id*64,"category":category,"kind":{"APPLICATIONS":"APPLICATION_DEADLINE","GUIDED_PLANS":"GUIDED_TASK","PROGRESS":"PROGRESS_SAVED"}[category],"title":title,"message":"Student-recorded date: "+due if due else "Recorded activity completed or saved in CareerOS.","priority":"HIGH" if category=="APPLICATIONS" else "NORMAL","dueDate":due,"occurredAt":occurred,"path":path,"recordId":recordId,"read":False,"archived":False}
entries=[fixture("a","APPLICATIONS","Application deadline","2026-12-29","/application-tracker","app-123"),fixture("b","GUIDED_PLANS","Guided plan task","2026-12-28","/copilot?tab=guidance"),fixture("c","PROGRESS","Career progress snapshot saved",None,"/progress",occurred="2026-12-28T11:30:00Z")]
state={"revision":0,"preferences":prefs.copy(),"entries":entries,"unavailableCategories":[],"truncated":False};calls=[];conflict=False
def view():return dict(state,observedAt="2026-12-28T12:00:00Z",today="2026-12-28",timeZone=state["preferences"]["timeZone"],unreadCount=sum(not e["read"] and not e["archived"] for e in state["entries"]))
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url)
 if u.path=="/api/applications/me":return route.fulfill(status=200,content_type="application/json",body=json.dumps([]))
 if u.path!=endpoint:return base.response(route,origin)
 global conflict
 assert not base.HOSTED;method=req.method;body=json.loads(req.post_data or "null");calls.append((method,body));status=200
 if method=="PUT":
  assert req.headers.get("x-csrf-token")=="synthetic-csrf"
  assert set(body)=={"expectedRevision","action","ids","preferences"}
  if conflict:conflict=False;state["revision"]+=1;status=409
  elif body["expectedRevision"]!=state["revision"]:status=409
  else:
   act=body["action"];ids=body["ids"];ps=body["preferences"]
   if act=="SET_PREFERENCES":state["preferences"]=ps
   else:
    assert ps is None
    if act=="DELETE":state["entries"]=[e for e in state["entries"] if e["id"] not in ids]
    else:
     for e in state["entries"]:
      if e["id"] not in ids and not (act=="READ_ALL" and not e["archived"]):continue
      if act in ["READ","READ_ALL","UNREAD"]:e["read"]=act!="UNREAD"
      elif act in ["ARCHIVE","RESTORE"]:e["archived"]=act=="ARCHIVE"
   state["revision"]+=1
 else:assert method=="GET"
 route.fulfill(status=status,content_type="application/json",body=json.dumps(view() if status==200 else {}))
def run(origin):
 global conflict
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
  page.goto(origin+"/notifications",wait_until="domcontentloaded");expect(page.get_by_role("heading",name="Notification Centre",exact=True)).to_be_visible(timeout=45000)
  bell=page.get_by_role("button",name="Notifications",exact=False).first
  if base.HOSTED:
   expect(page.get_by_text("Private notifications are unavailable",exact=False)).to_be_visible();bell.click();expect(page.get_by_role("region",name="Notification dropdown").get_by_text("Private notifications are unavailable",exact=False)).to_be_visible();assert not calls
   base.check(True,"closed hosted centre and dropdown have zero private notification API requests")
  else:
   expect(page.get_by_role("button",name="Notifications, 3 unread",exact=True)).to_be_visible(timeout=45000);bell.click()
   dropdown=page.get_by_role("region",name="Notification dropdown");expect(dropdown.get_by_text("3 unread",exact=True)).to_be_visible(timeout=45000)
   expect(dropdown.get_by_role("button",name="Application deadline",exact=True)).to_be_visible();page.keyboard.press("Escape");expect(dropdown).to_have_count(0);expect(bell).to_be_focused()
   page.get_by_role("button",name="Mark all as read",exact=True).click();expect(page.get_by_text("0 unread ·",exact=False)).to_be_visible(timeout=45000)
   page.get_by_role("group",name="Filter notification status").get_by_role("button",name="Unread",exact=True).click();expect(page.get_by_text("No notifications match",exact=False)).to_be_visible()
   page.get_by_role("group",name="Filter notification status").get_by_role("button",name="All",exact=True).click()
   page.get_by_label("Search notifications").fill("Guided");expect(page.get_by_role("button",name="Application deadline",exact=True)).to_have_count(0)
   row=page.locator(".notification-row").first;row.get_by_role("button",name="Mark unread").click();expect(page.get_by_text("1 unread ·",exact=False)).to_be_visible()
   row.get_by_role("button",name="Archive",exact=True).click();expect(page.get_by_text("No notifications match",exact=False)).to_be_visible()
   page.get_by_role("group",name="Filter notification status").get_by_role("button",name="Archived",exact=True).click();expect(row).to_be_visible();row.get_by_role("button",name="Restore",exact=True).click()
   page.get_by_role("group",name="Filter notification status").get_by_role("button",name="All",exact=True).click();row.get_by_role("button",name="Delete",exact=True).click();expect(page.get_by_text("No notifications match",exact=False)).to_be_visible()
   base.check(True,"shared bell count, keyboard dismissal, read/unread/search/archive/restore/delete explicit CAS")
   page.get_by_label("Search notifications").fill("");page.get_by_role("button",name="Preferences",exact=True).click()
   page.get_by_label("Reminder lead time").select_option("7");page.get_by_label("Time zone (IANA)").fill("UTC");page.get_by_role("button",name="Save preferences").click();expect(page.get_by_role("heading",name="Your notifications",exact=True)).to_be_visible(timeout=45000)
   assert state["preferences"]["leadDays"]==7 and state["preferences"]["timeZone"]=="UTC"
   conflict=True;page.locator(".notification-row").first.get_by_role("button",name="Mark unread").click();expect(page.get_by_role("alert")).to_contain_text("Notifications changed elsewhere")
   page.get_by_role("button",name="Retry",exact=True).click();expect(page.get_by_role("button",name="Application deadline",exact=True)).to_be_visible(timeout=45000)
   row=page.locator(".notification-row").filter(has=page.get_by_role("button",name="Application deadline",exact=True))
   row.get_by_role("button",name="Open source").click();expect(page).to_have_url(origin+"/application-tracker?application=app-123",timeout=45000)
   page.goto(origin+"/notifications",wait_until="domcontentloaded");expect(page.get_by_text("UTC",exact=False)).to_be_visible(timeout=45000)
   state["truncated"]=True;state["unavailableCategories"]=["INTERVIEW"];page.get_by_role("button",name="Refresh",exact=True).click();expect(page.get_by_text("Counts may be incomplete.",exact=False)).to_be_visible(timeout=45000);expect(page.get_by_role("button",name="Mark shown as read",exact=True)).to_be_visible()
   base.check(True,"actual preference persistence, revision conflict recovery, exact private tracker navigation and incomplete source honesty")
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
  if not page.get_by_role("region",name="Notification dropdown").is_visible():bell.click()
  dropdown=page.get_by_role("region",name="Notification dropdown");expect(dropdown).to_be_visible();assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  base.check(True,"responsive mobile dark, no external request")
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Notifications: {len(base.PASSES)} browser groups",flush=True)
