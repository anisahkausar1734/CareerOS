"""Actual local React route with synthetic conversation CRUD and v4 exact-preview mocks."""
import os,json,uuid,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
from aiContinuityBrowserSmoke import AI,MODEL,PRIOR,NEW,stamp,response,fulfill
THREAD="12345678-1234-4abc-8abc-123456789abc"
OTHER="84e08e55-b9f2-4088-b297-a96c6c9e6456"
Q="How should I build on these notes?"
SUMMARY="Build on the two selected examples."
history=[response(PRIOR),response(NEW,answer={"answer":"Second fictional answer.","nextSteps":[],"uncertainties":[]})]
threads=[]; calls=[]; previews=[]; create_ops=set(); state={"enabled":False}
def respond(route,origin):
    global THREAD
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
    if path in {"/api/career/skill-gap/me","/api/roadmap/me"}:return fulfill(route,404,{})
    if path=="/api/applications/me":return fulfill(route,200,[])
    if not path.startswith(AI+"/"):return base.response(route,origin)
    assert req.url.startswith(origin+"/") and not base.HOSTED
    body=json.loads(req.post_data or "null");calls.append((method,path,body))
    if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
    if path==AI+"/status":return fulfill(route,200,{"enabled":state["enabled"],"provider":"GroqCloud","model":MODEL if state["enabled"] else None,"message":"Synthetic fixture","retainedLimit":10})
    if path==AI+"/results":return fulfill(route,200,history)
    if path==AI+"/threads" and method=="GET":return fulfill(route,200,threads)
    if path==AI+"/threads" and method=="POST":
        assert set(body)=={"operationId","name","results"};uuid.UUID(body["operationId"]);assert body["operationId"] not in create_ops;create_ops.add(body["operationId"])
        assert body["name"]=="Private thread marker";assert body["results"]==[{"resultId":NEW,"revision":1},{"resultId":PRIOR,"revision":1}]
        THREAD=body["operationId"]
        threads[:]=[{"id":THREAD,"revision":1,"name":body["name"],"results":body["results"],"createdAt":stamp(),"updatedAt":stamp()}]
        return fulfill(route,200,threads[0])
    if path==AI+"/threads/"+THREAD and method=="PUT":
        assert body["expectedRevision"]==threads[0]["revision"] and set(body)=={"expectedRevision","name","results"}
        threads[0].update({"name":body["name"],"results":body["results"],"revision":threads[0]["revision"]+1,"updatedAt":stamp()})
        return fulfill(route,200,threads[0])
    if path==AI+"/threads/"+THREAD and method=="DELETE":
        assert urllib.parse.parse_qs(u.query)["expectedRevision"]==[str(threads[0]["revision"])];threads.clear();return fulfill(route,204)
    if path==AI+"/preview":
        assert body["threadId"]==THREAD and body["threadRevision"]==threads[0]["revision"] and body["threadSummary"]==SUMMARY
        assert body["priorResultId"] is None and body["priorRevision"] is None and body["priorSummary"] is None
        assert body["feature"]=="COPILOT" and body["includeProfile"] is False
        rows=[next(r for r in history if r["id"]==x["resultId"] and r["revision"]==x["revision"]) for x in threads[0]["results"]]
        ordered=[{"historicalAiAnswerExcerpt":r["answer"]["answer"][:250],"excerptTruncated":len(r["answer"]["answer"])>250,"historicalFeature":r["feature"]} for r in rows]
        payload=json.dumps({"question":body["question"],"language":body["language"],"context":{},"feature":body["feature"],"selectedConversation":{"orderedHistoricalAnswers":ordered,"studentConfirmedSummary":body["threadSummary"]}})
        assert "Private thread marker" not in payload and THREAD not in payload and PRIOR not in payload and NEW not in payload
        preview={**body,"provider":"GroqCloud","model":MODEL,"systemInstruction":"Synthetic v4 instruction.","userPayload":payload,"previewToken":"synthetic-preview-token-123456","expiresAt":stamp(300),"cached":False};previews.append(preview);return fulfill(route,200,preview)
    if path==AI+"/generate":
        assert body["adultConfirmed"] and body["consent"] and all(body[k]==previews[-1][k] for k in previews[-1] if k in body)
        result=response(OTHER,answer={"answer":"Synthetic new conversation guidance.","nextSteps":[],"uncertainties":[]});result["promptVersion"]="copilot-safe-v4";history.append(result);return fulfill(route,200,result)
    raise AssertionError((method,path))
