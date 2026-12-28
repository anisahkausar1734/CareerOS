"""Synthetic acceptance for scoped Resume checklist score and exclusive evidence accordion.
Run from frontend: python tests/resumeChecklistScoreBrowserSmoke.py [--hosted].
Uses fictional PDF text-observation fixtures, never a real resume or external service.
"""
import json, os, re, sys, urllib.parse
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumePreviewBrowserSmoke as preview
import resumeReviewFlowBrowserSmoke as flow
import resumeResultPresentationBrowserSmoke as presentation

CASE={"name":"dense"}
ORIGINAL_PREVIEW=preview.preview_response
# Case fixtures use exact known text-cue IDs and explicit metric values.
# No grade, role or ability is fabricated by the browser mock.
def evidence_fixture(role=None,case=None):
    case=case or CASE["name"]
    payload=base.fixture(role)
    if case in ("scan","missing","legacy","error","malformed"):return payload
    e=payload["documentEvidence"]
    e.update(pageCount=2,pagesWithUsableText=2,extractedCharacters=1800,nonblankLines=35,actionLineCount=5,possibleResultLineCount=2,repeatedLineCount=0)
    essential={"usable_text","email","education","degree","institution","graduation","education_dates","skills","action_wording"}
    observed=essential|{"projects","result_wording","experience","academic_results","research"}
    if case in ("basic","beginner","final"):
        observed={"usable_text","email","education","degree","skills"}
        e.update(extractedCharacters=800,nonblankLines=15,actionLineCount=0,possibleResultLineCount=0)
    elif case=="sparse":
        e.update(extractedCharacters=20,nonblankLines=2,actionLineCount=0,possibleResultLineCount=0)
    elif case=="partial":e["pagesWithUsableText"]=1
    elif case=="one_missing":observed.remove("email")
    elif case=="optional_missing":observed=essential
    elif case=="no_target":
        payload.update(targetRole="",roleCoverage=None,roleMentions=[],roleNotFound=[])
    elif case=="unassessed":pass
    for item in e["checks"]:
        if item["id"] in ("layout","ats"):status="NOT_ASSESSED"
        elif (case=="unassessed" and item["id"] in ("email","education","degree","skills")) or (case=="education_unknown" and item["id"]=="institution"):status="NOT_ASSESSED"
        else:status="OBSERVED" if item["id"] in observed else "NOT_DETECTED"
        item.update(status=status,evidence="Synthetic observed text cue." if status=="OBSERVED" else ("Synthetic cue not detected." if status=="NOT_DETECTED" else "Synthetic check unavailable."),action="Check the actual fictional document.")
    if case=="beginner":payload["academicStage"]="1st Year"
    elif case=="final":payload["academicStage"]="4th Year"
    elif case=="unknown_stage":payload["academicStage"]="Unknown"
    # Literal reviewed role labels, deliberately independent from structural checks.
    if case!="no_target":
        selected=payload["targetRole"]
        if selected=="AI/ML Engineer":
            found=["Python","Machine Learning","Statistics"]
            missing=["Git"]
        elif case in ("basic","beginner","final"):
            found=["SQL"];missing=["Docker","Git","REST APIs"]
        elif case=="unassessed":
            found=["SQL"];missing=["Docker","Git"]
        elif case=="dense_all":
            found=["SQL","Docker","Git","REST APIs"];missing=[]
        elif case=="conflict":
            found=["SQL","Docker","docker","Git","C","Backend language/runtime (Java/Python/Go/C#/Node.js)"];missing=["Git","Testing","REST APIs"]
        else:
            found=["SQL","Docker"];missing=["Git","REST APIs"]
        payload.update(roleMentions=found,roleNotFound=missing,roleCoverage=99)
    # Own recorded practiced skills are literal evidence arrays separate from
    # role labels; temp preview strips them. Role-only case must not score.
    if case in ("no_target","role_only"):
        payload.update(profileMentions=[],profileNotFound=[],profileCoverage=None)
    else:
        own_found=["SQL","Docker"]
        own_missing=["Git","REST APIs"]
        if case in ("basic","beginner","final"):own_found=["SQL"];own_missing=["Docker","Git","REST APIs"]
        elif case=="unassessed":own_found=["SQL"];own_missing=["Docker","Git"]
        elif case=="dense_all":own_found=["SQL","Docker","Git","REST APIs"];own_missing=[]
        elif case=="conflict":own_found=["SQL","Docker","docker","Git","C"];own_missing=["Git","JavaScript","REST APIs"]
        payload.update(profileMentions=own_found,profileNotFound=own_missing,profileCoverage=99)
    # Legacy payload intentionally contains old inflated score, never a source of new score.
    payload["reviewScore"]=100
    return payload

