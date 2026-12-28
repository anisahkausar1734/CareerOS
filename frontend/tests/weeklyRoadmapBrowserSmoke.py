"""Exercise the actual built SPA with fictional loopback-only responses."""
import os,json,threading,urllib.parse
from pathlib import Path
from http.server import SimpleHTTPRequestHandler,ThreadingHTTPServer
from playwright.sync_api import sync_playwright,expect
root=Path(__file__).resolve().parents[1]/"dist"
class SPA(SimpleHTTPRequestHandler):
 def __init__(self,*args,**kw):super().__init__(*args,directory=str(root),**kw)
 def do_GET(self):
  if not (root/self.path.split("?")[0].strip("/")).is_file():self.path="/index.html"
  super().do_GET()
 def log_message(self,*args):pass
server=ThreadingHTTPServer(("127.0.0.1",0),SPA)
threading.Thread(target=server.serve_forever,daemon=True).start()
origin=f"http://127.0.0.1:{server.server_port}"
account={"email":"roadmap@example.test","fullName":"Synthetic Student","role":"STUDENT","emailVerified":True}
roles=["Backend Engineer","Frontend Engineer","Full-stack Engineer","Software Engineer","AI/ML Engineer","Data Scientist","Data Analyst","Data Engineer","DevOps Engineer","Cybersecurity Engineer","Mobile Engineer"]
base={"email":account["email"],"fullName":account["fullName"],"currentYear":"1st Year","graduationYear":2029,"degree":"B.Tech","branch":"CSE","dreamRole":"Backend Engineer","exploring":False,"skills":["Java","Git"],"weeklyHours":1}
state={"profile":dict(base),"checked":{},"failure":False,"profileFailure":False,"invalid":False,"conflict":False,"writeFailure":False}
seen=[];errors=[];unexpected=[]
def current():
 p=state["profile"];role=p.get("dreamRole") if p else None
 status="PROFILE_REQUIRED" if not p else "ROLE_REQUIRED" if not role else "UNSUPPORTED_ROLE" if role not in roles else "SKILLS_REQUIRED" if not p["skills"] else "READY"
 plan={"status":status,"targetRole":role or "","supportedRoles":roles,"milestones":[],"message":"Synthetic reviewed plan","projects":[],"resources":[]}
 if status!="READY":return plan
 topics=["Practice SQL","Practice Testing"] if role=="Backend Engineer" else ["Practice HTML","Practice CSS"]
 checked=state["checked"].setdefault(role,set())
 titles=topics+["Build a role-relevant project","Review and demonstrate your work"]
 steps=[{"id":role+str(i),"phase":i+1,"title":title,"category":category,"description":"Synthetic bounded practice task","completed":role+str(i) in checked} for i,(title,category) in enumerate(zip(titles,["foundation","specialization","project","review"]))]
 plan.update(milestones=steps,planToken=role+":fixture",completedCount=len(checked),skillCoverage=40,completionPercentage=25*len(checked),nextAction=next((s["title"] for s in steps if not s["completed"]),"All complete"))
 return plan
def respond(route):
 req=route.request;u=urllib.parse.urlparse(req.url);path=u.path
 if f"{u.scheme}://{u.netloc}"!=origin:unexpected.append("external");route.abort();return
 if not path.startswith("/api/"):route.continue_();return
 seen.append((req.method,path));status=200;data={}
 if path=="/api/auth/me":data=account
 elif path=="/api/auth/csrf":data={"token":"fixture-csrf","headerName":"X-CSRF-TOKEN"}
 elif path.startswith("/api/student-profile"):
  if state["profileFailure"]:status=503
  elif state["profile"] is None:status=404
  else:data=state["profile"]
 elif path=="/api/roadmap/me":
  if state["failure"]:status=503
  elif state["invalid"]:data={"status":"READY"}
  else:data=current()
 elif path=="/api/roadmap/me/progress":
  assert req.method=="POST"
  plan=current();body=req.post_data_json
  assert body["planToken"]==plan["planToken"]
  assert body["milestoneId"] in [s["id"] for s in plan["milestones"]]
  if state["conflict"]:status=409;state["conflict"]=False;state["profile"]["dreamRole"]="Frontend Engineer"
  elif state["writeFailure"]:status=503
  else:
   checked=state["checked"][plan["targetRole"]]
   if body["completed"]:checked.add(body["milestoneId"])
   else:checked.discard(body["milestoneId"])
   data=current()
 elif path=="/api/resources/me":
  plan=current();data={"status":plan["status"],"targetRole":plan["targetRole"],"supportedRoles":roles,"cards":[{"title":s["title"],"category":s["category"],"state":"CHECKED" if s["completed"] else "NEXT","practice":s["description"],"documentation":[]} for s in plan["milestones"]]}
 else:unexpected.append(path);status=501
 route.fulfill(status=status,content_type="application/json",body=json.dumps(data))
