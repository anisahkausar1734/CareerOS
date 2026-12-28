"""Synthetic acceptance for unified upload-and-review Resume Portfolio flow.
Run from frontend: python tests/resumePortfolioFlowBrowserSmoke.py [--hosted].
Every API response and PDF fixture is fictional, loopback intercepted.
"""
import json, os, re, sys, urllib.parse, uuid, hashlib
from email import policy
from email.parser import BytesParser
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumePreviewBrowserSmoke as preview
import resumeReviewFlowBrowserSmoke as flow
import resumePortfolioBrowserSmoke as old
import resumeChecklistScoreBrowserSmoke as scoring
import resumeOverviewBrowserSmoke as overview

ROOT="/resume-center"
PORT="/api/resume-portfolio"
PRIMARY="/api/resumes/upload"
HERO=overview.HERO
PRIMARY_NAME="Fictional primary resume.pdf"
ARCHIVE_NAME="Fictional archive resume.pdf"
ARCHIVE_TWO="Fictional research resume.pdf"
ARCHIVE_THREE="Fictional final resume.pdf"
PRIMARY_BYTES=base.PDF+b"\n%primary-fictional"
ARCHIVE_BYTES=base.PDF+b"\n%archive-fictional"
ARCHIVE_TWO_BYTES=base.PDF+b"\n%research-fictional"
ARCHIVE_THREE_BYTES=base.PDF+b"\n%final-fictional"
ROLE="AI/ML Engineer"
DESCRIPTION="I practiced Python and Statistics. LOCAL_ONLY_FLOW_CONTEXT"
REQUIRED="Python; Machine Learning; Statistics; Git"
STATE={"primary":None,"records":[],"archive_writes":[],"primary_writes":[],"archive_reviews":[],"primary_conflict":False,"archive_fail_after_save":False,"deleted":[]}

def fixture_metadata(record_id,label,filename,body):
    return {"recordId":record_id,"label":label,"fileName":filename,"uploadedAt":"2026-12-26T12:00:00Z","pageCount":2,"pagesWithUsableText":2,"textAvailable":True}

def digest(body):return hashlib.sha256(body).hexdigest()

def multipart(req):
    mime=req.headers.get("content-type","")
    assert mime.startswith("multipart/form-data;")
    parsed=BytesParser(policy=policy.default).parsebytes(b"Content-Type: "+mime.encode()+b"\r\nMIME-Version: 1.0\r\n\r\n"+(req.post_data_buffer or b""))
    out={}
    for part in parsed.iter_parts():
        key=part.get_param("name",header="content-disposition")
        assert key not in out
        out[key]=(part.get_payload(decode=True),part.get_filename())
    return out

def archive_review(record,role):
    data=scoring.evidence_fixture(role,"dense")
    data["uploadedAt"]=record["metadata"]["uploadedAt"]
    data["fileName"]=record["metadata"]["fileName"]
    return data

def primary_review(role):
    data=scoring.evidence_fixture(role,"dense") if STATE["primary"] else base.fixture(role)
    if STATE["primary"]:
        data["fileName"]=STATE["primary"]["fileName"]
    return data

