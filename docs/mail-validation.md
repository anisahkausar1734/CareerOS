# Closed loopback email validation (not student production)

The normal CareerOS local configuration is unchanged. The hosted synthetic pilot remains closed to email delivery, registration, and recovery. This separate profile is only for an owner-approved test of actual verification and recovery in one to three controlled mailboxes. Nothing is emailed on startup. A signup, verification resend, or reset requested through the local app can send a real transactional message only to the explicit recipient allowlist. Do not enable it until the steps below have been independently confirmed. Do not use real students, production addresses beyond owner-controlled mailboxes, or existing student databases.

## Before enabling anything

1. Use a dedicated Brevo Free account without payment information. Review [free plan terms](https://help.brevo.com/hc/en-us/articles/208589409-About-Brevo-s-pricing-plans) and [daily send/queue limits](https://help.brevo.com/hc/en-us/articles/208580669-FAQs-What-are-the-limits-of-the-Free-plan). The advertised free limit is 300 per day; excess transactional messages may queue. The application reserves conservative durable budgets of 20 attempts per UTC day and 200 per fixed 30-day epoch window, counting failures, and does not retry automatically. Keep this account dedicated so another integration cannot consume its free allowance.
2. Verify a sender you control in the provider dashboard. Gmail/Yahoo domains cannot be authenticated on your behalf; a sender may be rewritten onto a Brevo address, and actual delivery is not guaranteed. [Sender setup](https://help.brevo.com/hc/en-us/articles/208836149-Create-a-new-sender-From-name-and-From-email). Do not purchase a domain or paid plan for this test.
3. Review mail provider privacy terms and retention as data controller. Under Transactional emails > Retention rules select the minimum one-month event-log retention and **Never store previews** before sending. Under Contacts > Per-contact pixel tracking consent enable that setting and choose **No** for unknown consent. Do not add marketing, analytics, or tracking links. CareerOS sends only the controlled destination address, verification/reset subject, and one-time code, plus its own sender identity. It neither sends other student records nor logs the token. Provider retention and delivery still require independent verification. [Retention settings](https://help.brevo.com/hc/en-us/articles/4415743225746-Configure-a-custom-retention-period-for-your-transactional-logs-and-email-previews) · [Tracking settings](https://help.brevo.com/hc/en-us/articles/37114682102162-About-email-tracking-pixels-and-the-CNIL-recommendation-in-Brevo).
4. Generate a dedicated restricted API key with transactional email write access only; restrict provider authorized IPs to trusted local outbound addresses where feasible. Keep the key in a secret manager or process environment, never in Git, Vite environment variables, chat, screenshots, command output, or shared files. [Key permissions](https://help.brevo.com/hc/en-us/articles/40158277171474-About-API-key-permissions) · [IP restrictions](https://help.brevo.com/hc/en-us/articles/5740111683858-Authorize-and-block-IP-addresses-for-API-and-SMTP-security).
5. Create a dedicated Atlas Free database named `careeros_mail_validation_<suffix>` (lowercase letters, digits or underscores, suffix length 3–35). Use an Atlas database user with only readWrite on that exact database and restrict network access to the local IP. Do not use the staging, hosted, or real-student database. The code verifies URI shape, dedicated database name and TLS options without DNS/network calls; operator must verify actual Atlas permissions. Never use the wildcard IP range.
6. Obtain the actual controlled test mailbox owner's permission to receive account emails. List just that one to three mailboxes. This mode is auth-only: profile creation, document upload, projects, job searches and other student-record APIs are forbidden. It persists a fixed 'Mail validation' display name rather than a supplied name. Explicit attestations are operator checks, not automatic proof of account settings.

## Explicit local-only configuration

Set these **backend process environment** variables privately on a new local test instance (don't overwrite the staging environment):

| Variable | Requirement |
|---|---|
| SPRING_PROFILES_ACTIVE | mail-validation (not hosted-pilot) |
| SERVER_ADDRESS | 127.0.0.1 |
| SPRING_MONGODB_URI | dedicated authenticated mongodb+srv Atlas URI from step 5 |
| CAREEROS_MAIL_VALIDATION_ENABLED | true |
| CAREEROS_RELEASE_MODE | mail-validation |
| CAREEROS_MAIL_VALIDATION_CONTROLLED_RECIPIENT_ACK | true only after step 6 |
| CAREEROS_MAIL_VALIDATION_VERIFIED_SENDER_ACK | true only after step 2 |
| CAREEROS_MAIL_VALIDATION_FREE_PLAN_ACK | true only after step 1 |
| CAREEROS_MAIL_VALIDATION_PRIVACY_SETTINGS_ACK | true only after step 3 |
| CAREEROS_MAIL_VALIDATION_SENDER | verified owner-controlled sender |
| CAREEROS_MAIL_VALIDATION_RECIPIENTS | 1–3 comma-separated controlled addresses (reserved test addresses rejected for actual delivery) |
| CAREEROS_MAIL_VALIDATION_API_KEY | dedicated key from step 4 |
| CAREEROS_AUTH_MAILPIT_ENABLED | false |
| CAREEROS_AUTH_ALLOW_UNVERIFIED_LOCAL | false |
| CAREEROS_PRIVACY_SINGLE_INSTANCE_ERASE | false |
| CAREEROS_HOSTED_PILOT_ENABLED | false |

Do not set separate Mongo database, username, password, host, port or authentication-database overrides. Use only the validated TLS SRV URI. For local frontend use the existing development Vite server on loopback; do not expose either server or use public proxy/tunnel. Do not place the above secrets into the frontend. Start backend with the existing wrapper and frontend in a separate terminal. Do not test via Render.

## Test the real inbox only after separate approval

- Run automated local tests first; these use fake transport and synthetic fixtures, no network:
  `.mvnw.cmd '-Dtest=MailValidationPolicyTest,MailValidationAccountTest,MailValidationMethodGateTest,MailValidationWorkflowMvcTest,BrevoMailTransportTest,AccountIsolationTests,HostedPilotPolicyTest' test`.
- When the approved mailbox holder is ready, make a synthetic signup using that approved mailbox and a new local-test-only password. Verification codes are one use, expire in 30 minutes; reset codes expire in 15 minutes. Never share either code.
- Verify through the local Vite screen, sign in to the dedicated Account Security page (no student workspace), request recovery, and check that the prior password/session becomes invalid. No sensitive content in screenshots.
- Unapproved email signup/request receives the same generic acknowledgement without creating a user or accessing mail. Attempted login must fail. Confirm protected access remains denied.
- Treat an API 201 as provider acceptance, not proof of inbox delivery. An actual controlled mailbox receipt is required to validate mail. Brevo [sandbox mode](https://developers.brevo.com/docs/using-sandbox-mode) can validate request format without mail or mail logs, but isn't wired into CareerOS and cannot verify receipt. No automatic tests call Brevo.
- Stop the local test, unset the feature and its secrets, revoke the dedicated key if finished, review/delete the dedicated test database only with explicit owner approval, and do not turn on production signup. This milestone does not solve publicly hosted verification/recovery, provider privacy assessment, timing enumeration defenses for public registration, multi-instance sessions, or real-student operational readiness.

Code: the policy checks startup configuration, guards registration/login/email requests/token consumption, and chooses exactly one delivery implementation. Transport uses fixed HTTPS endpoint, redirect denial, no response body retention or retry, no browser-visible secret, and per-recipient tracking consent false. Generic API responses intentionally avoid disclosing whether a mailbox/account exists. Existing hosted and local Mailpit paths remain independent.
