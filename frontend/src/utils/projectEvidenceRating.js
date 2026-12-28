// Bounded public review facts, never a numerical grade or proof of behavior.
const FACTS=Object.freeze({
 JAVA_IMPLEMENTATION:["Java implementation shape","A Java method shape with a recognizable code operation/control or return pattern appears outside comments and literals. This is not proof of useful behavior.","Explain and reproduce the actual method behavior."],
 JAVA_WEB_HANDLER:["Java web-handler shape","A controller annotation, mapped handler and implementation shape were found in a Java source sample.","Trace one real request, then test invalid input and response handling."],
 JAVA_SERVICE:["Java service implementation","A service annotation and method implementation shape were found.","Explain one service responsibility and a design trade-off."],
 JAVA_PERSISTENCE:["Java persistence signal","A repository/entity or persistence declaration shape appears in sampled code.","Trace one data operation and verify transaction and data-boundary behavior."],
 JAVA_VALIDATION:["Java validation pattern","A validation annotation or guard/exception pattern appears in a source sample.","Check actual validation failure behavior using fictional data."],
 JAVA_ERROR_HANDLING:["Java error-handling pattern","A catch block or exception-handler declaration was observed.","Test the failure path and demonstrate a safe error response."],
 JAVA_ENTRY:["Java local entry shape","A main method or SpringApplication.run call appears.","Reproduce startup safely using a local synthetic configuration."],
 JAVA_TEST_ASSERTION:["Java test with assertion","A test annotation plus an assertion/expectation call was observed; it was not executed.","Run the existing test and explain one assertion and actual result."],
 JAVA_WEB_TEST:["Java web-test shape","A MockMvc/WebTestClient identifier, request and response expectation pattern occur in sampled test code.","Extend a valid/invalid request case with fictional data; record pass/fail."],
 JAVA_INTEGRATION_TEST:["Java integration-test shape","A JPA/Spring Boot test annotation plus assertion pattern was observed.","Run using a disposable test database and explain one persistence boundary."],
 PY_IMPLEMENTATION:["Python implementation shape","A function shape with a recognizable return, call, assignment or control pattern appears outside comments and strings.","Explain the function's inputs, outputs and one boundary case."],
 PY_WEB_HANDLER:["Python web-handler shape","A web route decorator or Flask/FastAPI call accompanies a function shape.","Verify actual request validation and failure response."],
 PY_ML_WORKFLOW:["Python ML workflow pattern","A model-fitting/evaluation call shape with an ML import or model call was found.","Trace actual preprocessing, training, inference and data split; no model accuracy inferred."],
 PY_EVALUATION:["Python evaluation-call pattern","A recognized split/evaluation/metric call accompanies a function shape.","Reproduce held-out evaluation, compare a baseline and check leakage/limitations."],
 PY_DATA_TRANSFORM:["Python data-transform pattern","A tabular read/transformation call shape was found in sampled code.","Verify row counts, duplicates/missing values and one invalid input."],
 PY_PERSISTENCE:["Python data-operation pattern","A database connection/query/transaction call shape was observed.","Test one data operation and a failed operation with local fictional data."],
 PY_ERROR_HANDLING:["Python error-handling pattern","An except or raised validation/error pattern was observed.","Demonstrate the actual failure response and avoid leaking sensitive values."],
 PY_VALIDATION:["Python validation pattern","A validation/guard shape was observed.","Run normal and invalid input tests; no security finding inferred."],
 PY_ENTRY:["Python entry-guard shape","A main-guard shape appears alongside a function; no execution performed.","Reproduce local entry and record the actual result."],
 PY_FASTAPI_ROUTE:["FastAPI route cue","A FastAPI route/decorator with a handler pattern was recognized. The endpoint was not run.","Trace one request contract and test a valid and invalid response locally."],
 PY_FASTAPI_DEPENDENCY:["FastAPI dependency cue","A FastAPI dependency declaration or Depends pattern was recognized. Authentication/authorization behavior remains unassessed.","Explain a real dependency boundary, and verify relevant rejection behavior with fictional data."],
 PY_PYDANTIC_SCHEMA:["Pydantic schema cue","A Pydantic model/schema declaration was recognized. Correctness and runtime validation are not established.","Demonstrate one accepted and rejected request against its declared schema."],
 PY_SQLALCHEMY_MODEL:["SQLAlchemy model cue","A SQLAlchemy/SQLModel model declaration was recognized. Database constraints and transaction behavior were not tested.","Trace one actual data operation and verify failure handling in a disposable database."],
 PY_SERVICE:["Python service logic cue","A recognized Python service/module implementation pattern is present. Its responsibilities and correctness were not verified.","Explain one service responsibility, input/output boundary and design decision."],
 PY_FASTAPI_TEST:["FastAPI request-test cue","A recognized API test request and assertion pattern was observed. It was not executed.","Run the existing API test and record pass/fail and one meaningful rejection case."],
 PY_DJANGO_MODEL:["Django model declaration","Reviewed Python source imports Django models, declares a Model subclass and includes field declarations. Database behavior was not executed.","Explain the actual data model and test one constraint with fictional data."],
 PY_DJANGO_VIEW:["Django view evidence","Reviewed source imports Django web modules and contains a handler response or configured class-based view. Request behavior was not executed.","Trace one URL to the view and verify a valid and invalid request."],
 PY_DJANGO_URLS:["Django URL mapping","Django URL imports and a URL pattern list with path calls were observed.","Trace a real URL mapping to its handler; verify route behavior locally."],
 PY_DJANGO_FORM:["Django form declaration","A Django Form or ModelForm subclass with field, Meta or clean-method patterns was observed.","Verify one actual form submission and an invalid input."],
 PY_DJANGO_VALIDATION:["Django validation pattern","A Django clean method and ValidationError cue were observed. Actual validation behavior is unassessed.","Test one invalid form input and record the real response."],
 PY_DJANGO_TEST:["Django assertion-based test","A Django test-case subclass, test method and assertion were observed. No test was executed.","Run the existing test against a disposable fictional database and record the result."],
 PY_TEST_ASSERTION:["Python test with assertion","A test-function/class shape and an assertion or raises call were found; tests were not executed.","Run the existing test and extend a real boundary case."],
 JS_IMPLEMENTATION:["JavaScript/TypeScript implementation shape","A function/class shape with a recognizable code operation appears outside comments and literal text.","Trace one actual behavior and test an edge case."],
 JS_UI_STATE:["UI state-handling pattern","A React-style state/effect hook call accompanies an implementation shape.","Demonstrate actual loading, empty, error and keyboard states."],
 JS_WEB_HANDLER:["JavaScript route-handler pattern","A server/router HTTP-method call accompanies an implementation shape.","Exercise valid and rejected requests on a local synthetic server."],
 JS_API_CALL:["JavaScript API-call pattern","An explicit fetch/Axios call appears alongside implementation syntax.","Simulate a failed response and demonstrate recovery."],
 JS_PERSISTENCE:["JavaScript data-operation pattern","A recognizable data query/update/transaction call appears.","Verify actual storage operation, ownership if relevant and one invalid record."],
 JS_ERROR_HANDLING:["JavaScript error-handling pattern","A catch block or Promise catch call was found.","Test the error path and show actual recovery."],
 JS_VALIDATION:["JavaScript validation pattern","A schema or guard/throw call shape was observed.","Check one valid and one invalid input and report real results."],
 JS_ENTRY:["JavaScript local entry shape","A UI root/render or server listen call appears alongside implementation syntax.","Reproduce the app locally using fictional data."],
 JS_TEST_ASSERTION:["JavaScript/TypeScript test with assertion","A test/describe call plus an assertion/expectation shape was found.","Run the existing tests and add a relevant failure case only if needed."]
});
const IMPLEMENTATION=["JAVA_IMPLEMENTATION","JAVA_WEB_HANDLER","JAVA_SERVICE","JAVA_PERSISTENCE","PY_IMPLEMENTATION","PY_WEB_HANDLER","PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY","PY_PYDANTIC_SCHEMA","PY_SQLALCHEMY_MODEL","PY_SERVICE","PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_URLS","PY_DJANGO_FORM","PY_ML_WORKFLOW","PY_EVALUATION","PY_DATA_TRANSFORM","PY_PERSISTENCE","JS_IMPLEMENTATION","JS_UI_STATE","JS_WEB_HANDLER","JS_API_CALL","JS_PERSISTENCE"];
const IMPLEMENTATION_SUBSTANCE=["JAVA_IMPLEMENTATION","JAVA_VALIDATION","JAVA_ERROR_HANDLING","PY_IMPLEMENTATION","PY_FASTAPI_ROUTE","PY_SERVICE","PY_ML_WORKFLOW","PY_EVALUATION","PY_DATA_TRANSFORM","PY_PERSISTENCE","PY_ERROR_HANDLING","PY_VALIDATION","JS_IMPLEMENTATION","JS_UI_STATE","JS_API_CALL","JS_PERSISTENCE","JS_ERROR_HANDLING","JS_VALIDATION"];
const STRUCTURE=["JAVA_WEB_HANDLER","JAVA_SERVICE","JAVA_PERSISTENCE","PY_WEB_HANDLER","PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY","PY_PYDANTIC_SCHEMA","PY_SQLALCHEMY_MODEL","PY_SERVICE","PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_URLS","PY_DJANGO_FORM","PY_ML_WORKFLOW","PY_DATA_TRANSFORM","PY_PERSISTENCE","JS_UI_STATE","JS_WEB_HANDLER","JS_API_CALL","JS_PERSISTENCE"];
const TESTS=["JAVA_TEST_ASSERTION","JAVA_WEB_TEST","JAVA_INTEGRATION_TEST","PY_TEST_ASSERTION","PY_DJANGO_TEST","PY_FASTAPI_TEST","JS_TEST_ASSERTION"];
const DEFENSIVE=["JAVA_VALIDATION","JAVA_ERROR_HANDLING","PY_VALIDATION","PY_ERROR_HANDLING","JS_VALIDATION","JS_ERROR_HANDLING"];
const ENTRY=["JAVA_ENTRY","PY_ENTRY","JS_ENTRY"];
const count=(x,max=5)=>Number.isInteger(x)&&x>=0&&x<=max?x:0;
const list=x=>Array.isArray(x)?x.filter(v=>typeof v==="string"):[];
export function sourceEvidence(snapshot){
 const status=snapshot?.sourceStatus||"NOT_REQUESTED";
 const archive=snapshot?.archiveCoverage,hasArchive=!!archive&&/^[a-f0-9]{40}$/.test(archive.commitSha||"");
 const implementation=count(snapshot?.sourceImplementationCount,hasArchive?300:5),tests=count(snapshot?.sourceTestCount,hasArchive?300:5);
 const inspected=["CHECKED_ARCHIVE","ARCHIVE_PARTIAL","CHECKED_SAMPLE","PARTIAL","RATE_LIMITED","BUDGET_UNAVAILABLE","INSUFFICIENT_SOURCE"].includes(status);
 const ids=inspected?[...new Set(list(snapshot?.sourceIndicators).filter(x=>Object.hasOwn(FACTS,x)&&(TESTS.includes(x)?tests>0:implementation>0)))]:[];
 const coverage=hasArchive?{commitSha:archive.commitSha,meaningfulImplementation:count(archive.meaningfulImplementation,implementation),meaningfulTests:count(archive.meaningfulTests,tests),eligibleCandidates:Number.isInteger(archive.eligibleCandidates)?archive.eligibleCandidates:null}:null;
 const candidates=Number.isInteger(snapshot?.sourceCandidates)&&snapshot.sourceCandidates>=0&&snapshot.sourceCandidates<=5000?snapshot.sourceCandidates:null;
 const kinds=list(snapshot?.sourceSampleKinds).filter(x=>/^(?:Java|Python|JavaScript|TypeScript) (?:test|web|data|ui|ml|service|entry|general) sample$/.test(x)).slice(0,10);
 const descriptions={INSUFFICIENT_SOURCE:"Eligible files were inspected but no substantive implementation pattern was established. Overall quality remains unassessed.",CHECKED_ARCHIVE:"Commit-pinned archive checked across supported source paths. Runtime behavior was not tested.",ARCHIVE_PARTIAL:"Bounded archive review checked part of the eligible files; remaining source is unassessed.",ARCHIVE_UNAVAILABLE:"The public archive exceeded a safety limit or was unavailable. Source coverage remains unassessed.",NOT_REQUESTED:"Earlier snapshot did not inspect source. Explicit public re-review is required for static evidence.",CHECKED_SAMPLE:"Selected source/test sample checked; other files and runtime behavior remain unassessed.",PARTIAL:"Some selected files were unavailable, unsafe to parse, too large or outside the time limit. Absence is not inferred.",RATE_LIMITED:"Shared or upstream rate limit stopped source inspection. Completed sample evidence is partial.",BUDGET_UNAVAILABLE:"Request budget unavailable; completed source evidence is partial.",TREE_UNAVAILABLE:"Tree unavailable; source was not assessed.",NO_SUPPORTED_SOURCE:"No supported small source file in the approved inspected paths. No absence or defect is inferred."};
 const insufficientReason=candidates===0?"No eligible supported source paths were found in this reviewed snapshot. The earlier recognizer may not have supported your layout; re-review without renaming any project files.":implementation===0?"No implementation source file was successfully inspected.":!ids.some(id=>IMPLEMENTATION_SUBSTANCE.includes(id))?"Implementation files were inspected, but recognized substantive implementation patterns were not established.":null;
 return {status,implementation,tests,candidates,kinds,ids,coverage,insufficientReason,details:ids.map(id=>({id,title:FACTS[id][0],evidence:FACTS[id][1],action:FACTS[id][2]})),explanation:insufficientReason&&["CHECKED_ARCHIVE","CHECKED_SAMPLE","INSUFFICIENT_SOURCE","NO_SUPPORTED_SOURCE"].includes(status)?insufficientReason:(descriptions[status]||"Source coverage unknown; no unsupported finding is inferred.")};
}
/** Only classify specific positive cues; missing recognizer output is not a failed project. */
export function reviewedSourceEvidence(snapshot){
 const source=sourceEvidence(snapshot),ids=new Set(source.ids),has=group=>group.some(k=>ids.has(k));
 const treeObserved=new Set(list(snapshot?.observed)),treeMissing=new Set(list(snapshot?.missing));
 const completeTree=snapshot?.treeStatus==="COMPLETE";
 const rows=[];
 function row(id,title,status,why,action){rows.push({id,title,status,why,action});}
 const docs=treeObserved.has("Documentation")?"observed":completeTree&&treeMissing.has("Documentation")?"needs":"unknown";
 row("documentation","Documentation artifact",docs,docs==="observed"?"A README/docs filename signal is visible. Contents and completeness require separate evidence.":docs==="needs"?"No recognized README/docs filename cue in the complete inspected tree; other documentation may exist.":"Documentation evidence is incomplete.","Make actual local setup, problem, example result and limitations reproducible.");
 const implementation=has(IMPLEMENTATION);
 row("implementation","Implementation source evidence",implementation?"observed":"unknown",implementation?"Supported implementation syntax was found in a reviewed source file; behavior is not verified.":"No sufficiently recognized implementation-source cue yet. This does not establish that implementation is absent.","Demonstrate one own concrete workflow with input, output and explanation.");
 const organization=treeObserved.has("Architecture / structure")||has(STRUCTURE);
 row("structure","Organization / workflow evidence",organization?"observed":"unknown",organization?"Source-directory or specific workflow/module signal is visible. No architecture quality is inferred.":"No independent organization cue was established by this review.","Explain one real flow and its responsibility boundaries; a small project does not need extra layers.");
 const testArtifact=treeObserved.has("Testing");
 row("testFiles","Test artifact signal",testArtifact?"observed":"unknown",testArtifact?"A recognized test filename/path is visible; tests were not run.":"Test filename coverage is not sufficient to establish whether tests exist.","Locate existing tests locally; add an artifact only if actually needed.");
 const testAssertion=has(TESTS);
 row("testSource","Test assertion evidence",testAssertion?"observed":"unknown",testAssertion?"Reviewed test source contains a recognized assertion or expectation pattern. Pass/fail remains unverified.":"No recognized assertion pattern was established by this review. Unsupported frameworks and unreviewed tests remain unknown.","Run existing tests and show a real assertion/result; add a boundary case only if needed.");
 const defensive=has(DEFENSIVE);
 row("defensive","Input / failure-handling evidence",defensive?"observed":"unknown",defensive?"A validation or error-handling pattern appears in reviewed implementation code. Actual security remains unassessed.":"No recognized validation/error-handling cue was established. This is not evidence of unsafe code.","Trace one invalid input or failure path and verify the actual response with fictional data.");
 const reproducible=treeObserved.has("Deployment")||treeObserved.has("Maintainability / dependencies")||has(ENTRY)||list(snapshot?.manifestFiles).length>0;
 row("reproduce","Build / local runnable artifact",reproducible?"observed":"unknown",reproducible?"A build/manifest, run configuration or source entry pattern is visible. Startup/deployment was not tested.":"No recognized build/run signal was established in reviewed scope.","Provide a reproducible local entry/example, not a paid host or unnecessary framework.");
 row("execution","Executed behavior / test results","unknown","No project code, build or tests were executed. Static source cannot establish whether the app works.","Run the project and tests in a safe local environment with synthetic data, record actual results and limitations.");
 row("semantic","Deeper semantic correctness review","unknown","Bounded language-specific static pattern checks are not a complete code audit; correctness, security and performance remain unassessed.","Review actual logic, dependencies and error cases manually; use appropriate checks without claiming unsupported quality.");
 return {rows,source,hasImplementationCue:implementation,hasSubstantiveCue:has(IMPLEMENTATION_SUBSTANCE),scope:"Recognized cues only. Taken together, different source coverage, recorded context and unassessed behavior do not establish an overall project grade."};
}
// Backward-compatible function name; intentionally no score, weights or points.
export const reviewedEvidenceRating=reviewedSourceEvidence;
