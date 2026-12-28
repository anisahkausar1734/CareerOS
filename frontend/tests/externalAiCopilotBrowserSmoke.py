"""Synthetic optional AI consent/cache/history acceptance. No real provider calls or private data."""
import os,json,urllib.parse,uuid
from datetime import datetime,timedelta,timezone
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
AI="/api/ai/copilot"
MODEL="openai/gpt-oss-20b"
ID="f01a0265-8d2c-4bbd-96b4-bf02d7ac1abb"
def stamp(seconds=0):return (datetime.now(timezone.utc)+timedelta(seconds=seconds)).isoformat().replace("+00:00","Z")
S={"enabled":False,"expired":False,"fail":False,"cached":False,"latest":None,"preview":None}
calls=[];local_calls=[]
ANSWER={"answer":"Fictional saved guidance <b>literal text</b>","nextSteps":["Practice one small example."],"uncertainties":["Verify the actual course requirements."]}
def result(status="SUCCEEDED",revision=1,answer=None,cache=False):
    return {"id":ID,"revision":revision,"status":status,"provider":"GroqCloud","model":MODEL,"generatedAt":stamp() if answer else None,"updatedAt":stamp(),"answer":answer,"cacheHit":cache,"message":""}
def fulfill(route,status,data=None):
    route.fulfill(status=status,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if status==204 else json.dumps(data))

def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
    if path in {"/api/career/skill-gap/me","/api/roadmap/me"}:return fulfill(route,404,{})
    if path=="/api/applications/me":return fulfill(route,200,[])
    if path=="/api/copilot/me" and method=="POST":
        local_calls.append(json.loads(req.post_data));return fulfill(route,200,{"response":"Fictional deterministic local guidance.","supported":True,"evidence":[],"links":[]})
    if not path.startswith(AI+"/"):return base.response(route,origin)
    assert req.url.startswith(origin+"/"),req.url
    assert not base.HOSTED,"Closed hosted must not call AI status/preview/history"
    body=json.loads(req.post_data or "null")
    calls.append((method,path,body,u.query))
    if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
    if path==AI+"/status":return fulfill(route,200,{"enabled":S["enabled"],"provider":"GroqCloud","model":MODEL if S["enabled"] else None,"message":"Synthetic availability fixture","retainedLimit":10})
    if path==AI+"/results" and method=="GET":return fulfill(route,200,[S["latest"]] if S["latest"] else [])
    if path==AI+"/preview":
        assert S["enabled"] and set(body)=={"operationId","question","language","includeProfile","regenerate","feature","includeFeatureContext","referenceId","referenceRevision","priorResultId","priorRevision","priorSummary"}
        assert body["feature"]=="COPILOT" and body["includeFeatureContext"] is False and all(body[k] is None for k in ["referenceId","referenceRevision","priorResultId","priorRevision","priorSummary"])
        uuid.UUID(body["operationId"])
        system="Synthetic minimal instruction. Do not invent facts."
        user=json.dumps({"question":body["question"],"knownSkills":["Java"] if body["includeProfile"] else []})
        S["preview"]={**body,"systemInstruction":system,"userPayload":user,"previewToken":"synthetic-preview-token-123456","expiresAt":stamp(-10 if S["expired"] else 300),"provider":"GroqCloud","model":MODEL,"cached":S["cached"]}
        return fulfill(route,200,S["preview"])
    if path==AI+"/generate":
        assert S["enabled"] and body["adultConfirmed"] is True and body["consent"] is True
        expected={k:S["preview"][k] for k in ["operationId","question","language","includeProfile","regenerate","feature","includeFeatureContext","referenceId","referenceRevision","priorResultId","priorRevision","priorSummary","previewToken"]}
        assert set(body)==set(expected)|{"adultConfirmed","consent"} and all(body[k]==v for k,v in expected.items())
        assert "knownSkills" not in body and "systemInstruction" not in body and "userPayload" not in body
        if S["fail"]:
            previous=S["latest"]
            S["latest"]={**previous,"status":"FAILED","revision":previous["revision"]+1,"updatedAt":stamp(),"cacheHit":False}
        elif S["cached"] and not body["regenerate"]:
            S["latest"]={**S["latest"],"cacheHit":True}
        else:S["latest"]=result("SUCCEEDED",1,ANSWER)
        return fulfill(route,200,S["latest"])
    if path==AI+"/results/"+ID and method=="DELETE":
        revision=int(urllib.parse.parse_qs(u.query)["expectedRevision"][0])
        assert revision==S["latest"]["revision"]
        S["latest"]=None;return fulfill(route,204)
    raise AssertionError((method,path))

