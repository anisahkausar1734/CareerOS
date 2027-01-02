"""Production full-invite direct local PDF extraction. Real synthetic PDF, intercepted APIs.
Run after npm run build: python tests/browserOwnResumeRefinementSmoke.py --hosted
"""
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
def image_only_pdf(num_pages=1):
    # One actual RGB image XObject per page; no text layer or OCR data.
    image=b"\xff\xff\xff";payload=b"q 100 0 0 100 72 600 cm /Im1 Do Q"
    pages=[5+i for i in range(num_pages)]
    objects=[b"<< /Type /Catalog /Pages 2 0 R >>",b"<< /Type /Pages /Count "+str(num_pages).encode()+b" /Kids ["+b" ".join(str(i).encode()+b" 0 R" for i in pages)+b"] >>",b"<< /Type /XObject /Subtype /Image /Width 1 /Height 1 /ColorSpace /DeviceRGB /BitsPerComponent 8 /Length 3 >>\nstream\n"+image+b"\nendstream",b"<< /Length "+str(len(payload)).encode()+b" >>\nstream\n"+payload+b"\nendstream"]
    objects.extend([b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /XObject << /Im1 3 0 R >> >> /Contents 4 0 R >>"]*num_pages)
    body=b"%PDF-1.4\n";offsets=[0]
    for i,obj in enumerate(objects,1):offsets.append(len(body));body+=f"{i} 0 obj\n".encode()+obj+b"\nendobj\n"
    xref=len(body);body+=f"xref\n0 {len(offsets)}\n0000000000 65535 f \n".encode()
    for offset in offsets[1:]:body+=f"{offset:010d} 00000 n \n".encode()
    return body+f"trailer\n<< /Size {len(offsets)} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode()
# A fictional PDF encrypted with an empty user/viewing password; consent
# to local refinement is not permission to bypass document encryption.
ENCRYPTED_PDF=base64.b64decode("JVBERi0xLjMKJeLjz9MKMSAwIG9iago8PAovVHlwZSAvQ2F0YWxvZwovUGFnZXMgMiAwIFIKPj4KZW5kb2JqCjIgMCBvYmoKPDwKL1R5cGUgL1BhZ2VzCi9LaWRzIFsgMyAwIFIgXQovQ291bnQgMQo+PgplbmRvYmoKMyAwIG9iago8PAovVHlwZSAvUGFnZQovUGFyZW50IDIgMCBSCi9NZWRpYUJveCBbIDAgMCA2MTIgNzkyIF0KL1Jlc291cmNlcyA8PAovRm9udCA8PAovRjEgNCAwIFIKPj4KPj4KL0NvbnRlbnRzIDUgMCBSCj4+CmVuZG9iago0IDAgb2JqCjw8Ci9UeXBlIC9Gb250Ci9TdWJ0eXBlIC9UeXBlMQovQmFzZUZvbnQgL0hlbHZldGljYQo+PgplbmRvYmoKNSAwIG9iago8PAovTGVuZ3RoIDYxCj4+CnN0cmVhbQpFv/7HyuoeW//jghGRpAjgtdr0XityG6LmbB0IY1131jp56h1lLlHh1vs9yd2x2zxZ4vb/RS+5quZZgP1lCmVuZHN0cmVhbQplbmRvYmoKNiAwIG9iago8PAovViAyCi9SIDMKL0xlbmd0aCAxMjgKL1AgNDI5NDk2NzI5MgovRmlsdGVyIC9TdGFuZGFyZAovTyA8MzU2YmU1OTQ0OTgwYjZlMTUwZDk2ZGZiZWFmNjQ5ZjRiMWUyOTUyNzA0ODkxYzI4MWE1MWEwNzY3NTkxMTU4NT4KL1UgPGE3NGE1NWEyNjBmMWM3NGE0ZjhlNDM0MTE0Mjc3OTlhMjhiZjRlNWU0ZTc1OGE0MTY0MDA0ZTU2ZmZmYTAxMDg+Cj4+CmVuZG9iagp4cmVmCjAgNwowMDAwMDAwMDAwIDY1NTM1IGYgCjAwMDAwMDAwMTUgMDAwMDAgbiAKMDAwMDAwMDA2NCAwMDAwMCBuIAowMDAwMDAwMTIzIDAwMDAwIG4gCjAwMDAwMDAyNTEgMDAwMDAgbiAKMDAwMDAwMDMyMSAwMDAwMCBuIAowMDAwMDAwNDMyIDAwMDAwIG4gCnRyYWlsZXIKPDwKL1NpemUgNwovUm9vdCAxIDAgUgovSUQgWyA8MzQ2NTYyMzM2NDMxMzg2NDM0NjEzMjY2Mzc2NjM4Mzk2NDMxNjEzNjYxMzY2MTMyMzAzMjM4NjYzNzY0MzgzMT4gPDM0NjU2MjMzNjQzMTM4NjQzNDYxMzI2NjM3NjYzODM5NjQzMTYxMzY2MTM2NjEzMjMwMzIzODY2Mzc2NDM4MzE+IF0KL0VuY3J5cHQgNiAwIFIKPj4Kc3RhcnR4cmVmCjY0NwolJUVPRgo=")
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
try:
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),headless=True,args=base.FLAGS)
        ctx=browser.new_context(viewport={"width":390,"height":844});ctx.route("**/*",respond);page=ctx.new_page();page.on("pageerror",lambda e:errors.append(str(e)));page.on("dialog",lambda d:d.accept())
        page.goto(origin+"/resume-refinement",wait_until="domcontentloaded");expect(page.get_by_role("heading",name="Resume Refinement",exact=True)).to_be_visible(timeout=30000)
        expect(page.get_by_role("button",name="Someone else's Resume",exact=True)).to_have_count(0)
        expect(page.get_by_role("button",name="Choose saved Resume",exact=True)).to_be_visible()
        expect(page.get_by_role("button",name="Choose created Resume",exact=True)).to_be_visible()
        expect(page.get_by_text("Drag and drop your resume here",exact=True)).to_be_visible()
        upload=page.get_by_label("Choose Resume PDF")
        upload.set_input_files({"name":"invalid.pdf","mimeType":"application/pdf","buffer":b"Not a PDF"})
        expect(page.get_by_text("The file does not have a PDF header.",exact=True)).to_be_visible()
        upload.set_input_files({"name":"synthetic.pdf","mimeType":"application/pdf","buffer":valid_pdf()})
        expect(page.locator(".refinement-file-box")).to_contain_text("synthetic.pdf")
        assert not any("pdf.worker" in a for a in assets),assets
        page.get_by_role("button",name="Start Resume Refinement",exact=True).click()
        expect(page.locator("#refinement-source-editor textarea")).to_have_value("Fictional student practice PDF",timeout=30000)
        expect(page.get_by_text("Text available on 1 of 1 pages.",exact=False)).to_be_visible()
        expect(page.get_by_role("button",name="Start Resume Refinement",exact=True)).to_be_disabled()
        page.get_by_label(re.compile("I reviewed the extracted text")).check()
        page.get_by_role("button",name="Continue refinement",exact=True).click()
        expect(page.get_by_role("heading",name="Your tailoring workspace",exact=True)).to_be_visible()
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        page.get_by_role("button",name="Edit inputs",exact=True).click()
        page.get_by_role("alertdialog",name="Return to setup?").get_by_role("button",name="Continue",exact=True).click()
        page.locator(".refinement-upload").evaluate("(el,bytes)=>{const dt=new DataTransfer();dt.items.add(new File([new Uint8Array(bytes)],'dropped.pdf',{type:'application/pdf'}));el.dispatchEvent(new DragEvent('drop',{bubbles:true,cancelable:true,dataTransfer:dt}));}",list(valid_pdf()))
        page.get_by_role("alertdialog",name="Replace the current editable source?").get_by_role("button",name="Replace",exact=True).click()
        expect(page.locator(".refinement-file-box")).to_contain_text("dropped.pdf")
        page.get_by_role("button",name="Edit extracted text",exact=True).click()
        expect(page.locator("#refinement-source-editor textarea")).to_have_value("Fictional student practice PDF",timeout=30000)
        upload.set_input_files({"name":"encrypted-empty-user-password.pdf","mimeType":"application/pdf","buffer":ENCRYPTED_PDF})
        page.get_by_role("alertdialog",name="Replace the current editable source?").get_by_role("button",name="Replace",exact=True).click()
        expect(page.locator(".refinement-file-box")).to_contain_text("encrypted-empty-user-password.pdf")
        page.get_by_role("button",name="Edit extracted text",exact=True).click()
        expect(page.get_by_text("This PDF is encrypted or password-protected. Choose an unencrypted copy or paste your Resume text.",exact=True)).to_be_visible(timeout=30000)
        upload.set_input_files({"name":"eleven-pages.pdf","mimeType":"application/pdf","buffer":image_only_pdf(11)})
        expect(page.locator(".refinement-file-box")).to_contain_text("eleven-pages.pdf")
        page.get_by_role("button",name="Edit extracted text",exact=True).click()
        expect(page.get_by_text("Choose a PDF with 1–10 pages, or paste your Resume text.",exact=True)).to_be_visible(timeout=30000)
        upload.set_input_files({"name":"scan-no-text.pdf","mimeType":"application/pdf","buffer":image_only_pdf()})
        expect(page.locator(".refinement-file-box")).to_contain_text("scan-no-text.pdf")
        page.get_by_role("button",name="Edit extracted text",exact=True).click()
        expect(page.get_by_text(re.compile("No readable text was found.*OCR is unavailable"))).to_be_visible(timeout=30000)
        expect(page.locator("#refinement-source-editor textarea")).to_have_value("")
        expect(page.get_by_role("button",name="Start Resume Refinement",exact=True)).to_be_disabled()
        page.get_by_role("button",name="Use pasted text",exact=True).click()
        expect(page.locator("#refinement-source-editor textarea")).to_have_value("")
        page.locator("#refinement-source-editor textarea").fill("Fictional Candidate\nEducation\nExample course")
        expect(page.get_by_role("button",name="Start Resume Refinement",exact=True)).to_be_enabled()
        assert not unexpected and not errors and all(m=="GET" and raw is None for m,_,raw in calls),(unexpected,errors,calls)
        assert any("pdf.worker" in a for a in assets),assets
        print("PASS production full-invite: real PDF selection and drop, local bundled worker under production CSP, editable text review, direct refinement, pasted fallback, mobile and zero data POST/outbound calls",flush=True)
        ctx.close();browser.close()
finally:
    server.shutdown()
