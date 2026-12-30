"""Fictional initial profile and Home greeting, including mobile touch and browser refresh.
All responses are intercepted same-origin fixtures. No real registration, records, or provider calls.
"""
import os,json,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import uiAuditMatrix as matrix
ACCOUNT=dict(base.ACCOUNT,email="fictional-intro@example.test",fullName="Student")
state={"profile":None};writes=[];errors=[]
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path
 if f"{u.scheme}://{u.netloc}"!=origin:
  matrix.unexpected.append(["outside",req.url]);return route.abort()
 if path=="/api/auth/me":return matrix.fulfill(route,ACCOUNT)
 if path=="/api/auth/csrf":return matrix.fulfill(route,{"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"})
 if path.startswith("/api/student-profile"):
  if req.method=="GET":return matrix.fulfill(route,state["profile"] or {},200 if state["profile"] else 404)
  if req.method in ("POST","PUT"):
   assert req.headers.get("x-csrf-token")=="synthetic-csrf"
   incoming=req.post_data_json;assert incoming["email"]==ACCOUNT["email"]
   assert incoming["fullName"].strip()
   writes.append((req.method,incoming));state["profile"]={**incoming,"id":"fictional-profile","hasResume":False}
   return matrix.fulfill(route,state["profile"])
 return matrix.respond(route,origin)
def run(origin):
 matrix.scenario="empty"
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE",base.CHROMIUM),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":390,"height":844},is_mobile=True,has_touch=True,device_scale_factor=2,reduced_motion="reduce",color_scheme="dark")
  ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:errors.append(str(e)))
  def visit(path):
   matrix.current=path;page.goto(origin+path,wait_until="domcontentloaded",timeout=60000)
  def name():
   field=page.locator("#plan-fullName");expect(field).to_be_visible(timeout=45000);return field
  def greeting(value):
   expect(page.get_by_role("heading",name=value,exact=True)).to_be_visible(timeout=45000)
  visit("/profile-setup")
  field=name();expect(field).to_have_value("");expect(field).to_have_attribute("required","")
  start=page.get_by_role("button",name="Start my plan",exact=True);start.tap()
  expect(page.get_by_text("Display name is required.",exact=True)).to_be_visible();assert not writes
  field.fill("1234");start.tap();expect(page.get_by_text("Display name must contain at least one letter.",exact=True)).to_be_visible();assert not writes
  field.fill("Felix Example");start.tap();expect(page).to_have_url(origin+"/dashboard");greeting("Welcome, Felix.")
  assert len(writes)==1 and writes[0][0]=="POST" and writes[0][1]["fullName"]=="Felix Example"
  base.check(True,"fresh fallback name blank and required, invalid name blocked, first local Home shows Welcome")
  expect(page.locator("a.home-current-goal")).to_have_attribute("href","/profile/edit");page.locator("a.home-current-goal").tap();expect(page).to_have_url(origin+"/profile/edit");expect(name()).to_have_value("Felix Example")
  page.get_by_role("link",name="Cancel",exact=True).tap();expect(page).to_have_url(origin+"/dashboard");greeting("Welcome back, Felix.")
  expect(page.locator("a.home-current-goal")).to_have_attribute("href","/profile/edit");page.locator("a.home-current-goal").tap();name().fill("Felix Revised");page.get_by_role("button",name="Save changes",exact=True).tap()
  expect(page).to_have_url(origin+"/dashboard");greeting("Welcome back, Felix.")
  assert [m for m,_ in writes]==["POST","PUT"]
  page.reload(wait_until="domcontentloaded");greeting("Welcome back, Felix.")
  base.check(True,"SPA revisit, edit save and browser refresh all use Welcome back; no permanent first-visit marker")
  # A real account name is preserved on first setup; current saved profile name wins in Edit.
  ACCOUNT["fullName"]="Fictional Existing Name";state["profile"]=None
  visit("/profile-setup");expect(name()).to_have_value("Fictional Existing Name")
  ACCOUNT["fullName"]="Student";state["profile"]={**writes[-1][1],"fullName":"Student","id":"fictional-profile","hasResume":False}
  visit("/profile-setup");expect(page).to_have_url(origin+"/profile/edit");expect(name()).to_have_value("Student")
  assert len(writes)==2
  base.check(True,"intentional existing account name and deliberately stored Student profile name preserved")
  # Initial setup may go to an optional evidence page first. Only the first Home arrival uses Welcome.
  state["profile"]=None;visit("/profile-setup");name().fill("Avery Example")
  page.get_by_role("button",name="Save profile & open Project Intelligence",exact=True).tap();expect(page).to_have_url(origin+"/projects")
  expect(page.get_by_role("heading",name="Project Intelligence",exact=True)).to_be_visible()
  page.get_by_role("button",name="Expand sidebar",exact=True).tap()
  page.get_by_role("dialog",name="CareerOS menu").get_by_role("link",name="Home",exact=True).tap()
  expect(page).to_have_url(origin+"/dashboard");greeting("Welcome, Avery.")
  page.reload(wait_until="domcontentloaded");greeting("Welcome back, Avery.")
  assert [m for m,_ in writes]==["POST","PUT","POST"]
  assert not errors and not matrix.errors and not matrix.unexpected and not base.UNEXPECTED,(errors,matrix.errors,matrix.unexpected,base.UNEXPECTED)
  base.check(True,"first Home after evidence navigation is welcomed; only three explicit private-mock writes")
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
