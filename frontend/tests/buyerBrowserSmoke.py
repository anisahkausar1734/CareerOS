import json, threading, urllib.parse, os, sys
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from playwright.sync_api import sync_playwright, expect
from pathlib import Path

root=Path(os.environ.get("CAREEROS_THEME_DIST",str(Path(__file__).resolve().parent.parent/"dist")))
class SPA(SimpleHTTPRequestHandler):
 def __init__(self,*args,**kwargs):super().__init__(*args,directory=str(root),**kwargs)
 def do_GET(self):
  if not (root / self.path.split("?")[0].strip("/")).is_file():self.path="/index.html"
  super().do_GET()
 def log_message(self,*a):pass
server=ThreadingHTTPServer(("127.0.0.1",0),SPA)
threading.Thread(target=server.serve_forever,daemon=True).start()
origin="http://127.0.0.1:"+str(server.server_port)
roles=["Backend Engineer","Frontend Engineer","AI/ML Engineer","Full-stack Engineer","Software Engineer","Data Scientist","Data Analyst","Data Engineer","DevOps Engineer","Cybersecurity Engineer","Mobile Engineer"]
account={"email":"buyer-pilot@example.test","fullName":"Synthetic Student","role":"STUDENT","emailVerified":True}
profile={"id":"synthetic-id","email":account["email"],"fullName":"Synthetic Student","degree":"B.Tech","branch":"CSE","currentYear":"1st Year","exploring":True,"dreamRole":None,"skills":["Java"],"interests":["robotics"],"weeklyHours":4,"hasResume":False}
state={"auth":True,"profile":profile,"profileError":None,"projects":[],"applications":[],"recordsError":False,"ready":False,"checked":False,"savedSkill":False,"resumeReady":False}
errors=[];unexpected=[];network=[];reports=[]
def respond(route):
 req=route.request;parts=urllib.parse.urlparse(req.url);path=parts.path;method=req.method
 if not req.url.startswith(origin):unexpected.append(req.url);route.abort();return
 if not path.startswith("/api/"):route.continue_();return
 network.append((method,path));data=None;status=200
 if path=="/api/auth/me":data=account if state["auth"] else {};status=200 if state["auth"] else 401
 elif path=="/api/auth/csrf":data={"token":"mock-csrf","headerName":"X-CSRF-TOKEN"}
 elif path=="/api/auth/login":state["auth"]=True;data=account
 elif path=="/api/auth/logout":state["auth"]=False;data={}
 elif path.startswith("/api/student-profile"):
  if method in ("POST","PUT"):
   state["profile"]=dict(req.post_data_json,id="synthetic-id",hasResume=False);data=state["profile"]
  elif state["profileError"]:status=state["profileError"];data={}
  elif state["profile"] is None:status=404;data={}
  else:data=state["profile"]
 elif path=="/api/career/skill-gap/me":
  data={"analysisStatus":"ROLE_REQUIRED","scoreExplanation":"Choose a role when ready.","supportedRoles":roles,"currentSkills":["Java"]}
  if state["ready"]:
   if method=="POST":state["savedSkill"]=True
   data.update(analysisStatus="READY",targetRole="Backend Engineer",skillMatchPercentage=33,currentStage="Foundational coverage",rubricVersion="synthetic-v1",scoreExplanation="Synthetic checklist, not verified skill.",saved=state["savedSkill"],missingSkills=["SQL"],prioritySkills=["SQL"],matchedSkills=["Java"],coreSkills=["Java","SQL"],unmappedSkills=[],foundationSkills=["SQL"],advancedSkills=[],learningOrder=[{"step":1,"skill":"SQL","estimatedDuration":"At your pace"}],topInsights=[],employerExpectations=[],industryAdvice=[],commonMistakes=[],recommendedProjects=[],recommendedResources=[],recommendedCertifications=[])
 elif path in ("/api/roadmap/me","/api/roadmap/me/progress"):
  data={"status":"ROLE_REQUIRED","message":"Choose a role when ready.","targetRole":"","supportedRoles":roles,"milestones":[]}
  if state["ready"]:
   if method=="POST":state["checked"]=req.post_data_json["completed"]
   data.update(status="READY",targetRole="Backend Engineer",planToken="synthetic-plan",skillCoverage=33,completionPercentage=100 if state["checked"] else 0,completedCount=int(state["checked"]),nextAction="Practice SQL",projects=["Synthetic project"],resources=["SQL documentation"],milestones=[{"id":"synthetic-step","phase":1,"category":"foundation","title":"Practice SQL","description":"Try an example", "completed":state["checked"]}])
 elif path=="/api/resume-analysis/me":
  data={"status":"RESUME_REQUIRED","message":"No PDF recorded.","checklist":[],"targetRole":"","roleMentions":[],"roleNotFound":[],"profileMentions":[],"profileNotFound":[]}
  if state["resumeReady"]:data.update(status="READY",version="synthetic-v1",targetRole="Backend Engineer",academicStage="3rd Year",uploadedAt="2026-12-23T00:00:00",reviewScore=60,roleCoverage=50,profileCoverage=100,checklist=[{"title":"Projects","found":True,"guidance":"Document projects."},{"title":"Education","found":False,"guidance":"Add education."}],roleMentions=["Java"],roleNotFound=["SQL"],profileMentions=["Java"],strengths=["Project signal"],gaps=["Education section"],summary="Synthetic document evidence",narrative="Reviewed synthetic text only.",nextMilestone="Practice SQL")
 elif path=="/api/resources/me":
  data={"status":"READY" if state["ready"] else "ROLE_REQUIRED","message":"Synthetic reviewed resources","targetRole":"Backend Engineer" if state["ready"] else "","resources":[],"supportedRoles":roles,
        "nextAction":"Practice SQL" if state["ready"] else None,"cards":[{"title":"Practice SQL","topic":"SQL","state":"NEXT","phase":1}] if state["ready"] else [{"title":"Practice Python","topic":"Python","state":"STARTER"},{"title":"Practice Git","topic":"Git","state":"STARTER"}]}
 elif path=="/api/opportunities/context":data={"configured":False,"suggestedRole":"Software Engineer","roles":roles,"cities":["India","Hyderabad"],"hasProfile":True,"recognizedRole":False,"declaredSkillCount":1,"dailyAttemptCap":5,"providerMonthlyCap":200}
 elif path.startswith("/api/portfolio/me"):
  key="projects"
  if state["recordsError"] and method=="GET":status=503;data={}
  elif method=="POST":data=dict(req.post_data_json,id="p1");state[key].append(data)
  elif method=="PUT":data=dict(req.post_data_json,id="p1");state[key]=[data]
  elif method=="DELETE":data={};state[key]=[]
  elif path.endswith("/me"):data=state[key]
  else:data=next((p for p in state[key] if p["id"]==path.rsplit("/",1)[-1]),None);status=200 if data else 404
 elif path.startswith("/api/applications"):
  key="applications"
  if state["recordsError"] and method=="GET":status=503;data={}
  elif method=="POST":data=dict(req.post_data_json,id="a1",savedDate="2026-12-23");state[key].append(data)
  elif method=="PUT":data=dict(req.post_data_json,id="a1");state[key]=[data]
  elif method=="DELETE":data={};state[key]=[]
  else:data=state[key]
 elif path.startswith("/api/"):status=501;data={"message":"unimplemented synthetic route"};unexpected.append(method+" "+path)
 route.fulfill(status=status,content_type="application/json",body=json.dumps(data))
