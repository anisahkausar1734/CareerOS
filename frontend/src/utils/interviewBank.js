import {roleInputError} from "./journeyInputs.js";
// Authored educational practice prompts. They are not actual employer questions or AI outputs.
const q=(id,topic,question,hint,...checkpoints)=>Object.freeze({id,topic,question,hint,checkpoints:Object.freeze(checkpoints)});
const bank={
 backend:{
 Beginner:[
 q("be-b1","HTTP","Explain the difference between GET, POST, PUT and DELETE in a REST API. Give one example of each.","Think about what changes on the server.","GET retrieves a representation; POST submits processing/creation; PUT replaces or creates at a target URI; DELETE removes an association/resource.","GET is safe; PUT and DELETE are idempotent in intended effect; POST usually is not."),
 q("be-b2","Databases","When would you choose a relational database instead of a document database?","Consider constraints and access patterns.","Relational tables are useful for joins, constraints and transactions; document models suit aggregate-shaped data and flexible schemas.","Choose based on queries, consistency, indexing and operations, not a universal speed claim."),
 q("be-b3","API validation","A signup API receives an invalid email and missing password. How should it respond?","Separate client input errors from internal failures.","Validate input on the server and return a clear 4xx response without creating the account.","Do not expose stack traces, log passwords or trust client validation alone."),
 q("be-b4","Authentication","What is the difference between authentication and authorization?","Identity versus permission.","Authentication verifies identity; authorization checks permitted actions on each resource.","A signed-in user still cannot access another user's private record unless authorized.")
 ],
 Intermediate:[
 q("be-i1","Transactions","Two clients buy the last item at the same time. How would you avoid selling it twice?","Think atomic update or locking.","Use an atomic conditional decrement where stock > 0, or a transaction with suitable locking/isolation.","Handle concurrency failures and retries; never rely solely on a prior read or frontend check."),
 q("be-i2","Pagination","Design pagination for an API that returns many frequently updated records.","Consider stable ordering and cursor keys.","Limit page size and sort by a stable unique key or timestamp plus unique ID.","Offset pagination can skip/duplicate entries when data changes; cursor pagination can be more stable with consistent ordering."),
 q("be-i3","Caching","How would you add a cache to a frequently requested product-details endpoint?","Think key, expiry and invalidation.","Cache by the correct public resource key, set expiry and invalidate/update when underlying data changes.","Distinguish stale data, cache misses, and private data; do not share user-specific responses indiscriminately."),
 q("be-i4","Testing","What tests would you write for an authenticated endpoint returning student-owned records?","Test two accounts rather than one happy path.","Exercise guest denial, own-record success, other-account denial, invalid IDs, and invalid payloads.","Test the actual server authorization path; client hiding is not an access control.")
 ],
 Advanced:[
 q("be-a1","Idempotency","An order request times out after it may have succeeded. How do you design safe retries?","Think operation key and durable result.","Use a client operation ID or idempotency key tied to identity and request semantics; enforce uniqueness durably.","Return recorded outcome for retries and handle conflicting reuse; a timeout does not prove failure."),
 q("be-a2","Distributed systems","Design a service that consumes events at least once. How handle duplicate processing and failures?","Assume delivery can repeat.","Use durable deduplication or naturally idempotent writes keyed by event identity.","Acknowledge only after durable processing; use bounded retries/dead-letter handling and monitoring."),
 q("be-a3","Performance","A database-backed endpoint becomes slow at high traffic. How would you investigate before changing architecture?","Measure, then isolate the bottleneck.","Inspect latency percentiles, traces/query plans, connection pool, resource saturation and slow queries.","Reproduce under controlled load, change one thing, and compare metrics; avoid guessing indexes or cache benefits."),
 q("be-a4","Consistency","A service updates a database and publishes an event. What can go wrong, and how could an outbox help?","Consider a crash between the two writes.","Write the business change and outbox row in one transaction; relay committed events asynchronously.","Delivery can repeat, so consumers must be idempotent; monitor stuck outbox records and failure recovery.")
 ]},
 frontend:{
 Beginner:[
 q("fe-b1","HTML","What is semantic HTML and why does it matter?","Think meaning, not appearance.","Use appropriate elements such as nav, main, headings and buttons according to their purpose.","Semantics help accessibility, keyboard interaction and document structure."),
 q("fe-b2","JavaScript","How do let, const and var differ?","Consider scope and reassignment.","let and const are block-scoped; var is function-scoped or global depending on context.","const prevents rebinding, not mutation of the referenced object; declarations differ in hoisting/initialization."),
 q("fe-b3","React","Explain props versus state in a React component.","Think inputs and internal values.","Props are passed from a parent and should be treated read-only; state represents component-managed data.","State updates schedule rendering; avoid direct mutation and derive values where possible."),
 q("fe-b4","CSS","How would you build a responsive card layout for narrow and wide screens?","Use flexible layouts rather than fixed pixels.","Use grid or flexbox with wrapping/adaptive columns and responsive spacing.","Check text overflow, viewport sizes and keyboard accessibility.")
 ],
 Intermediate:[
 q("fe-i1","State effects","A React search input triggers an API request on each keystroke. What problems can happen and how fix them?","Look at frequency and request order.","Debounce deliberate searches or use submit, and cancel/ignore stale requests.","Handle pending, error, empty and success states without showing out-of-order results."),
 q("fe-i2","Accessibility","How would you make a modal accessible for keyboard users?","Consider focus, Escape and labeling.","Provide an accessible dialog name/role, focus management, Escape close and focus restoration.","Prevent interaction with background appropriately; test keyboard and screen-reader behavior."),
 q("fe-i3","Performance","A React list of thousands of rows scrolls poorly. What would you measure and optimize?","Separate rendering from network cost.","Measure with browser profiling and React tools; paginate or virtualize where appropriate.","Avoid unnecessary renders/work, use stable keys, and verify accessibility and actual speed improvement."),
 q("fe-i4","Form security","Why is hiding an admin button in the frontend not sufficient security?","The browser is controlled by its user.","Every protected API action needs server-side authentication and authorization.","Validate input on the server and avoid exposing secrets to browser JavaScript.")
 ],
 Advanced:[
 q("fe-a1","Rendering","Explain trade-offs between client rendering, server rendering and hydration.","Compare initial content, interaction and complexity.","Server-rendered HTML can improve initial content; hydration attaches client behavior; client rendering defers more work to browser.","Consider consistency, data loading, accessibility, caching, failure states and cost; measure rather than assume."),
 q("fe-a2","Concurrency","A user rapidly changes filters while one request fails and another succeeds. Design a robust state model.","Track which request owns the current view.","Use request identity/abort and ignore stale responses; distinguish current pending, success and failure.","Prevent stale errors overriding current data; test fast transitions and navigation."),
 q("fe-a3","Performance","Describe a process for improving slow interaction on a large dashboard.","Start with evidence about long tasks.","Measure real interaction latency and trace long main-thread tasks; inspect JS, rendering and network dependencies.","Split expensive work, reduce unnecessary updates, and verify metrics on representative devices."),
 q("fe-a4","Architecture","How would you split a large frontend into maintainable modules without duplicating state?","Think feature boundaries and canonical state.","Define feature-level responsibilities, shared primitives and explicit data contracts.","Keep one source of truth for state; avoid globalizing every value; test interfaces and failure modes.")
 ]},
 software:{
 Beginner:[
 q("se-b1","Data structures","When would you choose an array/list over a hash map?","Think order, keys and lookups.","Arrays/lists are useful for ordered traversal/indexing; maps associate keys with values.","Hash map lookup is typically expected constant time, not guaranteed in every implementation/collision pattern."),
 q("se-b2","Complexity","What is the time complexity of binary search and what assumption does it need?","How much of the search space disappears each step?","On sorted random-access data binary search halves the range each step, giving O(log n) comparisons.","Correctly handle boundaries and absent targets; sorting first has its own cost."),
 q("se-b3","OOP","Explain encapsulation with a simple class design.","Separate internal state from public operations.","Expose controlled operations and enforce invariants instead of arbitrary state mutation.","Use access control to reduce coupling; encapsulation is not simply adding getters everywhere."),
 q("se-b4","Git","How do you safely make and integrate a feature change using Git?","Think branch, review and testing.","Create a feature branch, make small commits, test, review diff and integrate into target branch.","Resolve conflicts carefully and maintain history; do not force-push shared branches casually.")
 ],
 Intermediate:[
 q("se-i1","Algorithms","Given an array, how would you find two values that sum to a target?","Track complements.","Scan once, store previously seen values in a hash map/set and look up target minus current.","Expected O(n) time and O(n) space; handle duplicates and ensure distinct indices."),
 q("se-i2","Data structures","When do you use breadth-first search versus depth-first search?","Consider path length and traversal memory.","BFS explores level by level and finds shortest unweighted paths; DFS explores branches deeply.","Use visited state for cycles; runtime O(V+E) with adjacency lists; memory depends on frontier/stack."),
 q("se-i3","Testing","How would you test a function that parses a date string?","Include boundaries and invalid input.","Test expected formats, invalid dates, separators, leap years and ambiguous input.","Define timezone/local-date semantics and avoid relying on machine locale unless part of contract."),
 q("se-i4","Concurrency","What is a race condition? Give a practical mitigation.","Think interleaving reads/writes.","Outcome depends on timing of concurrent operations, e.g. read-modify-write counter lost updates.","Use synchronization, atomic operations, isolation or immutable data; test concurrent cases.")
 ],
 Advanced:[
 q("se-a1","Architecture","Design a scalable job scheduler and describe failure handling.","Separate submission, scheduling and execution.","Use durable queue/job state, worker capacity controls, leases/timeouts, and monitoring.","Handle duplicate execution via idempotency, retries, cancellation and failure recovery."),
 q("se-a2","Algorithms","How can a topological sort detect dependency cycles?","Think indegrees or recursion colors.","Kahn's algorithm repeatedly removes zero-indegree nodes; if fewer than V processed, graph has a cycle.","DFS with visiting/visited colors detects back edges; both O(V+E) with suitable representation."),
 q("se-a3","Reliability","How would you roll out a change with a risky database schema migration?","Compatibility before removal.","Use additive/backward-compatible changes, controlled backfill, validate, switch reads/writes, then clean up.","Plan monitoring, backups/rollback and concurrent-version compatibility; avoid irreversible destructive steps early."),
 q("se-a4","Concurrency","Explain a deadlock and how you could prevent it in code using multiple locks.","Look for circular wait.","Threads hold resources while waiting for others; a cycle can prevent progress.","Use consistent lock ordering, smaller critical sections or bounded timeouts with recovery; test contention.")
 ]},
 ml:{
 Beginner:[
 q("ml-b1","ML basics","Explain supervised and unsupervised learning with examples.","Think labels.","Supervised learning fits input-output examples such as labeled classification; unsupervised finds structure without target labels.","Evaluation and objectives differ; clustering does not inherently predict known labels."),
 q("ml-b2","Evaluation","What is overfitting, and how can you detect it?","Compare train with unseen data.","A model captures training-specific patterns/noise and generalizes poorly.","Use validation/test separation and compare metrics; consider simpler models, regularization or more representative data."),
 q("ml-b3","Classification","Explain precision and recall in a binary classifier.","Think false positives and false negatives.","Precision = TP/(TP+FP); recall = TP/(TP+FN), with care when denominators vanish.","Choose metrics/threshold according to the actual error costs."),
 q("ml-b4","Data preprocessing","Why should you split training and test data before fitting a scaler or imputer?","Avoid leaking test information.","Fit preprocessing only on training data (and within each validation fold), then transform validation/test using fitted parameters.","Dependent observations or time series may require group/time splits rather than random splits.")
 ],
 Intermediate:[
 q("ml-i1","Imbalance","A fraud classifier gets 99% accuracy on a 1% positive dataset. Is it good?","Consider the always-negative baseline.","Accuracy alone can be misleading; compare baseline, precision/recall, PR curve and error costs.","Choose thresholds on validation data and evaluate on held-out representative data."),
 q("ml-i2","Model selection","How would you compare a logistic regression model and a random forest fairly?","Keep evaluation splits and metrics consistent.","Use the same train/validation splits and suitable preprocessing in pipelines; tune only on validation or cross-validation.","Compare held-out performance, inference cost, interpretability and uncertainty."),
 q("ml-i3","Feature engineering","A dataset contains a field recorded after the outcome you want to predict. What is the risk?","Ask whether the field is available at prediction time.","It may leak target/future information and artificially inflate evaluation metrics.","Use only features available at intended prediction time, audit data lineage and split appropriately."),
 q("ml-i4","Deployment","What should you log or monitor after deploying a model?","Think both system behavior and data.","Monitor latency/errors, feature distribution/drift, missing data, and performance when legitimate labels become available.","Avoid logging sensitive raw inputs; document thresholds, retraining criteria and rollback.")
 ],
 Advanced:[
 q("ml-a1","Experiment design","A model improved on random validation but failed in production. How investigate?","Check temporal, feature and label differences.","Audit train-serving feature parity, leakage, sampling, temporal/group splits and drift.","Compare stratified error slices and baseline; reproduce with time-aware held-out data and monitor real outcomes."),
 q("ml-a2","Calibration","A classifier outputs 0.9 probabilities but only 60% of those cases are positive. What does this indicate?","Discrimination and calibration differ.","Predicted probabilities may be overconfident; assess reliability diagram and Brier/log loss.","Fit calibration on separate validation data, then evaluate on test; avoid assuming accuracy means calibration."),
 q("ml-a3","Deployment reliability","How would you evaluate a new model before replacing an existing production model?","Think offline and controlled online evaluation.","Validate reproducible offline metrics and relevant slices; check latency, resource use and failure cases.","Use shadow/canary or appropriately designed experiments, monitor predefined guardrails and allow rollback."),
 q("ml-a4","Reproducibility","How would you make a model training pipeline reproducible and auditable?","Version inputs and environment.","Record dataset provenance/splits, preprocessing, code/config, dependencies, random seeds and metric definitions.","Retain appropriate artifacts and document nondeterminism, limitations, access controls and evaluation.")
 ]},
 analyst:{
 Beginner:[
 q("da-b1","SQL","How do INNER JOIN and LEFT JOIN differ?","Which unmatched records survive?","INNER JOIN returns matching pairs; LEFT JOIN preserves left rows with null right fields when unmatched.","Multiple matching right rows may multiply output; validate expected grain."),
 q("da-b2","Metrics","What is the difference between mean and median? When prefer median?","Think skew and outliers.","Mean sums values divided by count; median is middle ordered value (average middle pair for ordinary even-sized numeric data).","Median is less sensitive to extreme values; choose based on question and distribution."),
 q("da-b3","Data cleaning","What steps would you take with missing values and duplicated rows?","First understand why and what counts as duplicate.","Profile missing patterns, define the record grain and verify true duplicates before removing.","Choose documented handling based on the analysis; do not blindly replace missing values with zero."),
 q("da-b4","Visualization","When would a line chart be a better choice than a bar chart?","Think ordered time versus categories.","Line charts show change over ordered/time values; bars compare discrete categories.","Use readable labels and suitable scales; avoid inventing trends from sparse data.")
 ],
 Intermediate:[
 q("da-i1","SQL aggregation","How would you calculate monthly distinct active users from an event table?","Group by a month and count unique users.","Define active event, timezone and date bounds, derive month, COUNT(DISTINCT user_id).","Check null IDs, duplicate events, late data and consistency with metric definitions."),
 q("da-i2","Funnels","A signup conversion rate dropped. How would you investigate?","Separate denominator, numerator and segment changes.","Confirm event instrumentation and consistent cohort/window; calculate each funnel step and compare periods.","Drill by platform/source/region with adequate sample, rule out data issues and avoid assuming causal explanation."),
 q("da-i3","Dashboards","How do you prevent a dashboard from misleading users when filters change?","Specify metric definitions and data grain.","Display denominators, period, filters and refresh time; ensure joins/aggregations preserve grain.","Test totals under filters and null/zero situations; use meaningful scales and labels."),
 q("da-i4","Statistics","What does correlation tell you, and what does it not tell you?","Association is not causation.","Correlation describes statistical association (Pearson linear association); values may be affected by outliers/confounding.","It does not establish causation; investigate context, nonlinear patterns and experimental evidence.")
 ],
 Advanced:[
 q("da-a1","Experiments","Design analysis of an A/B test for a checkout change.","Define metric and unit of randomization before analysis.","Specify primary metric, guardrails, hypothesis, randomization unit, sample-size/power and analysis window.","Check assignment/instrumentation and uncertainty; avoid peeking or unsupported causal claims."),
 q("da-a2","SQL window functions","Find each customer's latest order without losing its other order fields. What are tie considerations?","Use ranking within customer.","ROW_NUMBER() OVER(PARTITION BY customer_id ORDER BY order_time DESC, order_id DESC), then filter row number 1.","Use deterministic tie-breaker; if all ties required, use appropriate rank/logic and document grain."),
 q("da-a3","Metrics engineering","Two reports disagree on revenue. Describe a reconciliation plan.","Compare definitions and source boundaries.","Align gross/net, refunds, currency, timezone, order status and inclusion window.","Reconcile by grain/keys, examine late events and duplicates, document agreed source and validate samples."),
 q("da-a4","Bias","A customer satisfaction survey has a low response rate. How would you report responsibly?","Who is missing?","Describe response rate and sampling frame; compare observable respondent characteristics with target population.","Consider nonresponse bias and uncertainty; avoid claiming representativeness solely from respondent mean.")
 ]},
 scientist:{
 Beginner:[
 q("ds-b1","Statistics","Explain a confidence interval and one common misinterpretation.","Think repeated sampling.","A frequentist 95% interval procedure covers the fixed true parameter in 95% of repeated samples under assumptions.","It is not a guarantee about an individual future observation or a 95% posterior probability for a fixed value."),
 q("ds-b2","Modeling","Explain regression versus classification and give a metric for each.","Continuous outcome versus class.","Regression predicts numeric values, with MAE/RMSE examples; classification predicts class or class probabilities.","Choose metrics based on error costs, imbalance and assumptions."),
 q("ds-b3","Data exploration","How would you start exploring an unfamiliar dataset?","Understand data generation before modeling.","Inspect schema, distributions, missingness, duplicates, record grain, labels and anomalies.","Document hypotheses and potential leakage; preserve held-out evaluation."),
 q("ds-b4","Baselines","Why compare a model with a simple baseline?","A complex model is not automatically useful.","Baseline provides an interpretable reference and highlights whether learning adds value.","Use consistent splits and metrics; complexity needs justified improvement.")
 ],
 Intermediate:[
 q("ds-i1","Hypothesis tests","What is a p-value, and what does it not mean?","Condition on the null and model assumptions.","Probability under the null hypothesis/model of a test statistic at least as extreme as observed.","It is not the probability the null is true or a measure of practical effect size."),
 q("ds-i2","Validation","How would you validate a model predicting next week's demand?","Respect temporal ordering.","Train on past data, validate on later windows, optionally rolling-origin evaluation; avoid future leakage.","Compare naive seasonal baselines, relevant error metrics and uncertainty across time windows."),
 q("ds-i3","Feature selection","Why can feature selection performed before cross-validation bias results?","The validation data informs feature selection.","Selecting with all data can leak validation labels/information and inflate performance.","Put selection and preprocessing inside each fold; evaluate final tuned model on untouched data."),
 q("ds-i4","Measurement","A model works better for one customer segment than another. How evaluate the difference?","Report segment-level errors and sample sizes.","Inspect data quality, representation, labels, metrics and uncertainty for each segment.","Investigate causes and tradeoffs; do not make conclusions from tiny samples or aggregate score alone.")
 ],
 Advanced:[
 q("ds-a1","Causal inference","An observational analysis finds users who use a feature spend more. Can we infer the feature causes spending?","Consider selection and confounding.","Association may reflect self-selection, prior behavior or other confounders; not enough for causal claim.","Define causal estimand, use randomized experiment or defensible identification assumptions, test sensitivity."),
 q("ds-a2","Uncertainty","How would you quantify uncertainty for a metric on clustered customer records?","Rows within customer may depend.","Use appropriate independent sampling unit (cluster bootstrap or cluster-robust inference under assumptions).","Report interval construction and limitations; ordinary row bootstrap can understate uncertainty."),
 q("ds-a3","Multiple testing","You inspect 100 metrics and find several with p < 0.05. What concern arises?","Chance false positives under many tests.","Multiple comparisons increase false positives; distinguish exploratory and confirmatory analysis.","Predefine hypotheses, adjust appropriately (e.g. family-wise/FDR), report effect sizes and validate."),
 q("ds-a4","Drift","How distinguish covariate shift from changes in outcome relationships after launch?","Compare input distribution and conditional label relationship.","Covariate shift changes P(X); concept drift changes P(Y|X); real changes may coexist.","Inspect distribution shifts, reliable labels, segment performance and pipeline changes; reassess or retrain only with evidence.")
 ]}
};
export const levels=Object.freeze(["Beginner","Intermediate","Advanced"]);
const roles=[
 {key:"backend",label:"Backend Developer",aliases:["backend engineer","back end developer","java developer","java backend developer","spring boot developer","python backend developer","backend"]},
 {key:"frontend",label:"Frontend Developer",aliases:["frontend engineer","front end developer","front end engineer","react developer","ui developer","frontend"]},
 {key:"software",label:"Software Engineer",aliases:["software developer","software development engineer","sde","application developer","programmer","software"]},
 {key:"ml",label:"AI/ML Engineer",aliases:["ai engineer","ml engineer","machine learning engineer","artificial intelligence engineer","ai ml engineer","ai developer","machine learning developer","ai/ml developer","computer vision engineer"]},
 {key:"analyst",label:"Data Analyst",aliases:["data analytics","business intelligence analyst","business data analyst","analytics engineer","bi analyst"]},
 {key:"scientist",label:"Data Scientist",aliases:["data science","data science engineer"]},
 {key:"fullstack",label:"Full-stack Developer",aliases:["full stack developer","full stack engineer","fullstack developer","full stack","fullstack","mern stack developer","web developer"]}
];
export const supportedPracticeRoles=Object.freeze(roles.map(r=>r.label));
const normalize=s=>typeof s==="string"?s.trim().toLowerCase().replace(/[\s/–_-]+/g," ").replace(/\s+(?:intern|internship)$/,""):"";
export function resolvePracticeRole(input){
 if(roleInputError(input))return null;
 const key=normalize(input);return roles.find(r=>[r.label,...r.aliases].some(x=>normalize(x)===key))||null;
}
export function practiceSet(roleInput,level,round=0){
 const role=resolvePracticeRole(roleInput);
 if(!role||!levels.includes(level)||!Number.isInteger(round)||round<0)return null;
 const questions=role.key==="fullstack"?[...bank.backend[level].slice(0,2),...bank.frontend[level].slice(0,2)]:bank[role.key][level];
 const start=(round%questions.length)*3%questions.length;
 return {role:role.label,level,round,setCount:questions.length,questions:Array.from({length:Math.min(3,questions.length)},(_,i)=>questions[(start+i)%questions.length])};
}
