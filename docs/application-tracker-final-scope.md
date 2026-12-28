# Cumulative Application Tracker coverage — all 95 approved specification sections

**I** = implemented practical behavior; **P** = partial, named limitation; **D** = deliberately deferred. These are actual student-recorded records, never employer-verified outcomes or predictions. No new provider calls, external sending, paid infrastructure or real-student hosted release.

| # | Specification | Scope |
|---|---|---|
|1|Overview|I: one private career workspace.|
|2|Core principles|I: unified, student-controlled, free deterministic logic.|
|3|Opportunity types|P: Internship, Job, Other plus editable category; not every subtype has unique schema.|
|4|Student expectations|P: actual statuses, preparation, dates, offers and reflections; no unsupported employer facts.|
|5|Header|I: compact ClipboardList and Add.|
|6|Navigation|I: six shared views, single sidebar.|
|7|Type switching|I: shared filter with legacy unknown.|
|8|Dashboard|I: actual metrics, matching filters, pipeline and priorities.|
|9|Today's priorities|P: actual dated events and lead windows; missing employer facts not inferred, no background alerts.|
|10|Entry sources|P: manual, metadata-only recommendation save, analyzer opt-in; no external ingestion.|
|11|Adding application|I: essential compact form, optional date/deadline/source/details.|
|12|Additional info|P: optional common structured fields; no new arbitrary documents.|
|13|Internship info|P: category/hours/duration/dates/academic terms/stipend; no inferred credits/certificate/PPO.|
|14|Job info|P: arrangement, department, requisition, work terms, pay components; no contract parser/take-home estimate.|
|15|Campus placement|P: entered category/source/requirements/deadlines/rounds; no institution rule integration.|
|16|Research/academic|P: lab, category, academic details, rounds, notes; no thesis/proposal/reference attachments.|
|17|Requirements|I: bounded explicit user-authored text, original link, existing Analyzer/Refinement; no provider raw archive.|
|18|Ownership/privacy|I: owner/incarnation/CSRF, local-only private extensions and hosted redaction.|
|19|Duplicates|P: existing listing/manual/link guards; uncertain concurrent manual duplicate and distinct-cycle override deferred.|
|20|Lifecycle|I: 31 explicit statuses, no forced sequence.|
|21|Status management|P: list/board/detail and bounded actual transition history; no complete reason/support event log.|
|22|List|I: search, filter/sort, status/type/priority/archive/tags/pin, owner details.|
|23|Board|I: accessible status select updates same record/history.|
|24|Calendar|P: month/week/list date-only events/ICS; no timed timezone-specific appointments or external sync. India day used for today/week.|
|25|Individual workspace|I: overview, requirements, Resume refs, tasks, rounds/reflections, communications, offers/history.|
|26|Individual header|P: actual identity/status and detail actions; no inferred employer next step.|
|27|Overview|P: recorded details/tasks/dates, separate Analyzer; no cached historical assessment or inferred missing docs.|
|28|Assessment integration|P: same-record explicit Analyzer reopen/update; fresh review only, no persisted eligibility or historical scores.|
|29|Academic stage|P: existing Analyzer/Resume profile context plus entered academic requirements/type/stage tasks; no universal year-based eligibility.|
|30|Readiness checklist|P: add conditional suggestions and manual tasks, explicit check; no automatic mandatory list or predicted selection.|
|31|Resume Centre|P: authorized private exact selected/submitted references, download while source matches; builder/refinement outputs require explicit upload/association.|
|32|Submitted Resume|P: independent confirmed exact version reference; source deletion/replacement makes unavailable, no immutable archival byte copy or submitted version series.|
|33|Document management|D: arbitrary application attachments not stored; actual saved Resume reference only.|
|34|Rounds|P: bounded typed rounds and editable status/date/notes; no employer process inference.|
|35|Round details|P: type/title/date/status/notes/reflection; precise time/timezone, venue, meeting links, attachments deferred.|
|36|Interview prep|P: functional module link and suggested tasks; no full contextual private Resume/round/feedback transfer.|
|37|Assessment prep|P: stage/type/round suggestions, actual module paths, no guessed assessment questions.|
|38|Learning journal|I: linked round reflections and explicit feedback source, no confidential content needed.|
|39|Tasks|I: optional suggested/manual tasks, due dates, completion, no duplicates; dismissal session-only.|
|40|Next action|P: local stage/type/round/date suggestions; absent documents or qualifications not assumed.|
|41|Reminders|P: per-application lead days, in-app dated priorities and ICS; no reliable background notifications.|
|42|Communication tracker|I: manual contact/communication, actual response checkbox/date, follow-up/completion.|
|43|Draft templates|P: editable local follow-up/thank-you/clarification/offer questions/accept/decline/withdrawal; no send or auto save.|
|44|Recruiter/referrals|P: manual professional contact/notes/links, record association; no scrape/automatic discovery.|
|45|Company research|D: original link and student notes, no external company research engine.|
|46|Priority|I: priority/tags/pin, not employer priority.|
|47|Goals|P: optional session-only current-week target, actual dated submissions only; no persistent goal collection or mass application pressure.|
|48|Safety|P: validated HTTPS, explicit open, no automatic fetch; no fraud verification claim.|
|49|Timeline|P: actual server-stamped bounded status history and student-entered events, not all edit histories.|
|50|Inactive|I: student-defined pending/hold/archive and date follow-up; never auto reject silence.|
|51|Rejection learning|P: actual outcome, reflection and feedback source; no invented reasons or specialized long-term coach.|
|52|Offers|I: structured offer plus actual terms/date/status per application, multiple side by side.|
|53|Offer statuses|P: explicit recorded status plus post-offer stages, no verified verbal/written/conditional contract distinction.|
|54|Internship offers|P: stipend and period/basis, duration/dates/hours, mentorship/conditions; no implied credit/PPO.|
|55|Job offers|P: exact amount, currency/period/basis, fixed/variable, benefits/conditions/dates; no conversion/legal claim.|
|56|Offer comparison|I: actual terms and same currency/period/basis grouping, unknown/incompatible separate, no ranking.|
|57|Joining|P: accepted/pre-joining/joined, dates and tasks; no automatic onboarding or sensitive file requests.|
|58|Internship completion/PPO|P: explicit statuses/notes/tasks/reflections, no linked subsequent PPO or silent profile update.|
|59|Application insights|P: actual unique counts, recorded response/round/offer evidence, type/source and known requirements; richer time/domain dashboards deferred.|
|60|Conversion|I: explicit submitted cohort and actual recorded outcomes; denominators, unknown and zero handled.|
|61|Funnel|I: independent stage counts, never invented intermediate progression.|
|62|Source analytics|I: actual submitted cohort grouped by recorded source; no causal ranking.|
|63|Skill demand|P: recognized terms in actual supplied application requirements, unique opportunity denominators, no market inference.|
|64|Interview learning|P: recorded completed rounds and reflections/source; cross-application advanced topic model and transfer deferred.|
|65|Resume-version insights|D: reference-only metadata, no immutable version analytics or causal selection claims.|
|66|Growth|P: actual counts, completed rounds/status history and dated weekly target; no artificial skill/progress score.|
|67|Search/filter/sort|I: type, status, priority, archive, tag/pin, search and order. Broader specialized cohort filters deferred.|
|68|Bulk|P: explicit selected visible archive/restore, individual CAS and partial result, selected export; no bulk delete/outcome edit.|
|69|Archive|I: archive/restore/delete, retained history and archived analytics filter.|
|70|Export|P: local basic CSV/date-only ICS and selected rows; default excludes contacts/communications/reflections/notes. Broader report variants deferred.|
|71|Home integration|I: actual compact priority links from existing loaded tracker evidence, no additional request.|
|72|Student profile|P: existing Analyzer/Resume authorized data, no duplicate profile or historical profile snapshot.|
|73|Project intelligence|P: existing Analyzer/Resume reuse, no separate Tracker project association collection.|
|74|Recommendations|I: explicit metadata-only save and opted-in user text locally; no new retrieval or apply.|
|75|Analyzer|I: one-use exact owner context, revision checked same record update; no duplicate engine.|
|76|Refinement|P: actual stored opportunity handoff, no auto PDF selection/replacement, explicit association separately.|
|77|Design|I: existing lavender/charcoal and Lucide, compact shared style.|
|78|Dimensions|I: compact responsive cards/forms.|
|79|Status colors|I: text plus complementary visual badge, no color-only meaning.|
|80|Dashboard layout|I: metrics, priorities, recent/pipeline.|
|81|Detail layout|I: modular tabbed and collapsed optional content.|
|82|Empty states|I: genuine no-record/no-events/no-offers/no-assessment states.|
|83|Accessibility|I: labels, keyboard/status controls, visible selection/focus and representative mobile tests, not formal WCAG certification.|
|84|Architecture|P: one owned application with bounded nested data/revision; no document store, durable goals or notification entities.|
|85|Consistency|I: shared records, exact revision on edits, actual partial result on selected archive/restore; no cross-user update.|
|86|Recovery|P: explicit save/error/refresh and conflict, selection bounds; generic autosave/draft recovery/undo deferred.|
|87|Privacy/security|I: existing owner/CSRF/strict bounded input/gates, reviewed private export and default share omission, no real production claim.|
|88|Free tier|I: existing infrastructure and local deterministic logic; no paid dependencies.|
|89|Credits|I: no tracker view, update, handoff or export consumes job search credits.|
|90|Future integrations|D: email/calendar sync, notifications, portals and employer/browser automation not operational.|
|91|Boundaries|I: Tracker organizes, existing Analyzer/Resume/Interview Prep retain distinct responsibilities.|
|92|Complete journey|P: actual discover/prepare/track/selection/offer/join/reflect core; archival docs, external reminders and richer handoffs deferred.|
|93|Checklist|P: supported core above; safety-sensitive and optional advanced features remain excluded.|
|94|Verification|I: synthetic unit/MVC/build/lint/browser and exact checks; observed limitations stated.|
|95|Vision|P: practical private career workspace for current supported scope; not every long-term feature implemented.|

## Prioritized remaining boundaries
1. Immutable submitted PDF and arbitrary attachments: safe exact-reference model cannot recover deleted/replaced bytes. Independent copies require atomic owner byte/count caps, immutable revision IDs, file validation/retention, transactional application/account erasure, and proven backup/restore reconciliation. No fake retention or upload button.
2. Durable historical assessment and full interview-context transfer: explicit source/version/evidence/consent, stale handling and minimum private context; preserve existing Analyzer/Resume/Interview functions.
3. Timed appointments and reliable background reminders/sync: actual time/timezone, consent and verified delivery infrastructure. Current events are date-only and in-app; no email/push/automatic employer contact.
4. Durable goals and richer longitudinal cohort/skill/Resume-version/round analytics: need actual historical records and exact submitted versions, never causal or hiring predictions.
5. Additional organization-specific academic/offer fields and sourced company research: require actual documented criteria and authorization, not invented eligibility, company facts or legal advice.

All stages leave real production release gates unchanged. No deployment, push, live job API or real student records used.
