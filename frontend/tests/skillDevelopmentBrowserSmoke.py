"""Actual built SPA on a disposable loopback server with entirely synthetic API data."""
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
account={"email":"skill-pilot@example.test","fullName":"Synthetic Student","role":"STUDENT","emailVerified":True}
roles=["Backend Engineer","Frontend Engineer","Full-stack Engineer","Software Engineer","AI/ML Engineer","Data Scientist","Data Analyst","Data Engineer","DevOps Engineer","Cybersecurity Engineer","Mobile Engineer"]
base={"email":account["email"],"fullName":account["fullName"],"currentYear":"1st Year","branch":"CSE","degree":"B.Tech","graduationYear":2029,"exploring":True,"dreamRole":None,"skills":[],"weeklyHours":3,"hasResume":False}
state={"profile":None,"failure":False,"invalid":False,"profileFailure":False,"portfolioFailure":False,"saved":False,"postFailure":False}
seen=[];errors=[];unexpected=[]
def respond(route):
 req=route.request; url=urllib.parse.urlparse(req.url); path=url.path
 if f"{url.scheme}://{url.netloc}"!=origin:unexpected.append("external");route.abort();return
 if not path.startswith("/api/"):route.continue_();return
 seen.append((req.method,path))
 status=200;data={};p=state["profile"]
 if path=="/api/auth/me":data=account
 elif path=="/api/auth/csrf":data={"token":"fixture-csrf","headerName":"X-CSRF-TOKEN"}
 elif path.startswith("/api/student-profile"):
  if state["profileFailure"]:status=503
  elif not p:status=404
  else:data=p
 elif path=="/api/career/skill-gap/me":
  if state["failure"] or (req.method=="POST" and state["postFailure"]):status=503
  elif state["invalid"]:data={"analysisStatus":"READY"}
  else:
   role=p.get("dreamRole") if p else None;skills=p.get("skills",[]) if p else []
   code="PROFILE_REQUIRED" if not p else "ROLE_REQUIRED" if not role else "UNSUPPORTED_ROLE" if role not in roles else "SKILLS_REQUIRED" if not skills else "READY"
   data={"analysisStatus":code,"currentSkills":skills,"targetRole":role or "","supportedRoles":roles,"saved":False}
   if code=="READY":
    if req.method=="POST":state["saved"]=True
    missing=[] if "Testing" in skills else ["Testing"] if "SQL" in skills else ["SQL","Testing"]
    matched=["Backend language/runtime (Java/Python/Go/C#/Node.js)","Git"]+([] if "SQL" not in skills else ["SQL"])+([] if "Testing" not in skills else ["Testing"])
    data.update(saved=state["saved"],reportInputHash=role+":"+",".join(skills),topInsights=["Fixture insight"],employerExpectations=["Fixture practice"],industryAdvice=["Fixture industry"],commonMistakes=["Fixture mistake"],rubricVersion="fixture-v1",matchedSkills=matched,missingSkills=missing,prioritySkills=missing[:1],coreSkills=["SQL","Testing"],advancedSkills=[],unmappedSkills=[],learningOrder=[{"skill":s,"step":i+1} for i,s in enumerate(missing)],skillMatchPercentage=100 if not missing else 60 if "SQL" in skills else 33,scoreExplanation="Synthetic declared coverage, not proficiency.")
 elif path=="/api/roadmap/me":data={"status":"READY","targetRole":"Backend Engineer","supportedRoles":roles,"milestones":[],"projects":[],"resources":[],"completedCount":0,"skillCoverage":33,"completionPercentage":0}
 elif path=="/api/portfolio/me":
  if state["portfolioFailure"]:status=503
  else:data=[{"projectName":"Fictional SQL tracker","status":"IN_PROGRESS","techStack":["SQL"],"description":"PRIVATE FIXTURE OMIT","githubUrl":"https://example.test/private-ignored"}]
 else:unexpected.append(path);status=501
 route.fulfill(status=status,content_type="application/json",body=json.dumps(data))
def visit(page):
 page.goto(origin+"/skill-gap",wait_until="networkidle")
def panel(page,name):
 return page.get_by_role("heading",name=name,exact=True)
