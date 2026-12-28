"""Synthetic browser acceptance: on-demand Resume preview and explicit notes organizer.
Run from frontend: python tests/createResumeNotesBrowserSmoke.py [--hosted].
All browser/API/PDF content fictional and loopback mocked; no real student data.
"""
import json, os, re, sys
from playwright.sync_api import sync_playwright, expect
import createResumeBrowserSmoke as builder
import resumeCenterBrowserSmoke as base
import resumeReviewFlowBrowserSmoke as flow
import resumeOverviewBrowserSmoke as overview

PROJECT_NOTE="Project: Fictional Bus Tracker"
SKILLS_NOTE="Skills: Java, SQL"
EDUCATION_NOTE="Education: B.Tech, Fictional University"
EXPERIENCE_NOTE="I interned at Fictional Lab."
ACHIEVEMENT_NOTE="I participated in Fictional Hackathon."
COURSE_NOTE="I completed Fictional Database course."
UNKNOWN_NOTE="I have not completed an internship. LOCAL_ONLY_UNKNOWN_NOTE"
OTHER_NOTE="Unclear fictional interest LOCAL_ONLY_UNASSIGNED_NOTE"
NOTES="\n\n".join((PROJECT_NOTE,SKILLS_NOTE+"\n"+EXPERIENCE_NOTE+"\n"+ACHIEVEMENT_NOTE,EDUCATION_NOTE,COURSE_NOTE,UNKNOWN_NOTE,OTHER_NOTE))
PROJECT="Fictional Bus Tracker"
MANUAL="Documented the fictional implementation and one actual limitation."
EMAIL="notes-fixture@example.test"
NAME="Fictional Notes Student"

def button(root,name):
    return root.get_by_role("button",name=name,exact=True)

def open_preview(page):
    trigger=page.get_by_role("button",name=re.compile(r"^Live preview$",re.I))
    expect(trigger).to_be_visible(timeout=45000)
    trigger.focus();trigger.press("Enter")
    dialog=page.get_by_role("dialog")
    expect(dialog).to_be_visible(timeout=30000)
    assert dialog.get_attribute("aria-modal")=="true" or dialog.evaluate("(e)=>e.matches(':modal')")
    assert dialog.evaluate("(e)=>e.contains(document.activeElement)"),"Modal focus must enter dialog"
    return trigger,dialog

def close_preview(page,trigger,dialog,keyboard=True):
    if keyboard:page.keyboard.press("Escape")
    else:dialog.get_by_role("button",name=re.compile("close",re.I)).first.click()
    expect(dialog).to_have_count(0)
    expect(trigger).to_be_focused()

def proposal_area(page,note):
    source=page.locator(".resume-notes-source").filter(has_text=re.compile("^"+re.escape(note)+"$"))
    expect(source).to_be_visible(timeout=30000)
    return source.locator("xpath=ancestor::fieldset[contains(@class,'resume-notes-proposal')][1]")

def apply_button(page):
    return page.get_by_role("button",name=re.compile(r"^Add selected notes to draft"))

def section(page,title):
    result=page.locator("section.resume-builder-section").filter(has=page.get_by_role("button",name=re.compile("^"+re.escape(title)+r"(?:[ \t]|$)")))
    expect(result).to_have_count(1)
    toggle=result.locator(".resume-builder-section-toggle")
    if toggle.get_attribute("aria-expanded")=="false":toggle.click()
    return result

