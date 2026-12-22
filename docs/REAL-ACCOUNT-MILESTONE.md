# CareerOS | Real-account security milestone (local, not deployed)

## Scope and decision
Personal email + password accounts; student ID is optional, self-reported and private in the student's profile. It is never the authentication principal, never a public lookup key, and never evidence of university verification. The sample-only public portfolio site is separate and unchanged. This patch is based on public GitHub commit `01022a2` and includes prior deployment-readiness changes. It has not been pushed or deployed.

## Implemented
- Login now establishes a server-side session with a new session ID after validating a BCrypt password. Browser receives an HttpOnly SameSite=Lax session cookie; local HTTP has Secure=false, future HTTPS must enable Secure. Credentials and identity are not persisted in browser storage.<br>
- The frontend obtains its current identity from `/api/auth/me`. Every state-changing request needs the server CSRF token from `/api/auth/csrf`. Logout invalidates the server session. Signup forces STUDENT and ignores client role input. Admin endpoints are denied for all accounts. Email normalization, length checks, passwords of at least 12 characters/max 72 UTF-8 bytes, generic login errors, unique email indexes, and bounded process-local auth attempt limiting are implemented.
- Account-owned emails are compared against server identity (not trusted from the client) across existing email-addressed routes. Project, application, interview-session and refinement-version IDs receive ownership checks; interview history is queried by the signed-in email. Nonexistent or other-account records receive the same not-found response. Student ID is 1–40 characters of letters/digits/`.` `_` `/` `-`, optional, and excluded from default model string logging. Password hash and PDF bytes/text are excluded from JSON serialization where those model objects are accidentally serialized.
- Private resume upload now accepts only a readable, unencrypted PDF of at most 2 MB/10 pages and at most 100,000 extracted characters. PDF bytes and text stay in the account's MongoDB record, no Cloudinary upload. Authenticated `/api/resumes/file` returns the signed-in account's file as attachment with no-store. The app no longer returns old public URLs; existing legacy users must privately re-upload after the migration/retention plan. File names are normalized. The client cannot set its own resume-presence flag.
- Explicit allowlist enables only reviewed local APIs. External AI, live job searches, GitHub analysis, and other unreviewed modules return a clear unavailable response; UI explains why. The Gemini, Adzuna, YouTube and old Cloudinary service entry points also fail closed. The initial localhost-only bind/CORS release gate remains in place.
- Added `AccountIsolationTests`: real Spring MVC security filters/controllers and selected real services with synthetic in-memory repository doubles. It tests guest/CSRF rejection, signup forced role, password hashing, login session rotation, two-user profile and student-ID privacy, wrong-owner email and ID requests, admin denial, private file upload/invalid file/size checks, same-account downloads, project/refinement ownership, interview-history scope, integration disabled and logout. These are not a live MongoDB/infrastructure verification.

## Verify on Windows, without any real student data
Install a full JDK 17 or 21 (both `java` and `javac` available). Use a compatible Node version (20.19+ on 20 line, or >=22.12). Work in an isolated checkout; do not overwrite local edits or use a real student database. Rotate exposed credentials first if applicable. Never send passwords or API keys in messages, put them in Git, or use old configuration archives.

```powershell
java -version
javac -version
cd backend
.\mvnw.cmd -Dtest=AccountIsolationTests test
.\mvnw.cmd -DskipTests package
```

For end-to-end local testing start an isolated MongoDB instance on loopback and a brand-new `careeros_local_test` database. In one terminal, with working full JDK:

```powershell
cd backend
$env:MONGODB_URI = 'mongodb://127.0.0.1:27017/careeros_local_test'
$env:SERVER_ADDRESS = '127.0.0.1'
$env:CAREEROS_COOKIE_SECURE = 'false'
.\mvnw.cmd spring-boot:run
```

Another terminal:

```powershell
cd frontend
npm ci
npm run build
npm run dev
```

Open `http://localhost:5173` (or the exact Vite URL). Create two **fictional** accounts using reserved example.test emails and synthetic passwords. Sign in, complete profile with fake IDs (e.g. `SYNTH-001` and `SYNTH-002`), refresh, confirm identity is retained by the session; create one fictional application and upload a fabricated PDF. Confirm own download succeeds, B cannot access A's profile or resume by changing the path, B cannot update/delete A's application ID, unauthenticated requests fail, logout invalidates session, admin denied. Verify no old identity/token keys reappear in localStorage, and no external providers are called. Do not reuse passwords. Check browser cookie HttpOnly and SameSite; test Secure=true only under HTTPS.

## Must complete before public registration with real students
1. Verify personal email ownership via a reviewed email provider and time-limited single-use token; implement secure password recovery, rate limiting across all instances, session revocation, and durable session storage or single-instance operational policy. Current rate limiter resets on restart and is process-local. Current email and student ID are self-reported. Account revocation and abuse monitoring still need implementation.
2. Production data controls: real database access/TLS, backups, retention and account/data deletion, restoration test, private access, index/legacy email migration, breach response. Encrypt secrets and enforce least privilege. Test persistent MongoDB using synthetic data; repository doubles are not proof of production persistence. Avoid existing production database until migration and legacy public-URL cleanup reviewed.
3. Confirm the old public `backend.zip` archive did not expose application.properties secrets; inspect locally only. Rotate any exposed credentials and remove obsolete archives/history as appropriate. Old Cloudinary uploads may still be externally reachable and need separate cleanup; this patch stops new uploads and hides returned legacy URLs but does not delete remote data. PDF parsing should be sandboxed/scanned against malicious inputs, with parser/time/quota/rate limits beyond size/type/page checks.
4. Consent/privacy notice and explicit opt-in for each external service (especially any AI processing of resume/profile data), redact identifying fields, test with synthetic cases and cost/timeout limits. Do not simply remove the integration gate: review service calls, debug logging, data sharing and per-endpoint ownership. The demo should remain sample-only. Live AI, job and GitHub integrations are deliberately disabled now.
5. Deploy separately, initially private, with secure HTTPS cookie and same-origin React/Spring hosting ideally. Implement and test a suitable Docker build/static route fallback if selected, then pass real end-to-end synthetic ownership and isolation tests before lifting localhost-only guard. Public launch is a distinct release decision, not implied by a local build.

This milestone is real-authentication groundwork, not a claim that live CareerOS or production student onboarding is ready.

## Verified local build and test result

- Vite production build: **PASS** (2,866 modules transformed; 758 KB JavaScript, 219 KB gzip; non-fatal bundle size warning). This confirms a compiled frontend, not a browser-tested login against a live server/database.
- Java main compilation: **PASS**, 379 Java source files. The isolated cloud has Java 21's compiler module but lacks the full JDK release metadata, so only in that isolated test environment we used `-Dmaven.compiler.release= -Dmaven.compiler.source=17 -Dmaven.compiler.target=17`. Use a full supported JDK and the standard wrapper commands on Windows for authoritative runtime compatibility.
- Targeted `AccountIsolationTests`: **PASS**, 1 comprehensive scenario, 0 failures, 0 errors, 0 skipped. The standard Mockito subclass mock maker is selected in `src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker` because the sandbox does not support Mockito's inline self-attaching agent. Tests ran with real MVC filters/controllers/services and fictional in-memory repository doubles. No real MongoDB connection, external data request, browser login against live services, email delivery or real student ID was tested.
- HTTPS production hosting, persistent database integration, release privacy/security audit, verified email ownership and password recovery, and all third-party integrations remain blocked or unverified. Public sample site remains unchanged. Keep the local-only release gate.
