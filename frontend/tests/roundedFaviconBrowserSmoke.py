"""Test the favicon link and actual Chromium image raster, plus last sidebar link."""
from pathlib import Path
import os, base64
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
from approvedBrandBrowserSmoke import respond, check_mark

OUT=Path(os.environ.get("CAREEROS_FAVICON_SCREENSHOTS","/tmp/careeros-rounded-favicon-preview"))
OUT.mkdir(parents=True,exist_ok=True)

def check_favicon(page, mode):
    href="/favicon-dark.svg" if mode=="dark" else "/favicon.svg"
    expect(page.locator("#career-favicon")).to_have_attribute("href",href)
    data=page.evaluate("""async (mode)=>{
      const href=document.querySelector("#career-favicon").href;
      const img=new Image(); img.src=href; await img.decode();
      const sizes=[16,32];
      return {width:img.naturalWidth,height:img.naturalHeight,rasters:sizes.map(n=>{
        const c=document.createElement("canvas"); c.width=n;c.height=n;
        const ctx=c.getContext("2d",{willReadFrequently:true});ctx.drawImage(img,0,0,n,n);
        const d=ctx.getImageData(0,0,n,n).data;
        const at=(x,y)=>Array.from(d.slice(4*(y*n+x),4*(y*n+x)+4));
        let opaque=0,background=0,color=0,sparkle=0;
        for(let y=0;y<n;y++) for(let x=0;x<n;x++){
          const [r,g,b,a]=at(x,y);
          if(a<245)continue;
          opaque++;
          if(mode==="light"?r>230&&g>215&&g<246&&b>245&&b>g+5:r<60&&g<60&&b<80)background++;
          if(Math.max(r,g,b)-Math.min(r,g,b)>45&&b>r&&b>g){
            color++;
            if(x>=.68*n&&y<.45*n)sparkle++;
          }
        }
        return {n,corners:[at(0,0)[3],at(n-1,0)[3],at(0,n-1)[3],at(n-1,n-1)[3]],opaque,background,color,sparkle,png:c.toDataURL()};
      })};
    }""",mode)
    assert data["width"]==data["height"]==64,data
    for r in data["rasters"]:
        n=r["n"]
        assert r["corners"]==[0,0,0,0],(mode,r)
        assert r["opaque"]>n*n*.6,(mode,r)
        assert r["background"]>n*n*.12,(mode,r)
        assert r["color"]>n*n*.07,(mode,r)
        assert r["sparkle"]>1,(mode,r)
        (OUT/f"{mode}-{n}.png").write_bytes(base64.b64decode(r["png"].split(",",1)[1]))
    base.check(True,f"{mode} actual linked favicon decoded, rounded transparent corners, readable colored symbol and sparkle at 16/32px")

def check_last_sidebar(page):
    nav=page.get_by_role("navigation",name="CareerOS navigation")
    link=nav.get_by_role("link",name="Account Security",exact=True)
    expect(link).to_have_count(1)
    assert nav.get_by_role("link").last.get_attribute("href")=="/account-security"
    link.scroll_into_view_if_needed()
    expect(link).to_be_visible()
    assert link.locator("svg").count()==1
    return link

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":850})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(35000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.goto(origin+"/resume-refinement",wait_until="domcontentloaded",timeout=60000)
        expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible()
        check_mark(page.locator(".career-sidebar-brand").get_by_role("img",name="CareerOS",exact=True),"light")
        check_favicon(page,"light")
        link=check_last_sidebar(page)
        link.click()
        expect(page.get_by_role("heading",name="Account Security",exact=True)).to_be_visible()
        expect(page.get_by_role("navigation",name="CareerOS navigation").get_by_role("link",name="Account Security",exact=True)).to_have_attribute("aria-current","page")
        page.get_by_role("button",name="Dark mode",exact=True).click()
        check_favicon(page,"dark")
        page.get_by_role("button",name="Collapse sidebar").click()
        page.get_by_role("button",name="Expand sidebar").click()
        check_last_sidebar(page)
        page.set_viewport_size({"width":390,"height":844})
        expect(page.get_by_role("button",name="Expand sidebar")).to_be_visible()
        page.get_by_role("button",name="Expand sidebar").click()
        check_last_sidebar(page).click()
        expect(page.get_by_role("heading",name="Account Security",exact=True)).to_be_visible()
        base.check(True,"Account Security remains sole last sidebar link and opens protected route with desktop, collapse and mobile drawer")
        page.reload(wait_until="domcontentloaded",timeout=60000)
        expect(page.get_by_role("heading",name="Account Security",exact=True)).to_be_visible()
        check_favicon(page,"dark")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Rounded favicon + sidebar: {len(base.PASSES)} groups, {len(base.NETWORK)} mocked requests",flush=True)
