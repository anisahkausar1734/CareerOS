"""Synthetic browser acceptance for explicit own vs temporary resume review.
Run from frontend: python tests/resumePreviewBrowserSmoke.py [--hosted].
All PDF bytes and responses fictional; no actual backend/database/provider.
"""
import json, re, urllib.parse
from email import policy
from email.parser import BytesParser
from playwright.sync_api import sync_playwright, expect, Error
import resumeCenterBrowserSmoke as base

PREVIEW="/api/resume-analysis/preview"
CURRENT="/api/resume-analysis/me"
UPLOAD="/api/resumes/upload"
PREVIEWS=[]
HELD=[]
STATE={"nameCue":"LIKELY_MATCH","hold":False,"scan":False,"status":200}
PDF={"name":"synthetic-review.pdf","type":"application/pdf","content":base.PDF.decode()}
COMPANY="LOCAL_ONLY_TEMP_COMPANY"
DESCRIPTION="LOCAL_ONLY_TEMP_DESCRIPTION"
JD="Python, Git, LOCAL_ONLY_TEMP_JD"

def multipart(req):
    # Decode only synthetic fixtures; no logging or persistence of PDF contents.
    mime=req.headers.get("content-type","")
    assert mime.startswith("multipart/form-data;")
    parsed=BytesParser(policy=policy.default).parsebytes(
        b"Content-Type: "+mime.encode()+b"\r\nMIME-Version: 1.0\r\n\r\n"+(req.post_data_buffer or b""))
    assert parsed.is_multipart()
    fields={};file_seen=False
    for part in parsed.iter_parts():
        key=part.get_param("name",header="content-disposition")
        assert key not in fields and not (key=="file" and file_seen)
        if key=="file":
            assert part.get_content_type()=="application/pdf"
            assert part.get_filename()=="resume.pdf","Preview should not send the original identifying filename"
            assert part.get_payload(decode=True).startswith(b"%PDF-")
            file_seen=True
        else:
            fields[key]=part.get_payload(decode=True).decode("utf-8")
    assert file_seen and set(fields)<={"targetRole","academicStage","checkProfileName"},fields
    assert "LOCAL_ONLY_" not in str(fields)
    return fields

def preview_response(fields):
    own=fields.get("checkProfileName","false")=="true"
    role=fields.get("targetRole","")
    result=base.fixture(role)
    result.update(targetRole=role,academicStage=fields.get("academicStage") or "Unknown",
        uploadedAt=None,roleCoverage=25 if role else None,
        roleMentions=["Python"] if role else [],roleNotFound=["Git"] if role else [],
        profileMentions=[] if own else ["JavaScript"],profileNotFound=[],profileCoverage=None)
    # Deliberately include an accidental profile term in the mock response to exercise UI sanitization.
    if STATE["scan"]:
        result.update(status="TEXT_UNAVAILABLE",roleCoverage=None,roleMentions=[],roleNotFound=[],profileMentions=[],profileNotFound=[])
    result["documentEvidence"]=dict(result["documentEvidence"],hasPdf=True)
    return {"review":result,"nameCue":STATE["nameCue"] if own else "NOT_REQUESTED"}

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path!=PREVIEW:return base.response(route,origin)
    assert urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))==origin
    assert req.method=="POST" and not u.query
    assert req.headers.get("x-csrf-token")=="synthetic-csrf"
    fields=multipart(req)
    PREVIEWS.append(fields)
    base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
    if STATE["hold"]:
        HELD.append((route,preview_response(fields)))
        return
    route.fulfill(status=STATE["status"],content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(preview_response(fields) if STATE["status"]==200 else {}))

def mode(page,name):
    button=page.get_by_role("button",name=name,exact=True)
    button.click()
    expect(button).to_have_attribute("aria-pressed","true")

def no_own_controls(page):
    for title in ("Download PDF","Delete PDF","Upload PDF","Replace PDF","Download Report","Reanalyze Resume"):
        expect(page.get_by_role("button",name=title,exact=True)).to_have_count(0)

