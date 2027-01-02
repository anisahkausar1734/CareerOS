"""Loopback-only actual Chromium password controls; fictional values, no provider/database."""
import json, os, sys, threading, urllib.parse
from pathlib import Path
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base

HOSTED="--hosted" in sys.argv
DIST=base.ROOT/"dist" if HOSTED else base.ROOT.parent/"local-dist"
PORT=49209 if HOSTED else 49208
ORIGIN=f"http://127.0.0.1:{PORT}"
class SPA(SimpleHTTPRequestHandler):
    def __init__(self,*a,**kw):super().__init__(*a,directory=str(DIST),**kw)
    def do_GET(self):
        if not (DIST/self.path.split("?")[0].strip("/")).is_file(): self.path="/index.html"
        super().do_GET()
    def log_message(self,*a): pass
state={"signed":False}
writes=[]
unexpected=[]
def respond(route):
    req=route.request; path=urllib.parse.urlsplit(req.url).path
    if not req.url.startswith(ORIGIN+"/"):
        unexpected.append("outside loopback");route.abort();return
    if path=="/api/beta/status":
        route.fulfill(status=200,content_type="application/json",body='{"enabled":false}');return
    if path=="/api/auth/me":
        route.fulfill(status=200 if state["signed"] else 401,content_type="application/json",body=json.dumps(base.ACCOUNT if state["signed"] else {}));return
    if path=="/api/auth/login" and req.method=="POST":
        writes.append(path)
        assert req.post_data_json["password"]=="FictionalTestPassword!"
        route.fulfill(status=401,content_type="application/json",body="{}");return
    if req.method!="GET" and path.startswith("/api/"):
        unexpected.append(req.method+" "+path);route.fulfill(status=501,body="{}");return
    base.response(route,ORIGIN)

def check_control(page,field_id,label,*,touch):
    field=page.locator("#"+field_id)
    button=page.get_by_role("button",name="Show "+label,exact=True)
    expect(field).to_have_attribute("type","password")
    expect(button).to_have_attribute("aria-pressed","false")
    assert button.evaluate("e=>e.type==='button'&&e.getBoundingClientRect().width>=44&&e.getBoundingClientRect().height>=44")
    assert field.evaluate("e=>parseFloat(getComputedStyle(e).paddingInlineEnd)>=52")
    field.fill("FictionalTestPassword!")
    before=len(writes)
    if touch: button.tap()
    else: button.focus();page.keyboard.press("Space")
    expect(field).to_have_attribute("type","text")
    expect(button).to_have_count(0)
    hide=page.get_by_role("button",name="Hide "+label,exact=True)
    expect(hide).to_have_attribute("aria-pressed","true")
    expect(field).to_have_value("FictionalTestPassword!")
    if touch: hide.tap()
    else: page.keyboard.press("Enter")
    expect(field).to_have_attribute("type","password")
    assert len(writes)==before
    assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+1")
    return field,button

def run():
    global ORIGIN
    ORIGIN,cleanup=base.serve()
    try:
      with sync_playwright() as p:
        count=0
        for width,theme in [(1440,"light"),(390,"dark"),(320,"light"),(1440,"dark"),(390,"light"),(320,"dark")]:
          if os.environ.get("CAREEROS_PASSWORD_CASE") and os.environ["CAREEROS_PASSWORD_CASE"] != f"{width}-{theme}":continue
          browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
          mobile=width<1024
          state["signed"]=False
          ctx=browser.new_context(viewport={"width":width,"height":900 if not mobile else 844},is_mobile=mobile,has_touch=mobile)
          ctx.route("**/*",respond);page=ctx.new_page();page.on("pageerror",lambda e: base.ERRORS.append(str(e)))
          def go(path):
            page.goto(ORIGIN+path,wait_until="domcontentloaded")
            page.locator("h1").first.wait_for(state="attached")
            page.evaluate("(theme)=>{document.documentElement.dataset.careerTheme=theme}",theme)
          go("/")
          field,show=check_control(page,"login-password","password",touch=mobile)
          show.click()
          page.locator("#login-email").fill("invalid")
          page.get_by_role("button",name="Sign in",exact=True).click()
          expect(field).to_have_attribute("type","password")
          expect(page.locator("#login-email")).to_have_attribute("aria-invalid","true")
          assert len(writes)==count
          page.locator("#login-email").fill("fixture@example.test")
          show.click();page.get_by_role("button",name="Sign in",exact=True).click()
          expect(page.get_by_role("alert").filter(has_text="Sign-in failed")).to_be_visible()
          expect(field).to_have_attribute("type","password")
          count+=1;assert len(writes)==count
          page.reload();expect(page.locator("#login-password")).to_have_attribute("type","password")
          for path in ["/register","/verify-email","/reset-password"]:
            go(path)
            if HOSTED:
              expect(page.get_by_role("heading",name="Private synthetic pilot",exact=True)).to_be_visible()
              expect(page.locator(".password-field-toggle")).to_have_count(0)
            elif path=="/register":
              expect(page.locator("input[name=password]")).to_have_count(0)
              expect(page.locator(".password-field-toggle")).to_have_count(0)
              page.get_by_role("button",name="Continue to verification",exact=True).click()
              expect(page.get_by_label("Personal email")).to_have_attribute("aria-invalid","true")
            else:
              first,b=check_control(page,"code-new-password","new password",touch=mobile)
              second,c=check_control(page,"code-confirm-password","confirmation password",touch=mobile)
              b.click();expect(second).to_have_attribute("type","password")
              c.click();expect(first).to_have_attribute("type","text")
              expect(page.locator("#one-time-code")).to_have_attribute("type","password")
              page.get_by_role("button",name="Verify and set password" if path=="/verify-email" else "Reset password",exact=True).click()
              expect(first).to_have_attribute("type","password")
              expect(second).to_have_attribute("type","password")
          state["signed"]=True;go("/settings?section=account")
          for id,label in [("change-current","current password"),("change-new","new password"),("change-confirm","confirmation password")]:
            check_control(page,id,label,touch=mobile)
          page.locator("#change-confirm").fill("DifferentFictionalPassword!")
          page.get_by_role("button",name="Show new password",exact=True).click()
          page.get_by_role("button",name="Change password and sign out all sessions",exact=True).click()
          expect(page.locator("#change-new")).to_have_attribute("type","password")
          assert len(writes)==count
          if not HOSTED:
            go("/settings?section=privacy")
            check_control(page,"erase-current-password","current password",touch=mobile)
          assert not unexpected and not base.ERRORS and not base.UNEXPECTED
          browser.close();print("PASS",width,theme,"hosted" if HOSTED else "local",flush=True)
    finally:cleanup()
if __name__=="__main__": run()