def no_raw(page,origin):
    builder.private(page,origin)
    storage=page.evaluate("()=>JSON.stringify({local:Object.entries(localStorage),session:Object.entries(sessionStorage),history:history.state})")
    assert NOTES not in storage and EMAIL not in storage and MANUAL not in storage and "LOCAL_ONLY_UNKNOWN_NOTE" not in storage and "LOCAL_ONLY_UNASSIGNED_NOTE" not in storage
    assert all("LOCAL_ONLY_UNKNOWN_NOTE" not in q+body and "LOCAL_ONLY_UNASSIGNED_NOTE" not in q+body for _,_,q,body in base.NETWORK)
    assert builder.no_pdf_upload()

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=45000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:builder.respond(route,origin))
        page=context.new_page();page.set_default_navigation_timeout(120000);page.set_default_timeout(60000)
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.on("dialog",lambda d:d.accept())
        expect.set_options(timeout=30000)
        base.STATE["mode"]="missing";base.STATE["year"]="1st Year"
        if "--tail-only" not in sys.argv:
            flow.visit(page,origin,"/resume-center")
            expect(page.get_by_role("heading",name=overview.HERO,exact=True)).to_be_visible(timeout=45000)
            page.locator(".resume-overview-hero").get_by_role("button",name="Create Resume",exact=True).click()
            expect(page).to_have_url(origin+builder.BUILDER)
            expect(page.get_by_role("heading",name="Create Resume",exact=True)).to_be_visible(timeout=45000)
            button(page,"Start from scratch").click()
            expect(page.get_by_role("dialog")).to_have_count(0)
            expect(page.locator("aside[aria-label='Live preview']")).to_have_count(0)
            expect(page.locator(".resume-builder-print")).to_be_hidden()
            assert page.locator(".resume-builder-editor").evaluate("(e)=>e.getBoundingClientRect().width >= .8*e.parentElement.getBoundingClientRect().width"),"Editor must occupy full primary width"
            expect(page.get_by_label("Name",exact=True)).to_have_value("")
            if not base.HOSTED:
                reference=page.get_by_label("Style reference",exact=True)
                expect(reference).to_have_count(1);expect(reference).to_be_visible()
                assert reference.evaluate("(e)=>Boolean(e.closest('details')?.open && (e.compareDocumentPosition([...document.querySelectorAll('label')].find(l=>l.textContent.trim()==='Name')?.querySelector('input')) & Node.DOCUMENT_POSITION_FOLLOWING))")
            else:
                expect(page.get_by_label("Style reference",exact=True)).to_have_count(0)
            assert builder.count("PUT")==0
            base.check(True,"full-width default editor, unique top reference in local only, no always-open preview and hidden print portal")
            page.get_by_label("Name",exact=True).fill(NAME)
            page.get_by_label("Email",exact=True).fill(EMAIL)
            # Open via keyboard, verify focus stays inside, Escape restores trigger.
            trigger,dialog=open_preview(page)
            expect(dialog).to_contain_text(NAME)
            for keys in ("Shift+Tab","Tab","Tab","Shift+Tab"):
                page.keyboard.press(keys)
                assert dialog.evaluate("(e)=>e.contains(document.activeElement)"),keys
            close_preview(page,trigger,dialog,keyboard=True)
            expect(page.locator(".resume-builder-print")).to_be_hidden()
            base.check(True,"on-demand preview modal shows current draft, focus remains inside; Escape closes and restores trigger")
        else:
            builder.builder(page,origin)
            button(page,"Start from scratch").click()
            page.get_by_label("Name",exact=True).fill(NAME)
            page.get_by_label("Email",exact=True).fill(EMAIL)
        # Optional notes must explicitly organize and then select proposals.
        notes=page.locator(".resume-builder-notes > label textarea")
        expect(notes).to_be_visible()
        assert notes.evaluate("(e)=>Boolean(e.compareDocumentPosition(document.querySelector('.resume-builder-section')) & Node.DOCUMENT_POSITION_FOLLOWING)")
        notes.fill(NOTES)
        before=builder.count("PUT")
        button(page,"Organize notes").click()
        expected={PROJECT_NOTE:"PROJECTS",SKILLS_NOTE:"SKILLS",EDUCATION_NOTE:"EDUCATION",EXPERIENCE_NOTE:"INTERNSHIPS",ACHIEVEMENT_NOTE:"HACKATHONS",COURSE_NOTE:"COURSEWORK",UNKNOWN_NOTE:"",OTHER_NOTE:""}
        proposals={}
        for source,destination in expected.items():
            card=proposal_area(page,source);proposals[source]=card
            expect(card.get_by_role("combobox").first).to_have_value(destination)
            checkbox=card.get_by_label("Include this note",exact=False)
            expect(checkbox).not_to_be_checked()

        apply=apply_button(page)
        expect(apply).to_be_disabled()
        unknown=proposals[UNKNOWN_NOTE].get_by_label("Include this note",exact=False)
        unknown.check();expect(apply).to_be_disabled()
        unknown.uncheck()
        expect(apply).to_be_disabled()
        assert builder.count("PUT")==before
        no_raw(page,origin)
        base.check(True,"explicit organizer produces correct labeled and natural categories, keeps ambiguous/negated notes unassigned and all proposals unchecked")
        # Only selected project and skills enter structured draft. Unselected
        # education/experience/achievement/course and raw unknown source do not.
        proposals[PROJECT_NOTE].get_by_label("Details (your actual words)",exact=True).fill("Tested a fictional demo.")
        proposals[PROJECT_NOTE].get_by_label("Include this note",exact=False).check()
        proposals[SKILLS_NOTE].get_by_label("Include this note",exact=False).check()
        expect(apply).to_be_enabled();apply.click()
        projects=section(page,"Projects")
        expect(projects.get_by_label("Project title",exact=True).first).to_have_value(PROJECT)
        skills=section(page,"Skills")
        expect(skills).to_contain_text("Java");expect(skills).to_contain_text("SQL")
        education=section(page,"Education")
        expect(education.get_by_label("Degree / qualification",exact=True).first).to_have_value("")
        assert builder.count("PUT")==before
        # Manually add actual factual content to the selected project. Reorganize
        # same notes and reselect both; exact duplicate should be skipped and
        # existing manually entered detail must never be overwritten.
        expect(projects.get_by_role("textbox",name=re.compile(r"^Bullet 1",re.I)).first).to_have_value("Tested a fictional demo.")
        projects.get_by_role("textbox",name=re.compile(r"^Bullet 1",re.I)).first.fill(MANUAL)
        notes.fill(NOTES)
        button(page,"Organize notes").click()
        proposal_area(page,PROJECT_NOTE).get_by_label("Include this note",exact=False).check()
        proposal_area(page,SKILLS_NOTE).get_by_label("Include this note",exact=False).check()
        apply_button(page).click()
        projects=section(page,"Projects")
        assert projects.get_by_label("Project title",exact=True).count()==1
        expect(projects.get_by_label("Project title",exact=True).first).to_have_value(PROJECT)
        expect(projects.get_by_role("textbox",name=re.compile(r"^Bullet 1",re.I)).first).to_have_value(MANUAL)
        assert skills.get_by_role("button",name="Remove skill Java",exact=True).count()==1
        no_raw(page,origin)
        base.check(True,"selected notes only populate structured project/skills; repeating exact notes does not duplicate or overwrite manual details")
        # Reopen preview after notes, verify actual selected content and absence
        # of all unselected/ambiguous content, then explicit close restores focus.
        trigger,dialog=open_preview(page)
        expect(dialog).to_contain_text(PROJECT)
        expect(dialog).to_contain_text(MANUAL)
        expect(dialog).to_contain_text("Java")
        for unselected in ("Fictional University","Fictional Lab","Fictional Hackathon","Fictional Database course","LOCAL_ONLY_UNKNOWN_NOTE","LOCAL_ONLY_UNASSIGNED_NOTE"):
            expect(dialog.get_by_text(unselected,exact=False)).to_have_count(0)
        if os.environ.get("CAREEROS_NOTES_PREVIEW_SCREENSHOT"):
            page.screenshot(path=os.environ["CAREEROS_NOTES_PREVIEW_SCREENSHOT"],full_page=False)
        close_preview(page,trigger,dialog,keyboard=False)
        bottom=button(page,"Preview before sharing");bottom.click()
        bottom_dialog=page.get_by_role("dialog");expect(bottom_dialog).to_be_visible()
        close_preview(page,bottom,bottom_dialog,keyboard=False)
        base.check(True,"on-demand preview after accepted notes renders only actual selected structured content; top and bottom close restore correct trigger")
        # Clear raw notes after applying; accepted edited draft remains intact.
        clear=button(page,"Clear notes")
        expect(clear).to_be_visible();clear.click()
        expect(notes).to_have_value("")
        expect(section(page,"Projects").get_by_label("Project title",exact=True).first).to_have_value(PROJECT)
        base.check(True,"clearing raw notes removes notes/proposals, not accepted draft content")
        # Refill raw notes without applying anything; actual closed-preview
        # printing must exclude raw/ambiguous text even while still on the page.
        notes.fill(NOTES);button(page,"Organize notes").click()
        expect(apply_button(page)).to_be_disabled()
        # The independent print-only portal is still mounted, and actual print
        # works while preview dialog is closed.
        expect(page.get_by_role("dialog")).to_have_count(0)
        confirm=page.get_by_label("I reviewed the visible Resume and confirm the details are accurate.",exact=True)
        print_button=button(page,"Print / Save as PDF")
        expect(print_button).to_be_disabled()
        confirm.check();expect(print_button).to_be_enabled()
        page.evaluate("window.print=()=>{window.__fictionalPrintCalled=true}")
        print_button.click();page.wait_for_function("window.__fictionalPrintCalled===true")
        printed=builder.print_text(page)
        normalized=" ".join(printed.split())
        for accepted in (NAME,EMAIL,PROJECT,MANUAL,"Java, SQL"):
            assert accepted in normalized,(accepted,printed)
        for excluded in ("Fictional University","Fictional Lab","Fictional Hackathon","Fictional Database course","LOCAL_ONLY_","Organize notes","Add selected notes","Live Preview","CareerOS navigation"):
            assert excluded not in printed,excluded
        assert page.get_by_role("dialog").count()==0
        base.check(True,"actual Chromium PDF while modal closed has selectable accepted factual entries, raw/unselected notes and UI chrome excluded")
        if not base.HOSTED:
            # Save accepted structured data only. Raw notes and proposals cannot
            # enter the exact persisted draft envelope or browser storage.
            notes.fill(NOTES);button(page,"Organize notes").click()
            save=button(page,"Save draft");expect(save).to_be_enabled();save.click()
            for _ in range(30):
                if builder.count("PUT")==1 and builder.owner() in builder.STORE:break
                page.wait_for_timeout(100)
            assert builder.count("PUT")==1
            stored=json.dumps(builder.envelope()["draft"])
            assert PROJECT in stored and MANUAL in stored and "Java" in stored
            for excluded in ("Fictional University","Fictional Lab","Fictional Hackathon","Fictional Database course","LOCAL_ONLY_","Organize"):
                assert excluded not in stored,excluded
            no_raw(page,origin)
            page.reload(wait_until="domcontentloaded")
            expect(notes).to_have_value("")
            expect(page.get_by_role("dialog")).to_have_count(0)
            expect(section(page,"Projects").get_by_label("Project title",exact=True).first).to_have_value(PROJECT)
            base.check(True,"only accepted structured fields save to owner draft; reload restores them, not raw notes/proposals or open dialog")
        else:
            assert not builder.EVENTS and builder.no_pdf_upload()
            expect(button(page,"Save draft")).to_have_count(0)
            base.check(True,"hosted synthetic notes/preview/print remains browser-only with private save/import/upload gates closed")
        # Mobile dark modal can open/close without document overflow or focus leaks.
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        theme=button(page,"Dark mode");theme.click();expect(theme).to_have_attribute("aria-pressed","true")
        trigger,dialog=open_preview(page)
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        expect(dialog).to_contain_text(PROJECT)
        if os.environ.get("CAREEROS_NOTES_MOBILE_SCREENSHOT"):
            page.screenshot(path=os.environ["CAREEROS_NOTES_MOBILE_SCREENSHOT"],full_page=False)
        close_preview(page,trigger,dialog)
        no_raw(page,origin)
        base.check(True,"mobile light/dark on-demand modal fits; closes with focus restore, no outbound/private storage/JS errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Create Resume notes {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API requests",flush=True)
