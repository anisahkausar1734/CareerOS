"""Manual-targeted contrast and accessibility probe. Heuristic flat-background ratios only."""
import os,json,sys
from playwright.sync_api import sync_playwright,expect
import uiAuditMatrix as audit
import resumeCenterBrowserSmoke as base
PROBE=r"""()=>{const visible=e=>e.checkVisibility({checkOpacity:true,checkVisibilityCSS:true,contentVisibilityAuto:true})&&!e.closest('[hidden],[aria-hidden=true]')&&!([...e.parentElement?.closest('details:not([open])')?.children||[]].length&&e.parentElement.closest('details:not([open])')&&!e.closest('summary'));
const rgb=s=>{const m=s.match(/^rgba?\(([^)]+)\)$/);return m?m[1].split(',').map(Number):null};const luminance=c=>c.slice(0,3).map(v=>{v/=255;return v<=0.04045?v/12.92:((v+.055)/1.055)**2.4}).reduce((a,v,i)=>a+v*[.2126,.7152,.0722][i],0);
const bg=e=>{for(let el=e;el;el=el.parentElement){let s=getComputedStyle(el);if(s.backgroundImage!=='none')return null;const c=rgb(s.backgroundColor);if(c&&(c.length===3||c[3]>=.99))return c;if(c&&c[3]>0)return null;}return [255,255,255]};
const ratio=(a,b)=>{const x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05)};
const invalid=[];const seen=new Set();const controls=[...document.querySelectorAll('input:not([type=hidden]),textarea,select,button')].filter(visible).filter(e=>!e.disabled);
for(const e of [...document.querySelectorAll('p,span,a,button,h1,h2,h3,small,label,strong,dt,dd')].filter(visible).filter(e=>!e.closest(':disabled'))){const direct=[...e.childNodes].filter(n=>n.nodeType===3).map(n=>n.textContent.trim()).filter(Boolean).join(' ');if(!direct)continue;const style=getComputedStyle(e),fg=rgb(style.color),back=bg(e);if(!fg||!back||fg.length===4&&fg[3]<.99||Number(style.opacity)<.99)continue;const size=parseFloat(style.fontSize),bold=parseInt(style.fontWeight)>=700,threshold=size>=24||bold&&size>=18.66?3:4.5;const c=ratio(fg,back);if(c<threshold){const key=[style.color,back.toString(),style.fontSize,threshold].join('|');if(!seen.has(key)){invalid.push({text:direct.slice(0,100),ratio:Number(c.toFixed(2)),fg:style.color,bg:back,tag:e.tagName,className:e.className?.toString().slice(0,150),size});seen.add(key)}}}
const placeholders=controls.filter(e=>e.placeholder&&!e.value).map(e=>{const style=getComputedStyle(e,'::placeholder'),fg=rgb(style.color),back=bg(e);if(!fg||!back)return null;const c=ratio(fg,back);return {placeholder:e.placeholder,ratio:Number(c.toFixed(2)),fg:style.color,bg:back,opacity:style.opacity,className:e.className?.toString().slice(0,120)}}).filter(r=>r&&r.ratio<4.5);
const unnamed=controls.filter(e=>!(e.getAttribute('aria-label')||e.getAttribute('aria-labelledby')||[...(e.labels||[])].map(l=>l.innerText).join(' ')||e.innerText||e.title||'').trim()&&(!e.closest('label')||!e.closest('label').innerText.trim())).map(e=>e.outerHTML.slice(0,500));return {invalid,placeholders,unnamed};}"""
def run(origin):
 results=[]
 with sync_playwright() as pw:
  browser=pw.chromium.launch(executable_path=os.environ["CAREEROS_BROWSER_EXECUTABLE"],args=base.FLAGS,headless=True,timeout=30000)
  ctx=browser.new_context(viewport={"width":1440,"height":900},reduced_motion="reduce");ctx.route("**/*",lambda r:audit.respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:audit.errors.append([audit.current,str(e)]))
  routes=["/","/register","/verify-email","/reset-password","/profile-setup","/dashboard","/copilot","/career-explorer","/roadmap","/skill-gap","/resources","/project-intelligence","/resume-center","/resume-center?view=builder","/resume-refinement","/interview-prep","/jobs?mode=analyze","/application-tracker","/progress","/profile","/profile/edit","/notifications","/help-feedback","/settings","/settings?section=account","/settings?section=notifications"]
  for route in routes:
   audit.current=route;page.goto(origin+route,wait_until="domcontentloaded",timeout=90000)
   try:page.locator("h1").first.wait_for(timeout=15000)
   except Exception:pass
   page.wait_for_timeout(200)
   for theme in ("light","dark"):
    page.evaluate("t=>document.documentElement.dataset.careerTheme=t",theme)
    results.append({"route":route,"theme":theme,**page.evaluate(PROBE)})
    if route in ("/","/register","/verify-email","/reset-password","/notifications","/settings?section=notifications","/resume-center?view=builder"):
     name=route.strip("/").replace("/","-").replace("?","_").replace("=","-") or "login"
     page.screenshot(path=str(audit.root/f"private-{name}-{theme}.png"))
   print("A11Y",route,flush=True)
   (audit.root/"accessibility-probe.json").write_text(json.dumps({"rows":results,"errors":audit.errors,"unexpected":audit.unexpected+base.UNEXPECTED},indent=2))
  browser.close()
if __name__=="__main__":
 origin,cleanup=base.serve()
 try:run(origin)
 finally:cleanup()
