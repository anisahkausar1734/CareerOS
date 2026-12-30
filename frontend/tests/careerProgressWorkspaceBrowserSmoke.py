"""Synthetic local/closed-hosted Career Progress analytics; no real account/provider requests."""
import os,json,uuid,urllib.parse
from datetime import datetime,timedelta,timezone
from zoneinfo import ZoneInfo
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
NOW=datetime.now(timezone.utc);TODAY=NOW.astimezone(ZoneInfo("Asia/Kolkata")).date()
def day(n):return (TODAY-timedelta(days=n)).isoformat()
def stamp(n=0):return (NOW+timedelta(seconds=n)).isoformat().replace("+00:00","Z")
PROGRESS="/api/career-progress";AI="/api/ai/copilot"
ID="f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb";NEW="d78cde93-02ee-4c26-90d7-4d67edfef69e"
METRICS="recordedSkills roleMatchedRequirements roleTotalRequirements roadmapChecked roadmapTotal resumesSaved resumesTextAvailable projectsRecorded projectsMarkedCompleted projectsReviewed projectImprovementChecks interviewSessionsRecorded interviewSessionsCompleted interviewObjectiveAnswered interviewWrittenSelfReviewed applicationsTracked applicationsCurrentlyApplied applicationsCurrentlyInterview applicationsCurrentlyOffer applicationsCurrentlyAccepted applicationsRecordedApplied applicationsWithRecordedDate guidedPlansSaved guidedTasksTotal guidedTasksCompleted".split()
def observation(purpose="GENERAL",old=False):
 m=dict.fromkeys(METRICS,None);m.update(recordedSkills=2 if old else 3,roleMatchedRequirements=1,roleTotalRequirements=2,roadmapChecked=0 if old else 1,roadmapTotal=2,projectsRecorded=1,projectsMarkedCompleted=1,resumesSaved=2,resumesTextAvailable=2,applicationsTracked=1,applicationsRecordedApplied=1,applicationsWithRecordedDate=1,interviewSessionsCompleted=1,interviewSessionsRecorded=1,guidedPlansSaved=1,guidedTasksTotal=2,guidedTasksCompleted=1)
 return {"observedAt":stamp(-86400 if old else 60),"definitionVersion":"career-progress-v1","context":{"academicStage":"Third year","roleStatus":"SUPPORTED","recognizedRole":"Backend Engineer","goal":"FIND_INTERNSHIP","purpose":purpose,"rubricVersion":"reviewed-v1"},"metrics":m,"comparisonKey":("a" if purpose=="GENERAL" else "c")*64,"roadmapKey":"b"*64}
