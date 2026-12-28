"""Synthetic browser scenarios for contextual Resume review guidance.
Run from frontend: python tests/resumeContextBrowserSmoke.py [--hosted].
Fictional reviewed facts are mocked; backend tests validate actual PDF parsing.
"""
import json, re, sys, urllib.parse
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumePreviewBrowserSmoke as preview

CURRENT="/api/resume-analysis/me"
PREVIEW="/api/resume-analysis/preview"
EXTRA=["degree","institution","education_dates","academic_results","research","lab","thesis","publications","presentations","internships","part_time_work","volunteering","leadership","languages","portfolio","references"]
IDS=list(dict.fromkeys(base.IDS+EXTRA))
STATE={"scenario":"beginner"}
PREVIEWS=[]
JD="Python, JavaScript, LOCAL_ONLY_CONTEXT_JD"
COMPANY="LOCAL_ONLY_CONTEXT_COMPANY"
COMPANY_DESCRIPTION="A fictional study opportunity. LOCAL_ONLY_CONTEXT_DESCRIPTION"
DESCRIPTION="I practiced SQL. I have not used JavaScript. I want to learn React. Python is in the listing. LOCAL_ONLY_CONTEXT_APPLICANT"
BASE_OBSERVED={"usable_text","email","education","degree","institution"}
SCENARIOS={
 "beginner":{"stage":"1st Year","role":"","observed":BASE_OBSERVED|{"coursework","education_dates"},"roleFound":[],"profileFound":[],"profileMissing":[]},
 "final":{"stage":"4th Year","role":"Backend Engineer","observed":BASE_OBSERVED|{"graduation","education_dates","skills","projects","action_wording","internships"},"roleFound":["SQL"],"roleMissing":["Git"],"profileFound":["SQL"],"profileMissing":["Java"]},
 "research":{"stage":"3rd Year","role":"","observed":BASE_OBSERVED|{"coursework","research","lab","thesis","action_wording"},"roleFound":[],"profileFound":[],"profileMissing":[]},
 "unsupported":{"stage":"Final Year","role":"Mechanical Design Engineer","observed":BASE_OBSERVED|{"skills","projects","lab","coursework","action_wording"},"roleFound":[],"profileFound":["AutoCAD"],"profileMissing":[]},
 "unknown":{"stage":"Unknown","role":"","observed":{"usable_text","email"},"roleFound":[],"profileFound":[],"profileMissing":[]},
 "terms":{"stage":"2nd Year","role":"AI/ML Engineer","observed":BASE_OBSERVED|{"skills","projects","action_wording","result_wording","graduation"},"roleFound":["Python","SQL"],"roleMissing":["Git"],"profileFound":["SQL"],"profileMissing":["JavaScript","C"]},
 "negated":{"stage":"2nd Year","role":"AI/ML Engineer","observed":BASE_OBSERVED|{"skills"},"roleFound":["Python"],"roleMissing":["Git"],"profileFound":[],"profileMissing":["JavaScript"]},
 "partial":{"stage":"4th Year","role":"Backend Engineer","observed":BASE_OBSERVED|{"skills"},"roleFound":["SQL"],"roleMissing":["Git"],"profileFound":["SQL"],"profileMissing":["Java"]},
 "scan":{"stage":"3rd Year","role":"Backend Engineer","observed":set(),"roleFound":[],"profileFound":[],"profileMissing":[]},
 "missing":{"stage":"1st Year","role":"","observed":set(),"roleFound":[],"profileFound":[],"profileMissing":[]}
}

