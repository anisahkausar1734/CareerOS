"""Synthetic acceptance for the local/private structured Create Resume builder.
Run from frontend: python tests/createResumeBrowserSmoke.py [--hosted].
All APIs and student/project content are fictional loopback fixtures. No data leaves browser.
"""
import base64, copy, json, os, re, sys, tempfile, subprocess, urllib.parse, uuid
from pathlib import Path
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumeOverviewBrowserSmoke as overview
import resumePortfolioFlowBrowserSmoke as portfolio
import resumeReviewFlowBrowserSmoke as flow

BUILDER="/resume-center?view=builder"
DRAFT="/api/resume-builder/draft"
OWNER_ID="a2345678-1234-4234-9234-123456789abc"
OTHER_ID="b2345678-1234-4234-9234-123456789abc"
NAME="Fictional Student"
EMAIL="builder-student@example.test"
SUMMARY="Fictional engineering student learning to build reliable web tools."
ED_TITLE="Fictional University"
PROJECT_TITLE="Fictional Campus Tracker"
BULLET="Implemented a fictional campus tracker using Java and SQL; tested the listed sample cases."
BULLET2="Documented a fictional API workflow and its manual test limitations."
COURSE_TITLE="Fictional database coursework"
REFERENCE_MARKER="LOCAL_ONLY_REFERENCE_BUILDER"
STORE={}
EVENTS=[]
CONFLICT={"next":False}
MISSING={"draftId":None,"revision":0,"draft":None,"updatedAt":None}

def owner():return base.STATE["account"]["email"]
def envelope():return STORE.get(owner(),copy.deepcopy(MISSING))
def validate_draft(body):
    assert set(body)=={"title","template","purpose","targetRole","contact","summary","sections"},set(body)
    assert body["template"] in ("CLASSIC_ACADEMIC","MODERN","MINIMAL")
    assert set(body["contact"])=={"name","email","phone","location","headline","links"}
    assert len(body["sections"])<=12
    ids=[]
    for section in body["sections"]:
        assert set(section)=={"id","kind","title","hidden","entries"}
        ids.append(section["id"]);assert len(section["entries"])<=12
        for entry in section["entries"]:
            assert set(entry)=={"id","title","subtitle","dates","location","bullets"}
            ids.append(entry["id"]);assert len(entry["bullets"])<=8
    assert len(ids)==len(set(ids))
    serial=json.dumps(body)
    assert REFERENCE_MARKER not in serial and "%PDF-" not in serial and "LOCAL_ONLY_" not in serial

def reply(route,code,data=None):
    route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data or {}))

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path,method=u.path,req.method
    if path==DRAFT:
        assert req.url.startswith(origin) and not base.HOSTED,"Private draft endpoint forbidden in hosted mode"
        q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        base.NETWORK.append((method,path,u.query,req.post_data or ""))
        if method=="GET":
            assert not q
            EVENTS.append((owner(),"GET",None));reply(route,200,envelope());return
        assert req.headers.get("x-csrf-token")=="synthetic-csrf"
        current=envelope()
        if method=="PUT":
            assert not q
            data=json.loads(req.post_data or "{}")
            assert set(data)=={"draftId","revision","draft"}
            validate_draft(data["draft"])
            EVENTS.append((owner(),"PUT",copy.deepcopy(data)))
            if CONFLICT["next"]:
                CONFLICT["next"]=False
                if current["draftId"]:
                    concurrent=copy.deepcopy(current);concurrent["revision"]+=1
                    STORE[owner()]=concurrent
                reply(route,409,{"message":"Draft revision conflict"});return
            if data["draftId"]!=current["draftId"] or data["revision"]!=current["revision"]:
                reply(route,409,{"message":"Draft revision conflict"});return
            result={"draftId":current["draftId"] or (OWNER_ID if base.STATE["account"]==base.ACCOUNT else OTHER_ID),"revision":current["revision"]+1,"draft":copy.deepcopy(data["draft"]),"updatedAt":"2026-12-26T14:00:00Z"}
            STORE[owner()]=result;reply(route,200,result);return
        if method=="DELETE":
            EVENTS.append((owner(),"DELETE",q))
            if q!={"draftId":[current["draftId"]],"revision":[str(current["revision"])]} or not current["draftId"]:
                reply(route,409,{"message":"Draft revision conflict"});return
            STORE.pop(owner(),None);reply(route,204);return
        raise AssertionError((method,path))
    if path.startswith("/api/student-profile/") and method=="GET":
        base.NETWORK.append((method,path,u.query,req.post_data or ""))
        data=dict(base.PROFILE,email=owner(),fullName=base.STATE["account"]["fullName"],currentYear="1st Year",skills=["Java","SQL"],hasResume=False)
        # Only fictional account fields; do not assume optional phone or student ID.
        reply(route,200,data);return
    if path=="/api/portfolio/me" and method=="GET":
        return overview.respond(route,origin)
    return portfolio.respond(route,origin)

