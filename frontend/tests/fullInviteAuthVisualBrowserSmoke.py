"""Full-invite production auth and mobile visual regression using loopback-only mocked APIs.
Optional screenshots: CAREEROS_AUTH_SCREENSHOTS=/path/to/folder.
"""
import os, sys, json
from pathlib import Path
from urllib.parse import urlsplit
from datetime import datetime, timedelta,timezone
from playwright.sync_api import sync_playwright,expect
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/"tests"))
if "--hosted" not in sys.argv:sys.argv.append("--hosted")
import resumeCenterBrowserSmoke as base
from homeIntroBrowserSmoke import response as home_response
FEATURES=["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw"]
P="SyntheticCareerPassword!";EMAIL="student-fixture@example.test"
EMAIL_ONLY=os.environ.get("CAREEROS_EMAIL_ONLY_SMOKE")=="1"
ACCOUNT={**base.ACCOUNT,"email":EMAIL,"fullName":"Penny Fictional","success":True,"emailVerified":True}
state={"signed":False,"signup":False,"verified":False,"request":0}
calls=[];errors=[];unexpected=[];observations=[]
out=Path(os.environ["CAREEROS_AUTH_SCREENSHOTS"]) if os.environ.get("CAREEROS_AUTH_SCREENSHOTS") else None
if out:out.mkdir(parents=True,exist_ok=True)
def response(route,origin):
 req=route.request;url=urlsplit(req.url);path=url.path
 if f"{url.scheme}://{url.netloc}"!=origin:
  unexpected.append("outside "+req.url);return route.abort()
 if not path.startswith("/api/"):return route.continue_()
 calls.append((req.method,path))
 def reply(data=None,status=200):return route.fulfill(status=status,content_type="application/json",body=json.dumps({} if data is None else data))
 if path=="/api/beta/status":return reply({"enabled":True,"release":"full-invite","expiresAt":(datetime.now(timezone.utc)+timedelta(minutes=15)).isoformat(),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES,"emailAllowlistedSignup":EMAIL_ONLY})
 if path=="/api/auth/me":return reply(ACCOUNT if state["signed"] else {},200 if state["signed"] else 401)
 if path=="/api/auth/csrf":return reply({"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"})
 if path=="/api/beta/signup":
  assert req.method=="POST" and req.headers.get("x-csrf-token")=="synthetic-csrf"
  expected={"email":EMAIL,"fullName":"Pending Fictional" if EMAIL_ONLY else "Penny Fictional","adult":True,"privacyVersion":"full-v1"}
  if not EMAIL_ONLY:expected["inviteToken"]="ab"*32
  assert req.post_data_json==expected,req.post_data_json
  state["signup"]=True;return reply({},201)
 if path=="/api/auth/verification/request":
  state["request"]+=1;return reply({})
 if path=="/api/auth/verification/confirm":
  expected={"token":"a"*43,"newPassword":P}
  if EMAIL_ONLY:expected.update({"fullName":"Penny Fictional","adult":True,"privacyVersion":"full-v1"})
  assert state["signup"] and req.post_data_json==expected
  state["verified"]=True;return reply({})
 if path=="/api/auth/password/reset/request":
  assert req.post_data_json=={"email":EMAIL};return reply({})
 if path=="/api/auth/password/reset/confirm":
  assert req.post_data_json=={"token":"b"*43,"newPassword":P};return reply({})
 if path=="/api/auth/login":
  assert req.post_data_json["email"]==EMAIL
  if req.post_data_json["password"]!=P or not state["verified"]:return reply({},401)
  state["signed"]=True;base.STATE["auth"]=True;base.STATE["account"]=ACCOUNT;return reply(ACCOUNT)
 if path=="/api/notifications/me":return reply({"revision":0,"observedAt":datetime.now(timezone.utc).isoformat(),"today":"2027-01-02","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False})
 if path in ["/api/copilot/plans","/api/interview-practice/sessions","/api/resume-portfolio","/api/professional-records/me","/api/career-progress/snapshots"]:return reply([])
 if path.startswith("/api/ai/") or path.startswith("/api/jobs/search") or path.startswith("/api/internships/search") or path.startswith("/api/project-evidence"):
  unexpected.append(path);return reply({},403)
 return home_response(route,origin)
def capture(page,name):
 if not out:return
 page.evaluate("""Promise.all([...document.querySelectorAll('.careeros-brand-symbol,.careeros-brand-wordmark')].filter(e=>getComputedStyle(e).display!='none').map(e=>{const i=new Image();i.src=getComputedStyle(e).backgroundImage.slice(5,-2);return i.decode().catch(()=>null)}))""")
 page.screenshot(path=str(out/(name+".png")),full_page=True,animations="disabled")
def mark_theme(page,theme):
 actual=page.locator("html").get_attribute("data-career-theme")
 expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_count(1)
 if actual!=theme:page.get_by_role("button",name="Dark mode",exact=True).click()
 expect(page.locator("html")).to_have_attribute("data-career-theme",theme)
def metrics(page,path,w,theme):
 data=page.evaluate("""()=>{const eye=document.querySelector('.password-field-toggle'),pw=document.querySelector('#login-password'); const rect=e=>e?{w:Math.round(e.getBoundingClientRect().width),h:Math.round(e.getBoundingClientRect().height),l:Math.round(e.getBoundingClientRect().left),r:Math.round(e.getBoundingClientRect().right)}:null;const title=document.querySelector('.careeros-auth-tagline'),form=document.querySelector('.auth-form-panel');return {width:innerWidth,scrollWidth:document.documentElement.scrollWidth,tag:rect(title),eye:rect(eye),passwordPadding:pw?parseFloat(getComputedStyle(pw).paddingInlineEnd):null,form:rect(form),introVisible:document.querySelector('.auth-intro')?getComputedStyle(document.querySelector('.auth-intro')).display!=='none':null,benefitText:document.querySelector('.auth-intro')?.innerText||''}}""")
 assert data["scrollWidth"]<=w+2
 assert data["tag"] and data["tag"]["l"]>=0 and data["tag"]["r"]<=w+2
 if path=="/":assert data["passwordPadding"]>=52 and data["eye"]["w"]>=44 and data["eye"]["h"]>=44
 expect(page.locator(".auth-intro" if w>760 else ".auth-feature-inline")).to_be_visible()
 observations.append((path,w,theme,data))
def go(page,origin,path,heading):
 page.goto(origin+path,wait_until="domcontentloaded")
 expect(page.get_by_role("heading",name=heading,exact=True)).to_be_visible(timeout=30000)
def toggles(page,id,label):
 field=page.locator("#"+id);btn=page.get_by_role("button",name="Show "+label,exact=True)
 expect(field).to_have_attribute("type","password");expect(btn).to_be_visible()
 btn.focus();page.keyboard.press("Space");expect(field).to_have_attribute("type","text")
 page.keyboard.press("Enter");expect(field).to_have_attribute("type","password")
def run(origin):
 with sync_playwright() as p:
  browser=p.chromium.launch(executable_path=os.environ["CAREEROS_BROWSER_EXECUTABLE"],args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1440,"height":900});ctx.route("**/*",lambda r:response(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:errors.append(str(e)));page.set_default_timeout(30000)
  for path,heading,name in [("/","Welcome back","login"),("/register","Create your account","register")]:
   for width,height in [(1440,900),(390,844),(320,844)]:
    page.set_viewport_size({"width":width,"height":height});go(page,origin,path,heading)
    for theme in ["light","dark"]:
     mark_theme(page,theme);metrics(page,path,width,theme)
     capture(page,f"{name}-{width}-{theme}")
     if path=="/register":
      assert page.locator("input[name=password]").count()==0
      expect(page.get_by_role("button",name="Continue to verification")).to_be_disabled()
  page.set_viewport_size({"width":390,"height":844});go(page,origin,"/register","Create your account");mark_theme(page,"light")
  page.get_by_label("Display name",exact=True).fill("Pending Fictional" if EMAIL_ONLY else "Penny Fictional")
  if EMAIL_ONLY:expect(page.get_by_label("Private invitation",exact=True)).to_have_count(0)
  else:page.get_by_label("Private invitation",exact=True).fill("ab"*32)
  page.get_by_label("Personal email",exact=True).fill(EMAIL)
  page.get_by_text("Read privacy and evaluation details",exact=True).click()
  for material in ["Render and MongoDB Atlas","Brevo","within seven days","backups and email-delivery metadata","separate consent"]:
   expect(page.locator(".auth-consents details")).to_contain_text(material)
  page.get_by_label("I confirm I am at least 18.",exact=True).check();page.get_by_label("I agree to the evaluation privacy notice",exact=False).check()
  page.get_by_role("button",name="Continue to verification").click()
  expect(page.get_by_role("heading",name="Verify email",exact=True)).to_be_visible()
  expect(page.get_by_text("Use your approved email address." if EMAIL_ONLY else "Use your invited email address.",exact=False)).to_be_visible()
  expect(page.get_by_text("The code expires after 30 minutes.",exact=False)).to_be_visible()
  expect(page.get_by_text("Never share a code or use a real student’s email.",exact=False)).to_have_count(0)
  expect(page.get_by_role("button",name="Request verification code")).not_to_be_visible()
  assert page.locator("main h2").all_inner_texts()[0]=="Confirm code and choose a password"
  capture(page,"verify-390-light")
  toggles(page,"code-new-password","new password");toggles(page,"code-confirm-password","confirmation password")
  page.get_by_label("One-time code").fill("a"*43);page.locator("#code-new-password").fill(P);page.locator("#code-confirm-password").fill(P)
  if EMAIL_ONLY:
   expect(page.get_by_label("Your display name",exact=True)).to_have_value("Pending Fictional")
   expect(page.get_by_role("button",name="Verify and set password")).to_be_disabled()
   page.get_by_label("Your display name",exact=True).fill("Penny Fictional")
   page.get_by_label("I confirm I am at least 18.",exact=True).check()
   page.get_by_label("I agree to the evaluation privacy notice",exact=False).check()
   assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
  page.get_by_role("button",name="Verify and set password").click();expect(page.get_by_role("heading",name="Welcome back")).to_be_visible()
  assert state["request"]==0
  print("PASS exact passwordless invitation payload, consent and retention disclosures, verify and set password without additional request",flush=True)
  go(page,origin,"/verify-email","Verify email")
  expect(page.get_by_role("button",name="Request verification code")).not_to_be_visible()
  page.get_by_text("No code or code expired? Request a new code",exact=True).press("Enter")
  expect(page.get_by_text("A newly issued code replaces the previous one.",exact=False)).to_be_visible()
  page.get_by_label("Email",exact=True).fill(EMAIL)
  page.get_by_role("button",name="Request verification code").click()
  expect(page.get_by_role("status")).to_contain_text("If the address is eligible")
  assert state["request"]==1
  print("PASS explicit secondary resend with latest-code warning and generic response",flush=True)
  go(page,origin,"/reset-password","Reset password");capture(page,"reset-390-light")
  toggles(page,"code-new-password","new password");toggles(page,"code-confirm-password","confirmation password")
  page.get_by_label("Email",exact=True).fill(EMAIL);page.get_by_role("button",name="Request reset code").click();expect(page.get_by_role("status")).to_be_visible()
  page.get_by_label("One-time code").fill("b"*43);page.locator("#code-new-password").fill(P);page.locator("#code-confirm-password").fill(P)
  page.get_by_role("button",name="Reset password",exact=True).click();expect(page.get_by_role("heading",name="Welcome back")).to_be_visible()
  print("PASS reset request/confirm route, both visibility toggles",flush=True)
  page.locator("#login-email").fill(EMAIL);page.locator("#login-password").fill("WrongSyntheticPassword!");toggles(page,"login-password","password")
  page.get_by_role("button",name="Sign in").click();expect(page.get_by_role("alert")).to_contain_text("Sign-in failed")
  page.locator("#login-password").fill(P);page.get_by_role("button",name="Sign in").click()
  expect(page).to_have_url(origin+"/dashboard",timeout=30000)
  expect(page.get_by_role("heading",name="Welcome back, Penny.",exact=True)).to_be_visible()
  directory=page.locator(".home-feature-directory");expect(directory).to_be_visible();assert directory.get_attribute("open") is None
  directory.locator("summary").press("Enter");expect(directory.locator(".home-feature-grid")).to_be_visible()
  assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
  capture(page,"dashboard-390")
  print("PASS verified sign-in failure/success, dashboard feature directory opens using keyboard and mobile no page overflow",flush=True)
  print(f"PASS {len(observations)} actual auth viewport/theme combinations (including 320px), one accessible theme toggle, eye padding, product copy and no overflow",flush=True)
  assert not errors and not unexpected and not base.ERRORS and not base.UNEXPECTED
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
