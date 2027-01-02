"""Synthetic acceptance for simplified Resume Center and actual current saved portfolio.
Run from frontend: python tests/resumePortfolioBrowserSmoke.py [--hosted].
All APIs intercepted on loopback; fixture PDFs only; no real account or document.
"""
import json, os,re,sys,urllib.parse,uuid
from email import policy
from email.parser import BytesParser
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import resumePreviewBrowserSmoke as preview
import resumeOverviewBrowserSmoke as overview
import resumeReviewFlowBrowserSmoke as flow
import resumeChecklistScoreBrowserSmoke as scoring

ROOT="/resume-center"
HERO=overview.HERO
ACTIONS=("Analyze Resume","ATS & job match","Review another Resume","Create or refine")
OLD=("Resume evidence status","Resume Analysis","Your Resume Growth Plan","Quick insights")
RECORD="Current Resume PDF"

PORT="/api/resume-portfolio"
ID_A="22345678-1234-4234-9234-123456789abc"
ID_B="32345678-1234-4234-9234-123456789abc"
ID_NEW="42345678-1234-4234-9234-123456789abc"
LABEL_A="Fictional internship resume"
LABEL_B="Fictional scanned resume"
LABEL_NEW="Fictional research resume"
EXTRA={"records":[],"created":[],"deleted":[],"read":[],"downloaded":[],"fail_next":False}
def extra_row(id,label,readable=True):
    return {"recordId":id,"label":label,"uploadedAt":"2026-12-23T12:00:00Z","pageCount":2,"pagesWithUsableText":2 if readable else 0,"textAvailable":readable}

def extra_fixture():
    EXTRA["records"]=[extra_row(ID_A,LABEL_A),extra_row(ID_B,LABEL_B,False)]

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
    if path.startswith("/api/student-profile/") and base.STATE["account"]==base.ACCOUNT_B:
        assert req.url.startswith(origin)
        base.NETWORK.append((method,path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps(dict(base.PROFILE,email=base.ACCOUNT_B["email"],fullName=base.ACCOUNT_B["fullName"],skills=[],hasResume=False)))
        return
    if path!=PORT and not path.startswith(PORT+"/"):
        return scoring.respond(route,origin)
    assert req.url.startswith(origin) and not base.HOSTED,"Hosted must not call additional portfolio endpoints"
    base.NETWORK.append((method,path,u.query,req.post_data or ""))
    records=EXTRA["records"] if base.STATE["account"]==base.ACCOUNT else []
    data={};code=200
    if path==PORT and method=="GET":data=records
    elif path==PORT and method=="POST":
        assert req.headers.get("x-csrf-token")=="synthetic-csrf"
        mime=req.headers.get("content-type","")
        assert mime.startswith("multipart/form-data;")
        parsed=BytesParser(policy=policy.default).parsebytes(b"Content-Type: "+mime.encode()+b"\r\nMIME-Version: 1.0\r\n\r\n"+(req.post_data_buffer or b""))
        fields={}
        for part in parsed.iter_parts():
            key=part.get_param("name",header="content-disposition")
            assert key not in fields
            fields[key]=part.get_payload(decode=True)
        assert set(fields)=={"file","label","operationId"} and fields["file"].startswith(b"%PDF-")
        label=fields["label"].decode()
        op=uuid.UUID(fields["operationId"].decode())
        assert op.version==4 and "LOCAL_ONLY_" not in label
        EXTRA["created"].append((label,str(op)))
        assert len(records)<3,"Frontend should not submit more than private portfolio cap"
        if EXTRA["fail_next"]:
            EXTRA["fail_next"]=False;data={"message":"Synthetic interruption"};code=503
        else:
            data=extra_row(str(op),label);records.insert(0,data);code=200
    else:
        m=re.fullmatch(re.escape(PORT)+r"/([^/]+)(?:/(review|file))?",path)
        assert m,path
        record_id,action=m.groups()
        entry=next((r for r in records if r["recordId"]==record_id),None)
        if entry is None:code=404
        elif method=="GET" and action=="review":
            q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
            assert set(q)<={"targetRole"}
            EXTRA["read"].append((record_id,q.get("targetRole",[None])[0]))
            if entry["textAvailable"]:
                data=scoring.evidence_fixture(q.get("targetRole",[None])[0],"dense" if record_id==ID_A else "basic")
            else:
                old=base.STATE["mode"];base.STATE["mode"]="scan"
                data=base.fixture(q.get("targetRole",[None])[0]);base.STATE["mode"]=old
        elif method=="GET" and action=="file":
            EXTRA["downloaded"].append(record_id)
            route.fulfill(status=200,content_type="application/pdf",headers={"Cache-Control":"no-store","Content-Disposition":"attachment; filename=resume.pdf"},body=base.PDF+b"\n%"+record_id.encode());return
        elif method=="DELETE" and not action:
            assert req.headers.get("x-csrf-token")=="synthetic-csrf"
            EXTRA["deleted"].append(record_id);records.remove(entry);code=204
        else:raise AssertionError((method,path))
    route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data))

