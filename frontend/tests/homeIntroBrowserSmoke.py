"""Synthetic Home hero + Copilot composer browser acceptance. No external provider/network."""
import os,json,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
BASE="/copilot?tab=guidance&mode=conversation"
question="How should I prepare for a backend internship?"
state={"exploring":False,"missingProfile":False}
calls=[];local=[]
base.PROFILE.update({"fullName":"Penny Fictional","branch":"CSE","dreamRole":"Backend Engineer","nextGoal":"FIND_INTERNSHIP","weeklyHours":18,"skills":["Java","SQL","Git"],"graduationYear":2029})
base.STATE["account"]=dict(base.ACCOUNT,fullName="Penny Fictional");base.STATE["year"]="3rd Year"
def fulfill(route,code,data=None):route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data))
def response(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
 if path.startswith("/api/"):calls.append((method,path))
 if path.startswith("/api/ai/"):raise AssertionError("Unexpected external AI endpoint: "+path)
 if path=="/api/copilot/me" and method=="POST":local.append(json.loads(req.post_data));return fulfill(route,200,{"response":"Fictional local preparation guidance.","supported":True,"evidence":[],"links":[]})
 if path.startswith("/api/student-profile/") and method=="GET":
  if state["missingProfile"]:return fulfill(route,404,{})
  return fulfill(route,200,dict(base.PROFILE,fullName="Penny Fictional",exploring=state["exploring"],dreamRole=None if state["exploring"] else "Backend Engineer"))
 if path=="/api/career/skill-gap/me":return fulfill(route,200,{"analysisStatus":"ROLE_REQUIRED" if state["exploring"] else "READY","targetRole":None if state["exploring"] else "Backend Engineer","saved":not state["exploring"],"supportedRoles":["Backend Engineer","AI/ML Engineer"],"matchedSkills":["Java"],"missingSkills":["REST APIs"]})
 if path=="/api/roadmap/me":return fulfill(route,200,{"status":"ROLE_REQUIRED" if state["exploring"] else "READY","targetRole":"Backend Engineer","milestones":[{"id":"one","title":"Practice SQL","completed":True},{"id":"two","title":"Build an API","completed":False}],"completedCount":1})
 if path=="/api/applications/me":return fulfill(route,200,[])
 if path=="/api/copilot/plans" and not base.HOSTED:return fulfill(route,200,[])
 return base.response(route,origin)
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:response(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
  page.goto(origin+"/dashboard",wait_until="domcontentloaded")
  hero=page.locator(".home-hero-modern");expect(hero.get_by_role("heading",name="Welcome back, Penny.",exact=True)).to_be_visible(timeout=45000)
  expect(hero.get_by_text("3rd Year · CSE",exact=True)).to_be_visible(timeout=45000);expect(hero.get_by_text("Backend Engineer",exact=True)).to_be_visible();expect(hero.get_by_text("18 hrs/week",exact=True)).to_be_visible();expect(hero.get_by_text("Find an internship",exact=True)).to_be_visible()
  expect(hero.get_by_role("link",name="Start your next action",exact=False)).to_have_attribute("href","/roadmap",timeout=45000);expect(hero.get_by_role("link",name="View my plan",exact=True)).to_have_attribute("href","#home-actions")
  expect(page.get_by_role("heading",name="Your next 3 actions",exact=True)).to_be_visible();expect(page.get_by_role("heading",name="Where are you in your career journey?",exact=True)).to_be_visible()
  composer=page.get_by_role("region",name="Career Copilot");expect(composer).to_be_visible();expect(composer.get_by_role("heading",name="Uncertain about what's next?",exact=True)).to_be_visible()
  expect(composer.get_by_role("button",name="Open question in Copilot")).to_be_disabled()
  assert not any(method!="GET" for method,path in calls if path.startswith("/api/copilot"))
  ai= composer.get_by_role("link",name="Optional AI next-step guidance")
  if base.HOSTED:expect(ai).to_have_count(0)
  else:expect(ai).to_have_attribute("href","/copilot?tab=guidance&aiFeature=HOME")
  if os.environ.get("CAREEROS_HOME_SCREENSHOT_PREFIX"):
   pref=os.environ["CAREEROS_HOME_SCREENSHOT_PREFIX"]
   page.evaluate("document.documentElement.dataset.careerTheme='light'");page.screenshot(path=pref+"-light.png")
   page.evaluate("document.documentElement.dataset.careerTheme='dark'");page.screenshot(path=pref+"-dark.png")
   page.set_viewport_size({"width":390,"height":844});page.screenshot(path=pref+"-mobile.png")
   assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
   page.set_viewport_size({"width":1366,"height":900})
  base.check(True,"reference-aligned Home context, actual next action/goal routes, preserved other sections and closed AI gate")
  composer.get_by_label("Ask anything about your career").fill(question);composer.get_by_role("button",name="Open question in Copilot").click()
  expect(page).to_have_url(origin+BASE);expect(page.get_by_label("Ask a career question")).to_have_value(question,timeout=45000)
  assert not local and question not in page.url and question not in json.dumps(page.evaluate("history.state"))
  # Browser reload cannot replay the one-time in-memory handoff.
  page.reload(wait_until="domcontentloaded");expect(page.get_by_label("Ask a career question")).to_have_value("",timeout=45000);assert not local
  page.goto(origin+"/dashboard",wait_until="domcontentloaded");expect(composer).to_be_visible(timeout=45000);composer.get_by_role("button",name="What should I learn next?",exact=True).click()
  expect(page.get_by_label("Ask a career question")).to_have_value("What should I learn next?",timeout=45000);assert not local
  page.get_by_role("button",name="Ask Copilot",exact=True).click();expect(page.get_by_text("Fictional local preparation guidance.",exact=True)).to_be_visible(timeout=45000);assert len(local)==1
  base.check(True,"typed and starter question handoff to local conversation, opaque history, no auto request, explicit send only")
  state["exploring"]=True;page.goto(origin+"/dashboard",wait_until="domcontentloaded")
  expect(hero.get_by_text("Finding my direction",exact=True)).to_be_visible(timeout=45000)
  expect(hero.get_by_role("link",name="Start your next action",exact=False)).to_have_attribute("href","/career-explorer",timeout=45000)
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
  assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
  base.check(True,"exploratory state routes to actual career exploration, mobile charcoal no overflow")
  base.PROFILE.update({"weeklyHours":None,"currentYear":None,"nextGoal":None})
  page.goto(origin+"/dashboard",wait_until="domcontentloaded")
  expect(hero.get_by_text("Time not specified",exact=True)).to_be_visible(timeout=45000)
  expect(hero.get_by_text("Not selected",exact=True)).to_be_visible()
  state["missingProfile"]=True
  page.goto(origin+"/dashboard",wait_until="domcontentloaded")
  expect(hero.get_by_role("link",name="Set up my plan",exact=True)).to_have_attribute("href","/profile-setup",timeout=45000)
  expect(hero.get_by_text("Direction not selected",exact=True)).to_be_visible()
  base.check(True,"unknown availability/goal and missing profile stay honest and link to setup")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Home introduction: {len(base.PASSES)} browser groups",flush=True)