def no_score(page):
 expect(page.get_by_text("Declared role coverage",exact=True)).to_have_count(0)
 expect(panel(page,"Optional free-first training and credentials")).to_have_count(0)
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE") or None,args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"],headless=True,timeout=15000)
 ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",respond)
 page=ctx.new_page();page.on("pageerror",lambda err:errors.append(str(err)))
 visit(page);expect(panel(page,"Start with your own starting point")).to_be_visible();no_score(page)
 expect(page.get_by_role("link",name="Set up my profile")).to_have_attribute("href","/profile-setup")
 state["failure"]=True;visit(page);expect(panel(page,"Analysis unavailable")).to_be_visible();no_score(page)
 state["failure"]=False;state["invalid"]=True;visit(page);expect(panel(page,"Analysis unavailable")).to_be_visible()
 state["invalid"]=False
 print("PASS no profile, service outage and incomplete report distinguished, no false score")
 for year in ["1st Year","2nd Year","3rd Year","4th Year"]:
  state["profile"]=dict(base,currentYear=year,graduationYear=2026 if year=="4th Year" else 2029)
  visit(page);expect(panel(page,"Every journey starts with one small step")).to_be_visible();no_score(page)
  expect(page.get_by_role("link",name="Browse all career directions")).to_have_attribute("href","/roadmap?view=explore")
  expect(page.get_by_role("link",name="Try a beginner activity")).to_have_attribute("href","/resources?topic=Practice%20Python")
  expect(page.get_by_role("link",name="Add practiced skills (optional)")).to_have_attribute("href","/profile/edit")
  page.get_by_text("Explore all reviewed career pathways",exact=True).click()
  expect(page.locator('[aria-label="All reviewed pathways"]').get_by_role("article")).to_have_count(11)
  if year=="4th Year":expect(page.get_by_text("Your recorded final year",exact=False)).to_be_visible()
 state["profile"]=dict(base,weeklyHours=0);visit(page);expect(page.get_by_text("You have set zero study hours",exact=False)).to_be_visible()
 print("PASS all four years undecided/no skills, real starter links, final-year and zero-time honesty")
 state["profile"]=dict(base,skills=["Java","HTML5","SQL"]);visit(page)
 expect(panel(page,"Discover your skill directions")).to_be_visible();no_score(page)
 page.get_by_text("Explore all reviewed career pathways",exact=True).click()
 catalogue=page.locator('[aria-label="All reviewed pathways"]')
 expect(catalogue.get_by_role("article")).to_have_count(11)
 frontend=catalogue.get_by_role("article").filter(has=panel(page,"Frontend Engineer"))
 expect(frontend.get_by_text("HTML5",exact=True)).to_be_visible();expect(frontend.get_by_text("Java",exact=True)).to_have_count(0)
 expect(page.get_by_role("link",name="Browse, shortlist or optionally choose a direction")).to_have_attribute("href","/roadmap?view=explore")
 state["profile"]=dict(base,exploring=False,dreamRole="Civil Engineer",skills=["AutoCAD"]);visit(page);expect(panel(page,"Your direction is valid")).to_be_visible();no_score(page)
 state["profile"]=dict(base,exploring=False,dreamRole="Backend Engineer",skills=[]);visit(page);expect(panel(page,"Start with a foundation for Backend Engineer")).to_be_visible();no_score(page)
 print("PASS starter topic connection (Java not JavaScript), all roles visible, unsupported and selected no-skill fallback")
 state["profile"]=dict(base,exploring=False,dreamRole="Backend Engineer",skills=["Java","Git"])
 visit(page);expect(panel(page,"Career Guidance & Industry Relevance")).to_be_visible()
 expect(page.get_by_text("33%",exact=True)).to_have_count(1);expect(panel(page,"Start with SQL")).to_be_visible()
 expect(panel(page,"Learning Order")).to_be_visible()
 expect(panel(page,'Extend Fictional SQL tracker (if useful)')).to_be_visible()
 expect(page.get_by_text("PRIVATE FIXTURE OMIT",exact=False)).to_have_count(0)
 expect(page.get_by_text("CS50: Introduction to Databases with SQL",exact=True)).to_be_visible()
 expect(page.get_by_role("link",name="Official course",exact=False).first).to_have_attribute("target","_blank")
 headings=["Your declared skills","Matched requirements","Not recorded / practice next","Core foundations","Later specialisation gaps","Other recorded skills"]
 for name in headings:
  expect(panel(page,name)).to_be_visible()
  assert panel(page,name).evaluate("(el) => Boolean(el.compareDocumentPosition(document.querySelector('.skill-development-focus')) & Node.DOCUMENT_POSITION_FOLLOWING)")
 for title,body in [("Top Insights","Fixture insight"),("Practice Expectations","Fixture practice"),("Industry Advice","Fixture industry"),("Avoid These Mistakes","Fixture mistake")]:
  expect(panel(page,title)).to_be_visible();expect(page.get_by_text(body,exact=True)).to_be_visible()
 expect(page.get_by_role("button",name="Save this report")).to_have_count(0)
 expect(page.get_by_role("link",name="Open personalized Learning Resources")).to_have_attribute("href","/resources")
 def post_count():return seen.count(("POST","/api/career/skill-gap/me"))
 before=post_count();state["postFailure"]=True
 page.get_by_role("button",name="Continue to Career Roadmap").first.click()
 expect(page.get_by_role("alert")).to_contain_text("Could not confirm")
 expect(page).to_have_url(origin+"/skill-gap");assert post_count()==before+1
 state["postFailure"]=False;state["profile"]["skills"].append("SQL")
 page.get_by_role("button",name="Continue to Career Roadmap").first.click()
 expect(page.get_by_role("alert")).to_contain_text("comparison changed")
 expect(panel(page,"Start with Testing")).to_be_visible()
 assert post_count()==before+2
 page.get_by_role("button",name="Continue to Career Roadmap").first.click()
 expect(page).to_have_url(origin+"/roadmap");assert post_count()==before+2
 visit(page)
 page.get_by_role("button",name="Continue to Career Roadmap").first.click()
 expect(page).to_have_url(origin+"/roadmap");assert post_count()==before+2
 state["saved"]=False;visit(page)
 page.get_by_role("button",name="Continue to Career Roadmap").first.click()
 expect(page).to_have_url(origin+"/roadmap");assert post_count()==before+3
 state["saved"]=False;visit(page);state["profile"]["dreamRole"]="Civil Engineer"
 page.get_by_role("button",name="Continue to Career Roadmap").first.click()
 expect(panel(page,"Your direction is valid")).to_be_visible()
 expect(page).to_have_url(origin+"/skill-gap");assert post_count()==before+4
 state["profile"]["dreamRole"]="Backend Engineer";visit(page)
 print("PASS six skills cards above priority, actual four report guidance cards, explicit continuation save success, saved no rewrite, failure, stale review and unsupported transition")
 state["profile"]["skills"].append("Testing");state["portfolioFailure"]=True;page.get_by_role("button",name="Refresh analysis").click()
 expect(page.get_by_text("100%",exact=True)).to_be_visible();expect(page.get_by_text("No verified named option matched the current gaps",exact=False)).to_be_visible()
 expect(page.get_by_text("Portfolio evidence is unavailable",exact=False)).to_be_visible()
 print("PASS actual selected report, single coverage, verified credential link, saved/current/stale priority, metadata-only portfolio and fallback")
 state["profileFailure"]=True;visit(page);expect(panel(page,"Career Guidance & Industry Relevance")).to_be_visible();expect(page.get_by_text("Academic year and availability are not loaded",exact=False)).to_be_visible()
 page.get_by_role("button",name="Dark mode",exact=True).click();page.set_viewport_size({"width":390,"height":844})
 assert page.evaluate("document.documentElement.dataset.careerTheme")== "dark"
 assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+1"),"mobile horizontal overflow"
 state["profileFailure"]=False;state["profile"]=dict(base);visit(page)
 assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+1"),"starter mobile horizontal overflow"
 assert not errors,errors
 assert not unexpected,unexpected
 assert all(not ("resume" in path or "github" in path) for _,path in seen),seen
 print("PASS profile outage, mobile dark selected and undecided, no resume/repository/external requests")
 browser.close()
server.shutdown()