def visit(page,path):
 page.goto(origin+path,wait_until="networkidle")
 page.wait_for_timeout(100)
 body=page.locator("body").inner_text()
 assert "r\u00e9sum\u00e9" not in body.lower(),"Accented Resume spelling on "+path
 return body
def check(condition,label):
 assert condition,label
 reports.append("PASS "+label);print("PASS "+label,flush=True)
with sync_playwright() as p:
 print("Launching Chromium",flush=True);browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE") or None,args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"],headless=True,timeout=10000);print("Browser launched",flush=True)
 context=browser.new_context(viewport={"width":1440,"height":900})
 context.route("**/*",respond)
 page=context.new_page()
 page.on("pageerror",lambda e:errors.append(str(e)))
 paths=["/dashboard","/profile","/profile/edit","/skill-gap","/roadmap","/resources","/projects","/project-intelligence","/resume-center","/ats","/resume-refinement","/jobs","/internships","/internship-analyzer","/application-tracker","/interview-prep","/progress","/copilot","/copilot?tab=guidance","/account-security","/company-readiness","/mentor"]
 if "--light-theme-snapshot" in sys.argv:
  import hashlib
  snapshots={}
  for path in paths:
   visit(page,path)
   values=page.evaluate("""()=>[...document.querySelectorAll('main,aside,header,.career-panel,.home-panel,.skill-development-card,.skill-development-subcard,button,a,input,select,textarea,h1,h2,h3')].filter(e=>e.getClientRects().length&&getComputedStyle(e).visibility!=='hidden').map(e=>{const s=getComputedStyle(e);return [e.tagName,s.color,s.backgroundColor,s.backgroundImage,s.borderTopColor,s.outlineColor,s.fontSize,s.borderRadius]})""")
   snapshots[path]={"count":len(values),"sha256":hashlib.sha256(json.dumps(values).encode()).hexdigest()}
  print("LIGHT_SNAPSHOT "+json.dumps(snapshots,sort_keys=True),flush=True)
  check(not errors and not unexpected,"light snapshots without errors or external requests")
  browser.close();sys.exit(0)
 if "--theme-only" in sys.argv:
  visit(page,"/dashboard")
  switch=page.get_by_role("button",name="Dark mode",exact=True)
  expect(switch).to_have_attribute("aria-pressed","false")
  light=page.locator(".home-shell").evaluate("(e)=>({bg:getComputedStyle(e).backgroundColor,color:getComputedStyle(e).color})")
  check(light=={"bg":"rgb(247, 248, 252)","color":"rgb(32, 35, 56)"},"original light dashboard palette preserved")
  switch.focus();switch.press("Space")
  expect(switch).to_have_attribute("aria-pressed","true")
  check(page.evaluate("document.documentElement.dataset.careerTheme")=="dark","keyboard toggle enables dark theme")
  check(page.evaluate("localStorage.getItem('careeros-theme')")=="dark","device-only preference stored")
  page.reload(wait_until="networkidle")
  expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
  check(True,"dark preference persists reload")
  action=page.locator(".home-primary").first
  base_color=action.evaluate("(e)=>getComputedStyle(e).backgroundColor")
  action.hover();page.wait_for_timeout(220)
  hover_color=action.evaluate("(e)=>getComputedStyle(e).backgroundColor")
  check(base_color=="rgb(99, 83, 207)" and hover_color=="rgb(85, 68, 185)","dark lavender action and hover palette")
  focus_toggle=page.get_by_role("button",name="Dark mode",exact=True)
  focus_toggle.focus();page.keyboard.press("Tab");page.keyboard.press("Shift+Tab")
  check(focus_toggle.evaluate("(e)=>getComputedStyle(e).outlineColor")=="rgb(194, 183, 255)" and focus_toggle.evaluate("(e)=>getComputedStyle(e).outlineStyle")!="none","dark keyboard focus outline remains visible")
  def inspect_theme():
   return page.evaluate(r"""()=>{
    const numbers=s=>(s.match(/[\d.]+/g)||[]).map(Number);
    const lum=c=>c.slice(0,3).map(v=>v/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4).reduce((a,v,i)=>a+v*[.2126,.7152,.0722][i],0);
    const bg=e=>{let n=e;while(n){const st=getComputedStyle(n),cs=numbers(st.backgroundColor);if(cs.length>=3&&(cs.length===3||cs[3]>=.9))return cs;n=n.parentElement}return [17,19,30]};
    const visible=e=>e.getClientRects().length>0&&getComputedStyle(e).visibility!=="hidden";
    const h=[...document.querySelectorAll("h1")].filter(visible);
    const contrast=e=>{const fg=numbers(getComputedStyle(e).color),base=bg(e);return {ratio:(Math.max(lum(fg),lum(base))+.05)/(Math.min(lum(fg),lum(base))+.05),text:(e.innerText||e.getAttribute("aria-label")||e.getAttribute("placeholder")||"").trim().slice(0,80)}};
    const headings=h.map(contrast);
    const controls=[...document.querySelectorAll("button,a,input:not([type=checkbox]):not([type=radio]):not([type=file]),select,textarea,.skill-development-tag,.home-stage,.home-welcome")].filter(e=>visible(e)&&!e.disabled&&getComputedStyle(e).opacity>=.9).map(contrast).filter(x=>x.text.length>0);
    const weakControls=controls.filter(x=>x.ratio<4.5);
    const surfaceColors=[...document.querySelectorAll(".career-panel,.home-panel,.home-topbar,.career-sidebar,.career-auth-card,.career-hero,.home-hero")].filter(visible).map(e=>bg(e));
    const surfaces=surfaceColors.map(lum);
    const tintedSurfaces=surfaceColors.filter(c=>Math.max(...c.slice(0,3))-Math.min(...c.slice(0,3))>2);
    return {heading:headings,weakControls,controlCount:controls.length,brightSurfaces:surfaces.filter(v=>v>.25).length,tintedSurfaces:tintedSurfaces.length,body:lum(bg(document.body)),width:document.documentElement.scrollWidth,viewport:innerWidth}
   }""")
  for path in paths:
   visit(page,path);result=inspect_theme()
   check(result["body"]<.10 and result["brightSurfaces"]==0 and result["tintedSurfaces"]==0 and all(h["ratio"]>=4.5 for h in result["heading"]),"dark desktop surface/heading contrast "+path+" "+str(result["heading"]))
   check(result["controlCount"]>0 and not result["weakControls"],"dark desktop readable controls "+path+" "+str(result["weakControls"]))
  state["profile"]=dict(profile,exploring=False,dreamRole="Backend Engineer")
  state["ready"]=True;state["resumeReady"]=True
  for path in ["/dashboard","/profile/edit","/skill-gap","/roadmap","/resources","/resume-center","/ats","/resume-refinement","/copilot?tab=insights","/copilot?tab=guidance"]:
   visit(page,path);result=inspect_theme()
   check(result["brightSurfaces"]==0 and result["tintedSurfaces"]==0 and all(h["ratio"]>=4.5 for h in result["heading"]),"dark populated evidence view "+path)
   check(result["controlCount"]>0 and not result["weakControls"],"dark populated readable controls "+path+" "+str(result["weakControls"]))
   if path=="/dashboard" and os.environ.get("CAREEROS_DARK_PREVIEW"):page.screenshot(path=os.environ["CAREEROS_DARK_PREVIEW"],full_page=False)
  state["profile"]=profile;state["ready"]=False;state["resumeReady"]=False
  page.set_viewport_size({"width":390,"height":844})
  for path in paths:
   visit(page,path);result=inspect_theme()
   check(result["width"]<=result["viewport"]+2 and result["brightSurfaces"]==0 and result["tintedSurfaces"]==0 and not result["weakControls"],"dark mobile layout/controls "+path+" "+str(result["weakControls"]))
  state["auth"]=False
  visit(page,"/");expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
  result=inspect_theme()
  check(result["body"]<.10 and result["brightSurfaces"]==0 and result["tintedSurfaces"]==0 and not result["weakControls"],"dark sign-in matches device preference and readable controls "+str(result["weakControls"]))
  for path in ["/register","/verify-email","/reset-password"]:
   visit(page,path);result=inspect_theme()
   check(result["body"]<.1 and all(h["ratio"]>=4.5 for h in result["heading"]) and not result["weakControls"],"dark closed-pilot auth route "+path+" "+str(result["weakControls"]))
  visit(page,"/")
  page.get_by_role("button",name="Dark mode",exact=True).click()
  expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","false")
  check(page.evaluate("localStorage.getItem('careeros-theme')")=="light","return to light saved")
  page.reload(wait_until="networkidle");expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","false")
  check(True,"light preference persists reload")
  state["auth"]=True;visit(page,"/dashboard");check(page.locator(".home-shell").evaluate("(e)=>({bg:getComputedStyle(e).backgroundColor,color:getComputedStyle(e).color})")==light,"light palette unchanged after toggling back")
  check(not errors and not unexpected,"no uncaught errors or unhandled/external network")
  print("Theme checks complete. Mocked API calls:",len(network));browser.close();sys.exit(0)
 for path in paths:
  body=visit(page,path)
  check(len(body)>100 and len(page.locator("h1").all())>=1,"desktop render "+path)
 check(not errors,"desktop renders without uncaught errors")
 visit(page,"/dashboard")
 page.get_by_role("link",name="Start your next action").click()
 page.wait_for_url("**/roadmap?view=explore");expect(page.get_by_role("heading",name="Explore career directions",exact=True)).to_be_visible()
 page.get_by_role("button",name="Compare any two").click()
 check(page.get_by_text("Compare career directions",exact=True).is_visible(),"hero action opens role comparison")
 check(page.locator("#explore-role-0").count()==1 and page.locator("#explore-role-1").count()==1,"two role controls")
 page.locator("#explore-role-1").select_option("Data Analyst")
 check(page.get_by_text("Summarize a fictional dataset",exact=False).is_visible(),"comparison updates on selection")
 for year in ["1st Year","2nd Year","3rd Year","4th Year"]:
  state["profile"]=dict(profile,currentYear=year,exploring=False,dreamRole="Backend Engineer")
  body=visit(page,"/dashboard")
  check(year in body and page.get_by_role("link",name="Start your next action").count()==1,"year dashboard "+year)
  links=page.locator("#home-actions a").evaluate_all("(items)=>items.map(a=>a.getAttribute('href'))")
  check(not any(x in ("/jobs","/internships","/resume-center") for x in links),"hosted action capability "+year)
 state["profile"]=dict(profile,exploring=False,dreamRole="Backend Engineer")
 state["ready"]=True
 visit(page,"/skill-gap")
 page.get_by_role("button",name="Continue to Career Roadmap").first.click()
 expect(page).to_have_url(origin+"/roadmap")
 check(state["savedSkill"],"selected role skill gap report save")
 visit(page,"/roadmap")
 page.get_by_role("checkbox",name="Practice SQL completed",exact=True).click()
 expect(page.get_by_text("Milestone checked and saved privately.")).to_be_visible()
 check(state["checked"],"selected role roadmap milestone save")
 visit(page,"/roadmap")
 expect(page.get_by_role("checkbox",name="Practice SQL completed",exact=True)).to_be_checked()
 check(True,"roadmap milestone retained after reload via mock API")
 state["ready"]=False
 state["profile"]=dict(profile,exploring=False,dreamRole="Frontend Engineer")
 visit(page,"/interview-prep")
 check(page.get_by_label("Role",exact=True).input_value()=="Frontend Engineer","interview uses actual supported role")
 page.get_by_role("button",name="Generate Questions").click()
 page.get_by_role("button",name="Show Hint").first.click()
 check(page.get_by_text("Hint:",exact=False).first.is_visible(),"interview hint opens")
 state["profileError"]=503
 body=visit(page,"/profile")
 check("could not be loaded" in body and page.get_by_role("button",name="Retry").is_visible(),"profile failure state")
 state["profileError"]=None;state["profile"]=None
 body=visit(page,"/profile")
 check("Set up my profile" in body,"profile 404 recovery")
 body=visit(page,"/profile/edit")
 page.wait_for_url("**/profile-setup");expect(page.locator("main h1")).to_contain_text("Make CareerOS yours")
 check("Make CareerOS yours" in page.locator("body").inner_text(),"edit 404 routes to onboarding")
 page.get_by_label("Academic year").select_option("2nd Year")
 page.get_by_role("button",name="Start my plan").click()
 page.wait_for_url("**/dashboard")
 expect(page.locator("main h1")).to_contain_text("Welcome,")
 check(state["profile"]["currentYear"]=="2nd Year" and state["profile"]["exploring"],"onboarding save through actual form")
 state["profile"]=profile
 state["recordsError"]=True
 for path in ["/projects","/application-tracker"]:
  body=visit(page,path)
  check("Records unavailable" in body and "No entries in this view" not in body and "No projects in this view" not in body,"failed records distinct from empty "+path)
 state["recordsError"]=False
 visit(page,"/projects")
 page.get_by_label("Project name").fill("Synthetic study tracker")
 page.get_by_role("button",name="Add project",exact=True).click()
 expect(page.get_by_role("heading",name="Synthetic study tracker")).to_be_visible()
 check(len(state["projects"])==1,"portfolio create through actual form")
 page.get_by_role("button",name="Edit / archive").click()
 page.get_by_label("Project name").fill("Synthetic revised tracker")
 page.get_by_role("button",name="Save changes").click()
 expect(page.get_by_role("heading",name="Synthetic revised tracker")).to_be_visible()
 check(state["projects"][0]["projectName"]=="Synthetic revised tracker","portfolio edit persisted to mock API")
 page.once("dialog",lambda d:d.accept())
 page.get_by_role("button",name="Delete",exact=True).click()
 expect(page.get_by_text("No projects in this view",exact=False)).to_be_visible()
 check(not state["projects"],"portfolio delete through confirmation")
 visit(page,"/application-tracker")
 page.get_by_label("Company",exact=True).fill("Fictional Corp")
 page.get_by_label("Role",exact=True).fill("Sample intern")
 page.get_by_role("button",name="Save to tracker").click()
 expect(page.get_by_role("heading",name="Sample intern")).to_be_visible()
 check(len(state["applications"])==1,"tracker create through actual form")
 page.get_by_role("button",name="Edit / update status").click()
 page.get_by_label("Status (your update)").select_option("INTERVIEW")
 page.get_by_role("button",name="Save changes").click()
 expect(page.get_by_text("INTERVIEW",exact=True).last).to_be_visible()
 check(state["applications"][0]["status"]=="INTERVIEW","tracker update through actual form")
 page.once("dialog",lambda d:d.accept())
 page.get_by_role("button",name="Delete",exact=True).click()
 expect(page.get_by_text("No entries in this view",exact=False)).to_be_visible()
 check(not state["applications"],"tracker delete through confirmation")
 visit(page,"/resume-refinement")
 page.get_by_label("Your refined resume text").fill("Built a fictional class project and tested its input validation.")
 page.get_by_role("button",name="Save session version").click()
 expect(page.get_by_text("Version 1 saved for this page session only.")).to_be_visible()
 page.get_by_label("I reviewed the draft and confirm",exact=False).check()
 check(page.get_by_role("button",name="Download text draft").is_enabled(),"resume browser-only draft, version and confirmation")
 visit(page,"/resume-center")
 check(page.locator("input[type=file]").count()==0 and ("uploads are disabled" in page.locator("body").inner_text().lower() or "uploads are closed" in page.locator("body").inner_text().lower()),"hosted upload unavailable before file selection")
 visit(page,"/project-intelligence")
 check(page.get_by_role("button",name="Analyze Project").count()==0,"hosted repository fetch inaccessible")
 visit(page,"/account-security")
 check(page.get_by_role("button",name="Erase my local account").count()==0 and page.get_by_role("button",name="Download my local data").count()==0,"hosted privacy controls inaccessible")
 visit(page,"/jobs")
 check(page.get_by_role("button",name="Search Jobs").is_disabled(),"hosted search disabled")
 for path in paths:
  page.set_viewport_size({"width":390,"height":844});visit(page,path)
  size=page.evaluate("({w:document.documentElement.scrollWidth,v:innerWidth})")
  if size["w"]>size["v"]+2:reports.append("OBSERVED MOBILE OVERFLOW "+path+" "+str(size));print(reports[-1],flush=True)
  else:reports.append("PASS mobile width "+path);print(reports[-1],flush=True)
 check(not errors,"mobile renders without uncaught errors")
 state["auth"]=False;body=visit(page,"/dashboard");page.wait_for_url(origin+"/");expect(page.get_by_role("button",name="Sign in")).to_be_visible()
 check(page.get_by_role("button",name="Sign in").is_visible(),"guest protected route redirects")
 check(page.get_by_role("link",name="Register").count()==0,"pilot login does not advertise disabled registration")
 page.get_by_label("Email Address").fill(account["email"]);page.get_by_label("Password",exact=True).fill("synthetic-fake-password")
 page.get_by_role("button",name="Sign in").click();page.wait_for_url("**/dashboard")
 expect(page.locator("main h1")).to_contain_text("Welcome,");check(True,"synthetic login through normal form")
 page.get_by_label("Account menu for Synthetic Student").click()
 page.get_by_role("button",name="Log out").click()
 page.wait_for_url(origin+"/");expect(page.get_by_role("button",name="Sign in")).to_be_visible()
 check(not state["auth"],"logged out through shared account menu")
 check(not unexpected,"no unhandled API or external network: "+str(unexpected))
 print("\n".join(reports));print("Total API calls, all mocked:",len(network))
 browser.close()
