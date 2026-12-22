# CareerOS — local Resume Analysis incremental upgrade

Requires the prior combined account/JSearch, Skill Gap and Career Roadmap patches. It does not change the public demo or publish the app.

## Apply on Windows
Stop the backend and frontend with Ctrl+C in the existing PowerShell windows; keep them open to preserve your staging environment.
From the CareerOS repo root:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-ResumeReview-incremental.patch"
git apply --check $patch
# Only if the check passes:
git apply $patch
```
In the existing backend terminal:
```powershell
.\mvnw.cmd -Dtest=AccountIsolationTests,LocalSkillGapServiceTests test
.\mvnw.cmd spring-boot:run
```
In the existing frontend terminal:
```powershell
npm run build
npm run dev
```

## Test with fictional information
1. Sign in to a fictional staging account. Open Resume Center using the sidebar. The /resume, /resume-center and /resume-analysis paths all show this same rich local review.
2. Before uploading, expect a helpful empty state with no scores. Create a PDF from a text editor containing:
   - Fictional Student
   - fake@example.test
   - Education (on its own line)
   - Technical Skills (on its own line)
   - Python, SQL, JavaScript
   - Projects (on its own line)
   - Built a small test project
   Use an AI/ML Engineer profile with practiced Python, SQL and Java. Upload the PDF. Expect 100% for the five document checklist signals, 17% role terms, 67% declared terms (JavaScript is not Java). These are explicitly **not** ATS or hiring scores.
3. Check the strengths, gaps, snapshot and next milestone. Download the review text file and original PDF; open Skill Gap or Career Roadmap. Reanalyze; unchanged inputs yield unchanged results.
4. Change the target role or practiced skills; reopen the Resume Center. New coverage reflects the current profile automatically. Replace the PDF; new scores immediately reflect that document.
5. Use another fictional account. It must not see the first account's PDF or review. Upload a PDF with no extractable text: expect an explicit text-unavailable state and no invented scores. Delete the PDF in the account that owns it; the review returns to the empty state.

## What was wrong and what changed
The original rich ResumeCenterPage used /api/resume-analysis/{email}, while a different older page called /api/resumes/analyze/{email}; routes had drifted apart. The former AI implementation sent private PDF text/profile to Gemini and cached the results by email; this did not prove valid analysis for updated inputs. Legacy endpoints are left gated, not reactivated.

The new authenticated GET and POST /api/resume-analysis/me derive review only from the signed-in account's private PDF extraction and profile. GET is read-only, POST explicitly reanalyzes with CSRF protection; neither writes a derived cache or sends data externally. No old scores are read, no resume text is returned or logged, no readiness field is mutated. The review is computed from current inputs each time, so replacing/deleting a PDF or editing a profile invalidates the old result automatically on refresh/navigation. Original private upload/download/delete controls remain account-scoped.

Five document signals are weighted 20 points each: contact email, Education heading, Skills heading, Project/Experience heading, and action vocabulary. These are literal text checks, not quality verification. Role term coverage counts detected requirements divided by reviewed role requirements (unweighted; distinct from weighted Skill Gap). Profile coverage counts detected declared terms divided by declarations. Curated aliases are matched with token boundaries (Java is not JavaScript); one-character ambiguous terms aren't automatically matched. Both term scores are null when their input is absent/unreviewed. Spelling, synonyms, PDF structure, or images can cause missed matches. The score may be high on a low-quality document; it is not an actual ATS score, employer opinion, proof of skills, or job readiness probability.

Resume dashboard labels were adapted to the local heuristic, not legacy ATS, and no other gated module has been enabled. Production privacy and release gates remain unchanged.

## Validation
Vite production build (2,865 modules) and two existing Node origin tests passed. Backend MVC tests use invented PDFs generated in tests, real PDF extraction, signed-in synthetic sessions and in-memory repository doubles (not live Atlas). Run the Maven suite before restarting and use the smoke test in Windows staging. No real student PDF, live model or external API was used.