def fixture(scenario,role_override=None,stage_override=None,temporary=False):
    x=SCENARIOS[scenario];role=x["role"] if role_override is None else role_override
    stage=x["stage"] if stage_override is None else stage_override
    ready=scenario not in ("scan","missing")
    has_pdf=scenario!="missing"
    statuses={key:"OBSERVED" if key in x["observed"] else "NOT_DETECTED" for key in IDS}
    for key in ("layout","ats"):statuses[key]="NOT_ASSESSED"
    if scenario=="partial":
        # Facts not observed in the extracted subset cannot establish absence.
        statuses={key:status if status=="OBSERVED" else "NOT_ASSESSED" for key,status in statuses.items()}
    if not ready:
        statuses={key:"NOT_ASSESSED" for key in IDS}
        if scenario=="scan":statuses["usable_text"]="NOT_DETECTED"
    legacy_titles={"Contact email":"email","Education heading":"education","Skills heading":"skills","Project or experience heading":"projects","Evidence/action wording":"action_wording"}
    checks=[{"title":title,"found":statuses[key]=="OBSERVED","guidance":"Inspect your actual document."} for title,key in legacy_titles.items()]
    evidence=[]
    for key in IDS:
        status=statuses[key]
        fact="A synthetic text cue was observed; content and achievement are not verified." if status=="OBSERVED" else "No recognized cue in the available text." if status=="NOT_DETECTED" else "The evidence was not assessed."
        if scenario=="negated" and key in ("action_wording","result_wording"):fact="No recognized positive action/result line was detected; wording can be ambiguous or negated."
        if scenario=="partial" and status=="NOT_ASSESSED":fact="A page lacks usable text; absence cannot be established."
        evidence.append({"id":key,"label":key,"status":status,"evidence":fact,"action":"Inspect the actual document and describe only truthful own work."})
    known_role=role in ("Backend Engineer","AI/ML Engineer")
    role_found=x["roleFound"] if known_role else []
    role_missing=x.get("roleMissing",[]) if known_role else []
    profile_found=x["profileFound"];profile_missing=x["profileMissing"]
    # Intentionally return stray private cue in temporary mock; UI must ignore it.
    if temporary:profile_found=["OWN_PROFILE_ONLY_MARKER"];profile_missing=[]
    v={"status":"READY" if ready else "TEXT_UNAVAILABLE" if scenario=="scan" else "RESUME_REQUIRED",
       "message":"Synthetic reviewed evidence" if ready else "No usable text" if has_pdf else "No saved PDF",
       "version":"local-resume-review-v1","targetRole":role,"academicStage":stage,
       "uploadedAt":None if temporary or not has_pdf else "2026-12-24T00:00:00",
       "reviewScore":60 if ready else None,"roleCoverage":25 if ready and known_role else None,
       "profileCoverage":50 if ready and (profile_found or profile_missing) else None,
       "checklist":checks if ready else [],"roleMentions":role_found if ready else [],"roleNotFound":role_missing if ready else [],
       "profileMentions":profile_found if ready else [],"profileNotFound":profile_missing if ready else [],
       "strengths":[],"gaps":[],"summary":"Fictional observed text cues only.","narrative":"Review the actual document.","nextMilestone":"Verify one truthful contribution.",
       "documentEvidence":{"hasPdf":has_pdf,"pageCount":2 if has_pdf else None,
           "pagesWithUsableText":1 if scenario=="partial" else 0 if scenario=="scan" else 2 if has_pdf else None,
           "extractedCharacters":500 if ready else 0 if has_pdf else None,"nonblankLines":10 if ready else 0 if has_pdf else None,
           "actionLineCount":1 if "action_wording" in x["observed"] else 0 if ready else None,
           "possibleResultLineCount":1 if "result_wording" in x["observed"] else 0 if ready else None,
           "repeatedLineCount":0 if ready else None,"checks":evidence}}
    return v

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path.startswith("/api/student-profile/") or u.path=="/api/portfolio/me":
        assert urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))==origin and req.method=="GET"
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        x=SCENARIOS[STATE["scenario"]]
        if u.path.startswith("/api/student-profile/"):
            if STATE["scenario"]=="unknown":
                route.fulfill(status=404,content_type="application/json",body="{}");return
            branch="Mechanical Engineering" if STATE["scenario"]=="unsupported" else "Computer Science and Engineering"
            goal="PREPARE_PLACEMENTS" if STATE["scenario"]=="final" else "HIGHER_STUDIES" if STATE["scenario"]=="research" else "FIND_INTERNSHIP" if STATE["scenario"]=="terms" else "EXPLORE"
            data=dict(base.PROFILE,currentYear=x["stage"],branch=branch,dreamRole=x["role"] or None,exploring=not x["role"],skills=x["profileFound"]+x["profileMissing"],nextGoal=goal)
        else:
            if STATE["scenario"]=="unknown":
                route.fulfill(status=503,content_type="application/json",body="{}");return
            data=[] if STATE["scenario"] in ("beginner","missing","scan") else [
                {"id":"fixture-project","name":"Private synthetic project","status":"COMPLETED","individualContribution":"Synthetic contribution","achievements":"Synthetic observed result"},
                {"id":"fixture-plan","name":"Private synthetic plan","status":"PLANNED"}]
        route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data));return
    if u.path not in (CURRENT,PREVIEW):return base.response(route,origin)
    assert urllib.parse.urlunsplit((u.scheme,u.netloc,"","",""))==origin
    base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
    if u.path==CURRENT:
        fields=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        assert set(fields)<={"targetRole"}
        data=fixture(STATE["scenario"],role_override=fields.get("targetRole",[None])[0])
    else:
        fields=preview.multipart(req);PREVIEWS.append(fields)
        assert req.headers.get("x-csrf-token")=="synthetic-csrf" and fields.get("checkProfileName")=="false"
        data={"review":fixture(STATE["scenario"],fields.get("targetRole",""),fields.get("academicStage","Unknown"),True),"nameCue":"NOT_REQUESTED"}
    route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data))

