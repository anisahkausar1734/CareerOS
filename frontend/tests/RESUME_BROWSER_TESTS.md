# Resume browser acceptance

Current unified upload, saved portfolio and structured Create Resume builder with on-demand preview/notes:
```sh
CAREEROS_BROWSER_EXECUTABLE=/path/to/chromium python tests/resumePortfolioFlowBrowserSmoke.py
CAREEROS_BROWSER_EXECUTABLE=/path/to/chromium python tests/resumePortfolioFlowBrowserSmoke.py --hosted
CAREEROS_BROWSER_EXECUTABLE=/path/to/chromium python tests/createResumeNotesBrowserSmoke.py
CAREEROS_BROWSER_EXECUTABLE=/path/to/chromium python tests/createResumeNotesBrowserSmoke.py --hosted
CAREEROS_BROWSER_EXECUTABLE=/path/to/chromium python tests/resumeAnalyzerBrowserSmoke.py
CAREEROS_BROWSER_EXECUTABLE=/path/to/chromium python tests/resumeAnalyzerBrowserSmoke.py --hosted
```

Use the built `dist` for `--hosted`. All HTTP APIs and PDF bytes are fictional and
intercepted on the loopback origin. This does not establish backend PDF parser,
database, cross-account or live hosting correctness.

Historical inline-review assertions in resumeCenterBrowserSmoke.py,
resumePreviewBrowserSmoke.py, resumeContextBrowserSmoke.py,
resumeFinalBrowserSmoke.py and the full resumeOverviewBrowserSmoke.py
specifically target the pre-context-first layout (review result rendered in the
same form). They are preserved for reference, shared fixture helpers, and the
historical overview design cases, not silently counted as passing in the new workflow. The old overview's status cards, duplicate insights, and secondary tiles were intentionally removed; use resumePortfolioBrowserSmoke.py instead.
Execute the current suite instead for the form/result route, explicit
submission, document consent, role/context, privacy, and hosted gates.

The earlier resumePortfolioBrowserSmoke.py and resumeReviewFlowBrowserSmoke.py
assert the superseded separate archive-add/primary-replace controls and older
overview navigation. Their fixture helpers and historical assertions remain
for reference; use resumePortfolioFlowBrowserSmoke.py for the current unified
first/current and subsequent PDF upload workflow. No historical pass is
claimed for changed controls.

Create Resume now opens the actual structured builder at /resume-center?view=builder,
not the earlier editable Resume Refinement route. The builder browser test mocks
owner-specific draft revision requests and generates printable fictional PDF
bytes from Chromium; `pdftotext` must be on PATH to verify selectable text.
Private draft saving, profile/project import, style reference and PDF review
handoff are deliberately closed in hosted synthetic builds.

The older createResumeBrowserSmoke.py assumes permanently visible side-by-side
preview. Its prior detailed builder/print/draft acceptance and reusable mock
helpers are preserved; current modal, notes, closed-preview PDF and draft privacy
are covered by createResumeNotesBrowserSmoke.py. Do not interpret historical
side-by-side assertions as current layout tests.

The analyzer now has eight distinct result tabs; `resumeAnalyzerBrowserSmoke.py`
checks literal PDF catalog evidence separately from applicant declarations, group
requirements and manually confirmed academic eligibility, no-target starter
connections, confirmed versus unknown practice gaps, and temporary/hosted
privacy. Earlier four-tab checklist/presentation smoke scripts retain historical
assertions and reusable fixtures; their old layouts are not counted as current
analyzer passes.
