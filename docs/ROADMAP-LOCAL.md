# CareerOS — local career roadmap (incremental upgrade)

Requires the previously installed combined account/JSearch patch **and** CareerOS Skill Gap incremental patch. This is not a replacement repository. The public sample-only site is unchanged.

## Apply on Windows
1. Stop the frontend and backend with Ctrl+C in their existing PowerShell windows; keep the windows open so the staging environment variables remain available.
2. From the CareerOS repository root, after downloading the patch:
   ```powershell
   $patch = "$env:USERPROFILE\Downloads\CareerOS-Roadmap-incremental.patch"
   git apply --check $patch
   # Run only after check succeeds:
   git apply $patch
   ```
3. In the existing backend PowerShell:
   ```powershell
   .\mvnw.cmd -Dtest=AccountIsolationTests,LocalSkillGapServiceTests test
   .\mvnw.cmd spring-boot:run
   ```
4. In the existing frontend PowerShell:
   ```powershell
   npm run build
   npm run dev
   ```
5. Sign in with your **fictional staging account**. Open Skill Gap and click **View Career Roadmap**. Alternatively use the Career Roadmap sidebar link.

## Smoke test
- AI/ML Engineer with Python and SQL should begin with Git, then Statistics, before specialization; a build and review milestone are always present.
- Check one milestone; reload. Count/percentage and checkbox should remain saved.
- Uncheck it; reload. The change should remain saved.
- Sign into a separate fictional account with the same target and skills. Its progress starts separately.
- For the first account, declare the first missing skill (e.g. Git) in the profile; revisit the roadmap. The corresponding gap is gone, and the denominator reflects the current plan. Checking an item on the roadmap does **not** silently add it to your skill profile.
- Switch role (e.g. Backend Developer), then switch back. Each role's still-relevant checks are separate. A previously removed milestone may return with its prior check if a declared skill is removed.
- Blank or unsupported goals and no declared skills give a profile guidance state, not fictional zero readiness.

## How it works
- The existing local Skill Gap service generates a versioned, weighted role rubric. Roadmap uses only current role and declared skills; foundational gaps precede specialization, followed by a project milestone and evidence review.
- The server supplies milestone identifiers from version/category/label. A plan token changes when the normalized role/skill inputs change. A stale progress submission returns HTTP 409; an unknown milestone is rejected. The frontend refreshes rather than pretending the save succeeded.
- GET /api/roadmap/me and POST /api/roadmap/me/progress use the signed-in principal; the POST is CSRF protected. Request contents never select a student's account. Responses are no-store.
- MongoDB creates the dedicated `local_roadmap_completions` collection on its first check. Each row uses a server-generated key derived from account, canonical role, milestone and roadmap version. The account, role and milestone are recorded privately for potential deletion or migration. Saving/removing one row cannot overwrite unrelated milestone checks. No old AI-generated roadmap data is read or modified. No API key is needed.
- Coverage is distinct from the fraction of current milestones explicitly checked: neither means job readiness, a verified skill, or a hiring prediction. No fixed time estimate is fabricated. Suggested projects and resources come from the local rubric rather than live external services.
- Existing legacy roadmap generation, AI project blueprints, and other unreviewed integrations remain behind the local API release gate. There is no real resume access or external transmission. Do not remove production safety gates.

## Validation
Vite production build passed in the isolated review checkout. Backend tests use synthetic session accounts with repository doubles, so they exercise the actual controller/filter/service boundary but are not a live Atlas persistence test. Run the above Maven suite and the browser smoke test against your own staging database. No live student information or actual external service was used.