snapshots=[{"id":ID,"revision":1,"observation":observation(old=True)}];history_calls=[];ai_calls=[];record_calls=[];state={"unavailable":False}
base.PROFILE.update(branch="Computer Science",dreamRole="Backend Engineer",exploring=False,nextGoal="FIND_INTERNSHIP",weeklyHours=4,skills=["Java","SQL","Git"],graduationYear=2029)
def fulfill(route,code,data=None):route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data))
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
 if path=="/api/professional-records/me":
  assert not base.HOSTED and method=="GET";record_calls.append(path);return fulfill(route,200,{"revision":1,"entries":[{"id":ID,"type":"CERTIFICATE","title":"Fictional certificate","issuer":"Fictional institute","issueDate":None,"expiryDate":None,"credentialId":"PRIVATE CREDENTIAL MARKER","verificationUrl":None,"skills":[],"description":"PRIVATE NOTE MARKER"}]})
 if path.startswith(PROGRESS):
  assert not base.HOSTED;body=json.loads(req.post_data or "null");history_calls.append((method,path,body))
  if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
  if path==PROGRESS+"/snapshots" and method=="GET":return fulfill(route,200,snapshots)
  if path==PROGRESS+"/current" and method=="GET":return fulfill(route,200,observation(urllib.parse.parse_qs(u.query)["purpose"][0]))
  if path==PROGRESS+"/snapshots" and method=="POST":
   assert set(body)=={"operationId","purpose"};uuid.UUID(body["operationId"]);created={"id":NEW,"revision":1,"observation":observation(body["purpose"])};snapshots.insert(0,created);return fulfill(route,200,created)
  if path==PROGRESS+"/snapshots/"+NEW and method=="DELETE":
   assert urllib.parse.parse_qs(u.query)["expectedRevision"]==["1"];snapshots[:]=[r for r in snapshots if r["id"]!=NEW];return fulfill(route,204)
  raise AssertionError((method,path))
 if path.startswith(AI):
  assert not base.HOSTED;ai_calls.append((method,path))
  if path==AI+"/status":return fulfill(route,200,{"enabled":False,"provider":"GroqCloud","model":None,"message":"Synthetic disabled","retainedLimit":10})
  if path==AI+"/results":return fulfill(route,200,[])
  raise AssertionError("No unauthorized AI request")
 if path=="/api/career/skill-gap/me":return fulfill(route,200,{"analysisStatus":"READY","targetRole":"Backend Engineer","supportedRoles":["Backend Engineer","AI/ML Engineer"],"matchedSkills":["Java"],"missingSkills":["REST APIs"]})
 if path=="/api/roadmap/me":return fulfill(route,200,{"status":"READY","targetRole":"Backend Engineer","milestones":[{"id":"a","completed":True},{"id":"b","completed":False}]})
 if path=="/api/portfolio/me":
  if state["unavailable"]:return fulfill(route,503,{})
  return fulfill(route,200,[{"id":"project-one","projectName":"PRIVATE PROJECT MARKER","status":"COMPLETED","createdAt":day(2)+"T09:00","updatedAt":day(0)+"T09:00","publicEvidence":{"fetchedAt":day(8)+"T09:00"}}])
 if path=="/api/applications/me":return fulfill(route,200,[{"id":"app-one","role":"PRIVATE ROLE MARKER","company":"PRIVATE COMPANY MARKER","status":"APPLIED","opportunityType":"INTERNSHIP","savedDate":day(10),"applicationDate":day(3),"statusHistory":[{"from":"SAVED","to":"APPLIED","at":day(3)+"T10:00"}]}])
 if path=="/api/resume-portfolio" and not base.HOSTED:return fulfill(route,200,[{"recordId":ID,"label":"PRIVATE FILE MARKER","uploadedAt":day(4)+"T10:00","textAvailable":True}])
 if path=="/api/interview-practice/sessions" and not base.HOSTED:return fulfill(route,200,[{"id":ID,"revision":1,"mode":"GUIDED","status":"COMPLETED","context":{"role":"Backend Engineer","level":"Beginner"},"bankVersion":"interview-practice-v1","completedAt":day(5)+"T10:00","summary":{"total":3,"answered":3,"objectiveAnswered":2,"objectiveCorrect":1,"writtenAnswered":1,"selfReviewed":1}}])
 if path=="/api/copilot/plans" and not base.HOSTED:return fulfill(route,200,[{"id":ID,"createdAt":day(6)+"T10:00","plan":{"title":"Fictional plan","tasks":[{"status":"COMPLETED"},{"status":"TODO"}]}}])
 return base.response(route,origin)
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900},accept_downloads=True);ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
  page.goto(origin+"/progress",wait_until="domcontentloaded")
  expect(page.get_by_role("heading",name="Career Progress",exact=True)).to_be_visible(timeout=45000)
  overview=page.get_by_role("region",name="Current progress overview")
  roadmap=overview.locator("article").filter(has_text="Roadmap milestones")
  expect(roadmap.get_by_text("1 / 2",exact=True)).to_be_visible(timeout=45000)
  expect(overview.locator("article").filter(has_text="Projects marked complete").get_by_text("1 / 1",exact=True)).to_be_visible()
  assert not ai_calls and not history_calls and not record_calls
  records=page.locator("details").filter(has=page.get_by_text("Certificates and achievements",exact=True));records.locator("summary").click()
  if base.HOSTED:expect(records.get_by_role("button",name="Show professional record counts")).to_have_count(0)
  else:
   records.get_by_role("button",name="Show professional record counts").click();expect(records.get_by_text("Saved records",exact=True)).to_be_visible();expect(records.locator("dd").first).to_have_text("1");assert len(record_calls)==1 and "PRIVATE" not in records.inner_text()
  base.check(True,"on-demand professional counts only, no private identifiers or hosted request")
  if os.environ.get("CAREEROS_PROGRESS_SCREENSHOT"):
   page.evaluate("document.documentElement.dataset.careerTheme='dark'");page.screenshot(path=os.environ["CAREEROS_PROGRESS_SCREENSHOT"],full_page=True)
  timeline=page.get_by_role("region",name="Career timeline")
  expect(timeline.get_by_text("Application date recorded",exact=True)).to_be_visible(timeout=45000)
  page.get_by_text("Reporting filters & career context",exact=True).click()
  page.get_by_role("button",name="7 days",exact=True).click()
  expect(timeline.get_by_text("Public repository evidence reviewed",exact=True)).to_have_count(0)
  expect(timeline.get_by_text("Project added",exact=True)).to_be_visible()
  expect(roadmap.get_by_text("1 / 2",exact=True)).to_be_visible()
  page.get_by_label("Activity chart & timeline category").select_option("applications")
  expect(timeline.get_by_text("Project added",exact=True)).to_have_count(0)
  expect(timeline.get_by_text("Application date recorded",exact=True)).to_be_visible()
  chart=page.get_by_role("region",name="Recorded activity chart")
  expect(chart.get_by_role("img")).to_have_attribute("aria-label",day(3)+": 1 recorded events")
  page.get_by_role("button",name="Custom dates",exact=True).click()
  expect(page.get_by_role("button",name="Download report",exact=True)).to_be_disabled()
  page.get_by_label("Start date",exact=True).fill(day(4));page.get_by_label("End date",exact=True).fill(day(3))
  expect(page.get_by_role("button",name="Download report",exact=True)).to_be_enabled()
  page.get_by_label("Role to review").select_option("AI/ML Engineer")
  expect(roadmap.get_by_text("Not assessed",exact=True)).to_be_visible();expect(page.get_by_text("Temporary role view:",exact=False)).to_be_visible()
  page.get_by_label("Preparation purpose").select_option("RESEARCH_INTERNSHIP")
  expect(timeline.get_by_text("Application date recorded",exact=True)).to_be_visible()
  base.check(True,"actual current metrics, true dated activity/filter/custom range and alternate role without misleading decline")
  if not base.HOSTED:
   history=page.get_by_role("region",name="Historical progress snapshots");history.get_by_role("button",name="Load saved snapshots").click()
   expect(history.get_by_role("button",name="Save current snapshot")).to_be_disabled()
   page.get_by_label("Role to review").select_option("");page.get_by_label("Preparation purpose").select_option("GENERAL")
   history.get_by_role("button",name="Refresh history and current observation").click()
   history.get_by_label("Compare with an earlier saved observation").select_option(ID)
   expect(history.get_by_text("2 → 3 (+1)",exact=False)).to_be_visible(timeout=45000)
   history.get_by_role("button",name="Save current snapshot").click();expect(history.get_by_text("Saved an observation of current private records.",exact=True)).to_be_visible(timeout=45000)
   history.get_by_role("button",name="Delete selected snapshot").click();expect(history.get_by_text("Snapshot deleted. Current records are unchanged.",exact=True)).to_be_visible(timeout=45000)
   assert len(snapshots)==1 and snapshots[0]["id"]==ID
   base.check(True,"server-only comparison uses matching observation keys, explicit capture/delete on real owner routes")
  else:
   expect(page.get_by_role("region",name="Historical progress snapshots")).to_have_count(0);assert not history_calls
  report=page.locator(".career-progress-print");expect(report).to_have_count(1)
  raw=report.text_content();assert "PRIVATE PROJECT MARKER" not in raw and "PRIVATE ROLE MARKER" not in raw and "PRIVATE COMPANY MARKER" not in raw and "PRIVATE FILE MARKER" not in raw
  with page.expect_download() as downloaded:page.get_by_role("button",name="Download report",exact=True).click()
  download=downloaded.value;assert download.suggested_filename=="careeros-progress-report.txt";text=open(download.path(),encoding="utf-8").read();assert "PRIVATE" not in text and "CareerOS · Career Progress" in text and "Current counts" in text
  page.emulate_media(media="print");expect(report).to_be_visible();page.emulate_media(media="screen")
  state["unavailable"]=True;page.get_by_role("button",name="Refresh progress").click();expect(overview.locator("article").filter(has_text="Projects marked complete").get_by_text("Not assessed",exact=True)).to_be_visible(timeout=45000)
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'");assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
  base.check(True,"private minimal report print/download, unavailable source not zero, mobile dark no overflow")
  link=page.get_by_role("link",name="AI guidance")
  if base.HOSTED:expect(link).to_have_count(0);assert not ai_calls
  else:
   expect(link).to_have_attribute("href","/copilot?tab=guidance&aiFeature=PROGRESS");link.click();expect(page.get_by_text("Feature scope: Career Progress",exact=True)).to_be_visible(timeout=45000)
   assert not any(m!="GET" for m,_ in ai_calls)
  base.check(True,"central AI route enum-only, no automatic provider calls; hosted link absent")
  before=len(history_calls)
  page.goto(origin+"/account-security",wait_until="domcontentloaded",timeout=90000)
  manage=page.get_by_role("link",name="Manage saved progress snapshots",exact=True)
  if base.HOSTED:expect(manage).to_have_count(0)
  else:
   expect(manage).to_be_visible(timeout=45000);expect(manage).to_have_attribute("href","/progress");manage.click()
   expect(page.get_by_role("region",name="Historical progress snapshots")).to_be_visible(timeout=45000)
   assert len(history_calls)==before
  base.check(True,"privacy management link reaches local snapshot workspace without an automatic read/save; hosted link absent")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Career Progress: {len(base.PASSES)} browser groups",flush=True)