def run(origin):
    S["latest"]=result("SUCCEEDED",1,ANSWER)
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
        page.goto(origin+"/copilot?tab=guidance&mode=conversation",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Career Copilot",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_label("Ask a career question")).to_be_visible()
        assert not calls
        page.get_by_label("Ask a career question").fill("What should I learn next?")
        page.get_by_role("button",name="Ask Copilot",exact=True).click()
        expect(page.get_by_text("Fictional deterministic local guidance.",exact=True)).to_be_visible(timeout=45000)
        assert local_calls and not calls
        page.get_by_role("heading",name="Optional external AI guidance",exact=True).click()
        if base.HOSTED:
            expect(page.get_by_text("Unavailable in closed hosted pilot",exact=True)).to_be_visible()
            expect(page.get_by_role("button",name="Preview exact request",exact=True)).to_have_count(0)
            assert not calls
            base.check(True,"local guidance works and closed hosted opens no AI endpoint")
        else:
            expect(page.get_by_text("External AI unavailable",exact=True)).to_be_visible(timeout=45000)
            expect(page.get_by_role("button",name="Open saved response",exact=True)).to_be_visible()
            page.get_by_role("button",name="Open saved response",exact=True).click()
            output=page.get_by_role("region",name="External AI response")
            expect(output.get_by_text(ANSWER["answer"],exact=True)).to_be_visible()
            assert output.locator(".copilot-ai-output b").count()==0
            assert not any(m=="POST" for m,_,_,_ in calls)
            base.check(True,"disabled default still reads private saved response, no generation; output rendered plain text")
            S["enabled"]=True
            page.get_by_role("button",name="Refresh AI availability",exact=True).click()
            question=page.get_by_label("Question for external AI")
            expect(question).to_be_visible(timeout=45000)
            question.fill("My email is fictional@example.test")
            expect(page.get_by_role("button",name="Preview exact request",exact=True)).to_be_disabled()
            question.fill("How should I learn backend testing?")
            page.get_by_label("Include limited recorded academic stage",exact=False).check()
            page.get_by_role("button",name="Preview exact request",exact=True).click()
            expect(page.get_by_label("Exact user payload")).to_contain_text("knownSkills")
            assert not any(path.endswith("/generate") for _,path,_,_ in calls)
            authorize=page.get_by_role("button",name="Authorize and generate",exact=True)
            expect(authorize).to_be_disabled()
            page.get_by_label("I confirm that I am at least 18 years old.",exact=True).check()
            expect(authorize).to_be_disabled()
            page.get_by_label("I reviewed the exact messages",exact=False).check()
            expect(authorize).to_be_enabled()
            question.fill("How should I practice SQL testing?")
            expect(page.get_by_role("heading",name="Exact external request preview",exact=False)).to_have_count(0)
            assert not any(path.endswith("/generate") for _,path,_,_ in calls)
            S["expired"]=True
            page.get_by_role("button",name="Preview exact request",exact=True).click()
            expect(page.get_by_label("Exact user payload")).to_be_visible()
            page.get_by_label("I confirm that I am at least 18 years old.",exact=True).check()
            page.get_by_label("I reviewed the exact messages",exact=False).check()
            authorize.click()
            expect(page.get_by_role("alert").filter(has_text="no longer valid")).to_be_visible()
            assert not any(path.endswith("/generate") for _,path,_,_ in calls)
            S["expired"]=False
            page.get_by_role("button",name="Preview exact request",exact=True).click()
            expect(page.get_by_label("Exact user payload")).to_be_visible()
            page.get_by_label("I confirm that I am at least 18 years old.",exact=True).check()
            page.get_by_label("I reviewed the exact messages",exact=False).check()
            authorize.click()
            expect(page.get_by_text("AI response saved privately in CareerOS.",exact=True)).to_be_visible(timeout=45000)
            expect(output.get_by_text(ANSWER["answer"],exact=True)).to_be_visible()
            base.check(True,"exact preview only, both explicit adult and consent, changed/expired preview fails closed, authorized captured request")
            S["cached"]=True
            page.get_by_role("button",name="Preview exact request",exact=True).click()
            expect(page.get_by_text("Matching saved response available",exact=True)).to_be_visible()
            page.get_by_label("I confirm that I am at least 18 years old.",exact=True).check()
            page.get_by_label("I reviewed the exact messages",exact=False).check()
            page.get_by_role("button",name="Use matching response",exact=True).click()
            expect(page.get_by_text("Matching saved AI response reused.",exact=True)).to_be_visible()
            page.get_by_label("Request a new version even if",exact=False).check()
            S["fail"]=True
            page.get_by_role("button",name="Preview exact request",exact=True).click()
            expect(page.get_by_label("Exact user payload")).to_be_visible()
            page.get_by_label("I confirm that I am at least 18 years old.",exact=True).check()
            page.get_by_label("I reviewed the exact messages",exact=False).check()
            authorize.click()
            expect(output.get_by_role("heading",name="Previous saved guidance",exact=True)).to_be_visible(timeout=45000)
            expect(output.get_by_text(ANSWER["answer"],exact=True)).to_be_visible()
            before=sum(m=="POST" and path.endswith("/generate") for m,path,_,_ in calls)
            page.get_by_role("button",name="Refresh saved responses",exact=True).click()
            expect(output.get_by_text(ANSWER["answer"],exact=True)).to_be_visible()
            assert sum(m=="POST" and path.endswith("/generate") for m,path,_,_ in calls)==before
            output.get_by_role("button",name="Delete saved result",exact=True).click()
            expect(page.get_by_text("Saved result deletion confirmed in CareerOS.",exact=True)).to_be_visible()
            expect(output).to_have_count(0);assert S["latest"] is None
            base.check(True,"cached status, failed same-result regeneration preserves old guidance/history, explicit revision-bound deletion")
        before=len(calls)
        page.goto(origin+"/account-security",wait_until="domcontentloaded",timeout=90000)
        expect(page.get_by_role("heading",name="Settings",exact=True)).to_be_visible(timeout=45000)
        privacy=page.get_by_role("link",name="Manage saved external AI responses",exact=True)
        if base.HOSTED:
            expect(privacy).to_have_count(0)
        else:
            expect(privacy).to_be_visible()
            privacy.click()
            expect(page.get_by_text("Optional external AI guidance",exact=True)).to_be_visible(timeout=45000)
            expect(page.get_by_text("Feature scope: Career Copilot",exact=True)).to_be_visible(timeout=45000)
            assert all(method=="GET" for method,*_ in calls[before:])
            base.check(True,"account privacy link opens exact saved guidance workspace with read-only local requests and no generation")
        page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"External AI Copilot: {len(base.PASSES)} browser groups",flush=True)
