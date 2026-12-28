"""Synthetic loopback-only browser smoke for integrated Resume Center + ATS.
Run from frontend: python tests/resumeCenterBrowserSmoke.py [--hosted | --copy-only].
All API responses are synthetic browser mocks; no backend/real PDF parsing.
"""
import json, os, re, socket, subprocess, sys, threading, time, urllib.parse, urllib.request
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

ROOT=Path(__file__).resolve().parent.parent
HOSTED="--hosted" in sys.argv
CHROMIUM=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/tmp/resume-polish-chromium/chromium")
FLAGS=["--no-sandbox","--disable-dev-shm-usage","--single-process","--no-zygote","--disable-gpu","--disable-software-rasterizer","--use-gl=disabled"]
ACCOUNT={"email":"resume-pilot@example.test","fullName":"Fictional Student","role":"STUDENT","emailVerified":True}
PROFILE={"id":"fictional","email":ACCOUNT["email"],"fullName":"Fictional Student","degree":"B.Tech","branch":"CSE","currentYear":"3rd Year","exploring":False,"dreamRole":"Backend Engineer","skills":["JavaScript","SQL","C"],"weeklyHours":4,"hasResume":True}
IDS=["usable_text","email","phone","link","education","graduation","skills","projects","experience","certifications","achievements","competitions","activities","coursework","degree","institution","education_dates","academic_results","research","lab","thesis","publications","presentations","internships","part_time_work","volunteering","leadership","languages","portfolio","references","action_wording","result_wording","repeated_lines","layout","ats"]
PDF=b"%PDF-1.4\n% Fictional mocked PDF bytes, not a parser fixture\n%%EOF\n"
STATE={"mode":"ready","year":"3rd Year","auth":True,"uploadStatus":200,"uploadReviewMode":"ready","cancelDialog":False,"account":ACCOUNT}
NETWORK=[]; UNEXPECTED=[]; ERRORS=[]; PASSES=[]
EMPTY_HEADING="Prepare your resume" if HOSTED else "Upload your resume to get personalized feedback"
JD="JavaScript and SQL required; Git helpful; LOCAL_ONLY_JD_MARKER"
COMPANY="LOCAL_ONLY_COMPANY_MARKER"
COMPANY_DESCRIPTION="A fictional early-stage product. LOCAL_ONLY_DESCRIPTION_MARKER"
ACCOUNT_B={"email":"other-resume@example.test","fullName":"Other Fictional Student","role":"STUDENT","emailVerified":True}

def check(condition, label):
    assert condition,label
    PASSES.append(label);print("PASS "+label,flush=True)

def fixture(role):
    mode=STATE["mode"]; has_pdf=mode not in ("missing","error","malformed")
    chosen="Backend Engineer" if role is None else role
    legacy=[{"title":x,"found":True,"guidance":"Inspect original fictional document."} for x in ("Contact email","Education heading","Skills heading","Project or experience heading","Evidence/action wording")]
    data={"status":"READY","message":"Synthetic document review","version":"local-resume-review-v1","targetRole":chosen,"academicStage":STATE["year"],"uploadedAt":"2026-12-23T00:00:00","reviewScore":100,"roleCoverage":25 if chosen else None,"profileCoverage":67,
          "checklist":legacy,"roleMentions":["SQL"] if chosen else [],"roleNotFound":["Git"] if chosen else [],"profileMentions":["JavaScript","SQL"],"profileNotFound":["C"],
          "strengths":["Fictional text signal"],"gaps":[],"summary":"Synthetic extracted text cues, not employer scoring.","narrative":"Review actual evidence.","nextMilestone":"Inspect a project result."}
    statuses={i:"NOT_DETECTED" for i in IDS}
    for i in ("usable_text","email","education","skills","projects","action_wording"):statuses[i]="OBSERVED"
    for i in ("layout","ats"):statuses[i]="NOT_ASSESSED"
    if mode=="scan":
        statuses={i:"NOT_ASSESSED" for i in IDS};statuses["usable_text"]="NOT_DETECTED"
    if mode=="missing":statuses={i:"NOT_ASSESSED" for i in IDS}
    if mode!="legacy":
        data["documentEvidence"]={"hasPdf":has_pdf,"pageCount":2 if has_pdf else None,"pagesWithUsableText":0 if mode=="scan" else 2 if has_pdf else None,"extractedCharacters":0 if mode=="scan" else 360 if has_pdf else None,"nonblankLines":0 if mode=="scan" else 10 if has_pdf else None,"actionLineCount":2 if mode not in ("scan","missing") else None,"possibleResultLineCount":0,"repeatedLineCount":0,
                                  "checks":[{"id":i,"label":i,"status":statuses[i],"evidence":"Synthetic pattern evidence only.","action":"Review your actual document."} for i in IDS]}
    if mode in ("scan","missing"):
        data.update(status="TEXT_UNAVAILABLE" if mode=="scan" else "RESUME_REQUIRED",message="No usable text extracted; OCR is not enabled." if mode=="scan" else "No private PDF stored.",uploadedAt=None,reviewScore=None,roleCoverage=None,profileCoverage=None,checklist=[],roleMentions=[],roleNotFound=[],profileMentions=[],profileNotFound=[],strengths=[],gaps=[])
    if mode=="malformed":return {"invalid":True}
    return data

