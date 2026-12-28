"""Synthetic local/hosted learning hub and discipline starters; no external requests."""
import os,json,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
profile=dict(base.PROFILE,dreamRole="Backend Engineer",exploring=False,branch="CSE",weeklyHours=2,skills=["Java"])
titles=["Practice SQL","Practice Testing"]
checked=set();calls=[];status="READY";unknown=False
def fulfill(route,data):route.fulfill(status=200,content_type="application/json",body=json.dumps(data))
def steps():
 return [{"id":str(i),"title":("Practice Unknown Skill" if unknown and i==0 else title),"description":"Fictional practice","category":"foundation" if i==0 else "specialization","completed":str(i) in checked} for i,title in enumerate(titles)]
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path
 if path=="/api/roadmap/me":
  assert req.method=="GET";calls.append((req.method,path))
  return fulfill(route,{"status":status,"targetRole":profile["dreamRole"],"supportedRoles":["Backend Engineer"],"planToken":"fictional-plan","milestones":steps() if status=="READY" else [],"message":"Synthetic role unavailable"})
 if path=="/api/resources/me":
  assert req.method=="GET"
  return fulfill(route,{"status":"READY","targetRole":"Backend Engineer","cards":[{"topic":"SQL","title":"Practice SQL","state":"NEXT","phase":1},{"topic":"Testing","title":"Practice Testing","state":"UPCOMING","phase":2}]})
 if path.startswith("/api/student-profile/"):return fulfill(route,profile)
 if path=="/api/portfolio/me":return fulfill(route,[])
 if path=="/api/career-explorer/saved":
  assert not base.HOSTED and req.method=="GET";return fulfill(route,{"revision":0,"entries":[],"preferences":[]})
 return base.response(route,origin)
def run(origin):
 global status,unknown
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
  def visit(path="/roadmap"):page.goto(origin+path,wait_until="domcontentloaded")
  hub=page.get_by_role("region",name="Learning Hub",exact=True)
  visit();expect(hub).to_be_visible(timeout=45000);expect(hub.get_by_text("Practice SQL",exact=False)).to_be_visible()
  expect(hub.locator("a[target=_blank]")).to_have_count(2);expect(hub.locator('a[href="https://sqlbolt.com/"]')).to_have_attribute("rel","noopener noreferrer")
  page.get_by_role("region",name="Weekly checklist").get_by_role("button",name="Preview next week").click();expect(hub.get_by_text("Practice SQL",exact=False)).to_be_visible()
  hub.get_by_role("link",name="Study this topic in Learning Resources").click();expect(page).to_have_url(origin+"/resources?topic=SQL");expect(page.get_by_role("heading",name="Learning Resources",exact=True)).to_be_visible(timeout=45000)
  base.check(True,"actual next milestone and two curated links, week preview unchanged, internal library route")
  checked.add("0");visit();expect(hub.get_by_text("Practice Testing",exact=False)).to_be_visible(timeout=45000)
  profile["weeklyHours"]=None;visit();expect(hub.get_by_text("Practice Testing",exact=False)).to_be_visible(timeout=45000)
  profile["weeklyHours"]=0;visit();expect(hub.get_by_text("zero weekly study hours",exact=False)).to_be_visible(timeout=45000);expect(hub.locator("a[target=_blank]")).to_have_count(0)
  profile["weeklyHours"]=2;checked.add("1");visit();expect(hub.get_by_text("All current roadmap milestones are checked.",exact=False)).to_be_visible(timeout=45000);expect(hub.locator("a[target=_blank]")).to_have_count(0)
  checked.clear();unknown=True;visit();expect(hub.get_by_text("No reviewed catalogue match",exact=False)).to_be_visible(timeout=45000);expect(hub.get_by_role("link",name="Browse Learning Resources")).to_have_attribute("href","/resources");expect(hub.locator("a[target=_blank]")).to_have_count(0)
  base.check(True,"checked, unknown time, paused, complete, and unsupported topic truthful states")
  unknown=False;status="UNSUPPORTED_ROLE";profile["dreamRole"]="Mechanical Design Engineer";visit();expect(page.get_by_role("heading",name="Explore career directions",exact=True)).to_be_visible(timeout=45000);expect(hub).to_have_count(0)
  visit("/career-explorer");catalog=page.get_by_role("region",name="Career catalog");expect(catalog).to_be_visible(timeout=45000);catalog.get_by_label("Search careers").fill("Mechanical Design")
  catalog.get_by_role("article",name="Mechanical Design Engineer",exact=True).get_by_role("button",name="Explore",exact=True).click()
  detail=page.get_by_role("region",name="Career details: Mechanical Design Engineer")
  detail.get_by_role("button",name="Knowledge & preparation").click()
  starter=detail.get_by_role("region",name="Optional discipline learning")
  expect(starter.get_by_role("link",name="Engineering Statics",exact=False)).to_have_attribute("href","https://engineeringstatics.org/")
  expect(starter.get_by_text("not a complete Mechanical Design Engineer pathway",exact=False)).to_be_visible()
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
  assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  assert all(method=="GET" for method,_ in calls)
  base.check(True,"unsupported role has no fabricated Roadmap; real discipline starter link, dark mobile; all loopback-only requests")
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Learning Hub: {len(base.PASSES)} browser groups",flush=True)
