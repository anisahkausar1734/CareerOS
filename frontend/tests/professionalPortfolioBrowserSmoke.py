"""Synthetic real portfolio preview/export/import and explicit Resume professional record import."""
import os,json,urllib.parse
from pathlib import Path
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import createResumeBrowserSmoke as builder
REC={"id":"12345678-1234-4abc-8abc-123456789abc","title":"Fictional certification","type":"CERTIFICATE","issuer":"Fictional Institute","issueDate":"2026-12-20","expiryDate":None,"credentialId":"PRIVATE_CREDENTIAL_MARKER","verificationUrl":"https://example.test/PRIVATE_VERIFICATION_MARKER","skills":["SQL"],"description":"PRIVATE_RECORD_NOTE"}
PROJECT={"id":"fictional-project","projectName":"Fictional portfolio project","status":"COMPLETED","techStack":["Java"],"individualContribution":"PRIVATE_PROJECT_CONTRIBUTION","achievements":"PRIVATE_PROJECT_RESULT","githubUrl":"https://example.test/PRIVATE_REPO","publicEvidence":{"note":"PRIVATE_REVIEW_NOTE"}}
calls=[]
def respond(route,origin):
 req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path
 if path=="/api/professional-records/me":
  assert req.method=="GET" and not base.HOSTED;calls.append(path);return builder.reply(route,200,{"revision":1,"entries":[REC]})
 if path=="/api/portfolio/me":
  assert req.method=="GET";calls.append(path);return builder.reply(route,200,[PROJECT])
 if path.startswith("/api/ai/"):raise AssertionError("Unexpected AI request")
 return builder.respond(route,origin)
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1366,"height":900},accept_downloads=True);ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
  page.goto(origin+"/project-intelligence?view=professional-portfolio",wait_until="domcontentloaded",timeout=90000)
  expect(page.get_by_role("heading",name="Professional Portfolio",exact=True)).to_be_visible(timeout=45000)
  expect(page.get_by_role("article",name="Professional portfolio preview")).to_have_count(0);assert not calls
  if base.HOSTED:
   expect(page.get_by_role("button",name="Choose my recorded information")).to_have_count(0)
   page.get_by_label("Display name (optional)").fill("Fictional Portfolio")
   page.get_by_label("Headline (optional)").fill("Student learning through fictional projects")
  else:
   page.get_by_role("button",name="Choose my recorded information").click()
   page.get_by_role("checkbox",name="Display name:",exact=False).check()
   page.get_by_role("checkbox",name="Fictional portfolio project",exact=False).check()
   page.get_by_role("checkbox",name="Fictional certification",exact=False).check()
   page.get_by_role("button",name="Add selected facts",exact=True).click()
   expect(page.get_by_label("Project title",exact=True)).to_have_value(PROJECT["projectName"])
   expect(page.get_by_label("My actual contribution",exact=True)).to_have_value("")
   expect(page.get_by_label("Recorded result or limitation",exact=True)).to_have_value("")
  page.get_by_label("Short introduction (optional)",exact=True).fill("Fictional <script>alert(1)</script> example.")
  page.get_by_role("button",name="Open live preview",exact=True).click()
  preview=page.get_by_role("article",name="Professional portfolio preview");expect(preview).to_be_visible()
  if not base.HOSTED:expect(preview.get_by_text(REC["title"],exact=True)).to_be_visible()
  for marker in ("PRIVATE_CREDENTIAL_MARKER","PRIVATE_VERIFICATION_MARKER","PRIVATE_RECORD_NOTE","PRIVATE_PROJECT_CONTRIBUTION","PRIVATE_PROJECT_RESULT","PRIVATE_REPO","PRIVATE_REVIEW_NOTE"):expect(preview.get_by_text(marker,exact=False)).to_have_count(0)
  export=page.get_by_role("button",name="Download portfolio HTML");expect(export).to_be_disabled()
  page.get_by_role("checkbox",name="I reviewed the selected content",exact=False).check()
  with page.expect_download() as download:export.click()
  html=Path(download.value.path()).read_text()
  assert "&lt;script&gt;alert(1)&lt;/script&gt;" in html and "<script>" not in html and "src=\"" not in html and "href=\"" not in html
  assert "PRIVATE_" not in html and REC["id"] not in html
  if not base.HOSTED:assert REC["title"] in html and PROJECT["projectName"] in html
  page.get_by_label("Headline (optional)").fill("Edited factual headline");expect(export).to_be_disabled()
  base.check(True,"selected-facts preview and actual escaped standalone HTML download, private source excluded, changed confirmation reset")
  with page.expect_download() as download:page.get_by_role("button",name="Save editable local draft").click()
  saved=Path(download.value.path());assert json.loads(saved.read_text())["headline"]=="Edited factual headline"
  page.get_by_label("Headline (optional)").fill("Unsaved different headline")
  page.get_by_label("Open local portfolio draft",exact=True).set_input_files({"name":"portfolio-draft.json","mimeType":"application/json","buffer":saved.read_bytes()})
  expect(page.get_by_label("Headline (optional)")).to_have_value("Edited factual headline")
  expect(preview).to_have_count(0)
  base.check(True,"actual local editable draft download and re-open with explicit confirmation, no server save")
  page.goto(origin+"/resume-center?view=builder",wait_until="domcontentloaded",timeout=90000);expect(page.get_by_role("heading",name="Create Resume",exact=True)).to_be_visible(timeout=45000)
  if base.HOSTED:
   expect(page.get_by_role("button",name="Choose certificates and achievements")).to_have_count(0)
   assert not any(x=="/api/professional-records/me" for x in calls)
  else:
   before=calls.count("/api/professional-records/me")
   page.get_by_role("button",name="Choose certificates and achievements").click()
   page.get_by_role("checkbox",name=REC["title"],exact=False).check()
   page.get_by_role("button",name="Add selected records",exact=True).click()
   page.locator("button.resume-builder-section-toggle").filter(has_text="Certifications").click()
   expect(page.get_by_label("Certificate / course",exact=True)).to_have_value(REC["title"]);expect(page.get_by_label("Issuer",exact=True)).to_have_value(REC["issuer"]);expect(page.get_by_label("Completion date",exact=True)).to_have_value(REC["issueDate"])
   assert calls.count("/api/professional-records/me")==before+1
   assert not any(event[1]=="PUT" for event in builder.EVENTS)
   assert not any(marker in page.locator("body").inner_text() for marker in ["PRIVATE_CREDENTIAL_MARKER","PRIVATE_VERIFICATION_MARKER","PRIVATE_RECORD_NOTE"])
  page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'");assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
  assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
  base.check(True,"Resume explicit selected metadata import only, no draft write prior normal Save, closed hosted and mobile dark")
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
 print(f"Professional portfolio: {len(base.PASSES)} browser groups")
