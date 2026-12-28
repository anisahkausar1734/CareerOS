"""Measured flat-background text contrast for specifically corrected Home and login styles."""
import os
from playwright.sync_api import sync_playwright
import uiAuditMatrix as audit
import resumeCenterBrowserSmoke as base
from uiAuditAccessibilityProbe import PROBE
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ["CAREEROS_BROWSER_EXECUTABLE"],args=base.FLAGS,headless=True)
  ctx=browser.new_context(viewport={"width":1440,"height":844});ctx.route("**/*",lambda r:audit.respond(r,origin));page=ctx.new_page()
  for path in ("/","/dashboard"):
   audit.current=path;page.goto(origin+path,wait_until="networkidle");page.evaluate("document.documentElement.dataset.careerTheme='light'")
   results=page.evaluate(PROBE);print(path,results,flush=True)
   if path=="/":assert not any(x["placeholder"] in ("Enter your email","Enter your password") for x in results["placeholders"]),results
   else:
    clauses=("Student","Continue roadmap","Your goal & year","Today / This week","Suggested from","Compare directions","Suggested")
    assert not any(x["text"] in ("1","2","3","4","5","6") or "home-journey-status" in x["className"] or any(x["text"].startswith(y) for y in clauses) for x in results["invalid"]),results
   browser.close() if path=="/dashboard" else None
  assert not audit.errors and not audit.unexpected and not base.UNEXPECTED
  print("PASS measured corrected login and Home named text contrast",flush=True)
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