def private(page,origin):
    flow.private_state(page,origin)
    storage=page.evaluate("()=>JSON.stringify({local:Object.entries(localStorage),session:Object.entries(sessionStorage),history:history.state})")
    for token in (EMAIL,SUMMARY,BULLET,BULLET2,REFERENCE_MARKER,OWNER_ID,OTHER_ID):
        assert token not in storage,token
    assert not base.UNEXPECTED and not base.ERRORS

def count(method):return sum(m==method for _,m,_ in EVENTS)
def no_pdf_upload():return not base.uploads() and not portfolio.STATE["primary_writes"] and not portfolio.STATE["archive_writes"] and not portfolio.STATE["archive_reviews"]

def print_text(page):
    # Chromium generates the exact print media from the actual app view; verify
    # selectable text using pdftotext, not screenshot-based inference.
    with tempfile.TemporaryDirectory(prefix="careeros-builder-fictional-") as tmp:
        path=Path(tmp)/"resume.pdf"
        page.pdf(path=str(path),format="A4",print_background=True,prefer_css_page_size=True)
        assert path.read_bytes().startswith(b"%PDF-")
        if os.environ.get("CAREEROS_BUILDER_PDF_PREVIEW"):
            Path(os.environ["CAREEROS_BUILDER_PDF_PREVIEW"]).write_bytes(path.read_bytes())
        result=subprocess.run(["pdftotext",str(path),"-"],check=True,capture_output=True,text=True,timeout=15)
        return result.stdout

def field(root,label):
    return root.get_by_label(label,exact=True)

def button(root,name):
    return root.get_by_role("button",name=name,exact=True)

def preview_area(page):
    area=page.locator("aside[aria-label=\"Live preview\"]")
    expect(area).to_be_visible(timeout=45000)
    return area

def builder(page,origin):
    flow.visit(page,origin,BUILDER)
    expect(page.get_by_role("heading",name="Create Resume",exact=True)).to_be_visible(timeout=45000)

def section(page,title):
    # Bind actual section toggle, editor cards are numbered and may be reordered.
    section=page.locator("section.resume-builder-section").filter(has=page.locator(".resume-builder-section-toggle").filter(has_text=re.compile("^"+re.escape(title)+r"(?: \(hidden\))?$")))
    expect(section).to_have_count(1)
    toggle=section.locator(".resume-builder-section-toggle")
    if toggle.get_attribute("aria-expanded")=="false":toggle.click()
    return section

def ensure_entry(area,label):
    if not field(area,label).count():
        button(area,"Add entry").click()
    expect(field(area,label).first).to_be_visible(timeout=30000)
    return field(area,label).first

