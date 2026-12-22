# CareerOS | Restore Skill Gap Analysis (local, incremental)

## What this changes

This is an **incremental** patch against the tested combined authentication + JSearch version you already applied, not a replacement for that patch. It touches only the Skill Gap module and its tests/allowlist. The real student account, CSRF and JSearch safeguards remain in place. The original public demo and user's Windows checkout were not changed by the Dot.

- `/skill-gap` restores the original purple-and-white report layout: summary cards, top gaps, matched and core requirements, foundation/advanced gaps, learning sequence, rule-generated guidance, projects, resource and certification guidance, and a truthful learning-order link. Loading/retry and incomplete/unsupported role states do not display fake 0% or 60% results.
- A versioned local role rubric (`role-coverage-v1`) accepts supported role aliases and deduplicates declared skills using explicit aliases. It calculates `100 × matched weighted requirements / total weighted requirements`, rounded to the nearest integer. Foundations weigh 2; later/specialization requirements weigh 1. Java and JavaScript are distinct; a frontend language is not automatically counted as a backend runtime. Coverage is self-reported and is not tested proficiency, hiring probability, ATS score, employer requirements, or a job-ready time estimate.
- Supported roles: AI/ML Engineer, Backend Engineer, Full-stack Engineer, Frontend Engineer, Software Engineer, Data Scientist, Data Analyst, Data Engineer, DevOps Engineer, Cybersecurity Engineer, Mobile Engineer. Examples of aliases: AI Engineer, ML Engineer, Backend Developer, Full Stack Developer, Software Developer, Data Science. A role outside the curated rubric is explicitly unsupported, not silently assigned a different role.
- A missing role, missing profile, or no declared skills shows a clear action rather than making up a score. All valid results are derived from the student's currently entered profile skill set, not from fabricated student data. No resume text, email, student ID, real job-provider data or external AI service is sent. No Gemini or paid key is needed for Skill Gap Analysis. The generic recommendations are practice examples, not promises of a specific certification, cost, current job opening or hiring outcome.
- Session-owned `GET /api/career/skill-gap/me` computes a fresh read-only report; `POST /api/career/skill-gap/me` (CSRF-protected) explicitly saves a valid report in the student's existing `skill_gap_analysis` collection. A legacy email path is also guarded for the signed-in owner only. There is no anonymous or cross-account analysis. Save replaces only that account's record; the versioned input fingerprint indicates if current declared skills/goal differ from its saved report. Existing legacy AI results are not reused. Save does not alter `StudentProfile.careerReadiness`, manufacture a workflow-readiness score or mark failed analysis complete. Dashboard workflow reporting and the separate AI roadmap remain separate tasks. The CTA now scrolls to the actual suggested learning order.

## Apply in the existing Windows staging checkout

Keep the same PowerShell windows and Atlas staging environment values that already work. Do **not** paste or print your database URI, API keys or real user data. You do not need to create another Atlas database, change your login accounts, reinstall frontend dependencies or reapply the previous combined patch.

1. Stop both running development processes using **Ctrl+C** in each of their existing terminals (one backend, one frontend). This stops the apps, not your Atlas cluster. Keep the terminals open so their current environment variables remain available.
2. In a separate PowerShell (repository root, the same folder containing `backend` and `frontend`), download `CareerOS-SkillGap-incremental.patch` from the chat/Library into Downloads. Check the existing working state; preserve your own edits. The `git apply --check` step must pass before applying; if it fails, stop and show the error instead of forcing it.

```powershell
# From the CareerOS repository root
 git status --short
 $patch = "$env:USERPROFILE\Downloads\CareerOS-SkillGap-incremental.patch"
 git apply --check $patch
 # Only when the check completes successfully:
 git apply $patch
```

3. In your **existing backend terminal** (inside `backend`, preserving its Atlas and JSearch environment variables), run the targeted synthetic tests and restart after they pass. A full JDK 17 or 21 is required. The tests use fictional mocked repositories; they never make live Atlas/JSearch/Gemini calls.

```powershell
.\mvnw.cmd -Dtest=LocalSkillGapServiceTests,AccountIsolationTests test
# After a successful test run:
.\mvnw.cmd spring-boot:run
```

4. In your **existing frontend terminal** (inside `frontend`), use your installed dependencies and restart Vite. No new npm packages were added; only run `npm ci` if your node_modules folder is missing.

```powershell
npm run build
# After the build succeeds:
npm run dev
```

5. Use your existing fictional staging accounts (not real student data) to verify. In Profile Edit, save supported role **AI/ML Engineer** and pretend skills `Python, SQL, JavaScript, Machine Learning`. Skill Gap should show **32%** (6 weighted points of 19; JavaScript is outside that role rubric), 3 matched requirements; learning order starts with missing Git. Click **Save this report** and reload; it should show saved privately. Change the profile skills and refresh; the save status should reset until you save the updated report. Choose an unsupported target role and confirm the page asks for a supported role with no score. Repeat with the second fictional user, role **Backend Developer** and skills `Java, SQL, Git, REST API, DSA, Testing, MySQL, Docker`; expect **79%**. Each report must remain account-owned; another user may not retrieve the legacy path with the first account's email. Sign out and confirm the protected page is inaccessible. Existing JSearch behavior should be unaffected.

If a previously edited SkillGap file has conflicts, ask for help reconciling rather than applying with `--reject` or overwriting your own work. This is a local, reversible feature restoration; the public portfolio/demo and all startup/privacy gates remain unchanged.

## Test evidence and boundaries

The dependency-free Java test `RoleRubricSmoke` compiled and **passed 10 assertions**, exercising the exact rubric calculator used by the service, including role aliases, duplicate skills, Java vs JavaScript, two distinct role scores, unsupported roles and absence of cross-context double credit. New `LocalSkillGapServiceTests` and an additional `AccountIsolationTests` MVC scenario cover current-vs-saved reports, missing/unsupported inputs, guest/cross-account/CSRF checks, and no AI/job provider interactions. Full Spring and frontend build verdicts are reported separately once available; do not infer an end-to-end Atlas or browser test from deterministic unit coverage.

Verified so far: React Vite production build succeeded (2,866 modules; nonfatal bundle-size warning), and both existing frontend tests passed. The incremental patch passes whitespace/reverse-application checks and a clean `git apply --check` against the combined source checkout. Full Maven integration-test run is still separate; no live Atlas, browser login or external service was exercised in these checks.
