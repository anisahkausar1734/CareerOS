"""Synthetic, same-origin browser test of the built SPA; no external requests."""
import json, os, threading, urllib.parse
from pathlib import Path
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from playwright.sync_api import sync_playwright, expect
root=Path(__file__).resolve().parents[1]/"dist"
class SPA(SimpleHTTPRequestHandler):
 def __init__(self,*args,**kwargs):super().__init__(*args,directory=str(root),**kwargs)
 def do_GET(self):
  if not (root/self.path.split("?")[0].strip("/")).is_file():self.path="/index.html"
  super().do_GET()
 def log_message(self,*args):pass
server=ThreadingHTTPServer(("127.0.0.1",0),SPA)
threading.Thread(target=server.serve_forever,daemon=True).start()
origin=f"http://127.0.0.1:{server.server_port}"
account={"email":"guided-pilot@example.test","fullName":"Fictional Student","role":"STUDENT","emailVerified":True}
state={"profile":None}
seen=[];errors=[];unexpected=[]
def respond(route):
 req=route.request; url=urllib.parse.urlparse(req.url); path=url.path
 if f"{url.scheme}://{url.netloc}"!=origin:unexpected.append("external");route.abort();return
 if not path.startswith("/api/"):route.continue_();return
 seen.append((req.method,path,req.post_data))
 status=200;data={}
 if path=="/api/auth/me":data=account
 elif path=="/api/auth/csrf":data={"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"}
 elif path.startswith("/api/student-profile"):
  if req.method in ("POST","PUT"):state["profile"]=dict(req.post_data_json,id="fixture",hasResume=False);data=state["profile"]
  elif state["profile"] is None:status=404
  else:data=state["profile"]
 elif path=="/api/roadmap/me":data={"status":"ROLE_REQUIRED","supportedRoles":["Backend Engineer","Frontend Engineer"],"milestones":[]}
 elif path=="/api/portfolio/me":data=[]
 elif path=="/api/applications/me":data=[]
 elif path=="/api/resume-analysis/me":data={"status":"RESUME_REQUIRED"}
 else:unexpected.append(path);status=501
 route.fulfill(status=status,content_type="application/json",body=json.dumps(data))
def visit(page,path):
 page.goto(origin+path,wait_until="networkidle")