def visit(page,origin,scenario):
    STATE["scenario"]=scenario
    base.STATE["mode"]="missing" if scenario=="missing" else "scan" if scenario=="scan" else "ready"
    base.visit(page,origin)

def section(page,name):
    return page.get_by_role("heading",name=name,exact=False).locator("xpath=ancestor::section[1]")

def context_section(page):
    card=page.get_by_role("region",name="Context used for this review",exact=True)
    expect(card).to_be_visible()
    return card
def priorities(page):
    card=section(page,"Your next three improvements")
    expect(card).to_be_visible()
    rows=card.locator("ol > li")
    expect(rows).to_have_count(3)
    labels=rows.locator("h3,h4").all_inner_texts()
    assert len(set(labels))==3
    for row in rows.all():
        text=row.inner_text()
        assert re.search(r"Why",text,re.I) and re.search(r"How",text,re.I) and re.search(r"Example",text,re.I),text
        if "[" not in text or "]" not in text:
            assert re.search(r"layout|repeated|duplicate|text order",row.locator("h3,h4").inner_text(),re.I),"Claim-bearing example must remain a truthful placeholder template"
    return labels,card.inner_text()

def application(page,value):
    page.get_by_role("combobox",name="Application type",exact=False).select_option(value)

def open_checklist(page):
    summary=page.get_by_text(re.compile(r"Full document evidence checklist \(\d+ checks\)"),exact=False)
    parent=summary.locator("xpath=ancestor::details[1]")
    if parent.get_attribute("open") is None:summary.click()
    return parent

def open_ats(page):
    panel=page.locator("#resume-ats")
    if panel.get_attribute("open") is None:panel.locator(":scope > summary").click()
    return panel

