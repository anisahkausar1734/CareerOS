"""Browser acceptance for guided workspace and actual local-only plan lifecycle; every API synthetic."""
import os,json,uuid,urllib.parse
from datetime import datetime,timezone
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
PLAN="/api/copilot/plans";AI="/api/ai/copilot"
ID="12345678-1234-4abc-8abc-123456789abc"
plans=[];calls=[];ai=[];local=[]
def stamp():return datetime.now(timezone.utc).isoformat().replace("+00:00","Z")
def fulfill(route,code,data=None):route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data))
base.PROFILE.update({"branch":"Computer Science","dreamRole":"Backend Developer","exploring":False,"nextGoal":"FIND_INTERNSHIP","weeklyHours":3,"skills":["Java","Python","SQL","React","REST APIs","Git","Linux"],"graduationYear":2029})
base.STATE["year"]="3rd Year"
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
 if path in ("/api/career/skill-gap/me","/api/roadmap/me"):return fulfill(route,404,{})
 if path=="/api/applications/me":return fulfill(route,200,[])
 if path=="/api/copilot/me" and method=="POST":
  local.append(json.loads(req.post_data));return fulfill(route,200,{"response":"Fictional local guidance.","supported":True,"evidence":[],"links":[]})
 if path.startswith(AI):
  ai.append((method,path));assert not base.HOSTED
  if path==AI+"/status":return fulfill(route,200,{"enabled":False,"provider":"GroqCloud","model":None,"message":"Synthetic disabled","retainedLimit":10})
  if path==AI+"/results":return fulfill(route,200,[])
  raise AssertionError("No unauthorized AI calls: "+path)
 if path==PLAN or path.startswith(PLAN+"/"):
  assert not base.HOSTED;body=json.loads(req.post_data or "null");calls.append((method,path,body))
  if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
  if method=="GET":return fulfill(route,200,plans)
  if path==PLAN and method=="POST":
   assert set(body)=={"operationId","plan"};uuid.UUID(body["operationId"]);assert "signature" not in body["plan"] and "profileContext" not in body["plan"]
   assert all(t["path"] is None or t["path"].startswith("/") for t in body["plan"]["tasks"])
   plans[:]=[{"id":ID,"revision":1,"plan":body["plan"],"contextStatus":"CURRENT","createdAt":stamp(),"updatedAt":stamp()}];return fulfill(route,200,plans[0])
  if path==PLAN+"/"+ID and method=="PUT":
   assert set(body)=={"expectedRevision","refreshContext","plan"}
   if body["expectedRevision"]!=plans[0]["revision"]:return fulfill(route,409,{})
   plans[0].update(plan=body["plan"],revision=plans[0]["revision"]+1,updatedAt=stamp(),contextStatus="CURRENT" if body["refreshContext"] else plans[0]["contextStatus"]);return fulfill(route,200,plans[0])
  if path==PLAN+"/"+ID and method=="DELETE":
   assert urllib.parse.parse_qs(u.query)["expectedRevision"]==[str(plans[0]["revision"])];plans.clear();return fulfill(route,204)
  raise AssertionError((method,path))
 return base.response(route,origin)
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
  page.goto(origin+"/copilot?tab=guidance",wait_until="domcontentloaded")
  expect(page.get_by_role("heading",name="Career Copilot",exact=True)).to_be_visible(timeout=45000)
  guided=page.get_by_role("region",name="Guided mode workspace");context=guided.get_by_role("region",name="Your Career Context");context.locator("summary").click();expect(context.get_by_text("Backend Developer",exact=True)).to_be_visible(timeout=45000)
  expect(context.get_by_text("Computer Science · 3rd Year · Class of 2029",exact=True)).to_be_visible()
  expect(context.get_by_text("3 hours/week",exact=True)).to_be_visible()
  expect(context.get_by_role("button",name="+1 more",exact=True)).to_be_visible();context.get_by_role("button",name="+1 more",exact=True).click();expect(context.get_by_text("Linux",exact=True)).to_be_visible()
  expect(page.get_by_role("button",name="View saved plans")).to_have_count(0)
  assert not ai and len(guided.locator(".copilot-priority").all())<=6
  assert guided.get_by_role("navigation",name="Guidance steps").count()==0
  if os.environ.get("CAREEROS_COPILOT_SCREENSHOT"):
   page.evaluate("document.documentElement.dataset.careerTheme='dark'")
   page.screenshot(path=os.environ["CAREEROS_COPILOT_SCREENSHOT"],full_page=True)
  guided.get_by_role("button",name="Explore more priorities").click()
  guided.get_by_role("button",name="Prepare for interviews",exact=False).click()
  planning=guided.get_by_label("Optional planning time (hrs/week)",exact=True)
  expect(planning).to_have_attribute("placeholder","3");expect(planning).to_have_value("")
  generator=guided.get_by_role("button",name="Generate plan",exact=True)
  planning.fill("0.01");expect(generator).to_be_disabled()
  planning.fill("1.5");expect(generator).to_be_enabled()
  planning.fill("1:20");expect(generator).to_be_enabled()
  assert not any(m=="POST" for m,_,_ in calls) and not ai
  generator.click()
  plan=guided.get_by_role("region",name="Career action plan");expect(plan).to_be_visible()
  expect(plan.get_by_text("Recommended next step",exact=True)).to_be_visible();expect(plan.locator('a[href="/interview-prep"]').first).to_be_visible()
  assert not any(m=="POST" for m,_,_ in calls) and not ai
  base.check(True,"compact profile, dynamic priorities, explicit local action plan and no automatic AI or persistence")
  task=plan.get_by_role("article",name="Task 1");task.get_by_label("Task status").select_option("COMPLETED")
  page.get_by_role("region",name="Copilot interaction modes").get_by_role("button",name="Conversation mode",exact=False).click()
  expect(guided).not_to_be_visible()
  expect(page.get_by_role("region",name="Conversation mode workspace")).to_be_visible();expect(page.get_by_label("Ask a career question")).to_be_visible()
  expect(page.get_by_role("list",name="Guided progress")).not_to_be_visible()
  page.get_by_label("Ask a career question").fill("What should I learn next?");page.get_by_role("button",name="Ask Copilot",exact=True).click();expect(page.get_by_text("Fictional local guidance.",exact=True)).to_be_visible()
  if not base.HOSTED:
   expect(page.get_by_text("External AI unavailable",exact=True)).to_be_visible(timeout=45000)
  else:
   expect(page.get_by_text("Unavailable in closed hosted pilot",exact=True)).to_be_visible()
  page.get_by_role("region",name="Copilot interaction modes").get_by_role("button",name="Guided mode",exact=False).click();expect(plan).to_be_visible();expect(task.get_by_label("Task status")).to_have_value("COMPLETED")
  page.get_by_role("region",name="Copilot interaction modes").get_by_role("button",name="Conversation mode",exact=False).click();expect(page.get_by_text("Fictional local guidance.",exact=True)).to_be_visible()
  page.get_by_role("region",name="Copilot interaction modes").get_by_role("button",name="Guided mode",exact=False).click();expect(plan).to_be_visible()
  base.check(True,"mode switch preserves unsaved task status and local transcript; external disabled or hosted closed, no generation")
  if base.HOSTED:
   expect(plan.get_by_text("Closed hosted pilot:",exact=False)).to_be_visible();assert not calls and not ai
  else:
   plan.get_by_role("button",name="Save plan",exact=True).click()
   expect(page.get_by_role("button",name="View saved plans")).to_be_visible(timeout=45000);assert plans[0]["plan"]["tasks"][0]["status"]=="COMPLETED"
   assert all(isinstance(t["minutes"],int) and 0<=t["minutes"]<=240 for t in plans[0]["plan"]["tasks"]) and sum(t["minutes"] for t in plans[0]["plan"]["tasks"])<=80
   saved=guided.get_by_role("region",name="Saved career plans")
   # Browser reload keeps official private saved progress, not unsaved browser memory.
   page.reload(wait_until="domcontentloaded");expect(saved.get_by_role("button",name="Open saved plan")).to_be_visible(timeout=45000)
   saved.get_by_role("button",name="Open saved plan").click();expect(task.get_by_label("Task status")).to_have_value("COMPLETED")
   plan.get_by_role("button",name="Add personal task").click();plan.get_by_label("Personal task title").fill("Practice a real debugging example");plan.get_by_role("button",name="Add task to plan").click()
   plan.get_by_role("button",name="Save plan changes").click();expect(plan.get_by_text("Practice a real debugging example",exact=True)).to_be_visible()
   expect(page.get_by_role("status").filter(has_text="Saved privately.")).to_be_visible()
   assert plans[0]["revision"]==2 and plans[0]["plan"]["tasks"][-1]["minutes"] is None
   plans[0]["contextStatus"]="STALE";saved.get_by_role("button",name="Refresh saved plans").click()
   expect(plan.get_by_text("Update available",exact=True)).to_be_visible(timeout=45000)
   plan.get_by_role("button",name="Update plan",exact=True).click();plan.get_by_role("button",name="Build updated plan",exact=True).click();plan.get_by_role("button",name="Save plan changes").click();expect(plan.get_by_text("Update available",exact=True)).to_have_count(0);assert plans[0]["contextStatus"]=="CURRENT"
   saved.get_by_role("button",name="Delete saved plan").click();expect(saved.get_by_text("No saved plans yet.",exact=False)).to_be_visible();expect(page.get_by_role("button",name="View saved plans")).to_have_count(0)
   assert not plans and not any(m=="POST" for m,_ in ai)
   base.check(True,"actual revision-bound save, reload, task edit, stale update and explicit delete with no AI call")
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
  assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3"),"mobile overflow"
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Copilot workspace: {len(base.PASSES)} browser groups",flush=True)
