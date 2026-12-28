"""Read-only synthetic UI audit. No provider requests, no mutations; evidence JSON & PNGs."""
import os,json,urllib.parse,re,sys
from pathlib import Path
from playwright.sync_api import sync_playwright
from PIL import Image,ImageDraw
import resumeCenterBrowserSmoke as base
from interviewPracticeBrowserSmoke import public as bank
root=Path(__file__).resolve().parents[2]/"evidence"/("hosted" if base.HOSTED else "local");root.mkdir(parents=True,exist_ok=True)
paths=["/","/register","/verify-email","/reset-password","/profile-setup","/dashboard","/copilot","/career-explorer","/roadmap","/skill-gap","/resources","/project-intelligence","/project-intelligence/p1","/resume-center","/resume-center?view=builder","/resume-center?tab=ats","/resume-refinement","/interview-prep","/jobs","/jobs?mode=analyze","/internships","/application-tracker","/progress","/profile","/profile/edit","/notifications","/help-feedback","/settings","/settings?section=account","/settings?section=notifications"]
widths=[320,360,390,768,1024,1280,1440,1920]
profile=dict(base.PROFILE,fullName="Fictional Longer Student Name For Layout Review",currentYear="3rd Year",degree="B.Tech",branch="Computer Science and Engineering",dreamRole="Backend Engineer",nextGoal="FIND_INTERNSHIP",graduationYear=2028,weeklyHours=5,skills=["Java","SQL","Git","Python","JavaScript","HTML","CSS","Docker","Testing","Linux","REST APIs"],interests=["Robotics","Accessible software","Product design"])
roles=["Backend Engineer","Frontend Engineer","Software Engineer","AI/ML Engineer","Data Scientist","Data Analyst","DevOps Engineer"]
project={"id":"p1","projectName":"Fictional long technical project for student career readiness and software engineering","status":"IN_PROGRESS","techStack":["Java","Python","SQL","Git","Docker"],"description":"Build a fictional student study tracker. "+("Detailed design notes and explicit tradeoffs. "*10),"individualContribution":"Implemented a synthetic local data flow and checked two cases","completedImprovements":[],"createdAt":"2026-12-27T09:00","updatedAt":"2026-12-28T10:00","publicEvidence":None}
app={"id":"a1","company":"Fictional Research and Engineering Organization","role":"Backend Engineering Internship and Software Systems","status":"INTERVIEW","opportunityType":"INTERNSHIP","revision":1,"archive":False,"savedDate":"2026-12-21","applicationDate":"2026-12-24","deadline":"2027-01-04","tasks":[{"id":"t1","title":"Prepare a fictional API exercise","dueDate":"2027-01-02","completed":False}],"rounds":[{"id":"r1","title":"Fictional technical discussion","type":"TECHNICAL_INTERVIEW","status":"SCHEDULED","date":"2027-01-02"}],"statusHistory":[]}
plan={"status":"READY","targetRole":"Backend Engineer","supportedRoles":roles,"planToken":"synthetic-plan","milestones":[{"id":"step1","title":"Practice SQL","category":"foundation","description":"Try a small fictional example","completed":False},{"id":"step2","title":"Practice Testing","category":"specialization","description":"Review one normal and edge case","completed":False},{"id":"step3","title":"Build a role-relevant project","category":"project","description":"Apply your practiced skills","completed":False}]}
match={"analysisStatus":"READY","targetRole":"Backend Engineer","supportedRoles":roles,"currentSkills":profile["skills"],"saved":True,"reportInputHash":"fictional","rubricVersion":"synthetic-v1","matchedSkills":["Java","Git"],"missingSkills":["SQL","Testing"],"prioritySkills":["SQL","Testing"],"coreSkills":["SQL","Testing"],"advancedSkills":[],"unmappedSkills":[],"learningOrder":[{"skill":"SQL","step":1},{"skill":"Testing","step":2}],"skillMatchPercentage":33,"scoreExplanation":"Synthetic declared checks, not mastery.","topInsights":["Try one practical example."],"employerExpectations":[],"industryAdvice":[],"commonMistakes":[],"recommendedProjects":[],"recommendedResources":[],"recommendedCertifications":[]}
record={"id":"bf02d7ac-1abb-4bbd-96b4-f01a02658d2c","title":"Fictional course completion","type":"COURSE","issuer":"Fictional institute","issueDate":"2026-12-01","expiryDate":None,"credentialId":"","verificationUrl":None,"skills":["Java"],"description":""}
scenario="populated";errors=[];unexpected=[];calls=[];current=""
def fulfill(route,data,status=200):return route.fulfill(status=status,content_type="application/json",body=json.dumps(data))
def respond(route,origin):
 req=route.request;url=urllib.parse.urlsplit(req.url);path=url.path
 if f"{url.scheme}://{url.netloc}"!=origin:unexpected.append([current,"outside",req.url]);return route.abort()
 if not path.startswith("/api/"):return route.continue_()
 calls.append([current,req.method,path])
 if req.method!="GET":unexpected.append([current,req.method,path]);return fulfill(route,{},501)
 if path=="/api/auth/me":return fulfill(route,{} if current in ("/","/register","/verify-email","/reset-password") else dict(base.ACCOUNT,fullName=profile["fullName"]),401 if current in ("/","/register","/verify-email","/reset-password") else 200)
 if path.startswith("/api/student-profile/"):return fulfill(route,profile if scenario=="populated" else {},200 if scenario=="populated" else 404 if scenario=="empty" else 503)
 if path=="/api/career/skill-gap/me":return fulfill(route,match if scenario=="populated" else {"analysisStatus":"ROLE_REQUIRED","supportedRoles":roles,"currentSkills":[]},503 if scenario=="error" else 200)
 if path=="/api/roadmap/me":return fulfill(route,plan if scenario=="populated" else {"status":"ROLE_REQUIRED","targetRole":"","supportedRoles":roles,"milestones":[],"message":"Choose a role when ready."},503 if scenario=="error" else 200)
 if path=="/api/resources/me":return fulfill(route,{"status":"READY","supportedRoles":roles,"targetRole":"Backend Engineer","cards":[{"topic":"SQL","title":"Practice SQL","state":"NEXT","phase":1}],"nextAction":"Practice SQL"},503 if scenario=="error" else 200)
 if path=="/api/portfolio/me":return fulfill(route,[project] if scenario=="populated" else [],503 if scenario=="error" else 200)
 if path=="/api/portfolio/me/p1":return fulfill(route,project if scenario=="populated" else {},200 if scenario=="populated" else 404 if scenario=="empty" else 503)
 if path=="/api/applications/me":return fulfill(route,[app] if scenario=="populated" else [],503 if scenario=="error" else 200)
 if path=="/api/resume-analysis/me":
  base.STATE["mode"]="ready" if scenario=="populated" else "missing" if scenario=="empty" else "error";return base.response(route,origin)
 if path=="/api/opportunities/context":return fulfill(route,{"configured":False,"roles":roles,"cities":["India","Hyderabad","Visakhapatnam","Bengaluru"],"suggestedRole":"Backend Engineer","declaredSkillCount":len(profile["skills"]),"hasProfile":True,"recognizedRole":True,"dailyAttemptCap":5,"providerMonthlyCap":200},503 if scenario=="error" else 200)
 if path=="/api/interview-practice/bank":return fulfill(route,bank,503 if scenario=="error" else 200)
 if path=="/api/career-explorer/saved" and not base.HOSTED:return fulfill(route,{"revision":0,"entries":[],"preferences":[]})
 if path=="/api/professional-records/me" and not base.HOSTED:return fulfill(route,{"revision":1,"entries":[record] if scenario=="populated" else []})
 if path=="/api/resume-builder/draft" and not base.HOSTED:return fulfill(route,{"draftId":None,"revision":0,"draft":None,"updatedAt":None})
 if path=="/api/help-feedback/me" and not base.HOSTED:return fulfill(route,{"revision":0,"entries":[]})
 if path=="/api/interview-practice/sessions" and not base.HOSTED:return fulfill(route,[])
 if path=="/api/ai/copilot/status" and not base.HOSTED:return fulfill(route,{"enabled":False,"provider":"GroqCloud","model":None,"message":"Synthetic disabled","retainedLimit":10})
 if path in ("/api/ai/copilot/results","/api/ai/copilot/threads") and not base.HOSTED:return fulfill(route,[])
 if path=="/api/resume-portfolio" and not base.HOSTED:return fulfill(route,[{"recordId":"bf02d7ac-1abb-4bbd-96b4-f01a02658d2c","label":"Fictional portfolio resume","fileName":"Fictional_resume.pdf","uploadedAt":"2026-12-27T09:00","pageCount":2,"pagesWithUsableText":2,"textAvailable":True}] if scenario=="populated" else [])
 return base.response(route,origin)