def temp_fixture(fields):
    result=ORIGINAL_PREVIEW(fields)
    if fields.get("checkProfileName")!="true":
        role=fields.get("targetRole","")
        payload=evidence_fixture(role,"basic")
        payload.update(academicStage=fields.get("academicStage","Unknown"),uploadedAt=None,profileMentions=[],profileNotFound=[])
        result.update(review=payload)
    return result

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path.startswith("/api/student-profile/"):
        assert req.url.startswith(origin)
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        skills=[] if CASE["name"] in ("no_target","role_only") else ["SQL","Docker","Git","REST APIs"]
        if CASE["name"]=="conflict":skills=["SQL","Docker","Git","JavaScript","REST APIs","C"]
        if CASE["name"]=="unassessed":skills=["SQL","Docker","Git"]
        data=dict(base.PROFILE,currentYear=base.STATE["year"],skills=skills)
        route.fulfill(status=200,content_type="application/json",body=json.dumps(data))
        return
    if u.path==preview.CURRENT and CASE["name"] not in ("scan","missing","legacy","error","malformed"):
        assert req.url.startswith(origin)
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        q=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(evidence_fixture(q.get("targetRole",[None])[0])))
        return
    if u.path==preview.PREVIEW:
        preview.preview_response=temp_fixture
    return flow.respond(route,origin)

def go(page,origin,case,path=flow.RESULT):
    CASE["name"]=case
    base.STATE["mode"]=case if case in ("scan","missing","legacy","error","malformed") else "ready"
    if case=="beginner":base.STATE["year"]="1st Year"
    elif case=="final":base.STATE["year"]="4th Year"
    else:base.STATE["year"]="3rd Year"
    flow.visit(page,origin,path)
    heading="Temporary resume review result" if path==flow.TEMP_RESULT else "Temporary resume review" if path==flow.TEMP else "Resume Analysis" if path==flow.FORM else "Resume Review"
    expect(page.get_by_role("heading",name=heading,exact=True)).to_be_visible(timeout=15000)

def no_other_scores(page):
    text=page.locator("main").inner_text()
    assert not re.search(r"(?:ATS score|hiring probability|career readiness|recruiter score|resume quality)\s*[:=]\s*\d|\b\d+%\s*(?:ATS|ready|chance)",text,re.I),text[:300]

def assert_score_privacy(page,origin):
    no_other_scores(page)
    flow.private_state(page,origin)
    assert not base.ERRORS and not base.UNEXPECTED

def score_card(page):
    node=page.get_by_text("Resume checklist score",exact=True).first
    expect(node).to_be_visible(timeout=15000)
    return node.locator("xpath=ancestor::section[1]")

def score(page,found,total,overall_found=None,overall_total=None):
    card=score_card(page)
    percent=round(found*100/total)
    # Final visual ring and bar expose exact semantic denominator, not only pixels.
    contextual=card.get_by_role("meter",name="Contextual term coverage",exact=True)
    expect(contextual).to_have_attribute("aria-valuenow",str(found))
    expect(contextual).to_have_attribute("aria-valuemax",str(total))
    expect(card.locator(".resume-result-dimension").filter(has_text="Contextual term coverage")).to_contain_text(f"· {percent}%")
    overall=card.locator(".resume-result-score-main")
    if overall_found is not None:
        expected=round(overall_found*100/overall_total)
        expect(overall).to_contain_text(f"{expected}%")
        expect(overall).to_contain_text(f"{overall_found} of {overall_total} assessed cues detected")
    else:expect(overall).to_contain_text("Unavailable")
    no_other_scores(page)
    return card

def unavailable(page):
    card=score_card(page)
    expect(card).to_contain_text(re.compile("unavailable|not enough|not assessed",re.I))
    assert not re.search(r"\b\d+\s*(?:%|/\s*100)",card.inner_text())
    expect(card.get_by_role("meter",name="Contextual term coverage",exact=True)).to_have_count(0)
    no_other_scores(page)

