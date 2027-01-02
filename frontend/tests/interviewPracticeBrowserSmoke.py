"""Synthetic interview workspace fixture; intercepts all owner/auth/practice requests.
Run with --hosted for browser-only production; add --full-invite for persisted production.
"""
import os,json,urllib.parse,uuid,sys
from datetime import datetime,timedelta,timezone
from pathlib import Path
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base

# --hosted uses the production bundle. Add --full-invite to exercise the
# same persisted owner-scoped API path used by real invitees, with mocks only.
FULL_INVITE=base.HOSTED and "--full-invite" in sys.argv
BROWSER_ONLY=base.HOSTED and not FULL_INVITE
FEATURES=["profile","projects","resume-private","applications","application-resume-association","interview-sessions"]

BANK_PATH=Path(os.getenv("CAREEROS_PRACTICE_BANK",str(base.ROOT.parent/"backend/src/main/resources/interview-practice-bank.json")))
bank=json.loads(BANK_PATH.read_text())
bank_by_id={q["id"]:q for q in bank["questions"]}
public={"version":bank["version"],"questions":[{k:v for k,v in q.items() if k!="correctOption"} for q in bank["questions"]]}
sessions={};calls=[];starts=[];skip_errors=[];revisit_errors=[]
DAY=(datetime.now(timezone(timedelta(hours=5,minutes=30))).date()+timedelta(days=1)).isoformat()
APP={"id":"fictional-app","company":"Fictional Lab","role":"Backend Engineer","opportunityType":"INTERNSHIP","revision":3,"status":"INTERVIEW","requirements":"PRIVATE REQUIREMENT: REST APIs","rounds":[{"id":"round-a","title":"Technical discussion","type":"TECHNICAL_INTERVIEW","status":"SCHEDULED","date":DAY}],"archived":False}
REF={"sourceType":"PRIMARY","recordId":None,"fileName":"fictional-selected.pdf","uploadedAt":"2026-12-27T12:00:00"}
def now():return datetime.now(timezone.utc).isoformat()
def fulfill(route,code,data=None):
    route.fulfill(status=code,content_type="application/json",headers={"Cache-Control":"no-store"},body="" if code==204 else json.dumps(data))
def response(session,ident):
    return next(r for r in session["responses"] if r["questionId"]==ident)
def view(session,detail=True):
    active=session["status"]=="IN_PROGRESS";reveal=session["mode"]=="GUIDED" or not active
    r=session["responses"];a=[x for x in r if x["state"]=="ANSWERED"];obj=[x for x in a if bank_by_id[x["questionId"]]["kind"]=="OBJECTIVE"]
    summary={"total":len(r),"answered":len(a),"skipped":sum(x["state"]=="SKIPPED" for x in r),"unanswered":sum(x["state"]=="UNANSWERED" for x in r),"objectiveAnswered":len(obj),"objectiveCorrect":sum(x["objectiveResult"]=="CORRECT" for x in obj) if reveal else None,"writtenAnswered":len(a)-len(obj),"selfReviewed":sum(bool(x["selfReview"]) for x in a),"savedNoteCount":sum(bool((x.get("note") or "").strip()) for x in r)}
    out={k:v for k,v in session.items() if k!="responses"}
    out.update(summary=summary,canContinue=active)
    if detail:
        out["responses"]=[dict(x,objectiveResult=x["objectiveResult"] if reveal else None) for x in r]
        out["questions"]=[]
        for ident in session["questionIds"]:
            q=dict(bank_by_id[ident])
            if not reveal:q.update(hint=None,checkpoints=[],correctOption=None)
            elif active and response(session,ident)["state"]!="ANSWERED":q["correctOption"]=None
            out["questions"].append(q)
    return out
