"""Actual Profile UI with authenticated fictional private professional record CAS fixture."""
import os,json,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
endpoint="/api/professional-records/me"
state={"revision":0,"entries":[]}
calls=[];conflict=False
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path
 if path!=endpoint:return base.response(route,origin)
 global conflict
 assert not base.HOSTED;method=req.method;body=json.loads(req.post_data or "null");calls.append((method,body));status=200
 if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
 if method=="PUT":
  assert set(body)=={"expectedRevision","entries"}
  if conflict:
   conflict=False;state["revision"]+=1;status=409
  elif body["expectedRevision"]!=state["revision"]:status=409
  else:state.update(revision=state["revision"]+1,entries=body["entries"])
 elif method=="DELETE":
  assert urllib.parse.parse_qs(u.query)["expectedRevision"]==[str(state["revision"])]
  state.update(revision=state["revision"]+1,entries=[])
 else:assert method=="GET"
 route.fulfill(status=status,content_type="application/json",body=json.dumps(state if status==200 else {}))
def run(origin):
 global conflict
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
  page.goto(origin+"/profile",wait_until="domcontentloaded")
  panel=page.get_by_role("region",name="Certificates and Achievements");expect(panel).to_be_visible(timeout=45000)
  expect(panel.get_by_text("Student-reported, not independently verified.",exact=False)).to_be_visible()
  if base.HOSTED:
   expect(panel.get_by_text("unavailable in the closed hosted pilot",exact=False)).to_be_visible();expect(panel.get_by_role("button",name="Add record")).to_have_count(0);assert not calls
   base.check(True,"hosted shows private feature unavailable and makes no private endpoint requests")
  else:
   expect(panel.get_by_text("No certificates or achievements recorded yet.",exact=False)).to_be_visible(timeout=45000)
   panel.get_by_role("button",name="Add record").click()
   save=panel.get_by_role("button",name="Save record")
   expect(save).to_be_disabled()
   panel.get_by_label("Title (required)").fill("Fictional award")
   panel.get_by_label("Type",exact=True).select_option("AWARD")
   panel.get_by_label("Issuer / organization (optional)").fill("Example University")
   panel.get_by_label("Issue date (optional)").fill("2026-02-28")
   panel.get_by_label("Expiry date (optional)").fill("2025-02-28");expect(save).to_be_disabled()
   panel.get_by_label("Expiry date (optional)").fill("2027-02-28")
   panel.get_by_label("Verification link (optional)").fill("https://127.0.0.1/");expect(save).to_be_disabled()
   panel.get_by_label("Verification link (optional)").fill("https://example.test/verify")
   panel.get_by_label("Credential ID (optional)").fill("fictional-secret")
   panel.get_by_label("Related skills (optional)").fill("SQL");panel.get_by_role("button",name="Add skill",exact=True).click()
   panel.get_by_label("Description (optional)").fill("Fictional note")
   assert not any(method!="GET" for method,_ in calls)
   save.click();expect(panel.get_by_text("Professional records saved privately.",exact=True)).to_be_visible(timeout=45000)
   assert state["revision"]==1 and state["entries"][0]["skills"]==["SQL"]
   panel.get_by_text("Recorded details",exact=True).click();expect(panel.get_by_role("link",name="Open student-provided verification link")).to_have_attribute("rel","noopener noreferrer")
   expect(panel.get_by_text("Credential ID: fictional-secret")).to_be_visible()
   page.reload(wait_until="domcontentloaded");expect(panel.get_by_role("heading",name="Fictional award",exact=True)).to_be_visible(timeout=45000)
   base.check(True,"explicit create, validation, no pre-save mutation, link only and persistent reload")
   panel.get_by_role("button",name="Edit Fictional award").click();panel.get_by_label("Title (required)").fill("Updated fictional award")
   conflict=True;save.click();expect(panel.get_by_role("alert")).to_contain_text("Records changed elsewhere")
   expect(save).to_be_disabled();panel.get_by_role("button",name="Reload records").click()
   expect(panel.get_by_role("heading",name="Fictional award",exact=True)).to_be_visible(timeout=45000)
   panel.get_by_role("button",name="Edit Fictional award").click();panel.get_by_label("Title (required)").fill("Updated fictional award");save.click()
   expect(panel.get_by_role("heading",name="Updated fictional award",exact=True)).to_be_visible(timeout=45000)
   panel.get_by_role("button",name="Delete Updated fictional award").click();expect(panel.get_by_text("No certificates or achievements recorded yet.",exact=False)).to_be_visible(timeout=45000)
   panel.get_by_role("button",name="Add record").click();panel.get_by_label("Title (required)").fill("Second fictional record");save.click();expect(panel.get_by_role("heading",name="Second fictional record")).to_be_visible(timeout=45000)
   panel.get_by_role("button",name="Clear all records").click();expect(panel.get_by_text("Professional records cleared.",exact=True)).to_be_visible(timeout=45000)
   assert not state["entries"] and state["revision"]==6
   base.check(True,"CAS conflict requires reload, edit/delete/clear explicit and exact revision")
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'");assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  base.check(True,"mobile dark and no external request")
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Professional records: {len(base.PASSES)} browser groups",flush=True)
