"""Synthetic loopback public authentication tagline, desktop/mobile/light/dark."""
import os,re,urllib.parse
from pathlib import Path
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
from approvedBrandBrowserSmoke import respond as prior,check_mark
def respond(route,origin):
    if urllib.parse.urlsplit(route.request.url).path=="/api/beta/status":
        route.fulfill(status=200,content_type="application/json",body='{"enabled":false}');return
    return prior(route,origin)

OUT=Path(os.environ.get("CAREEROS_TAGLINE_SCREENSHOTS","/tmp/careeros-tagline-preview"))
OUT.mkdir(parents=True,exist_ok=True)
TAGLINE="Built for What's Next."

def check_tagline(page,mode):
    expect(page.locator("html")).to_have_attribute("data-career-theme",mode)
    logo=page.locator(".careeros-auth-brand")
    check_mark(logo,mode)
    tagline=page.get_by_text(TAGLINE,exact=True)
    expect(tagline).to_have_count(1)
    expect(tagline).to_be_visible()
    assert tagline.evaluate(r"""e=>{
      const c=getComputedStyle(e);const surface=e.closest('.career-auth-card,.career-panel,.auth-page');
      if(!surface)return false;
      const rgb=s=>s.match(/[\d.]+/g)?.slice(0,3).map(Number);
      const lum=a=>a.map(v=>v/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4).reduce((s,v,i)=>s+v*[.2126,.7152,.0722][i],0);
      const fg=rgb(c.color),bg=rgb(getComputedStyle(surface).backgroundColor);
      if(!fg||!bg)return false;
      const x=lum(fg),y=lum(bg);
      return parseFloat(c.fontSize)>=14&&(Math.max(x,y)+.05)/(Math.min(x,y)+.05)>=4.5;
    }"""),"Tagline readability/contrast"
    logo_box=logo.bounding_box();text_box=tagline.bounding_box()
    assert logo_box and text_box and text_box["x"]>=0 and text_box["x"]+text_box["width"]<=page.viewport_size["width"]+2,(logo_box,text_box)
    expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_count(1)
    assert page.evaluate("document.documentElement.scrollWidth<=window.innerWidth+2"),"Horizontal overflow"

def capture(page,prefix):
    logo=page.locator(".careeros-auth-brand")
    logo.evaluate("""e=>Promise.all([...e.querySelectorAll('.careeros-brand-symbol,.careeros-brand-wordmark')].map(n=>{
      const i=new Image();i.src=getComputedStyle(n).backgroundImage.slice(5,-2);return i.decode();
    }))""")
    # Synthetic empty form only, never enter credentials.
    page.screenshot(path=str(OUT/(prefix+".png")),full_page=False)

def check_target(page,path):
    if path=="/":
        expect(page.get_by_role("button",name="Sign in",exact=True)).to_be_visible()
        expect(page.get_by_role("heading",name="Welcome back",exact=True)).to_be_visible()
        expect(page.locator(".auth-intro" if page.viewport_size["width"]>760 else ".auth-feature-inline")).to_be_visible()
    elif base.HOSTED:
        expect(page.get_by_role("heading",name="Private synthetic pilot",exact=True)).to_be_visible()
        expect(page.get_by_role("link",name="Return to sign-in",exact=True)).to_be_visible()
    else:
        heading={"/register":"Create your account","/verify-email":"Verify email","/reset-password":"Reset password"}[path]
        expect(page.get_by_role("heading",name=heading,exact=True)).to_be_visible()
        if path=="/register":
            expect(page.get_by_role("button",name="Continue to verification",exact=True)).to_be_visible()
            expect(page.locator("input[name=password]")).to_have_count(0)

def run(origin):
    base.STATE["auth"]=False
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(35000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        for path,label in [("/","signin"),("/register","register")]:
            page.goto(origin+path,wait_until="domcontentloaded",timeout=60000)
            if page.locator("html").get_attribute("data-career-theme")=="dark":
                page.get_by_role("button",name="Dark mode",exact=True).click()
            check_target(page,path);check_tagline(page,"light");capture(page,label+"-desktop-light")
            page.get_by_role("button",name="Dark mode",exact=True).click()
            check_target(page,path);check_tagline(page,"dark");capture(page,label+"-desktop-dark")
            page.set_viewport_size({"width":390,"height":844})
            check_target(page,path);check_tagline(page,"dark");capture(page,label+"-mobile-dark")
            page.get_by_role("button",name="Dark mode",exact=True).click()
            check_target(page,path);check_tagline(page,"light");capture(page,label+"-mobile-light")
            page.set_viewport_size({"width":1440,"height":900})
            base.check(True,label+" exact visible tagline and approved logo with intact heading and actions, 4 desktop/mobile light/dark combinations")
        for path in ["/verify-email","/reset-password"]:
            page.goto(origin+path,wait_until="domcontentloaded",timeout=60000)
            check_target(page,path);check_tagline(page,"light")
            if path=="/verify-email" and not base.HOSTED:
                expect(page.get_by_role("button",name="Request verification code")).not_to_be_visible()
                expect(page.get_by_role("button",name="Verify and set password")).to_be_visible()
            page.get_by_role("button",name="Dark mode",exact=True).click()
            check_tagline(page,"dark")
            page.get_by_role("button",name="Dark mode",exact=True).click()
        base.check(True,"email verification and reset (closed hosted notice when applicable) retain headings and one theme-readable tagline")
        base.STATE["auth"]=True
        page.goto(origin+"/resume-refinement",wait_until="domcontentloaded",timeout=60000)
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        expect(page.get_by_text(TAGLINE,exact=True)).to_have_count(0)
        check_mark(page.locator(".career-sidebar-brand").get_by_role("img",name="CareerOS",exact=True),"light")
        base.check(True,"protected sidebar and refinement do not display public auth tagline")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        assert not any(method=="POST" for method,*_ in base.NETWORK), "No account writes"
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Authentication tagline: {len(base.PASSES)} groups, {len(base.NETWORK)} synthetic requests",flush=True)