def no_score(page):
    overview=page.get_by_role("region",name="Document evidence overview")
    text=overview.inner_text()
    return "/ 100" not in text and "100%" not in text and "Not assessed" in text

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))

        if "--tail-only" not in sys.argv:
            visit(page,origin,"beginner")
            stage=section(page,"Academic stage guidance");expect(stage).to_contain_text("First year")
            context_panel=context_section(page)
            expect(context_panel.get_by_text("Saved profile context",exact=False).first).to_be_visible()
            expect(context_panel.get_by_text("Saved portfolio context",exact=False).first).to_be_visible()
            labels,words=priorities(page)
            assert re.search(r"coursework|project|education|contribution",words,re.I)
            assert not any(re.search(r"certification|publication|reference|internship experience|work experience",t,re.I) for t in labels)
            base.check(no_score(page),"first-year beginner gets three doable evidence priorities, no grade or mandatory experience")
            full=open_checklist(page)
            for label in ("Competitions and hackathons","Relevant coursework"):
                expect(full.get_by_text(label,exact=True)).to_be_visible()

            visit(page,origin,"final")
            application(page,"Campus placement / graduate job")
            expect(section(page,"Academic stage guidance")).to_contain_text("Final year")
            labels,words=priorities(page)
            assert re.search(r"result|contribution|test",words,re.I)
            expect(context_section(page)).to_contain_text("2 active project records")
            base.check(no_score(page),"final-year placement context uses actual saved evidence categories and truthful result templates")

            visit(page,origin,"research")
            application(page,"Research internship / fellowship")
            labels,words=priorities(page)
            academic=section(page,"Academic stage guidance").inner_text()
            assert re.search(r"research|experiment|method|limitation",academic+" "+words,re.I)
            assert not any(re.search(r"publication|reference",t,re.I) for t in labels)
            base.check(True,"research CV guidance supports coursework/lab/thesis/methods without demanding publications")
            full=open_checklist(page)
            for label in ("Research", "Publications"):
                expect(full.get_by_text(re.compile(label,re.I),exact=False).first).to_be_visible()

            visit(page,origin,"unsupported")
            expect(page.get_by_text("Mechanical Design Engineer",exact=True).first).to_be_visible()
            expect(page.get_by_text("Role terms not assessed.",exact=False)).to_be_visible()
            expect(context_section(page)).to_contain_text("Mechanical Engineering")
            _,words=priorities(page)
            base.check(no_score(page) and re.search(r"Modeled|mechanical|constraint",words,re.I),"unsupported mechanical role remains generic, with branch-aware placeholder examples not invented technical rubric")

            visit(page,origin,"unknown")
            expect(section(page,"Academic stage guidance")).to_contain_text("Academic year not recorded")
            priorities(page)
            expect(page.get_by_text("No declared profile skill terms",exact=False)).to_be_visible()
            expect(context_section(page)).to_contain_text("Saved profile context is unavailable")
            expect(context_section(page)).to_contain_text("Portfolio context unavailable")
            open_ats(page);page.get_by_label("Job description (optional)").fill("Python")
            unknown_panel=context_section(page)
            expect(unknown_panel).to_contain_text("PDF term not assessed")
            expect(unknown_panel).to_contain_text("No practice declaration")
            assert unknown_panel.get_by_text("Not recorded in saved profile",exact=True).count()==0
            base.check(True,"unknown role/year and unavailable profile/portfolio do not fabricate unrecorded or missing terms")

            visit(page,origin,"terms")
            expect(page.get_by_text("Ambiguous short terms (not assessed)",exact=True)).to_be_visible()
            expect(page.get_by_text("JavaScript",exact=True).first).to_be_visible()
            expect(page.get_by_text("Python",exact=True).first).to_be_visible()
            open_ats(page)
            before=len(base.NETWORK)
            page.get_by_label("Company (optional)").fill(COMPANY)
            page.get_by_label("Company description (optional)").fill(COMPANY_DESCRIPTION)
            page.get_by_label("Anything else to consider? (optional)",exact=False).fill(DESCRIPTION)
            page.get_by_label("Job description (optional)").fill(JD)
            context_panel=context_section(page)
            expect(context_panel.get_by_text("Terms you described as practiced",exact=False).first).to_be_visible()
            expect(context_panel.get_by_text("Other mentioned terms",exact=False).first).to_be_visible()
            expect(context_panel.get_by_text("Negated or uncertain terms",exact=False).first).to_be_visible()
            expect(context_panel).to_contain_text("Detected in PDF")
            expect(context_panel).to_contain_text("Not recorded in saved profile")
            expect(context_panel).to_contain_text("Not detected in PDF")
            expect(context_panel).to_contain_text("Recorded in saved profile")
            term_rows=context_panel.locator("ul > li")
            def term_row(term):
                return term_rows.filter(has=page.get_by_text(term,exact=True))
            expect(term_row("Python")).to_contain_text("Detected in PDF")
            expect(term_row("Python")).to_contain_text("Not recorded in saved profile")
            expect(term_row("JavaScript")).to_contain_text("Not detected in PDF")
            expect(term_row("JavaScript")).to_contain_text("Recorded in saved profile")
            practiced=context_panel.get_by_text("Terms you described as practiced",exact=True).locator("xpath=..")
            other=context_panel.get_by_text("Other mentioned terms",exact=True).locator("xpath=following-sibling::*[1]")
            uncertain=context_panel.get_by_text("Negated or uncertain terms",exact=True).locator("xpath=following-sibling::*[1]")
            expect(practiced).to_contain_text("SQL")
            assert "JavaScript" not in practiced.inner_text() and "React" not in practiced.inner_text()
            expect(other).to_contain_text("Python")
            expect(uncertain).to_contain_text("JavaScript");expect(uncertain).to_contain_text("React")
            page.get_by_role("button",name="Compare known terms",exact=True).click()
            result=page.get_by_role("region",name="Known term comparison")
            expect(result).to_be_visible()
            assert "Python" in result.inner_text() and "JavaScript" in result.inner_text()
            check_text=page.locator("main").inner_text()
            assert re.search(r"not proof|not missing ability|do not prove",check_text,re.I)
            base.check(len(base.NETWORK)==before and base.no_context_leak(),"recorded-but-not-detected and detected-but-not-recorded terms remain separate; description/JD/company context local")
            with page.expect_download() as event:page.get_by_role("button",name="Download Report").click()
            report=event.value.path().read_text()
            assert "LOCAL_ONLY_" not in report and "/ 100" not in report
            base.check(True,"download does not include private applicant/JD/company raw notes or invented score")

            visit(page,origin,"negated")
            page.get_by_label("Anything else to consider? (optional)",exact=False).fill("I have not used Python. I want to learn Git. I completed coursework. LOCAL_ONLY_CONTEXT_NEGATED")
            panel=context_section(page)
            uncertain=panel.get_by_text("Negated or uncertain terms",exact=True).locator("xpath=following-sibling::*[1]")
            expect(uncertain).to_contain_text("Python");expect(uncertain).to_contain_text("Git")
            practiced=panel.get_by_text("Terms you described as practiced",exact=True).locator("xpath=following-sibling::*[1]")
            assert "Python" not in practiced.inner_text() and "Git" not in practiced.inner_text()
            labels,words=priorities(page)
            full=open_checklist(page)
            expect(full.get_by_text("No recognized positive action/result line was detected; wording can be ambiguous or negated.",exact=True).first).to_be_visible()
            base.check(no_score(page) and re.search(r"actual|truthful|personally",words,re.I),"ambiguous or negated text cannot manufacture action/result achievement")

        visit(page,origin,"partial")
        expect(page.get_by_text(re.compile("Some pages have no usable extracted text|Some pages.*text",re.I)).first).to_be_visible()
        full=open_checklist(page)
        expect(full.get_by_text("A page lacks usable text; absence cannot be established.",exact=True).first).to_be_visible()
        assert full.get_by_text("Not assessed",exact=True).count()>0
        priorities(page)
        open_ats(page)
        page.get_by_label("Job description (optional)").fill("Git and Java")
        panel=context_section(page)
        expect(panel).to_contain_text("PDF term not assessed")
        base.check(no_score(page),"partial extraction makes unknown checks/terms unassessed rather than blanket missing")

        visit(page,origin,"scan")
        expect(page.get_by_role("heading",name="We could not read the PDF text")).to_be_visible()
        expect(page.get_by_role("button",name="Download Report")).to_have_count(0)
        visit(page,origin,"missing")
        expect(page.get_by_role("heading",name=base.EMPTY_HEADING)).to_be_visible()
        expect(page.get_by_role("button",name="Download Report")).to_have_count(0)
        base.check(True,"scanned and missing documents never produce document grades or fabricated priorities")

        if not base.HOSTED:
            visit(page,origin,"terms")
            preview.mode(page,"Review another Resume")
            expect(page.get_by_label("Academic stage",exact=False)).to_have_value("Unknown")
            page.get_by_label("Target role",exact=True).select_option("")
            page.get_by_label("Academic stage",exact=False).select_option("1st Year")
            page.get_by_label("Career stage (optional)",exact=False).select_option("Current student")
            page.get_by_label("Branch / field (optional)",exact=False).fill("Civil Engineering")
            page.get_by_label("Applicant description (optional)",exact=False).fill("I completed coursework. I have not done an internship. LOCAL_ONLY_CONTEXT_TEMP")
            application(page,"Research internship / fellowship")
            preview.choose_pdf(page);preview.permission(page).check()
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            expect(section(page,"Academic stage guidance")).to_contain_text("First year")
            priorities(page)
            panel=context_section(page)
            expect(panel).to_contain_text("Civil Engineering")
            assert panel.get_by_text("Saved profile context",exact=False).count()==0 and panel.get_by_text("Saved portfolio context",exact=False).count()==0
            preview.no_own_controls(page)
            assert PREVIEWS[-1].get("academicStage")=="1st Year" and PREVIEWS[-1].get("targetRole")==""
            assert "OWN_PROFILE_ONLY_MARKER" not in page.locator("main").inner_text()
            base.check(True,"temporary review applies manual stage/context only and ignores accidental profile-derived evidence")
            preview.mode(page,"My Resume")
            expect(page.get_by_text("JavaScript",exact=True).first).to_be_visible()
        base.check(base.no_context_leak() and not base.ERRORS and not base.UNEXPECTED,"only expected loopback requests, no private context leaks or uncaught errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume context {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API calls",flush=True)
