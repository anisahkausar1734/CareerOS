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
roles=["Backend Engineer","Frontend Engineer","Full-stack Engineer","Software Engineer","AI/ML Engineer","Data Scientist","Data Analyst","Data Engineer","DevOps Engineer","Cybersecurity Engineer","Mobile Engineer"]
state={"profile":None,"savedSkill":False,"checked":False,"failSave":False}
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
  if req.method in ("POST","PUT"):
   if state["failSave"]:
    status=503;data={"message":"Synthetic save failure"}
   else:
    old=state["profile"] or {};incoming=req.post_data_json
    if old.get("dreamRole")!=incoming.get("dreamRole") or old.get("skills")!=incoming.get("skills"):state["savedSkill"]=False;state["checked"]=False
    state["profile"]=dict(old,**incoming,id="fixture",hasResume=False);data=state["profile"]
  elif state["profile"] is None:status=404
  else:data=state["profile"]
 elif path in ("/api/roadmap/me","/api/roadmap/me/progress"):
  role=(state["profile"] or {}).get("dreamRole")
  data={"status":"READY" if role in roles else "UNSUPPORTED_ROLE" if role else "ROLE_REQUIRED","supportedRoles":roles,"targetRole":role,"milestones":[],"message":"Synthetic reviewed role"}
  if role in roles:
   if req.method=="POST":state["checked"]=req.post_data_json["completed"]
   data.update(completedCount=int(state["checked"]),milestones=[{"id":"fixture-step","phase":1,"category":"foundation","title":"Practice SQL","description":"Synthetic task","completed":state["checked"]}],skillCoverage=30,completionPercentage=100 if state["checked"] else 0,nextAction="Practice SQL",planToken="fictional-plan",projects=[],resources=[])
 elif path=="/api/career/skill-gap/me":
  role=(state["profile"] or {}).get("dreamRole")
  data={"analysisStatus":"ROLE_REQUIRED","supportedRoles":roles,"message":"Synthetic role preview","currentSkills":(state["profile"] or {}).get("skills",[])}
  if role in roles:
   if req.method=="POST":state["savedSkill"]=True
   data.update(analysisStatus="READY",targetRole=role,skillMatchPercentage=33,currentStage="Foundational coverage",rubricVersion="synthetic-v1",scoreExplanation="Synthetic checklist, not verified skill.",saved=state["savedSkill"],missingSkills=["SQL"],prioritySkills=["SQL"],matchedSkills=["Java"],coreSkills=["Java","SQL"],unmappedSkills=[],foundationSkills=["SQL"],advancedSkills=[],learningOrder=[{"step":1,"skill":"SQL","estimatedDuration":"At your pace"}],topInsights=[],employerExpectations=[],industryAdvice=[],commonMistakes=[],recommendedProjects=[],recommendedResources=[],recommendedCertifications=[])
  elif role:data.update(analysisStatus="UNSUPPORTED_ROLE",targetRole=role)
 elif path=="/api/resources/me":data={"status":"READY","targetRole":(state["profile"] or {}).get("dreamRole"),"cards":[{"title":"Practice SQL","category":"foundation","state":"CHECKED","practice":"Try a synthetic exercise","documentation":[]}],"supportedRoles":roles,"message":"Synthetic resources"}
 elif path=="/api/portfolio/me":data=[]
 elif path=="/api/copilot/plans" and req.method=="GET":data=[]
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
 page.get_by_label("Academic year").select_option("1st Year")
 page.get_by_label("Branch (optional)").fill("CSE")
 page.get_by_label("Degree (optional)").fill("B.Tech")
 year=page.get_by_label("Graduation year (optional)")
 expect(year).to_have_attribute("type","text");expect(year).to_have_attribute("inputmode","numeric")
 year.fill("2029");year.scroll_into_view_if_needed();year.focus()
 rect=year.bounding_box();page.mouse.move(rect["x"]+10,rect["y"]+10);page.mouse.wheel(0,-400)
 expect(year).to_have_value("2029")
 expect(page.get_by_label("Interests (optional, comma-separated)")).to_have_count(0)
 expect(page.get_by_role("radio",name="Help me find my direction")).to_be_checked()
 page.get_by_role("checkbox",name="Explore careers",exact=True).check()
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
 inline=page.get_by_role("region",name="Add evidence (optional)")
 expect(inline).to_be_visible()
 assert page.locator(".skill-picker").evaluate("(e)=>e.nextElementSibling?.id==='profile-evidence-heading' || e.nextElementSibling?.querySelector('#profile-evidence-heading')!==null"),"evidence must sit below skills"
 resume=inline.get_by_role("button",name="Save profile & open Resume Center")
 portfolio=inline.get_by_role("button",name="Save profile & open Project Intelligence")
 expect(resume).to_be_visible();expect(portfolio).to_be_visible()
 writes=lambda: [x for x in seen if x[0] in ("POST","PUT") and x[1].startswith("/api/student-profile")]
 before=len(writes())
 name=page.get_by_label("Display name (fictional for testing)")
 name.fill("");resume.click()
 expect(page).to_have_url(origin+"/profile-setup")
 assert len(writes())==before,"invalid setup must not submit or navigate"
 name.fill("123")
 resume.click()
 expect(name).to_have_attribute("aria-invalid","true")
 assert len(writes())==before
 name.fill("Fictional Student")
 year.fill("20X9");resume.click()
 expect(year).to_have_attribute("aria-invalid","true")
 assert len(writes())==before
 year.fill("2029")
 page.get_by_role("radio",name="I have a career goal in mind").check()
 portfolio.click()
 expect(page).to_have_url(origin+"/profile-setup")
 assert len(writes())==before,"required target role must not be bypassed"
 page.get_by_role("radio",name="Help me find my direction").check()
 state["failSave"]=True;resume.click()
 expect(page.get_by_role("alert")).to_contain_text("Could not save your plan")
 expect(page).to_have_url(origin+"/profile-setup");assert state["profile"] is None
 state["failSave"]=False;resume.click()
 expect(page).to_have_url(origin+"/resume-center")
 expect(page.get_by_text("PDF uploads are closed in this synthetic pilot.",exact=False)).to_be_visible()
 expect(page.locator('input[type="file"]')).to_have_count(0)
 assert state["profile"]["skills"]==["Python","AutoCAD"],state["profile"]["skills"]
 assert state["profile"]["nextGoal"]=="EXPLORE_CAREERS"
 assert "interests" not in state["profile"] and state["profile"]["graduationYear"]==2029
 print("PASS setup inline evidence below skills, native name/conditional role validation, failed POST stays, saved resume destination and hosted upload closed")
 state["profile"]["interests"]=["Robotics, AI","Electronics"]
 visit(page,"/profile/edit")
 inline=page.get_by_role("region",name="Add evidence (optional)")
 expect(inline).to_be_visible()
 hours=page.get_by_label("Hours you can spend each week (optional)")
 hours.fill("2.5")
 before=len(writes());inline.get_by_role("button",name="Save profile & open Project Intelligence").click()
 expect(hours).to_have_attribute("aria-invalid","true");assert len(writes())==before
 hours.fill("4")
 page.get_by_text("Optional private details · not needed for your plan",exact=True).click()
 phone=page.get_by_label("Phone number (optional; not used for sign-in)")
 student=page.get_by_label("Self-reported student ID (optional; not verified)")
 phone.fill("123");student.fill("...")
 inline.get_by_role("button",name="Save profile & open Project Intelligence").click()
 expect(phone).to_have_attribute("aria-invalid","true");expect(student).to_have_attribute("aria-invalid","true");assert len(writes())==before
 phone.fill("+91 98765-43210");student.fill("AU/2028-01")
 state["failSave"]=True;inline.get_by_role("button",name="Save profile & open Project Intelligence").click()
 expect(page.get_by_role("alert")).to_contain_text("Could not save your plan")
 expect(page).to_have_url(origin+"/profile/edit")
 state["failSave"]=False;inline.get_by_role("button",name="Save profile & open Project Intelligence").click()
 expect(page).to_have_url(origin+"/projects")
 expect(page.get_by_role("heading",name="Project Intelligence",exact=True)).to_be_visible()
 assert state["profile"]["weeklyHours"]==4 and state["profile"]["interests"]==["Robotics, AI","Electronics"]
 assert "interests" not in json.loads(writes()[-1][2])
 assert not any(x[0] in ("POST","PUT") and ("portfolio" in x[1] or "resumes/upload" in x[1]) for x in seen),"evidence navigation must not create/upload evidence"
 visit(page,"/profile/edit")
 page.get_by_role("button",name="Save profile & open Resume Center").click()
 expect(page).to_have_url(origin+"/resume-center")
 visit(page,"/dashboard")
 expect(page.get_by_role("region",name="Optional onboarding evidence")).to_have_count(0)
 print("PASS edit inline destinations, malformed hours/phone/ID block save, failed PUT stays, preserves saved interests and no evidence write")
 if os.environ.get("CAREEROS_PROFILE_VALIDATION_ONLY")=="1":
  assert state["profile"]["phoneNumber"]=="+91 98765-43210" and state["profile"]["studentId"]=="AU/2028-01"
  assert not errors and not unexpected,(errors,unexpected)
  print("PASS targeted setup and edit input-validation workflow; no unexpected outbound requests")
  browser.close();raise SystemExit(0)
 panel=page.locator(".next-copilot")
 expect(panel.get_by_role("heading",name="Here’s your starting point")).to_be_visible()
 expect(panel.get_by_text("CSE",exact=True)).to_be_visible()
 expect(panel.get_by_text("Explore careers",exact=True)).to_be_visible()
 panel.get_by_role("button",name="That’s right, continue").click()
 expect(panel.get_by_text("If there is a skill or field",exact=False)).to_be_visible()
 before=len(seen)
 sentence="I don't know where to start, I'm still exploring"
 panel.get_by_label("Describe your situation (optional)").fill(sentence)
 panel.get_by_role("button",name="Guide me").click()
 expect(panel.get_by_role("heading",name="Explore career directions")).to_be_visible()
 expect(panel.get_by_text("In your first year",exact=False)).to_be_visible()
 assert len(seen)==before,"new situation should not call API"
 assert not any(sentence in str(x) for x in seen)
 assert sentence not in page.evaluate("JSON.stringify(localStorage)+JSON.stringify(sessionStorage)")
 panel.get_by_role("link",name="Open career exploration").click()
 expect(page).to_have_url(origin+"/roadmap?view=explore")
 catalogue=page.locator('[aria-label="Career direction catalogue"]')
 expect(catalogue.get_by_role("article")).to_have_count(11)
 page.get_by_role("button",name="Shortlist Backend Engineer",exact=True).click()
 page.get_by_role("button",name="Shortlist Data Analyst",exact=True).click()
 page.get_by_role("button",name="Show shortlist (2)").click()
 expect(catalogue.get_by_role("article")).to_have_count(2)
 page.get_by_role("button",name="Compare any two").click()
 expect(page.get_by_role("region",name="Compare career directions")).to_be_visible()
 page.get_by_role("button",name="Close comparison").click()
 card=catalogue.get_by_role("article").filter(has=page.get_by_role("heading",name="Backend Engineer",exact=True))
 card.get_by_role("link",name="Choose this direction").click()
 expect(page).to_have_url(origin+"/profile/edit")
 expect(page.get_by_label("Target role")).to_have_value("Backend Engineer")
 assert state["profile"]["dreamRole"] is None,"no role mutation before confirmation"
 page.get_by_role("button",name="Save changes").click()
 expect(page).to_have_url(origin+"/skill-gap")
 assert state["profile"]["dreamRole"]=="Backend Engineer"
 assert state["profile"]["skills"]==["Python","AutoCAD"]
 print("PASS first-year confirmation, local-only uncertain situation, all 11 paths, shortlist, compare and explicit role selection")
 visit(page,"/dashboard")
 panel=page.locator(".next-copilot")
 panel.get_by_role("button",name="Show my next steps").click()
 expect(panel.get_by_role("heading",name="Review your role skill gaps")).to_be_visible()
 panel.get_by_role("link",name="Open Skill Gap",exact=True).click()
 expect(page).to_have_url(origin+"/skill-gap")
 gapnav=page.get_by_role("navigation",name="Suggested learning sequence")
 expect(gapnav.get_by_role("button",name="2. Career Roadmap")).to_be_visible()
 expect(page.get_by_text("Learning Order",exact=True)).to_be_visible()
 gapnav.get_by_role("button",name="2. Career Roadmap").click()
 expect(page).to_have_url(origin+"/roadmap")
 visit(page,"/dashboard")
 panel=page.locator(".next-copilot")
 panel.get_by_role("button",name="Show my next steps").click()
 expect(panel.get_by_role("heading",name="Work on the next roadmap milestone")).to_be_visible()
 panel.get_by_role("link",name="Open Roadmap",exact=True).click()
 expect(page).to_have_url(origin+"/roadmap")
 expect(page.get_by_role("navigation",name="Suggested learning sequence").get_by_role("link",name="3. Learning Resources")).to_have_attribute("href","/resources")
 page.get_by_role("checkbox",name="Practice SQL completed",exact=True).click()
 expect(page.get_by_role("checkbox",name="Practice SQL completed",exact=True)).to_be_checked()
 expect(page.get_by_text("Milestone checked and saved privately.",exact=True)).to_be_visible()
 page.get_by_role("navigation",name="Suggested learning sequence").get_by_role("link",name="3. Learning Resources").click()
 expect(page).to_have_url(origin+"/resources")
 expect(page.get_by_role("heading",name="Learning Resources",exact=True)).to_be_visible()
 expect(page.get_by_role("heading",name="Practice SQL",exact=True)).to_be_visible()
 visit(page,"/dashboard")
 panel=page.locator(".next-copilot");panel.get_by_role("button",name="Show my next steps").click()
 expect(panel.get_by_role("heading",name="Practice with Learning Resources")).to_be_visible()
 print("PASS current unsaved gap, saved gap, checked roadmap, actual page links and next-resource progression")
 panel.get_by_role("button",name="Back to question").click()
 panel.get_by_label("Describe your situation (optional)").fill("I have projects and want an internship")
 panel.get_by_role("button",name="Guide me").click()
 expect(panel.get_by_role("heading",name="Which priority matters most?")).to_be_visible()
 panel.get_by_role("button",name="I need a resume",exact=True).click()
 expect(panel.get_by_role("link",name="Open Resume Studio")).to_have_attribute("href","/resume-refinement")
 panel.get_by_role("link",name="Open Career Copilot").click()
 expect(page).to_have_url(origin+"/copilot?tab=guidance")
 cp=page.get_by_role("region",name="Guided mode workspace")
 expect(cp.get_by_role("region",name="Your Career Context")).to_be_visible()
 cp.get_by_role("button",name="Explore more priorities").click()
 cp.get_by_role("button",name="Prepare for interviews",exact=False).click()
 cp.get_by_role("button",name="Generate plan",exact=True).click()
 expect(cp.get_by_role("region",name="Career action plan").locator('a[href="/interview-prep"]').first).to_be_visible()
 print("PASS selected role adapts plan, ambiguous input clarifies, full Copilot shares guidance")
 state["profile"]["interests"]=["Robotics, AI","Electronics"]
 visit(page,"/profile/edit")
 expect(page.get_by_role("button",name="Remove Python")).to_be_visible()
 expect(page.get_by_role("button",name="Remove AutoCAD")).to_be_visible()
 page.get_by_role("button",name="Remove Python").click()
 page.get_by_label("Academic year").select_option("4th Year")
 year=page.get_by_label("Graduation year (optional)")
 year.fill("2026");year.scroll_into_view_if_needed();year.focus();rect=year.bounding_box();page.mouse.move(rect["x"]+10,rect["y"]+10);page.mouse.wheel(0,400);expect(year).to_have_value("2026")
 expect(page.get_by_text("Manage optional saved interests",exact=True)).to_be_visible()
 expect(page.get_by_label("Interests (optional, comma-separated)")).not_to_be_visible()
 page.get_by_role("checkbox",name="Prepare for placements",exact=True).check()
 page.get_by_role("button",name="Make Prepare for placements main priority",exact=True).click()
 page.get_by_text("Optional private details · not needed for your plan",exact=True).click()
 phone=page.get_by_label("Phone number (optional; not used for sign-in)")
 phone.fill("123")
 before=len(writes());page.get_by_role("button",name="Save changes").click()
 expect(phone).to_have_attribute("aria-invalid","true");assert len(writes())==before
 phone.fill("+91 98765-43210")
 page.get_by_role("button",name="Save changes").click()
 expect(page).to_have_url(origin+"/dashboard")
 assert state["profile"]["nextGoal"]=="PREPARE_PLACEMENTS"
 assert state["profile"]["interests"]==["Robotics, AI","Electronics"]
 assert "interests" not in json.loads(next(x[2] for x in reversed(seen) if x[0]=="PUT" and x[1].startswith("/api/student-profile")))
 print("PASS setup/edit wheel cannot change graduation year; untouched existing interests retained exactly")
 panel=page.locator(".next-copilot");panel.get_by_role("button",name="That’s right, continue").click()
 expect(panel.get_by_role("heading",name="You’re hoping to prepare for placements. Let's start with Skill Gap Analysis to see what's missing and the learning order. What would help most right now?")).to_be_visible()
 panel.get_by_role("button",name="Practice interviews",exact=True).click()
 expect(panel.get_by_text("In your final year",exact=False)).to_be_visible()
 expect(panel.get_by_text("this calendar year",exact=False)).to_be_visible()
 print("PASS experienced final-year plan reflects placement goal and recorded graduation year")
 visit(page,"/profile/edit")
 page.get_by_text("Manage optional saved interests",exact=True).click()
 page.get_by_role("button",name="Clear saved interests").click()
 page.get_by_role("checkbox",name="Higher studies",exact=True).check()
 page.get_by_role("button",name="Make Higher studies main priority",exact=True).click()
 page.get_by_role("button",name="Save changes").click()
 expect(page).to_have_url(origin+"/dashboard")
 assert state["profile"]["interests"]==[]
 panel=page.locator(".next-copilot");panel.get_by_role("button",name="That’s right, continue").click()
 panel.get_by_role("button",name="Clarify subjects and research interests").click()
 expect(panel.get_by_role("heading",name="Clarify your higher-studies direction")).to_be_visible()
 visit(page,"/profile/edit")
 page.get_by_label("Target role").fill("Civil Engineer")
 page.get_by_role("checkbox",name="Learn skills",exact=True).check()
 page.get_by_role("button",name="Make Learn skills main priority",exact=True).click()
 page.get_by_role("button",name="Save changes").click()
 expect(page).to_have_url(origin+"/dashboard")
 panel=page.locator(".next-copilot");panel.get_by_role("button",name="Show my next steps").click()
 expect(panel.get_by_text("CareerOS does not currently have a reviewed role checklist",exact=False)).to_be_visible()
 visit(page,"/profile/edit")
 page.get_by_label("Hours you can spend each week (optional)").fill("0")
 page.get_by_role("button",name="Save changes").click()
 expect(page).to_have_url(origin+"/dashboard")
 panel=page.locator(".next-copilot");panel.get_by_role("button",name="Show my next steps").click()
 expect(panel.get_by_role("heading",name="Adjust your availability when ready")).to_be_visible()
 assert state["profile"]["skills"]==["AutoCAD"]
 print("PASS higher studies, unsupported role, edited skills and zero-hours pause")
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
 assert state["profile"]["skills"]==[] and state["profile"]["dreamRole"] is None and state["profile"]["nextGoal"]==""
 expect(page.get_by_role("region",name="Optional onboarding evidence")).to_have_count(0)
 print("PASS completely optional skills, resume, project evidence and career goal")
 state["profile"]=None
 visit(page,"/profile-setup")
 page.get_by_role("button",name="Save profile & open Project Intelligence").click()
 expect(page).to_have_url(origin+"/projects")
 assert state["profile"]["skills"]==[]
 state["profile"]=None
 visit(page,"/profile-setup")
 page.get_by_label("Display name (fictional for testing)").press("Enter")
 expect(page).to_have_url(origin+"/dashboard")
 expect(page.get_by_role("region",name="Optional onboarding evidence")).to_have_count(0)
 print("PASS setup portfolio shortcut and normal Enter submit remain distinct")
 assert not errors,errors
 assert not unexpected,unexpected
 browser.close()
server.shutdown()