def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        context=browser.new_context(viewport={"width":1366,"height":900});context.route("**/*",lambda r:respond(r,origin));page=context.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.goto(origin+"/copilot?tab=guidance&aiFeature=COPILOT",wait_until="domcontentloaded")
        if base.HOSTED:
            expect(page.get_by_text("Unavailable in closed hosted pilot",exact=True)).to_be_visible(timeout=45000);assert not calls;expect(page.get_by_role("region",name="Saved conversation threads")).to_have_count(0);base.check(True,"closed hosted no private conversation GET or mutation")
        else:
            section=page.get_by_role("region",name="Saved conversation threads")
            expect(section).to_be_visible(timeout=45000)
            expect(page.get_by_text("External AI unavailable",exact=True)).to_be_visible()
            assert not any(path.endswith("/threads") for _,path,_ in calls)
            disclosure=page.get_by_text("How your data is used",exact=True)
            provider=page.get_by_role("link",name="Provider data controls",exact=True)
            expect(disclosure).to_be_visible();expect(provider).not_to_be_visible()
            before=len(calls);disclosure.click();expect(provider).to_be_visible()
            expect(page.get_by_text("Server retention rules apply",exact=False)).to_be_visible()
            assert len(calls)==before;disclosure.click();expect(provider).not_to_be_visible()
            base.check(True,"concise unavailable panel with optional data-use details, no new requests")
            section.get_by_role("button",name="Load saved conversations").click()
            section.get_by_role("button",name="Create conversation").click()
            editor=page.get_by_role("region",name="Conversation editor")
            editor.get_by_label("Conversation name").fill("Private thread marker")
            for rid in [PRIOR,NEW]:
                editor.get_by_label("Choose a saved answer").select_option(value=json.dumps([rid,1],separators=(",",":")))
                editor.get_by_role("button",name="Add selected answer").click()
            editor.get_by_role("button",name="Move answer 2 up").click()
            editor.get_by_role("button",name="Save conversation").click()
            expect(editor).to_have_count(0);expect(section.get_by_text("Private thread marker",exact=True)).to_be_visible()
            assert len(threads)==1 and not previews
            expect(section.get_by_role("button",name="Use conversation as context")).to_be_disabled()
            base.check(True,"disabled generation still permits explicit named creation and ordered exact refs, without generation")
            state["enabled"]=True
            page.get_by_role("button",name="Refresh AI availability").click()
            expect(page.get_by_text("External AI enabled",exact=True)).to_be_visible()
            expect(disclosure).to_be_visible();expect(provider).not_to_be_visible()
            page.get_by_label("Question for external AI").fill(Q)
            section.get_by_role("button",name="Use conversation as context").click()
            selected=page.get_by_role("region",name="Selected conversation context")
            expect(selected).to_be_visible();preview=page.get_by_role("button",name="Preview exact request",exact=True);expect(preview).to_be_disabled()
            selected.get_by_label("Your conversation context summary").fill(SUMMARY)
            expect(preview).to_be_disabled()
            selected.get_by_label("I want to include the ordered linked answer excerpts",exact=False).check()
            expect(preview).to_be_enabled();preview.click()
            exact=page.get_by_label("Exact user payload")
            expect(exact).to_contain_text("Second fictional answer.")
            assert exact.inner_text().index("Second fictional answer.") < exact.inner_text().index("Earlier fictional advice")
            assert "Private thread marker" not in exact.inner_text() and not any(path.endswith("/generate") for _,path,_ in calls)
            page.get_by_label("I confirm that I am at least 18 years old.",exact=True).check()
            page.get_by_label("I reviewed the exact messages",exact=False).check()
            page.get_by_role("button",name="Authorize and generate",exact=True).click()
            expect(page.get_by_role("region",name="External AI response").get_by_text("Synthetic new conversation guidance.",exact=True)).to_be_visible(timeout=45000)
            assert sum(path.endswith("/generate") for _,path,_ in calls)==1
            base.check(True,"ordered preview excludes name and IDs, explicit per-request authorization, no auto append")
            # Reload only reads after explicit click. Existing exact revision changed in another tab.
            history[0]["revision"]=2
            section.get_by_role("button",name="Refresh conversations").click()
            expect(section.get_by_text("Saved answer unavailable or changed;",exact=False)).to_be_visible()
            expect(section.get_by_role("button",name="Use conversation as context")).to_be_disabled()
            expect(preview).to_be_disabled()
            section.get_by_role("button",name="Edit conversation").click()
            editor.get_by_role("button",name="Remove answer 2").click()
            editor.get_by_label("Choose a saved answer").select_option(value=json.dumps([PRIOR,2],separators=(",",":")))
            editor.get_by_role("button",name="Add selected answer").click()
            editor.get_by_role("button",name="Save conversation").click();expect(editor).to_have_count(0)
            assert threads[0]["revision"]==2
            section.get_by_role("button",name="Use conversation as context").click();expect(selected.get_by_text("Private thread marker · revision 2",exact=True)).to_be_visible()
            page.once("dialog",lambda dialog:dialog.accept())
            section.get_by_role("button",name="Delete conversation").click()
            expect(section.get_by_text("No conversations saved yet.",exact=True)).to_be_visible()
            expect(selected).to_have_count(0);assert len(history)==3
            base.check(True,"stale linked result blocked, explicit repair with CAS, delete only thread and keep saved responses")
            page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'");assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"AI conversation threads: {len(base.PASSES)} browser groups",flush=True)
