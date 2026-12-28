# Application Tracker — core lifecycle and scope
This is a first integrated increment of the approved 95-section specification, not a claim that every future feature is complete. All records belong to the signed-in account. No external search, automatic submissions, recruiter contact or external notifications are performed. Existing students can retain old records without invented dates, opportunity types or status history.

## Core design
One application collection, existing owner authorization, optional type (legacy unknown), priority, dates, source/location, archive flag, explicit student-recorded status changes, revision-based concurrency control, bounded tasks, recruitment rounds and offer terms. All six views derive from the same records. The app provides manual entry and metadata-only Save Opportunity integration. No job-search credit is required for tracker operations. Calendar export contains date-only events; import into a calendar service is the student's explicit choice.

## 95-section scope matrix
| Sections | Scope in core increment / boundary |
| --- | --- |
| 1–4 | Unified private lifecycle for internships/jobs/other; actionable context. Full end-to-end career workspace remains staged. |
| 5–7 | Compact header, six internal views, shared opportunity type filter, both internship/job and other; no duplicate sidebar. |
| 8–9 | Record-derived dashboard and dated priorities; date-driven reminders while viewing, no reliable background notification. |
| 10–12 | Manual form and CareerOS Save metadata, optional details; unknown dates and values remain unknown. Automatic employer lookup/attachments not implemented. |
| 13–16 | Internship, employment and other categories with common structured fields; specialized campus/research/compensation/academic fields not yet structured; record actual details in notes/tasks/rounds. |
| 17 | Existing Analyze an Opportunity remains sole analyzer; no durable listing requirements/analysis snapshot yet. |
| 18–19 | Account ownership, existing deterministic listing ID and probable duplicate conflict; no auto-merge. Uncertain manual duplicate override and concurrency-safe alternate recruitment-cycle identity deferred. |
| 20–23 | Extended status set, explicit status updates with bounded actual history, search/sort/filter list, board with accessible status select instead of drag-and-drop. |
| 24–26 | Date-only monthly calendar and events list; individual workspace with overview, tasks, rounds, offer and history. No timezone/time scheduling or dedicated URL workspace yet. |
| 27–29 | Recorded status, dates, notes and actual tasks/rounds/offer overview; assessment integration and stage-aware profile personalization remain follow-up, no guessed eligibility. |
| 30 | Student-created task checklist, completion count; dynamic checklist generation not yet included. |
| 31–33 | Existing Resume Center/Refinement destinations, no new Resume/document engine. Association/immutable submitted PDF, offer letters/transcripts and arbitrary file upload deferred for privacy/storage/version design. |
| 34–35 | Bounded recruitment rounds, type, date, status and notes; precise scheduling time/timezone, links and attachments remain deferred. |
| 36–38 | Existing Interview Preparation remains independent; contextual handoff, preparation suggestions and dedicated journal deferred; round notes can record actual observations and feedback. |
| 39–41 | Manual preparation/follow-up tasks, dated due priorities; no automatic reminders or background push. |
| 42–45 | Dedicated communications, templates, contacts and sourced company research deferred; notes available, no email/recruiter access. |
| 46–47 | Personal priority; tags, pinning and personal goals deferred. |
| 48 | Validated HTTPS links and explicit original site opening; automated fraud checks deferred, no verified-safe claims. |
| 49–51 | Actual server-stamped bounded status history; archive/restore, notes and actual outcomes. No fabricated missed-response rejection or unsupported reason inference. |
| 52–58 | Offers view, recorded terms, decision/joining dates, lifecycle statuses for acceptance, decline, joining, completion and PPO. Side-by-side terms remain text as entered, no automatic ranking; richer compensation decomposition, written/verbal status, comparison preferences, onboarding and linked PPO deferred. |
| 59–62 | Local record-derived counts, explicit submission cohort, actual observed statuses/rounds, source counts, independent stage counts (not invented intermediate funnel), denominator shown. No forecast. |
| 63–66 | Skill demand, interview learning, immutable submitted-resume conversion analysis and milestone trend insights deferred. |
| 67–69 | Search/status/type/priority/archive and sorting, explicit status/archive/restore/delete; bulk changes, tags/pinning/undo not implemented. |
| 70 | Explicit local CSV and date-only ICS export; no raw notes/contacts/attachments in default exports; report variants deferred. |
| 71 | Existing main dashboard's tracker entry and summary remain available; no additional priorities widget in this increment. |
| 72–73 | Existing profile/project modules remain independent; broader application-bound profile/project context selection deferred. |
| 74–76 | Metadata-only Save Opportunity from recommendations/manual assessment with type/location/source; no extra search request, original links retained. Durable assessments and exact Resume context handoff deferred. |
| 77–83 | CareerOS lavender/charcoal, Lucide, compact responsive views, meaningful statuses and accessible controls; no fabricated empty-state data. |
| 84–89 | Reuse one owner-scoped application record with bounded embedded details, revision checks, explicit saves/errors, private export/deletion scope and no external paid integration. No autosave or new external dependencies. |
| 90 | Email, calendar sync, push, employer integration remain explicitly deferred; native calendar file is not calendar sync. |
| 91–92 | Preserves module roles; discover/record/track/outcome core functional, advanced preparation/document/learning integrations staged. |
| 93–95 | Core feature checklist, scope and verification are explicit; subsequent increments must implement and test remaining requirements without fabricated functionality. |