def show(page,origin,case):
    scoring.CASE["name"]=case
    base.STATE["mode"]=case if case in ("scan","missing","legacy","error","malformed") else "ready"
    flow.visit(page,origin,ROOT)
    expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible(timeout=15000)
    return portfolio(page)

def portfolio(page):
    area=page.get_by_role("region",name="Resume Portfolio",exact=True)
    expect(area).to_be_visible(timeout=15000)
    return area

def action_area(page):
    area=page.get_by_role("region",name="What would you like to do today?",exact=True)
    expect(area).to_be_visible()
    return area

def tile(area,name):
    return area.get_by_role("button",name=re.compile("^"+re.escape(name)+r"\b",re.I))

def record(area,exists=True):
    line=area.get_by_text(RECORD,exact=True)
    if exists:
        expect(line).to_have_count(1,timeout=15000);expect(line).to_be_visible()
    else:expect(line).to_have_count(0)
    return line

def no_numeric(area):
    assert not re.search(r"\b\d+\s*(?:%|/\s*100)",area.inner_text()),area.inner_text()

def no_old_layout(page):
    for label in OLD:
        expect(page.get_by_role("region",name=label,exact=True)).to_have_count(0)
    expect(page.locator(".resume-overview-metrics")).to_have_count(0)
    area=action_area(page)
    expected=[n for n in ACTIONS if not (base.HOSTED and n=="Review another Resume")]
    assert area.get_by_role("button").count()==len(expected)
    for name in expected:expect(tile(area,name)).to_be_visible()
    for name in ("Project Intelligence","Skill Gap Analysis","Interview Prep","Career Roadmap"):
        expect(tile(area,name)).to_have_count(0)
    assert area.evaluate("(node)=>Boolean(node.compareDocumentPosition(document.querySelector('[aria-label=\"Resume Portfolio\"]')) & Node.DOCUMENT_POSITION_FOLLOWING)")
    return area

def private(page,origin):
    flow.private_state(page,origin)
    scoring.no_other_scores(page)
    assert not base.UNEXPECTED and not base.ERRORS

def await_document(page,area,exists=True):
    if exists:record(area)
    else:
        expect(area.get_by_text(re.compile("No .*PDF|No .*resume",re.I)).first).to_be_visible(timeout=15000)
        record(area,False)

def go_back_overview(page,origin):
    page.get_by_role("button",name="Overview",exact=True).click()
    expect(page).to_have_url(origin+ROOT)
    expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
    return portfolio(page)