def choose_template(page,name):
    direct=button(page,name)
    if direct.count():direct.click()
    else:
        field(page,"Template").select_option(label=name)

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=45000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.set_default_navigation_timeout(120000);page.set_default_timeout(60000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        dialogs=[]
        page.on("dialog",lambda d:(dialogs.append(d.message),d.dismiss() if base.STATE.get("cancelDialog") else d.accept()))
        expect.set_options(timeout=30000)
        base.STATE["mode"]="missing";base.STATE["year"]="1st Year"
        flow.visit(page,origin,"/resume-center")
        expect(page.get_by_role("heading",name=overview.HERO,exact=True)).to_be_visible(timeout=45000)
        page.locator(".resume-overview-hero").get_by_role("button",name="Create Resume",exact=True).click()
        expect(page).to_have_url(origin+BUILDER)
        expect(page.get_by_role("heading",name="Create Resume",exact=True)).to_be_visible(timeout=45000)
        scratch=button(page,"Start from scratch")
        expect(scratch).to_be_visible()
        scratch.click()
        expect(field(page,"Name")).to_have_value("")
        assert no_pdf_upload() and count("PUT")==0
        base.check(True,"Create Resume opens actual builder (not refinement), beginner can start blank without auto-saving or uploading")
        if not base.HOSTED:
            fields=page.get_by_role("group",name="Choose profile fields to import",exact=True)
            expect(fields.get_by_label("Name and email",exact=True)).to_be_checked()
            expect(fields.get_by_label("Phone (optional)",exact=True)).not_to_be_checked()
            use_profile=button(page,"Use my CareerOS profile")
            expect(use_profile).to_be_visible();use_profile.click()
            expect(field(page,"Name")).to_have_value(NAME)
            expect(page.get_by_text(re.compile("experience is optional",re.I)).first).to_be_visible()
            assert count("PUT")==0
            base.check(True,"explicit profile prefill imports only chosen existing fictional facts, no automatic draft write")
        else:
            # Closed hosted UI may hide profile prefill and additional saved project imports.
            assert not EVENTS
        field(page,"Name").fill(NAME)
        field(page,"Email").fill(EMAIL)
        field(page,"Professional headline (optional)").fill("Fictional Engineering Student")
        summary=field(page,"Summary (optional)")
        if not summary.count():summary=page.get_by_role("textbox",name=re.compile("Summary",re.I)).first
        summary.fill(SUMMARY)
        preview=preview_area(page)
        expect(preview).to_contain_text(NAME)
        expect(preview).to_contain_text(SUMMARY)
        for name,cls in (("Modern","template-modern"),("Minimal","template-minimal"),("Classic Academic","template-classic-academic")):
            choose_template(page,name)
            expect(preview.locator(".resume-builder-document")).to_have_class(re.compile(cls))
        page.get_by_role("combobox",name=re.compile("^Purpose",re.I)).select_option("INDUSTRY_INTERNSHIP")
        field(page,"Target role (optional)").fill("Backend Engineer")
        page.get_by_text("Additional context (optional, browser only)",exact=True).click()
        field(page,"Target company (optional)").fill("LOCAL_ONLY_BUILDER_COMPANY")
        field(page,"Job requirements (optional)").fill("LOCAL_ONLY_BUILDER_LISTING")
        button(page,"Add contact link").click()
        field(page,"Link 1 label").fill("Fictional portfolio")
        field(page,"Link 1 HTTPS URL").fill("https://example.test/fictional")
        expect(preview).to_contain_text("https://example.test/fictional")
        base.check(True,"live preview follows factual contact/summary edits and all three templates are selectable")

        education=section(page,"Education")
        ensure_entry(education,"Degree / qualification").fill("B.Tech")
        field(education,"Institution").first.fill(ED_TITLE)
        field(education,"Dates / graduation").first.fill("2024–2028")
        button(education,"Add entry").click()
        field(education,"Degree / qualification").last.fill("Fictional foundation course")
        field(education,"Institution").last.fill("Fictional Learning Center")
        field(education,"Dates / graduation").last.fill("2023")
        expect(preview).to_contain_text(ED_TITLE)
        expect(preview).to_contain_text("Fictional Learning Center")
        skills=section(page,"Skills")
        field(skills,"Add practiced skill").first.fill("Py")
        assert skills.locator("datalist option[value='Python']").count()>=1
        field(skills,"Add practiced skill").first.fill("Python")
        button(skills,"Add skill").first.click()
        expect(preview).to_contain_text("Python")
        # Optional selected-project import only after explicit selection.
        if not base.HOSTED:
            expect(preview.get_by_text("Fictional Study Tracker",exact=True)).to_have_count(0)
            choose=button(page,"Choose saved projects")
            expect(choose).to_be_visible();choose.click()
            choice=page.get_by_label(re.compile("Fictional Study Tracker"))
            expect(choice).not_to_be_checked();choice.check()
            button(page,"Add selected projects").click()
            expect(preview).to_contain_text("Fictional Study Tracker")
            expect(preview).to_contain_text("Fixture work")
            expect(preview).to_contain_text("Fixture result")
            assert count("PUT")==0
            base.check(True,"selected own project import adds factual saved entry only on explicit action")
        projects=section(page,"Projects")
        button(projects,"Add entry").click()
        # Field labels are specific to the section; last row is newly added.
        title=field(projects,"Project title")
        if not title.count():title=field(projects,"Project name")
        title.last.fill(PROJECT_TITLE)
        add_bullet=button(projects,"Add bullet")
        if add_bullet.count():add_bullet.last.click()
        bullet=projects.get_by_role("textbox",name=re.compile("Bullet",re.I)).last
        bullet.fill(BULLET)
        if add_bullet.count():
            add_bullet.last.click()
            projects.get_by_role("textbox",name=re.compile("Bullet",re.I)).last.fill(BULLET2)
        expect(preview).to_contain_text(PROJECT_TITLE)
        expect(preview).to_contain_text(BULLET)
        base.check(no_pdf_upload(),"structured multiple education/project entries and truthful bullet text appear live, no review/upload")

        # Section visibility/reorder must affect actual output, not delete editor data.
        field(projects,"Hide section from preview and PDF").check()
        expect(preview.get_by_text(PROJECT_TITLE,exact=True)).to_have_count(0)
        field(projects,"Hide section from preview and PDF").uncheck()
        expect(preview).to_contain_text(PROJECT_TITLE)
        before=preview.inner_text()
        move=projects.get_by_role("button",name=re.compile(r"^Move section [0-9]+ up$"))
        if move.is_enabled():move.click()
        expect(preview).to_contain_text(PROJECT_TITLE)
        after=preview.inner_text()
        if after==before and move.is_enabled():
            move.click();after=preview.inner_text()
        assert after!=before,"Reorder must change preview order"
        base.check(True,"hide/show preserves editor text and section reorder changes preview")

        if not base.HOSTED:
            # Local style reference is optional and never sent to any API.
            ref=page.get_by_label(re.compile("Reference",re.I)).filter(has=page.locator("input[type=file]"))
            inputs=page.locator("input[type=file]")
            if inputs.count():
                page.get_by_text("Use a reference for style (optional)",exact=True).click()
                page.wait_for_load_state("networkidle")
                before_network=len(base.NETWORK)
                png=base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=")
                inputs.first.set_input_files({"name":REFERENCE_MARKER+".png","mimeType":"image/png","buffer":png})
                clear=button(page,"Clear reference")
                expect(clear).to_be_visible();clear.click()
                assert len(base.NETWORK)==before_network
                base.check(True,"optional local reference selection and clear do not create network or draft data")
        else:
            assert page.locator("input[type=file]").count()==0 and not EVENTS
            base.check(True,"hosted synthetic builder has no local private reference/upload or draft API")
        private(page,origin)

        # Trigger actual print action with native dialog suppressed; then use
        # Chromium print-media PDF output and pdftotext to verify searchable text.
        confirm=page.get_by_label("I reviewed the visible Resume and confirm the details are accurate.",exact=True)
        print_button=button(page,"Print / Save as PDF")
        expect(print_button).to_be_disabled()
        confirm.check();expect(print_button).to_be_enabled()
        field(page,"Professional headline (optional)").fill("Fictional Engineering Student revised")
        expect(print_button).to_be_disabled();expect(confirm).not_to_be_checked()
        field(page,"Professional headline (optional)").fill("Fictional Engineering Student")
        confirm.check();expect(print_button).to_be_enabled()
        if os.environ.get("CAREEROS_BUILDER_LIGHT_PREVIEW"):
            page.evaluate("window.scrollTo(0,0)")
            page.screenshot(path=os.environ["CAREEROS_BUILDER_LIGHT_PREVIEW"],full_page=False)
        page.evaluate("window.print=()=>{window.__fictionalPrintCalled=true}")
        print_button.click()
        page.wait_for_function("window.__fictionalPrintCalled===true")
        printed=print_text(page)
        normalized=" ".join(printed.split())
        for text in (NAME,EMAIL,SUMMARY,ED_TITLE,PROJECT_TITLE):
            assert text in normalized,("Missing printed selectable text",text,printed[:800])
        assert "Implemented a fictional campus tracker" in normalized
        assert printed.index("B.Tech")<printed.index("2024–2028")<printed.index("Fictional foundation course")<printed.index("2023")<printed.index("Projects"),"Education dates must remain near their own entries in default text extraction"
        for chrome in ("CareerOS navigation","Live preview","Account Security","Save draft","Print / Save as PDF","Choose saved projects","LOCAL_ONLY_BUILDER_COMPANY","LOCAL_ONLY_BUILDER_LISTING"):
            assert chrome not in printed,("Builder chrome in PDF",chrome)
        base.check(True,"actual Chromium PDF has selectable fictional resume content only; sidebar/editor omitted by print CSS")

        if not base.HOSTED:
            save=button(page,"Save draft")
            expect(save).to_be_enabled();save.click()
            expect(page.get_by_text(re.compile("saved",re.I)).first).to_be_visible()
            for _ in range(20):
                if count("PUT")>=1 and owner() in STORE:break
                page.wait_for_timeout(100)
            assert count("PUT")==1 and envelope()["revision"]==1
            data=envelope()["draft"];assert data["contact"]["email"]==EMAIL and data["summary"]==SUMMARY
            private(page,origin)
            page.reload(wait_until="domcontentloaded")
            expect(field(page,"Name")).to_have_value(NAME)
            expect(field(page,"Email")).to_have_value(EMAIL)
            expect(preview_area(page)).to_contain_text(PROJECT_TITLE)
            field(page,"Professional headline (optional)").fill("Fictional Backend Student")
            button(page,"Save draft").click()
            for _ in range(20):
                if envelope()["revision"]==2:break
                page.wait_for_timeout(100)
            assert envelope()["revision"]==2 and EVENTS[-1][2]["revision"]==1
            base.check(True,"explicit save/reload/edit uses exact owner draft ID and incrementing revision")
            # Conflict must not overwrite current server draft.
            before=copy.deepcopy(envelope()["draft"])
            field(page,"Professional headline (optional)").fill("Unsaved fictional conflict")
            CONFLICT["next"]=True;button(page,"Save draft").click()
            expect(page.get_by_role("alert")).to_contain_text(re.compile("changed|conflict|reload|revision",re.I))
            assert envelope()["draft"]==before and envelope()["revision"]==3
            base.check(True,"stale revision conflict does not overwrite stored resume draft")
            # Explicit review handoff does not upload or create a PDF automatically.
            page.reload(wait_until="domcontentloaded")
            button(page,"Review downloaded PDF").click()
            expect(page).to_have_url(origin+"/resume-center?view=details&focus=upload",timeout=45000)
            assert no_pdf_upload()
            expect(page.locator("input[type=file]")).to_have_count(1)
            expect(page.get_by_label("Target role",exact=True)).to_have_value("Backend Engineer")
            expect(page.get_by_role("combobox",name=re.compile("^Application type",re.I))).to_have_value("Industry internship")
            base.check(True,"Review downloaded PDF opens existing explicit upload form with chosen purpose/role, without sending or saving document")
            # Switching account cannot display another owner's draft.
            base.STATE["account"]=base.ACCOUNT_B
            builder(page,origin)
            if button(page,"Start from scratch").count():button(page,"Start from scratch").click()
            expect(field(page,"Email")).to_have_value("")
            assert owner() not in STORE
            base.STATE["account"]=base.ACCOUNT
            builder(page,origin)
            expect(field(page,"Email")).to_have_value(EMAIL)
            delete=button(page,"Delete saved draft")
            base.STATE["cancelDialog"]=True;delete.click();base.STATE["cancelDialog"]=False
            assert count("DELETE")==0
            delete.click()
            for _ in range(20):
                if owner() not in STORE:break
                page.wait_for_timeout(100)
            assert owner() not in STORE and count("DELETE")==1
            assert not any(m=="DELETE" and path.startswith("/api/resumes/") for m,path,_,_ in base.NETWORK)
            base.check(True,"second owner has independent empty draft; cancel delete no mutation, confirmed exact-revision delete clears only owner")
        else:
            assert not EVENTS and no_pdf_upload()
            review=button(page,"Review downloaded PDF")
            assert not review.count() or review.is_disabled()
            base.check(True,"closed hosted builder keeps editing/printing browser-only, no private draft or real review APIs")
        # Mobile and dark layouts remain readable and do not leak private state.
        if not base.HOSTED:builder(page,origin)
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        theme=button(page,"Dark mode");theme.click()
        expect(theme).to_have_attribute("aria-pressed","true")
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        private(page,origin)
        if os.environ.get("CAREEROS_BUILDER_DARK_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_BUILDER_DARK_PREVIEW"],full_page=False)
        base.check(True,"mobile light/dark builder fits; no outbound, browser private storage or uncaught JavaScript errors")
        browser.close()

