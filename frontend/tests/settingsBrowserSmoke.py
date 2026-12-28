"""Synthetic Settings navigation and device/private preference smoke, no live API."""
import json, os, urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import notificationCentreBrowserSmoke as notifications

private_calls=[]; ai_enabled=False
def respond(route,origin):
    req=route.request
    u=urllib.parse.urlsplit(req.url)
    if urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))!=origin:
        base.UNEXPECTED.append(req.url);route.abort();return
    if u.path.startswith("/api/ai/"):
        private_calls.append((req.method,u.path))
        if u.path.endswith("/status") and req.method=="GET":
            return route.fulfill(status=200,content_type="application/json",body=json.dumps({"enabled":ai_enabled,"provider":"GroqCloud","model":"openai/gpt-oss-20b" if ai_enabled else None,"message":"Synthetic fixture only","retainedLimit":10}))
        if u.path.endswith(("/results","/threads")) and req.method=="GET":return route.fulfill(status=200,content_type="application/json",body="[]")
        raise AssertionError("Unexpected external AI request")
    if u.path.startswith("/api/privacy/"):
        private_calls.append((req.method,u.path));raise AssertionError("Unexpected private data mutation/export")
    if u.path==notifications.endpoint:return notifications.respond(route,origin)
    if u.path in ("/api/career/skill-gap/me","/api/roadmap/me") and req.method=="GET":return route.fulfill(status=404,content_type="application/json",body="{}")
    if u.path=="/api/applications/me" and req.method=="GET":return route.fulfill(status=200,content_type="application/json",body="[]")
    return base.response(route,origin)

def goto(page,origin,path):
    page.goto(origin+path,wait_until="domcontentloaded",timeout=90000)
