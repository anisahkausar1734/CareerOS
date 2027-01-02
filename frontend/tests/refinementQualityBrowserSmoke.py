"""Production full-invite private Resume quality and template interactions; fictional PDFs only."""
from datetime import datetime,timedelta,timezone
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.parse import urlsplit
import base64, json, os, re
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
from resumeReviewIntelligenceBrowserSmoke import valid_pdf

FEATURES=["profile","skill-gap","roadmap","learning","explorer","explorer-saved","copilot","copilot-plans","projects","resume-private","resume-builder","resume-refinement","opportunity-manual","applications","application-resume-association","interview-sessions","professional-records","progress-snapshots","notifications","help-feedback","export","withdraw"]
ACCOUNT={**base.ACCOUNT,"success":True,"emailVerified":True}
base.STATE.update(account=ACCOUNT,auth=True,mode="missing")
class SPA(base.SPA):
    def end_headers(self):
        self.send_header("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'")
        super().end_headers()
server=ThreadingHTTPServer(("127.0.0.1",0),SPA);origin=f"http://127.0.0.1:{server.server_port}";Thread(target=server.serve_forever,daemon=True).start()
calls=[];unexpected=[];errors=[];assets=[];state={"full":True}
def respond(route):
    req=route.request;u=urlsplit(req.url);path=u.path
    if f"{u.scheme}://{u.netloc}"!=origin:unexpected.append("outside");return route.abort()
    if not path.startswith("/api/"):
        assets.append(path);return route.continue_()
    calls.append((req.method,path,req.post_data))
    def reply(value,status=200):route.fulfill(status=status,content_type="application/json",body=json.dumps(value))
    if path=="/api/beta/status":
        return reply({"enabled":True,"release":"full-invite","expiresAt":(datetime.now(timezone.utc)+timedelta(minutes=15)).isoformat(),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES}) if state["full"] else reply({"enabled":False})
    if path=="/api/auth/me":return reply(ACCOUNT)
    if req.method!="GET" or path.startswith(("/api/ai/","/api/jobs/search","/api/internships/search","/api/project-evidence","/api/resume-analysis/preview","/api/resumes/upload")):unexpected.append(path);return reply({},403)
    if path=="/api/notifications/me":return reply({"revision":0,"observedAt":"2027-01-02T00:00:00Z","today":"2027-01-02","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False})
    return base.response(route,origin)
def styled_pdf(text,font,size):
    content=f"BT /F1 {size} Tf 72 720 Td ({text}) Tj ET".encode()
    items=[b"<< /Type /Catalog /Pages 2 0 R >>",b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",f"<< /Type /Font /Subtype /Type1 /BaseFont /{font} >>".encode(),b"<< /Length "+str(len(content)).encode()+b" >>\nstream\n"+content+b"\nendstream"]
    body=b"%PDF-1.4\n";offsets=[]
    for index,item in enumerate(items,1):offsets.append(len(body));body+=f"{index} 0 obj\n".encode()+item+b"\nendobj\n"
    xref=len(body);body+=b"xref\n0 6\n0000000000 65535 f \n"
    for value in offsets:body+=f"{value:010d} 00000 n \n".encode()
    return body+f"trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode()

try:
 with sync_playwright() as p:
    browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=base.FLAGS)
    width=int(os.environ.get("QUALITY_WIDTH","390"));ctx=browser.new_context(viewport={"width":width,"height":844 if width<1000 else 900},has_touch=True,is_mobile=width<1000)
    ctx.route("**/*",respond);page=ctx.new_page();page.on("pageerror",lambda e:errors.append(str(e)));page.on("dialog",lambda d:d.accept())
    page.goto(origin+"/resume-refinement",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible(timeout=30000)
    template=page.get_by_label("Document template",exact=True)
    expect(template.locator('option[value="REFERENCE"]')).to_have_count(1)
    page.get_by_label("Choose Resume PDF").set_input_files({"name":"own.pdf","mimeType":"application/pdf","buffer":styled_pdf("Own fictional Resume text","Helvetica",12)})
    expect(template).to_have_value("ORIGINAL")
    page.get_by_role("button",name="Edit extracted text",exact=True).click()
    source=page.locator("#refinement-source-editor textarea")
    expect(source).to_have_value("Own fictional Resume text",timeout=30000)
    expect(page.get_by_label("Original body size")).to_have_value("12")
    expect(page.get_by_label("Original font family")).to_have_value("SANS")
    page.get_by_label(re.compile("I reviewed the extracted text")).check()
    role=page.get_by_role("combobox",name="Target role / specialization (optional)")
    company=page.get_by_role("combobox",name="Company/Organization (optional)")
    requirements=page.get_by_label("Opportunity requirements (optional)")
    candidate=page.get_by_label("Candidate Information (optional)")
    start=page.get_by_role("button",name="Continue refinement",exact=True)
    role.fill("dsds");company.fill("sdasd");requirements.fill("scscszc");candidate.fill("sdasd")
    expect(start).to_be_disabled()
    expect(page.get_by_text("Some notes have no recognized Resume section.",exact=False)).to_be_visible()
    # Legitimate custom role and company can be confirmed; any changed text
    # invalidates the prior confirmation.
    role.fill("RTL verification intern");company.fill("Fictional Mu Lab")
    role_check=page.get_by_label("This is the actual custom role or specialization.")
    comp_check=page.get_by_label("This is the actual organization name (not independently verified).")
    role_check.check();comp_check.check();expect(start).to_be_disabled()
    role.fill("RTL design intern");expect(role_check).not_to_be_checked();role_check.check()
    ignore=page.get_by_label("Continue without using these unclassified lines")
    ignore.check();expect(start).to_be_enabled()
    requirements.fill("scscszc changed");expect(ignore).not_to_be_checked();expect(start).to_be_disabled()
    requirements.fill("Required qualifications:\nPython\nscscszc")
    # A recognized explicitly categorized requirement can be processed; use
    # pure unclassified text to verify explicit skip and zero matching rows.
    requirements.fill("scscszc");expect(ignore).not_to_be_checked();ignore.check()
    page.get_by_label("Original font family").select_option("MONO")
    page.get_by_label("Original body size").select_option("13")
    page.get_by_label("Original heading style").select_option("PLAIN")
    start.click();expect(page.get_by_role("heading",name="Your tailoring workspace")).to_be_visible()
    page.get_by_role("button",name="Requirement match",exact=True).click()
    expect(page.get_by_text("scscszc",exact=True)).to_have_count(0)
    page.get_by_role("button",name="Preview Resume",exact=True).click()
    paper=page.locator("dialog .refinement-paper-original");expect(paper).to_be_visible()
    assert "Courier" in paper.evaluate("(e)=>getComputedStyle(e).fontFamily")
    assert abs(float(paper.evaluate("(e)=>parseFloat(getComputedStyle(e).fontSize)"))-17.3333)<0.1
    expect(paper).not_to_contain_text("sdasd")
    page.get_by_role("button",name="Close preview").click()
    page.get_by_role("button",name="Edit inputs",exact=True).click()
    page.get_by_role("alertdialog",name="Return to setup?").get_by_role("button",name="Continue",exact=True).click()
    template.select_option("REFERENCE")
    ref=page.get_by_label("Reference Resume format")
    expect(ref).to_be_disabled()
    page.get_by_label("I have permission to use this redacted reference for style only.").check()
    ref.set_input_files({"name":"reference.pdf","mimeType":"application/pdf","buffer":styled_pdf("REFERENCE_SECRET_MARKER redacted format","Times-Roman",10)})
    expect(page.get_by_label("Reference body size")).to_have_value("10",timeout=30000)
    expect(page.get_by_label("Reference font family")).to_have_value("SERIF")
    expect(source).to_have_value("Own fictional Resume text")
    page.get_by_label("Reference heading style").select_option("ACCENT")
    page.get_by_role("button",name="Continue refinement",exact=True).click()
    page.get_by_role("button",name="Preview Resume",exact=True).click()
    paper=page.locator("dialog .refinement-paper-reference");expect(paper).to_be_visible()
    assert "Georgia" in paper.evaluate("(e)=>getComputedStyle(e).fontFamily")
    assert abs(float(paper.evaluate("(e)=>parseFloat(getComputedStyle(e).fontSize)"))-13.3333)<0.1
    expect(paper).to_contain_text("Own fictional Resume text")
    expect(paper).not_to_contain_text("REFERENCE_SECRET_MARKER")
    printed=page.locator(".resume-builder-print .refinement-paper-reference")
    page.emulate_media(media="print");assert "Georgia" in printed.evaluate("(e)=>getComputedStyle(e).fontFamily");assert abs(float(printed.evaluate("(e)=>parseFloat(getComputedStyle(e).fontSize)"))-13.3333)<0.1;page.emulate_media(media="screen")
    page.get_by_role("button",name="Close preview").click()
    page.get_by_role("button",name="Edit inputs",exact=True).click()
    page.get_by_role("alertdialog",name="Return to setup?").get_by_role("button",name="Continue",exact=True).click()
    pixels=base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGNoKEgAAALEAVECMwqQAAAAAElFTkSuQmCC")
    ref.set_input_files({"name":"corrupt.png","mimeType":"image/png","buffer":pixels[:24]})
    expect(page.get_by_text("Choose a readable redacted image.",exact=True)).to_be_visible()
    expect(page.get_by_role("button",name="Continue refinement",exact=True)).to_be_disabled()
    ref.set_input_files({"name":"redacted.png","mimeType":"image/png","buffer":pixels})
    expect(page.get_by_alt_text("Local reference layout")).to_be_visible()
    assert page.get_by_alt_text("Local reference layout").evaluate("async (e)=>{await e.decode();return e.naturalWidth===1&&e.src.startsWith('data:image/png;base64,')}")
    assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
    assert not unexpected and not errors and all(method=="GET" and raw is None for method,_,raw in calls),(unexpected,errors,calls)
    assert any("pdf.worker" in a for a in assets)
    print("PASS hosted custom label confirmation/reset, unclassified skip, candidate noise ignored, real Original/Reference style in preview, local PDF/image, strict CSP, no data POST or external request",flush=True)
    browser.close()
finally:server.shutdown()