def respond(route,origin):
    req=route.request;u=urllib.parse.urlsplit(req.url);path=u.path;method=req.method
    if f"{u.scheme}://{u.netloc}"!=origin:base.UNEXPECTED.append(req.url);return route.abort()
    if path=="/api/beta/status":
        if not FULL_INVITE:return fulfill(route,200,{"enabled":False})
        return fulfill(route,200,{"enabled":True,"release":"full-invite","expiresAt":(datetime.now(timezone.utc)+timedelta(minutes=15)).isoformat(),"contact":"operator@example.test","privacyVersion":"full-v1","features":FEATURES})
    if path=="/api/applications/me":return fulfill(route,200,[APP])
    if path=="/api/portfolio/me":return fulfill(route,200,[] if BROWSER_ONLY else [{"id":"p-fictional","projectName":"Fictional project","techStack":["Java"]}])
    if path=="/api/applications/fictional-app/resume-association":
        assert not BROWSER_ONLY;calls.append((method,path,None))
        return fulfill(route,200,{"revision":3,"selected":REF,"selectedAvailable":True,"submitted":None,"submittedAvailable":False,"choices":[]})
    if not path.startswith("/api/interview-practice/"):return base.response(route,origin)
    assert req.url.startswith(origin+"/")
    body=json.loads(req.post_data or "null")
    calls.append((method,path,body))
    if path.endswith("/bank") and method=="GET":return fulfill(route,200,public)
    assert not BROWSER_ONLY,"Hosted private session endpoints must never be called"
    if method!="GET":assert req.headers.get("x-csrf-token")=="synthetic-csrf"
    if path.endswith("/sessions"):
        if method=="GET":return fulfill(route,200,[view(s,False) for s in reversed(list(sessions.values()))])
        assert method=="POST" and set(body)=={"operationId","mode","bankVersion","context","questionIds"}
        uuid.UUID(body["operationId"]);assert body["bankVersion"]==bank["version"] and set(body["questionIds"])<=set(bank_by_id)
        assert "PRIVATE REQUIREMENT" not in json.dumps(body) and "Fictional Lab" not in json.dumps(body)
        s={"id":"practice-"+str(len(sessions)+1),"revision":1,"mode":body["mode"],"status":"IN_PROGRESS","context":body["context"],"bankVersion":body["bankVersion"],"createdAt":now(),"updatedAt":now(),"completedAt":None,"questionIds":body["questionIds"],"currentIndex":0,"responses":[{"questionId":i,"state":"UNANSWERED","answer":None,"selectedOption":None,"objectiveResult":None,"selfReview":None,"bookmarked":False,"note":None} for i in body["questionIds"]]}
        sessions[s["id"]]=s;starts.append(body);return fulfill(route,200,view(s))
    ident=path.rsplit("/",1)[-1];s=sessions[ident]
    if method=="GET":return fulfill(route,200,view(s))
    if method=="DELETE":
        assert int(urllib.parse.parse_qs(u.query)["expectedRevision"][0])==s["revision"];del sessions[ident];return fulfill(route,204)
    assert body["expectedRevision"]==s["revision"];action=body["action"];q=response(s,body.get("questionId")) if body.get("questionId") else None
    if action=="ANSWER":
        assert s["questionIds"][s["currentIndex"]]==q["questionId"]
        item=bank_by_id[q["questionId"]];q.update(state="ANSWERED",answer=body.get("answer"),selectedOption=body.get("selectedOption"),objectiveResult=("CORRECT" if body.get("selectedOption")==item["correctOption"] else "INCORRECT") if item["kind"]=="OBJECTIVE" else "NOT_SCORED",selfReview=None)
    elif action=="SKIP":
        if skip_errors:return fulfill(route,skip_errors.pop(0),{"message":"Synthetic skip failure"})
        assert s["questionIds"][s["currentIndex"]]==q["questionId"] and q["state"]=="UNANSWERED"
        q.update(state="SKIPPED",answer=None,selectedOption=None,objectiveResult=None,selfReview=None)
        n=len(s["responses"])
        next_index=next((index for offset in range(1,n) if s["responses"][index:=(s["currentIndex"]+offset)%n]["state"]=="UNANSWERED"),None)
        if next_index is None:s.update(status="COMPLETED",completedAt=now())
        else:s["currentIndex"]=next_index
    elif action=="CONTINUE":s["currentIndex"]+=1
    elif action=="REVISIT":
        if revisit_errors:return fulfill(route,revisit_errors.pop(0),{"message":"Synthetic revisit failure"})
        s["currentIndex"]=s["questionIds"].index(q["questionId"])
    elif action=="REVIEW":q["selfReview"]=body["selfReview"]
    elif action=="BOOKMARK":q["bookmarked"]=body["bookmark"]
    elif action=="NOTE":
        if body["note"]=="Synthetic stale revision note":
            q["note"]="Another synthetic saved edit";s["revision"]+=1;s["updatedAt"]=now()
            return fulfill(route,409,{"message":"Synthetic conflict"})
        q["note"]=body["note"]
    elif action=="COMPLETE":s.update(status="COMPLETED",completedAt=now())
    else:raise AssertionError(action)
    s["revision"]+=1;s["updatedAt"]=now();return fulfill(route,200,view(s))

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS+["--use-fake-device-for-media-stream","--use-fake-ui-for-media-stream"],headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1366,"height":900});ctx.route("**/*",lambda r:respond(r,origin));page=ctx.new_page();page.on("pageerror",lambda e:base.ERRORS.append(str(e)));page.on("dialog",lambda d:d.accept())
        page.goto(origin+"/interview-prep",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Interview & Placement Prep",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("heading",name="What would you like to practice?",exact=True)).to_be_visible(timeout=45000)
        page.get_by_role("button",name="Aptitude & Assessments",exact=False).click()
        page.get_by_label("Practice mode").select_option("GUIDED")
        page.get_by_role("button",name="Start practice",exact=True).click()
        expect(page.get_by_role("heading",name="Guided practice",exact=True)).to_be_visible(timeout=45000)
        page.get_by_role("button",name="Show hint",exact=True).click()
        assert page.locator(".prep-hint").is_visible()
        prompt=page.locator(".prep-question h2").inner_text()
        item=next(q for q in bank["questions"] if q["prompt"]==prompt)
        correct=next(o["label"] for o in item["options"] if o["id"]==item["correctOption"])
        page.get_by_role("radio",name=correct,exact=True).check()
        page.get_by_role("button",name="Submit answer",exact=True).click()
        expect(page.get_by_text("Correct objective answer",exact=False)).to_be_visible(timeout=45000)
        page.get_by_role("button",name="Back to overview" if BROWSER_ONLY else "Save and exit",exact=True).click()
        page.get_by_role("button",name="Continue session",exact=True).click()
        expect(page.get_by_text("Correct objective answer",exact=False)).to_be_visible(timeout=45000)
        page.get_by_role("button",name="End practice and review",exact=True).click()
        if page.locator("dialog.career-confirmation[open]").count():page.locator("dialog .career-confirmation-approve").click()
        expect(page.get_by_role("heading",name="Practice review",exact=True)).to_be_visible(timeout=45000)
        base.check(True,"guided actual objective result, save/continue exact session, completed review")
        page.get_by_role("button",name="Back to overview",exact=True).click()
        page.get_by_role("button",name="Aptitude & Assessments",exact=False).click()
        page.get_by_label("Practice mode").select_option("SIMULATION")
        page.get_by_role("button",name="Start practice",exact=True).click()
        expect(page.get_by_role("heading",name="Interview simulation",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("button",name="Previous question",exact=True)).to_have_count(0)
        expect(page.get_by_text("Simulation moves forward only.",exact=False)).to_be_visible()
        expect(page.get_by_role("button",name="Show hint",exact=True)).to_have_count(0)
        page.get_by_role("radio").first.check()
        page.get_by_role("button",name="Submit answer",exact=True).click()
        expect(page.get_by_text("Feedback is withheld until you finish.",exact=False)).to_be_visible()
        expect(page.get_by_text("Correct objective answer",exact=False)).to_have_count(0)
        expect(page.get_by_role("heading",name="Authored answer review",exact=True)).to_have_count(0)
        page.get_by_role("button",name="End practice and review",exact=True).click()
        if page.locator("dialog.career-confirmation[open]").count():page.locator("dialog .career-confirmation-approve").click()
        expect(page.get_by_role("heading",name="Practice review",exact=True)).to_be_visible(timeout=45000)
        base.check(True,"simulation withholds hints/results until explicit completion")
        page.get_by_role("button",name="Back to overview",exact=True).click()
        page.get_by_role("button",name="HR & Behavioral",exact=False).click()
        page.get_by_role("button",name="Start practice",exact=True).click()
        expect(page.get_by_label("Your answer")).to_be_visible(timeout=45000)
        # Fake browser media device only. No human voice or actual microphone is used.
        page.get_by_text("Optional voice practice",exact=True).click()
        if page.get_by_role("button",name="Record answer",exact=True).count():
            before=len(calls)
            page.get_by_role("button",name="Record answer",exact=True).click()
            expect(page.get_by_role("button",name="Stop",exact=True)).to_be_visible(timeout=15000)
            page.wait_for_timeout(700)
            page.get_by_role("button",name="Stop",exact=True).click()
            expect(page.locator("audio")).to_be_visible(timeout=15000)
            assert page.locator("audio").get_attribute("src").startswith("blob:")
            page.get_by_role("button",name="Delete recording",exact=True).click()
            expect(page.locator("audio")).to_have_count(0)
            assert len(calls)==before
            base.check(True,"fake microphone local recording, playback Blob and deletion without API calls")
        else:
            print("LIMIT: browser recording unavailable; no audio captured",flush=True)
        page.get_by_label("Your answer").fill("Fictional team example and my actual contribution.")
        page.get_by_role("button",name="Submit answer",exact=True).click()
        expect(page.get_by_role("heading",name="Answer checkpoints",exact=True)).to_be_visible()
        page.get_by_role("button",name="Needs practice",exact=True).click()
        expect(page.get_by_role("button",name="Needs practice",exact=True)).to_have_attribute("aria-pressed","true")
        page.get_by_role("button",name="Save question",exact=True).click()
        expect(page.get_by_role("button",name="Saved question",exact=True)).to_be_visible()
        page.get_by_text("Personal revision note",exact=True).click()
        page.get_by_label("Revision note").fill("Review fictional explanation")
        page.get_by_role("button",name="Save note",exact=True).click()
        page.get_by_role("button",name="End practice and review",exact=True).click()
        if page.locator("dialog.career-confirmation[open]").count():page.locator("dialog .career-confirmation-approve").click()
        expect(page.get_by_role("heading",name="Practice review",exact=True)).to_be_visible()
        expect(page.get_by_text("1/1",exact=True)).to_be_visible()
        base.check(True,"written self-review, bookmark and note with no automated written score")
        notes=page.get_by_role("region",name="Revision notes")
        expect(notes.get_by_text("1 saved note",exact=True)).to_be_visible()
        expect(page.get_by_text("Saved note",exact=True)).to_be_visible()
        page.get_by_role("button",name="Back to overview",exact=True).click()
        page.get_by_role("button",name="Performance & History",exact=True).click()
        if not BROWSER_ONLY:
            page.reload(wait_until="domcontentloaded")
            expect(page.get_by_role("heading",name="Interview & Placement Prep",exact=True)).to_be_visible(timeout=45000)
            page.get_by_role("button",name="Performance & History",exact=True).click()
        shortcut=page.get_by_role("button",name="Revision notes (1)",exact=True)
        expect(shortcut).to_be_visible(timeout=45000)
        shortcut.press("Enter")
        notes=page.get_by_role("region",name="Revision notes")
        expect(notes.get_by_role("heading",name="Revision notes",exact=True)).to_be_focused()
        expect(notes.get_by_text("1 saved note",exact=True)).to_be_visible()
        notes.get_by_role("button",name="Open note for question 1",exact=False).press("Enter")
        opened_editor=page.locator(".prep-note-editor[open]")
        editor=opened_editor.get_by_label("Revision note",exact=True)
        expect(editor).to_be_visible()
        expect(editor).to_have_value("Review fictional explanation")
        expect(page.locator(".prep-note-editor[open] summary")).to_be_focused()
        page.set_viewport_size({"width":320,"height":844})
        page.evaluate("document.documentElement.dataset.careerTheme='dark'")
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        if not BROWSER_ONLY:
            editor.fill("Synthetic stale revision note")
            opened_editor.get_by_role("button",name="Save note",exact=True).click()
            expect(opened_editor.get_by_text("Update not confirmed. Your note is still here.",exact=True)).to_be_visible(timeout=45000)
            expect(editor).to_have_value("Synthetic stale revision note")
            page.get_by_role("button",name="Refresh session",exact=True).click()
            expect(opened_editor.get_by_role("button",name="Save note",exact=True)).to_be_enabled(timeout=45000)
            expect(editor).to_have_value("Synthetic stale revision note")
            expect(opened_editor.get_by_text("Saved note changed. Your draft is kept; saving replaces the latest note.",exact=True)).to_be_visible()
        editor.fill("Updated fictional review")
        opened_editor.get_by_role("button",name="Save note",exact=True).click()
        expect(page.get_by_text("Note kept in this browser session" if BROWSER_ONLY else "Note saved",exact=True)).to_be_visible(timeout=45000)
        expect(editor).to_have_value("Updated fictional review")
        editor.fill("")
        opened_editor.get_by_role("button",name="Save note",exact=True).click()
        expect(notes.get_by_text("0 saved notes",exact=True)).to_be_visible(timeout=45000)
        expect(opened_editor.get_by_text("No note saved",exact=True)).to_be_visible()
        page.set_viewport_size({"width":1366,"height":900})
        page.evaluate("document.documentElement.dataset.careerTheme='light'")
        base.check(True,"history note count, keyboard shortcut, exact saved note after refresh, mobile dark edit and clear")
        page.get_by_role("button",name="Back to overview",exact=True).click()
        page.get_by_role("button",name="Question Bank",exact=True).click()
        appended=next(q for q in bank["questions"][111:] if q["kind"]=="OBJECTIVE")
        page.get_by_role("textbox",name="Search questions",exact=True).fill(appended["prompt"][:80])
        page.get_by_role("button",name="Practice this question",exact=True).click()
        page.get_by_role("button",name="Start practice",exact=True).click()
        expect(page.locator(".prep-question h2")).to_have_text(appended["prompt"],timeout=45000)
        page.get_by_role("radio",name=next(o["label"] for o in appended["options"] if o["id"]==appended["correctOption"]),exact=True).check()
        page.get_by_role("button",name="Submit answer",exact=True).click()
        expect(page.get_by_text("Correct objective answer",exact=False)).to_be_visible()
        page.get_by_role("button",name="Finish practice and review",exact=True).click()
        topics=page.get_by_role("region",name="Practice evidence by topic")
        expect(topics.get_by_text("1 / 1 assessed objective answers correct",exact=True)).to_be_visible(timeout=45000)
        base.check(True,"appended objective question selected from real bank, exact key and per-topic completed evidence")
        # Written-question Skip is one mutation, not Skip then Continue. It
        # preserves saved state and moves focus to the new prompt or review.
        page.get_by_role("button",name="Back to overview",exact=True).click()
        page.get_by_role("button",name="HR & Behavioral",exact=False).click()
        page.get_by_label("Practice mode").select_option("GUIDED")
        page.get_by_text("Additional preparation preferences",exact=True).click()
        page.get_by_label("Number of practice questions").select_option("3")
        page.get_by_role("button",name="Start practice",exact=True).click()
        expect(page.get_by_text("Question 1 of 3",exact=True)).to_be_visible(timeout=45000)
        expect(page.get_by_role("button",name="Previous question",exact=True)).to_be_disabled()
        page.set_viewport_size({"width":320,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
        prompt1=page.locator(".prep-question h2").inner_text()
        page.get_by_label("Your answer").fill("Unsaved fictional answer")
        if not BROWSER_ONLY:
            skip_errors.append(409)
            page.get_by_role("button",name="Skip question",exact=True).press("Enter")
            page.locator("dialog .career-confirmation-approve").click()
            expect(page.get_by_text("This practice changed",exact=False)).to_be_visible()
            expect(page.locator(".prep-question h2")).to_have_text(prompt1)
            expect(page.get_by_label("Your answer")).to_have_value("Unsaved fictional answer")
            expect(page.get_by_text("Question 1 of 3",exact=True)).to_be_visible()
            assert response(list(sessions.values())[-1],list(sessions.values())[-1]["questionIds"][0])["state"]=="UNANSWERED"
        before=len([x for x in calls if x[2] and x[2].get("action")=="SKIP"])
        page.get_by_role("button",name="Skip question",exact=True).press("Enter")
        page.locator("dialog .career-confirmation-approve").click()
        expect(page.get_by_text("Question 2 of 3",exact=True)).to_be_visible()
        expect(page.locator(".prep-question h2")).to_be_focused()
        expect(page.get_by_label("Your answer")).to_have_value("")
        expect(page.get_by_text("0 answered · 1 skipped",exact=True)).to_be_visible()
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
        if not BROWSER_ONLY:
            assert len([x for x in calls if x[2] and x[2].get("action")=="SKIP"])==before+1
            s=list(sessions.values())[-1];assert s["currentIndex"]==1 and s["responses"][0]["state"]=="SKIPPED"
        # Previous uses the existing revision-checked REVISIT. Cancel leaves
        # both draft fields and persisted question intact, then a stale save
        # must also preserve the drafts and not move focus or question.
        previous=page.get_by_role("button",name="Previous question",exact=True)
        expect(previous).to_be_enabled()
        page.get_by_label("Your answer").fill("Second unsaved answer")
        page.get_by_text("Personal revision note",exact=True).click()
        page.get_by_label("Revision note").fill("Second unsaved note")
        before_revisit=len([x for x in calls if x[2] and x[2].get("action")=="REVISIT"])
        previous.press("Enter")
        expect(page.get_by_role("alertdialog")).to_contain_text("answer and revision note")
        page.get_by_role("alertdialog").get_by_role("button",name="Cancel",exact=True).click()
        expect(page.get_by_text("Question 2 of 3",exact=True)).to_be_visible()
        expect(page.get_by_label("Your answer")).to_have_value("Second unsaved answer")
        expect(page.get_by_label("Revision note")).to_have_value("Second unsaved note")
        assert len([x for x in calls if x[2] and x[2].get("action")=="REVISIT"])==before_revisit
        if not BROWSER_ONLY:
            revisit_errors.append(409)
            previous.press("Enter")
            page.locator("dialog .career-confirmation-approve").click()
            expect(page.get_by_text("This practice changed",exact=False)).to_be_visible()
            expect(page.get_by_text("Question 2 of 3",exact=True)).to_be_visible()
            expect(page.get_by_label("Your answer")).to_have_value("Second unsaved answer")
            expect(page.get_by_label("Revision note")).to_have_value("Second unsaved note")
            assert s["currentIndex"]==1 and s["responses"][1]["note"] is None
        previous.press("Enter")
        page.locator("dialog .career-confirmation-approve").click()
        expect(page.locator(".prep-question h2")).to_have_text(prompt1)
        expect(page.locator(".prep-question h2")).to_be_focused()
        expect(page.get_by_role("button",name="Previous question",exact=True)).to_be_disabled()
        expect(page.get_by_text("Question skipped.",exact=False)).to_be_visible()
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+3")
        if not BROWSER_ONLY:assert s["currentIndex"]==0 and s["responses"][0]["state"]=="SKIPPED" and s["responses"][1]["note"] is None
        page.get_by_label("Your answer").fill("Fictional revisited answer")
        page.get_by_role("button",name="Submit answer",exact=True).click()
        expect(page.get_by_text("1 answered · 0 skipped",exact=True)).to_be_visible()
        page.get_by_role("button",name="Next question",exact=False).click()
        expect(page.get_by_text("Question 2 of 3",exact=True)).to_be_visible()
        page.get_by_role("button",name="Skip question",exact=True).click()
        expect(page.get_by_text("Question 3 of 3",exact=True)).to_be_visible()
        page.get_by_role("button",name="Skip question",exact=True).click()
        expect(page.get_by_role("heading",name="Practice review",exact=True)).to_be_focused()
        assert page.locator(".prep-metric").filter(has_text="Skipped").get_by_text("2",exact=True).is_visible()
        assert page.locator(".prep-metric").filter(has_text="Not answered").get_by_text("0",exact=True).is_visible()
        assert page.locator("summary").filter(has_text="Skipped").count()==2
        if not BROWSER_ONLY:
            assert s["status"]=="COMPLETED" and s["completedAt"] is not None
            assert [x["state"] for x in s["responses"]]==["ANSWERED","SKIPPED","SKIPPED"]
        base.check(True,"written Skip, Previous and focus, cancelled/stale revisit protects both drafts, reanswer skipped, final review")
        # Single-question objective simulation skip also completes with no score.
        page.get_by_role("button",name="Back to overview",exact=True).click()
        page.get_by_role("button",name="Question Bank",exact=True).click()
        page.get_by_role("textbox",name="Search questions",exact=True).fill(appended["prompt"][:80])
        page.get_by_role("button",name="Practice this question",exact=True).click()
        page.get_by_label("Practice mode").select_option("SIMULATION")
        page.get_by_role("button",name="Start practice",exact=True).click()
        expect(page.get_by_text("Question 1 of 1",exact=True)).to_be_visible()
        page.get_by_role("button",name="Skip question",exact=True).click()
        expect(page.get_by_role("heading",name="Practice review",exact=True)).to_be_focused()
        expect(page.locator(".prep-metric").filter(has_text="Skipped").get_by_text("1",exact=True)).to_be_visible()
        expect(page.locator(".prep-metric").filter(has_text="Objective accuracy").get_by_text("Not assessed",exact=True)).to_be_visible()
        base.check(True,"single objective simulation skip completes without fictitious score")
        page.set_viewport_size({"width":1366,"height":900});page.evaluate("document.documentElement.dataset.careerTheme='light'")
        if not BROWSER_ONLY:
            page.goto(origin+"/interview-prep?application=fictional-app&round=round-a",wait_until="domcontentloaded")
            expect(page.get_by_label("Choose an owned application")).to_have_value("fictional-app",timeout=45000)
            expect(page.get_by_label("Recruitment round (optional)")).to_have_value("round-a")
            page.get_by_role("button",name="Load linked Resume references",exact=True).click()
            linked=page.get_by_label("Linked exact Resume version")
            expect(linked).to_be_visible();linked.select_option(index=1)
            page.get_by_label("Practice category").select_option("RESUME")
            page.get_by_role("button",name="Start practice",exact=True).click()
            expect(page.get_by_role("heading",name="Guided practice",exact=True)).to_be_visible(timeout=45000)
            assert starts[-1]["context"]["applicationId"]=="fictional-app" and starts[-1]["context"]["roundId"]=="round-a"
            assert starts[-1]["context"]["resumeSource"]=="PRIMARY" and starts[-1]["context"]["resumeUploadedAt"]==REF["uploadedAt"]
            base.check(True,"owned application+round and explicit exact linked Resume metadata only")
        else:
            assert not sessions and not any("/sessions" in path for _,path,_ in calls)
            base.check(True,"closed hosted volatile practice calls no session or private Resume endpoints")
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        page.set_viewport_size({"width":390,"height":844});page.evaluate("document.documentElement.dataset.careerTheme='dark'")
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth+3")
        browser.close()
if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Interview practice: {len(base.PASSES)} browser groups",flush=True)
