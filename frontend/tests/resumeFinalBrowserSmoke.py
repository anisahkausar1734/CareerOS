"""Synthetic browser checks for final Resume Center evidence-grounded recommendations.
Run from frontend: python tests/resumeFinalBrowserSmoke.py [--hosted].
Fictional mocked facts and links only; never contact a provider or real account.
"""
import json, re, sys, urllib.parse
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumeContextBrowserSmoke as ctx
import resumePreviewBrowserSmoke as preview

PROJECTS=[
    {"id":"fixture-complete","projectName":"Fictional Completed Coursework","name":"Fictional Completed Coursework","title":"Fictional Completed Coursework","status":"COMPLETED","techStack":["Java","SQL"],"individualContribution":"PRIVATE_PROJECT_CONTRIBUTION_FIXTURE","achievements":"PRIVATE_PROJECT_OUTCOME_FIXTURE"},
    {"id":"fixture-planned","projectName":"Fictional Planned Coursework","name":"Fictional Planned Coursework","title":"Fictional Planned Coursework","status":"PLANNED","individualContribution":"","achievements":""},
    {"id":"fixture-archived","projectName":"Fictional Archived Work","name":"Fictional Archived Work","title":"Fictional Archived Work","status":"ARCHIVED","individualContribution":"","achievements":""}
]
JD="Python, SQL, Git, JavaScript. LOCAL_ONLY_FINAL_LISTING"
DESCRIPTION="I practiced SQL. I have not used JavaScript. I have not completed a project. LOCAL_ONLY_FINAL_APPLICANT"
ctx.SCENARIOS["neutral"]={"stage":"Unknown","role":"Museum Curator","observed":ctx.BASE_OBSERVED|{"skills"},"roleFound":[],"profileFound":[],"profileMissing":[]}
ctx.SCENARIOS["links"]={"stage":"3rd Year","role":"","observed":ctx.BASE_OBSERVED|{"projects","portfolio","link"},"roleFound":[],"profileFound":[],"profileMissing":[]}

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path=="/api/portfolio/me":
        assert req.method=="GET" and req.url.startswith(origin)
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        data=[] if ctx.STATE["scenario"] in ("beginner","unknown","scan","missing") else PROJECTS
        route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data));return
    if u.path.startswith("/api/student-profile/") and ctx.STATE["scenario"]=="neutral":
        assert req.method=="GET"
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps(dict(base.PROFILE,currentYear="Unknown",branch="",degree="",dreamRole="Museum Curator",exploring=False,skills=[])));return
    if u.path==ctx.CURRENT and ctx.STATE["scenario"]=="links":
        data=ctx.fixture("links")
        for fact in data["documentEvidence"]["checks"]:
            if fact["id"]=="link":
                fact["evidence"]="A web-link-like pattern is present; the destination was not opened or verified."
                fact["action"]="Check the link in your actual document if relevant."
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data));return
    return ctx.respond(route,origin)

def heading_section(page,name):
    heading=page.get_by_role("heading",name=name,exact=False)
    expect(heading).to_be_visible()
    return heading.locator("xpath=ancestor::section[1]")

def next_actions(page):
    edit_heading=page.get_by_role("heading",name="Edit your Resume now",exact=True)
    build_heading=page.get_by_role("heading",name="Build real evidence next",exact=True)
    expect(edit_heading).to_be_visible();expect(build_heading).to_be_visible()
    edit=edit_heading.locator("xpath=..");build=build_heading.locator("xpath=..")
    assert edit.inner_text().strip()!=build.inner_text().strip()
    edit_labels=edit.locator("ol > li h4").all_inner_texts();build_labels=build.locator("ol > li h4").all_inner_texts()
    assert len(edit_labels)+len(build_labels)==3 and not set(edit_labels).intersection(build_labels)
    return edit,build

def screening(page):
    return heading_section(page,"Screening evidence summary")

