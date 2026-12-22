# CareerOS — ATS preparation page

Frontend-only incremental patch after Career Intelligence. Restores the original 695-line ATS page's gradient hero, circular score, four breakdown tiles, recommended action, missing keyword lists, strengths and improvement panels. ATS is kept as the navigation title, but CareerOS does **not** simulate or claim actual employer ATS compatibility, recruiter ranking, formatting scores, hiring chances or a target 85% score.

## Windows
Apply all preceding patches in order through Career Intelligence. At repository root after downloading:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-ATSPreparation-incremental.patch"
git apply --check $patch
# Only after successful check:
git apply $patch
```
In the frontend PowerShell, restart the frontend if necessary:
```powershell
npm run build
node --test tests/*.test.js
npm run dev
```
The existing backend can keep running. No backend, session/security, database, or external provider configuration changed.

## Test with fictional staging data
Open ATS Analysis from the sidebar or ATS Preparation from Resume Center. Before uploading a resume, see a clear state with the Resume Center upload button. Upload a readable fictional PDF in Resume Center. ATS shows the same actual five-item document checklist score and literal role/profile coverage, plus a separate 3-item heading count (Education, Skills, Projects/Experience). It does not assert visual formatting or readability. Check detected/missing role and declared terms, checklist guidance, and Download Report. Reanalyze Resume recomputes the same current private review via the existing CSRF-protected POST. Replace/delete the PDF in Resume Center; revisit ATS or reanalyze to see current state. A scanned or empty PDF gives the explicit text-unavailable state and no fake score.

For optional job text comparison use a fictional pasted job description, e.g. “JavaScript, SQL, Git and Java required.” Compare known terms. Literal exact term boundaries distinguish Java vs JavaScript; if JavaScript is detected in your existing profile/PDF evidence, Java is not assumed. Only terms already assessed from the role rubric or profile are compared. Grouped alternative labels, ambiguous one-character skills and unknown job requirements are skipped; conflicting term evidence remains unassessed. The comparison does not calculate a fit score, prove requirements, or infer skills. It remains in browser memory; editing the JD clears its result, Clear resets both, and reanalyzing clears stale results. The downloaded report contains the local PDF checklist, not the pasted job description. The role/profile terms are inferred from existing PDF extraction, not direct verification of a real employer's ATS.

## Safety and scope
Uses only existing /api/resume-analysis/me GET and CSRF-protected POST, with the signed-in session. No localStorage tokens, raw PDF extraction changes, account-id parameters, external API, paid service or pasted JD transmission. Browser comparison is bounded to 5,000 characters, uses normalized literal boundary matching, and runs only when explicitly clicked. No new backend routes or model calls; old external ATS/AI routes remain gated. Suggestions to use normal headings, selectable text, consistent readable fonts and verify reading order are manual tips, not verified visual assessments. Never add a keyword merely because it is suggested unless you can demonstrate the skill.

## Verification
Vite production build succeeded (2,306 modules) and all 19 frontend Node tests passed, including three new tests for evidence-only values, heading count, literal known-term matching, Java vs JavaScript, C++ vs C, ambiguous and unsupported states, and bounded JD input. Forward and reverse patch checks passed on the exact Career Intelligence baseline. Backend source unchanged; existing synthetic backend regression suite remains verified. Windows staging visual/smoke test remains.
