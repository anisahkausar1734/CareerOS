# JSearch free-plan quota and optional description review (local only)

Official OpenWeb Ninja sources checked: [JSearch pricing](https://www.openwebninja.com/api/jsearch)
lists 200 Basic requests/month; [free-plan FAQ](https://www.openwebninja.com/help/free-plan)
states no card, hard stop, and renewal on subscription date; [429 FAQ](https://www.openwebninja.com/help/429-too-many-requests)
states the portal quota stops until the next billing month; [request counting](https://www.openwebninja.com/help/what-counts-as-a-request)
states search-v2 consumes one credit per result page. CareerOS requests one
page and never retries provider errors. Do not enable on paid/overage plans.

Live misses require an explicitly confirmed free hard-limit plan, API key and
these operator settings, taken from the actual dashboard (never guess a reset):

- `JSEARCH_DAILY_CAP`: 1–5 UTC-day attempts, default 5.
- `JSEARCH_CYCLE_CAP`: 1–180 verified billing-cycle attempts, default 180.
- `JSEARCH_BILLING_CYCLE_START` and `JSEARCH_BILLING_CYCLE_END`: exact UTC ISO
  instants delimiting current [start,end) monthly interval (27–32 days; whole
  seconds). Leave blank if the actual interval is unknown. At expiry, no
  automatic guessed renewal: verify dashboard and set new interval, then restart.
- `JSEARCH_BILLING_CYCLE_USED`: current verified provider-used count when
  enabling/updating this interval (0–200), required. Use actual dashboard,
  not a guessed zero. A lower value cannot refund local reservations.

The Mongo budget collection retains prior UTC-day counters plus a shared
billing-cycle ledger. Do not delete/reset it on restart, restore, key change
or configuration change. Non-overlapping intervals can roll over only after
the old end; overlapping or malformed data fail closed. Conservative initial
cycle use is max(dashboard-used, overlapping historical daily attempts).
Each attempted external page reserves both UTC day and cycle credit first;
a partial failure burns credit rather than permitting an unsafe request.
Provider 429 marks cycle blocked durably; cached hits still work without
reservations and are labeled with fetched/expiry times. If block persistence
fails, that process stops live misses until restart; the independent provider
hard-limit plan remains mandatory. No quota guarantees for other apps or
unreconciled backup restores; reserve margin and use dashboard.

Provider description is **default off**. Only after reviewing applicable
upstream-source rights/terms, set `JSEARCH_REVIEW_PROVIDER_DESCRIPTION=true`.
See [OpenWeb Ninja Terms](https://www.openwebninja.com/terms) (API Data product
use limited to granted rights, source rights/consents remain operator
responsibility, not a standalone replica). Optional `providerDescription`
and `providerDescriptionTruncated` contain bounded sanitized plain text
(maximum 5000 UTF-16 characters before sanitization) from the same search
response only. Render as text, never HTML. Truncation means incomplete; no
requirements completeness or publisher verification implied. Existing
generic description remains unchanged; no additional API call, durable
description record, applicant data transmission or raw logging. Existing
12-hour in-memory listing cache only; disable and restart to clear.
