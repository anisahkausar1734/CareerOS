"""Built full-invite native UI, mocked private owner CAS store, no real requests."""
from datetime import datetime,timedelta,timezone
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.parse import urlsplit
import json,os
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
FEATURES=["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw"]
ACCOUNT={**base.ACCOUNT,"success":True,"emailVerified":True}
profile=dict(base.PROFILE,exploring=True,dreamRole=None)
store={"revision":1,"entries":[{"roleId":"mechanical-design","status":"EXPLORING","reflection":"Keep this note","activityTried":True}],"preferences":["work-with-data"]}
writes=[];errors=[];unexpected=[]
base.STATE.update(account=ACCOUNT,auth=True,mode="missing")
server=ThreadingHTTPServer(("127.0.0.1",0),base.SPA);origin=f"http://127.0.0.1:{server.server_port}";Thread(target=server.serve_forever,daemon=True).start()
def respond(route):
 req=route.request;url=urlsplit(req.url);path=url.path;method=req.method
 if f"{url.scheme}://{url.netloc}"!=origin:unexpected.append("outside");return route.abort()
 if not path.startswith("/api/"):return route.continue_()
 def reply(value,status=200):route.fulfill(status=status,content_type="application/json",body=json.dumps(value))
 if path=="/api/beta/status":return reply({"enabled":True,"release":"full-invite","expiresAt":(datetime.now(timezone.utc)+timedelta(minutes=15)).isoformat(),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES})
 if path=="/api/auth/me":return reply(ACCOUNT)
 if path=="/api/auth/csrf":return reply({"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"})
 if path.startswith("/api/student-profile/"):assert method=="GET";return reply(profile)
 if path=="/api/roadmap/me":return reply({"status":"ROLE_REQUIRED","message":"Synthetic","supportedRoles":["Software Engineer","Backend Engineer"],"milestones":[]})
 if path=="/api/portfolio/me":return reply([])
 if path=="/api/career-explorer/saved":
  if method=="GET":return reply(store)
  assert method=="PUT" and req.headers.get("x-csrf-token")=="synthetic-csrf";body=json.loads(req.post_data);writes.append(body)
  if body["expectedRevision"]!=store["revision"]:return reply({},409)
  store.update(revision=store["revision"]+1,entries=body["entries"],preferences=body["preferences"]);return reply(store)
 if path.startswith(("/api/ai/","/api/project-evidence","/api/jobs/search","/api/internships/search")):unexpected.append(path);return reply({},403)
 return base.response(route,origin)
with sync_playwright() as p:
 browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=base.FLAGS)
 ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",respond);page=ctx.new_page();page.on("pageerror",lambda e:errors.append(str(e)))
 page.goto(origin+"/career-explorer",wait_until="domcontentloaded")
 catalog=page.get_by_role("region",name="Career catalog")
 expect(catalog).to_be_visible(timeout=30000);catalog.get_by_label("Search careers").fill("Software Engineer")
 card=catalog.get_by_role("article",name="Software Engineer",exact=True);card.get_by_role("button",name="Add to my list",exact=True).click()
 controls=page.get_by_role("region",name="Exploration list controls");controls.get_by_role("button",name="Save exploration",exact=True).click()
 expect(controls.get_by_text("Exploration list and preferences saved privately.",exact=True)).to_be_visible(timeout=30000)
 assert store["entries"][1]["status"]=="INTERESTED"
 page.goto(origin+"/roadmap",wait_until="domcontentloaded")
 directions=page.get_by_label("Career direction catalogue")
 expect(page.get_by_role("button",name="Show saved directions (1)",exact=True)).to_be_visible(timeout=30000)
 expect(directions.get_by_text("Interested",exact=True)).to_be_visible()
 page.reload(wait_until="domcontentloaded");expect(directions.get_by_text("Interested",exact=True)).to_be_visible(timeout=30000)
 page.get_by_role("button",name="Shortlist Software Engineer",exact=True).click()
 expect(page.get_by_role("button",name="Remove Software Engineer",exact=True)).to_be_visible(timeout=30000)
 assert store["entries"][1]["status"]=="SHORTLISTED" and store["entries"][0]["reflection"]=="Keep this note" and store["preferences"]==["work-with-data"]
 page.reload(wait_until="domcontentloaded");expect(page.get_by_role("button",name="Remove Software Engineer",exact=True)).to_be_visible(timeout=30000)
 page.goto(origin+"/career-explorer",wait_until="domcontentloaded")
 page.get_by_role("button",name="My exploration list (2)",exact=True).click()
 expect(page.get_by_role("region",name="My exploration list").get_by_text("Shortlisted",exact=False)).to_be_visible()
 page.goto(origin+"/roadmap",wait_until="domcontentloaded")
 expect(page.get_by_role("button",name="Remove Software Engineer",exact=True)).to_be_visible(timeout=30000)
 store["revision"]+=1
 page.get_by_role("button",name="Remove Software Engineer",exact=True).click()
 expect(page.get_by_role("alert").filter(has_text="changed elsewhere")).to_be_visible(timeout=30000)
 assert store["entries"][1]["status"]=="SHORTLISTED"
 page.get_by_role("button",name="Reload saved directions").click()
 page.get_by_role("button",name="Remove Software Engineer",exact=True).click()
 expect(directions.get_by_text("Interested",exact=True)).to_be_visible(timeout=30000)
 assert store["entries"][1]["status"]=="INTERESTED" and profile["dreamRole"] is None and not errors and not unexpected
 browser.close()
server.shutdown()
print("PASS full hosted Explorer save → Roadmap refresh, reciprocal shortlist/unstar, conflict, preserved reflection/preferences and unchanged target; no external requests")
