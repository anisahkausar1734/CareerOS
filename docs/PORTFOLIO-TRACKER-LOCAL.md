# CareerOS — Private Project Portfolio and Application Tracker

Incremental patch. Requires all previous patches through Learning Resources. No external analysis, GitHub fetch, submission, payment, credential, or public deployment is involved. Existing databases are not migrated or cleared.

## Install on Windows
Stop backend and frontend using Ctrl+C in their existing PowerShell windows; keep the windows open to retain the staging environment.
At the repository root after downloading:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-PortfolioTracker-incremental.patch"
git apply --check $patch
# Only after successful check:
git apply $patch
```
Backend PowerShell:
```powershell
.\mvnw.cmd '-Dtest=AccountIsolationTests,LocalSkillGapServiceTests,LearningResourceServiceTest,LocalOpportunityServiceTest,JSearchJobProviderTest' test
.\mvnw.cmd spring-boot:run
```
Frontend PowerShell:
```powershell
npm run build
npm run dev
```

## Portfolio
Open Project Portfolio from the sidebar (/projects; old /project-intelligence alias leads to the same private view). Create a fictional project name, describe your own contribution and tests, enter technologies separated by commas, choose status, optionally enter HTTPS repository and demo links. Refresh/reopen to verify persistence. Update status to Completed, then Archived; archived entries are hidden by default and can be shown/restored. Delete only fictional test entries you deliberately want to remove. Legacy rows without status are displayed as unspecified. Existing metadata is preserved when editing; existing legacy inferred analysis is not surfaced by the new page. No repository is fetched or evaluated. Example: https://example.test/project (illustrative, not live).

## Application tracker
Open Application Tracker. Add a fictional company and role, status SAVED, optional listing URL and notes; save and refresh. Edit status to APPLIED and enter the date you actually applied, or leave date unrecorded. The app does not send an application. The server separately records saved/updated dates. Older records may lack those dates; no invented dates are filled in. Set status INTERVIEW, OFFER, ACCEPTED, REJECTED, PENDING or WITHDRAWN when appropriate; filter by status. Delete a fictional record only when intended.

On Job Recommendations or Internship Opportunities, use the existing search when you want to spend a free-plan credit; click Save to Application Tracker on a returned card to privately save the listing with status SAVED and no application date. No automatic provider request is triggered by saving. Repeating the save returns Already saved and preserves your current status. Open the tracker and inspect the listing. The original listing link opens only when clicked; CareerOS does not apply or contact the employer. Do not add real information while testing.

## Isolation and validation
Use a second fictional account: first account's project and tracker records are absent. Same public listing can be saved independently by both accounts; editing/deleting one cannot affect the other. Test an invalid URL, excessive length, invalid status or future application date; the service rejects these. Browser-supplied email is never trusted as the owner. Session and CSRF protection apply to all writes. The portfolio view uses /api/portfolio/me and a safe DTO, reusing existing projects collection without returning old analysis objects. Application source listing saves use a deterministic account-plus-listing primary key and a duplicate insert conflict, so simultaneous saves cannot create duplicate rows or reset status. Additional exact links and manually entered same company/role without links are checked against existing account records. Existing legacy duplicates are not deleted or merged automatically.

Portfolio and tracker dashboard cards now count actual records, not AI-generated project/readiness scores. These counts are self-reported, not an employer's evaluation. No external search/provider repository changes or caching modifications were made; the existing account-independent generic job cache remains intact.

## Validation result
Verified Vite production build (2,307 modules) and all six frontend Node tests passed. Maven compiled 398 main files and 7 test-source files. The five targeted synthetic backend suites ran 22 tests, with zero failures/errors/skips (BUILD SUCCESS), including all previous features and the new portfolio/tracker scenario. The original full-context test was not used in the final run: it requires MongoDB, which was unavailable in the isolated environment. Synthetic account fixtures were given separate test-only emails/addresses to preserve genuine auth rate limits without contaminating independent scenarios. Backend synthetic MVC tests exercise ownership, CSRF, duplicate handling, record changes, invalid link/date and cross-account restrictions; they use repository doubles, not a real Atlas database. Run the targeted synthetic test suites above and the staging browser smoke tests before working with real data. The separate existing contextLoads test requires a running MongoDB instance, so it is intentionally excluded by the synthetic command. Production remains gated.
