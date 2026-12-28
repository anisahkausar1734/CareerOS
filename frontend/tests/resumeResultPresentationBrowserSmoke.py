"""Synthetic browser acceptance for compact Resume result presentation.
Run from frontend with a local Chromium: python tests/resumeResultPresentationBrowserSmoke.py [--hosted].
All endpoints/PDF bytes are fictional loopback mocks.
"""
import os, re, sys
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumePreviewBrowserSmoke as preview
import resumeOverviewBrowserSmoke as overview
import resumeReviewFlowBrowserSmoke as flow

TABS=("Overview","Section Review","ATS & Role","Improvements & Growth")
NOTE1="I have not completed a project. I want to learn Python. LOCAL_ONLY_NO_PROJECT"
NOTE2="I built a coursework project. I practiced Python. LOCAL_ONLY_EXISTING_PROJECT"

def tab(page,name):
    t=page.get_by_role("tab",name=name,exact=True)
    expect(t).to_be_visible(timeout=15000)
    return t

def select(page,name):
    tab(page,name).click()
    expect(tab(page,name)).to_have_attribute("aria-selected","true")
    for other in TABS:
        if other!=name:expect(tab(page,other)).to_have_attribute("aria-selected","false")
    panel=page.get_by_role("tabpanel")
    expect(panel).to_have_count(1)
    expect(panel).to_be_visible()
    return panel

def result(page,origin,mode="ready",path=flow.RESULT):
    flow.visit(page,origin,path,mode)
    expect(page.get_by_role("heading",name="Resume Review",exact=True)).to_be_visible(timeout=15000)

def no_own(page):
    for name in ("Download PDF","Delete PDF","Download Report","Reanalyze Resume","Open editable draft","Use a saved project (optional)"):
        expect(page.get_by_role("button",name=name,exact=True)).to_have_count(0)
    expect(page.get_by_text("Saved portfolio context",exact=True)).to_have_count(0)
    expect(page.get_by_text("Declared profile skill labels",exact=True)).to_have_count(0)

def full_sections(page):
    panel=select(page,"Section Review")
    expect(panel.get_by_text("Technical review details",exact=True)).to_be_visible()
    tech=panel.get_by_text("Technical review details",exact=True).locator("xpath=..")
    expect(tech).not_to_have_attribute("open","")
    expect(panel.get_by_text("Extracted characters",exact=True)).not_to_be_visible()
    tech.locator(":scope > summary").click()
    expect(panel.get_by_text("Extracted characters",exact=True)).to_be_visible()
    # One open criterion group at a time, but the fixed 39 checklist rows
    # remain represented in the hidden panels (not duplicated).
    sections=panel.locator("section.resume-result-group")
    assert sections.count()==7
    triggers=sections.locator("button[aria-expanded]")
    triggers.nth(0).click()
    expect(triggers.nth(0)).to_have_attribute("aria-expanded","true")
    project=triggers.filter(has_text="Projects & portfolio")
    project.click()
    expect(triggers.nth(0)).to_have_attribute("aria-expanded","false")
    expect(project).to_have_attribute("aria-expanded","true")
    assert sections.locator("button[aria-expanded=true]").count()==1
    assert panel.get_by_text("Projects",exact=True).count()==1
    assert sections.locator("li.resume-review-signal").count()==39
    return panel