def choose_pdf(page):
    page.locator("input[type=file]").set_input_files({"name":"synthetic.pdf","mimeType":"application/pdf","buffer":base.PDF})

def check_own(page):
    box=page.get_by_label("This is my own resume",exact=False)
    expect(box).to_be_visible();expect(box).not_to_be_checked()
    return box

def permission(page):
    box=page.get_by_label("I have permission to review this document",exact=False)
    expect(box).to_be_visible()
    return box

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.on("pageerror",lambda error:base.ERRORS.append(str(error)))
        dialogs=[]
        def on_dialog(dialog):
            dialogs.append(dialog.message)
            if base.STATE["cancelDialog"]:dialog.dismiss()
            else:dialog.accept()
        page.on("dialog",on_dialog)
        base.visit(page,origin,"ready")
        expect(page.get_by_role("button",name="My Resume",exact=True)).to_have_attribute("aria-pressed","true")
        another=page.get_by_role("button",name="Review another Resume",exact=True)
        if base.HOSTED:
            assert page.locator("input[type=file]").count()==0
            if another.is_enabled():
                mode(page,"Review another Resume")
                expect(page.get_by_role("heading",name="Temporary resume review",exact=False)).to_be_visible()
                assert page.locator("input[type=file]").count()==0
                candidates=page.get_by_role("button",name="Review temporarily",exact=True)
                assert not candidates.count() or candidates.is_disabled()
            base.check(not PREVIEWS and base.uploads()==0 and not base.UNEXPECTED and not base.ERRORS,"hosted closed pilot exposes no PDF preview/upload action")
            browser.close();return

        expect(page.get_by_role("button",name="Download PDF",exact=True)).to_be_enabled()
        # Own context fetches are expected before switching; temporary mode itself must not recreate these requests.
        expect(page.get_by_text("Saved portfolio context",exact=False).first).to_be_visible()
        old_uploads=base.uploads();temp_start=len(base.NETWORK)
        mode(page,"Review another Resume")
        expect(page.get_by_role("heading",name="Temporary resume review",exact=False)).to_be_visible()
        no_own_controls(page)
        role=page.get_by_label("Target role",exact=True);stage=page.get_by_label("Academic stage",exact=False)
        expect(stage).to_have_value("Unknown")
        assert role.input_value() in ("","GENERAL"),role.input_value()
        role.select_option("AI/ML Engineer");stage.select_option("1st Year")
        base.check(not PREVIEWS and base.uploads()==old_uploads,"temporary defaults are neutral, manual role/stage changes do not upload or use saved profile")

        base.drop_files(page,[PDF,PDF])
        expect(page.get_by_role("button",name="Review temporarily",exact=True)).to_be_disabled()
        base.drop_files(page,[dict(PDF,content="not a PDF")])
        expect(page.get_by_role("button",name="Review temporarily",exact=True)).to_be_disabled()
        base.check(not PREVIEWS and base.uploads()==old_uploads,"temporary invalid and multiple drop cannot submit")
        base.drop_files(page,[PDF])
        consent=permission(page);expect(consent).not_to_be_checked()
        review_button=page.get_by_role("button",name="Review temporarily",exact=True)
        expect(review_button).to_be_disabled()
        consent.check();expect(review_button).to_be_enabled()
        base.check(not PREVIEWS,"selection and permission alone do not submit PDF")

        # Optional context and listing remain browser-only even across preview.
        page.get_by_label("Company (optional)").fill(COMPANY)
        page.get_by_label("Company description (optional)").fill(DESCRIPTION)
        ats=page.locator("#resume-ats")
        if not ats.get_attribute("open"):ats.locator(":scope > summary").click()
        page.get_by_label("Job description (optional)").fill(JD)
        review_button.click()
        expect(page.get_by_text("First year",exact=True)).to_be_visible()
        expect(page.get_by_text("Reviewed role labels · AI/ML Engineer",exact=True)).to_be_visible()
        assert len(PREVIEWS)==1 and PREVIEWS[-1].get("targetRole")=="AI/ML Engineer"
        assert PREVIEWS[-1].get("academicStage")=="1st Year" and PREVIEWS[-1].get("checkProfileName","false")=="false"
        assert base.uploads()==old_uploads and base.STATE["mode"]=="ready"
        no_own_controls(page)
        base.check("JavaScript" not in page.locator("main").inner_text() and base.no_context_leak(),"temporary review uses only explicit manual context, excludes own profile evidence, and leaves saved PDF untouched")
        compare=page.get_by_role("button",name="Compare known terms",exact=True)
        if not compare.is_visible():ats.locator(":scope > summary").click()
        expect(compare).to_be_enabled();compare.click()
        result=page.get_by_role("region",name="Known term comparison")
        expect(result).to_be_visible()
        assert "Python" in result.inner_text() and "Git" in result.inner_text() and "JavaScript" not in result.inner_text()
        base.check(base.no_context_leak(),"temporary JD known-term comparison is browser-only and excludes own profile")

        page.get_by_role("button",name=re.compile("Clear .*review",re.I)).click()
        expect(page.get_by_text("Reviewed role labels · AI/ML Engineer",exact=True)).to_have_count(0)
        base.check(len(PREVIEWS)==1 and base.uploads()==old_uploads,"clearing temporary evidence creates no saved record")
        expect(role).to_have_value("");expect(stage).to_have_value("Unknown")
        expect(page.get_by_label("Company (optional)")).to_have_value("")
        # General scan and busy responses stay within temporary mode.
        choose_pdf(page);permission(page).check()
        STATE["status"]=429;review_button.click()
        expect(page.get_by_role("alert")).to_contain_text("busy")
        STATE["status"]=200;STATE["scan"]=True;review_button.click()
        expect(page.get_by_role("heading",name="We could not read the PDF text",exact=True)).to_be_visible()
        no_own_controls(page)
        assert PREVIEWS[-1].get("targetRole")=="" and PREVIEWS[-1].get("academicStage")=="Unknown"
        STATE["scan"]=False
        base.check(len(PREVIEWS)==3 and base.uploads()==old_uploads,"general preview with no role/stage handles busy and scanned PDFs without saving")
        page.get_by_role("button",name="Clear temporary review").click()
        assert not any(path==CURRENT or path.startswith(("/api/resumes/","/api/portfolio","/api/projects","/api/project-evidence")) for _,path,_,_ in base.NETWORK[temp_start:])
        base.check(True,"temporary mode does not fetch or mutate saved resume/portfolio records")
        mode(page,"My Resume")
        expect(page.get_by_role("button",name="Download PDF",exact=True)).to_be_enabled()
        expect(page.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible()
        base.check("JavaScript" in page.locator("main").inner_text(),"returning to My Resume restores original private evidence")

        choose_pdf(page);owner=check_own(page)
        replace=page.get_by_role("button",name="Replace PDF",exact=True)
        expect(replace).to_be_disabled()
        name_check=page.get_by_role("button",name="Check name against my profile",exact=True)
        expect(name_check).to_be_enabled()
        name_check.click()
        expect(page.get_by_text(re.compile("may contain a name matching your profile",re.I))).to_be_visible()
        assert PREVIEWS[-1].get("checkProfileName")=="true" and len(PREVIEWS)==4
        expect(owner).not_to_be_checked();expect(replace).to_be_disabled()
        base.check(base.uploads()==old_uploads,"tentative matching cue requires explicit request and never enables saving by itself")
        # New selection resets prior cue and ownership assertion.
        owner.check();expect(replace).to_be_enabled()
        page.locator("input[type=file]").set_input_files({"name":"bad.pdf","mimeType":"application/pdf","buffer":b"not PDF"})
        expect(replace).to_be_disabled()
        expect(page.get_by_text(re.compile("may contain a name matching your profile",re.I))).to_have_count(0)
        choose_pdf(page);owner=check_own(page)
        STATE["nameCue"]="NO_MATCH";name_check.click()
        expect(page.get_by_text(re.compile("did not show a likely name match",re.I))).to_be_visible()
        expect(replace).to_be_disabled()
        owner.check();expect(replace).to_be_enabled();owner.uncheck()
        base.check(len(PREVIEWS)==5 and base.uploads()==old_uploads,"changed file clears name/ownership; mismatched cue is tentative, allows deliberate confirmation and never auto-saves")

        # Moving a selected document into temporary review must not itself POST.
        page.get_by_role("button",name="Review this file temporarily",exact=True).click()
        expect(another).to_have_attribute("aria-pressed","true")
        expect(permission(page)).not_to_be_checked()
        expect(review_button).to_be_disabled()
        base.check(len(PREVIEWS)==5 and base.uploads()==old_uploads,"explicit transfer to temporary mode does not upload or bypass permission")
        # The selected file moved to temporary mode and user now explicitly opts in.
        # Hold synthetic response, switch to My Resume, then release the old response.
        permission(page).check();STATE["hold"]=True;review_button.click()
        expect(page.get_by_text("Reviewing selected PDF temporarily…",exact=True)).to_be_visible()
        for _ in range(20):
            if HELD:break
            page.wait_for_timeout(50)
        assert len(HELD)==1,"Synthetic preview did not reach mock"
        mode(page,"My Resume");STATE["hold"]=False
        held,data=HELD.pop()
        try:held.fulfill(status=200,content_type="application/json",body=json.dumps(data))
        except Error:pass # the real app may already have canceled the browser request
        expect(page.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible()
        expect(page.get_by_role("heading",name="Temporary feedback is available",exact=True)).to_have_count(0)
        base.check(len(PREVIEWS)==6 and base.uploads()==old_uploads,"in-flight temporary response is discarded when switching to saved resume")
        choose_pdf(page);owner=check_own(page)
        STATE["nameCue"]="UNCERTAIN";name_check.click()
        expect(page.get_by_text(re.compile("A reliable name comparison could not be made",re.I))).to_be_visible()
        expect(owner).not_to_be_checked();expect(replace).to_be_disabled()
        base.check(len(PREVIEWS)==7 and base.uploads()==old_uploads,"uncertain name clue does not block student's later deliberate ownership assertion")
        owner.check();expect(replace).to_be_enabled()
        base.STATE["cancelDialog"]=True;replace.click();base.STATE["cancelDialog"]=False
        assert dialogs and base.uploads()==old_uploads
        replace.click()
        expect(page.get_by_text("Resume uploaded. Your review has been refreshed.",exact=True)).to_be_visible()
        base.check(base.uploads()==old_uploads+1 and len(PREVIEWS)==7,"only explicit checked ownership and accepted confirmation writes own PDF; no automatic preview/save")

        # A fresh different signed-in session should not inherit either mode's memory.
        mode(page,"Review another Resume")
        page.get_by_label("Company (optional)").fill(COMPANY)
        page.get_by_label("Company description (optional)").fill(DESCRIPTION)
        assert "LOCAL_ONLY_" not in page.evaluate("JSON.stringify(localStorage)+JSON.stringify(sessionStorage)")
        base.STATE["account"]=base.ACCOUNT_B
        base.visit(page,origin,"missing")
        expect(page.get_by_role("button",name="My Resume",exact=True)).to_have_attribute("aria-pressed","true")
        mode(page,"Review another Resume")
        expect(page.get_by_label("Company (optional)")).to_have_value("")
        expect(page.get_by_label("Company description (optional)")).to_have_value("")
        base.check(base.no_context_leak() and not base.UNEXPECTED and not base.ERRORS,"fresh account/mode state clears private context; no external requests or JavaScript errors")
        assert not any(m in ("PUT","POST") and path.startswith("/api/student-profile") for m,path,_,_ in base.NETWORK)
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume preview {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API requests",flush=True)
