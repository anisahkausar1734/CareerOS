"""Synthetic browser smoke; all API/provider calls intercepted, no real student or GitHub data."""
import copy,json,os,sys,threading,urllib.parse,re
from http.server import SimpleHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
from playwright.sync_api import sync_playwright,expect
hosted=os.environ.get("CAREEROS_PROJECT_DEV_ORIGIN") is None
if hosted:
 root=Path(__file__).resolve().parent.parent/"dist"
 class SPA(SimpleHTTPRequestHandler):
  def __init__(self,*a,**kw):super().__init__(*a,directory=str(root),**kw)
  def do_GET(self):
   if not (root/self.path.split("?")[0].strip("/")).is_file():self.path="/index.html"
   super().do_GET()
  def log_message(self,*a):pass
 server=ThreadingHTTPServer(("127.0.0.1",0),SPA);threading.Thread(target=server.serve_forever,daemon=True).start();origin=f"http://127.0.0.1:{server.server_port}"
else:origin=os.environ["CAREEROS_PROJECT_DEV_ORIGIN"]
account={"email":"fictional@example.test","fullName":"Synthetic Student","role":"STUDENT","emailVerified":True}
profile={"id":"fictional-profile","email":account["email"],"fullName":"Synthetic Student","currentYear":"3rd Year","graduationYear":2028,"degree":"B.Tech","branch":"CSE","dreamRole":"AI Engineer","exploring":False,"skills":["Java","SQL"],"weeklyHours":3}
state={"applications":[],"rows":[],"fail":False,"reviewFail":False,"detailFail":False,"profile":profile}
repo="https://github.com/fakeowner/fakerepo"
snapshot={"repositoryUrl":repo,"fetchedAt":"2026-12-24T00:00:00Z","primaryLanguage":"Java","treeStatus":"COMPLETE","stackSignals":["JVM build manifest"],"observed":["Documentation","Testing","Architecture / structure","Deployment"],"missing":["Code quality tooling","Security practice"],"unassessed":["Scalability"],"manifestStatus":"CHECKED_SELECTED","manifestFiles":["pom.xml"],"dependencySignals":["Spring Boot parent — pom.xml","Spring Boot Web / MVC starter — pom.xml","Spring Data JPA starter — pom.xml","Thymeleaf template starter — pom.xml","Spring Boot test starter — pom.xml"],"fileIndicators":["pom.xml","README filename","src/test/ path"],"sourceStatus":"CHECKED_ARCHIVE","sourceCandidates":29,"sourceImplementationCount":21,"sourceTestCount":8,"archiveCoverage":{"commitSha":"a"*40,"meaningfulImplementation":16,"meaningfulTests":6,"eligibleCandidates":29,"readmeStatus":"CHECKED","readmeSignals":["PURPOSE","SETUP","USAGE"],"readmeSections":3},"previousReview":{"commitSha":"b"*40,"fetchedAt":"2026-12-20","meaningfulImplementation":15,"meaningfulTests":5,"indicators":["JAVA_IMPLEMENTATION"]},"sourceSampleKinds":["Java web sample","Java test sample","Java data sample"],"sourceIndicators":["JAVA_IMPLEMENTATION","JAVA_WEB_HANDLER","JAVA_PERSISTENCE","JAVA_WEB_TEST","JAVA_TEST_ASSERTION","JAVA_VALIDATION"]}
report={"repositoryUrl":repo,"assessments":[{"category":"Documentation","status":"OBSERVED","evidence":"README filename detected","action":"Write actual setup instructions"}],"cacheHit":False}
seen=[];outbound=[];errors=[]
def handle(route):
 req=route.request;u=urllib.parse.urlparse(req.url);path=u.path;method=req.method
 if not req.url.startswith(origin+"/"):outbound.append(req.url);route.abort();return
 if not path.startswith("/api/"):route.continue_();return
 seen.append((method,path,req.post_data_json if method in ("POST","PUT") else None))
 status=200;data={}
 if path=="/api/auth/me":data=account
 elif path=="/api/auth/csrf":data={"token":"synthetic","headerName":"X-CSRF-TOKEN"}
 elif path.startswith("/api/student-profile/"):data=state["profile"] or {};status=200 if state["profile"] is not None else 404
 elif path=="/api/resume-analysis/me":data={"status":"RESUME_REQUIRED","message":"No PDF recorded","checklist":[]}
 elif path=="/api/portfolio/me":
  if method=="GET":data=state["rows"]
  elif method=="POST":
   data=dict(req.post_data_json,id="p1",completedImprovements=[],publicEvidence=None);state["rows"].append(data)
 elif path=="/api/portfolio/me/p1":
  if not state["rows"]:status=404
  elif method=="GET":
   if state["detailFail"]:status=503;data={}
   else:data=state["rows"][0]
  elif method=="PUT":
   old=state["rows"][0];data=dict(old,**req.post_data_json)
   if old.get("githubUrl")!=data.get("githubUrl"):data["publicEvidence"]=None
   state["rows"]=[data]
  elif method=="DELETE":state["rows"]=[]
 elif path in ("/api/portfolio/me/foreign-id","/api/portfolio/me/missing-id"):
  assert method=="GET";status=404;data={}
 elif path=="/api/portfolio/me/p1/improvements":
  if state["fail"]:status=409;data={}
  else:
   p=state["rows"][0];check=req.post_data_json;ids=set(p["completedImprovements"])
   if check["completed"]:ids.add(check["improvementId"])
   else:ids.discard(check["improvementId"])
   p["completedImprovements"]=sorted(ids);data=p
 elif path=="/api/applications/me":data=state["applications"]
 elif path=="/api/applications" and method=="POST":
  data=dict(req.post_data_json,id="a1");state["applications"].append(data)
 elif path=="/api/applications/a1/details" and method=="PUT":
  data=dict(state["applications"][0],**req.post_data_json);state["applications"]=[data]
 elif path=="/api/opportunities/context":
  data={"configured":True,"roles":["Software Engineer"],"cities":["India"],"suggestedRole":"Software Engineer","declaredSkillCount":2,"hasProfile":True,"recognizedRole":True,"dailyAttemptCap":5,"providerMonthlyCap":200}
 elif path=="/api/jobs/search":
  assert not hosted;data={"jobs":[],"source":"Synthetic provider response","cacheHit":False}
 elif path=="/api/project-evidence/analyze":
  assert not hosted
  assert req.post_data_json["projectId"]=="p1" and req.post_data_json["repositoryUrl"]==repo and req.post_data_json["inspectSource"] is True and req.post_data_json["inspectArchive"] is True
  if state["reviewFail"]:status=429;data={}
  else:state["rows"][0]["publicEvidence"]=copy.deepcopy(snapshot);data=report
 else:status=501;errors.append("unexpected "+path)
 route.fulfill(status=status,content_type="application/json",body=json.dumps(data))
