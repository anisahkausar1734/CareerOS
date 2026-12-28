"""Synthetic loopback acceptance for context-first Resume review and dedicated results.
Run from frontend: python tests/resumeReviewFlowBrowserSmoke.py [--hosted].
All API requests intercepted; fictional fixture bytes only.
"""
import json, re, sys, urllib.parse
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumePreviewBrowserSmoke as preview
import resumeOverviewBrowserSmoke as overview

ROOT="/resume-center"
FORM=ROOT+"?view=details"
TEMP=ROOT+"?view=temporary"
RESULT=ROOT+"?view=result"
TEMP_RESULT=ROOT+"?view=temporary-result"
ROLE="AI/ML Engineer"
STAGE="1st Year"
NOTE="I practiced Python. I built a coursework project. LOCAL_ONLY_REVIEW_NOTE"
COMPANY="LOCAL_ONLY_REVIEW_COMPANY"
LISTING="Python required, Git preferred. LOCAL_ONLY_REVIEW_LISTING"
HOLD=[]
OWN_REVIEW={"hold":False}

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path==preview.CURRENT and OWN_REVIEW["hold"]:
        assert req.url.startswith(origin)
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        params=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        HOLD.append((route,base.fixture(params.get("targetRole",[None])[0])))
        return
    return overview.respond(route,origin)

def private_state(page,origin):
    row=page.evaluate("""()=>({url:location.href,local:Object.entries(localStorage),session:Object.entries(sessionStorage),history:history.state})""")
    serial=json.dumps(row)
    # Theme and scroll UI state permitted; private content/document not permitted.
    assert "LOCAL_ONLY_" not in serial, row
    assert "%PDF-" not in serial and "synthetic.pdf" not in serial, "PDF persisted in browser state"
    assert page.url.startswith(origin)
    assert base.no_context_leak()

def no_score(page):
    text=page.locator("main").inner_text()
    assert not re.search(r"\b\d+\s*/\s*100|\b\d+%\s*(?:ATS|match|ready|chance)|(?:hiring probability|ATS score)\s*[:=]\s*\d",text,re.I),text[:300]

def n_api(path,method=None,start=0):
    return sum(p==path and (method is None or m==method) for m,p,_,_ in base.NETWORK[start:])

def visit(page,origin,path,mode=None):
    if mode is not None:base.STATE["mode"]=mode
    page.goto(origin+path,wait_until="domcontentloaded")

def form_order(page):
    # The target/select and optional applicant context must be visible before the file chooser.
    role=page.get_by_label("Target role",exact=True)
    expect(role).to_be_visible()
    chooser=page.get_by_role("region",name="PDF upload area")
    expect(chooser).to_be_visible()
    assert role.evaluate("(node)=>Boolean(node.compareDocumentPosition(document.querySelector('input[type=file]')) & Node.DOCUMENT_POSITION_FOLLOWING)")
    return role

def result_tab(page,title):
    control=page.get_by_role("tab",name=title,exact=True)
    expect(control).to_be_visible(timeout=15000)
    control.click()
    expect(control).to_have_attribute("aria-selected","true")

