"""Actual Skill Gap/Progress -> completed practice review, synthetic data only."""
import os,json,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import careerProgressWorkspaceBrowserSmoke as progress
import interviewPracticeBrowserSmoke as practice
ID="12345678-1234-4abc-8abc-123456789abc"
OTHER="12345678-1234-4abc-8abc-123456789abd"
SCOPE=["apt-pct-1","apt-ratio-1","hr-intro-1"]
session={"id":ID,"revision":4,"mode":"GUIDED","status":"COMPLETED","context":{"role":"Backend Engineer","level":"Beginner","targetType":"General preparation"},"bankVersion":practice.bank["version"],"createdAt":progress.stamp(-3600),"updatedAt":progress.stamp(),"completedAt":progress.stamp(),"questionIds":SCOPE,"currentIndex":2,"responses":[]}
for idx,ident in enumerate(SCOPE):
 q=practice.bank_by_id[ident]
 session["responses"].append({"questionId":ident,"state":"ANSWERED","answer":"Fictional written answer" if idx==2 else None,"selectedOption":q["correctOption"] if idx==0 else next((o["id"] for o in q["options"] if o["id"]!=q["correctOption"]),None) if idx==1 else None,"objectiveResult":"CORRECT" if idx==0 else "INCORRECT" if idx==1 else "NOT_SCORED","selfReview":"OK" if idx==2 else None,"bookmarked":False,"note":None})
calls=[]
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path
 if path.startswith("/api/interview-practice"):
  calls.append((req.method,path));assert req.method=="GET"
  if path.endswith("/bank"):return progress.fulfill(route,200,practice.public)
  assert not base.HOSTED
  if path.endswith("/sessions"):return progress.fulfill(route,200,[practice.view(session,False)])
  if path.endswith("/sessions/"+ID):return progress.fulfill(route,200,practice.view(session))
  raise AssertionError("Foreign or unrequested practice detail: "+path)
 if path=="/api/career-explorer/saved":
  calls.append((req.method,path));assert req.method=="GET" and not base.HOSTED
  return progress.fulfill(route,200,{"revision":2,"entries":[{"roleId":"backend-engineer","status":"SHORTLISTED","activityTried":True,"reflection":"PRIVATE REFLECTION NEVER HERE"}],"preferences":["build-software"]})
 if path=="/api/career/skill-gap/me":
  return progress.fulfill(route,200,{"analysisStatus":"READY","targetRole":"Backend Engineer","supportedRoles":["Backend Engineer"],"saved":True,"currentSkills":["Java"],"matchedSkills":["Java"],"missingSkills":["SQL"],"learningOrder":[],"coreSkills":["SQL"],"advancedSkills":[],"unmappedSkills":[]})
 return progress.respond(route,origin)
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
  page.goto(origin+"/skill-gap",wait_until="domcontentloaded",timeout=90000);panel=page.get_by_role("region",name="Recorded assessment evidence");expect(panel).to_be_visible(timeout=45000)
  assert not calls
  if base.HOSTED:
   expect(panel.get_by_text("Closed pilot:",exact=False)).to_be_visible();expect(panel.get_by_role("button",name="Show recorded practice evidence")).to_have_count(0)
  else:
   panel.get_by_role("button",name="Show recorded practice evidence").click();expect(panel.get_by_text("1 / 2 answered objective questions correct",exact=True)).to_be_visible(timeout=45000)
   expect(panel.get_by_text("1 written responses self-reviewed",exact=False)).to_be_visible()
   panel.get_by_role("link",name="Review exact completed session").click()
   expect(page).to_have_url(origin+"/interview-prep?session="+ID)
   topics=page.get_by_role("region",name="Practice evidence by topic");expect(topics).to_be_visible(timeout=45000)
   expect(topics.get_by_text("1 / 1 assessed objective answers correct",exact=True)).to_be_visible();expect(topics.get_by_text("0 / 1 assessed objective answers correct",exact=True)).to_be_visible();expect(topics.get_by_text("1 / 1 written responses self-reviewed",exact=False)).to_be_visible()
  base.check(True,"Skill Gap real separate assessment evidence and exact per-topic completed result, hosted gate")
  before=sum(path.endswith("/sessions/"+ID) for _,path in calls)
  page.goto(origin+"/interview-prep?session="+OTHER,wait_until="domcontentloaded",timeout=90000)
  expect(page.get_by_text("The requested completed practice is unavailable in this account or environment.",exact=True)).to_be_visible(timeout=45000)
  assert not any(path.endswith("/sessions/"+OTHER) for _,path in calls) and sum(path.endswith("/sessions/"+ID) for _,path in calls)==before
  base.check(True,"foreign or unavailable session cannot trigger a private detail request")
  page.goto(origin+"/progress",wait_until="domcontentloaded",timeout=90000);exp=page.get_by_role("region",name="Career exploration record");expect(exp).to_be_visible(timeout=45000)
  assert not any(path=="/api/career-explorer/saved" for _,path in calls)
  if base.HOSTED:expect(exp.get_by_text("Closed pilot:",exact=False)).to_be_visible()
  else:
   exp.get_by_role("button",name="Show saved exploration counts").click();expect(exp.get_by_text("Activities marked tried",exact=True)).to_be_visible(timeout=45000);expect(exp.get_by_text("PRIVATE REFLECTION NEVER HERE",exact=False)).to_have_count(0)
   page.get_by_text("Interview preparation",exact=True).last.click()
   review=page.get_by_role("link",name="Review exact completed session",exact=True);expect(review).to_have_attribute("href","/interview-prep?session="+ID);review.click();expect(page.get_by_role("region",name="Practice evidence by topic")).to_be_visible(timeout=45000)
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
  assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  assert all(m=="GET" for m,_ in calls)
  if base.HOSTED:assert all(path.endswith("/bank") for _,path in calls)
  base.check(True,"Progress actual exploration counts without notes, exact review handoff and mobile dark; no writes/provider calls")
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Assessment evidence: {len(base.PASSES)} browser groups")