def visit(page,path="/roadmap"):page.goto(origin+path,wait_until="networkidle")
def heading(page,name):return page.get_by_role("heading",name=name,exact=True)
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE") or None,args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"],headless=True,timeout=15000)
 ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",respond)
 page=ctx.new_page();page.on("pageerror",lambda err:errors.append(str(err)))
 visit(page);weekly=page.get_by_role("region",name="Weekly checklist");monthly=page.get_by_role("region",name="Four-week overview")
 expect(heading(page,"Your plan, at your pace")).to_be_visible()
 expect(weekly.get_by_text("Based on the 1 hour per week",exact=False)).to_be_visible()
 expect(weekly.get_by_text("1h estimated practice within 1h",exact=False)).to_be_visible()
 first=weekly.get_by_role("heading",name="Practice SQL — SELECT and filtering + Joins on fictional tables",exact=True)
 expect(first).to_be_visible()
 expect(monthly.get_by_role("heading",name="Practice SQL",exact=True)).to_have_count(1)
 expect(monthly.get_by_text("Empty-result and edge-case checks",exact=True)).to_be_visible()
 expect(monthly.get_by_text("SELECT and filtering",exact=True)).to_be_visible()
 expect(monthly.get_by_role("heading",name="Study-task CRUD API",exact=True)).to_be_visible()
 expect(monthly.get_by_role("checkbox")).to_have_count(0)
 expect(heading(page,"Your learning journey")).to_have_count(0)
 assert not __import__("re").search(r"\b\d+\s*[hm]\b",monthly.inner_text()),monthly.inner_text()
 posts=lambda:seen.count(("POST","/api/roadmap/me/progress"))
 n=posts();local=weekly.get_by_role("checkbox",name="Practice SQL — SELECT and filtering + Joins on fictional tables practice checked")
 weekly.get_by_role("button",name="Preview next week",exact=True).click()
 expect(weekly.get_by_text("Upcoming preview · Not started",exact=True)).to_be_visible();assert posts()==n
 weekly.get_by_role("button",name="Return to current focus").click();expect(first).to_be_visible()
 weekly.get_by_role("button",name="Continue unfinished work").click()
 expect(weekly.get_by_text("Suggested week 2",exact=False)).to_be_visible();expect(first).to_be_visible();expect(local).not_to_be_checked();expect(weekly.get_by_text("Carried forward",exact=True)).to_be_visible();assert posts()==n
 expect(weekly.get_by_text("1h estimated practice within 1h",exact=False)).to_be_visible()
 weekly.get_by_role("button",name="Previous week").click();expect(first).to_be_visible();expect(weekly.get_by_text("Earlier focus · Review",exact=True)).to_be_visible()
 weekly.get_by_role("button",name="Return to current focus").click()
 local.click();expect(local).to_be_checked();expect(first).to_be_visible();assert posts()==n
 expect(weekly.get_by_text("Optional practice reflection",exact=True)).to_be_visible()
 weekly.get_by_role("button",name="Plan next week",exact=True).click()
 expect(weekly.get_by_text("Suggested week 3",exact=False)).to_be_visible()
 expect(weekly.get_by_text("1h estimated practice within 1h",exact=False)).to_be_visible()
 expect(weekly.get_by_role("heading",name="Practice SQL — SELECT and filtering + Joins on fictional tables",exact=True)).to_have_count(0)
 final_title=weekly.get_by_role("heading",name="Practice SQL — Empty-result and edge-case checks",exact=True)
 expect(final_title).to_be_visible()
 sql=weekly.get_by_role("checkbox",name="Practice SQL completed",exact=True)
 sql.click();expect(sql).to_be_checked();expect(final_title).to_be_visible();assert posts()==n+1
 quiz=weekly.get_by_text("Try a quick quiz (optional)",exact=True);quiz.click()
 weekly.get_by_role("button",name="ORDER BY",exact=True).click()
 expect(weekly.get_by_text("Not quite",exact=False)).to_be_visible()
 weekly.get_by_role("button",name="WHERE",exact=True).click();expect(weekly.get_by_text("That's right.",exact=False)).to_be_visible()
 assert posts()==n+1
 weekly.get_by_role("button",name="Previous week").click();expect(first).to_be_visible();expect(local).to_be_checked()
 weekly.get_by_role("button",name="Return to current focus").click();expect(sql).to_be_checked();expect(final_title).to_be_visible()
 visit(page,"/roadmap?week=2");expect(sql).to_be_checked();expect(final_title).to_be_visible()
 expect(weekly.get_by_text("Suggested week 2",exact=False)).to_be_visible()
 weekly.get_by_role("button",name="Previous week").click();expect(first).to_be_visible()
 expect(local).to_be_checked();expect(local).to_be_disabled()
 print("PASS four-week summary includes selected topics; preview distinct from carry; unfinished repeats within cap, local checked units skipped, saved check retained across earlier view/reload, quiz no writes")
 for year in ["1st Year","2nd Year","3rd Year","4th Year"]:
  state["profile"]["currentYear"]=year;state["profile"]["graduationYear"]=2027 if year=="4th Year" else 2029
  visit(page);expect(page.get_by_text(year+" ·",exact=False)).to_be_visible()
  if year=="4th Year":expect(page.get_by_role("link",name="Application Tracker",exact=True).last).to_have_attribute("href","/application-tracker")
 expect(page.get_by_role("link",name="Update availability").first).to_have_attribute("href","/profile/edit")
 state["profile"]["weeklyHours"]=2;page.get_by_role("button",name="Refresh from profile").click()
 expect(weekly.get_by_text("2h estimated practice within 2h",exact=False)).to_be_visible()
 expect(sql).to_be_checked()
 state["writeFailure"]=True;sql.click();expect(page.get_by_role("alert")).to_contain_text("Progress was not confirmed");expect(sql).to_be_checked()
 state["writeFailure"]=False;sql.click();expect(sql).not_to_be_checked()
 state["conflict"]=True;sql.click();expect(page.get_by_text("Your profile changed",exact=False)).to_be_visible()
 expect(weekly.get_by_role("heading",name="Practice HTML",exact=True)).to_be_visible()
 expect(weekly.get_by_role("checkbox",name="Practice HTML completed",exact=True)).not_to_be_checked()
 state["profile"]["dreamRole"]="Backend Engineer";page.get_by_role("button",name="Refresh from profile").click();expect(sql).not_to_be_checked()
 print("PASS four years, availability replan, failed/stale write and separate role progress")
 sql.click();expect(sql).to_be_checked();weekly.get_by_role("link",name="Study resources",exact=False).first.click()
 expect(page).to_have_url(origin+"/resources?topic=Practice%20SQL");expect(heading(page,"Learning Resources")).to_be_visible();expect(heading(page,"Practice SQL")).to_be_visible()
 state["profile"]["weeklyHours"]=10;visit(page)
 project=weekly.get_by_role("heading",name="Study-task CRUD API",exact=True);expect(project).to_be_visible()
 expect(monthly.get_by_role("heading",name="Practice SQL",exact=True)).to_be_visible();expect(monthly.get_by_role("heading",name="Practice Testing",exact=True)).to_be_visible();expect(monthly.get_by_role("heading",name="Study-task CRUD API",exact=True)).to_be_visible();expect(monthly.get_by_role("heading",name="Review and demonstrate your work",exact=True)).to_be_visible();expect(monthly.get_by_text("Remaining time is available for review",exact=False)).to_be_visible()
 expect(weekly.get_by_role("link",name="Open Project Intelligence")).to_have_attribute("href","/projects")
 project_check=weekly.get_by_role("checkbox",name="Build a role-relevant project completed",exact=True);expect(project_check).not_to_be_checked()
 testing=weekly.get_by_role("checkbox",name="Practice Testing completed",exact=True);testing.click();expect(testing).to_be_checked();expect(project_check).not_to_be_checked()
 project_check.click();expect(project_check).to_be_checked();expect(project).to_be_visible()
 expect(page.get_by_role("region",name="Suggested projects")).to_have_count(0)
 print("PASS direct reviewed resource route and actual project activity ordered in weekly checklist, no auto completion or duplicate project card")
 state["profile"]["weeklyHours"]=None;visit(page);expect(heading(page,"Your next starter session")).to_be_visible();expect(weekly.get_by_text("not a weekly schedule",exact=False)).to_be_visible();expect(monthly).to_have_count(0)
 state["profileFailure"]=True;visit(page);expect(weekly.get_by_text("could not be loaded",exact=False)).to_be_visible()
 state["profileFailure"]=False;state["profile"]["weeklyHours"]=0;visit(page);expect(weekly.get_by_text("You have set zero study hours",exact=False)).to_be_visible();expect(weekly.get_by_role("checkbox")).to_have_count(0);expect(monthly).to_have_count(0)
 state["profile"]["weeklyHours"]=40;visit(page);expect(weekly.get_by_text("unallocated",exact=False)).to_be_visible()
 for step in current()["milestones"]:state["checked"]["Backend Engineer"].add(step["id"])
 visit(page);expect(weekly.get_by_text("All current milestones are checked.",exact=True)).to_be_visible();expect(sql).to_be_checked();expect(project_check).to_be_checked()
 print("PASS unknown, zero, large availability and fully checked stable view")
 state["profile"]=None;visit(page);expect(heading(page,"Start with your own starting point")).to_be_visible();expect(page.get_by_role("link",name="Set up my profile")).to_have_attribute("href","/profile-setup")
 state["profile"]=dict(base,dreamRole=None,exploring=True);visit(page);expect(heading(page,"Explore career directions")).to_be_visible()
 state["profile"]=dict(base,dreamRole="Civil Engineer");visit(page);expect(heading(page,"Explore career directions")).to_be_visible()
 state["profile"]=dict(base,skills=[]);visit(page);expect(heading(page,"Let's set up your roadmap")).to_be_visible()
 state["failure"]=True;visit(page);expect(page.get_by_role("alert")).to_contain_text("Could not load your roadmap")
 state["failure"]=False;state["invalid"]=True;visit(page);expect(page.get_by_role("alert")).to_contain_text("incomplete")
 state["invalid"]=False
 print("PASS no profile, full explorer, unsupported, no skills and error states")
 state["checked"].clear();state["profile"]=dict(base);visit(page)
 page.get_by_role("button",name="Dark mode",exact=True).click();page.set_viewport_size({"width":390,"height":844})
 assert page.evaluate("document.documentElement.dataset.careerTheme")=="dark"
 assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+1")
 expect(first).to_be_visible();expect(monthly.get_by_role("checkbox")).to_have_count(0)
 assert not errors,errors
 assert not unexpected,unexpected
 assert all(not ("resume" in path or "github" in path or "portfolio" in path) for _,path in seen),seen
 print("PASS mobile dark roadmap, no uncaught errors, unrelated data or external requests")
 browser.close()
server.shutdown()
