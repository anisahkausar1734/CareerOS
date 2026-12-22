# CareerOS: local-to-deployment milestone

This review targets GitHub `main` at commit `01022a2`. It preserves the original repository: nothing is pushed or publicly deployed. The current backend explicitly permits anonymous profile, resume, application, admin and AI endpoints. **Do not expose this implementation on a public network or connect a production database.** We should use synthetic users only for developer tests.

## What changed and why

- **Linux build paths:** Login and Register imported `authService` with a capital `S`, but the actual file is `authservice.js`. Windows often treats these as the same filename; Linux does not.
- **One API origin:** all 70 hard-coded localhost API references across 30 source files now use `VITE_API_ORIGIN` from `frontend/src/config/apiOrigin.js`. It defaults to `http://localhost:8080`. Paths such as `/api/student-profile/...` continue to be supplied by callers. Browser-visible Vite variables are never secret storage.
- **Frontend runtime and routes:** Vite 8 requires Node 20.19+ on the 20 line or Node 22.12+. `vercel.json` enables direct navigation to React Router pages instead of returning a hosting 404. No Vercel project was created.
- **Environment settings:** backend `application.yml` supplies Java server address/port, MongoDB URI and optional integration configuration via environment variables. Secrets belong in local/private environment configuration, never Git or browser variables. Do not share secret values in chat.
- **Local-only gate:** Spring binds to loopback; `SecurityConfig` refuses non-loopback server addresses and browser origins. This is intentionally not full authentication. Do not remove the gate until the acceptance tests below are implemented and pass.
- **README:** current dependencies use MongoDB, not MySQL, and the login workflow does not yet implement proper server-side access control or JWT. The README should describe behavior, not future intentions as completed facts.

## Run locally (Windows PowerShell)

Prerequisites: JDK 17 or 21, compatible Node, a local MongoDB development instance. The repository includes a Maven wrapper; no global Maven installation is required. Work only against a fresh synthetic database named `careeros`. Do not connect a database with real users.

Terminal 1:

```powershell
cd backend
$env:MONGODB_URI = 'mongodb://127.0.0.1:27017/careeros'
.\mvnw.cmd spring-boot:run
```

Terminal 2:

```powershell
cd frontend
npm ci
npm run dev
```

Open the local Vite URL (normally `http://localhost:5173`). Confirm backend `GET http://localhost:8080/api/auth/test` is reachable. To run the configuration unit test and production bundle:

```powershell
cd frontend
node --test tests/apiOrigin.test.js
npm run build
```

Verify backend package with `cd backend; .\mvnw.cmd -DskipTests package`. The existing Spring context test needs a properly configured isolated database and other runtime settings; do not mistake packaging without tests for end-to-end validation.

## Development environment names (values not included)

- `MONGODB_URI`, `PORT`, `SERVER_ADDRESS` (loopback only), `CAREEROS_ALLOWED_ORIGINS` (loopback only).
- `GEMINI_API_KEY`, `YOUTUBE_API_KEY`, `ADZUNA_APP_ID`, `ADZUNA_API_KEY`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`. Leave integration keys unset until testing each feature with an approved test account and cost controls. Blank keys do not verify functionality; external requests must fail sensibly.
- `VITE_API_ORIGIN` is a **public** origin, e.g. `http://localhost:8080`, not a database connection string. Do not add any private secret to browser variables.

## Public-release gate: next engineering milestone

1. **Identity:** have the backend establish a verified session or a properly signed, expiring credential after a successful password check. Derive the user identity from the session/token, not an email supplied in the URL, request body, or browser localStorage. Use the server for role checks and implement logout/session expiry.
2. **Authorization:** deny anonymous access to profile, resume, application, admin and AI endpoints. Check the owner of each resource ID on reads, updates and deletes. Limit admin actions to authorized staff. Do not grant an admin role from client input.
3. **Two-user isolation tests:** create synthetic user A and user B, confirm A can view/update their own profile and uploaded test resume but cannot view/update/delete B's profile, resume or applications by modifying a URL or ID. Anonymous requests should receive 401/403; A's admin request should receive 403. Only authenticated/authorized users may trigger billable AI requests.
4. **Privacy and cost:** set upload file type/size limits, validate input, set timeouts/rate limits on external services, and avoid logging personal resume text or keys. Verify no private secrets or real user data are present in Git history or the tracked archives. The repository contains several ZIP files; inspect their *filenames* safely, do not post contents or credentials. If credentials were ever exposed, rotate them.
5. **End-to-end smoke test:** sign up, log in, save own profile, upload a fabricated resume, run a single career analysis, visit dashboard, refresh a deep-linked route, and confirm network calls go to the configured backend. Verify failure handling with no database and unavailable AI integration. Repeat two-user access control tests.
6. **Release only after the above pass:** create a private preview/test deployment (example: Vercel for React, Dockerized Java service on Render, a separate test MongoDB Atlas database). Configure exact production frontend origin, HTTPS, host port, secure environment variables and health check. Validate the service before lifting the local gate. Keep spending disabled or capped; never put real job applicants' resumes in demo environments. A launch with real data is a separate approval step.

For a portfolio, a small, reliable, secure core journey is preferable to a page full of unfinished features. Focus on login, profile and resume/skill-gap reporting, with a clear error message when an integration is unavailable. Document what you personally implemented and can demonstrate.

## Results from the isolated review

- `npm ci` and `npm run build` succeeded on Node 24; Vite transformed 2,864 modules. One nonfatal size warning remains (the main minified JS bundle is about 1.08 MB, 291 KB gzip); consider route-level lazy loading later.
- Two API-origin tests passed. Every relative frontend import resolved using exact Linux file casing, and only the shared configuration retains the localhost fallback.
- Local production preview returned HTTP 200 and the expected entry HTML for `/`, `/register` and `/dashboard`. The actual registration, login, dashboard and external services are **not** verified by this shell-level smoke test.
- The patch passed whitespace and reverse-application checks. The initial Maven packaging run failed to reach Maven Central due to DNS, so no successful backend packaging or runtime claim is made here. Dependency downloads through the configured proxy were subsequently available and a retry was underway when this guide was prepared.
- Archive filename listing found `backend.zip` includes both `backend/src/main/resources/application.properties` and `backend/target/classes/application.properties`. Their contents were not inspected. Check those privately to establish whether secrets were ever included; revoke/rotate any exposed values, delete unnecessary archives and clean history if necessary. Simply adding a `.gitignore` rule does not remove secrets already committed.

The patch is based on commit `01022a2`. If you review it yourself in a clean checkout of that commit, use `git apply --check CareerOS-deployment-milestone.patch` before `git apply CareerOS-deployment-milestone.patch`. Do not apply blindly over uncommitted work; the Dot can help reconcile changes in your existing checkout.
