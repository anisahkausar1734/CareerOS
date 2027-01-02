"""Current student Home journeys and account flow, synthetic loopback-only.

The mocks intentionally represent existing API contracts, not real credentials,
email delivery, database persistence or provider verification.
"""
import json,os,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
from time import perf_counter
PROFILE=None
RESUME="missing"
AUTH=[]
WRITES=[]
ROLE="Backend Engineer"
ROLES=[ROLE,"Frontend Engineer","AI/ML Engineer"]
def fulfill(route,code,data=None):
    route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data if data is not None else {}))
def respond(route,origin):
    global PROFILE
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
    if urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))!=origin:
        base.UNEXPECTED.append(req.url);route.abort();return
    if path in ("/api/auth/signup","/api/auth/verification/request","/api/auth/verification/confirm","/api/auth/login"):
        assert not base.HOSTED and method=="POST" and req.headers.get("x-csrf-token")=="synthetic-csrf"
        AUTH.append(path)
        if path=="/api/auth/signup":assert json.loads(req.post_data)=={"email":base.ACCOUNT["email"]}
        if path=="/api/auth/login":
            base.STATE["auth"]=True;return fulfill(route,200,base.ACCOUNT)
        return fulfill(route,200,{"message":"Synthetic accepted"})
    if path.startswith("/api/student-profile"):
        if method=="GET":return fulfill(route,404,{}) if PROFILE is None else fulfill(route,200,PROFILE)
        assert method in ("POST","PUT") and req.headers.get("x-csrf-token")=="synthetic-csrf"
        data=json.loads(req.post_data);WRITES.append(method);PROFILE=dict(PROFILE or {},**data,id="fictional",hasResume=False)
        return fulfill(route,200,PROFILE)
    if path=="/api/resume-analysis/me":
        if RESUME=="error":return fulfill(route,503,{})
        base.STATE["mode"]=RESUME;return base.response(route,origin)
    if path=="/api/career/skill-gap/me":
        assert method=="GET";role=PROFILE and PROFILE.get("dreamRole")
        return fulfill(route,200,{"analysisStatus":"READY" if role in ROLES else "ROLE_REQUIRED" if not role else "UNSUPPORTED_ROLE","targetRole":role,"supportedRoles":ROLES,"saved":True,"currentSkills":(PROFILE or {}).get("skills",[])})
    if path=="/api/roadmap/me":
        assert method=="GET";role=PROFILE and PROFILE.get("dreamRole")
        return fulfill(route,200,{"status":"READY" if role in ROLES else "ROLE_REQUIRED" if not role else "UNSUPPORTED_ROLE","targetRole":role,"supportedRoles":ROLES,"milestones":[{"id":"practice","title":"Practice SQL","completed":False}] if role in ROLES else [],"completedCount":0})
    if path=="/api/applications/me":return fulfill(route,200,[])
    if path=="/api/career-explorer/saved" and method=="GET" and not base.HOSTED:return fulfill(route,200,{"revision":0,"entries":[],"preferences":[]})
    if path=="/api/resume-builder/draft" and method=="GET" and not base.HOSTED:return fulfill(route,200,{"draftId":None,"revision":0,"draft":None,"updatedAt":None})
    return base.response(route,origin)
def persona(year,role=None,branch="CSE",goal=None,skills=None,hasResume=True):
    return dict(base.PROFILE,currentYear=year,branch=branch,dreamRole=role,exploring=role is None,nextGoal=goal,skills=skills if skills is not None else ["SQL"],weeklyHours=4,hasResume=hasResume)
def goto(page,origin,path):
    t=perf_counter();page.goto(origin+path,wait_until="domcontentloaded",timeout=90000);return perf_counter()-t
def home(page,origin,expected):
    seconds=goto(page,origin,"/dashboard")
    hero=page.locator(".home-hero-modern")
    expect(hero.get_by_text(expected,exact=True)).to_be_visible(timeout=45000)
    expect(page.get_by_text("Updating suggestions as your records load…",exact=True)).to_have_count(0,timeout=45000)
    print("LAB fixture dashboard navigation domcontentloaded seconds:",round(seconds,3),flush=True)
    return hero
