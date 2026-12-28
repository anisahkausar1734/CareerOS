"""Synthetic browser acceptance for Resume Center overview and detailed routes.
Run from frontend: python tests/resumeOverviewBrowserSmoke.py [--hosted].
All API traffic is fictional and loopback-intercepted. No real PDF/provider.
"""
import json, os, re, sys, urllib.parse
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import resumePreviewBrowserSmoke as preview

OVERVIEW="/resume-center"
DETAIL="/resume-center?view=details"
UPLOAD_VIEW="/resume-center?view=details&focus=upload"
TEMP="/resume-center?view=temporary"
ATS="/resume-center?tab=ats"
HERO="Build, Analyze and Grow Your Resume"
ORIGINAL_PREVIEW_RESPONSE=preview.preview_response
PROJECTS=[
    {"id":"overview-project","projectName":"Fictional Study Tracker","name":"Fictional Study Tracker","status":"COMPLETED","techStack":["Java","SQL"],"description":"Synthetic study task","individualContribution":"Fixture work","achievements":"Fixture result"},
    {"id":"overview-progress","projectName":"Fictional Design Task","name":"Fictional Design Task","status":"IN_PROGRESS","techStack":[],"description":"Synthetic ongoing task"}
]
def comparison_preview(fields):
    payload=ORIGINAL_PREVIEW_RESPONSE(fields)
    if fields.get("checkProfileName","false")=="false":
        # Same fictional reviewed PDF facts throughout both description changes.
        review=payload["review"]
        for check in review["documentEvidence"]["checks"]:
            if check["id"] in ("projects","experience","action_wording","result_wording","skills","graduation"):
                check.update(status="NOT_DETECTED",evidence="No recognized cue in the extracted fictional PDF.",action="Review your actual work; never invent it.")
    return payload
preview.preview_response=comparison_preview
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url)
    if u.path=="/api/portfolio/me" and req.method=="GET":
        assert req.url.startswith(origin)
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(PROJECTS));return
    if u.path=="/api/career/skill-gap/me" and req.method=="GET":
        assert req.url.startswith(origin)
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"analysisStatus":"ROLE_REQUIRED","supportedRoles":[],"currentSkills":[],"scoreExplanation":"Select a role when ready."}));return
    if u.path=="/api/roadmap/me" and req.method=="GET":
        assert req.url.startswith(origin)
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/json",body=json.dumps({"status":"ROLE_REQUIRED","message":"Select a role when ready.","supportedRoles":[],"milestones":[]}));return
    if u.path==preview.PREVIEW:return preview.respond(route,origin)
    if u.path=="/api/resume-analysis/me" and base.STATE["mode"]=="partial":
        fields=urllib.parse.parse_qs(u.query,keep_blank_values=True)
        data=base.fixture(fields.get("targetRole",[None])[0])
        data["documentEvidence"]["pagesWithUsableText"]=1
        base.NETWORK.append((req.method,u.path,u.query,req.post_data or ""))
        route.fulfill(status=200,content_type="application/json",headers={"Cache-Control":"no-store"},body=json.dumps(data));return
    return base.response(route,origin)

def only_fixture_requests():
    return base.no_context_leak() and not base.UNEXPECTED and not base.ERRORS

def actionable(root,name):
    return root.get_by_role("button",name=name,exact=True).or_(root.get_by_role("link",name=name,exact=True))

def tile_action(area,name):
    return area.get_by_role("button",name=re.compile("^"+re.escape(name)+r"\b",re.I))
def nav(page,name):
    button=page.get_by_role("button",name=name,exact=True)
    expect(button).to_be_visible()
    return button

