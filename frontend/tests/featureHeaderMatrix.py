"""Unified feature chrome visual regression; all account/API data fictional/loopback.
Run with CAREEROS_BROWSER_EXECUTABLE=... python tests/featureHeaderMatrix.py [--hosted].
"""
import json,os,re
from pathlib import Path
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import uiAuditMatrix as fixture
paths={
 "/copilot":"Career Copilot","/career-explorer":"Career Explorer","/roadmap":"Career Roadmap",
 "/skill-gap":"Skill Gap Analysis","/resources":"Learning Resources","/projects":"Project Intelligence",
 "/project-intelligence/p1":"Project Review","/project-intelligence?view=professional-portfolio":"Professional Portfolio","/resume-center":"Resume Centre",
 "/resume-center?view=builder":"Create Resume","/resume-center?tab=ats":"Resume Analysis",
 "/resume-refinement":"Resume Refinement","/interview-prep":"Interview & Placement Prep",
 "/jobs":"Job Opportunities","/jobs?mode=analyze":"Job Opportunities","/internships":"Internship Opportunities",
 "/application-tracker":"Application Tracker","/progress":"Career Progress","/profile":"My Profile",
 "/profile/edit":"Edit Profile","/notifications":"Notification Centre","/help-feedback":"Help & Feedback","/settings":"Settings",
 "/settings?section=account":"Settings"
}
check="""()=>{const sc=document.querySelector('#student-workspace-content'),head=sc?.querySelector('.career-feature-header'),icon=head?.querySelector('.career-feature-icon'),h=head?.querySelector('h1');if(!head||!icon||!h)return null;const r=head.getBoundingClientRect(),i=icon.getBoundingClientRect(),t=h.getBoundingClientRect(),s=sc.getBoundingClientRect();return {title:h.innerText,header:[r.x-s.x,r.y-s.y,r.width,r.height],icon:[i.width,i.height],font:getComputedStyle(h).fontSize,overflow:sc.scrollWidth-sc.clientWidth,actions:[...head.querySelectorAll('.career-page-actions button,.career-page-actions a')].map(e=>({label:e.innerText,inside:e.getBoundingClientRect().right<=s.right+2,height:e.getBoundingClientRect().height})),tabs:[...sc.querySelectorAll('.career-feature-tabs')].filter(e=>e.getClientRects().length).map(e=>({width:e.clientWidth,scroll:e.scrollWidth,overflow:getComputedStyle(e).overflowX}))}}"""
def run(origin):
 out=Path(os.environ.get("CAREEROS_HEADER_EVIDENCE","/tmp/careeros-feature-header-evidence"))/("hosted" if base.HOSTED else "local");out.mkdir(parents=True,exist_ok=True)
 observations=[];failures=[]
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1440,"height":900});ctx.route("**/*",lambda r:fixture.respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:fixture.errors.append(str(e)))
  for path,title in paths.items():
   fixture.current=path
   page.goto(origin+path,wait_until="domcontentloaded",timeout=90000)
   try:expect(page.locator(".career-feature-header").first.get_by_role("heading",name=title,exact=True)).to_be_visible(timeout=15000)
   except Exception as e:
    failures.append([path,"heading",str(e)[:300]]);continue
   # Wait for fixture reads rather than capture transient loading placeholders.
   page.wait_for_timeout(250)
   for width in (320,390,1440):
    page.set_viewport_size({"width":width,"height":900})
    for theme in ("light","dark"):
     page.evaluate("(t)=>{document.documentElement.dataset.careerTheme=t;document.querySelector('#student-workspace-content').scrollTop=0}",theme)
     page.wait_for_timeout(80)
     data=page.evaluate(check)
     observations.append(dict(path=path,width=width,theme=theme,data=data))
     if not data or data["icon"]!=([42,42] if width<640 else [46,46]) or abs(data["header"][0]-(14 if width<640 else 32))>2 or abs(data["header"][1]-(18 if width<640 else 32))>2 or data["overflow"]>2 or any(not a["inside"] for a in data["actions"]):failures.append([path,width,theme,data])
     page.screenshot(path=str(out/(re.sub("[^a-zA-Z0-9]+","-",path).strip("-")+f"-{width}-{theme}.png")))
   print(path,"measured",flush=True)
  browser.close()
 (out/"results.json").write_text(json.dumps(dict(observations=observations,failures=failures,errors=fixture.errors,unexpected=fixture.unexpected),indent=2))
 print(f"{len(observations)} observations, {len(failures)} failures; {len(fixture.errors)} runtime errors; {len(fixture.unexpected)} unexpected calls",flush=True)
 assert not failures and not fixture.errors and not fixture.unexpected,failures
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