## Data and operational boundaries
- A status records what the student reports; it does not guarantee actual submission, response, interview attendance, employer verification or selection. Legacy records lack historical stages unless recorded later.
- Dates are student-entered calendar dates, not actual timed meeting invitations. No deadline or alert is sent automatically.
- The application identifier, source ID and owner identity are not client-reassignable. Revision conflicts should prompt refresh/review instead of overwriting newer records. Older client requests are compatibility-only and cannot provide stale snapshots unless they send revision.
- No raw provider description, PDF, recruiter data or other private third-party content was added to the schema. New nested fields are bounded and projected explicitly for private account export; account erasure removes the parent record. The existing hosted/privacy release gate is unchanged.
- This change does not enable production student deployment. Validate locally; do not push or deploy until Anisah explicitly decides.

## Evidence integration follow-up
This follow-up addresses the high-priority portion of sections 17, 28, 31–33, 74–76 and 85–87 that can be implemented without storing additional copies of private documents.

- Explicit student-authored requirements, bounded to 5000 characters, use the existing tracker record and revision control. Reopen the same opportunity in the existing manual Analyzer, or explicitly send known context to existing Resume Refinement. This is an editable, fresh assessment, not a saved historical score. No external fetch, provider search, raw provider description archive, or independent analysis engine is introduced.
- A selected Resume is a reference to an actual private primary or portfolio PDF. The submitted reference is separate and only recorded after student confirmation. Version identity is checked against the original document's exact bytes and recorded revision. A new selection or future replacement never silently changes the submitted reference. A subsequent submission needs an explicit replacement action. This only documents the student's declaration; it does not submit or verify anything with an employer.
- No extra PDF bytes are copied into the tracker. If the original version still exists and matches exactly, an explicit authenticated download may return that same version; if it changed or was deleted the reference remains but the PDF is unavailable. An immutable duplicate of a deleted/replaced PDF is **not** preserved. Actual immutable stored copies would need a concurrency-safe account-wide storage limit, atomic association lifecycle, account/application erasure and backup/restore policy beyond this step.
- The association and document access are private, owner- and revision-scoped and gated out of the synthetic hosted pilot. The original Resume/project/profile data are not changed. Account export includes safe metadata/documented requirements but not PDF contents or private version digests; deleting an application removes its nested references, not the source PDF.
- Remaining work: complete archival submitted-PDF retention and historical association series, general application document attachments, durable contextual analysis snapshots, richer source/document qualification, interview preparation context, communications/contacts, academic/offer-specific structured data and balanced growth analytics. Existing core matrix remains accurate except for the specific evidence/reopen capabilities now added.

## Lifecycle and decision-support follow-up (third increment)
This increment expands approved sections 12–16, 34–44, 46, 52–66 and 67 without creating parallel engines.

- Optional opportunity details organize the real stored opportunity type, location/arrangement, department/requisition, schedule/duration and relevant academic or work information. Unknown remains unset. Institutional policies, eligibility, compensation and conversion promises are not inferred.
- Private professional contacts and communication entries are manual, bounded, owner-scoped and editable. Follow-up dates are student-recorded. Completed, archived or closed follow-ups do not create active dated tasks. No external messaging or mailbox connection. Deterministic editable draft templates do not send anything automatically, claim employer responses, or fabricate student accomplishments.
- Student reflection can be linked to actual recorded recruitment rounds. Topics, observations and employer-provided feedback remain separately labeled. Interview/assessment completion/outcome counts are based on recorded stages; scheduled attendance is not inferred; no confidential question collection is necessary.
- Offer details explicitly record amount, currency, period and basis alongside actual terms. Comparisons are descriptive only. Incompatible or unknown compensation measures are shown as such; no automatic ranking, annualization, tax/take-home estimates, legal interpretation, implied PPO or job guarantee.
- Suggested tasks derive from recorded type and application stage. Students add/complete tasks explicitly; missing optional information is not treated as an eligibility failure or readiness score. Follow-up calendar export remains date-only and excludes contact/communication contents; no reliable background reminders.
- New private lifecycle fields remain local-only; closed hosted synthetic release controls reject direct persistence attempts. Generic record edits omit untouched fields and preserve historical details. Standard CSV export excludes contacts, communications, notes and private reflection; explicit account privacy export contains only allowlisted owner fields. Parent application/account deletion still removes nested private information.
- Not yet implemented: an independent immutable submitted PDF archive, generic uploaded documents, durable assessment snapshots, full application-specific interview engine handoff, timed meeting/time-zone scheduling, email/calendaring synchronization, robust background notifications, structurally richer pay breakdown/negotiation contracts, automatic company lookup, goal and tag/pin history, full cross-application skill/interview/resume-version learning analytics and batch workflows. No such nonfunctional controls are presented.

## Final practical organization increment
See [cumulative current coverage of every one of the 95 specification sections](application-tracker-final-scope.md) and prioritized remaining safety-sensitive gaps. This increment adds tags/pin/lead days, selected exports and archive/restore, date-only weekly calendar, session-only dated-submission target, known requirement term summaries and compact Home priority links. No immutable PDF copy or background delivery is implied.