def chosen_project(page):
    return page.get_by_role("combobox",name=re.compile("^Saved project",re.I))

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))

        if "--tail-only" not in sys.argv:
            ctx.visit(page,origin,"beginner")
            panel=ctx.context_section(page)
            page.get_by_label("Anything else to consider? (optional)",exact=False).fill(DESCRIPTION)
            edit,build=next_actions(page)
            assert re.search(r"education|skill|wording|document|truthful",edit.inner_text(),re.I)
            assert re.search(r"coursework|practice|project|build|task",build.inner_text(),re.I)
            assert re.search(r"actual|after|when|do not invent|truthful|not yet",build.inner_text(),re.I)
            assert not re.search(r"must have.*internship|mandatory.*experience",build.inner_text(),re.I)
            summary_card=screening(page);summary=summary_card.inner_text()
            prompts=summary_card.get_by_role("heading",name="Clarification prompts").locator("xpath=following-sibling::ul[1]").locator("li").all_inner_texts()
            assert 1<=len(prompts)<=3 and len(prompts)==len(set(prompts))
            assert not re.search(r"\b(?:pass(?:ed)?|fail(?:ed)?|hiring probability)\s*[:=]\s*\d|\b\d+\s*/\s*100|\b\d+%\s*(?:ready|match|chance)",summary,re.I)
            base.check(ctx.no_score(page),"beginner gets distinct current-document edits vs future experience actions, no invented hiring score")

            ctx.visit(page,origin,"final")
            ctx.application(page,"Campus placement / graduate job")
            edit,build=next_actions(page)
            project_box=page.locator('details[aria-label="Use a saved project (optional)"]')
            expect(project_box).to_be_visible()
            project_box.locator("summary").click()
            opt_in=page.get_by_label("Use one of my saved projects for this review",exact=False)
            expect(opt_in).not_to_be_checked()
            expect(page.get_by_role("heading",name="Suggested inclusion",exact=False)).to_have_count(0)
            before=len(base.NETWORK)
            opt_in.check()
            select=chosen_project(page);expect(select).to_be_visible()
            assert select.input_value() in ("","NONE","none"),"Project selection must be explicit, not automatic"
            options=select.locator("option").all_inner_texts()
            assert not any("Fictional Archived Work" in x or "Fictional Planned Coursework" in x for x in options)
            label=next(x for x in options if "Fictional Completed Coursework" in x)
            select.select_option(label=label)
            # Selection only guides evidence prompts, not a fabricated resume bullet.
            suggested=heading_section(page,"Suggested inclusion")
            assert "Fictional Completed Coursework" in suggested.inner_text()
            assert re.search(r"self-reported|your actual|verify|not proof|not verified",suggested.inner_text(),re.I)
            expect(suggested.get_by_text("Recorded technologies not detected in reviewed PDF terms",exact=True)).to_be_visible()
            expect(suggested.get_by_text("Java",exact=True).first).to_be_visible()
            assert "PRIVATE_PROJECT_CONTRIBUTION_FIXTURE" not in suggested.inner_text() and "PRIVATE_PROJECT_OUTCOME_FIXTURE" not in suggested.inner_text()
            assert len(base.NETWORK)==before and not any(m in ("POST","PUT","DELETE") and "/portfolio" in path for m,path,_,_ in base.NETWORK)
            base.check(True,"explicit own project choice stays local and does not claim or mutate a saved project")
            with page.expect_download() as event:page.get_by_role("button",name="Download Report").click()
            report=event.value.path().read_text()
            assert "PRIVATE_PROJECT_CONTRIBUTION_FIXTURE" not in report and "PRIVATE_PROJECT_OUTCOME_FIXTURE" not in report and "Fictional Completed Coursework" not in report
            base.check(True,"report does not automatically copy selected project contribution/outcome text as a resume claim")

            ctx.visit(page,origin,"research")
            ctx.application(page,"Research internship / fellowship")
            edit,build=next_actions(page)
            assert re.search(r"research|method|experiment|limitation|coursework",edit.inner_text()+" "+build.inner_text(),re.I)
            assert not re.search(r"must have.*publication|required.*publication",edit.inner_text()+" "+build.inner_text(),re.I)
            base.check(True,"research context recommends methods/real findings without demanding publications")

        ctx.visit(page,origin,"terms")
        ctx.open_ats(page);before=len(base.NETWORK)
        page.get_by_label("Job description (optional)").fill(JD)
        panel=ctx.context_section(page)
        rows=panel.locator("ul > li")
        def term_row(term):return rows.filter(has=page.get_by_text(term,exact=True))
        expect(term_row("Python")).to_contain_text("Listing mention")
        assert "Required (you marked)" not in panel.inner_text()
        page.get_by_text("Mark required vs preferred criteria (optional)",exact=True).click()
        page.get_by_label("Required skills or criteria (optional)",exact=False).fill("Python, SQL. LOCAL_ONLY_FINAL_REQUIRED")
        page.get_by_label("Preferred skills or criteria (optional)",exact=False).fill("Git, SQL. LOCAL_ONLY_FINAL_PREFERRED")
        expect(term_row("Python")).to_contain_text("Required (you marked)")
        expect(term_row("SQL")).to_contain_text("Both (you marked; clarify)")
        expect(term_row("Git")).to_contain_text("Preferred (you marked)")
        expect(term_row("JavaScript")).to_contain_text("Listing mention")
        expect(page.get_by_role("heading",name="Clarification prompts",exact=True)).to_be_visible()
        assert len(base.NETWORK)==before and base.no_context_leak()
        assert "LOCAL_ONLY_" not in page.evaluate("JSON.stringify(localStorage)+JSON.stringify(sessionStorage)")
        with page.expect_download() as event:page.get_by_role("button",name="Download Report").click()
        assert "LOCAL_ONLY_" not in event.value.path().read_text()
        base.check(True,"explicit required/preferred/both and ordinary listing mentions stay distinct, browser-only, absent from raw report/storage")

        ctx.visit(page,origin,"unsupported")
        edit,build=next_actions(page)
        assert re.search(r"mechanical|modeled|constraint",edit.inner_text()+" "+build.inner_text(),re.I)
        ctx.visit(page,origin,"neutral")
        edit,build=next_actions(page);text=edit.inner_text()+" "+build.inner_text()
        assert not re.search(r"Implemented \[feature\]",text)
        base.check(True,"unsupported non-CSE example is branch-aware; unknown discipline uses neutral task/method template")

        ctx.visit(page,origin,"partial")
        summary=screening(page).inner_text()
        assert re.search(r"partial|incomplete|unassessed|not assessed|limited",summary,re.I)
        expect(page.get_by_role("heading",name="Clarification prompts",exact=True)).to_be_visible()
        ctx.open_ats(page);page.get_by_text("Mark required vs preferred criteria (optional)",exact=True).click()
        page.get_by_label("Required skills or criteria (optional)",exact=False).fill("Git and Java")
        expect(ctx.context_section(page)).to_contain_text("PDF term not assessed")
        base.check(True,"partial extraction produces clarification/unknown rather than screening failure or missing ability")

        ctx.visit(page,origin,"links")
        full=ctx.open_checklist(page)
        expect(full.get_by_text("A web-link-like pattern is present; the destination was not opened or verified.",exact=True)).to_be_visible()
        ctx.open_ats(page);expect(page.get_by_text("Link check (manual, not fetched)",exact=True)).to_be_visible()
        base.check(not base.UNEXPECTED,"link shape is merely observed; no destination fetch")

        if not base.HOSTED:
            ctx.visit(page,origin,"final");before=len(base.NETWORK)
            preview.mode(page,"Review another Resume")
            expect(page.get_by_label("Academic stage",exact=False)).to_have_value("Unknown")
            page.get_by_label("Branch / field (optional)",exact=False).fill("Civil Engineering")
            page.get_by_label("Applicant description (optional)",exact=False).fill("I completed coursework. LOCAL_ONLY_FINAL_TEMP")
            preview.choose_pdf(page);preview.permission(page).check()
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            expect(page.get_by_role("heading",name="Temporary feedback is available")).to_be_visible()
            next_actions(page);screening(page)
            assert page.locator('details[aria-label="Use a saved project (optional)"]').count()==0
            assert chosen_project(page).count()==0
            assert not any(path.startswith("/api/portfolio") for _,path,_,_ in base.NETWORK[before:])
            assert "PRIVATE_PROJECT_" not in page.locator("main").inner_text()
            base.check(True,"temporary contextual review never sees or fetches own saved project selection")
            preview.mode(page,"My Resume")
        else:
            preview.mode(page,"Review another Resume")
            assert page.locator("input[type=file]").count()==0
            preview.mode(page,"My Resume")
            base.check(True,"hosted synthetic pilot still closes temporary PDF upload")

        ctx.visit(page,origin,"final")
        page.get_by_role("button",name="Dark mode",exact=True).click()
        page.set_viewport_size({"width":390,"height":844})
        next_actions(page);screening(page)
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        assert page.evaluate("document.documentElement.dataset.careerTheme")=="dark"
        base.check(base.no_context_leak() and not base.UNEXPECTED and not base.ERRORS,"new contextual panels fit mobile dark, no unexpected external calls or JavaScript errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume final {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API calls",flush=True)