def visit(page,path):
 page.goto(origin+path,wait_until="networkidle")
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE") or None,args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"],headless=True,timeout=10000)
 context=browser.new_context(viewport={"width":1440,"height":900});context.route("**/*",handle)
 page=context.new_page();page.on("pageerror",lambda e:errors.append(str(e)))
 visit(page,"/project-intelligence");expect(page.get_by_role("heading",name="Project Intelligence",exact=True)).to_be_visible()
 expect(page.get_by_role("region",name="Project review")).to_have_count(0)
 labels=page.locator("#portfolio-editor label").all_text_contents()
 keys=["Project description","Technologies used","Repository HTTPS link","Live demo HTTPS link","Individual contribution","Actual achievements / results"]
 positions=[next(i for i,label in enumerate(labels) if key in label) for key in keys]
 assert positions==sorted(positions)

 expect(page.get_by_role("heading",name="What should I build next?")).to_be_visible()
 assert not any(m in ("PUT","POST") and "/portfolio" in u for m,u,_ in seen)
 expect(page.get_by_text("Start here",exact=True).first).to_be_visible()
 expect(page.get_by_text("Resume evidence after completion",exact=True).first).to_be_visible()
 expect(page.get_by_role("button",name="Plan this project")).to_have_count(0)
 assert not state["rows"]
 page.get_by_label("Project name").fill("Fictional study tool")
 page.get_by_label("Project description").fill("Fictional task workflow")
 page.get_by_label("Individual contribution",exact=False).fill("Implemented validation")
 page.get_by_label("Actual achievements",exact=False).fill("One synthetic test passed")
 tech=page.get_by_label("Technologies used",exact=False)
 tech.fill("Jav");tech.press("ArrowDown");tech.press("Enter")
 tech.fill("SQL");tech.press("Enter")
 tech.fill("Custom tech");tech.press("Enter");page.get_by_role("button",name="Remove Custom tech").click()
 expect(page.get_by_label("Status",exact=True).locator("option[value=PLANNED]")).to_have_text("Planned")
 expect(page.get_by_label("Status",exact=True).locator("option[value=IN_PROGRESS]")).to_have_text("In progress")
 expect(page.get_by_label("Status",exact=True).locator("option[value=COMPLETED]")).to_have_text("Completed")
 page.get_by_label("Status",exact=True).select_option("COMPLETED")
 page.get_by_label("Repository HTTPS link",exact=False).fill(repo+"/issues")
 page.get_by_role("button",name="Review Project",exact=True).click()
 expect(page.get_by_label("Repository HTTPS link",exact=False)).to_have_attribute("aria-invalid","true")
 assert not state["rows"] and not any(m=="POST" and "/portfolio" in u for m,u,_ in seen)
 page.get_by_label("Repository HTTPS link",exact=False).fill(repo)
 page.get_by_label("Live demo HTTPS link",exact=False).fill("http://example.test")
 page.get_by_role("button",name="Add project",exact=True).click()
 expect(page.get_by_label("Live demo HTTPS link",exact=False)).to_have_attribute("aria-invalid","true")
 assert not state["rows"]
 page.get_by_label("Live demo HTTPS link",exact=False).fill("https://demo.example.test/fictional")
 expect(page.get_by_role("button",name="Add project",exact=True)).to_be_visible()
 page.get_by_role("button",name="Review Project",exact=True).click()
 expect(page.get_by_role("heading",name="Review: Fictional study tool")).to_be_visible()
 page.wait_for_url("**/project-intelligence/p1")
 demo=page.get_by_role("region",name="Functionality & Demo Validation")
 expect(demo.get_by_text("Independent runtime verification: not assessed",exact=True)).to_be_visible()
 expect(demo.get_by_role("link",name="Open saved demo",exact=False)).to_have_attribute("href","https://demo.example.test/fictional")
 expect(demo.get_by_role("link",name="Open saved demo",exact=False)).to_have_attribute("rel","noopener noreferrer")
 outcome=demo.get_by_label("Normal workflow — self-reported outcome")
 expect(outcome).to_be_disabled()
 before_manual=len([m for m,u,_ in seen if m in ("POST","PUT","DELETE")])
 demo.get_by_label("Where can you safely test?").select_option("authorized")
 outcome.select_option("expected");expect(outcome).to_have_value("expected")
 assert len([m for m,u,_ in seen if m in ("POST","PUT","DELETE")])==before_manual
 page.reload(wait_until="networkidle")
 expect(demo.get_by_label("Normal workflow — self-reported outcome")).to_be_disabled()
 expect(demo.get_by_label("Normal workflow — self-reported outcome")).to_have_value("")
 assert not outbound
 expect(page.get_by_role("region",name="Repository review scope")).to_contain_text("No public repository review saved")
 print("PASS explicit optional demo link, view-only default, ephemeral authorized outcome, no automatic network/write",flush=True)
 expect(page.get_by_role("heading",name="Project Review",exact=True)).to_be_visible()
 expect(page.get_by_label("Project name")).to_have_count(0)
 expect(page.get_by_role("heading",name="Your private portfolio")).to_have_count(0)
 expect(page.get_by_role("heading",name="What should I build next?")).to_be_visible()
 assert len(state["rows"])==1 and state["rows"][0]["individualContribution"]=="Implemented validation"
 assert state["rows"][0]["techStack"]==["Java","SQL"]
 with page.expect_download() as downloaded:page.get_by_role("button",name="Download review").click()
 assert "Implemented validation" in Path(downloaded.value.path()).read_text()

 assert not any("/project-evidence/" in u for _,u,_ in seen)
 # The back link opens the portfolio, not an inline review; open/reload/history never spend quota.
 page.get_by_role("link",name="Back to Project Intelligence",exact=False).click()
 page.wait_for_url("**/project-intelligence")
 expect(page.get_by_role("region",name="Project review")).to_have_count(0)
 expect(page.get_by_role("heading",name="What should I build next?")).to_have_count(0)
 page.get_by_role("button",name="Open review").click()
 expect(page.get_by_role("heading",name="Project Review",exact=True)).to_be_visible()
 page.wait_for_url("**/project-intelligence/p1")
 page.go_back();expect(page.get_by_role("heading",name="Project Intelligence",exact=True)).to_be_visible()
 page.go_forward();expect(page.get_by_role("heading",name="Review: Fictional study tool")).to_be_visible()
 page.reload(wait_until="networkidle");expect(page.get_by_role("heading",name="Review: Fictional study tool")).to_be_visible()
 assert not any("/project-evidence/" in u for _,u,_ in seen)
 # Missing/other-account IDs have identical generic UI and no portfolio list is fetched.
 for invalid in ("foreign-id","missing-id","invalid!"):
  start=len(seen);visit(page,"/project-intelligence/"+invalid)
  expect(page.get_by_text("This private project is unavailable.",exact=False)).to_be_visible()
  expect(page.get_by_role("region",name="Project review")).to_have_count(0)
  expect(page.get_by_role("heading",name="What should I build next?")).to_have_count(0)
  assert not any(u=="/api/portfolio/me" or "/project-evidence/" in u for _,u,_ in seen[start:])
  if invalid=="invalid!":assert not any(u.startswith("/api/portfolio/me/") for _,u,_ in seen[start:])
 state["detailFail"]=True;visit(page,"/project-intelligence/p1")
 expect(page.get_by_text("Cannot load the private project review.",exact=False)).to_be_visible()
 state["detailFail"]=False;page.get_by_role("button",name="Refresh review").click()
 expect(page.get_by_role("heading",name="Review: Fictional study tool")).to_be_visible()
 print("PASS separate page, back/forward/reload, private direct GET, invalid/foreign IDs and retry without provider calls",flush=True)
 # Suggestions are specific, actionable read-only cards, with no dead plan/roadmap actions.
 expect(page.get_by_role("region",name="Suggested next projects").get_by_text("Start here",exact=True).first).to_be_visible()
 expect(page.get_by_role("region",name="Suggested next projects").get_by_text("Resume evidence after completion",exact=True).first).to_be_visible()
 expect(page.get_by_role("button",name="Plan this project")).to_have_count(0)
 expect(page.get_by_role("link",name="Review your learning plan",exact=False)).to_have_count(0)
 expect(page.get_by_text("Overall project rating unavailable",exact=False)).to_be_visible()
 expect(page.get_by_role("link",name="Find learning resources",exact=False)).to_have_count(0)
 page.get_by_text("What interviewers typically look for",exact=False).click()
 checklist=page.get_by_label("Interview evidence checklist")
 expect(checklist.get_by_role("heading",name="Personal contribution & decisions")).to_be_visible()
 expect(checklist.get_by_role("heading",name="Domain-specific ML evaluation",exact=False)).to_have_count(1)
 assert checklist.locator("li").count()==18
 expect(checklist.get_by_text("Not assessed",exact=True).first).to_be_visible()
 expect(checklist.get_by_text("If relevant",exact=True).first).to_be_visible()
 expect(checklist.get_by_text("Recorded context",exact=True).first).to_be_visible()
 page.get_by_text("What interviewers typically look for",exact=False).click()

 if hosted:
  expect(page.get_by_text("Public repository review is disabled in the closed pilot.",exact=False).last).to_be_visible()
  expect(page.get_by_role("button",name="Check public GitHub evidence")).to_have_count(0)
 else:
  # The reported bug: old archive said checked despite zero eligible paths.
  zero=dict(snapshot,sourceStatus="CHECKED_ARCHIVE",sourceCandidates=0,sourceImplementationCount=0,sourceTestCount=0,sourceIndicators=[],archiveCoverage={"commitSha":"c"*40,"meaningfulImplementation":0,"meaningfulTests":0,"eligibleCandidates":0})
  state["rows"][0]["publicEvidence"]=zero
  visit(page,"/project-intelligence/p1")
  expect(page.get_by_text("Overall project rating unavailable",exact=False)).to_be_visible()
  expect(page.get_by_text("No eligible supported source paths",exact=False).first).to_be_visible()
  assert not any("/project-evidence/" in u for _,u,_ in seen)
  # Simulate a previously saved v1 snapshot; merely opening it never refetches.
  old={k:v for k,v in snapshot.items() if k not in ("manifestStatus","manifestFiles","dependencySignals","fileIndicators","sourceStatus","sourceCandidates","sourceImplementationCount","sourceTestCount","sourceSampleKinds","sourceIndicators","archiveCoverage","previousReview")}
  state["rows"][0]["publicEvidence"]=old
  visit(page,"/project-intelligence/p1")
  page.get_by_text("Technical evidence & technologies",exact=True).click();expect(page.get_by_text("Earlier filename-only snapshot.",exact=False)).to_be_visible()
  expect(page.get_by_text("Overall project rating unavailable",exact=False)).to_be_visible()
  assert not any("/project-evidence/" in u for _,u,_ in seen)
  page.get_by_role("button",name="Re-review public repository").click()
  expect(page.get_by_text("Public evidence snapshot saved privately.",exact=False)).to_be_visible()
  expect(page.get_by_role("region",name="Project review").get_by_text("Last review:",exact=False)).to_be_visible()
  assert "Testing" in state["rows"][0]["publicEvidence"]["observed"]
  assert sum(u=="/api/project-evidence/analyze" for m,u,_ in seen)==1
  if not page.get_by_text("Spring Data JPA starter — pom.xml",exact=True).is_visible():page.get_by_text("Technical evidence & technologies",exact=True).click()
  expect(page.get_by_text("Spring Data JPA starter — pom.xml",exact=True)).to_be_visible()
  expect(page.get_by_text("Thymeleaf template starter — pom.xml",exact=True)).to_be_visible()
  expect(page.get_by_text("Spring Boot test starter — pom.xml",exact=True)).to_be_visible()
  expect(page.get_by_text("Recognized web/data cues do not establish an ML workflow",exact=False)).to_be_visible()
  expect(page.get_by_text("Reviewed 21 implementation and 8 test files",exact=False)).to_be_visible()
  expect(page.get_by_role("region",name="Project evidence assessment").get_by_text("Overall project rating unavailable",exact=False)).to_be_visible()
  expect(page.get_by_label("Evidence coverage counts").get_by_text("Not assessed",exact=False)).to_be_visible()
  if not page.get_by_label("Interview evidence checklist").is_visible():page.get_by_text("What interviewers typically look for",exact=False).click()
  expect(page.get_by_text("Java web-test shape:",exact=True)).to_be_visible()
  expect(page.get_by_text("Compare previous reviewed commit",exact=True)).to_be_visible()
  assert page.get_by_role("region",name="Project review").get_by_role("checkbox").count()==3
  expect(page.get_by_label("Interview evidence checklist").get_by_text("Implementation & demonstrable workflow",exact=False).first).to_be_visible()
  expect(page.get_by_label("Interview evidence checklist").get_by_text("Domain-specific ML evaluation",exact=False).first).to_be_visible()
  expect(page.get_by_text("Extend the observed Java request test",exact=False)).to_be_visible()
  expect(page.get_by_text("Consider JUnit",exact=False)).to_have_count(0)
  state["reviewFail"]=True
  page.get_by_role("button",name="Re-review public repository").click()
  expect(page.get_by_role("alert").filter(has_text="Shared GitHub rate limit reached")).to_be_visible()
  if not page.get_by_text("Spring Data JPA starter — pom.xml",exact=True).is_visible():page.get_by_text("Technical evidence & technologies",exact=True).click()
  expect(page.get_by_text("Spring Data JPA starter — pom.xml",exact=True)).to_be_visible()
  state["reviewFail"]=False
  # A successful Django-shaped saved aggregate uses confirmed source facts, not names alone.
  java_snapshot=copy.deepcopy(snapshot)
  snapshot.update({"primaryLanguage":"Python","sourceCandidates":10,"sourceImplementationCount":7,"sourceTestCount":3,
      "sourceIndicators":["PY_IMPLEMENTATION","PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_URLS","PY_DJANGO_FORM","PY_DJANGO_VALIDATION","PY_VALIDATION","PY_DJANGO_TEST","PY_TEST_ASSERTION"],"dependencySignals":["Django — requirements.txt"],"archiveCoverage":{"commitSha":"d"*40,"meaningfulImplementation":4,"meaningfulTests":3,"eligibleCandidates":10}})
  page.get_by_role("button",name="Re-review public repository").click()
  expect(page.get_by_text("Public evidence snapshot saved privately.",exact=False)).to_be_visible()
  expect(page.get_by_text("Django application structure",exact=True)).to_be_visible()
  expect(page.get_by_text("Run and extend existing Django tests",exact=False)).to_be_visible()
  expect(page.get_by_role("region",name="Project evidence assessment").get_by_text("Overall project rating unavailable",exact=False)).to_be_visible()
  if not page.get_by_text("Django — requirements.txt",exact=True).is_visible():page.get_by_text("Technical evidence & technologies",exact=True).click()
  expect(page.get_by_text("Reviewed 7 implementation and 3 test files",exact=False)).to_be_visible()
  original_name=state["rows"][0]["projectName"];original_description=state["rows"][0]["description"]
  state["rows"][0]["projectName"]="Django Local Library";state["rows"][0]["description"]="Book catalog and library workflow"
  visit(page,"/project-intelligence/p1")
  suggestions=page.get_by_role("region",name="Suggested next projects")
  expect(suggestions.get_by_text("Build an evaluated book search and recommendation baseline alongside Django Local Library",exact=True)).to_be_visible()
  expect(suggestions.get_by_text("held-out examples",exact=False).first).to_be_visible()
  expect(suggestions.get_by_text("Resume evidence after completion",exact=True).first).to_be_visible()
  state["rows"][0]["projectName"]=original_name;state["rows"][0]["description"]=original_description

  # A larger API-only FastAPI snapshot must never be given a weaker numerical grade
  # than the small tutorial. The repository language metadata can be misleading.
  advanced=dict(copy.deepcopy(snapshot),primaryLanguage="HTML",manifestStatus="CHECKED_SELECTED",
      manifestFiles=["pyproject.toml"],dependencySignals=["FastAPI — pyproject.toml","SQLModel — pyproject.toml","SQLAlchemy — pyproject.toml","Alembic — pyproject.toml","OpenTelemetry SDK — pyproject.toml","pytest — pyproject.toml"],
      observed=["Architecture / structure","Code quality tooling","Maintainability / dependencies","Documentation","Testing","Deployment"],
      missing=[],unassessed=["Security practice","Scalability","Complexity"],sourceStatus="CHECKED_ARCHIVE",
      sourceCandidates=42,sourceImplementationCount=30,sourceTestCount=12,
      sourceIndicators=["PY_IMPLEMENTATION","PY_WEB_HANDLER","PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY","PY_PYDANTIC_SCHEMA","PY_SQLALCHEMY_MODEL","PY_SERVICE","PY_PERSISTENCE","PY_VALIDATION","PY_ERROR_HANDLING","PY_TEST_ASSERTION","PY_FASTAPI_TEST"],
      archiveCoverage={"commitSha":"e"*40,"meaningfulImplementation":20,"meaningfulTests":10,"eligibleCandidates":42,
       "scopeCoverage":{"totalRegularFiles":120,"candidateSourceFiles":42,"inspectedUniqueFiles":42,"skippedDependencyVendor":10,"skippedExcluded":12,"skippedUnsupported":56,
       "skippedEmpty":0,"skippedOversize":0,"skippedDuplicate":0,"skippedCap":0,"skippedMissing":0,"skippedUnavailable":0}})
  state["rows"][0]["publicEvidence"]=advanced
  old_tech=state["rows"][0]["techStack"];state["rows"][0]["techStack"]=["Python","FastAPI"]
  calls_before=sum(u=="/api/project-evidence/analyze" for _,u,_ in seen)
  visit(page,"/project-intelligence/p1")
  assessment=page.get_by_role("region",name="Project evidence assessment")
  expect(assessment.get_by_text("Overall project rating unavailable",exact=False)).to_be_visible()
  scope=page.get_by_role("region",name="Repository review scope")
  expect(scope.get_by_text("100% of eligible source paths inspected",exact=True)).to_be_visible()
  expect(scope.get_by_text("120",exact=True)).to_be_visible()
  expect(scope.get_by_text("42",exact=True).first).to_be_visible()
  scope.get_by_text("Why some files are outside the inspected scope").click()
  expect(scope.get_by_text("Dependency/vendor paths",exact=True)).to_be_visible()
  assert not re.search(r"\b\d+\s*/\s*100\b",assessment.inner_text())
  expect(page.get_by_text("FastAPI service/route cues",exact=True)).to_be_visible()
  page.get_by_text("What interviewers typically look for",exact=False).click()
  checklist=page.get_by_label("Interview evidence checklist")
  expect(checklist.locator("li").filter(has_text="Accessibility & usability").get_by_text("If relevant",exact=True)).to_be_visible()
  expect(checklist.locator("li").filter(has_text="Meaningful testing & edge cases").get_by_text("Observed cue",exact=True)).to_be_visible()
  page.get_by_text("Technical evidence & technologies",exact=True).click()
  expect(page.get_by_text("SQLModel — pyproject.toml",exact=True)).to_be_visible()
  expect(page.get_by_text("Reviewed 30 implementation and 12 test files",exact=False)).to_be_visible()
  with page.expect_download() as downloaded:page.get_by_role("button",name="Download review").click()
  review_text=Path(downloaded.value.path()).read_text()
  assert "Repository regular files: 120; eligible source paths: 42; inspected unique source paths: 42" in review_text
  assert "Overall project rating unavailable" in review_text and not re.search(r"\b\d+\s*/\s*100\b",review_text)
  assert sum(u=="/api/project-evidence/analyze" for _,u,_ in seen)==calls_before
  partial=copy.deepcopy(advanced);partial["sourceStatus"]="ARCHIVE_PARTIAL";partial["sourceTestCount"]=9
  partial["archiveCoverage"]["meaningfulTests"]=8
  partial["archiveCoverage"]["scopeCoverage"].update(inspectedUniqueFiles=39,skippedDuplicate=1,skippedOversize=1,skippedUnavailable=1)
  state["rows"][0]["publicEvidence"]=partial
  visit(page,"/project-intelligence/p1")
  scope=page.get_by_role("region",name="Repository review scope")
  expect(scope.get_by_text("92.9% of eligible source paths inspected",exact=True)).to_be_visible()
  scope.get_by_text("Why some files are outside the inspected scope").click()
  expect(scope.get_by_text("Duplicate content (not counted twice)",exact=True)).to_be_visible()
  assert sum(u=="/api/project-evidence/analyze" for _,u,_ in seen)==calls_before
  state["rows"][0]["techStack"]=old_tech
  print("PASS advanced API-only evidence, neutral checklist/download and no hidden provider use",flush=True)

  snapshot.clear();snapshot.update(java_snapshot)
  state["rows"][0]["publicEvidence"]=copy.deepcopy(snapshot)
  visit(page,"/project-intelligence/p1")
 check=page.get_by_role("checkbox",name=re.compile("Demonstrate reliable behavior|Run and extend existing tests|Extend the observed Java request test|Run the observed assertion-based tests"))
 check.click();expect(check).to_be_checked();assert state["rows"][0]["completedImprovements"]==["tests"]
 state["fail"]=True
 check.click();expect(page.get_by_text("Could not save progress.",exact=False)).to_be_visible();expect(check).to_be_checked()
 state["fail"]=False
 visit(page,"/project-intelligence/p1");expect(page.get_by_role("heading",name="Review: Fictional study tool")).to_be_visible()
 expect(page.get_by_role("checkbox",name=re.compile("Demonstrate reliable behavior|Run and extend existing tests|Extend the observed Java request test|Run the observed assertion-based tests"))).to_be_checked()
 if not hosted:expect(page.get_by_role("region",name="Project review").get_by_text("Last review:",exact=False)).to_be_visible()
 print("PASS manual project creation, explicit review gate, saved checklist, failure and deep-link/reload",flush=True)
 page.get_by_text("Resume readiness & interview practice",exact=True).click()
 page.get_by_role("region",name="Project review").get_by_role("button",name="Draft resume entry").click()
 expect(page.get_by_role("heading",name="Project evidence for your Resume")).to_be_visible()
 page.get_by_role("button",name="Append project to draft").click()
 expect(page.get_by_text("Project text added to the editable draft.",exact=False)).to_be_visible()
 assert "Implemented validation" in page.locator("textarea").last.input_value() or any("Implemented validation" in x.input_value() for x in page.locator("textarea").all())
 assert not any(m in ("PUT","POST") and "/resume" in u for m,u,_ in seen)
 print("PASS explicit owner-record resume draft handoff, no PDF mutation",flush=True)
 visit(page,"/projects");expect(page.get_by_role("heading",name="Project Intelligence",exact=True)).to_be_visible()
 page.get_by_role("button",name="Edit / archive").click();page.get_by_label("Status",exact=True).select_option("ARCHIVED");page.get_by_role("button",name="Save changes").click()
 expect(page.get_by_text("No projects in this view",exact=False)).to_be_visible()
 page.get_by_label("Show archived").check();expect(page.get_by_role("heading",name="Fictional study tool",exact=True)).to_be_visible()
 page.get_by_role("button",name="Open review").click()
 expect(page.get_by_role("heading",name="Review: Fictional study tool")).to_be_visible()
 page.set_viewport_size({"width":390,"height":844})
 page.get_by_role("button",name="Dark mode",exact=True).click()
 expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
 page.get_by_text("What interviewers typically look for",exact=False).click()
 assert page.get_by_label("Interview evidence checklist").locator("li").count()==18
 assert page.locator(".project-evidence-chip--observed").first.evaluate("(e)=>getComputedStyle(e).backgroundColor")!="rgb(233, 246, 238)"
 assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
 page.get_by_role("link",name="Back to Project Intelligence",exact=False).click()
 page.wait_for_url("**/project-intelligence")
 page.get_by_label("Show archived").check()
 page.once("dialog",lambda d:d.accept());page.get_by_role("button",name="Delete",exact=True).click()
 expect(page.get_by_text("No projects in this view",exact=False)).to_be_visible();assert not state["rows"]
 page.get_by_label("Project name").fill("Add-only fictional project")
 page.get_by_role("button",name="Add project",exact=True).click()
 expect(page.get_by_role("heading",name="Add-only fictional project",exact=True)).to_be_visible()
 page.wait_for_url("**/project-intelligence")
 expect(page.get_by_role("region",name="Project review")).to_have_count(0)
 page.once("dialog",lambda d:d.accept());page.get_by_role("button",name="Delete",exact=True).click()
 expect(page.get_by_text("No projects in this view",exact=False)).to_be_visible()
 visit(page,"/application-tracker")
 expect(page.get_by_role("heading",name="Application Tracker",exact=True)).to_be_visible()
 page.get_by_label("Company").fill("   ");page.get_by_label("Role",exact=True).fill("Intern")
 page.get_by_role("button",name="Save to tracker").click()
 expect(page.get_by_label("Company",exact=False)).to_have_attribute("aria-invalid","true")
 assert not state["applications"]
 page.get_by_label("Company",exact=False).fill("Fictional Ltd")
 page.get_by_label("Original listing HTTPS link",exact=False).fill("http://example.test")
 page.get_by_label("Date you applied",exact=False).fill("2999-01-01")
 page.get_by_role("button",name="Save to tracker").click()
 expect(page.get_by_label("Original listing HTTPS link",exact=False)).to_have_attribute("aria-invalid","true")
 expect(page.get_by_label("Date you applied",exact=False)).to_have_attribute("aria-invalid","true")
 assert not state["applications"]
 page.get_by_label("Original listing HTTPS link",exact=False).fill("https://example.test/apply")
 page.get_by_label("Date you applied",exact=False).fill("2026-12-01")
 page.get_by_role("button",name="Save to tracker").click()
 expect(page.get_by_role("heading",name="Intern",exact=True)).to_be_visible()
 assert len(state["applications"])==1
 if not hosted:
  visit(page,"/jobs")
  preferred=page.get_by_label("Preferred company (local filter)")
  preferred.fill("private@example.test")
  before=sum(u=="/api/jobs/search" for _,u,_ in seen)
  page.get_by_role("button",name="Search Jobs",exact=True).click()
  expect(preferred).to_have_attribute("aria-invalid","true")
  assert sum(u=="/api/jobs/search" for _,u,_ in seen)==before
  preferred.fill("Fictional Ltd")
  page.get_by_role("button",name="Search Jobs",exact=True).click()
  expect(page.get_by_text("No listings returned",exact=True)).to_be_visible()
 print("PASS field-specific project/tracker/available search validation blocks requests until corrected",flush=True)
 assert not errors and not outbound,(errors,outbound)
 print("PASS legacy route, archive/restore view, dark mobile layout, deletion; no unexpected API or external requests",flush=True)
 browser.close()
