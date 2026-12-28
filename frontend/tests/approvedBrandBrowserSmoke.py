"""Synthetic loopback brand rendering: real exact PNGs, auth and global shell."""
import os,re
from pathlib import Path
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
from globalNavigationBrowserSmoke import respond as prior
import urllib.parse
STATE={"onboarding":False}
def respond(route,origin):
    if STATE["onboarding"] and urllib.parse.urlsplit(route.request.url).path.startswith("/api/student-profile/"):
        route.fulfill(status=404,content_type="application/json",body="{}");return
    return prior(route,origin)
OUT=Path(os.environ.get("CAREEROS_BRAND_SCREENSHOTS","/tmp/careeros-brand-previews"));OUT.mkdir(parents=True,exist_ok=True)
def check_mark(locator,mode):
    expect(locator).to_be_visible()
    assert locator.get_attribute("aria-label")=="CareerOS"
    symbol=locator.locator(".careeros-brand-symbol");expect(symbol).to_be_visible()
    actual=symbol.evaluate("(e)=>getComputedStyle(e).backgroundImage")
    assert f"careeros-{mode}" in actual,actual
    for child in locator.locator(".careeros-brand-symbol,.careeros-brand-wordmark").all():
        b=child.bounding_box();assert b and b["width"]>10 and b["height"]>8,b
    assert locator.evaluate("(e)=>e.scrollWidth<=e.clientWidth+2")
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":850})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(35000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.goto(origin+"/resume-refinement",wait_until="domcontentloaded",timeout=60000)
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        header=page.locator(".career-sidebar-brand");mark=header.get_by_role("img",name="CareerOS",exact=True)
        check_mark(mark,"light")
        assert page.title()=="CareerOS"
        expect(page.locator("#career-favicon")).to_have_attribute("href","/favicon.svg")
        assert header.get_by_role("button",name="Collapse sidebar").bounding_box()["x"]+header.get_by_role("button",name="Collapse sidebar").bounding_box()["width"]<=header.bounding_box()["x"]+header.bounding_box()["width"]+1
        back=page.get_by_role("button",name="Back",exact=True)
        assert back.evaluate("(e)=>getComputedStyle(e).backgroundColor")=="rgba(0, 0, 0, 0)"
        assert back.evaluate("(e)=>getComputedStyle(e).borderTopColor")=="rgba(0, 0, 0, 0)"
        assert back.bounding_box()["width"]>=36
        # Wait on CSS image requests independently before recording previews.
        page.evaluate("Promise.all([...document.querySelectorAll('.careeros-brand-symbol,.careeros-brand-wordmark')].map(e=>{const i=new Image();i.src=getComputedStyle(e).backgroundImage.slice(5,-2);return i.decode()}))")
        header.screenshot(path=str(OUT/"sidebar-light.png"));page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.locator("html")).to_have_attribute("data-career-theme","dark");check_mark(mark,"dark")
        expect(page.locator("#career-favicon")).to_have_attribute("href","/favicon-dark.svg")
        page.evaluate("Promise.all([...document.querySelectorAll('.careeros-brand-symbol,.careeros-brand-wordmark')].map(e=>{const i=new Image();i.src=getComputedStyle(e).backgroundImage.slice(5,-2);return i.decode()}))")
        header.screenshot(path=str(OUT/"sidebar-dark.png"))
        page.get_by_role("button",name="Collapse sidebar").click();collapsed=page.locator(".careeros-collapsed-brand")
        check_mark(collapsed,"dark");expect(collapsed.locator(".careeros-brand-wordmark")).to_have_count(0)
        page.get_by_role("button",name="Expand sidebar").click();check_mark(mark,"dark")
        page.set_viewport_size({"width":390,"height":844});expect(page.get_by_role("button",name="Expand sidebar")).to_be_visible()
        check_mark(collapsed,"dark")
        page.get_by_role("button",name="Expand sidebar").click();check_mark(mark,"dark")
        assert header.bounding_box()["width"]<=300;header.screenshot(path=str(OUT/"mobile-dark.png"))
        page.keyboard.press("Escape");page.get_by_role("button",name="Dark mode",exact=True).click();check_mark(collapsed,"light")
        base.check(True,"exact logo crop and theme favicon, unboxed Back, desktop/sidebar and mobile collapse/drawer")
        if not base.HOSTED:
            STATE["onboarding"]=True
            page.goto(origin+"/profile-setup",wait_until="domcontentloaded",timeout=60000)
            expect(page.get_by_role("heading",name="Make CareerOS yours")).to_be_visible();check_mark(page.locator(".careeros-setup-brand"),"light");STATE["onboarding"]=False
        base.STATE["auth"]=False
        page.goto(origin+"/",wait_until="domcontentloaded",timeout=60000)
        expect(page.get_by_role("button",name="Sign in")).to_be_visible()
        logo=page.locator(".careeros-auth-brand");check_mark(logo,"light");expect(logo).to_have_count(1)
        page.evaluate("Promise.all([...document.querySelectorAll('.careeros-brand-symbol,.careeros-brand-wordmark')].map(e=>{const i=new Image();i.src=getComputedStyle(e).backgroundImage.slice(5,-2);return i.decode()}))")
        logo.screenshot(path=str(OUT/"sign-in-light.png"))
        page.get_by_role("button",name="Dark mode",exact=True).click();check_mark(logo,"dark");expect(page.locator("#career-favicon")).to_have_attribute("href","/favicon-dark.svg")
        page.evaluate("Promise.all([...document.querySelectorAll('.careeros-brand-symbol,.careeros-brand-wordmark')].map(e=>{const i=new Image();i.src=getComputedStyle(e).backgroundImage.slice(5,-2);return i.decode()}))")
        logo.screenshot(path=str(OUT/"sign-in-dark.png"))
        page.reload(wait_until="domcontentloaded",timeout=60000);check_mark(logo,"dark")
        for path in ["/register","/verify-email","/reset-password"]:
            page.goto(origin+path,wait_until="domcontentloaded",timeout=60000)
            check_mark(page.locator(".careeros-auth-brand"),"dark");expect(page.locator(".careeros-auth-brand")).to_have_count(1)
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,"sign-in light and dark, persistent theme, registration/recovery and standalone onboarding branding")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Approved branding: {len(base.PASSES)} groups, {len(base.NETWORK)} mocked requests",flush=True)
