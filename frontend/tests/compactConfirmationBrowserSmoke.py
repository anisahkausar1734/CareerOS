"""Loopback-only compact deletion confirmation smoke with fictional saved PDF."""
from playwright.sync_api import sync_playwright, expect
import resumeCenterBrowserSmoke as base
import urllib.parse

def run(origin):
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=base.CHROMIUM, args=base.FLAGS,headless=True)
        ctx=browser.new_context(viewport={"width":390,"height":844})
        ctx.route("**/*",lambda route:base.response(route,origin))
        page=ctx.new_page();page.on("pageerror",lambda err:base.ERRORS.append(str(err)))
        page.goto(origin+"/resume-center?view=details")
        delete=page.get_by_role("button",name="Delete PDF",exact=True).first
        expect(delete).to_be_enabled(timeout=30000)
        count=lambda:sum(method=="DELETE" and urllib.parse.unquote(path)=="/api/resumes/"+base.ACCOUNT["email"] for method,path,_,_ in base.NETWORK)
        original=count()
        for theme in ("light","dark"):
            page.evaluate("(t)=>document.documentElement.dataset.careerTheme=t",theme)
            delete.click()
            modal=page.get_by_role("alertdialog",name="Delete current Resume?")
            expect(modal).to_be_visible()
            expect(modal.get_by_role("button",name="Cancel")).to_be_focused()
            expect(modal.get_by_text("Delete the current PDF",exact=False)).to_be_visible()
            modal.get_by_text("What else should I know?").click()
            expect(modal.get_by_text("Additional PDFs, refined versions, older manually entered interview content, downloads and backups remain unchanged.",exact=False)).to_be_visible()
            box=modal.bounding_box()
            assert box["width"]<=390 and box["height"]<450
            page.keyboard.press("Escape")
            expect(modal).to_have_count(0)
            expect(delete).to_be_focused()
            assert count()==original
            delete.click()
            modal.get_by_role("button",name="Cancel").press("Enter")
            expect(modal).to_have_count(0)
            assert count()==original
        delete.click()
        modal.get_by_role("button",name="Delete Resume",exact=True).click()
        expect(modal).to_have_count(0)
        expect(delete).to_have_count(0,timeout=30000)
        assert count()==original+1
        assert not base.ERRORS and not base.UNEXPECTED,(base.ERRORS,base.UNEXPECTED)
        base.check(True,"compact current PDF confirmation in light and dark, details, focus, keyboard Escape/Cancel zero deletes, approved exactly one delete")
        browser.close()

if __name__=="__main__":
    origin,cleanup=base.serve()
    try:run(origin)
    finally:cleanup()
