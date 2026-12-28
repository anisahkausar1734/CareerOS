"""Regression for direct ATS link hiding the shared header through ancestor scroll."""
import os
from playwright.sync_api import sync_playwright,expect
import uiAuditMatrix as audit
import resumeCenterBrowserSmoke as base
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ["CAREEROS_BROWSER_EXECUTABLE"],args=base.FLAGS,headless=True)
  ctx=browser.new_context(viewport={"width":390,"height":844});ctx.route("**/*",lambda r:audit.respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:audit.errors.append([audit.current,str(e)]))
  audit.current="/resume-center?tab=ats"
  def check_header():
   expect(page.get_by_role("button",name="Back",exact=True)).to_be_visible()
   expect(page.get_by_role("searchbox",name="Search CareerOS features")).to_be_visible()
   values=page.evaluate("""()=>({headerY:document.querySelector('.career-shared-topbar').getBoundingClientRect().top,columnY:document.querySelector('.student-workspace-column').scrollTop,rootY:scrollY,mainY:document.querySelector('#student-workspace-content').scrollTop})""")
   assert abs(values["headerY"])<=1 and values["columnY"]==0 and values["rootY"]==0 and values["mainY"]>0,values
  for width in (390,1440):
   page.set_viewport_size({"width":width,"height":844});page.goto(origin+audit.current,wait_until="networkidle")
   expect(page.locator("#resume-job-description")).to_be_focused(timeout=45000);check_header()
   page.screenshot(path=str(audit.root/f"fixed-ats-{width}.png"))
  page.set_viewport_size({"width":390,"height":844});page.wait_for_timeout(150);check_header()
  assert not audit.errors and not audit.unexpected and not base.UNEXPECTED,(audit.errors,audit.unexpected,base.UNEXPECTED)
  print("PASS actual mobile/desktop ATS direct link, focus and header/back/search visible; only content scrolls",flush=True);browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
