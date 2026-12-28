"""Regression for observed parent-scroll overflow in opportunity analyzer and populated tracker."""
import sys,os
from playwright.sync_api import sync_playwright,expect
import uiAuditMatrix as audit
import resumeCenterBrowserSmoke as base
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ["CAREEROS_BROWSER_EXECUTABLE"],args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":320,"height":844});ctx.route("**/*",lambda r:audit.respond(r,origin));page=ctx.new_page()
  page.on("pageerror",lambda e:audit.errors.append([audit.current,str(e)]))
  main=page.locator("#student-workspace-content")
  def fit(label):
   sizes=main.evaluate("(e)=>[e.scrollWidth,e.clientWidth]")
   assert sizes[0]<=sizes[1]+2,(label,sizes)
  for route in ["/jobs?mode=analyze","/internships?mode=analyze","/application-tracker"]:
   audit.current=route;page.goto(origin+route,wait_until="networkidle",timeout=90000)
   expect(page.locator("h1").first).to_be_visible(timeout=45000)
   for theme in ("light","dark"):
    page.evaluate("s=>document.documentElement.dataset.careerTheme=s",theme)
    for width in (320,360,390,768,1024,1440):
     page.set_viewport_size({"width":width,"height":844});page.wait_for_timeout(80);fit((route,theme,width))
   page.set_viewport_size({"width":320,"height":844})
   if "analyze" in route:
    expect(page.get_by_label("Opportunity title")).to_be_visible();expect(page.get_by_role("button",name="Analyze opportunity",exact=True)).to_be_visible()
    assert page.get_by_label("Opportunity title").bounding_box()["x"]+page.get_by_label("Opportunity title").bounding_box()["width"]<=322
   else:
    expect(page.get_by_role("button",name="Add Application",exact=True)).to_be_visible()
    for tab in ("My Applications","Application Board","Calendar","Offers","Application Insights","Dashboard"):
     page.get_by_role("navigation",name="Application Tracker views").get_by_role("button",name=tab,exact=True).click();page.wait_for_timeout(100);fit(tab)
   page.evaluate("document.documentElement.dataset.careerTheme='dark'");page.screenshot(path=str(audit.root/("fixed-"+route.strip("/").replace("?","_").replace("=","-")+".png")))
   print("PASS",route,flush=True)
  assert not audit.errors and not audit.unexpected and not base.UNEXPECTED,(audit.errors,audit.unexpected,base.UNEXPECTED)
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