inspect="""()=>{ const visible=e=>e.getClientRects().length&&getComputedStyle(e).visibility==='visible'&&getComputedStyle(e).display!=='none'&&!e.closest('[hidden],[aria-hidden=true],.resume-builder-print-portal'); const main=document.querySelector('#student-workspace-content')||document.documentElement;
 const bad=[]; const inputs=[...document.querySelectorAll('input:not([type=hidden]),select,textarea,button')].filter(visible); const name=e=>(e.getAttribute('aria-label')||e.getAttribute('aria-labelledby')||[...(e.labels||[])].map(l=>l.innerText).join(' ')||e.innerText||e.title||'').trim();
 const unnamed=inputs.filter(e=>!name(e)&&(!e.closest('label')||!e.closest('label').innerText.trim())).slice(0,15).map(e=>({tag:e.tagName,outer:e.outerHTML.slice(0,180)}));
 const limbs=[...main.querySelectorAll('h1,h2,h3,p,button,a,input,select,textarea,article,section,table')].filter(visible);const bounds=main.getBoundingClientRect();
 for(const e of limbs){const b=e.getBoundingClientRect();if(b.width<1||b.height<1)continue;if(b.left<bounds.left-3||b.right>bounds.right+3){const parent=e.closest('[style*=overflow],.overflow-auto,.overflow-x-auto,.explorer-compare-wrap');if(parent&&parent!==e)continue;bad.push({tag:e.tagName,text:(e.innerText||e.getAttribute('aria-label')||'').trim().slice(0,90),class:e.className?.toString().slice(0,90),left:Math.round(b.left),right:Math.round(b.right)});if(bad.length>=12)break}}
 const headings=[...document.querySelectorAll('h1')].filter(visible).map(e=>e.innerText.trim().slice(0,120));
 return {heading:headings,mainOverflow:main.scrollWidth-main.clientWidth,documentOverflow:document.documentElement.scrollWidth-innerWidth,unnamed,overflow:bad,body:document.body.innerText.trim().slice(0,130),alerts:[...document.querySelectorAll('[role=alert]')].filter(visible).map(e=>e.innerText.slice(0,100))}; }"""