def run(origin):
    global PROFILE,RESUME
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        if not base.HOSTED:
            base.STATE["auth"]=False
            goto(page,origin,"/register")
            page.get_by_label("Personal email").fill("bad-email")
            expect(page.locator("input[name=password]")).to_have_count(0)
            page.get_by_role("button",name="Continue to verification",exact=True).click()
            expect(page.get_by_label("Personal email")).to_have_attribute("aria-invalid","true")
            assert not AUTH
            page.get_by_label("Personal email").fill(base.ACCOUNT["email"])
            page.get_by_role("button",name="Continue to verification",exact=True).click()
            expect(page).to_have_url(origin+"/verify-email",timeout=45000)
            expect(page.get_by_role("button",name="Request verification code",exact=True)).not_to_be_visible()
            assert "/api/auth/verification/request" not in AUTH
            page.get_by_label("One-time code").fill("Z"*43)
            page.get_by_label("New password (at least 12 characters)").fill("FictionalTestPass123!")
            page.get_by_label("Confirm password",exact=True).fill("FictionalTestPass123!")
            page.get_by_role("button",name="Verify and set password").click()
            expect(page).to_have_url(origin+"/",timeout=45000)
            page.get_by_label("Email Address").fill(base.ACCOUNT["email"])
            page.get_by_label("Password",exact=True).fill("FictionalTestPass123!")
            page.get_by_role("button",name="Sign in",exact=True).click()
            expect(page).to_have_url(origin+"/profile-setup",timeout=45000)
            page.get_by_label("Display name (fictional for testing)").fill("Fictional First Year")
            page.get_by_label("Academic year").select_option("1st Year")
            page.get_by_role("radio",name="Help me find my direction").check()
            page.get_by_role("button",name="Start my plan").click()
            expect(page).to_have_url(origin+"/dashboard",timeout=45000)
            assert PROFILE["currentYear"]=="1st Year" and PROFILE["exploring"] and PROFILE["dreamRole"] is None
            base.check(True,"synthetic registration validation, one-time verification confirm, sign-in and first-year onboarding without required target/Resume")
        else:
            PROFILE=persona("1st Year",skills=[])
        hero=home(page,origin,"Finding my direction")
        expect(hero.get_by_role("link",name="Start your next action",exact=False)).to_have_attribute("href","/career-explorer")
        hero.get_by_role("link",name="Start your next action",exact=False).click()
        expect(page.get_by_role("heading",name="Career Explorer",exact=True)).to_be_visible(timeout=45000)
        base.check(True,"first-year without a role actual Home → Career Explorer")
        PROFILE=persona("2nd Year",ROLE,goal="LEARN_SKILLS")
        hero=home(page,origin,"2nd Year · CSE")
        expect(hero.get_by_text(ROLE,exact=True)).to_be_visible()
        expect(hero.get_by_role("link",name="Start your next action",exact=False)).to_have_attribute("href","/roadmap")
        base.check(True,"second-year recorded selected role and actual learning sequence")
        PROFILE=persona("3rd Year",skills=["SQL"],hasResume=True);RESUME="missing"
        hero=home(page,origin,"3rd Year · CSE")
        snapshot=page.get_by_role("article").filter(has=page.get_by_role("heading",name="Resume",exact=True))
        expect(snapshot.get_by_text("No current PDF",exact=True)).to_be_visible(timeout=45000)
        card=page.locator("#home-actions article").filter(has=page.get_by_role("heading",name="Create a fictional Resume draft" if base.HOSTED else "Create a first Resume draft",exact=True))
        expect(card.get_by_role("link",name="Open",exact=True)).to_have_attribute("href","/resume-center?view=builder")
        card.get_by_role("link",name="Open",exact=True).click()
        expect(page).to_have_url(origin+"/resume-center?view=builder",timeout=45000)
        expect(page.get_by_role("heading",name="Create Resume",exact=True)).to_be_visible(timeout=45000)
        base.check(True,"stale profile true cannot invent PDF; actual first draft opens Resume Builder")
        RESUME="ready";PROFILE["hasResume"]=False
        home(page,origin,"3rd Year · CSE");expect(snapshot.get_by_text("Current PDF saved",exact=True)).to_be_visible(timeout=45000)
        if not base.HOSTED:
            card=page.locator("#home-actions article").filter(has=page.get_by_role("heading",name="Review your Resume",exact=True));expect(card.get_by_role("link",name="Open",exact=True)).to_have_attribute("href","/resume-center")
        RESUME="error";home(page,origin,"3rd Year · CSE");expect(snapshot.get_by_text("Not available",exact=True)).to_be_visible(timeout=45000)
        if not base.HOSTED:
            card=page.locator("#home-actions article").filter(has=page.get_by_role("heading",name="Open Resume Centre",exact=True));expect(card.get_by_role("link",name="Open",exact=True)).to_have_attribute("href","/resume-center")
        base.check(True,"contradictory profile false and saved PDF, then outage remains unknown not absent")
        PROFILE=persona("4th Year",ROLE,goal="PREPARE_PLACEMENTS");RESUME="missing"
        hero=home(page,origin,"4th Year · CSE");expect(hero.get_by_text("Prepare for placements",exact=True)).to_be_visible()
        expect(page.locator("#home-actions a[href='/interview-prep']")).to_be_visible(timeout=45000)
        PROFILE=persona("2nd Year","Mechanical Design Engineer","Mechanical Engineering","HIGHER_STUDIES",["Engineering drawing"])
        hero=home(page,origin,"2nd Year · Mechanical Engineering");expect(hero.get_by_role("link",name="Start your next action",exact=False)).to_have_attribute("href","/career-explorer")
        base.check(True,"placement and unsupported non-CS/research paths stay connected without invented rubric")
        page.set_viewport_size({"width":390,"height":844});page.get_by_role("button",name="Dark mode",exact=True).click();assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
        base.STATE["auth"]=False;goto(page,origin,"/resume-center");expect(page).to_have_url(origin+"/",timeout=45000)
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        assert not [x for x in base.NETWORK if x[0] in ("POST","PUT","DELETE") and not x[1].startswith("/api/auth/")]
        base.check(True,"mobile charcoal, unauthenticated session denied protected deep link, no external/provider mutations")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print("Student journey audit:",len(base.PASSES),"browser groups",flush=True)