def response(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
    if urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))!=origin:
        UNEXPECTED.append(req.url);route.abort();return
    if not path.startswith("/api/"):route.continue_();return
    raw=req.post_data or ""
    NETWORK.append((method,path,u.query,raw))
    data={};code=200
    if path=="/api/auth/me":
        if STATE["auth"]:data=STATE["account"]
        else:code=401
    elif path=="/api/auth/csrf":data={"token":"synthetic-csrf","headerName":"X-CSRF-TOKEN"}
    elif path=="/api/auth/logout":STATE["auth"]=False
    elif path.startswith("/api/student-profile/"):data=dict(PROFILE,email=STATE["account"]["email"],fullName=STATE["account"]["fullName"],currentYear=STATE["year"])
    elif path=="/api/notifications/me" and method=="GET" and not HOSTED:data={"revision":0,"observedAt":"2026-12-28T00:00:00Z","today":"2026-12-28","timeZone":"Asia/Kolkata","preferences":{"applications":True,"guidedPlans":True,"credentials":True,"interview":True,"progress":True,"leadDays":3,"timeZone":"Asia/Kolkata"},"entries":[],"unreadCount":0,"unavailableCategories":[],"truncated":False}
    elif path=="/api/portfolio/me" and method=="GET":data=[]
    elif path=="/api/copilot/plans" and method=="GET" and not HOSTED:data=[]
    elif path=="/api/resume-portfolio" and method=="GET" and not HOSTED:data=[] # current local portfolio fixture
    elif path=="/api/resume-analysis/me":
        if STATE["mode"]=="error":code=503
        else:
            q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
            assert set(q)<= {"targetRole"},q
            data=fixture(q.get("targetRole",[None])[0])
    elif path=="/api/resumes/upload" and method=="POST":
        assert "%PDF-" in raw and ACCOUNT["email"] in raw and req.headers.get("x-csrf-token")=="synthetic-csrf"
        code=STATE["uploadStatus"]
        if code==200:STATE["mode"]=STATE["uploadReviewMode"];data={"resumeFileName":"resume.pdf","resumeUrl":"/api/resumes/file"}
    elif path=="/api/resumes/file" and method=="GET":
        route.fulfill(status=200,content_type="application/pdf",headers={"Cache-Control":"no-store","Content-Disposition":"attachment; filename=resume.pdf"},body=PDF);return
    elif path=="/api/resumes/"+ACCOUNT["email"] and method=="DELETE":
        assert req.headers.get("x-csrf-token")=="synthetic-csrf";STATE["mode"]="missing"
    elif urllib.parse.unquote(path)=="/api/resumes/"+ACCOUNT["email"] and method=="DELETE":
        assert req.headers.get("x-csrf-token")=="synthetic-csrf";STATE["mode"]="missing"
    else:UNEXPECTED.append(method+" "+path);code=501
    route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data))

class SPA(SimpleHTTPRequestHandler):
    def __init__(self,*args,**kwargs):super().__init__(*args,directory=str(ROOT/"dist"),**kwargs)
    def do_GET(self):
        if not (ROOT/"dist"/self.path.split("?")[0].strip("/")).is_file():self.path="/index.html"
        super().do_GET()
    def log_message(self,*args):pass

