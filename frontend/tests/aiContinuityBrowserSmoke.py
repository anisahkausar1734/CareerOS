"""Synthetic v2 external AI continuity/feature selectors. No provider network, private student data or credentials."""
import os,json,uuid,urllib.parse
from datetime import datetime,timedelta,timezone
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
AI="/api/ai/copilot"
MODEL="openai/gpt-oss-20b"
PRIOR="f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb"
NEW="d78cde93-02ee-4c26-90d7-4d67edfef69e"
def stamp(seconds=0):return (datetime.now(timezone.utc)+timedelta(seconds=seconds)).isoformat().replace("+00:00","Z")
ANSWER={"answer":"Earlier fictional advice to review API fundamentals.","nextSteps":["Practice fictional examples."],"uncertainties":[]}
def response(id=PRIOR,revision=1,feature="COPILOT",answer=ANSWER):
    return {"id":id,"revision":revision,"status":"SUCCEEDED","feature":feature,"promptVersion":"copilot-safe-v2","provider":"GroqCloud","model":MODEL,"generatedAt":stamp(),"updatedAt":stamp(),"answer":answer,"cacheHit":False,"message":""}
state={"prior":response(),"new":None,"appRevision":3,"preview":None};calls=[]
KEYS={"operationId","question","language","includeProfile","regenerate","feature","includeFeatureContext","referenceId","referenceRevision","priorResultId","priorRevision","priorSummary"}
def fulfill(route,code,data=None):
    route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data))
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
    if path in {"/api/career/skill-gap/me","/api/roadmap/me"}:return fulfill(route,404,{})
    if path=="/api/applications/me":return fulfill(route,200,[{"id":"owned-fictional-app","revision":state["appRevision"],"company":"PRIVATE COMPANY MARKER","role":"PRIVATE ROLE MARKER","status":"SAVED","requirements":"PRIVATE RAW REQUIREMENTS"}])
    if not path.startswith(AI+"/"):return base.response(route,origin)
    assert req.url.startswith(origin+"/") and not base.HOSTED
    body=json.loads(req.post_data or "null")
    calls.append((method,path,body))
    if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
    if path==AI+"/status":return fulfill(route,200,{"enabled":True,"provider":"GroqCloud","model":MODEL,"message":"Synthetic enabled fixture","retainedLimit":10})
    if path==AI+"/results":return fulfill(route,200,[x for x in [state["new"],state["prior"]] if x])
    if path==AI+"/preview":
        assert set(body)==KEYS;uuid.UUID(body["operationId"])
        minimal={"question":body["question"],"feature":body["feature"]}
        if body["includeFeatureContext"]:
            if body["feature"]=="TRACKER":
                assert body["referenceId"]=="owned-fictional-app" and body["referenceRevision"]==state["appRevision"]
                minimal["featureContext"]={"applicationStage":"SAVED"}
            else:assert body["referenceId"] is None and body["referenceRevision"] is None
        else:assert body["referenceId"] is None and body["referenceRevision"] is None
        if body["priorResultId"]:
            assert body["priorResultId"]==PRIOR and body["priorRevision"]==state["prior"]["revision"]
            minimal["priorAnswerExcerpt"]=ANSWER["answer"];minimal["studentConfirmedSummary"]=body["priorSummary"]
        else:assert body["priorRevision"] is None and body["priorSummary"] is None
        state["preview"]={**body,"systemInstruction":"Synthetic feature-specific instruction.","userPayload":json.dumps(minimal),"previewToken":"synthetic-preview-token-123456","expiresAt":stamp(300),"provider":"GroqCloud","model":MODEL,"cached":False}
        assert "PRIVATE" not in state["preview"]["userPayload"] and "owned-fictional-app" not in state["preview"]["userPayload"]
        return fulfill(route,200,state["preview"])
    if path==AI+"/generate":
        assert set(body)==KEYS|{"previewToken","adultConfirmed","consent"}
        assert all(body[k]==state["preview"][k] for k in KEYS|{"previewToken"})
        assert body["adultConfirmed"] is True and body["consent"] is True and body["feature"]=="TRACKER"
        state["new"]=response(NEW,1,"TRACKER",{"answer":"New fictional contextual guidance.","nextSteps":[],"uncertainties":[]})
        return fulfill(route,200,state["new"])
    raise AssertionError((method,path))

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.goto(origin+"/copilot?tab=guidance&aiFeature=TRACKER",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Career Copilot",exact=True)).to_be_visible(timeout=45000)
        if base.HOSTED:
            expect(page.get_by_text("Unavailable in closed hosted pilot",exact=True)).to_be_visible(timeout=45000)
            assert not calls
            base.check(True,"closed hosted feature route no AI/local private requests")
        else:
            feature=page.get_by_label("AI feature",exact=True);expect(feature).to_have_value("TRACKER",timeout=45000)
            assert not any(m=="POST" for m,_,_ in calls)
            question=page.get_by_label("Question for external AI")
            question.fill("How should I prepare for this application?")
            preview=page.get_by_role("button",name="Preview exact request",exact=True)
            page.get_by_label("Include limited current Application Tracker context",exact=False).check()
            expect(preview).to_be_disabled()
            page.get_by_role("button",name="Load my applications",exact=True).click()
            refs=page.get_by_label("Specific owned record",exact=True);expect(refs).to_be_visible()
            refs.select_option(label="PRIVATE ROLE MARKER · PRIVATE COMPANY MARKER · revision 3")
            expect(preview).to_be_enabled()
            state["appRevision"]=4
            page.get_by_role("button",name="Refresh owned records",exact=True).click()
            expect(preview).to_be_disabled()
            expect(page.get_by_text("Selected record changed or is unavailable.",exact=False)).to_be_visible()
            refs.select_option(label="PRIVATE ROLE MARKER · PRIVATE COMPANY MARKER · revision 4")
            page.get_by_role("button",name="Use as follow-up context",exact=True).click()
            summary=page.get_by_label("Your follow-up context summary")
            expect(summary).to_be_visible()
            expect(preview).to_be_disabled()
            summary.fill("Continue the previous advice about API fundamentals.")
            expect(preview).to_be_disabled()
            confirm=page.get_by_label("I want to include this selected prior answer",exact=False)
            confirm.check();expect(preview).to_be_enabled()
            state["prior"]["revision"]=2
            page.get_by_role("button",name="Refresh saved responses",exact=True).click()
            expect(page.get_by_text("The selected prior answer changed or is unavailable.",exact=False)).to_be_visible()
            expect(preview).to_be_disabled()
            page.get_by_role("button",name="Use as follow-up context",exact=True).click()
            summary.fill("Continue the previous advice about API fundamentals.")
            confirm.check();expect(preview).to_be_enabled()
            preview.click()
            payload=page.get_by_label("Exact user payload")
            expect(payload).to_contain_text("priorAnswerExcerpt")
            expect(payload).to_contain_text("Continue the previous advice")
            expect(payload).to_contain_text("applicationStage")
            assert "PRIVATE" not in payload.inner_text()
            assert not any(path.endswith("/generate") for _,path,_ in calls)
            base.check(True,"exact feature/owned-record revision + explicit selected prior summary, stale choices blocked, zero raw record text")
            page.get_by_label("I confirm that I am at least 18 years old.",exact=True).check()
            page.get_by_label("I reviewed the exact messages",exact=False).check()
            page.get_by_role("button",name="Authorize and generate",exact=True).click()
            expect(page.get_by_role("region",name="External AI response").get_by_text("New fictional contextual guidance.",exact=True)).to_be_visible(timeout=45000)
            assert sum(path.endswith("/generate") for _,path,_ in calls)==1
            feature.select_option("SKILL_GAP")
            expect(page.get_by_role("heading",name="Selected prior answer",exact=False)).to_have_count(0)
            expect(page.get_by_label("Specific owned record",exact=True)).to_have_count(0)
            expect(page.get_by_label("Include limited current Skill Gap Analysis context",exact=False)).not_to_be_checked()
            assert sum(path.endswith("/generate") for _,path,_ in calls)==1
            page.goto(origin+"/copilot?tab=guidance&aiFeature=ROADMAP",wait_until="domcontentloaded")
            expect(page.get_by_label("AI feature",exact=True)).to_have_value("ROADMAP",timeout=45000)
            expect(page.get_by_role("heading",name="Exact external request preview",exact=False)).to_have_count(0)
            assert sum(path.endswith("/generate") for _,path,_ in calls)==1
            base.check(True,"explicit generation preserves feature scope, changing feature and deep link reset context without provider request")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"AI continuity: {len(base.PASSES)} browser groups",flush=True)