def seed_owner_draft():
    def entry(id,title,subtitle="",dates="",bullets=()):
        return {"id":id,"title":title,"subtitle":subtitle,"dates":dates,"location":"","bullets":list(bullets)}
    draft={"title":"Fictional Resume","template":"CLASSIC_ACADEMIC","purpose":"INDUSTRY_INTERNSHIP","targetRole":"Backend Engineer",
      "contact":{"name":NAME,"email":EMAIL,"phone":"","location":"","headline":"Fictional Engineering Student","links":[{"label":"Fictional portfolio","url":"https://example.test/fictional"}]},"summary":SUMMARY,
      "sections":[
        {"id":"education-fixture","kind":"EDUCATION","title":"Education","hidden":False,"entries":[entry("degree-fixture","B.Tech",ED_TITLE,"2024–2028"),entry("foundation-fixture","Fictional foundation course","Fictional Learning Center","2023")]},
        {"id":"projects-fixture","kind":"PROJECTS","title":"Projects","hidden":False,"entries":[entry("project-fixture",PROJECT_TITLE,"Java, SQL",bullets=(BULLET,BULLET2))]},
        {"id":"skills-fixture","kind":"SKILLS","title":"Skills","hidden":False,"entries":[entry("skill-fixture","Practiced skills",bullets=("Java","SQL","Python"))]}]}
    validate_draft(draft)
    STORE[base.ACCOUNT["email"]]={"draftId":OWNER_ID,"revision":3,"draft":draft,"updatedAt":"2026-12-26T14:00:00Z"}