def run(origin):
    global ai_enabled
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page()
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        goto(page,origin,"/settings")
        expect(page.get_by_role("heading",name="Settings",exact=True)).to_be_visible(timeout=45000)
        nav=page.get_by_role("navigation",name="CareerOS navigation")
        expect(nav.get_by_role("link",name="Settings",exact=True)).to_be_visible()
        assert not nav.get_by_role("link",name="Account Security",exact=True).count()
        assert nav.get_by_role("link").all_text_contents()[-2:]==["Help & Feedback","Settings"]
        for group in ("Workspace","Discover & Plan","Build & Prepare","Opportunities","Your Journey"):
            expect(nav.get_by_role("region",name=group)).to_be_visible()
        assert nav.get_by_role("link",name="Settings",exact=True).get_attribute("aria-current")=="page"
        page.get_by_role("searchbox",name="Search CareerOS features").fill("settings")
        expect(page.locator("#career-feature-search-results").get_by_role("link",name="Settings")).to_have_attribute("href","/settings")
        page.keyboard.press("Escape")
        expect(nav.get_by_role("link",name="Help & Feedback",exact=True)).to_be_visible()
        base.check(True,"signed-in Settings replaces duplicate sidebar Account Security entry")
        # Theme is a real device preference, not an account mutation.
        before=len([x for x in base.NETWORK if x[0]!="GET"])
        page.get_by_role("group",name="Appearance theme").get_by_role("button",name="Dark",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
        assert page.evaluate("localStorage.getItem('careeros-theme')")=="dark"
        page.reload(wait_until="domcontentloaded",timeout=90000)
        expect(page.get_by_role("heading",name="Settings",exact=True)).to_be_visible(timeout=45000)
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
        page.get_by_role("group",name="Appearance theme").get_by_role("button",name="Light",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","light")
        assert len([x for x in base.NETWORK if x[0]!="GET"])==before
        base.check(True,"actual theme and reload persist device-only without mutation")
        goto(page,origin,"/settings?section=notifications")
        if base.HOSTED:
            expect(page.get_by_text("Private notifications are unavailable",exact=False)).to_be_visible(timeout=45000)
            assert not notifications.calls
        else:
            expect(page.get_by_role("heading",name="Notification preferences",exact=True)).to_be_visible(timeout=45000)
            page.get_by_label("Reminder lead time").select_option("7")
            page.get_by_label("Time zone (IANA)").fill("UTC")
            page.get_by_role("button",name="Save preferences",exact=True).click()
            expect(page.get_by_text("Saved time zone:",exact=False)).to_contain_text("UTC",timeout=45000)
            assert notifications.state["preferences"]["leadDays"]==7 and notifications.state["preferences"]["timeZone"]=="UTC"
            assert notifications.calls[-1][1]["action"]=="SET_PREFERENCES"
        base.check(True,"Settings uses shared existing notification state and revision; hosted has no private request")
        goto(page,origin,"/account-security")
        expect(page.get_by_role("heading",name="Settings",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("heading",name="Account and security",exact=True)).to_be_visible()
        expect(page.get_by_role("heading",name="Change password",exact=True)).to_be_visible()
        expect(page.get_by_role("heading",name="Email verification",exact=True)).to_be_visible()
        expect(page.get_by_role("heading",name="Data & privacy",exact=True)).to_be_visible() # both on legacy route
        goto(page,origin,"/settings?section=account")
        expect(page.get_by_role("heading",name="Change password",exact=True)).to_be_visible(timeout=45000)
        assert not page.get_by_role("heading",name="Data & privacy",exact=True).count()
        goto(page,origin,"/settings?section=privacy")
        expect(page.get_by_role("heading",name="Data & privacy",exact=True)).to_be_visible(timeout=45000)
        if base.HOSTED:
            expect(page.get_by_text("Export and account erasure are disabled",exact=False)).to_be_visible()
            assert not page.get_by_text("Export selected database records",exact=True).count()
        else:
            expect(page.get_by_text("Export selected database records",exact=True)).to_be_visible()
        assert not page.get_by_role("heading",name="Change password",exact=True).count()
        goto(page,origin,"/account-security#privacy")
        expect(page.get_by_role("heading",name="Data & privacy",exact=True)).to_be_visible(timeout=45000)
        assert not private_calls
        base.check(True,"legacy account link, direct privacy section; no implicit export/erase")
        goto(page,origin,"/settings?section=language")
        expect(page.get_by_role("heading",name="Settings",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_text("CareerOS currently supports an English interface.",exact=False)).to_be_visible()
        if base.HOSTED:
            assert not page.get_by_label("Default AI response language").count()
            assert page.evaluate("localStorage.getItem('careeros-ai-response-language')") is None
        else:
            page.get_by_label("Default AI response language").select_option("HINDI")
            expect(page.get_by_role("status").filter(has_text="Preference saved on this device")).to_be_visible()
            assert page.evaluate("localStorage.getItem('careeros-ai-response-language')")=="HINDI"
            page.reload(wait_until="domcontentloaded",timeout=90000)
            expect(page.get_by_label("Default AI response language")).to_have_value("HINDI",timeout=45000)
        goto(page,origin,"/settings?section=ai")
        expect(page.get_by_role("heading",name="Settings",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_text("No blanket consent or automatic requests.",exact=False)).to_be_visible()
        assert not private_calls
        page.get_by_role("link",name="Language & Region",exact=True).last.click()
        if base.HOSTED:assert not page.get_by_label("Default AI response language").count()
        else:expect(page.get_by_label("Default AI response language")).to_have_value("HINDI")
        # The default changes only device state; optional external AI remains separately gated.
        goto(page,origin,"/settings?section=ai")
        expect(page.get_by_role("heading",name="AI and personalization",exact=True)).to_be_visible(timeout=45000)
        ai_enabled=True
        page.get_by_role("link",name="Manage Copilot guidance",exact=False).click()
        expect(page.get_by_role("heading",name="Career Copilot",exact=True)).to_be_visible(timeout=45000)
        page.get_by_role("heading",name="Optional external AI guidance",exact=True).click()
        if base.HOSTED:
            expect(page.get_by_text("Unavailable in closed hosted pilot",exact=True)).to_be_visible(timeout=45000)
            assert not private_calls
        else:
            expect(page.get_by_label("Response language")).to_have_value("HINDI",timeout=45000)
            expect(page.get_by_role("button",name="Preview exact request")).to_be_disabled()
            assert any(path.endswith("/status") for _,path in private_calls)
        assert not [x for x in private_calls if x[0]!="GET"]
        base.check(True,"new optional AI request inherits device language without preview or generation; closed hosted no setting or AI request")
        goto(page,origin,"/settings?section=ai")
        expect(page.get_by_role("heading",name="AI and personalization",exact=True)).to_be_visible(timeout=45000)
        page.set_viewport_size({"width":390,"height":844})
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark")
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,"language/AI transparency, dark mobile responsive without external request")
        # Mail validation remains isolated standalone; legacy exact route is intentionally retained.
        if not base.HOSTED:
            base.STATE["account"]=dict(base.ACCOUNT,mailValidation=True)
            goto(page,origin,"/settings?section=privacy")
            expect(page).to_have_url(origin+"/account-security",timeout=45000)
            expect(page.get_by_role("heading",name="Account Security",exact=True)).to_be_visible(timeout=45000)
            expect(page.get_by_role("heading",name="Controlled email validation only",exact=True)).to_be_visible()
            assert not page.get_by_role("navigation",name="CareerOS navigation").count()
            assert not page.get_by_text("Export selected database records",exact=True).count()
            base.check(True,"mail-validation allows only standalone legacy account controls")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print("Settings:",len(base.PASSES),"browser groups",flush=True)
