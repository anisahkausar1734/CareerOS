"""Synthetic V3 adapter links + exact owner version preview. Blocks all real external calls."""
import os,json,uuid,urllib.parse
from datetime import datetime,timedelta,timezone
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
AI="/api/ai/copilot";MODEL="openai/gpt-oss-20b";RID="f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb";AID="d78cde93-02ee-4c26-90d7-4d67edfef69e"
state={"enabled":False,"resumeVersion":"2026-12-27T09:00:00.123456789","projectVersion":"2026-12-27T10:00","preview":None,"result":None};calls=[]
FEATURES=[
 ("/resume-center","AI guidance","RESUME_CENTER","Resume Center"),
 ("/resume-center?view=builder","AI guidance","RESUME_CREATE","Create Resume"),
 ("/resume-refinement","AI guidance","RESUME_REFINEMENT","Resume Refinement"),
 ("/project-intelligence","AI guidance","PROJECT_INTELLIGENCE","Project Intelligence"),
 ("/jobs","AI guidance","JOBS","Job Recommendations"),
 ("/internships","AI guidance","INTERNSHIPS","Internship Recommendations"),
 ("/jobs?mode=analyze","AI guidance","OPPORTUNITY_ANALYZE","Analyze an Opportunity"),
]
KEYS={"operationId","question","language","includeProfile","regenerate","feature","includeFeatureContext","referenceId","referenceRevision","referenceVersion","priorResultId","priorRevision","priorSummary"}
def stamp(seconds=0):return (datetime.now(timezone.utc)+timedelta(seconds=seconds)).isoformat().replace("+00:00","Z")
def fulfill(route,status,data=None):route.fulfill(status=status,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if status==204 else json.dumps(data))
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=urllib.parse.unquote(u.path);method=req.method
    if path=="/api/resumes/"+base.ACCOUNT["email"] and method=="GET":return fulfill(route,200,{"email":base.ACCOUNT["email"],"resumeFileName":"PRIVATE primary filename.pdf","resumeUrl":"/api/resumes/file","uploadedAt":state["resumeVersion"]})
    if path=="/api/resume-portfolio" and method=="GET":return fulfill(route,200,[{"recordId":RID,"label":"Portfolio","fileName":"PRIVATE portfolio filename.pdf","uploadedAt":"2026-12-25T11:00","pageCount":1,"pagesWithUsableText":1,"textAvailable":True}])
    if path=="/api/resume-builder/draft":return fulfill(route,200,{"draftId":None,"revision":0,"draft":None,"updatedAt":None})
    if path=="/api/portfolio/me":return fulfill(route,200,[{"id":"own-project","projectName":"PRIVATE project name","description":"PRIVATE RAW PROJECT","status":"IN_PROGRESS","techStack":["Java"],"updatedAt":state["projectVersion"],"completedImprovements":[]}])
    if path=="/api/opportunities/context":return fulfill(route,200,{"configured":False,"roles":["Backend Engineer"],"cities":["India"],"suggestedRole":"Backend Engineer","hasProfile":True,"recognizedRole":True,"declaredSkillCount":1,"dailyAttemptCap":5,"providerMonthlyCap":200})
    if path=="/api/applications/me":return fulfill(route,200,[])
    if path in {"/api/career/skill-gap/me","/api/roadmap/me"}:return fulfill(route,404,{})
    if not path.startswith(AI+"/"):return base.response(route,origin)
    assert req.url.startswith(origin+"/") and not base.HOSTED
    body=json.loads(req.post_data or "null");calls.append((method,path,body))
    if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
    if path==AI+"/status":return fulfill(route,200,{"enabled":state["enabled"],"provider":"GroqCloud","model":MODEL if state["enabled"] else None,"message":"Synthetic status fixture","retainedLimit":10})
    if path==AI+"/results":return fulfill(route,200,[state["result"]] if state["result"] else [])
    if path==AI+"/preview":
        assert set(body)==KEYS;uuid.UUID(body["operationId"])
        assert body["referenceRevision"] is None
        minimal={"question":body["question"],"feature":body["feature"]}
        if body["includeFeatureContext"]:
            if body["feature"] in {"RESUME_CENTER","RESUME_REFINEMENT"}:
                assert body["referenceId"]=="PRIMARY" and body["referenceVersion"]==state["resumeVersion"]
                minimal["featureContext"]={"status":"AVAILABLE","scope":"SELECTED_SAVED_RESUME","documentReviewStatus":"READY","recordedPageCount":1,"pagesWithUsableText":1,"localTextCueStatuses":{"education":"OBSERVED"}}
            elif body["feature"]=="PROJECT_INTELLIGENCE":
                assert body["referenceId"]=="own-project" and body["referenceVersion"]==state["projectVersion"]
                minimal["featureContext"]={"status":"AVAILABLE","scope":"SELECTED_SAVED_PROJECT","recordedProjectStatus":"IN_PROGRESS","recognizedDeclaredTechnologyCount":1,"selfReportedRecognizedTechnologyLabels":["Java"],"savedPublicEvidenceAvailable":False}
            else:raise AssertionError(body)
        else:assert body["referenceId"] is None and body["referenceVersion"] is None
        state["preview"]={**body,"systemInstruction":"Synthetic feature-specific instruction.","userPayload":json.dumps(minimal),"previewToken":"synthetic-preview-token-123456","expiresAt":stamp(300),"provider":"GroqCloud","model":MODEL,"cached":False}
        assert "PRIVATE" not in state["preview"]["userPayload"] and "own-project" not in state["preview"]["userPayload"] and state["resumeVersion"] not in state["preview"]["userPayload"]
        return fulfill(route,200,state["preview"])
    if path==AI+"/generate":
        assert set(body)==KEYS|{"previewToken","adultConfirmed","consent"}
        assert all(body[k]==state["preview"][k] for k in KEYS|{"previewToken"})
        assert body["adultConfirmed"] is True and body["consent"] is True
        state["result"]={"id":AID,"revision":1,"status":"SUCCEEDED","feature":body["feature"],"promptVersion":"copilot-safe-v3","provider":"GroqCloud","model":MODEL,"generatedAt":stamp(),"updatedAt":stamp(),"answer":{"answer":"Fictional version-specific guidance.","nextSteps":[],"uncertainties":[]},"cacheHit":False,"message":""}
        return fulfill(route,200,state["result"])
    raise AssertionError((method,path))

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
        for url,label,feature,scope in FEATURES:
            page.goto(origin+url,wait_until="domcontentloaded")
            link=page.get_by_role("link",name=label,exact=True)
            if base.HOSTED:
                expect(page.locator(".career-content,.opportunity-workspace").first).to_be_visible(timeout=45000)
                expect(link).to_have_count(0)
            else:
                expect(link).to_be_visible(timeout=45000)
                expect(link).not_to_have_attribute("aria-disabled","true")
                link.click()
                expect(page).to_have_url(origin+"/copilot?tab=guidance&aiFeature="+feature)
                expect(page.get_by_text("Feature scope: "+scope,exact=True)).to_be_visible(timeout=45000)
        assert not any(m=="POST" for m,_,_ in calls)
        base.check(True,"all seven real feature entry routes: enum-only link, no generation; hosted all hidden")
        if not base.HOSTED:
            page.goto(origin+"/resume-center?view=temporary",wait_until="domcontentloaded")
            expect(page.locator(".resume-review-workspace")).to_be_visible(timeout=45000)
            expect(page.get_by_role("link",name="AI guidance",exact=True)).to_have_count(0)
            page.goto(origin+"/resume-refinement",wait_until="domcontentloaded")
            page.get_by_role("button",name="Someone else's Resume",exact=True).click()
            expect(page.get_by_role("link",name="AI guidance",exact=True)).to_have_count(0)
            base.check(True,"temporary and another person's Resume never offer personal AI link")
            state["enabled"]=True
            page.goto(origin+"/copilot?tab=guidance&aiFeature=RESUME_CENTER",wait_until="domcontentloaded")
            expect(page.get_by_label("AI feature",exact=True)).to_have_value("RESUME_CENTER",timeout=45000)
            question=page.get_by_label("Question for external AI");question.fill("How should I explain my technical contribution?")
            preview=page.get_by_role("button",name="Preview exact request",exact=True)
            page.get_by_label("Include limited current Resume Center context",exact=False).check()
            expect(preview).to_be_disabled()
            page.get_by_role("button",name="Load my saved Resume versions",exact=True).click()
            references=page.get_by_label("Specific owned record",exact=True);expect(references).to_be_visible()
            references.select_option(index=1);expect(preview).to_be_enabled()
            state["resumeVersion"]="2026-12-27T09:01"
            page.get_by_role("button",name="Refresh owned records",exact=True).click();expect(preview).to_be_disabled()
            references.select_option(index=1);expect(preview).to_be_enabled()
            preview.click()
            expect(page.get_by_label("Exact user payload")).to_contain_text("documentReviewStatus")
            expect(page.get_by_label("Exact user payload")).not_to_contain_text("PRIVATE")
            page.get_by_label("I confirm that I am at least 18 years old.",exact=True).check()
            page.get_by_label("I reviewed the exact messages",exact=False).check()
            page.get_by_role("button",name="Authorize and generate",exact=True).click()
            expect(page.get_by_text("Fictional version-specific guidance.",exact=True)).to_be_visible(timeout=45000)
            base.check(True,"owned exact Resume version selected, changed version blocks, preview safe minimal and explicit consent")
            page.get_by_label("AI feature",exact=True).select_option("PROJECT_INTELLIGENCE")
            page.get_by_label("Include limited current Project Intelligence context",exact=False).check()
            page.get_by_role("button",name="Load my projects",exact=True).click()
            page.get_by_label("Specific owned record").select_option(index=1)
            preview.click()
            expect(page.get_by_label("Exact user payload")).to_contain_text("selfReportedRecognizedTechnologyLabels")
            expect(page.get_by_label("Exact user payload")).not_to_contain_text("PRIVATE")
            page.get_by_label("AI feature",exact=True).select_option("RESUME_CREATE")
            expect(page.get_by_label("Include limited current Create Resume context",exact=False)).to_have_count(0)
            expect(page.get_by_label("Specific owned record",exact=True)).to_have_count(0)
            preview.click()
            expect(page.get_by_label("Exact user payload")).to_contain_text("RESUME_CREATE")
            assert "featureContext" not in page.get_by_label("Exact user payload").inner_text()
            assert sum(path.endswith("/generate") for _,path,_ in calls)==1
            base.check(True,"Project version metadata only, generic create no feature context or raw drafts")
        else:assert not calls
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"V3 AI feature adapters: {len(base.PASSES)} browser groups",flush=True)
