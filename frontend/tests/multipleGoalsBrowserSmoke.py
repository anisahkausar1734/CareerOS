"""Full-invite production entry point, synthetic loopback profile round trip only."""
from datetime import datetime,timedelta,timezone
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.parse import urlsplit
import json,os
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base

FEATURES=["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw"]
ACCOUNT={**base.ACCOUNT,"success":True,"emailVerified":True,"fullName":"Fictional Student"}
state={"signed":False,"profile":None};writes=[];unexpected=[];errors=[]
base.STATE.update(account=ACCOUNT,auth=False,mode="missing")
server=ThreadingHTTPServer(("127.0.0.1",0),base.SPA);origin=f"http://127.0.0.1:{server.server_port}"
Thread(target=server.serve_forever,daemon=True).start()
def respond(route):
 req=route.request;url=urlsplit(req.url);path=url.path
 if f"{url.scheme}://{url.netloc}"!=origin:unexpected.append("outside");return route.abort()
 if not path.startswith("/api/"):return route.continue_()
 def reply(value=None,status=200):route.fulfill(status=status,content_type="application/json",body=json.dumps(value if value is not None else {}))
 if path=="/api/beta/status":return reply({"enabled":True,"release":"full-invite","expiresAt":(datetime.now(timezone.utc)+timedelta(minutes=15)).isoformat(),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES,"emailAllowlistedSignup":True})
 if path=="/api/auth/me":return reply(ACCOUNT) if state["signed"] else reply({},401)
 if path=="/api/auth/csrf":return reply({"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"})
 if path=="/api/auth/login":
  state["signed"]=True;base.STATE["auth"]=True;return reply(ACCOUNT)
 if path.startswith("/api/student-profile"):
  if req.method=="GET":return reply(state["profile"]) if state["profile"] else reply({},404)
  assert req.method in ("POST","PUT") and req.headers.get("x-csrf-token")=="synthetic-csrf"
  data=req.post_data_json;assert data["nextGoal"]==(data["nextGoals"][0] if data["nextGoals"] else "")
  assert not data["nextGoals"] or ("NOT_SURE" not in data["nextGoals"] or len(data["nextGoals"])==1)
  assert "studentId" not in data and "phoneNumber" not in data and "email" not in data
  writes.append((req.method,data["nextGoal"],data["nextGoals"]))
  state["profile"]={**data,"email":ACCOUNT["email"],"nextGoal":data["nextGoal"] or None,"hasResume":False}
  return reply(state["profile"])
 if path in ("/api/career/skill-gap/me","/api/roadmap/me"):return reply({"status":"ROLE_REQUIRED","analysisStatus":"ROLE_REQUIRED","message":"Synthetic","milestones":[],"supportedRoles":[]})
 if path=="/api/notifications/me":return reply({"revision":0,"observedAt":datetime.now(timezone.utc).isoformat(),"today":"2027-01-02","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False})
 if path in ["/api/applications/me","/api/interview-practice/sessions","/api/copilot/plans","/api/career-progress/snapshots","/api/resume-portfolio","/api/portfolio/me"]:return reply([])
 if path=="/api/career-explorer/saved":return reply({"revision":0,"entries":[],"preferences":[]})
 if path.startswith(("/api/ai/","/api/project-evidence","/api/jobs/search","/api/internships/search")):unexpected.append(path);return reply({},403)
 return base.response(route,origin)

def run():
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=base.FLAGS)
  width=int(os.environ.get("CAREEROS_GOAL_WIDTH","390"))
  ctx=browser.new_context(viewport={"width":width,"height":844 if width<1000 else 900},is_mobile=width<1000,has_touch=True,device_scale_factor=2,color_scheme="dark" if width<1000 else "light")
  ctx.route("**/*",respond);page=ctx.new_page();page.on("pageerror",lambda e:errors.append(str(e)))
  page.goto(origin+"/",wait_until="domcontentloaded")
  page.locator('input[name="email"]').fill(ACCOUNT["email"]);page.locator('input[name="password"]').fill("FictionalPassword123!")
  page.get_by_role("button",name="Sign in",exact=True).tap()
  expect(page).to_have_url(origin+"/profile-setup",timeout=30000)
  page.locator("#plan-fullName").fill("Fictional Student")
  def goal(label):return page.get_by_role("checkbox",name=label,exact=True)
  for label in ("Learn skills","Build projects","Find an internship"):goal(label).tap()
  expect(goal("Learn skills")).to_be_checked()
  expect(page.get_by_text("Main priority",exact=True)).to_be_visible()
  page.get_by_role("button",name="Make Build projects main priority",exact=True).tap()
  assert not writes
  page.get_by_role("button",name="Start my plan",exact=True).tap()
  expect(page).to_have_url(origin+"/dashboard")
  expect(page.locator(".home-current-goal")).to_contain_text("Build projects")
  expect(page.get_by_role("region",name="Other selected goals").get_by_role("link",name="Find an internship")).to_have_attribute("href","/internships")
  assert writes[-1]==("POST","BUILD_PROJECTS",["BUILD_PROJECTS","LEARN_SKILLS","FIND_INTERNSHIP"])
  assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+1")
  page.reload(wait_until="domcontentloaded")
  expect(page.locator(".home-current-goal")).to_contain_text("Build projects")
  page.locator(".home-current-goal").tap()
  for label in ("Learn skills","Build projects","Find an internship"):expect(goal(label)).to_be_checked()
  goal("Build projects").tap();expect(goal("Learn skills")).to_be_checked()
  page.get_by_role("button",name="Save changes",exact=True).tap()
  expect(page.locator(".home-current-goal")).to_contain_text("Learn skills")
  assert writes[-1]==("PUT","LEARN_SKILLS",["LEARN_SKILLS","FIND_INTERNSHIP"])
  page.locator(".home-current-goal").tap()
  goal("Not sure yet").tap();expect(goal("Learn skills")).not_to_be_checked();expect(goal("Find an internship")).not_to_be_checked()
  goal("Higher studies").tap();expect(goal("Not sure yet")).not_to_be_checked()
  goal("Not sure yet").tap();page.get_by_role("button",name="Save changes",exact=True).tap()
  expect(page.locator(".home-current-goal")).to_contain_text("Not sure yet")
  assert writes[-1]==("PUT","NOT_SURE",["NOT_SURE"])
  page.locator(".home-current-goal").tap()
  page.get_by_role("button",name="Skip / clear this preference").tap();page.get_by_role("button",name="Save changes",exact=True).tap()
  expect(page.locator(".home-current-goal")).to_contain_text("Not selected")
  assert writes[-1]==("PUT","",[])
  page.reload(wait_until="domcontentloaded");expect(page.locator(".home-current-goal")).to_contain_text("Not selected")
  assert not errors and not unexpected and not base.UNEXPECTED,(errors,unexpected,base.UNEXPECTED)
  assert len(writes)==4
  browser.close()
try:run()
finally:server.shutdown()
print("PASS hosted login→mobile onboarding, 3 selected goals, promote, save/reload, home shortcuts, remove primary, Not sure exclusivity and clear; no extra writes/providers")
