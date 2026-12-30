"""Synthetic Career Explorer: catalog, private CAS list, comparison, explicit profile selection, hosted isolation."""
import os,json,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
ENDPOINT="/api/career-explorer/saved"
profile=dict(base.PROFILE,fullName="Fictional Explorer",branch="CSE",dreamRole="Backend Engineer",exploring=False,nextGoal="FIND_INTERNSHIP",weeklyHours=5,skills=["Java","SQL","Git"])
store={"revision":0,"entries":[],"preferences":[]};calls=[];profile_writes=[];ai_calls=[]
def fulfill(route,code,data=None):route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data))
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
 if path.startswith("/api/ai/"):
  assert not base.HOSTED and method=="GET";ai_calls.append(path)
  if path=="/api/ai/copilot/status":return fulfill(route,200,{"enabled":False,"provider":"GroqCloud","model":None,"message":"Synthetic disabled","retainedLimit":10})
  if path=="/api/ai/copilot/results":return fulfill(route,200,[])
  raise AssertionError("Unexpected AI endpoint: "+path)
 if path==ENDPOINT:
  assert not base.HOSTED;body=json.loads(req.post_data or "null");calls.append((method,body))
  if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
  if method=="GET":return fulfill(route,200,store)
  if method=="PUT":
   assert set(body)=={"expectedRevision","entries","preferences"}
   if body["expectedRevision"]!=store["revision"]:return fulfill(route,409,{})
   assert all(set(r)=={"roleId","status","activityTried","reflection"} for r in body["entries"])
   store.update(revision=store["revision"]+1,entries=body["entries"],preferences=body["preferences"]);return fulfill(route,200,store)
  if method=="DELETE":
   assert urllib.parse.parse_qs(u.query)["expectedRevision"]==[str(store["revision"])]
   store.update(revision=store["revision"]+1,entries=[],preferences=[]);return fulfill(route,200,store)
 if path.startswith("/api/student-profile/"):
  if method=="GET":return fulfill(route,200,profile)
  if method=="PUT":
   body=json.loads(req.post_data);assert req.headers.get("x-csrf-token")=="synthetic-csrf";profile_writes.append(body);profile.update(body);return fulfill(route,200,profile)
 if path=="/api/portfolio/me":return fulfill(route,200,[{"id":"fictional-project","projectName":"Synthetic API project","techStack":["Java","SQL"],"status":"COMPLETED"}])
 if path=="/api/career/skill-gap/me":return fulfill(route,200,{"analysisStatus":"UNSUPPORTED_ROLE" if profile["dreamRole"]=="Mechanical Design Engineer" else "ROLE_REQUIRED","targetRole":profile["dreamRole"],"supportedRoles":["AI/ML Engineer","Backend Engineer"],"message":"Synthetic fixture"})
 if path=="/api/roadmap/me":return fulfill(route,200,{"status":"UNSUPPORTED_ROLE" if profile["dreamRole"]=="Mechanical Design Engineer" else "ROLE_REQUIRED","targetRole":profile["dreamRole"],"milestones":[]})
 if path=="/api/applications/me":return fulfill(route,200,[])
 return base.response(route,origin)
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
  page.goto(origin+"/career-explorer",wait_until="domcontentloaded")
  expect(page.get_by_role("heading",name="Career Explorer",exact=True)).to_be_visible(timeout=45000)
  choices=page.get_by_role("region",name="Choose how to explore");choices.locator("summary").click();expect(choices.get_by_role("button")).to_have_count(6)
  catalog=page.get_by_role("region",name="Career catalog")
  expect(catalog.get_by_text("32 reviewed paths",exact=True)).to_be_visible(timeout=45000)
  if os.environ.get("CAREEROS_EXPLORER_SCREENSHOT_PREFIX"):
   pref=os.environ["CAREEROS_EXPLORER_SCREENSHOT_PREFIX"];page.evaluate("document.documentElement.dataset.careerTheme='light'");page.screenshot(path=pref+"-light.png");page.evaluate("document.documentElement.dataset.careerTheme='dark'");page.screenshot(path=pref+"-dark.png")
  choices.get_by_role("button",name="Explore my engineering branch",exact=False).click()
  expect(catalog.get_by_label("Engineering discipline")).to_have_value("computing")
  choices.get_by_role("button",name="Explore beyond my branch",exact=False).click()
  expect(catalog.get_by_role("article",name="Backend Engineer")).to_have_count(0)
  catalog.get_by_label("Engineering discipline").select_option("mechanical")
  catalog.get_by_label("Search careers").fill("Mechanical Design")
  card=catalog.get_by_role("article",name="Mechanical Design Engineer",exact=True);expect(card).to_be_visible()
  card.get_by_role("button",name="Explore",exact=True).click()
  detail=page.get_by_role("region",name="Career details: Mechanical Design Engineer")
  expect(detail.get_by_role("heading",name="Mechanical Design Engineer",exact=True)).to_be_visible()
  expect(detail.get_by_text("current CareerOS role-specific rubric",exact=False)).to_be_visible()
  detail.get_by_role("button",name="Sources & next actions",exact=True).click();expect(detail.locator('a[href^="https://www.bls.gov/"]').first).to_be_visible();expect(detail.get_by_role("link",name="Learning Resources")).to_have_attribute("href","/resources")
  detail.get_by_role("button",name="Try an activity",exact=True).click()
  expect(detail.get_by_text("Steps to try",exact=True)).to_be_visible()
  detail.get_by_role("button",name="Add to my list",exact=True).first.click()
  reflection=detail.get_by_role("region",name="Exploration reflection for Mechanical Design Engineer")
  reflection.get_by_label("Exploration status").select_option("SHORTLISTED");reflection.get_by_label("I tried the exploration activity").check();reflection.get_by_label("Private reflection (optional)").fill("I enjoyed comparing the fictional design constraints.")
  detail.get_by_role("button",name="Add to comparison",exact=True).click()
  assert not any(method=="PUT" for method,_ in calls) and not profile_writes
  base.check(True,"all discipline and branch exploration, actual role detail/source/tool activity, local draft only")
  detail.get_by_role("button",name="Back to career explorer").click();choices.get_by_role("button",name="Find careers suitable for me",exact=False).click()
  prefs=page.get_by_role("region",name="Optional career discovery preferences");prefs.get_by_role("button",name="Find patterns and make sense of data").click();expect(prefs.get_by_role("button",name="Find patterns and make sense of data")).to_have_attribute("aria-pressed","true")
  page.get_by_role("group",name="Career Explorer views").get_by_role("button",name="Compare careers",exact=False).click()
  comparison=page.get_by_role("region",name="Compare career paths");comparison.get_by_label("Add a career to comparison").select_option("backend-engineer");comparison.get_by_role("button",name="Add career",exact=True).click()
  table=comparison.get_by_role("table",name="Career comparison");expect(table).to_be_visible()
  expect(table.get_by_role("columnheader",name="Mechanical Design Engineer")).to_be_visible();expect(table.get_by_role("columnheader",name="Backend Engineer")).to_be_visible()
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
  assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
  if os.environ.get("CAREEROS_EXPLORER_SCREENSHOT_PREFIX"):page.screenshot(path=os.environ["CAREEROS_EXPLORER_SCREENSHOT_PREFIX"]+"-mobile.png")
  page.set_viewport_size({"width":1366,"height":900})
  base.check(True,"explicit editable preference, aligned two-role comparison and responsive dark mobile")
  controls=page.get_by_role("region",name="Exploration list controls")
  if not controls.locator("details").evaluate("el=>el.open"):controls.locator("summary").click()
  if base.HOSTED:
   expect(controls.get_by_text("Closed hosted pilot:",exact=False)).to_be_visible();expect(controls.get_by_role("button",name="Save exploration")).to_have_count(0);assert not calls
   page.reload(wait_until="domcontentloaded");expect(page.get_by_role("button",name="My exploration list (0)",exact=True)).to_be_visible(timeout=45000)
  else:
   controls.get_by_role("button",name="Save exploration",exact=True).click();expect(controls.get_by_text("Exploration list and preferences saved privately.",exact=True)).to_be_visible(timeout=45000)
   assert store["revision"]==1 and store["entries"][0]["status"]=="SHORTLISTED" and store["entries"][0]["activityTried"] and store["preferences"]==["work-with-data"]
   page.reload(wait_until="domcontentloaded");expect(page.get_by_role("button",name="My exploration list (1)",exact=True)).to_be_visible(timeout=45000)
   page.get_by_role("button",name="My exploration list (1)",exact=True).click();saved=page.get_by_role("region",name="My exploration list")
   expect(saved.get_by_text("I enjoyed comparing the fictional design constraints.",exact=True)).to_be_visible()
   saved.get_by_role("button",name="Remove from list",exact=True).click();store["revision"]=2
   controls.get_by_role("button",name="Save exploration",exact=True).click();expect(controls.get_by_role("alert")).to_contain_text("changed elsewhere")
   expect(controls.get_by_role("button",name="Save exploration",exact=True)).to_be_disabled()
   controls.get_by_role("button",name="Reload saved list").click();expect(saved.get_by_text("I enjoyed comparing the fictional design constraints.",exact=True)).to_be_visible(timeout=45000)
   controls.get_by_role("button",name="Clear saved exploration").click();expect(controls.get_by_text("Saved exploration cleared.",exact=False)).to_be_visible(timeout=45000)
   assert not store["entries"] and not store["preferences"] and store["revision"]==3
  base.check(True,"explicit CAS save/reload/conflict/clear in local mode, hosted no private endpoint and volatile list")
  page.goto(origin+"/career-explorer",wait_until="domcontentloaded");expect(catalog).to_be_visible(timeout=45000);catalog.get_by_label("Search careers").fill("AI/ML Engineer")
  card=catalog.get_by_role("article",name="AI/ML Engineer",exact=True);card.get_by_role("button",name="Explore",exact=True).click()
  detail=page.get_by_role("region",name="Career details: AI/ML Engineer")
  detail.get_by_role("link",name="Set as my target role").click()
  expect(page.get_by_label("Target role",exact=True)).to_have_value("AI/ML Engineer",timeout=45000);assert not profile_writes
  page.get_by_role("button",name="Save changes",exact=True).click();expect(page).to_have_url(origin+"/skill-gap",timeout=45000);assert len(profile_writes)==1 and profile_writes[0]["dreamRole"]=="AI/ML Engineer"
  base.check(True,"explicit supported target-role prefill, no profile write before normal Save, actual Skill Gap route")
  page.goto(origin+"/career-explorer",wait_until="domcontentloaded");expect(catalog).to_be_visible(timeout=45000)
  catalog.get_by_label("Search careers").fill("Mechanical Design")
  catalog.get_by_role("article",name="Mechanical Design Engineer",exact=True).get_by_role("button",name="Explore",exact=True).click()
  detail=page.get_by_role("region",name="Career details: Mechanical Design Engineer")
  expect(detail.get_by_text("current CareerOS role-specific rubric",exact=False)).to_be_visible()
  detail.get_by_role("link",name="Set as my target role").click()
  expect(page.get_by_label("Target role",exact=True)).to_have_value("Mechanical Design Engineer",timeout=45000);assert len(profile_writes)==1
  page.get_by_role("button",name="Save changes",exact=True).click();expect(page).to_have_url(origin+"/dashboard",timeout=45000);assert len(profile_writes)==2 and profile_writes[-1]["dreamRole"]=="Mechanical Design Engineer"
  expect(page.locator(".home-hero").get_by_text("Mechanical Design Engineer",exact=True)).to_be_visible(timeout=45000)
  expect(page.locator(".home-hero").get_by_role("link",name="Start your next action",exact=False)).to_have_attribute("href","/career-explorer",timeout=45000)
  base.check(True,"unsupported genuine role prefill and explicit Save preserves target, general dashboard exploration not fabricated rubric")
  page.goto(origin+"/career-explorer",wait_until="domcontentloaded");expect(catalog).to_be_visible(timeout=45000)
  ai=page.get_by_role("link",name="AI guidance")
  if base.HOSTED:expect(ai).to_have_count(0);assert not ai_calls
  else:
   expect(ai).to_have_attribute("href","/copilot?tab=guidance&aiFeature=EXPLORER");assert not ai_calls;ai.click()
   expect(page.get_by_text("Feature scope: Career Explorer",exact=True)).to_be_visible(timeout=45000)
   expect(page.get_by_text("External AI unavailable",exact=True)).to_be_visible(timeout=45000)
   assert set(ai_calls)<= {"/api/ai/copilot/status","/api/ai/copilot/results"}
  base.check(True,"optional generic Explorer AI handoff is enum-only, disabled mock GETs or hosted hidden")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Career Explorer: {len(base.PASSES)} browser groups",flush=True)