def serve():
    if HOSTED:
        assert (ROOT/"dist/index.html").exists(),"Build frontend before hosted smoke"
        server=ThreadingHTTPServer(("127.0.0.1",0),SPA)
        threading.Thread(target=server.serve_forever,daemon=True).start()
        return f"http://127.0.0.1:{server.server_port}",lambda:server.shutdown()
    with socket.socket() as sock:
        sock.bind(("127.0.0.1",0));port=sock.getsockname()[1]
    origin=f"http://127.0.0.1:{port}"
    proc=subprocess.Popen(["node",str(ROOT/"node_modules/vite/bin/vite.js"),"--host","127.0.0.1","--port",str(port),"--strictPort"],cwd=ROOT,env=dict(os.environ,VITE_API_ORIGIN=origin),stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    for _ in range(80):
        if proc.poll() is not None:raise RuntimeError("Vite stopped")
        try:
            with urllib.request.urlopen(origin,timeout=1) as result:
                if result.status==200:break
        except Exception:time.sleep(.25)
    else:proc.terminate();raise RuntimeError("Vite did not start")
    def cleanup():
        proc.terminate()
        try:proc.wait(8)
        except subprocess.TimeoutExpired:proc.kill();proc.wait()
    return origin,cleanup

def visit(page,origin,mode=None,path="/resume-center?view=details"):
    if mode is not None:STATE["mode"]=mode
    page.goto(origin+path,wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Resume Center",exact=True)).to_be_visible(timeout=15000)
    mode=STATE["mode"]
    heading={"ready":"Your resume feedback","legacy":"Your resume feedback","scan":"We could not read the PDF text","missing":EMPTY_HEADING,"error":"Review not available","malformed":"Review not available"}[mode]
    expect(page.get_by_role("heading",name=heading,exact=True)).to_be_visible(timeout=15000)
    # Context loads independently from private PDF evidence. Let those reads settle
    # before tests measure zero requests from optional browser-only interactions.
    panel=page.get_by_role("region",name="Context used for this review",exact=True)
    expect(panel).to_be_visible(timeout=15000)
    expect(panel.get_by_text("Reading your saved profile…",exact=True)).to_have_count(0)
    expect(panel.get_by_text("Reading your project records…",exact=True)).to_have_count(0)
    reanalyze=page.get_by_role("button",name="Reanalyze Resume")
    if HOSTED or mode in ("missing","error","malformed"):expect(reanalyze).to_have_count(0)
    else:expect(reanalyze).to_be_enabled()
def no_context_leak():
    return all("LOCAL_ONLY_" not in query+body for _,_,query,body in NETWORK)

def uploads():
    return sum(m=="POST" and path=="/api/resumes/upload" for m,path,_,_ in NETWORK)
def drop_files(page,files):
    page.get_by_role("region",name="PDF upload area").evaluate("""(zone,files)=>{
      const transfer=new DataTransfer();
      for(const f of files)transfer.items.add(new File([f.oversize?'x'.repeat(2*1024*1024+1):f.content],f.name,{type:f.type}));
      zone.dispatchEvent(new DragEvent('dragover',{dataTransfer:transfer,bubbles:true,cancelable:true}));
      zone.dispatchEvent(new DragEvent('drop',{dataTransfer:transfer,bubbles:true,cancelable:true}));
    }""",files)
def affirm_own_resume(page):
    """New UI requires a separate explicit ownership assertion before saving."""
    assertion=page.get_by_label("This is my own resume",exact=False)
    expect(assertion).to_be_visible()
    assertion.check()
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=CHROMIUM,args=FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:response(route,origin))
        page=context.new_page();page.on("pageerror",lambda error:ERRORS.append(str(error)))
        page.on("dialog",lambda dialog:dialog.dismiss() if STATE["cancelDialog"] else dialog.accept())
        visit(page,origin,"ready","/ats")
        expect(page).to_have_url(origin+"/resume-center?tab=ats")
        expect(page.locator("#resume-ats")).to_have_attribute("open","")
        expect(page.get_by_label("Job description (optional)")).to_be_visible()
        check(page.get_by_role("navigation",name="CareerOS navigation").get_by_role("link",name="Resume Centre",exact=True).count()==1 and page.get_by_role("link",name="ATS Analysis",exact=True).count()==0,"legacy ATS route redirects into one Center workspace and opens ATS details")
        overview=page.get_by_role("region",name="Document evidence overview").inner_text()
        check("Not assessed" in overview and "/ 100" not in overview and "100%" not in overview  ,"evidence overview count/metrics only, no grade")
        full=page.get_by_text("Full document evidence checklist (39 checks)",exact=True)
        full.click()
        check(page.locator(".resume-review-checklist > li").count()==39,"39 evidence/manual checks")
        expect(page.get_by_role("heading",name="Academic stage guidance")).to_be_visible()
        check(page.get_by_text("Ambiguous short terms (not assessed)",exact=True).is_visible(),"one-letter skill terms explicitly unassessed")
        if not HOSTED:
            page.get_by_role("button",name="Reanalyze Resume").click()
            expect(page.get_by_role("heading",name="Your resume feedback")).to_be_visible()
            check(any(m=="POST" and path=="/api/resume-analysis/me" for m,path,_,_ in NETWORK),"Reanalyze exists only for known current PDF and explicit click posts review")
        before=len(NETWORK)
        page.get_by_role("combobox",name="Application type",exact=False).select_option("Research internship / fellowship")
        page.get_by_label("Company (optional)").fill(COMPANY)
        page.get_by_label("Company description (optional)").fill(COMPANY_DESCRIPTION)
        expect(page.get_by_text("For your own context only.",exact=False)).to_be_visible()
        expect(page.get_by_text("Show relevant coursework, a research question",exact=False)).to_be_visible()
        check(len(NETWORK)==before,"research application, unknown company label and description local only")
        page.get_by_role("combobox",name="Application type",exact=False).select_option("Campus placement / graduate job")
        expect(page.get_by_text("Prioritize role-relevant technical contribution",exact=False)).to_be_visible()
        page.get_by_role("combobox",name="Application type",exact=False).select_option("Industry internship")
        expect(page.get_by_text("Show practiced role-relevant skills",exact=False)).to_be_visible()
        check(len(NETWORK)==before,"application type guidance adapts without API call")
        page.get_by_label("Job description (optional)").fill(JD)
        page.get_by_role("button",name="Compare known terms",exact=True).click()
        result=page.get_by_role("region",name="Known term comparison")
        expect(result).to_be_visible()
        check("JavaScript" in result.inner_text() and "Git" in result.inner_text() and "SQL" in result.inner_text() and len(NETWORK)==before and no_context_leak(),"known-term JD comparison is literal and browser-only")
        page.get_by_label("Target role",exact=True).select_option("AI/ML Engineer")
        expect(page.get_by_role("button",name="Download Report")).to_be_disabled()
        expect(page.get_by_role("button",name="Compare known terms",exact=True)).to_be_disabled()
        page.get_by_role("button",name="Apply target role").click()
        expect(page.get_by_text("Reviewed role labels · AI/ML Engineer",exact=True)).to_be_visible()
        check(any(m=="GET" and path=="/api/resume-analysis/me" and urllib.parse.parse_qs(q).get("targetRole")==["AI/ML Engineer"] for m,path,q,_ in NETWORK) and no_context_leak(),"explicit role override sends only supported role query; previous result disabled until apply")
        with page.expect_download() as event:page.get_by_role("button",name="Download Report").click()
        report=event.value.path().read_text()
        check("Not assessed" in report and "AI/ML Engineer" in report and "LOCAL_ONLY" not in report and "/ 100" not in report,"download report excludes company/description/JD, no invented score")
        page.get_by_label("Target role",exact=True).select_option("")
        page.get_by_role("button",name="Apply target role").click()
        expect(page.get_by_text("Role terms not assessed.",exact=False)).to_be_visible()
        check(any(m=="GET" and path=="/api/resume-analysis/me" and q=="targetRole=" for m,path,q,_ in NETWORK),"general role override omits role rubric without mutating profile")
        page.get_by_role("button",name="Clear job description").click()
        expect(page.get_by_label("Job description (optional)")).to_have_value("")
        check(no_context_leak(),"clear JD and no sensitive context leaked")
        for year,label in (("1st Year","First year"),("2nd Year","Second year"),("3rd Year","Third year"),("4th Year","Final year"),("","Academic year not recorded")):
            STATE["year"]=year;visit(page,origin,"ready")
            expect(page.get_by_text(label,exact=True)).to_be_visible()
        check(True,"year-specific guidance covers 1st–4th and unknown")
        visit(page,origin,"legacy")
        expect(page.get_by_text("Earlier review format:",exact=False)).to_be_visible()
        check(page.get_by_text("No current PDF is stored.",exact=False).count()==0,"legacy READY shows limited evidence, no invented facts")
        visit(page,origin,"scan")
        expect(page.get_by_role("heading",name="We could not read the PDF text")).to_be_visible()
        expect(page.get_by_role("button",name="Download Report")).to_have_count(0)
        if not HOSTED:
            expect(page.get_by_role("button",name="Download PDF",exact=True)).to_be_visible()
            expect(page.get_by_role("button",name="Delete PDF",exact=True)).to_be_visible()
            with page.expect_download() as event:page.get_by_role("button",name="Download PDF",exact=True).click()
            check(event.value.path().read_bytes()==PDF,"stored scanned PDF without timestamp remains privately downloadable")
            old_uploads=uploads()
            good={"name":"fixture.pdf","type":"application/pdf","content":PDF.decode()}
            invalid={"name":"bad.pdf","type":"application/pdf","content":"not a PDF"}
            # Invalid and multiple drops must not erase existing document controls.
            drop_files(page,[good,good])
            expect(page.locator("#resume-file-feedback")).to_contain_text("one PDF")
            expect(page.get_by_role("button",name="Replace PDF",exact=True)).to_be_disabled()
            drop_files(page,[invalid])
            expect(page.locator("#resume-file-feedback")).to_have_attribute("role","alert")
            expect(page.get_by_role("button",name="Replace PDF",exact=True)).to_be_disabled()
            expect(page.get_by_role("button",name="Delete PDF",exact=True)).to_be_enabled()
            expect(page.get_by_role("button",name="Download PDF",exact=True)).to_be_enabled()
            expect(page.get_by_role("button",name="Reanalyze Resume")).to_be_enabled()
            check(uploads()==old_uploads,"multiple/invalid drop rejects selection without upload or loss of existing PDF controls")
            drop_files(page,[dict(good,oversize=True)])
            expect(page.locator("#resume-file-feedback")).to_have_attribute("role","alert")
            expect(page.get_by_role("button",name="Replace PDF",exact=True)).to_be_disabled()
            drop_files(page,[good])
            affirm_own_resume(page)
            expect(page.get_by_role("button",name="Replace PDF",exact=True)).to_be_enabled()
            expect(page.get_by_text("Selected: fixture.pdf",exact=True)).to_be_visible()
            check(uploads()==old_uploads,"valid drop selects PDF only; no automatic upload")
            STATE["cancelDialog"]=True;page.get_by_role("button",name="Replace PDF",exact=True).click();STATE["cancelDialog"]=False
            check(uploads()==old_uploads,"cancel replacement confirmation performs no upload")
            for code in (400,413):
                STATE["uploadStatus"]=code
                page.get_by_role("button",name="Replace PDF",exact=True).click()
                expect(page.get_by_role("alert")).to_contain_text("Upload rejected" if code==400 else "Upload exceeds")
                expect(page.get_by_role("button",name="Download PDF",exact=True)).to_be_enabled()
                expect(page.get_by_role("button",name="Delete PDF",exact=True)).to_be_enabled()
                expect(page.get_by_role("button",name="Reanalyze Resume")).to_be_enabled()
            check(uploads()==old_uploads+2,"mock 400/413 replacement failures preserve known existing PDF and reanalyze controls")
            STATE["uploadStatus"]=200
            page.get_by_role("button",name="Replace PDF",exact=True).click()
            expect(page.get_by_role("heading",name="Your resume feedback")).to_be_visible()
            expect(page.get_by_role("button",name="Replace PDF",exact=True)).to_be_disabled()
            check(uploads()==old_uploads+3,"valid dropped replacement requires explicit click and refresh")
            page.get_by_role("button",name="Delete PDF",exact=True).click()
            expect(page.get_by_role("heading",name=EMPTY_HEADING)).to_be_visible()
            expect(page.get_by_role("button",name="Reanalyze Resume")).to_have_count(0)
            expect(page.get_by_role("button",name="Download Report")).to_have_count(0)
            check(any(m=="DELETE" and urllib.parse.unquote(path)=="/api/resumes/"+ACCOUNT["email"] for m,path,_,_ in NETWORK),"explicit current-account delete reloads missing state and hides Reanalyze")
            inp=page.locator("input[type=file]")
            old_uploads=uploads()
            inp.set_input_files({"name":"bad.pdf","mimeType":"application/pdf","buffer":b"not a pdf"})
            expect(page.get_by_role("button",name="Upload PDF",exact=True)).to_be_disabled()
            expect(page.locator("#resume-file-feedback")).to_have_attribute("role","alert")
            with page.expect_file_chooser() as chooser:page.get_by_role("button",name="Browse PDF").click()
            chooser.value.set_files({"name":"fixture.pdf","mimeType":"application/pdf","buffer":PDF})
            affirm_own_resume(page)
            expect(page.get_by_role("button",name="Upload PDF",exact=True)).to_be_enabled()
            check(uploads()==old_uploads,"Browse and drag share validation; browsing never uploads automatically")
            page.get_by_role("button",name="Upload PDF",exact=True).click()
            expect(page.get_by_role("heading",name="Your resume feedback")).to_be_visible()
            expect(page.get_by_role("button",name="Reanalyze Resume")).to_be_enabled()
            check(uploads()==old_uploads+1,"explicit mock upload sends one private multipart + CSRF and enables Reanalyze")
            expect(page.get_by_role("button",name="Replace PDF",exact=True)).to_be_disabled()
        else:
            check(page.locator("input[type=file]").count()==0 and page.get_by_role("button",name="Download PDF",exact=True).count()==0 and page.get_by_role("button",name="Delete PDF",exact=True).count()==0 and page.get_by_role("button",name="Reanalyze Resume").count()==0 and page.get_by_text("PDF uploads are disabled in the closed synthetic pilot.",exact=False).is_visible(),"hosted synthetic mode hides private PDF controls even with mocked existing record")
        visit(page,origin,"missing")
        expect(page.get_by_role("heading",name=EMPTY_HEADING)).to_be_visible()
        expect(page.get_by_role("button",name="Create a resume draft")).to_be_visible()
        check(page.get_by_role("button",name="Download Report").count()==0 and page.get_by_role("button",name="Reanalyze Resume").count()==0 and page.locator(".resume-review-metric-grid").count()==0,"simplified no-PDF empty hero, optional draft and no analysis buttons")
        for mode in ("error","malformed"):
            visit(page,origin,mode)
            expect(page.get_by_role("alert")).to_contain_text("Review could not be loaded")
            expect(page.get_by_role("button",name="Download Report")).to_have_count(0)
            expect(page.get_by_role("button",name="Retry review")).to_be_enabled()
        STATE["mode"]="ready";page.get_by_role("button",name="Retry review").click()
        expect(page.get_by_role("heading",name="Your resume feedback")).to_be_visible()
        check(True,"outage and malformed response fail gracefully and retry loads current review")
        STATE["year"]="3rd Year";visit(page,origin,"ready")
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
        page.set_viewport_size({"width":390,"height":844})
        page.get_by_role("button",name="Compare job description").click()
        expect(page.get_by_label("Job description (optional)")).to_be_visible()
        check(page.evaluate("document.documentElement.scrollWidth<=innerWidth+2") and page.evaluate("document.documentElement.dataset.careerTheme")== "dark","mobile dark layout, ATS action focuses visible input without horizontal overflow")
        page.get_by_label("Job description (optional)").fill("SQL")
        page.get_by_role("button",name="Compare known terms",exact=True).click()
        expect(page.get_by_role("region",name="Known term comparison")).to_be_visible()
        page.get_by_label("Company (optional)").fill(COMPANY)
        page.get_by_label("Company description (optional)").fill(COMPANY_DESCRIPTION)
        page.get_by_label("Job description (optional)").fill(JD)
        check("LOCAL_ONLY_" not in page.evaluate("JSON.stringify(localStorage)+JSON.stringify(sessionStorage)"),"optional context never persisted to browser storage")
        STATE["account"]=ACCOUNT_B
        visit(page,origin,"missing","/resume-center?tab=ats")
        expect(page.get_by_label("Company (optional)")).to_have_value("")
        expect(page.get_by_label("Company description (optional)")).to_have_value("")
        expect(page.get_by_label("Job description (optional)")).to_have_value("")
        check(page.get_by_role("button",name="Download Report").count()==0,"fresh different-account session does not inherit previous PDF/context")
        check(no_context_leak() and not ERRORS and not UNEXPECTED,"all requests local and expected, no uncaught JS error")
        check(not any(m in ("PUT","POST") and path.startswith("/api/student-profile") for m,path,_,_ in NETWORK),"role/context never writes profile")
        browser.close()

def run_copy(origin):
    """Focused native confirmation and honest post-upload notice regression."""
    assert not HOSTED,"Copy confirmation smoke requires local PDF controls"
    prompts=[]
    first="Upload this resume for feedback? Your review will be refreshed."
    replace="Replace your current resume? Download a copy first if you want to keep it. Your review will be refreshed; other records and backups are unchanged."
    uncertain="Upload this resume? If you have a saved resume, it will be replaced. Download a copy first if needed."
    ready="Resume uploaded. Your review has been refreshed."
    scan="Resume uploaded, but we couldn't read its text. Upload a text-based PDF for feedback."
    retry="Resume uploaded, but the review could not be refreshed. Try Retry review."
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=CHROMIUM,args=FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900})
        context.route("**/*",lambda route:response(route,origin))
        page=context.new_page();page.on("pageerror",lambda error:ERRORS.append(str(error)))
        def dialog_handler(dialog):
            prompts.append(dialog.message)
            if STATE["cancelDialog"]:dialog.dismiss()
            else:dialog.accept()
        page.on("dialog",dialog_handler)
        notice=page.locator(".resume-review-notice")
        def choose(button):
            page.locator("input[type=file]").set_input_files({"name":"synthetic.pdf","mimeType":"application/pdf","buffer":PDF})
            affirm_own_resume(page)
            expect(page.get_by_role("button",name=button,exact=True)).to_be_enabled()
        def click(button,prompt,cancel=False):
            STATE["cancelDialog"]=cancel
            page.get_by_role("button",name=button,exact=True).click()
            STATE["cancelDialog"]=False
            assert prompts[-1]==prompt,prompts[-1]
        visit(page,origin,"missing")
        choose("Upload PDF");base=uploads()
        click("Upload PDF",first,True)
        check(uploads()==base and STATE["mode"]=="missing","first upload uses concise confirmation; cancel makes no request")
        click("Upload PDF",first)
        expect(notice).to_have_text(ready)
        expect(page.get_by_role("button",name="Reanalyze Resume")).to_be_enabled()
        check(uploads()==base+1,"confirmed first upload and readable refreshed review show accurate success")
        choose("Replace PDF");click("Replace PDF",replace,True)
        expect(page.get_by_role("button",name="Download PDF",exact=True)).to_be_enabled()
        check(uploads()==base+1 and STATE["mode"]=="ready","replacement confirmation warns about prior PDF; cancel preserves it")
        click("Replace PDF",replace)
        expect(notice).to_have_text(ready)
        check(uploads()==base+2,"confirmed replacement uses concise successful notice")
        choose("Replace PDF");STATE["uploadReviewMode"]="scan";click("Replace PDF",replace)
        expect(notice).to_have_text(scan)
        expect(page.get_by_role("heading",name="We could not read the PDF text")).to_be_visible()
        expect(page.get_by_role("heading",name="Review not available yet")).to_have_count(0)
        expect(page.get_by_role("button",name="Reanalyze Resume")).to_be_enabled()
        expect(page.get_by_role("button",name="Download Report")).to_have_count(0)
        check(uploads()==base+3,"stored scanned PDF reports unreadable text, not successful analysis")
        choose("Replace PDF");STATE["uploadReviewMode"]="error";click("Replace PDF",replace)
        expect(notice).to_have_text(retry)
        expect(page.get_by_role("button",name="Retry review")).to_be_enabled()
        check(uploads()==base+4,"saved upload plus failed refresh shows actionable retry, not false review success")
        STATE["mode"]="ready";page.get_by_role("button",name="Retry review").click()
        expect(page.get_by_role("heading",name="Your resume feedback")).to_be_visible()
        check(uploads()==base+4,"retry refreshes review without uploading again")
        choose("Replace PDF");STATE["uploadReviewMode"]="missing";click("Replace PDF",replace)
        expect(notice).to_have_text(retry)
        expect(page.get_by_role("button",name="Retry review")).to_be_enabled()
        check(uploads()==base+5,"unexpected non-ready response after accepted upload also offers retry")
        visit(page,origin,"error")
        choose("Upload PDF");click("Upload PDF",uncertain,True)
        check(uploads()==base+5,"uncertain server state warns about potential replacement before any upload")
        check(not ERRORS and not UNEXPECTED and no_context_leak(),"copy workflow has no outside requests or uncaught JS errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=serve()
    try:run_copy(origin) if "--copy-only" in sys.argv else run(origin)
    finally:cleanup()
    print(f"Resume Center {'hosted' if HOSTED else 'local Vite'} smoke: {len(PASSES)} check groups; {len(NETWORK)} mocked API requests",flush=True)