def accordion(page):
    panel=presentation.select(page,"Section Review")
    section_buttons=panel.locator("button[aria-expanded][aria-controls]").filter(has_text=re.compile("Education|Skills & contribution|Projects & portfolio|Experience & activities|Research & achievements|Contact & other details|Readability & manual checks"))
    expect(section_buttons).to_have_count(7)
    first,second=section_buttons.nth(0),section_buttons.nth(1)
    # Explicit keyboard activation and one-open semantics.
    first.focus();first.press("Enter")
    expect(first).to_have_attribute("aria-expanded","true")
    expect(second).to_have_attribute("aria-expanded","false")
    second.focus();second.press("Space")
    expect(first).to_have_attribute("aria-expanded","false")
    expect(second).to_have_attribute("aria-expanded","true")
    expect(panel.locator("button[aria-expanded=true]")).to_have_count(1)
    second.press("Space")
    expect(panel.locator("button[aria-expanded=true]")).to_have_count(0)
    tech=panel.get_by_text("Technical review details",exact=True)
    expect(tech).to_be_visible()
    expect(tech.locator("xpath=..")).not_to_have_attribute("open","")
    return panel

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.set_default_navigation_timeout(120000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        if "--tail-only" not in sys.argv:
            go(page,origin,"dense")
            card=score(page,2,4,7,9)
            expect(page.get_by_text("Key highlights",exact=True)).to_be_visible()
            highlights=page.get_by_text("Key highlights",exact=True).locator("xpath=ancestor::section[1]")
            assert "Email" not in highlights.inner_text(),highlights.inner_text()
            assert "Education heading" not in highlights.inner_text()
            assert_score_privacy(page,origin)
            expect(page.get_by_role("button",name=re.compile("^PDF text review")).first).to_contain_text("2 of 2 pages with usable text")
            expect(page.get_by_role("button",name=re.compile("^Education details")).first).to_contain_text("3 of 3 academic cues")
            base.check(True,"actual 2/4 contextual score (50) and 7/9 overall (78), grounded page/education counts, no legacy grade or basic heading highlights")
            if os.environ.get("CAREEROS_SCORE_LIGHT_PREVIEW"):
                page.screenshot(path=os.environ["CAREEROS_SCORE_LIGHT_PREVIEW"],full_page=False)
            if os.environ.get("CAREEROS_SCORE_DESKTOP_DARK_PREVIEW"):
                theme=page.get_by_role("button",name="Dark mode",exact=True)
                theme.click();expect(theme).to_have_attribute("aria-pressed","true")
                page.wait_for_timeout(350)
                page.screenshot(path=os.environ["CAREEROS_SCORE_DESKTOP_DARK_PREVIEW"],full_page=False)
                theme.click();expect(theme).to_have_attribute("aria-pressed","false")
            details=card.get_by_text("How this score is calculated",exact=True)
            expect(details).to_be_visible();details.click()
            for label in ("SQL","Docker","Git","REST APIs"):expect(card.get_by_text(label,exact=True)).to_be_visible()
            expect(card.get_by_text(re.compile("not.*ability|not.*ATS|not.*hiring",re.I)).first).to_be_visible()
            base.check(True,"expanded score exposes exact assessed terms, denominator and limits")
            panel=accordion(page)
            assert_score_privacy(page,origin)
            base.check(True,"keyboard accordion opens one section, collapses previous, closes all; technical raw metrics remain collapsed")
        # Role context and optional listing terms must not invent new observed evidence.
        go(page,origin,"dense",flow.FORM)
        role=page.get_by_label("Target role",exact=True)
        expect(role).to_be_enabled(timeout=15000)
        role.select_option("AI/ML Engineer")
        page.get_by_label("Anything else to consider? (optional)").fill("I practiced Python. LOCAL_ONLY_SCORE_CONTEXT")
        page.locator("#resume-ats > summary").click()
        page.get_by_text("Mark required vs preferred criteria (optional)",exact=True).click()
        page.get_by_label("Required skills or criteria (optional)").fill("Python; Machine Learning; Statistics; Git")
        page.get_by_label("Preferred skills or criteria (optional)").fill("Docker; React")
        page.get_by_role("button",name="Review existing Resume",exact=True).click()
        expect(page).to_have_url(origin+flow.RESULT,timeout=15000)
        card=score(page,3,4,8,9);expect(card).to_contain_text("User-marked required terms");assert_score_privacy(page,origin)
        base.check(True,"explicit changed supported role derives real reviewed-term score from new literal backend facts")
        # Same reviewed labels and PDF despite different academic stages: score stays
        # coverage-only; contextual recommendations remain year-specific.
        go(page,origin,"beginner");score(page,1,4,4,9)
        begin=page.get_by_text(re.compile("First year",re.I)).first
        expect(begin).to_be_visible()
        growth=presentation.select(page,"Improvements & Growth")
        beginning=growth.inner_text()
        go(page,origin,"final");score(page,1,4,4,9)
        expect(page.get_by_text(re.compile("Final year",re.I)).first).to_be_visible()
        growth=presentation.select(page,"Improvements & Growth")
        assert growth.inner_text()!=beginning
        base.check(True,"same beginner/final evidence stays 1/4 contextual coverage; stage guidance differs without changing competence score")
        go(page,origin,"dense_all");score(page,4,4,9,9)
        base.check(True,"4/4 contextual and 9/9 complete assessed checklist may show scoped 100, never resume-quality/ATS grade")
        go(page,origin,"optional_missing");score(page,2,4,7,9)
        go(page,origin,"one_missing");score(page,2,4,6,9)
        go(page,origin,"education_unknown");score(page,2,4)
        go(page,origin,"unknown_stage");score(page,2,4)
        base.check(True,"optional activity absence does not lower score; missing assessed contact cue does, unassessed education/unknown stage suppress overall only")
        go(page,origin,"conflict");score(page,2,4,7,9)
        base.check(True,"duplicate case variants, one-character labels and contradictory found/missing terms excluded")
        for case in ("sparse","partial","unassessed","no_target","role_only","legacy"):
            go(page,origin,case);unavailable(page)
        base.check(True,"score unavailable for sparse, partial, too few assessed, no-target and legacy evidence")
        for case,heading in (("scan","We could not read the PDF text"),("missing","No saved PDF to review")):
            go(page,origin,case)
            expect(page.get_by_role("heading",name=heading,exact=True)).to_be_visible()
            assert not re.search(r"\b\d+\s*(?:%|/\s*100)",page.locator("main").inner_text())
        base.check(True,"scanned and missing PDF cannot fabricate contextual rating")
        if not base.HOSTED:
            start=len(base.NETWORK)
            go(page,origin,"basic",flow.TEMP)
            page.get_by_label("Target role",exact=True).select_option("AI/ML Engineer")
            page.get_by_label("Academic stage",exact=False).select_option("1st Year")
            description=page.get_by_label("Applicant description (optional)")
            description.fill(presentation.NOTE1)
            page.locator("#resume-ats > summary").click()
            page.get_by_text("Mark required vs preferred criteria (optional)",exact=True).click()
            page.get_by_label("Required skills or criteria (optional)").fill("Python; Machine Learning; Statistics; Git")
            preview.choose_pdf(page);preview.permission(page).check()
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            expect(page).to_have_url(origin+flow.TEMP_RESULT,timeout=15000)
            score(page,3,4,6,9)
            growth=presentation.select(page,"Improvements & Growth");first=growth.inner_text()
            page.get_by_role("button",name="Edit review context",exact=True).click()
            expect(page).to_have_url(origin+flow.TEMP)
            description.fill(presentation.NOTE2);preview.permission(page).check()
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            expect(page).to_have_url(origin+flow.TEMP_RESULT,timeout=15000)
            score(page,3,4,6,9)
            growth=presentation.select(page,"Improvements & Growth")
            assert growth.inner_text()!=first
            assert preview.PREVIEWS[-2]==preview.PREVIEWS[-1]
            assert not flow.n_api(preview.CURRENT,start=start) and not flow.n_api("/api/portfolio/me",start=start)
            assert not base.uploads()
            presentation.no_own(page);assert_score_privacy(page,origin)
            page.reload(wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name="Temporary review unavailable",exact=True)).to_be_visible()
            base.check(True,"same temporary PDF and role with changed self-report alters guidance but not literal score; no own data, save or reload leakage")
        else:
            go(page,origin,"dense",flow.TEMP_RESULT)
            expect(page.get_by_role("heading",name="Temporary review unavailable",exact=True)).to_be_visible()
            base.check(not preview.PREVIEWS,"closed hosted temporary result cannot process a PDF")
        go(page,origin,"dense")
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        light=presentation.tab_contrast(page)
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
        page.wait_for_timeout(350)
        dark=presentation.tab_contrast(page)
        for name in presentation.TABS:
            presentation.select(page,name)
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2"),name
        presentation.select(page,"Overview")
        if os.environ.get("CAREEROS_SCORE_DARK_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_SCORE_DARK_PREVIEW"],full_page=False)
        assert_score_privacy(page,origin)
        base.check(True,f"mobile tabs fit with measured light/dark tab contrast {light:.2f}/{dark:.2f}, no outbound/private data leakage")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume checklist score {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API requests",flush=True)
