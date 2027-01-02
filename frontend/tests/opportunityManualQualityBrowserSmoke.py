"""Actual Chromium, synthetic-only manual opportunity and tracker quality checks."""
import os,urllib.parse
from playwright.sync_api import sync_playwright,expect
import resumeCenterBrowserSmoke as base
import opportunityUpgradeBrowserSmoke as opp
import applicationTrackerBrowserSmoke as tracker
CHECK="I confirm the custom title, company or location matches the actual opportunity."

def respond(route,origin):
    path=urllib.parse.urlsplit(route.request.url).path
    return tracker.respond(route,origin) if path.startswith("/api/applications") else opp.respond(route,origin)

def manual(page,origin,path):
    page.goto(origin+path+"?mode=analyze",wait_until="domcontentloaded")
    panel=page.locator("#opp-panel-manual")
    # Existing default mode may be explore; select explicitly.
    page.get_by_role("tab",name="Analyze an Opportunity",exact=True).click()
    expect(panel).to_be_visible(timeout=45000)
    title=panel.get_by_label("Opportunity title",exact=True)
    company=panel.get_by_label("Company / organization (optional)",exact=True)
    location=panel.get_by_label("Location (optional)",exact=True)
    requirements=panel.locator("#manual-opportunity-requirements")
    button=panel.get_by_role("button",name="Analyze opportunity",exact=True)
    expect(location).to_have_value("")
    location.click()
    cities=panel.get_by_role("listbox",name="Location (optional) suggestions").get_by_role("option").all_text_contents()
    assert cities==sorted(cities,key=str.casefold) and len(cities)>10,cities
    location.fill("H")
    panel.get_by_role("option",name="Hyderabad",exact=True).click()
    expect(location).to_have_value("Hyderabad")
    title.fill("Softjhgvgh");company.fill("hcgvhbkj");location.fill("nbvgfcv");requirements.fill("gfcvbn")
    before=len(opp.CALLS);button.click()
    expect(panel.get_by_role("alert").filter(has_text="actual documented skills")).to_be_visible()
    expect(panel.get_by_role("heading",name="Softjhgvgh",exact=True)).to_have_count(0)
    panel.get_by_label(CHECK).check();button.click()
    expect(panel.get_by_role("alert").filter(has_text="actual documented skills")).to_be_visible()
    expect(panel.get_by_role("heading",name="Softjhgvgh",exact=True)).to_have_count(0)
    title.fill("RF FPGA Fellow");company.fill("新しい研究所");location.fill("Zürich")
    expect(panel.get_by_label(CHECK)).not_to_be_checked()
    requirements.fill("Required skills:\nPython\nSQL\nGit")
    button.click()
    expect(panel.get_by_role("alert").filter(has_text="Confirm the custom opportunity details")).to_be_visible()
    panel.get_by_label(CHECK).check();button.click()
    expect(panel.get_by_role("heading",name="RF FPGA Fellow",exact=True)).to_be_visible()
    assert not any(m=="POST" for m,*_ in opp.CALLS[before:]),opp.CALLS[before:]
    base.check(True,path+": alphabetical blank location, exact screenshot gibberish blocked, custom Unicode labels explicitly confirmed, no provider/AI call")
    title.fill("Backend Engineer")
    expect(panel.get_by_role("heading",name="RF FPGA Fellow",exact=True)).to_have_count(0)

def tracker_case(page,origin):
    page.goto(origin+"/application-tracker",wait_until="domcontentloaded")
    expect(page.get_by_role("heading",name="Application Tracker",exact=True)).to_be_visible(timeout=45000)
    page.get_by_role("button",name="Add Application",exact=True).click()
    modal=page.get_by_role("dialog");expect(modal).to_be_visible()
    modal.get_by_label("Company or organization",exact=True).fill("hcgvhbkj")
    modal.get_by_label("Role or position",exact=True).fill("Softjhgvgh")
    modal.get_by_text("Additional details",exact=True).click()
    loc=modal.get_by_label("Location (optional)",exact=True);expect(loc).to_have_value("")
    loc.click()
    cities=modal.get_by_role("listbox",name="Location (optional) suggestions").get_by_role("option").all_text_contents()
    assert cities==sorted(cities,key=str.casefold) and len(cities)>10
    loc.fill("Hy");modal.get_by_role("option",name="Hyderabad",exact=True).click();expect(loc).to_have_value("Hyderabad")
    modal.get_by_role("button",name="Save application",exact=True).click()
    expect(modal.get_by_role("alert").filter(has_text="Confirm the custom opportunity details")).to_be_visible()
    assert not any(m=="POST" for m,*_ in tracker.calls)
    modal.get_by_label("Company or organization",exact=True).fill("新しい研究所")
    modal.get_by_label("Role or position",exact=True).fill("RF FPGA Fellow")
    loc.fill("Zürich")
    modal.get_by_label(CHECK).check()
    modal.get_by_role("button",name="Save application",exact=True).click()
    expect(modal).to_have_count(0)
    saved=[body for method,path,body,_ in tracker.calls if method=="POST" and path=="/api/applications"]
    assert len(saved)==1 and saved[0]["role"]=="RF FPGA Fellow" and saved[0]["location"]=="Zürich" and saved[0]["manualMetadataConfirmed"] is True,saved
    base.check(True,"tracker: same alphabetical searchable location and custom acknowledgment before single explicit save")

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM,args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":1440,"height":900})
        ctx.route("**/*",lambda route:respond(route,origin))
        page=ctx.new_page();page.set_default_timeout(30000);page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        manual(page,origin,"/jobs")
        page.set_viewport_size({"width":390,"height":844})
        manual(page,origin,"/internships")
        page.set_viewport_size({"width":1440,"height":900})
        tracker_case(page,origin)
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
    print(f"Manual opportunity quality: {len(base.PASSES)} groups, {len(base.NETWORK)} mocked requests",flush=True)
