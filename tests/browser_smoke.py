"""Exercise the real React console in browser demo and containerized Java mode."""
from pathlib import Path
import os
from playwright.sync_api import sync_playwright, expect

def main():
    url=os.getenv("BASE_URL","http://127.0.0.1:4173")
    live=os.getenv("LIVE_BACKEND")=="1"
    with sync_playwright() as p:
        browser=p.chromium.launch(executable_path=os.getenv("CHROMIUM_PATH"))
        page=browser.new_page(viewport={"width":1440,"height":1040})
        page.goto(url)
        if live:
            env=dict(line.split("=",1) for line in Path(".env").read_text().splitlines())
            page.get_by_label("Username").fill("analyst")
            page.get_by_label("Password").fill(env["OPS_DEMO_PASSWORD"])
            page.get_by_role("button",name="Sign in").click()
        expect(page.get_by_role("heading",name="Operations overview")).to_be_visible()
        page.get_by_role("button",name="Simulate timeout").click()
        expect(page.get_by_role("heading",name="Transaction processor degraded")).to_be_visible(timeout=15000)
        expect(page.get_by_text("Synthetic downstream timeout",exact=True)).to_be_visible()
        if os.getenv("BROWSER_SCREENSHOT"):
            page.screenshot(path=os.environ["BROWSER_SCREENSHOT"],full_page=True)
        page.get_by_role("button",name="Report incident").click()
        page.get_by_role("button",name="Create incident",exact=True).click()
        drawer=page.get_by_role("dialog",name="Incident detail")
        expect(drawer).to_be_visible(timeout=15000)
        drawer.get_by_label("Resolution or investigation note").fill("Reviewed synthetic transaction timeout")
        drawer.get_by_role("button",name="Update incident").click()
        expect(drawer.get_by_text("Open To Investigating",exact=True)).to_be_visible(timeout=15000)
        drawer.get_by_role("button",name="Close incident").click()
        page.get_by_role("button",name="Recover service").click()
        expect(page.get_by_role("heading",name="Systems operating normally")).to_be_visible()
        page.get_by_role("button",name="Incidents",exact=True).click()
        row=page.get_by_role("row").filter(has_text="Transaction processor timeout").first
        row.get_by_role("button",name="View").click()
        drawer.get_by_label("Resolution or investigation note").fill("Recovery confirmed")
        drawer.get_by_role("button",name="Update incident").click()
        expect(drawer.get_by_text("Investigating To Resolved",exact=True)).to_be_visible(timeout=15000)
        drawer.get_by_role("button",name="Close incident").click()
        if not live:
            page.get_by_label("Preview role").select_option("viewer")
            expect(page.get_by_role("button",name="Simulate timeout")).to_be_disabled()
        page.set_viewport_size({"width":390,"height":844})
        assert page.evaluate("document.documentElement.scrollWidth <= innerWidth")
        browser.close()
if __name__=="__main__":main()