def tab_contrast(page):
    # Inspect the actual rendered tab text against its opaque background,
    # including ancestors for transparent controls. No hypothetical color comparison.
    items=page.evaluate(r"""()=>{
        const parse=s=>{const n=(s.match(/[\d.]+/g)||[]).map(Number);return [n[0],n[1],n[2],n.length===4?n[3]:1]};
        const lum=c=>c.slice(0,3).map(x=>x/255).map(x=>x<=.04045?x/12.92:((x+.055)/1.055)**2.4).reduce((a,v,i)=>a+v*[.2126,.7152,.0722][i],0);
        return [...document.querySelectorAll('[role=tab]')].map(node=>{
          const layers=[];let e=node;
          while(e){const c=parse(getComputedStyle(e).backgroundColor);layers.push(c);if(c[3]===1)break;e=e.parentElement}
          let bg=[255,255,255,1];for(const c of layers.reverse())bg=[...c.slice(0,3).map((v,i)=>v*c[3]+bg[i]*(1-c[3])),1];
          const fg=parse(getComputedStyle(node).color);
          return {label:node.innerText,contrast:(Math.max(lum(fg),lum(bg))+.05)/(Math.min(lum(fg),lum(bg))+.05),opaque:bg[3]===1};
        });
    }""")
    assert len(items)==len(TABS) and all(x["opaque"] for x in items),items
    assert all(x["contrast"]>=4.5 for x in items),items
    return min(x["contrast"] for x in items)

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:flow.respond(route,origin))
        page=context.new_page();page.set_default_navigation_timeout(120000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        result(page,origin)
        if "--temp-only" not in sys.argv and "--visual-only" not in sys.argv:
            if "--tail-only" not in sys.argv:
                expect(tab(page,"Overview")).to_have_attribute("aria-selected","true")
                panel=page.get_by_role("tabpanel")
                expect(panel.get_by_text("Resume checklist score",exact=True)).to_be_visible()
                for name in ("Key highlights","Areas for improvement","Your review at a glance","Section-wise summary"):
                    expect(panel.get_by_text(name,exact=True)).to_be_visible()
                flow.no_score(page);flow.private_state(page,origin)
                expect(page.get_by_text("Backend Engineer",exact=False).first).to_be_visible()
                expect(page.get_by_text(re.compile(r"3rd Year|Third year",re.I)).first).to_be_visible()
                assert page.get_by_text("Extracted characters",exact=True).is_visible()==False
                assert page.get_by_role("tab").count()==len(TABS)
                if os.environ.get("CAREEROS_RESULT_LIGHT_PREVIEW"):
                    page.screenshot(path=os.environ["CAREEROS_RESULT_LIGHT_PREVIEW"],full_page=False)
                base.check(True,"readable own result opens compact overview with actual context, scoped evidence and no grade or prominent raw metrics")
                # Manual activation or automatic activation both satisfy APG provided focus moves and Enter selects.
                tab(page,"Overview").focus();tab(page,"Overview").press("ArrowRight")
                expect(tab(page,"Section Review")).to_be_focused()
                tab(page,"Section Review").press("Enter")
                expect(tab(page,"Section Review")).to_have_attribute("aria-selected","true")
                panel=full_sections(page)
                expect(panel.get_by_text("Projects",exact=True).first).to_be_visible()
                base.check(True,"arrow-key tab navigation and expandable grouped evidence/technical detail work")
                panel=select(page,"ATS & Role")
                expect(panel.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible()
                expect(panel.get_by_text("Manual formatting check",exact=True)).to_be_visible()
                flow.no_score(page)
                base.check(True,"ATS and role tab displays real reviewed terms, manual limitations and no employer score")
            panel=select(page,"Improvements & Growth")
            expect(panel.get_by_role("region",name="Edit your Resume now",exact=True)).to_be_visible()
            expect(panel.get_by_role("region",name="Build real evidence next",exact=True)).to_be_visible()
            project=panel.get_by_text("Use a saved project (optional)",exact=True)
            expect(project).to_be_visible()
            project.click()
            box=panel.get_by_label("Use one of my saved projects for this review",exact=False)
            expect(box).not_to_be_checked()
            box.check()
            panel.get_by_role("combobox",name=re.compile("^Saved project",re.I)).select_option("overview-project")
            inclusion=panel.get_by_role("region",name="Suggested inclusion")
            expect(inclusion).to_be_visible()
            expect(inclusion).to_contain_text("Fictional Study Tracker")
            flow.private_state(page,origin)
            if not base.HOSTED:
                with page.expect_download() as event:page.get_by_role("button",name="Download Report",exact=True).click()
                report=event.value.path().read_text()
                assert "Fictional Study Tracker" not in report and "LOCAL_ONLY_" not in report
            else:
                # Hosted gate must never offer private PDF bytes or mutation controls.
                flow.current_gate(page)
            base.check(True,"growth tab separates editing from evidence-building, project selection explicit and no selected project leaked in report")
            before=len(base.NETWORK)
            select(page,"Overview")
            select(page,"ATS & Role")
            select(page,"Improvements & Growth")
            assert len(base.NETWORK)==before
            base.check(True,"tab navigation is local and does not re-fetch or mutate review")

            # Partial result must not turn unmatched text into absent skill.
            result(page,origin,"partial")
            expect(tab(page,"Overview")).to_be_visible()
            panel=select(page,"ATS & Role")
            expect(panel.get_by_text(re.compile("incomplete|unmatched",re.I)).first).to_be_visible()
            flow.no_score(page)
            base.check(True,"partial extraction retains positive cues but unmatched terms not assessed")
            result(page,origin,"scan")
            expect(page.get_by_role("heading",name="We could not read the PDF text",exact=True)).to_be_visible()
            expect(page.get_by_role("button",name="Download Report",exact=True)).to_have_count(0)
            flow.no_score(page)
            result(page,origin,"missing")
            expect(page.get_by_role("heading",name="No saved PDF to review",exact=True)).to_be_visible()
            expect(page.get_by_role("button",name="Download Report",exact=True)).to_have_count(0)
            base.check(True,"scanned and empty direct results do not invent review evidence")
        if "--visual-only" not in sys.argv:
            if not base.HOSTED:
                start=len(base.NETWORK)
                flow.visit(page,origin,flow.TEMP,"ready")
                expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible()
                page.get_by_label("Target role",exact=True).select_option(flow.ROLE)
                page.get_by_label("Academic stage",exact=False).select_option(flow.STAGE)
                page.get_by_label("Applicant description (optional)").fill(NOTE1)
                page.get_by_label("Company (optional)").fill(flow.COMPANY)
                preview.choose_pdf(page);preview.permission(page).check()
                page.get_by_role("button",name="Review temporarily",exact=True).click()
                expect(page).to_have_url(origin+flow.TEMP_RESULT,timeout=15000)
                expect(tab(page,"Overview")).to_be_visible()
                expect(page.get_by_text(flow.ROLE,exact=False).first).to_be_visible()
                expect(page.get_by_text(re.compile(r"1st Year|First year",re.I)).first).to_be_visible()
                no_own(page);flow.private_state(page,origin)
                panel=select(page,"Improvements & Growth")
                build1=panel.get_by_role("region",name="Build real evidence next").inner_text()
                edit1=panel.get_by_role("region",name="Edit your Resume now").inner_text()
                count=len(preview.PREVIEWS)
                page.get_by_role("button",name="Edit review context",exact=True).click()
                expect(page).to_have_url(origin+flow.TEMP)
                expect(page.get_by_label("Applicant description (optional)")).to_have_value(NOTE1)
                page.get_by_label("Applicant description (optional)").fill(NOTE2)
                preview.permission(page).check()
                page.get_by_role("button",name="Review temporarily",exact=True).click()
                expect(page).to_have_url(origin+flow.TEMP_RESULT,timeout=15000)
                panel=select(page,"Improvements & Growth")
                edit2=panel.get_by_role("region",name="Edit your Resume now").inner_text()
                build2=panel.get_by_role("region",name="Build real evidence next").inner_text()
                assert (edit1,build1)!=(edit2,build2),"Different reported experience must guide advice"
                assert len(preview.PREVIEWS)==count+1
                assert preview.PREVIEWS[-1]==preview.PREVIEWS[-2]
                panel=full_sections(page)
                project=panel.get_by_role("heading",name="Projects",exact=True).first
                expect(project.locator("xpath=ancestor::li[1]")).to_contain_text("Optional · Not detected")
                assert not flow.n_api(preview.CURRENT,start=start) and not flow.n_api("/api/portfolio/me",start=start)
                assert not base.uploads();no_own(page);flow.private_state(page,origin)
                base.check(True,"same temporary PDF/role/stage with changed self-description changes advice, not text evidence; no own reads or storage")
                page.reload(wait_until="domcontentloaded")
                expect(page.get_by_role("heading",name="Temporary review unavailable",exact=True)).to_be_visible()
                assert len(preview.PREVIEWS)==count+1
                base.check(True,"temporary result reload unavailable, never silently saved or resubmitted")
            else:
                flow.visit(page,origin,flow.TEMP_RESULT)
                expect(page.get_by_role("heading",name="Temporary review unavailable",exact=True)).to_be_visible()
                assert not preview.PREVIEWS
                base.check(True,"hosted temporary result unavailable without private processing")
        result(page,origin)
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        light=tab_contrast(page)
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
        immediate=tab_contrast(page)
        page.wait_for_timeout(350)
        settled=tab_contrast(page)
        print(f"Light/dark immediate/dark settled tab contrast minimum: {light:.2f}/{immediate:.2f}/{settled:.2f}:1",flush=True)
        for name in TABS:
            select(page,name)
            assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2"),name
        select(page,"Overview")
        if os.environ.get("CAREEROS_RESULT_MOBILE_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_RESULT_MOBILE_PREVIEW"],full_page=False)
        flow.private_state(page,origin);flow.no_score(page)
        base.check(not base.ERRORS and not base.UNEXPECTED,"mobile light/dark tabs fit, no external network, no private data storage or uncaught JavaScript errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Resume result presentation {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked requests",flush=True)