def run_tail(origin):
    assert not base.HOSTED
    seed_owner_draft()
    base.STATE["mode"]="missing";base.STATE["year"]="1st Year"
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=45000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.set_default_navigation_timeout(120000);page.set_default_timeout(60000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.on("dialog",lambda d:d.dismiss() if base.STATE.get("cancelDialog") else d.accept())
        expect.set_options(timeout=30000)
        builder(page,origin)
        expect(field(page,"Email")).to_have_value(EMAIL)
        # Actual PDF extraction in natural reading order, not aligned columns.
        confirm=page.get_by_label("I reviewed the visible Resume and confirm the details are accurate.",exact=True)
        confirm.check()
        expect(button(page,"Print / Save as PDF")).to_be_enabled()
        printed=print_text(page)
        assert printed.index("B.Tech")<printed.index("2024–2028")<printed.index("Fictional foundation course")<printed.index("2023")<printed.index("Projects"),printed
        assert "CareerOS navigation" not in printed and "Live preview" not in printed
        base.check(True,"final actual printable PDF default text extraction keeps each education date with its own entry")
        button(page,"Review downloaded PDF").click()
        expect(page).to_have_url(origin+"/resume-center?view=details&focus=upload",timeout=45000)
        expect(page.get_by_label("Target role",exact=True)).to_have_value("Backend Engineer")
        expect(page.get_by_role("combobox",name=re.compile("^Application type",re.I))).to_have_value("Industry internship")
        expect(page.locator("input[type=file]")).to_have_count(1)
        assert no_pdf_upload()
        base.check(True,"explicit review handoff carries actual purpose and role, no automatic PDF or upload")
        base.STATE["account"]=base.ACCOUNT_B
        builder(page,origin)
        expect(field(page,"Email")).to_have_value("")
        assert owner() not in STORE
        base.STATE["account"]=base.ACCOUNT
        builder(page,origin)
        expect(field(page,"Email")).to_have_value(EMAIL)
        delete=button(page,"Delete saved draft")
        base.STATE["cancelDialog"]=True;delete.click();base.STATE["cancelDialog"]=False
        assert count("DELETE")==0
        delete.click()
        for _ in range(40):
            if owner() not in STORE:break
            page.wait_for_timeout(100)
        assert owner() not in STORE and count("DELETE")==1
        assert not any(m=="DELETE" and path.startswith("/api/resumes/") for m,path,_,_ in base.NETWORK)
        base.check(True,"independent account sees empty draft; cancel and confirmed exact-revision draft delete preserve PDF records")
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        button(page,"Dark mode").click()
        expect(button(page,"Dark mode")).to_have_attribute("aria-pressed","true")
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        private(page,origin)
        if os.environ.get("CAREEROS_BUILDER_DARK_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_BUILDER_DARK_PREVIEW"],full_page=False)
        base.check(True,"final mobile dark/light builder fits, no outbound or private browser storage")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run_tail(origin) if "--tail-only" in sys.argv else run(origin)
    finally:cleanup()
    print(f"Create Resume {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API requests",flush=True)