def fulfill(route,code,data):
    route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data))

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
    if path not in (PRIMARY,PORT,preview.CURRENT,"/api/resumes/file") and not path.startswith(PORT+"/"):
        return scoring.respond(route,origin)
    assert req.url.startswith(origin)
    if path==preview.CURRENT:
        base.NETWORK.append((method,path,u.query,req.post_data or ""))
        q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        assert set(q)<={"targetRole"}
        fulfill(route,200,primary_review(q.get("targetRole",[None])[0]));return
    if path=="/api/resumes/file":
        assert not base.HOSTED and STATE["primary"]
        base.NETWORK.append((method,path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/pdf",headers={"Cache-Control":"no-store","Content-Disposition":"attachment; filename=resume.pdf"},body=STATE["primary"]["bytes"]);return
    assert not base.HOSTED,"Hosted must not call private PDF mutations or archive endpoints"
    base.NETWORK.append((method,path,u.query,req.post_data or ""))
    assert method=="GET" or req.headers.get("x-csrf-token")=="synthetic-csrf"
    if path==PRIMARY and method=="POST":
        f=multipart(req);body,filename=f["file"]
        assert body.startswith(b"%PDF-")
        assert f.get("initialOnly",(b"",None))[0]==b"true","Unified primary upload must be guarded against overwrite"
        STATE["primary_writes"].append((filename,digest(body),set(f),u.query))
        if STATE["primary_conflict"]:
            STATE["primary_conflict"]=False
            STATE["primary"]={"fileName":"Fictional concurrent resume.pdf","bytes":PRIMARY_BYTES}
            base.STATE["mode"]="ready"
            fulfill(route,409,{"message":"A current resume already exists"});return
        if STATE["primary"]:
            fulfill(route,409,{"message":"A current resume already exists"});return
        STATE["primary"]={"fileName":filename or PRIMARY_NAME,"bytes":body}
        base.STATE["mode"]="ready"
        fulfill(route,200,{"resumeFileName":filename or PRIMARY_NAME,"resumeUrl":"/api/resumes/file","fileName":filename or PRIMARY_NAME});return
    if path==PORT and method=="GET":
        fulfill(route,200,[r["metadata"] for r in STATE["records"]]);return
    if path==PORT and method=="POST":
        f=multipart(req)
        assert set(f)=={"file","label","operationId"},set(f)
        body,filename=f["file"];label=f["label"][0].decode();op=f["operationId"][0].decode()
        assert body.startswith(b"%PDF-") and uuid.UUID(op).version==4
        assert "LOCAL_ONLY_" not in label
        assert label=="","Unified upload derives label from original display filename"
        label=re.sub(r"\.pdf$","",filename or "resume.pdf",flags=re.I)
        hashvalue=digest(body)
        STATE["archive_writes"].append((op,label,filename,hashvalue))
        if STATE["primary"] and digest(STATE["primary"]["bytes"])==hashvalue:
            fulfill(route,409,{"message":"Already saved as your current primary resume"});return
        same_op=next((r for r in STATE["records"] if r["metadata"]["recordId"]==op),None)
        if same_op and (same_op["digest"]!=hashvalue or same_op["metadata"]["label"]!=label):
            fulfill(route,409,{"message":"Operation conflict"});return
        prior=next((r for r in STATE["records"] if r["digest"]==hashvalue or r["metadata"]["recordId"]==op),None)
        if prior:
            fulfill(route,200,prior["metadata"]);return
        if len(STATE["records"])>=3:
            fulfill(route,409,{"message":"Portfolio limit reached"});return
        meta=fixture_metadata(op,label,filename or label,body)
        STATE["records"].insert(0,{"metadata":meta,"digest":hashvalue,"bytes":body})
        if STATE["archive_fail_after_save"]:
            STATE["archive_fail_after_save"]=False
            fulfill(route,503,{"message":"Synthetic lost response"});return
        fulfill(route,200,meta);return
    m=re.fullmatch(re.escape(PORT)+r"/([^/]+)(?:/(review|file))?",path)
    assert m,path
    record_id,action=m.groups()
    record=next((r for r in STATE["records"] if r["metadata"]["recordId"]==record_id),None)
    if record is None:fulfill(route,404,{});return
    if method=="GET" and action=="review":
        q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        assert set(q)<={"targetRole"},q
        role=q.get("targetRole",[None])[0]
        STATE["archive_reviews"].append((record_id,role))
        fulfill(route,200,archive_review(record,role));return
    if method=="GET" and action=="file":
        route.fulfill(status=200,content_type="application/pdf",headers={"Cache-Control":"no-store","Content-Disposition":"attachment; filename=resume.pdf"},body=record["bytes"]);return
    if method=="DELETE" and action is None:
        STATE["deleted"].append(record_id);STATE["records"].remove(record);fulfill(route,204,{});return
    raise AssertionError((method,path))

def private(page,origin):
    flow.private_state(page,origin)
    scoring.no_other_scores(page)
    storage=page.evaluate("()=>JSON.stringify({local:Object.entries(localStorage),session:Object.entries(sessionStorage),history:history.state})")
    for record in STATE["records"]:
        assert record["metadata"]["recordId"] not in storage
        assert record["metadata"]["label"] not in storage
    assert not base.UNEXPECTED and not base.ERRORS

def overview_page(page,origin):
    flow.visit(page,origin,ROOT)
    expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible(timeout=45000)
    area=page.get_by_role("region",name="Resume Portfolio",exact=True)
    expect(area).to_be_visible()
    return area

def back(page,origin):
    button=page.get_by_role("button",name="Back to Resume Center",exact=True)
    if button.count():button.click()
    else:page.get_by_role("button",name="Overview",exact=True).click()
    expect(page).to_have_url(origin+ROOT,timeout=45000)
    return page.get_by_role("region",name="Resume Portfolio",exact=True)

def start_form(page,origin,from_portfolio=False):
    selector=page.get_by_role("region",name="Resume Portfolio",exact=True).get_by_role("button",name="Add Resume",exact=True) if from_portfolio else page.locator(".resume-overview-hero").get_by_role("button",name="Upload & Review Resume",exact=True)
    expect(selector).to_be_visible(timeout=45000)
    selector.click()
    expect(page.get_by_role("heading",name="Resume Analysis",exact=True)).to_be_visible(timeout=45000)
    expect(page.get_by_label("Target role",exact=True)).to_be_enabled(timeout=45000)
    return page.get_by_role("region",name="Your private resume",exact=True)

def set_context(page,role=ROLE):
    page.get_by_label("Target role",exact=True).select_option(role)
    page.get_by_label("Anything else to consider? (optional)").fill(DESCRIPTION)
    ats=page.locator("#resume-ats")
    if ats.get_attribute("open") is None:ats.locator(":scope > summary").click()
    details=page.get_by_text("Mark required vs preferred criteria (optional)",exact=True)
    if details.locator("xpath=..").get_attribute("open") is None:details.click()
    page.get_by_label("Required skills or criteria (optional)").fill(REQUIRED)
    page.get_by_label("Preferred skills or criteria (optional)").fill("Docker")
    # Context-before-file order is actual DOM order, not inference.
    assert page.get_by_label("Target role",exact=True).evaluate("(node)=>Boolean(node.compareDocumentPosition(document.querySelector('input[type=file]')) & Node.DOCUMENT_POSITION_FOLLOWING)")

def select_pdf(page,name,body,approve=True):
    file_input=page.locator("input[type=file]")
    expect(file_input).to_have_count(1)
    file_input.set_input_files({"name":name,"mimeType":"application/pdf","buffer":body})
    submit=page.get_by_role("button",name="Upload & Review Resume",exact=True)
    if not approve:
        expect(submit).to_be_disabled()
        return submit
    own=page.get_by_label(re.compile("This is my own resume",re.I))
    expect(own).to_be_visible(timeout=45000);expect(own).not_to_be_checked()
    expect(submit).to_be_disabled()
    own.check();expect(submit).to_be_enabled()
    return submit

def archived(page,origin,label):
    expect(page).to_have_url(origin+ROOT+"?view=portfolio-record",timeout=45000)
    expect(page.get_by_role("heading",name="Portfolio Resume Review",exact=True)).to_be_visible(timeout=45000)
    expect(page.get_by_text(label,exact=False).first).to_be_visible()

def no_repeat_actions(page):
    expect(page.get_by_role("heading",name="Strengthen your Resume",exact=True)).to_be_visible()
    for text in ("Analyze Resume","Create or refine","Resume Analysis","Your Resume Growth Plan","Quick insights"):
        expect(page.locator("main").get_by_text(text,exact=True)).to_have_count(0)
    expect(page.locator(".resume-overview-metrics")).to_have_count(0)
    expect(page.get_by_role("button",name="My Resume",exact=True)).to_have_count(0)
    options=page.get_by_role("region",name="Other review options",exact=True)
    expect(options.get_by_role("button")).to_have_count(1 if base.HOSTED else 2)
    expect(options.get_by_role("button",name=re.compile("^ATS & job match"))).to_be_visible()

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=45000)
        ctx=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_navigation_timeout(120000);page.set_default_timeout(60000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        choosers=[];page.on("filechooser",lambda c:choosers.append(True))
        page.on("dialog",lambda d:d.accept())
        expect.set_options(timeout=30000)
        base.STATE["mode"]="missing";scoring.CASE["name"]="dense"
        if base.HOSTED:
            STATE["primary"]={"fileName":PRIMARY_NAME,"bytes":PRIMARY_BYTES};base.STATE["mode"]="ready"
        area=overview_page(page,origin)
        if "--tail-only" not in sys.argv:
            no_repeat_actions(page)
            expect(page.get_by_role("button",name="Create Resume",exact=True)).to_be_visible()
            # Strengthen card must be actual linked profile/project actions, not fake scores.
            strengthen=page.get_by_role("heading",name="Strengthen your Resume",exact=True).locator("xpath=ancestor::section[1]")
            expect(strengthen.get_by_text(re.compile("profile",re.I)).first).to_be_visible()
            expect(strengthen.get_by_text(re.compile("project",re.I)).first).to_be_visible()
            strengthen.get_by_role("button",name="Update profile & skills",exact=True).click()
            expect(page).to_have_url(origin+"/profile/edit")
            page.go_back(wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible(timeout=45000)
            page.get_by_role("button",name="Open Project Intelligence",exact=True).click()
            expect(page).to_have_url(origin+"/project-intelligence")
            page.go_back(wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible(timeout=45000)
            area=page.get_by_role("region",name="Resume Portfolio",exact=True)
            private(page,origin)
            base.check(True,"overview removes repeated actions; hero and actual Strengthen profile/project links navigate correctly")
        if not base.HOSTED:
            if "--tail-only" not in sys.argv:
                expect(area.get_by_text(re.compile("No saved resume",re.I)).first).to_be_visible()
                expect(page.locator(".resume-overview-hero").get_by_role("button",name="Upload & Review Resume",exact=True)).to_be_visible()
                start_form(page,origin);set_context(page)
                select_pdf(page,"invalid.pdf",b"not PDF",False)
                submit=select_pdf(page,PRIMARY_NAME,PRIMARY_BYTES)
                assert not STATE["primary_writes"] and not STATE["archive_writes"] and not choosers
                submit.click()
                expect(page).to_have_url(origin+flow.RESULT,timeout=45000)
                expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible()
                scoring.score(page,3,4,8,9)
                assert len(STATE["primary_writes"])==1 and not STATE["archive_writes"]
                assert STATE["primary"]["bytes"]==PRIMARY_BYTES
                private(page,origin)
                area=back(page,origin)
                expect(area.get_by_text(PRIMARY_NAME,exact=True)).to_be_visible()
                expect(area).to_contain_text("89%")
                base.check(True,"first explicit own upload validates file, uses initialOnly guard, applies chosen context and becomes one actual current PDF/score")

                # Next upload from portfolio Add uses same form, explicit consent and
                # separate archive save. Simulate lost response *after* commit.
                start_form(page,origin,from_portfolio=True);set_context(page)
                submit=select_pdf(page,ARCHIVE_NAME,ARCHIVE_BYTES)
                STATE["archive_fail_after_save"]=True
                with page.expect_response(lambda r:r.url.endswith(PORT) and r.request.method=="POST"):
                    submit.click()
                expect(page.get_by_role("alert")).to_contain_text(re.compile("not confirmed|retry",re.I))
                expect(submit).to_be_enabled()
                assert len(STATE["records"])==1 and len(STATE["archive_writes"])==1
                submit.click()
                archived(page,origin,ARCHIVE_NAME)
                scoring.score(page,3,4,8,9)
                assert len(STATE["records"])==1 and len(STATE["archive_writes"])==2
                assert STATE["archive_writes"][0]==STATE["archive_writes"][1]
                record=STATE["records"][0];rid=record["metadata"]["recordId"]
                assert STATE["archive_reviews"][-1]==(rid,ROLE)
                assert STATE["primary"]["bytes"]==PRIMARY_BYTES and len(STATE["primary_writes"])==1
                assert rid not in page.url and DESCRIPTION not in page.url
                private(page,origin)
                with page.expect_download() as download:page.get_by_role("button",name="Download PDF",exact=True).click()
                assert download.value.path().read_bytes()==ARCHIVE_BYTES
                area=back(page,origin)
                expect(area.get_by_text(PRIMARY_NAME,exact=True)).to_be_visible()
                expect(area.get_by_text(ARCHIVE_NAME,exact=True)).to_be_visible()
                print("Synthetic portfolio after archive:",area.inner_text(),flush=True)
                expect(area.get_by_text("89%",exact=True)).to_have_count(2)
                base.check(True,"subsequent same-form upload auto-saves selected extra, stable UUID retry after lost response, chosen role/JD context and session score, exact extra bytes; primary intact")

                # Same extra bytes under a new visible filename return the already saved
                # metadata; a different operation ID must not create a second record.
                start_form(page,origin);set_context(page)
                submit=select_pdf(page,"Duplicate renamed.pdf",ARCHIVE_BYTES);submit.click()
                archived(page,origin,ARCHIVE_NAME)
                scoring.score(page,3,4,8,9)
                assert len(STATE["records"])==1 and STATE["archive_reviews"][-1]==(rid,ROLE)
                assert STATE["archive_writes"][-1][0]!=STATE["archive_writes"][-2][0]
                area=back(page,origin)
                expect(area.get_by_text(ARCHIVE_NAME,exact=True)).to_have_count(1)
                expect(area.get_by_text("Duplicate renamed.pdf",exact=True)).to_have_count(0)
                base.check(True,"same additional PDF bytes with new operation/filename resolve the original record without duplicate history")

                # Same as primary rejected by backend; no implicit conversion or overwrite.
                start_form(page,origin);set_context(page)
                select_pdf(page,"Duplicate primary renamed.pdf",PRIMARY_BYTES).click()
                expect(page.get_by_role("alert")).to_contain_text(re.compile("already be your current Resume|portfolio may be full",re.I))
                assert len(STATE["records"])==1 and STATE["primary"]["bytes"]==PRIMARY_BYTES and len(STATE["primary_writes"])==1
                area=back(page,origin)
                expect(area.get_by_text(PRIMARY_NAME,exact=True)).to_be_visible()
                base.check(True,"same primary bytes rejected without accidental overwrite or archive duplicate")

                # Real extra cap at 3 (seed further distinct fixture metadata) and
                # rejected save cannot mutate primary or existing records.
                for n,filename,data in ((2,ARCHIVE_TWO,ARCHIVE_TWO_BYTES),(3,ARCHIVE_THREE,ARCHIVE_THREE_BYTES)):
                    op=str(uuid.UUID(f"52345678-1234-4234-9234-123456789ab{n}"))
                    STATE["records"].append({"metadata":fixture_metadata(op,re.sub(r"\.pdf$","",filename,flags=re.I),filename,data),"digest":digest(data),"bytes":data})
                page.reload(wait_until="domcontentloaded")
                area=page.get_by_role("region",name="Resume Portfolio",exact=True)
                for label in (ARCHIVE_NAME,ARCHIVE_TWO,ARCHIVE_THREE):expect(area.get_by_text(label,exact=True)).to_be_visible(timeout=45000)
                # Hero still may offer workflow (the server is authoritative).
                hero=page.locator(".resume-overview-hero").get_by_role("button",name="Upload & Review Resume",exact=True)
                if hero.count() and hero.is_enabled():
                    start_form(page,origin);set_context(page)
                    submit=select_pdf(page,"Fourth fictional.pdf",base.PDF+b"\n%fourth")
                    submit.click();expect(page.get_by_role("alert")).to_contain_text(re.compile("portfolio may be full|limit",re.I))
                    area=back(page,origin)
                assert len(STATE["records"])==3 and STATE["primary"]["bytes"]==PRIMARY_BYTES
                base.check(True,"three-extra capacity enforced, existing portfolio and active primary remain intact")

            else:
                STATE["primary"]={"fileName":PRIMARY_NAME,"bytes":PRIMARY_BYTES};base.STATE["mode"]="ready"
                STATE["records"]=[]
                for n,filename,data in ((1,ARCHIVE_NAME,ARCHIVE_BYTES),(2,ARCHIVE_TWO,ARCHIVE_TWO_BYTES),(3,ARCHIVE_THREE,ARCHIVE_THREE_BYTES)):
                    op=str(uuid.UUID(f"52345678-1234-4234-9234-123456789ab{n}"))
                    STATE["records"].append({"metadata":fixture_metadata(op,re.sub(r"\.pdf$","",filename,flags=re.I),filename,data),"digest":digest(data),"bytes":data})
                area=overview_page(page,origin)
                expect(area.get_by_text(ARCHIVE_NAME,exact=True)).to_be_visible(timeout=45000)
            # Temporary path uses different endpoint and never saves a portfolio row.
            page.wait_for_load_state("networkidle")
            before=len(STATE["records"]);writes=len(STATE["archive_writes"]);primaries=len(STATE["primary_writes"])
            expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible(timeout=45000)
            page.get_by_role("region",name="Other review options",exact=True).get_by_role("button",name=re.compile("^Review another Resume")).click()
            expect(page).to_have_url(origin+flow.TEMP)
            preview.choose_pdf(page);preview.permission(page).check()
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            expect(page).to_have_url(origin+flow.TEMP_RESULT,timeout=45000)
            private(page,origin)
            area=back(page,origin)
            assert len(STATE["records"])==before and len(STATE["archive_writes"])==writes and len(STATE["primary_writes"])==primaries
            base.check(True,"temporary review never changes primary, archive list or upload history")

            # Explicit stale-primary race: first context thinks no current PDF, but
            # server returns 409 with a concurrent primary. No archive auto-save.
            STATE["primary"]=None;base.STATE["mode"]="missing"
            page.reload(wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
            STATE["primary_conflict"]=True
            start_form(page,origin);set_context(page)
            select_pdf(page,"Race fictional.pdf",base.PDF+b"\n%race").click()
            expect(page.get_by_role("alert")).to_contain_text(re.compile("saved document changed|current Resume",re.I))
            assert len(STATE["archive_writes"])==writes and len(STATE["primary_writes"])==primaries+1
            assert STATE["primary"]["fileName"]=="Fictional concurrent resume.pdf"
            page.reload(wait_until="domcontentloaded")
            area=overview_page(page,origin)
            expect(area.get_by_text("Fictional concurrent resume.pdf",exact=True)).to_be_visible()
            base.check(True,"first-upload race returns 409, no auto-save or overwrite; explicit reload displays concurrent current record")
        else:
            expect(page.locator(".resume-overview-hero").get_by_role("button",name="Upload & Review Resume",exact=True)).to_have_count(0)
            expect(page.get_by_role("button",name="Review another Resume",exact=True)).to_have_count(0)
            expect(area.get_by_role("button",name="Add Resume",exact=True)).to_have_count(0)
            expect(area.get_by_text(PRIMARY_NAME,exact=True)).to_be_visible()
            assert not STATE["archive_writes"] and not STATE["primary_writes"]
            page.goto(origin+ROOT+"?view=portfolio-record",wait_until="domcontentloaded")
            expect(page.get_by_text("This record was not selected in the current session.",exact=False)).to_be_visible()
            assert not STATE["archive_reviews"]
            area=back(page,origin)
            base.check(True,"closed hosted mode lacks upload, temp, archive add and direct-record selection; primary metadata read-only")
        if os.environ.get("CAREEROS_FLOW_LIGHT_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_FLOW_LIGHT_PREVIEW"],full_page=True)
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        theme=page.get_by_role("button",name="Dark mode",exact=True);theme.click()
        expect(theme).to_have_attribute("aria-pressed","true")
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        private(page,origin)
        if os.environ.get("CAREEROS_FLOW_DARK_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_FLOW_DARK_PREVIEW"],full_page=False)
        base.check(True,"mobile light/dark layout fits, no private browser state or unexpected outbound/JavaScript errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume portfolio flow {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API requests",flush=True)