def assert_no_overflow(page):
 assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+1"),"horizontal overflow"
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE") or None,args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"],headless=True,timeout=15000)
 ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",respond)
 page=ctx.new_page();page.on("pageerror",lambda err:errors.append(str(err)))
 visit(page,"/profile-setup")
 skill=page.get_by_role("combobox",name="Skills you have actually practiced (optional)")
 skill.fill("P")
 expect(page.get_by_role("option",name="Python",exact=True)).to_be_visible()
 skill.press("ArrowDown");skill.press("Enter")
 expect(page.get_by_role("button",name="Remove Python")).to_be_visible()
 skill.fill("python")
 page.get_by_role("button",name="Add skill",exact=True).click()
 expect(page.get_by_text("That skill is already added.")).to_be_visible()
 skill.fill("Custom electronics skill")
 page.get_by_role("button",name="Add skill",exact=True).click()
 expect(page.get_by_role("button",name="Remove Custom electronics skill")).to_be_visible()
 page.get_by_role("button",name="Remove Custom electronics skill").click()
 skill.fill("A")
 page.get_by_role("option",name="AutoCAD",exact=True).click()
 expect(page.get_by_role("button",name="Remove AutoCAD")).to_be_visible()
 page.get_by_role("button",name="Start my plan").click()
 expect(page).to_have_url(origin+"/dashboard")
 assert state["profile"]["skills"]==["Python","AutoCAD"],state["profile"]["skills"]
 optional=page.get_by_role("region",name="Optional onboarding evidence")
 expect(optional).to_be_visible()
 expect(optional.get_by_role("link",name="Add a private project")).to_have_attribute("href","/projects")
 expect(optional.get_by_role("link",name="Draft a fictional résumé")).to_have_attribute("href","/resume-refinement")
 optional.get_by_role("button",name="Skip for now").click()
 expect(optional).to_have_count(0)
 print("PASS autocomplete keyboard/touch-style click, custom/dedup/remove, actual profile payload and optional evidence skip")
 panel=page.locator(".next-copilot")
 expect(panel.get_by_role("heading",name="Compare two career directions")).to_be_visible()
 sentence="I am looking for internships and my situation is fictional"
 before=len(seen)
 panel.get_by_label("Describe your situation (optional)").fill(sentence)
 panel.get_by_role("button",name="Guide me").click()
 expect(panel.get_by_role("heading",name="Practice opportunity tracking")).to_be_visible()
 expect(panel.get_by_role("link",name="Open Application Tracker")).to_have_attribute("href","/application-tracker")
 assert len(seen)==before,"new situation should not call API"
 panel.get_by_label("Describe your situation (optional)").fill("I have projects and want an internship")
 panel.get_by_role("button",name="Guide me").click()
 expect(panel.get_by_role("heading",name="Which priority matters most?")).to_be_visible()
 panel.get_by_role("button",name="I need a résumé").click()
 expect(panel.get_by_role("heading",name="Draft or refine a fictional résumé")).to_be_visible()
 expect(panel.get_by_role("link",name="Open Resume Studio")).to_have_attribute("href","/resume-refinement")
 assert not any(sentence in str(x) for x in seen)
 assert sentence not in page.evaluate("JSON.stringify(localStorage)+JSON.stringify(sessionStorage)")
 print("PASS dynamic situation recommendation, ambiguity clarification and local-only text; no API send")
 panel.get_by_role("link",name="Open Career Copilot").click()
 expect(page).to_have_url(origin+"/copilot?tab=guidance")
 cp=page.locator(".next-copilot")
 expect(cp.get_by_role("heading",name="Compare two career directions")).to_be_visible()
 cp.get_by_role("button",name="I have an interview coming up").click()
 expect(cp.get_by_role("link",name="Open Interview Prep")).to_have_attribute("href","/interview-prep")
 print("PASS same guide in full Copilot workspace")
 visit(page,"/profile/edit")
 expect(page.get_by_role("button",name="Remove Python")).to_be_visible()
 expect(page.get_by_role("button",name="Remove AutoCAD")).to_be_visible()
 page.get_by_role("button",name="Remove Python").click()
 page.get_by_label("Hours you can spend each week (optional)").fill("0")
 page.get_by_role("button",name="Save changes").click()
 expect(page).to_have_url(origin+"/dashboard")
 expect(page.locator(".next-copilot").get_by_role("heading",name="Adjust your availability when ready")).to_be_visible()
 assert state["profile"]["skills"]==["AutoCAD"]
 print("PASS edit saved skills and zero-hours pause")
 page.get_by_role("button",name="Dark mode",exact=True).click()
 page.set_viewport_size({"width":390,"height":844})
 assert_no_overflow(page)
 assert page.evaluate("document.documentElement.dataset.careerTheme")== "dark"
 visit(page,"/profile/edit");assert_no_overflow(page)
 skill=page.get_by_role("combobox",name="Skills you have actually practiced (optional)")
 skill.fill("J");expect(page.get_by_role("option",name="Java",exact=True)).to_be_visible()
 assert_no_overflow(page)
 print("PASS mobile dark mode dashboard and autocomplete")
 state["profile"]=None
 visit(page,"/profile-setup")
 page.get_by_role("button",name="Start my plan").click()
 expect(page).to_have_url(origin+"/dashboard")
 assert state["profile"]["skills"]==[] and state["profile"]["dreamRole"] is None
 expect(page.get_by_role("region",name="Optional onboarding evidence").get_by_role("button",name="Skip for now")).to_be_visible()
 print("PASS completely optional skills, résumé, project evidence and career goal")
 assert not errors,errors
 assert not unexpected,unexpected
 browser.close()
server.shutdown()
