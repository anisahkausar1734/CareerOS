"""Synthetic browser form validation; all requests intercepted, no live user data."""
import applicationTrackerBrowserSmoke as tracker
from playwright.sync_api import sync_playwright, expect
import os
base=tracker.base
origin,cleanup=base.serve()
try:
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.environ.get("CAREEROS_BROWSER_EXECUTABLE","/usr/bin/chromium"),args=base.FLAGS,headless=True,timeout=30000)
        ctx=browser.new_context(viewport={"width":390,"height":844})
        ctx.route("**/*",lambda route:tracker.respond(route,origin))
        page=ctx.new_page()
        page.on("pageerror",lambda e:base.ERRORS.append(str(e)))
        page.goto(origin+"/application-tracker",wait_until="domcontentloaded")
        expect(page.get_by_role("heading",name="Application Tracker",exact=True)).to_be_visible(timeout=45000)
        page.get_by_role("button",name="Add Application",exact=True).click()
        dialog=page.get_by_role("dialog")
        company=dialog.get_by_label("Company or organization");role=dialog.get_by_label("Role or position")
        company.fill("...");role.fill("---")
        dialog.get_by_role("button",name="Save application",exact=True).click()
        expect(dialog.get_by_text("Company must contain at least one letter or digit.")).to_be_visible()
        expect(dialog.get_by_text("Role must contain at least one letter or digit.")).to_be_visible()
        assert not any(m=="POST" for m,*_ in tracker.calls)
        company.fill("R&D 会社");role.fill("C++ / .NET")
        dialog.get_by_role("button",name="Save application",exact=True).click()
        expect(dialog).to_have_count(0)
        assert tracker.records[-1]["company"]=="R&D 会社" and tracker.records[-1]["role"]=="C++ / .NET"
        assert not base.ERRORS and not base.UNEXPECTED
        browser.close()
        print("PASS actual mobile tracker entry: punctuation-only blocked without request, real Unicode/punctuation saved to mocked owner record.")
finally:
    cleanup()
