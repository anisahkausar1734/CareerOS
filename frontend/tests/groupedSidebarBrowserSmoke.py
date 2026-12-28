"""Synthetic actual shared sidebar: grouped nav, fixed footer, desktop/mobile."""
import os,json,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
def route(r,origin):
 path=urllib.parse.urlsplit(r.request.url).path
 if path=="/api/professional-records/me" and not base.HOSTED:return r.fulfill(status=200,content_type="application/json",body=json.dumps({"revision":0,"entries":[]}))
 return base.response(r,origin)
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1440,"height":650});ctx.route("**/*",lambda r:route(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
  page.goto(origin+"/profile",wait_until="domcontentloaded")
  nav=page.get_by_role("navigation",name="CareerOS navigation");expect(nav).to_be_visible(timeout=45000)
  expected=[("Workspace",["Home","Career Copilot"]),("Discover & Plan",["Career Explorer","Career Roadmap","Skill Gap Analysis","Learning Resources"]),("Build & Prepare",["Project Intelligence","Resume Centre","Resume Refinement","Interview & Placement Prep"]),("Opportunities",["Job Opportunities","Internship Opportunities","Application Tracker"]),("Your Journey",["Career Progress","My Profile"])]
  for group,labels in expected:
   g=nav.get_by_role("region",name=group,exact=True);expect(g.get_by_role("link")).to_have_text(labels)
  footer=nav.locator(".career-sidebar-footer");expect(footer.get_by_role("link")).to_have_text(["Help & Feedback","Settings"]);expect(footer.get_by_role("link",name="Settings",exact=True)).to_have_attribute("href","/settings")
  expect(nav.get_by_role("link",name="My Profile",exact=True)).to_have_attribute("aria-current","page")
  expect(nav.get_by_text("Chat Now")).to_have_count(0)
  scroll=nav.locator(".career-sidebar-scroll");main=page.locator("#student-workspace-content")
  assert scroll.evaluate("(e)=>e.scrollHeight>e.clientHeight") and main.evaluate("(e)=>e.scrollHeight>e.clientHeight")
  footer_y=footer.bounding_box()["y"];brand_y=nav.locator(".career-sidebar-brand").bounding_box()["y"]
  scroll.evaluate("(e)=>e.scrollTop=180");page.wait_for_timeout(100);saved=scroll.evaluate("(e)=>e.scrollTop")
  assert saved>0 and abs(footer.bounding_box()["y"]-footer_y)<1 and abs(nav.locator(".career-sidebar-brand").bounding_box()["y"]-brand_y)<1
  main.evaluate("(e)=>e.scrollTop=150");assert scroll.evaluate("(e)=>e.scrollTop")==saved
  assert page.evaluate("window.scrollY")==0
  page.get_by_role("button",name="Collapse sidebar",exact=True).click();expect(nav).not_to_be_visible()
  page.get_by_role("button",name="Expand sidebar",exact=True).click();expect(nav).to_be_visible();assert scroll.evaluate("(e)=>e.scrollTop")==saved
  if os.environ.get("CAREEROS_SIDEBAR_SCREENSHOT_PREFIX"):
   page.screenshot(path=os.environ["CAREEROS_SIDEBAR_SCREENSHOT_PREFIX"]+"-light.png")
   page.evaluate("document.documentElement.dataset.careerTheme='dark'");page.screenshot(path=os.environ["CAREEROS_SIDEBAR_SCREENSHOT_PREFIX"]+"-dark.png")
  base.check(True,"actual ordered groups, active path, fixed logo/footer, independent scroll, desktop collapse and restoration")
  nav.get_by_role("link",name="Resume Centre",exact=True).click();expect(page).to_have_url(origin+"/resume-center",timeout=45000)
  expect(page.get_by_role("heading",name="Resume Portfolio",exact=True)).to_be_visible(timeout=45000)
  expect(nav.get_by_role("link",name="Resume Centre",exact=True)).to_have_attribute("aria-current","page")
  page.set_viewport_size({"width":390,"height":844});expect(nav).not_to_be_visible()
  toggle=page.get_by_role("button",name="Expand sidebar",exact=True);toggle.click();drawer=page.get_by_role("dialog",name="CareerOS menu");expect(drawer).to_be_visible()
  expect(page.get_by_role("button",name="Close sidebar",exact=True)).to_be_focused()
  page.keyboard.press("Shift+Tab");assert drawer.evaluate("(e)=>e.contains(document.activeElement)")
  page.keyboard.press("Escape");expect(drawer).to_have_count(0);expect(toggle).to_be_focused()
  toggle.click();page.evaluate("document.documentElement.dataset.careerTheme='dark'");expect(footer).to_be_visible()
  if os.environ.get("CAREEROS_SIDEBAR_SCREENSHOT_PREFIX"):page.screenshot(path=os.environ["CAREEROS_SIDEBAR_SCREENSHOT_PREFIX"]+"-mobile.png")
  nav.get_by_role("link",name="My Profile",exact=True).click();expect(page).to_have_url(origin+"/profile",timeout=45000);expect(drawer).to_have_count(0)
  assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  base.check(True,"real resume/profile navigation, mobile drawer keyboard and fixed controls, dark no external requests")
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Grouped sidebar: {len(base.PASSES)} groups",flush=True)
