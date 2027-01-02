"""Exercise the rebuilt learning library with fictional loopback-only responses."""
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
state={"profile":dict(base),"checked":{},"failure":False,"profileFailure":False,"invalid":False,"conflict":False,"writeFailure":False,"resourcesFailure":False}
seen=[];errors=[];unexpected=[];youtube_requests=[];youtube_click_allowed=False
def current():
 p=state["profile"];role=p.get("dreamRole") if p else None
 status="PROFILE_REQUIRED" if not p else "ROLE_REQUIRED" if not role else "UNSUPPORTED_ROLE" if role not in roles else "SKILLS_REQUIRED" if not p["skills"] else "READY"
 plan={"status":status,"targetRole":role or "","supportedRoles":roles,"milestones":[],"message":"Synthetic reviewed plan","projects":[],"resources":[]}
 if status!="READY":return plan
 topics=["Practice Statistics","Practice Testing"] if state.get("statistics") else ["Practice SQL","Practice Testing"] if role=="Backend Engineer" else ["Practice HTML","Practice CSS"]
 checked=state["checked"].setdefault(role,set())
 titles=topics+["Build a role-relevant project","Review and demonstrate your work"]
 steps=[{"id":role+str(i),"phase":i+1,"title":title,"category":category,"description":"Synthetic bounded practice task","completed":role+str(i) in checked} for i,(title,category) in enumerate(zip(titles,["foundation","specialization","project","review"]))]
 plan.update(milestones=steps,planToken=role+":fixture",completedCount=len(checked),skillCoverage=40,completionPercentage=25*len(checked),nextAction=next((s["title"] for s in steps if not s["completed"]),"All complete"))
 return plan
def respond(route):
 req=route.request;u=urllib.parse.urlparse(req.url);path=u.path
 if f"{u.scheme}://{u.netloc}"!=origin:
  if youtube_click_allowed and u.scheme=="https" and u.netloc=="www.youtube.com" and path=="/results":
   youtube_requests.append((req.method,urllib.parse.parse_qs(u.query),req.headers.get("referer")))
   route.fulfill(status=200,content_type="text/html",body="<html><title>Intercepted YouTube search</title><body>Synthetic click test; no remote request.</body></html>")
  else:unexpected.append("external");route.abort()
  return
 if not path.startswith("/api/"):route.continue_();return
 seen.append((req.method,path));status=200;data={}
 if path=="/api/beta/status":data={"enabled":False}
 elif path=="/api/auth/me":data=account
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
  plan=current()
  if state["resourcesFailure"]:status=503
  elif plan["status"]=="READY":
   cards=[];next_action=None
   for step in plan["milestones"]:
    status_text="CHECKED" if step["completed"] else "UPCOMING" if next_action else "NEXT"
    if status_text=="NEXT":next_action=step["title"]
    cards.append({"title":step["title"],"topic":step["title"].removeprefix("Practice "),"category":step["category"],"state":status_text,"phase":step["phase"],"practice":step["description"],"documentation":[{"url":"https://fixture-invalid.example/private","label":"Do not display"}]})
   data={"status":"READY","targetRole":plan["targetRole"],"supportedRoles":roles,"nextAction":next_action,"cards":cards}
  else:data={"status":plan["status"],"targetRole":"","supportedRoles":roles,"cards":[{"title":"Practice Python","topic":"Python","state":"STARTER"},{"title":"Practice Git","topic":"Git","state":"STARTER"},{"title":"Practice DSA","topic":"DSA","state":"STARTER"}]}
 else:unexpected.append(path);status=501
 route.fulfill(status=status,content_type="application/json",body=json.dumps(data))