def current_gate(page):
    for title in ("Download PDF","Delete PDF"):
        expect(page.get_by_role("button",name=title,exact=True)).to_have_count(0)

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        dialogs=[];choosers=[]
        def dialog(d):
            dialogs.append(d.message)
            if base.STATE["cancelDialog"]:d.dismiss()
            else:d.accept()
        page.on("dialog",dialog)
        page.on("filechooser",lambda chooser:choosers.append(True))
        if "--tail-only" not in sys.argv:
            # Overview -> context-first workflow; no automatic picker or mutation.
            visit(page,origin,ROOT,"ready")
            expect(page.get_by_role("heading",name=overview.HERO,exact=True)).to_be_visible(timeout=15000)
            no_score(page)
            overview.nav(page,"My Resume").click()
            expect(page).to_have_url(origin+FORM)
            role=page.get_by_label("Target role",exact=True)
            expect(role).to_be_visible(timeout=15000)
            base.check(base.uploads()==0 and not preview.PREVIEWS and not choosers,"overview opens context workflow without review upload or picker")
            if not base.HOSTED:
                role=form_order(page)
            # Manual context is entered before explicit review, never leaked as API payload.
            expect(role).to_be_enabled()
            start=len(base.NETWORK)
            role.select_option(ROLE)
            page.get_by_label("Anything else to consider? (optional)").fill(NOTE)
            page.get_by_label("Company (optional)").fill(COMPANY)
            if page.locator("#resume-ats").count() and page.locator("#resume-ats").get_attribute("open") is None:
                page.locator("#resume-ats > summary").click()
            jd=page.get_by_label("Job description (optional)")
            expect(jd).to_be_visible();jd.fill(LISTING)
            if not base.HOSTED:
                assert jd.evaluate("(node)=>Boolean(node.compareDocumentPosition(document.querySelector('input[type=file]')) & Node.DOCUMENT_POSITION_FOLLOWING)")
            assert n_api(preview.CURRENT,"POST",start)==0 and n_api(preview.PREVIEW,"POST",start)==0
            assert base.no_context_leak()
            base.check(True,"context fields including optional listing precede file selection and do not submit automatically")
            review=page.get_by_role("button",name="Review existing Resume",exact=True)
            if review.count() and review.is_enabled():
                review.focus();review.press("Enter")
                expect(page).to_have_url(origin+RESULT,timeout=15000)
                expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible(timeout=15000)
                result_tab(page,"ATS & Role")
                expect(page.get_by_text("Reviewed role labels · "+ROLE,exact=True)).to_be_visible()
                assert not page.get_by_label("Target role",exact=True).count()
                assert not page.locator("input[type=file]").count()
                assert base.uploads()==0
                assert any(path==preview.CURRENT and method in ("GET","POST") and urllib.parse.parse_qs(q).get("targetRole")==[ROLE] for method,path,q,_ in base.NETWORK[start:])
                no_score(page);private_state(page,origin)
                result_tab(page,"Section Review")
                technical=page.get_by_text("Technical review details",exact=True)
                expect(technical).to_be_visible()
                expect(technical.locator("xpath=..")).not_to_have_attribute("open","")
                technical.click()
                expect(technical.locator("xpath=..")).to_have_attribute("open","")
                no_score(page)
                base.check(True,"explicit existing PDF review opens separate result with selected role, no re-upload, collapsed technical counts and no grade")
                edit=page.get_by_role("button",name="Edit review context",exact=True)
                expect(edit).to_be_visible();edit.click()
                expect(page).to_have_url(origin+FORM)
                expect(page.get_by_label("Target role",exact=True)).to_have_value(ROLE)
                expect(page.get_by_label("Anything else to consider? (optional)")).to_have_value(NOTE)
                expect(page.get_by_label("Company (optional)")).to_have_value(COMPANY)
                private_state(page,origin)
                base.check(True,"edit review context restores prior form in memory without private URL/storage")
                # Switching role requires explicit review and stale forward entries cannot show old context.
                page.get_by_label("Target role",exact=True).select_option("Backend Engineer")
                before=len(base.NETWORK)
                page.get_by_role("button",name="Review existing Resume",exact=True).click()
                expect(page).to_have_url(origin+RESULT,timeout=15000)
                result_tab(page,"ATS & Role")
                expect(page.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible()
                assert any(path==preview.CURRENT and urllib.parse.parse_qs(q).get("targetRole")==["Backend Engineer"] for _,path,q,_ in base.NETWORK[before:])
                page.reload(wait_until="domcontentloaded")
                result_tab(page,"ATS & Role")
                expect(page.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible(timeout=15000)
                private_state(page,origin)
                base.check(True,"changed context requires explicit review; reload only restores saved evidence without optional private context")
            elif base.HOSTED:
                base.check(not page.locator("input[type=file]").count() and base.uploads()==0,"closed hosted mode does not offer stored PDF reprocessing")
            else:
                raise AssertionError("Missing explicit saved PDF review CTA")
            if not base.HOSTED:
                visit(page,origin,FORM,"missing")
                role=form_order(page);role.select_option(ROLE)
                page.get_by_label("Anything else to consider? (optional)").fill(NOTE)
                prior=len(base.NETWORK)
                base.drop_files(page,[dict(preview.PDF,content="invalid PDF")])
                expect(page.get_by_role("button",name="Upload PDF",exact=True)).to_be_disabled()
                preview.choose_pdf(page)
                upload=page.get_by_role("button",name="Upload PDF",exact=True)
                expect(upload).to_be_disabled()
                preview.STATE["nameCue"]="UNCERTAIN"
                with page.expect_response(lambda r:r.url.endswith(preview.PREVIEW)):
                    page.get_by_role("button",name="Check name against my profile",exact=True).click()
                expect(page.get_by_label("This is my own resume",exact=False)).to_be_visible()
                assert preview.PREVIEWS[-1].get("checkProfileName")=="true"
                affirm=preview.check_own(page);affirm.check()
                expect(upload).to_be_enabled()
                assert n_api(preview.UPLOAD,"POST",prior)==0
                base.STATE["cancelDialog"]=True;upload.click();base.STATE["cancelDialog"]=False
                assert n_api(preview.UPLOAD,"POST",prior)==0
                upload.click()
                expect(page).to_have_url(origin+RESULT,timeout=15000)
                result_tab(page,"ATS & Role")
                expect(page.get_by_text("Reviewed role labels · "+ROLE,exact=True)).to_be_visible()
                assert n_api(preview.UPLOAD,"POST",prior)==1
                assert any(m=="GET" and path==preview.CURRENT and urllib.parse.parse_qs(q).get("targetRole")==[ROLE] for m,path,q,_ in base.NETWORK[prior:])
                base.check(base.no_context_leak(),"invalid file blocked, uncertain name cue does not block manual assertion, cancel performs no save, one upload followed by selected-role review result")
            if not base.HOSTED:
                # Busy and unavailable temporary processing must not navigate to fabricated results.
                visit(page,origin,TEMP)
                expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible()
                preview.choose_pdf(page);preview.permission(page).check()
                preview.STATE["status"]=429
                page.get_by_role("button",name="Review temporarily",exact=True).click()
                expect(page.get_by_role("alert")).to_contain_text(re.compile("busy|limit|try",re.I))
                expect(page).to_have_url(origin+TEMP)
                preview.STATE["status"]=200;preview.STATE["scan"]=True
                page.get_by_role("button",name="Review temporarily",exact=True).click()
                expect(page).to_have_url(origin+TEMP_RESULT,timeout=15000)
                expect(page.get_by_role("heading",name="We could not read the PDF text",exact=True)).to_be_visible()
                preview.STATE["scan"]=False
                current_gate(page);no_score(page);private_state(page,origin)
                base.check(True,"temporary rate-limited review remains form, then scanned result is honest and unsaved")
            if base.HOSTED:
                visit(page,origin,RESULT,"ready")
                expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible(timeout=15000)
                result_tab(page,"ATS & Role")
                expect(page.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible()
                assert not page.locator("input[type=file]").count()
                current_gate(page);no_score(page)
                base.check(True,"hosted direct saved result shows read-only evidence and no private PDF management")
        # Legacy ATS route opens context form; temporary stays independent.
        visit(page,origin,"/ats","ready")
        expect(page).to_have_url(origin+ROOT+"?tab=ats",timeout=15000)
        expect(page.get_by_label("Job description (optional)")).to_be_visible(timeout=15000)
        base.check(True,"legacy ATS deep link opens context listing field")
        # Allow legacy form's independent read requests to settle before zero-own-call measurement.
        expect(page.get_by_role("button",name="Review existing Resume",exact=True)).to_be_enabled()
        page.wait_for_load_state("networkidle")
        prior=len(base.NETWORK);old_uploads=base.uploads();old_previews=len(preview.PREVIEWS)
        visit(page,origin,TEMP+"&tab=ats")
        expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible(timeout=15000)
        if not base.HOSTED:
            role=form_order(page)
            stage=page.get_by_label("Academic stage",exact=False)
            expect(stage).to_have_value("Unknown");expect(role).to_have_value("")
            role.select_option(ROLE);stage.select_option(STAGE)
            page.get_by_label("Applicant description (optional)").fill(NOTE)
            preview.choose_pdf(page)
            action=page.get_by_role("button",name="Review temporarily",exact=True)
            expect(action).to_be_disabled()
            preview.permission(page).check()
            expect(action).to_be_enabled()
            assert len(preview.PREVIEWS)==old_previews
            action.click()
            expect(page).to_have_url(origin+TEMP_RESULT,timeout=15000)
            expect(page.get_by_role("heading",name="Temporary resume review result",exact=True)).to_be_visible(timeout=15000)
            result_tab(page,"ATS & Role")
            expect(page.get_by_text("Reviewed role labels · "+ROLE,exact=True)).to_be_visible()
            assert preview.PREVIEWS[-1].get("targetRole")==ROLE and preview.PREVIEWS[-1].get("academicStage")==STAGE
            assert preview.PREVIEWS[-1].get("checkProfileName","false")=="false"
            assert not page.locator("input[type=file]").count() and not page.get_by_label("Target role",exact=True).count()
            assert base.uploads()==old_uploads and not n_api(preview.CURRENT,start=prior) and not n_api("/api/portfolio/me",start=prior),[(m,p) for m,p,_,_ in base.NETWORK[prior:]]
            current_gate(page);no_score(page);private_state(page,origin)
            base.check(True,"temporary context and explicit permission submit once, dedicated result has neutral manual role/stage and no saved ownership calls")
            page.reload(wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name="Temporary review unavailable",exact=True)).to_be_visible(timeout=15000)
            expect(page.get_by_text("Reviewed role labels · "+ROLE,exact=True)).to_have_count(0)
            private_state(page,origin)
            assert base.uploads()==old_uploads and len(preview.PREVIEWS)==old_previews+1
            base.check(True,"temporary result reload cannot recreate or auto-submit a review")
            # Real delayed response must not resurrect an abandoned temporary mode.
            visit(page,origin,TEMP)
            expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible()
            preview.choose_pdf(page);preview.permission(page).check()
            preview.STATE["hold"]=True
            held_count=len(preview.HELD)
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            page.wait_for_function("() => document.body.innerText.includes('Reviewing temporarily')",timeout=10000)
            # Wait for mock interception without trying to finish it.
            for _ in range(20):
                if len(preview.HELD)>held_count:break
                page.wait_for_timeout(100)
            assert len(preview.HELD)>held_count
            overview.nav(page,"My Resume").click()
            expect(page).to_have_url(origin+FORM,timeout=15000)
            preview.STATE["hold"]=False
            held,payload=preview.HELD.pop()
            try:held.fulfill(status=200,content_type="application/json",body=json.dumps(payload))
            except Exception:pass
            page.wait_for_timeout(350)
            expect(page).to_have_url(origin+FORM)
            assert page.get_by_role("heading",name="Temporary resume review result",exact=True).count()==0
            base.check(base.uploads()==old_uploads,"abandoned in-flight temporary response cannot reopen or save review")
        else:
            expect(page.locator("input[type=file]")).to_have_count(0)
            assert len(preview.PREVIEWS)==old_previews and base.uploads()==old_uploads
            base.check(True,"hosted temporary review remains closed")
        visit(page,origin,ROOT,"ready")
        expect(page.get_by_role("heading",name=overview.HERO,exact=True)).to_be_visible(timeout=15000)
        portfolio=page.get_by_role("region",name="Resume Portfolio",exact=True)
        expect(portfolio.get_by_text("Current Resume PDF",exact=True)).to_be_visible(timeout=15000)
        portfolio.get_by_role("button",name="Open feedback",exact=True).click()
        expect(page).to_have_url(origin+RESULT)
        result_tab(page,"ATS & Role")
        expect(page.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible()
        overview.nav(page,"Overview").click()
        expect(page).to_have_url(origin+ROOT)
        base.check(True,"temporary route cannot contaminate saved overview or profile role")
        page.set_viewport_size({"width":390,"height":844})
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        private_state(page,origin)
        base.check(not base.UNEXPECTED and not base.ERRORS,"mobile dark fits, no external requests or uncaught JavaScript errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume review flow {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API calls",flush=True)