def open_feedback(area):
    return area.get_by_role("button",name=re.compile("^Open (feedback|review)$",re.I))

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=15000)
        ctx=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_navigation_timeout(120000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        choosers=[];page.on("filechooser",lambda c:choosers.append(True))
        page.on("dialog",lambda d:d.dismiss() if base.STATE["cancelDialog"] else d.accept())
        area=show(page,origin,"missing");await_document(page,area,False)
        actions=no_old_layout(page)
        no_numeric(area);private(page,origin)
        base.check(True,"empty overview has hero/context, only intended primary actions and no fake portfolio record or duplicate dashboard sections")
        tile(actions,"Create or refine").click();expect(page).to_have_url(origin+"/resume-refinement")
        page.go_back(wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
        tile(action_area(page),"Analyze Resume").click();expect(page).to_have_url(origin+flow.FORM)
        expect(page.get_by_role("heading",name="Resume Analysis",exact=True)).to_be_visible()
        assert not choosers and not base.uploads()
        page.go_back(wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
        tile(action_area(page),"ATS & job match").click()
        expect(page).to_have_url(origin+ROOT+"?tab=ats")
        expect(page.get_by_label("Job description (optional)")).to_be_visible()
        base.check(True,"Create, Analyze and ATS tiles route to working flows without uploads or picker")
        if not base.HOSTED:
            page.go_back(wait_until="domcontentloaded")
            page.locator(".resume-overview-hero").get_by_role("button",name="Upload Resume",exact=True).click()
            expect(page).to_have_url(origin+ROOT+"?view=details&focus=upload")
            expect(page.locator("#resume-review-context")).to_be_focused()
            assert not choosers and not base.uploads()
            base.check(True,"hero Upload first opens/focuses context form, never automatically selects or sends PDF")
        area=show(page,origin,"dense");await_document(page,area)
        expect(area).to_contain_text(re.compile("Private|Current",re.I))
        expect(area).to_contain_text(re.compile(r"Uploaded.*2026"))
        no_numeric(area)
        before=base.uploads();review_calls=len(base.NETWORK)
        open_feedback(area).click()
        expect(page).to_have_url(origin+flow.RESULT,timeout=15000)
        expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible()
        scoring.score(page,2,4,7,9)
        assert base.uploads()==before
        assert not flow.n_api(preview.CURRENT,"POST",review_calls)
        base.check(True,"current confirmed one-record portfolio opens actual current feedback, not another resume or automatic mutation")
        # Explicitly review current document and return to overview: the score is
        # in-session, scoped and eligible, not synthesized saved history.
        page.get_by_role("button",name="Edit review context",exact=True).click()
        expect(page).to_have_url(origin+flow.FORM)
        page.get_by_role("button",name="Review existing Resume",exact=True).click()
        expect(page).to_have_url(origin+flow.RESULT,timeout=15000)
        scoring.score(page,2,4,7,9)
        area=go_back_overview(page,origin);record(area)
        expect(area).to_contain_text("78%")
        private(page,origin)
        assert base.uploads()==before
        base.check(True,"only explicit current eligible reviewed context displays real 78% checklist score on owned portfolio")
        if not base.HOSTED:
            with page.expect_download() as d:area.get_by_role("button",name="Download current PDF",exact=True).click()
            assert d.value.path().read_bytes()==base.PDF
        else:expect(area.get_by_role("button",name="Download current PDF",exact=True)).to_have_count(0)
        # Reload has fresh optional context and must not masquerade in-session score as history.
        page.reload(wait_until="domcontentloaded")
        area=portfolio(page);record(area)
        no_numeric(area)
        base.check(True,"reload does not fabricate stored score/version history; permitted original local PDF download works")
        if os.environ.get("CAREEROS_PORTFOLIO_LIGHT_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_PORTFOLIO_LIGHT_PREVIEW"],full_page=False)
        # Scanned and partial current documents remain real saved records but
        # never receive a numeric estimate because text is insufficient.
        area=show(page,origin,"scan");record(area);no_numeric(area)
        expect(area).to_contain_text(re.compile("unreadable|not readable|scan|text unavailable",re.I))
        open_feedback(area).click();expect(page).to_have_url(origin+flow.FORM)
        area=show(page,origin,"partial");record(area);no_numeric(area)
        base.check(True,"scanned and partially readable owned PDF stays listed, no numeric score or nonexistent feedback")
        area=show(page,origin,"error")
        expect(area.get_by_text(re.compile("unavailable|not confirmed|could not",re.I)).first).to_be_visible()
        record(area,False);no_numeric(area)
        base.check(True,"unconfirmed failed document load does not claim any saved resume")
        if not base.HOSTED:
            area=show(page,origin,"dense");record(area);page.wait_for_load_state("networkidle")
            start=len(base.NETWORK)
            tile(action_area(page),"Review another Resume").click()
            expect(page).to_have_url(origin+flow.TEMP)
            page.get_by_label("Target role",exact=True).select_option("AI/ML Engineer")
            page.get_by_label("Academic stage",exact=False).select_option("1st Year")
            preview.choose_pdf(page);preview.permission(page).check()
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            expect(page).to_have_url(origin+flow.TEMP_RESULT,timeout=15000)
            assert not flow.n_api(preview.CURRENT,start=start) and not flow.n_api("/api/portfolio/me",start=start) and not flow.n_api(PORT,start=start)
            assert base.uploads()==before
            area=go_back_overview(page,origin);record(area);no_numeric(area)
            private(page,origin)
            base.check(True,"temporary review never becomes a portfolio record, score, or owned PDF mutation")
        else:
            area=show(page,origin,"dense");record(area)
            expect(tile(action_area(page),"Review another Resume")).to_have_count(0)
            expect(page.get_by_role("button",name="Upload Resume",exact=True)).to_have_count(0)
            expect(page.locator("input[type=file]")).to_have_count(0)
            base.check(not preview.PREVIEWS,"hosted closed pilot excludes upload, temporary and private PDF bytes")
        if not base.HOSTED:
            # Distinct real fixture records with explicit label and ID; primary record remains separate.
            extra_fixture()
            area=show(page,origin,"dense");record(area)
            additional=page.get_by_role("region",name="Additional saved Resumes",exact=True)
            expect(additional).to_be_visible(timeout=15000)
            for label in (LABEL_A,LABEL_B):expect(additional.get_by_text(label,exact=True)).to_have_count(1)
            page.wait_for_load_state("networkidle")
            if os.environ.get("CAREEROS_PORTFOLIO_MULTI_PREVIEW"):
                page.screenshot(path=os.environ["CAREEROS_PORTFOLIO_MULTI_PREVIEW"],full_page=True)
            before_reads=len(EXTRA["read"]);before_primary=len(base.NETWORK)
            additional.get_by_role("button",name="Open feedback for "+LABEL_A,exact=True).click()
            expect(page).to_have_url(origin+ROOT+"?view=portfolio-record",timeout=15000)
            expect(page.get_by_role("heading",name="Portfolio Resume Review",exact=True)).to_be_visible()
            expect(page.get_by_text(re.compile("^"+re.escape(LABEL_A)+r" · Additional saved PDF")).first).to_be_visible()
            scoring.score(page,2,4,7,9)
            assert EXTRA["read"][before_reads][0]==ID_A
            assert not flow.n_api(preview.CURRENT,"POST",before_primary) and not base.uploads()
            assert ID_A not in page.url and LABEL_A not in page.url
            local_state=page.evaluate("()=>JSON.stringify({local:Object.entries(localStorage),session:Object.entries(sessionStorage),history:history.state})")
            assert ID_A not in local_state and LABEL_A not in local_state
            with page.expect_download() as d:page.get_by_role("button",name="Download PDF",exact=True).click()
            assert d.value.path().read_bytes().endswith(ID_A.encode())
            assert EXTRA["downloaded"][-1]==ID_A
            page.get_by_role("button",name="Back to Resume Center",exact=True).click()
            expect(page).to_have_url(origin+ROOT)
            additional=page.get_by_role("region",name="Additional saved Resumes",exact=True)
            expect(additional.get_by_text(LABEL_A,exact=True)).to_be_visible()
            expect(additional).to_contain_text("78%")
            assert additional.get_by_text("78%",exact=False).count()==1
            record(portfolio(page))
            base.check(True,"additional records display actual labels, open exact opaque selected ID (not URL), correct PDF download and only its explicit in-session score")

            # Scanned record is independently reviewed; direct reload cannot restore
            # selection from URL/history or show an unrelated saved document.
            additional.get_by_role("button",name="Open feedback for "+LABEL_B,exact=True).click()
            expect(page).to_have_url(origin+ROOT+"?view=portfolio-record",timeout=15000)
            expect(page.get_by_role("heading",name="Portfolio Resume Review",exact=True)).to_be_visible()
            expect(page.get_by_text(re.compile("^"+re.escape(LABEL_B)+r" · Additional saved PDF")).first).to_be_visible()
            expect(page.get_by_text(re.compile("could not read|text unavailable|unreadable",re.I)).first).to_be_visible()
            assert EXTRA["read"][-1][0]==ID_B
            reads=len(EXTRA["read"])
            page.reload(wait_until="domcontentloaded")
            expect(page.get_by_text(re.compile("^"+re.escape(LABEL_B)+r" · Additional saved PDF"))).to_have_count(0)
            expect(page.get_by_text("This record was not selected in the current session.",exact=False)).to_be_visible()
            expect(page.get_by_role("button",name="Back to Resume Center",exact=True)).to_be_visible()
            assert len(EXTRA["read"])==reads,EXTRA["read"]
            # Opaque ID in a manually crafted URL does not select a record.
            page.goto(origin+ROOT+"?view=portfolio-record&recordId="+ID_A,wait_until="domcontentloaded")
            expect(page.get_by_text("This record was not selected in the current session.",exact=False)).to_be_visible()
            assert len(EXTRA["read"])==reads
            private(page,origin)
            page.get_by_role("button",name="Back to Resume Center",exact=True).click()
            expect(page).to_have_url(origin+ROOT)
            base.check(True,"scanned additional record independent and reload safe prompt, no saved selection or arbitrary ID request")

            # Adding a labeled PDF requires explicit selection and own confirmation.
            additional=page.get_by_role("region",name="Additional saved Resumes",exact=True)
            additional.get_by_role("button",name="Add to portfolio",exact=True).click()
            page.get_by_label("Resume label (optional)",exact=True).fill(LABEL_NEW)
            file_input=page.get_by_label("Choose portfolio PDF",exact=True)
            save=page.get_by_role("button",name="Save new Resume",exact=True)
            file_input.set_input_files({"name":"bad.pdf","mimeType":"application/pdf","buffer":b"not a PDF"})
            expect(save).to_be_disabled()
            file_input.set_input_files({"name":"fictional.pdf","mimeType":"application/pdf","buffer":base.PDF})
            own=page.get_by_label("This is my own resume",exact=False)
            expect(own).not_to_be_checked()
            expect(save).to_be_disabled()
            own.check();expect(save).to_be_enabled()
            assert not EXTRA["created"]
            EXTRA["fail_next"]=True
            with page.expect_response(lambda r:r.url.endswith(PORT) and r.request.method=="POST"):
                save.click()
            expect(page.get_by_role("alert")).to_be_visible()
            expect(save).to_be_enabled()
            assert len(EXTRA["records"])==2
            save.click()
            additional=page.get_by_role("region",name="Additional saved Resumes",exact=True)
            expect(additional.get_by_text(LABEL_NEW,exact=True)).to_be_visible()
            assert len(EXTRA["records"])==3 and len(EXTRA["created"])==2 and EXTRA["created"][0]==EXTRA["created"][1]
            assert base.uploads()==0
            cap_button=additional.get_by_role("button",name="Add to portfolio",exact=True)
            assert not cap_button.count() or cap_button.is_disabled()
            record(portfolio(page))
            base.check(True,"new additional PDF requires validation and own consent; failed create retry uses same operationId, cap3 reached without replacing primary")

            # Confirmed delete targets only selected additional record and preserves all other records.
            delete=additional.get_by_role("button",name="Delete "+LABEL_B,exact=True)
            delete.click()
            expect(page.get_by_role("alertdialog")).to_be_visible()
            page.get_by_role("alertdialog").get_by_role("button",name="Cancel",exact=True).click()
            assert not EXTRA["deleted"]
            delete.click()
            page.locator("dialog .career-confirmation-approve").click()
            expect(additional.get_by_text(LABEL_B,exact=True)).to_have_count(0)
            assert EXTRA["deleted"]==[ID_B]
            for label in (LABEL_A,LABEL_NEW):expect(additional.get_by_text(label,exact=True)).to_be_visible()
            record(portfolio(page))
            assert base.uploads()==0
            base.check(True,"cancelled delete no mutation; confirmed exact selected ID delete preserves primary and other additional records")
        # Account identity change should never retain previous record or score.
        base.STATE["account"]=base.ACCOUNT_B
        area=show(page,origin,"missing");await_document(page,area,False);no_numeric(area)
        if not base.HOSTED:
            additional=page.get_by_role("region",name="Additional saved Resumes",exact=True)
            expect(additional.get_by_text("No additional saved resumes yet.",exact=True)).to_be_visible()
            for label in (LABEL_A,LABEL_NEW):expect(additional.get_by_text(label,exact=True)).to_have_count(0)
        base.check(True,"second synthetic account empty portfolio cannot retain previous account's saved evidence")
        base.STATE["account"]=base.ACCOUNT
        area=show(page,origin,"dense");record(area)
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
        page.wait_for_timeout(350)
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        private(page,origin)
        if os.environ.get("CAREEROS_PORTFOLIO_DARK_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_PORTFOLIO_DARK_PREVIEW"],full_page=False)
        base.check(True,"mobile light/dark simplified overview fits, no external calls, private browser storage or uncaught JavaScript errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume portfolio {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API requests",flush=True)