def overview(page,origin,mode=None):
    if mode is not None:base.STATE["mode"]=mode
    page.goto(origin+OVERVIEW,wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible(timeout=15000)
    expect(nav(page,"Overview")).to_have_attribute("aria-pressed","true")

def card(page,label):
    # Labels are unique within the overview, not inferred scores.
    node=page.get_by_text(label,exact=True).first
    expect(node).to_be_visible(timeout=15000)
    return node.locator("xpath=..")

def wait_state(page,mode):
    labels={"ready":r"ready|saved|uploaded|readable","legacy":r"ready|saved|uploaded|readable","partial":r"ready|saved|uploaded|readable",
            "missing":r"no pdf|no saved|not uploaded|not yet|upload","scan":r"unreadable|no usable|text unavailable|could not read|scanned",
            "error":r"unavailable|could not|unable|retry|not loaded","malformed":r"unavailable|could not|unable|retry|not loaded"}
    doc=card(page,"Resume document")
    expect(doc).to_contain_text(re.compile(labels[mode],re.I),timeout=15000)
    return doc

def overview_no_score(page):
    text=page.locator("main").inner_text()
    return not re.search(r"\b\d+\s*/\s*100|\b\d+%\s*(?:ATS|match|ready|chance)|(?:hiring probability|ATS score)\s*[:=]\s*\d",text,re.I)

def tile_area(page):
    heading=page.get_by_role("heading",name="What would you like to do today?",exact=True)
    expect(heading).to_be_visible()
    return heading.locator("xpath=ancestor::section[1]")

def detail_ready(page):
    expect(page.get_by_role("heading",name="Resume Centre",exact=True)).to_be_visible(timeout=15000)
    expect(nav(page,"My Resume")).to_have_attribute("aria-pressed","true")

def test_tile(page,origin,area,name,target):
    target_action=tile_action(area,name)
    expect(target_action).to_be_visible()
    target_action.click()
    expect(page).to_have_url(origin+target,timeout=15000)
    page.go_back(wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible(timeout=15000)

def overview_contrast(page):
    result=page.evaluate(r"""()=>{
      const col=s=>(s.match(/[\d.]+/g)||[]).slice(0,3).map(Number);
      const lum=c=>c.map(x=>x/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4).reduce((a,v,i)=>a+v*[.2126,.7152,.0722][i],0);
      const ratio=(a,b)=>(Math.max(lum(a),lum(b))+.05)/(Math.min(lum(a),lum(b))+.05);
      return [...document.querySelectorAll('.resume-overview-metric,.resume-overview-tile')].map(btn=>{
        const bg=getComputedStyle(btn).backgroundColor;
        const nodes=btn.matches('.resume-overview-metric')?btn.querySelectorAll('small,strong,.resume-overview-muted'):btn.querySelectorAll(':scope > strong,:scope > span:last-child');
        return {label:btn.innerText.split('\n')[0],background:bg,texts:[...nodes].map(t=>({color:getComputedStyle(t).color,contrast:Math.round(ratio(col(bg),col(getComputedStyle(t).color))*100)/100}))};
      });
    }""")
    ratios=[item["contrast"] for card in result for item in card["texts"]]
    assert len(result)>=4 and ratios and min(ratios)>=4.5,result
    return result,min(ratios)
def visual_only(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True)
        context=browser.new_context(viewport={"width":1440,"height":900})
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        overview(page,origin,"ready");wait_state(page,"ready")
        expect(card(page,"Role text evidence")).to_contain_text("1 term detected")
        if os.environ.get("CAREEROS_OVERVIEW_LIGHT_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_OVERVIEW_LIGHT_PREVIEW"],full_page=False)
        page.set_viewport_size({"width":390,"height":844})
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
        immediate,minimum=overview_contrast(page)
        page.wait_for_timeout(350)
        settled,settled_min=overview_contrast(page)
        assert [x["background"] for x in immediate]==[x["background"] for x in settled],"Dark metric background still transitions"
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        print("Dark immediate/settled minimum text contrast:",minimum,settled_min,"surface/ink example:",settled[0],flush=True)
        if os.environ.get("CAREEROS_OVERVIEW_MOBILE_PREVIEW"):
            page.locator(".resume-overview-metrics").scroll_into_view_if_needed()
            page.screenshot(path=os.environ["CAREEROS_OVERVIEW_MOBILE_PREVIEW"],full_page=False)
        base.check(only_fixture_requests(),"final singular role count and immediate/settled mobile dark contrast >= 4.5, no external calls")
        browser.close()

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=15000)
        context=browser.new_context(viewport={"width":1440,"height":900},accept_downloads=True)
        context.route("**/*",lambda route:respond(route,origin))
        page=context.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        chooser_events=[]
        page.on("filechooser",lambda chooser:chooser_events.append(True))

        overview(page,origin,"missing");wait_state(page,"missing")
        area=tile_area(page)
        saved_empty=page.get_by_role("region",name="Your resume",exact=True)
        expect(saved_empty).to_contain_text("No current PDF has been stored")
        expect(saved_empty.get_by_text("Current Resume PDF",exact=True)).to_have_count(0)
        expect(page.get_by_text("Resume Analysis",exact=True).first).to_be_visible()
        expect(page.get_by_text("Your Resume Growth Plan",exact=True).first).to_be_visible()
        expect(page.get_by_text("Quick insights",exact=True).first).to_be_visible()
        assert overview_no_score(page) and base.uploads()==0 and not preview.PREVIEWS
        base.check(True,"overview empty state has real available actions and no fabricated score or automatic upload")
        create=actionable(page,"Create Resume")
        expect(create).to_be_visible();create.click()
        expect(page).to_have_url(origin+"/resume-refinement",timeout=15000)
        page.go_back(wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
        base.check(True,"Create Resume opens actual editable refinement route and normal Back returns overview")

        if not base.HOSTED:
            upload=actionable(page,"Upload Resume")
            expect(upload).to_be_visible();upload.focus();upload.press("Enter")
            expect(page).to_have_url(origin+UPLOAD_VIEW,timeout=15000)
            detail_ready(page)
            expect(page.get_by_role("region",name="PDF upload area")).to_be_visible()
            expect(page.locator("#resume-upload")).to_be_focused()
            assert base.uploads()==0 and not chooser_events
            # No automatic chooser, and explicit destination focus/scroll is reachable.
            base.check(True,"keyboard Upload Resume enters real focused detail without picker or upload")
            page.reload(wait_until="domcontentloaded");detail_ready(page)
            expect(page).to_have_url(origin+UPLOAD_VIEW)
            # Reload/Back preserve the route, but do not steal browser-restored focus.
            expect(page.locator("#resume-upload")).to_be_visible()
            page.go_back(wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
        else:
            base.check(page.locator("input[type=file]").count()==0 and base.uploads()==0,"hosted overview offers no automatic/private file upload")

        overview(page,origin,"ready");wait_state(page,"ready")
        role=card(page,"Role text evidence");extract=card(page,"ATS text extraction")
        expect(role).to_contain_text("Backend Engineer")
        expect(role).to_contain_text("1 term detected")
        expect(extract).to_contain_text("2 of 2 pages with usable text")
        saved=page.get_by_role("region",name="Your resume",exact=True)
        expect(saved.get_by_text("Current Resume PDF",exact=True)).to_have_count(1)
        expect(saved).to_contain_text("CareerOS keeps one current PDF")
        own_context=page.get_by_role("region",name="Your Resume Context",exact=True)
        expect(own_context).to_contain_text("3rd Year");expect(own_context).to_contain_text("Backend Engineer")
        expect(own_context).to_contain_text("3 recorded skill labels")
        expect(own_context).to_contain_text("2 active project records")
        analysis=page.get_by_role("region",name="Resume Analysis",exact=True)
        expect(analysis).to_contain_text("Text review available")
        expect(analysis).to_contain_text("Observed document cues")
        assert overview_no_score(page)
        if os.environ.get("CAREEROS_OVERVIEW_LIGHT_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_OVERVIEW_LIGHT_PREVIEW"],full_page=False)
        if not base.HOSTED:
            with page.expect_download() as event:saved.get_by_role("button",name="Download current PDF",exact=True).click()
            assert event.value.path().read_bytes()==base.PDF
        else:expect(saved.get_by_role("button",name="Download current PDF",exact=True)).to_have_count(0)
        base.check(True,"ready overview shows current document/real text-role cues and one saved record, with only locally permitted PDF download")
        analysis.get_by_role("button",name="View Detailed Report",exact=True).click()
        expect(page).to_have_url(origin+DETAIL);detail_ready(page)
        page.go_back(wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()

        area=tile_area(page)
        test_tile(page,origin,area,"Analyze Resume",DETAIL)
        area=tile_area(page)
        tile_action(area,"ATS & job match").click()
        expect(page).to_have_url(origin+ATS,timeout=15000)
        detail_ready(page);expect(page.locator("#resume-ats")).to_have_attribute("open","")
        expect(page.get_by_label("Job description (optional)")).to_be_visible()
        expect(page.get_by_label("Job description (optional)")).to_be_focused()
        page.reload(wait_until="domcontentloaded");detail_ready(page)
        expect(page.locator("#resume-ats")).to_have_attribute("open","")
        expect(page.get_by_label("Job description (optional)")).to_be_focused()
        page.go_back(wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
        base.check(True,"Analyze and ATS tiles route to detailed work; ATS direct reload and Back work")
        page.goto(origin+"/ats",wait_until="domcontentloaded")
        expect(page).to_have_url(origin+ATS,timeout=15000)
        detail_ready(page);expect(page.locator("#resume-ats")).to_have_attribute("open","")
        nav(page,"Overview").focus();nav(page,"Overview").press("Enter")
        expect(page).to_have_url(origin+OVERVIEW,timeout=15000)
        expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
        base.check(True,"legacy ATS route stays direct and keyboard Overview navigation works")

        area=tile_area(page)
        for name,target in (("Create or refine","/resume-refinement"),("Project Intelligence","/project-intelligence"),("Skill Gap Analysis","/skill-gap"),("Interview Prep","/interview-prep"),("Career Roadmap","/roadmap")):
            test_tile(page,origin,tile_area(page),name,target)
        base.check(True,"all capability tiles navigate to actual existing local routes")

        overview(page,origin,"partial");wait_state(page,"partial")
        expect(card(page,"ATS text extraction")).to_contain_text("Partial text")
        expect(card(page,"ATS text extraction")).to_contain_text("1 of 2 pages with usable text")
        expect(page.get_by_role("region",name="Resume Analysis",exact=True)).to_contain_text("Unmatched terms remain unassessed")
        overview(page,origin,"legacy");wait_state(page,"legacy")
        expect(card(page,"ATS text extraction")).to_contain_text("page counts unavailable")
        base.check(overview_no_score(page),"partial and legacy overview preserve real extraction limits without invented counts or absent ability")
        overview(page,origin,"scan");wait_state(page,"scan")
        assert overview_no_score(page)
        tile_action(tile_area(page),"Analyze Resume").click()
        detail_ready(page)
        expect(page.get_by_role("heading",name="We could not read the PDF text")).to_be_visible()
        expect(page.get_by_role("button",name="Download Report")).to_have_count(0)
        if not base.HOSTED:expect(page.get_by_role("button",name="Download PDF",exact=True)).to_be_enabled()
        base.check(True,"scanned saved PDF stays available locally but overview/detail do not imply completed text analysis")

        for mode_name in ("error","malformed"):
            overview(page,origin,mode_name);wait_state(page,mode_name)
            assert overview_no_score(page)
        base.check(True,"overview outage and malformed result remain unknown, not false missing or ready")

        overview(page,origin,"ready");wait_state(page,"ready")
        # Direct temporary entry must not fetch the private saved resume/project context.
        before=len(base.NETWORK)
        page.goto(origin+OVERVIEW+"?view=details&view=temporary&tab=ats",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible(timeout=15000)
        # A mixed URL must not accidentally mount the private own ATS review.
        page.goto(origin+TEMP,wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Temporary resume review",exact=True)).to_be_visible(timeout=15000)
        expect(page.get_by_role("button",name="Review another Resume",exact=True)).to_have_attribute("aria-pressed","true")
        assert not any(path.startswith(("/api/resume-analysis/me","/api/portfolio")) for _,path,_,_ in base.NETWORK[before:])
        preview.no_own_controls(page)
        if not base.HOSTED:
            page.get_by_label("Target role",exact=True).select_option("AI/ML Engineer")
            page.get_by_label("Academic stage",exact=False).select_option("1st Year")
            description=page.get_by_label("Applicant description (optional)",exact=False)
            description.fill("I have not completed a project. I want to learn Python. LOCAL_ONLY_NO_PROJECT")
            preview.choose_pdf(page);permission=preview.permission(page)
            expect(page.get_by_role("button",name="Review temporarily",exact=True)).to_be_disabled()
            permission.check()
            page.get_by_role("button",name="Review temporarily",exact=True).click()
            expect(page.get_by_role("heading",name="Temporary feedback is available")).to_be_visible()
            assert preview.PREVIEWS and preview.PREVIEWS[-1].get("checkProfileName","false")=="false"
            assert not any(path.startswith(("/api/resume-analysis/me","/api/portfolio")) for _,path,_,_ in base.NETWORK[before:])
            base.check(base.uploads()==0,"temporary deep route reviews explicitly with permission and never fetches or saves own record")
            build=page.get_by_role("region",name="Build real evidence next",exact=True)
            edit=page.get_by_role("region",name="Edit your Resume now",exact=True)
            expect(build).to_contain_text(re.compile("project|coursework|practice",re.I))
            before_build=build.inner_text();before_edit=edit.inner_text();before_count=len(preview.PREVIEWS)
            description.fill("I built a coursework project. I practiced Python. LOCAL_ONLY_EXISTING_PROJECT")
            expect(edit).to_contain_text(re.compile("project|coursework|contribution",re.I))
            assert (edit.inner_text(),build.inner_text()) != (before_edit,before_build)
            assert len(preview.PREVIEWS)==before_count
            checklist=page.get_by_text(re.compile(r"Full document evidence checklist \(39 checks\)"),exact=False)
            checklist.click()
            project_row=page.locator(".resume-review-checklist > li").filter(has=page.get_by_role("heading",name="Projects",exact=True))
            expect(project_row).to_contain_text("Not detected")
            base.check(True,"same PDF/role/year with different self-description materially changes recommendations but not reviewed PDF evidence")
        else:
            assert page.locator("input[type=file]").count()==0 and not preview.PREVIEWS
            base.check(True,"hosted temporary route stays closed")
        nav(page,"Overview").click();expect(page).to_have_url(origin+OVERVIEW)
        expect(page.get_by_role("heading",name=HERO,exact=True)).to_be_visible()
        wait_state(page,"ready")
        assert base.uploads()==0 and base.STATE["mode"]=="ready"
        base.check(True,"returning from temporary mode restores saved overview, never temporary review history")
        nav(page,"My Resume").click()
        expect(page).to_have_url(origin+DETAIL);detail_ready(page)
        expect(page.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible()
        assert page.get_by_text("Reviewed role labels · AI/ML Engineer",exact=True).count()==0
        page.reload(wait_until="domcontentloaded");detail_ready(page)
        expect(page.get_by_text("Reviewed role labels · Backend Engineer",exact=True)).to_be_visible()
        nav(page,"Overview").click();expect(page).to_have_url(origin+OVERVIEW)
        base.check(True,"My Resume and reload restore original review only; no temporary history/context is retained")

        # Test both light and dark at mobile size and no external resource/network errors.
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        page.get_by_role("button",name="Dark mode",exact=True).click()
        expect(page.get_by_role("button",name="Dark mode",exact=True)).to_have_attribute("aria-pressed","true")
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        assert page.evaluate("document.documentElement.dataset.careerTheme")=="dark"
        immediate,minimum=overview_contrast(page)
        page.wait_for_timeout(350)
        settled,settled_min=overview_contrast(page)
        assert [x["background"] for x in immediate]==[x["background"] for x in settled]
        if os.environ.get("CAREEROS_OVERVIEW_MOBILE_PREVIEW"):
            page.screenshot(path=os.environ["CAREEROS_OVERVIEW_MOBILE_PREVIEW"],full_page=False)
        base.check(only_fixture_requests(),"mobile light/dark overview fits, no unexpected external requests or uncaught JavaScript errors")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:visual_only(origin) if "--visual-only" in sys.argv else run(origin)
    finally:cleanup()
    print(f"Resume overview {'hosted' if base.HOSTED else 'local Vite'} smoke: {len(base.PASSES)} groups; {len(base.NETWORK)} mocked API calls",flush=True)