def visit(page,path="/roadmap"):page.goto(origin+path,wait_until="networkidle")
def heading(page,name):return page.get_by_role("heading",name=name,exact=True)
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE") or None,args=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"],headless=True,timeout=15000)
 ctx=browser.new_context(viewport={"width":1366,"height":900},reduced_motion="reduce");ctx.route("**/*",respond)
 page=ctx.new_page();page.on("pageerror",lambda err:errors.append(str(err)))
 state["profile"]["weeklyHours"]=3
 visit(page)
 weekly=page.get_by_role("region",name="Weekly checklist")
 weekly.get_by_role("link",name="Study resources",exact=False).first.click()
 expect(page).to_have_url(origin+"/resources?topic=SQL")
 expect(heading(page,"Learning Resources")).to_be_visible()
 path=page.get_by_role("region",name="Recommended learning path")
 expect(path.get_by_role("heading",name="Practice SQL",exact=True)).to_be_visible()
 expect(path).to_be_focused()
 expect(path).to_have_class(__import__("re").compile("learning-path-target"))
 expect(path.get_by_role("heading",name="Practice SQL",exact=True)).to_be_in_viewport()
 expect(path.get_by_text("Selected roadmap topic",exact=True)).to_be_visible()
 expect(path.get_by_role("heading",name="SQLBolt — interactive SQL lessons",exact=True)).to_be_visible()
 expect(path.get_by_role("heading",name="Harvard CS50 SQL",exact=True)).to_be_visible()
 expect(path.get_by_text("edX verified certificate is paid",exact=False)).to_be_visible()
 expect(path.get_by_role("heading",name="PostgreSQL SQL tutorial",exact=True)).to_be_visible()
 expect(path.get_by_role("link",name="Open learning resource").first).to_have_attribute("href","https://sqlbolt.com/")
 expect(path.get_by_role("link",name="Open learning resource").first).to_have_attribute("referrerpolicy","no-referrer")
 expect(path.get_by_role("link",name="Open learning resource").first).to_have_attribute("target","_blank")
 expect(path.get_by_role("heading",name="2. Practice")).to_be_visible()
 expect(path.get_by_role("heading",name="3. Apply")).to_be_visible()
 expect(path.get_by_role("link",name="Back to my roadmap")).to_have_attribute("href","/roadmap")
 video=path.get_by_role("link",name="Search YouTube for SQL",exact=True)
 expect(video).to_have_attribute("href","https://www.youtube.com/results?search_query=SQL+beginner+practical+tutorial")
 expect(video).to_have_attribute("target","_blank");expect(video).to_have_attribute("referrerpolicy","no-referrer")
 expect(path.get_by_text("Optional video discovery · Unranked",exact=True)).to_be_visible()
 assert not youtube_requests and not unexpected,(youtube_requests,unexpected)
 youtube_click_allowed=True
 with ctx.expect_page() as popup_info:video.click()
 popup=popup_info.value
 popup.wait_for_load_state("domcontentloaded")
 expect(popup.get_by_text("Synthetic click test; no remote request.")).to_be_visible()
 assert youtube_requests==[("GET",{"search_query":["SQL beginner practical tutorial"]},None)],youtube_requests
 popup.close();youtube_click_allowed=False
 expect(path.get_by_role("heading",name="SQLBolt — interactive SQL lessons",exact=True)).to_be_visible()
 print("PASS YouTube link is static and unranked; exactly one intercepted click request, no automatic provider load or referrer")
 assert "fixture-invalid" not in page.content()
 print("PASS actual Roadmap topic deep link, recommended plus two alternatives, free/certificate distinction, practice/apply and safe static links")
 page.get_by_role("button",name="Show all resources").click()
 expect(page).to_have_url(origin+"/resources")
 expect(path.get_by_text("Recommended from your current roadmap",exact=True)).to_be_visible()
 expect(page.get_by_text("Difficulty is a suggested study level",exact=False)).not_to_be_visible()
 expect(page.get_by_text("No personal profile, private roadmap or search text you enter is attached",exact=False)).not_to_be_visible()
 page.get_by_text("More filters",exact=True).click()
 expect(page.get_by_text("Difficulty is a suggested study level",exact=False)).to_be_visible()
 page.get_by_label("Format",exact=True).select_option("VIDEO")
 library=page.get_by_role("region",name="Learning topic library")
 expect(library.get_by_role("link",name="Search YouTube for SQL",exact=True)).to_be_visible()
 library.get_by_role("button",name="Open SQL learning path",exact=True).click()
 expect(path.get_by_role("link",name="Search YouTube for SQL",exact=True)).to_be_visible()
 expect(path.get_by_role("heading",name="SQLBolt — interactive SQL lessons",exact=True)).to_be_visible()
 page.get_by_role("button",name="Show all resources").click()
 expect(path.get_by_text("Recommended from your current roadmap",exact=True)).to_be_visible()
 print("PASS Video filter includes optional searches without hiding curated learning options")
 search=page.get_by_role("searchbox",name="Search topics or skills")
 # Focused requests show one exact subject; generic related routes are
 # collapsed and duplicate category permutations have a single primary card.
 expect(search).to_have_value("")
 page.get_by_label("Format",exact=True).select_option("VIDEO")
 library=page.get_by_role("region",name="Learning topic library")
 for query,topic in [("Java","Java"),("Java programming","Java"),("Python3","Python"),("JS","JavaScript"),("C language","C"),("cpp","C++"),("C sharp","C#")]:
  search.fill(query)
  expect(library.get_by_role("heading",name="Exact topic",exact=True)).to_be_visible()
  expect(library.get_by_role("button",name=f"Open {topic} learning path",exact=True)).to_be_visible()
  visible=library.locator('button[aria-label^="Open "]:visible')
  expect(visible).to_have_count(1)
  expect(library.get_by_role("status")).to_contain_text("1 topic found")
 search.fill("Java")
 related=library.locator("details").filter(has_text="Related topics (").first
 expect(related.locator("summary").first).to_contain_text("Related topics")
 assert related.get_attribute("open") is None
 related.locator("summary").first.click()
 expect(related.locator('summary').filter(has_text="Other roadmap versions")).to_be_visible()
 backend=related.locator("details").filter(has_text="Other roadmap versions").first
 backend.locator("summary").click()
 # Both exact original keys remain clickable when the group is expanded.
 for topic in ["Backend language/runtime (Java/Python/Go/C#/Node.js)","Backend language/runtime (Java/Python/Node.js/Go/C#)"]:
  expect(library.get_by_role("button",name=f"Open {topic} learning path",exact=True)).to_be_visible()
 library.get_by_role("button",name="Open Backend language/runtime (Java/Python/Node.js/Go/C#) learning path",exact=True).click()
 expect(path.get_by_role("heading",name="Backend language/runtime (Java/Python/Node.js/Go/C#)",exact=True)).to_be_visible()
 assert urllib.parse.parse_qs(urllib.parse.urlparse(page.url).query)["topic"]==["Backend language/runtime (Java/Python/Node.js/Go/C#)"]
 page.get_by_role("button",name="Show all resources").click()
 search.fill("Java")
 page.get_by_label("Difficulty",exact=True).select_option("EXTEND")
 expect(library.get_by_role("button",name="Open Java learning path",exact=True)).to_have_count(0)
 page.get_by_role("button",name="Clear search and filters").click()
 print("PASS exact Java/Python/JavaScript/C/C++/C# aliases, one visible result, grouped variants, precise deep link and filter exclusion")
 # A user can search aliases and choose a visible matching card with the keyboard.
 search.fill("JS");search.press("Enter")
 library=page.get_by_role("region",name="Learning topic library")
 expect(library.get_by_role("button",name="Open JavaScript learning path",exact=True)).to_be_visible()
 expect(library.get_by_role("button",name="Open Java learning path",exact=True)).to_have_count(0)
 page.get_by_label("Format",exact=True).select_option("INTERACTIVE")
 expect(library.get_by_role("button",name="Open JavaScript learning path",exact=True)).to_be_visible()
 library.get_by_role("button",name="Open JavaScript learning path",exact=True).press("Enter")
 expect(path.get_by_role("heading",name="JavaScript",exact=True)).to_be_visible()
 expect(path.get_by_role("heading",name="MDN — Test your JavaScript skills",exact=True)).to_be_visible()
 expect(path.get_by_role("heading",name="Harvard CS50x — Web fundamentals lecture",exact=True)).to_have_count(0)
 search.fill("not-a-topic-123")
 expect(library.get_by_role("heading",name="No matching topics")).to_be_visible()
 library.get_by_role("button",name="Reset filters").click()
 expect(path.get_by_role("heading",name="Practice SQL",exact=True)).to_be_visible()
 page.get_by_label("Difficulty").select_option("FOUNDATION");page.get_by_label("Sample activity time").select_option("15")
 expect(library.get_by_role("button",name="Open Python learning path",exact=True)).to_be_visible()
 expect(library.get_by_role("button",name="Open Kubernetes learning path",exact=True)).to_have_count(0)
 page.get_by_role("button",name="Clear search and filters").click()
 page.get_by_label("Roadmap status").select_option("NEXT")
 expect(library.get_by_role("button",name="Open SQL learning path",exact=True)).to_be_visible()
 print("PASS default next topic, aliases, Java/JavaScript distinction, keyboard, format/difficulty/time/status and empty/reset")
 state["statistics"]=True;visit(page,"/roadmap")
 weekly=page.get_by_role("region",name="Weekly checklist")
 weekly.get_by_role("link",name="Study resources",exact=False).first.click()
 expect(page).to_have_url(origin+"/resources?topic=Statistics")
 expect(path.get_by_role("heading",name="Practice Statistics",exact=True)).to_be_in_viewport()
 expect(path).to_be_focused()
 expect(path).to_have_class(__import__("re").compile("learning-path-target"))
 expect(path.get_by_text("Selected topic",exact=True)).to_be_visible()
 page.reload(wait_until="networkidle")
 expect(path.get_by_role("heading",name="Practice Statistics",exact=True)).to_be_in_viewport()
 expect(path).to_be_focused()
 visit(page,"/resources?topic=Practice%20Statistics")
 expect(path.get_by_role("heading",name="Practice Statistics",exact=True)).to_be_in_viewport()
 expect(path).to_be_focused()
 visit(page,"/resources?topic=Practice%20Statistics%20in%20projects")
 unmatched=page.get_by_role("region",name="Unmatched learning topic")
 expect(unmatched.get_by_text("These may be related, but are not exact matches.",exact=False)).to_be_visible()
 expect(unmatched.get_by_role("button",name="Open Statistics learning path",exact=True)).to_be_visible()
 expect(path).to_have_count(0)
 state["statistics"]=False
 print("PASS Statistics roadmap link focuses and highlights exact section; refresh and old links work; unknown related topic stays explicit")
 state["profile"]=dict(base,dreamRole=None,exploring=True,skills=[])
 visit(page,"/resources");expect(path.get_by_text("Optional starter suggestion",exact=True)).to_be_visible()
 expect(path.get_by_role("heading",name="Practice Python",exact=True)).to_be_visible()
 search.fill("Kubernetes")
 expect(library.get_by_role("button",name="Open Kubernetes learning path")).to_be_visible()
 library.get_by_role("button",name="Open Kubernetes learning path").click()
 expect(path.get_by_role("heading",name="Kubernetes",exact=True)).to_be_visible()
 expect(path.get_by_text("Selected library topic",exact=False)).to_be_visible()
 # Unknown and no target state still browse; untrusted arbitrary URL param is never a resource.
 visit(page,"/resources?topic=fixture-private-unknown")
 expect(page.get_by_text("That topic is not in the reviewed library",exact=False)).to_be_visible()
 search.fill("Git");expect(library.get_by_role("button",name="Open Git learning path",exact=True)).to_be_visible()
 state["profile"]=dict(base,dreamRole="Civil Engineer");visit(page,"/resources")
 expect(path.get_by_text("Optional starter suggestion",exact=True)).to_be_visible()
 state["profile"]=None;visit(page,"/resources")
 expect(page.get_by_role("link",name="Set up my profile")).to_have_attribute("href","/profile-setup")
 state["resourcesFailure"]=True;visit(page,"/resources")
 expect(page.get_by_role("alert")).to_contain_text("public catalogue is still available")
 search.fill("Cloud fundamentals");expect(library.get_by_role("button",name="Open Cloud fundamentals learning path")).to_be_visible()
 library.get_by_role("button",name="Open Cloud fundamentals learning path").click()
 expect(path.get_by_text("Do not create cloud resources",exact=False)).to_be_visible()
 print("PASS no goal/no skills, unsupported and missing profile, independent browse, unknown deep link and service-outage public fallback")
 state["resourcesFailure"]=False;state["profile"]=dict(base)
 visit(page,"/resources");page.get_by_role("button",name="Dark mode",exact=True).click();page.set_viewport_size({"width":390,"height":844})
 assert page.evaluate("document.documentElement.dataset.careerTheme")=="dark"
 assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+1"),"horizontal overflow"
 search.fill("SQL");expect(library.get_by_role("button",name="Open SQL learning path",exact=True)).to_be_visible()
 library.get_by_role("button",name="Open SQL learning path",exact=True).click()
 expect(path.get_by_role("heading",name="Practice SQL",exact=True)).to_be_visible()
 expect(path.get_by_role("link",name="Search YouTube for SQL",exact=True)).to_be_visible()
 assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+1"),"focused horizontal overflow"
 assert not errors,errors
 assert not unexpected,unexpected
 assert len(youtube_requests)==1,youtube_requests
 assert all(method=="GET" for method,_ in seen),seen
 print("PASS mobile dark, no overflow/JS errors, no writes or automatically fetched outside sources")
 browser.close()
server.shutdown()