def run(origin):
 global current,scenario
 rows=[]
 with sync_playwright() as pw:
  browser=pw.chromium.launch(executable_path=os.environ["CAREEROS_BROWSER_EXECUTABLE"],args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1440,"height":900},reduced_motion="reduce");ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:errors.append([current,str(e)]))
  for path in paths:
   current=path;name=path.strip("/").replace("/","-").replace("?","_").replace("=","-") or "login"
   page.set_viewport_size({"width":1440,"height":900})
   page.goto(origin+path,wait_until="domcontentloaded",timeout=60000)
   try:page.locator("h1").filter(visible=True).first.wait_for(timeout=15000)
   except Exception:pass
   page.wait_for_timeout(350)
   for theme in ["light","dark"]:
    page.evaluate("theme=>document.documentElement.dataset.careerTheme=theme",theme)
    for width in widths:
     page.set_viewport_size({"width":width,"height":900 if width>=1024 else 844});page.wait_for_timeout(45)
     info=page.evaluate(inspect);rows.append({"route":path,"theme":theme,"width":width,**info})
     if width in (390,1440):page.screenshot(path=str(root/f"{name}-{theme}-{width}.png"),animations="disabled",timeout=15000)
   print("AUDIT",path, "overflow", [(r["width"],r["theme"],r["mainOverflow"]) for r in rows if r["route"]==path and r["mainOverflow"]>2],flush=True)
   (root/"results.json").write_text(json.dumps({"rows":rows,"errors":errors,"unexpected":unexpected+base.UNEXPECTED,"calls":calls},indent=2))
  for scenario in ["empty","error"]:
   for path in ["/dashboard","/profile","/roadmap","/skill-gap","/resources","/project-intelligence","/resume-center","/application-tracker","/jobs","/progress"]:
    current=path;name=path.strip("/").replace("/","-")
    page.set_viewport_size({"width":390,"height":844});page.goto(origin+path,wait_until="domcontentloaded",timeout=60000)
    try:page.locator("h1").filter(visible=True).first.wait_for(timeout=15000)
    except Exception:pass
    page.wait_for_timeout(350);page.evaluate("document.documentElement.dataset.careerTheme='dark'")
    rows.append({"route":path,"scenario":scenario,"theme":"dark","width":390,**page.evaluate(inspect)})
    page.screenshot(path=str(root/f"{name}-{scenario}-dark-390.png"),animations="disabled")
  browser.close()
 (root/"results.json").write_text(json.dumps({"rows":rows,"errors":errors,"unexpected":unexpected+base.UNEXPECTED,"calls":calls},indent=2))
 for theme in ("light","dark"):
  for width in (390,1440):
   images=[]
   for path in paths:
    name=path.strip("/").replace("/","-").replace("?","_").replace("=","-") or "login"
    f=root/f"{name}-{theme}-{width}.png"
    if f.exists():images.append((name,Image.open(f).convert("RGB")))
   tilew=220 if width==390 else 360;tileh=500 if width==390 else 240;cols=5 if width==390 else 4
   for start in range(0,len(images),12):
    block=images[start:start+12];out=Image.new("RGB",(cols*tilew,((len(block)+cols-1)//cols)*tileh),"#dddddd");d=ImageDraw.Draw(out)
    for i,(name,img) in enumerate(block):
     img.thumbnail((tilew-4,tileh-25));x=i%cols*tilew;y=i//cols*tileh;d.text((x+3,y+3),name[:38],fill="black");out.paste(img,(x+2,y+22))
    out.save(root/f"contact-{theme}-{width}-{start//12}.jpg")
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
