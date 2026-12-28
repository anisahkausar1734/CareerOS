import {reviewScopeLines} from "./reviewScope.js";
import {readmeEvidence} from "./projectReadme.js";
import {projectInterviewEvidence,interviewEvidenceCoverage,interviewEvidenceStatuses} from "./projectInterviewEvidence.js";
import {nextGoal} from "./nextGoals.js";
import {guidanceTiming} from "./guidanceTiming.js";
import {sourceEvidence,reviewedSourceEvidence} from "./projectEvidenceRating.js";
import {skillKey,terms,skillDirections} from "./skillDevelopment.js";

export const IMPROVEMENTS=[
 {id:"contribution",title:"Explain your individual contribution",action:"Write what you personally implemented, why you chose that approach and how you checked it."},
 {id:"readme",title:"Make the project reproducible",action:"Document the problem, setup using fictional data, one sample input/output and known limitations."},
 {id:"tests",title:"Demonstrate reliable behavior",action:"Test a normal case, an edge case and an invalid input; record actual results."},
 {id:"architecture",title:"Explain the design",action:"Draw a small data-flow or module diagram and explain one trade-off."},
 {id:"deployment",title:"Demonstrate a safe runnable workflow",action:"Record reproducible local run instructions or a safe demo with synthetic data. A paid host is not required."},
 {id:"outcome",title:"Document the actual result",action:"Save an example, test result or measured outcome with the method and limitations. Never invent metrics."},
 {id:"quality",title:"Verify the quality-check workflow",action:"Check and run existing lint/build checks before adding tools."},
 {id:"security",title:"Review one concrete defensive boundary",action:"Check input/access boundaries, dependency maintenance and secret handling in your own local test."}
];
const CATALOG={
 "Backend Engineer":[["Local study-task API",["REST APIs","SQL","Testing"],"Implement create/list/update with validation and test one invalid request."],["Reliable import service",["SQL","REST APIs","Testing"],"Import fictional records, reject malformed rows, and test rerunning without duplicates."]],
 "Frontend Engineer":[["Accessible study planner",["HTML","CSS","JavaScript","Accessibility"],"Build a responsive fictional task list with keyboard navigation, empty and error states."],["Offline-friendly dashboard",["JavaScript","Responsive design","Testing"],"Show loading, empty and error states with a simulated failing request; test recovery and mobile layout."]],
 "Full-stack Engineer":[["Local progress tracker",["HTML","JavaScript","REST APIs","SQL"],"Build one validated API and responsive view with fictional tasks."],["Private account-scoped tracker",["Authentication & authorization","SQL","Testing"],"Use fictional accounts and test isolation; keep the demonstration local."]],
 "Software Engineer":[["Command-line task organizer",["DSA","OOP","Testing"],"Implement add/search and test empty and duplicate input."],["Local file indexing tool",["DSA","Git","Testing"],"Index fictional files, compare two lookup approaches and test limits."]],
 "AI/ML Engineer":[["Small classifier comparison",["Python","Data preprocessing","Machine learning","Model evaluation"],"Train a simple baseline on synthetic data, compare a classifier and report held-out results."],["Reproducible error analysis",["Python","Statistics","Model evaluation"],"Compare errors on two fictional data groups and describe limitations without claiming real-world accuracy."]],
 "Data Scientist":[["Exploratory data notebook",["Python","Statistics","Data visualization"],"Summarize fictional records and explain uncertainty."],["Transparent baseline experiment",["Machine learning","Model evaluation","Reproducibility"],"Document a baseline, held-out evaluation and one reproducible limitation."]],
 "Data Analyst":[["Fictional sales dashboard",["SQL","Spreadsheets","Data visualization"],"Calculate two clear metrics and cross-check totals."],["Data quality comparison",["SQL","Data preprocessing","Statistics"],"Identify duplicate and missing fictional records, compare metrics before and after cleaning."]],
 "Data Engineer":[["Local batch pipeline",["Python","SQL","Data quality"],"Load synthetic records, validate schema and rerun safely."],["Pipeline recovery exercise",["Data pipelines","Data modeling","Data quality"],"Simulate an invalid batch and document recovery without losing valid records."]],
 "DevOps Engineer":[["Local service delivery script",["Linux","Git","Automation scripting"],"Run a simple local service with a repeatable script and document a failure."],["Containerized local service",["Docker","CI/CD","Observability"],"Containerize your toy app and explain a tested build and rollback. No paid hosting."]],
 "Cybersecurity Engineer":[["Own toy app defensive review",["Security fundamentals","Threat modeling","Authentication & authorization"],"Draw the data flow of your own local app and verify synthetic account access boundaries."],["Safe local security logging",["Security fundamentals","Testing"],"Document safe audit events and test that sensitive fictional values are excluded from logs."]],
 "Mobile Engineer":[["Offline study checklist",["Mobile UI","Accessibility","Mobile persistence"],"Build a small offline checklist with fictional tasks and keyboard or touch accessibility."],["Mobile error recovery",["Mobile UI","REST APIs","Testing"],"Simulate offline and failing API responses, and test graceful recovery."]]
};
const normalize=value=>String(value||"").toLowerCase().trim().replace(/\s+/g," ");
const strings=value=>Array.isArray(value)?value.filter(x=>typeof x==="string"):[];

export const improvementIds=project=>strings(project?.completedImprovements).filter(id=>IMPROVEMENTS.some(x=>x.id===id));
const roleKey=value=>normalize(value).replace(/[\s/–_-]+/g," ").replace(/\s+(?:intern|internship)$/,"");
const ALIASES={
 "Backend Engineer":["backend developer","back end developer","java backend developer","spring boot developer"],
 "Frontend Engineer":["frontend developer","front end developer","front end engineer","react developer","ui developer"],
 "Full-stack Engineer":["full stack developer","fullstack developer","fullstack engineer","mern stack developer","web developer"],
 "Software Engineer":["software developer","software development engineer","sde","application developer"],
 "AI/ML Engineer":["ai engineer","ml engineer","machine learning engineer","artificial intelligence engineer","ai ml engineer","ai developer","machine learning developer","ai ml developer","computer vision engineer"],
 "Data Scientist":["data science","data science engineer"],"Data Analyst":["data analytics","business intelligence analyst","analytics engineer","bi analyst"],
 "Data Engineer":["data engineering"],"DevOps Engineer":["devops","dev ops engineer"],"Cybersecurity Engineer":["cyber security engineer","security engineer"],"Mobile Engineer":["mobile developer","android developer","ios developer","mobile application developer"]
};
export function canonicalProjectRole(value){
 const key=roleKey(value);if(!key)return null;
 return Object.keys(CATALOG).find(role=>roleKey(role)===key||(ALIASES[role]||[]).some(alias=>roleKey(alias)===key))||String(value).trim();
}
export const manifestExplanation=status=>({
 FILENAME_ONLY:"Earlier filename-only snapshot. Explicit re-review is needed for dependency declarations.",
 CHECKED_SELECTED:"Selected small manifests checked. The dependency list is not exhaustive.",
 NO_SUPPORTED_MANIFEST:"No supported small manifest in the inspected scope. Other build formats may be present.",
 PARTIAL:"Manifest coverage is partial: some files were outside limits, unreadable or not checked. Absence cannot be inferred.",
 RATE_LIMITED:"GitHub or shared budget limited manifest checks. Saved evidence is partial; try later.",
 BUDGET_UNAVAILABLE:"Request budget unavailable during manifest checks. Saved evidence is partial; try later.",
 TREE_UNAVAILABLE:"Tree unavailable; dependency declarations were not assessed."
}[status||"FILENAME_ONLY"]||"Manifest coverage unknown; absence is not inferred.");
export function projectReview(project,profile){
 const technologies=terms(project?.techStack),evidence=project?.publicEvidence,hasEvidence=!!evidence?.fetchedAt;
 const observed=[...new Set(strings(evidence?.observed))];
 // Older saved snapshots treated absent filename patterns as missing practices.
 // Only a complete-tree, narrow documentation filename cue can be absent; all
 // other historical negatives remain unassessed. Positive cues are preserved.
 const historicalMissing=strings(evidence?.missing),missing=evidence?.treeStatus==="COMPLETE"&&historicalMissing.includes("Documentation")&&!observed.includes("Documentation")?["Documentation"]:[];
 const unassessed=[...new Set([...strings(evidence?.unassessed),...historicalMissing.filter(x=>!missing.includes(x))])].filter(x=>!observed.includes(x)&&!missing.includes(x));
 const rawRole=profile?.exploring===true?null:profile?.dreamRole,role=canonicalProjectRole(rawRole);
 const relevant=role?skillDirections(technologies,[role]).find(d=>d.title===role)?.connections||[]:[];
 const staticEvidence=sourceEvidence(evidence),sourceAssessment=reviewedSourceEvidence(evidence),staticIds=new Set(staticEvidence.ids);
 const staticHas=(...ids)=>ids.some(id=>staticIds.has(id));
 const checks=improvementIds(project),dep=strings(evidence?.dependencySignals),files=strings(evidence?.fileIndicators),manifestFiles=strings(evidence?.manifestFiles);
 const names=new Set(dep.map(x=>x.split(" — ")[0])),keys=new Set(technologies.map(skillKey));
 const found=(...labels)=>labels.some(s=>names.has(s)),recorded=(...labels)=>labels.some(s=>keys.has(skillKey(s)));
 const web=found("Spring Boot Web / MVC starter","Spring MVC"),data=found("Spring Data JPA starter","Spring Data JDBC starter","Spring JDBC starter","Spring Data MongoDB starter","Hibernate ORM"),thymeleaf=found("Thymeleaf template starter","Thymeleaf");
 const pythonApi=found("FastAPI")||staticHas("PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY");
 const pythonDb=found("SQLAlchemy","SQLModel","Alembic")||staticHas("PY_SQLALCHEMY_MODEL");
 const telemetry=[...names].some(x=>/^OpenTelemetry/i.test(x));

 const springTest=found("Spring Boot test starter","Spring Boot MVC test starter","Spring Boot JPA test starter","JUnit Jupiter","JUnit Jupiter API","Mockito","Testcontainers","Testcontainers JUnit");
 const jsTest=found("Jest","Vitest","React Testing Library","Playwright test","Cypress"),pythonTest=found("pytest");
 const testsExist=staticHas("JAVA_TEST_ASSERTION","JAVA_WEB_TEST","JAVA_INTEGRATION_TEST","PY_TEST_ASSERTION","PY_DJANGO_TEST","PY_FASTAPI_TEST","JS_TEST_ASSERTION")||observed.includes("Testing")||springTest||jsTest||pythonTest||recorded("testing","junit","pytest","jest","vitest","unittest");
 const spring=web||data||found("Spring Boot parent"),react=found("React","React DOM","Next.js")||recorded("React"),ml=found("scikit-learn","PyTorch","TensorFlow","Ultralytics","OpenCV Python")||recorded("scikit-learn","PyTorch","TensorFlow","machine learning","YOLO");
 const docs=observed.includes("Documentation"),structure=observed.includes("Architecture / structure"),deploy=observed.includes("Deployment"),quality=observed.includes("Code quality tooling")||found("ESLint","Prettier","Ruff","Black"),security=observed.includes("Security practice")||found("Spring Security starter","Spring Security Test");
 const strengths=[];
 const strength=(condition,title,detail)=>{if(condition)strengths.push({title,detail});};
 strength(web,"Spring web dependency declared","The selected POM declares Spring web/MVC. Explain actual request handling; routes/controller contents were not inspected.");
 strength(data,"Persistence dependency declared","The POM declares a Spring data/JDBC or ORM dependency. Demonstrate one actual persistence operation, data model and transaction boundary.");
 strength(pythonApi,"API backend cues recorded","Recognized FastAPI dependency or source cue supports discussing API contracts and request handling. Actual routes and behavior were not tested.");
 strength(pythonDb,"Python data/model cues recorded","Recognized database dependency or model declaration supports discussing storage, schemas and migrations. The database was not run or verified.");
 strength(telemetry,"Observability dependency declared","A recognized OpenTelemetry dependency declaration is present. Actual instrumentation, export and trace correctness remain unassessed.");
 strength(thymeleaf,"Template engine declared","A Thymeleaf declaration supports discussing server-rendered views if you can demonstrate the real view flow.");
 strength(react,found("React","React DOM","Next.js")?"Frontend dependency declared":"Frontend technology self-reported","Explain a real component's state, loading/error handling and accessibility, not merely its dependency.");
 strength(ml,found("scikit-learn","PyTorch","TensorFlow","Ultralytics","OpenCV Python")?"ML/computer-vision dependency declared":"ML technology self-reported","Show actual data split, baseline and evaluation limitations. No model accuracy is inferred.");
 strength(testsExist,"Existing testing evidence","Test filename, dependency or your own record supplies a starting point; execution, coverage and correctness remain unassessed.");
 strength(docs,"Documentation filename detected","A README/docs signal exists. Verify its setup instructions yourself.");
 strength(deploy,"Deployment/workflow filename detected","Container/workflow configuration exists as a signal; demonstrate a local run before claiming deployment.");
 strength(structure&&!spring&&!react&&!ml,"Source-directory signal detected","Explain actual module boundaries and data flow. Source contents were not read.");
 strength(!strengths.length&&project?.individualContribution,"Individual contribution recorded","You have a self-reported starting point for a truthful explanation, not independent proof.");
 const task=Object.fromEntries(IMPROVEMENTS.map(x=>[x.id,{...x}]));
 const set=(id,title,action)=>{task[id]={id,title,action};};
 if(project?.individualContribution)set("contribution","Demonstrate your recorded contribution","Reproduce one change you personally made and explain its trade-off. If this is a public example or team project, distinguish what you studied from what you authored.");
 if(docs)set("readme","Validate existing documentation","Follow existing setup instructions in a safe isolated local test with fictional data. Correct one actual friction point and show a repeatable result. README instructions were not executed.");
 else if(hasEvidence&&!missing.includes("Documentation"))set("readme","Check existing documentation first","The evidence is incomplete or unassessed. Locate setup instructions before deciding to add new documentation.");
 if(testsExist)set("tests","Run and extend existing tests",web?"Use the existing Spring test setup: run the suite, extend one controller test with an invalid request, then check a persistence edge case using a disposable test database. Record actual results.":react?"Reuse existing tests: reproduce one loading/error state and keyboard interaction, then save actual results.":ml?"Run existing tests; add one held-out evaluation or data-validation case if relevant and report actual baseline/limits.":"Run existing tests with fictional data. Identify one untested boundary or failure case and record what passed. No new test framework is needed just for this review.");
 else if(hasEvidence&&!missing.includes("Testing"))set("tests","Check existing test setup first","Evidence is incomplete. Locate any existing tests locally before deciding to add one, and record the result.");
 if(structure||spring||react||ml)set("architecture","Trace and explain one real workflow",web&&data?"Trace one actual request from controller through validation/service to persistence. Draw the flow, explain a data-model or transaction decision and verify it locally.":web&&thymeleaf?"Trace one real request to its template, including invalid input. Explain how data reaches the view.":react?"Trace a component event through state, any API call and an error/empty response. Explain responsibility boundaries.":ml?"Trace actual input through preprocessing, model inference and output; explain data boundaries and failure cases.":"Trace a concrete input/output through an existing source module. Actual architecture is not inferred from filenames.");
 if(deploy)set("deployment","Verify existing runnable setup","Use the existing local container/workflow or run instructions where appropriate, with fictional data. Record startup, a smoke check and recovery. No paid host required.");
 if(project?.achievements)set("outcome","Make the recorded result reproducible","Explain how the recorded achievement was demonstrated, keep evidence and describe one limitation. Do not invent metrics.");
 if(quality)set("quality","Run existing quality checks","Identify existing lint/build checks, run them locally and fix an actual finding. File/dependency presence does not prove passing checks.");
 else set("quality","Verify the quality-check workflow",spring?"Check existing Maven formatting/static checks, run the appropriate local verify/test goal on a disposable checkout you trust, document actual findings. Add a checker only if an unmet need exists.":"Check existing lint/format configuration and run a relevant check. Add a tool only for demonstrated benefit.");
 if(security)set("security","Verify recorded defensive safeguards","Check a real access/input boundary with fictional accounts in your own local system. This is not a security audit.");
 else set("security","Review one concrete defensive boundary",web?"Verify input validation and any private-route access with synthetic accounts. Review dependency maintenance/configuration without exposing secrets. Missing filename evidence is not a vulnerability.":"Check one relevant input or access boundary, dependency maintenance and secrets handling locally. Missing filename evidence does not prove insecurity.");
 if(staticHas("JAVA_WEB_HANDLER")&&staticHas("JAVA_PERSISTENCE"))set("architecture","Trace the observed web/persistence workflow","Sampled Java code contains mapped controller and persistence shapes. Reproduce one real request to its data operation, explain the boundary and record the result; no working route is inferred.");
 if(staticHas("PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY","PY_PYDANTIC_SCHEMA","PY_SQLALCHEMY_MODEL","PY_SERVICE")||pythonApi)set("architecture","Trace the reviewed API backend workflow","Trace one FastAPI request through the actual route, schema/dependency, service and data boundary where present. Show a valid and rejected request with fictional records; no endpoint behavior is inferred.");
 if(staticHas("PY_DJANGO_VIEW","PY_DJANGO_MODEL","PY_DJANGO_URLS"))set("architecture","Trace the observed Django request workflow","Follow one actual URL mapping to its view, form/model and response or template. Reproduce both a valid and invalid request with fictional data; do not infer authorization from framework declarations.");
 if(staticHas("PY_FASTAPI_TEST"))set("tests","Run the observed API request tests","Reuse the existing API test setup on a disposable fictional environment. Record one normal and one rejected request and the actual assertion results.");
 else if(staticHas("PY_DJANGO_TEST"))set("tests","Run and extend existing Django tests","Use a disposable fictional test database. Run the existing Django test, then extend one rejected or not-found request if needed and record actual results.");
 else if(staticHas("JAVA_WEB_TEST"))set("tests","Extend the observed Java request test","A sampled test contains request/response expectation syntax. Run the existing test, add an invalid input or not-found case if needed, and record actual test output.");
 else if(staticHas("JAVA_TEST_ASSERTION","JAVA_INTEGRATION_TEST","PY_TEST_ASSERTION","JS_TEST_ASSERTION"))set("tests","Run the observed assertion-based tests","Sampled test code contains test/assertion patterns. Reproduce them locally and extend one meaningful boundary case, recording actual results; no test execution is claimed.");
 if(staticHas("PY_ML_WORKFLOW","PY_EVALUATION"))set("architecture","Validate the observed ML workflow","Sampled Python code includes model/evaluation call shapes. Trace preprocessing, training and held-out evaluation, compare a baseline and check leakage/limitations in your own test.");
 if(staticHas("JS_UI_STATE"))set("architecture","Trace the observed UI state interaction","Reviewed JavaScript/TypeScript contains state/effect patterns. Reproduce an actual interaction, test loading and failure, and verify recovery and accessibility.");
 else if(staticHas("JS_API_CALL"))set("architecture","Trace the observed API client call","Reviewed JavaScript/TypeScript contains an API-call pattern, which may be a server/client integration rather than a UI. Reproduce the request and failure handling; only check UI if one actually exists.");
 if(staticHas("JAVA_VALIDATION","JAVA_ERROR_HANDLING","PY_VALIDATION","PY_ERROR_HANDLING","PY_PYDANTIC_SCHEMA","PY_DJANGO_VALIDATION","JS_VALIDATION","JS_ERROR_HANDLING"))set("security","Verify the observed defensive handling","Sampled implementation contains a validation or failure-handling shape. Exercise actual invalid input or exception behavior in a safe local test; this is not proof of security.");
 if(staticHas("JAVA_ENTRY","PY_ENTRY","JS_ENTRY"))set("deployment","Reproduce the observed local entry point","A runnable entry pattern appears in sampled source. Follow safe local instructions with fictional data, demonstrate startup and a failure/recovery case. No actual deployment claim.");
 const ordered=[!project?.individualContribution&&"contribution",missing.includes("Documentation")&&"readme",!project?.achievements&&"outcome","tests","architecture","readme","quality","security","deployment","contribution","outcome"].filter(Boolean);
 const actions=[...new Set(ordered)].map(id=>task[id]).sort((a,b)=>Number(checks.includes(a.id))-Number(checks.includes(b.id)));
 let tech={title:"Keep your current stack",reason:"Choose a useful improvement rather than collect technologies."};
 if(testsExist)tech=springTest||web?{title:"Reuse existing Spring/test setup",reason:"Extend a relevant MVC or persistence test. A declared test starter is not proof it ran; avoid adding JUnit just for this review."}:jsTest||react?{title:"Reuse existing frontend test setup",reason:"Exercise actual loading/error state and keyboard interaction with existing tooling."}:ml?{title:"Validate the existing ML/evaluation workflow",reason:"Compare held-out baseline and check input validation/data leakage; document actual results."}:{title:"Reuse existing test workflow",reason:"Check and run present tests. Add only a needed boundary case, not another framework."};
 else if(!checks.includes("tests")&&(!hasEvidence||missing.includes("Testing"))){
  if(recorded("Java")||spring)tech={title:"Consider JUnit if this is a Java project",reason:"Use a repeatable test for a specific behavior. Check existing dependencies before adding a tool."};
  else if(recorded("Python")||ml)tech={title:"Consider Python's built-in unittest",reason:"Test a small core function and invalid input without a new stack."};
  else if(recorded("JavaScript")||react)tech={title:"Consider a JavaScript test runner",reason:"Test an isolated function, reusing existing tooling if available."};
 }
 const roleNote=role==="AI/ML Engineer"&&staticHas("PY_ML_WORKFLOW","PY_EVALUATION")?"Sampled Python code has ML workflow/evaluation call patterns. This is relevant to AI/ML, but model correctness, actual data split and performance were not verified. Reproduce held-out results and explain limitations.":role==="AI/ML Engineer"&&!ml&&(spring||pythonApi||staticHas("JAVA_WEB_HANDLER","JS_WEB_HANDLER","JS_UI_STATE","PY_WEB_HANDLER","PY_DJANGO_VIEW"))?"Recognized web/data cues do not establish an ML workflow, and other files may be outside this review. A separate small evaluated model may demonstrate ML work if relevant; do not force AI into this project.":role==="AI/ML Engineer"&&ml?"For AI/ML, focus on reproducible data preparation, baseline, held-out evaluation and limitations, not library count.":role==="Frontend Engineer"?"For frontend, demonstrate a real interaction, accessibility and error recovery.":role==="Backend Engineer"||role==="Full-stack Engineer"?"Demonstrate validation, separation of responsibilities, a tested data operation and failure handling.":null;
 return {role,rawRole,relevant,technologies,hasEvidence,observed,missing,unassessed,checks,actions,tech,strengths,roleNote,staticEvidence,sourceAssessment,dependencySignals:dep,fileIndicators:files,manifestFiles,manifestStatus:evidence?.manifestStatus||"FILENAME_ONLY",timing:guidanceTiming(profile)};
}
const MENTOR_TASKS={
 tests:{why:"A reproducible test gives stronger evidence than a dependency or filename alone.",done:"Record one success and one failure case with actual pass/fail results.",effort:"1–2 focused hours"},
 architecture:{why:"Explaining one complete workflow shows understanding beyond tool names.",done:"Draw the real flow and explain one decision; reproduce the outcome.",effort:"30–60 minutes"},
 security:{why:"A real rejected input or access case is more useful than adding a security label.",done:"Record one safe fictional invalid-input or access test and its result.",effort:"45–90 minutes"},
 readme:{why:"Someone else should be able to reproduce your project.",done:"Follow the setup yourself and document a working fictional example and limitation.",effort:"30–60 minutes"},
 contribution:{why:"A reviewer needs to know what you personally did, especially for shared work.",done:"Write one specific change, decision and verified result in your own words.",effort:"15–30 minutes"},
 deployment:{why:"A repeatable local run makes the project easier to demonstrate.",done:"Record startup, a smoke check and how to recover from one failure.",effort:"1–2 focused hours"},
 outcome:{why:"A concrete result makes a stronger resume line than a vague claim.",done:"Save one real result, test output or example with method and limitations.",effort:"30–60 minutes"},
 quality:{why:"Actual check results matter more than another tool.",done:"Run an existing check if available; document and fix one real finding.",effort:"30–60 minutes"}
};
export function mentorReview(project,profile){
 const view=projectReview(project,profile),ids=new Set(view.staticEvidence.ids);
 const has=(...x)=>x.some(v=>ids.has(v));
 const staticStrengths=[];
 function add(condition,title,detail){if(condition)staticStrengths.push({title,detail});}
 add(has("JAVA_WEB_HANDLER")&&has("JAVA_PERSISTENCE"),"Web and persistence patterns","Reviewed Java code includes mapped handlers and persistence declarations; demonstrate one real request through your data layer.");
 add(has("JAVA_WEB_HANDLER")&&!has("JAVA_PERSISTENCE"),"Web handler implementation","Reviewed Java code contains mapped controller and method patterns.");
 add(has("JS_UI_STATE"),"UI state-handling patterns","Reviewed source contains state/effect shapes; practise showing actual loading and error recovery if the interface exists.");
 add(has("JS_API_CALL")&&!has("JS_UI_STATE"),"API client-call patterns","Reviewed source contains a request call pattern; this does not establish a user-facing interface.");
 add(has("PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY","PY_SERVICE"),"FastAPI service/route cues","Recognized Python backend route, dependency or service shapes are present. Trace the actual request and response; behavior was not tested.");
 add(has("PY_PYDANTIC_SCHEMA","PY_SQLALCHEMY_MODEL"),"Python schema/model cues","Recognized schema or model declarations are present. Validate the actual data contract and persistence boundary locally.");
 add(has("PY_ML_WORKFLOW","PY_EVALUATION"),"ML workflow patterns","Reviewed Python code contains training or evaluation call shapes; reproduce held-out results.");
 add(has("PY_DATA_TRANSFORM"),"Data transformation patterns","Reviewed Python source includes tabular read or transformation call shapes.");
 add(has("JAVA_TEST_ASSERTION","JAVA_WEB_TEST","JAVA_INTEGRATION_TEST","PY_TEST_ASSERTION","PY_FASTAPI_TEST","PY_DJANGO_TEST","JS_TEST_ASSERTION"),"Assertion-based test evidence","Actual assertion patterns are present in reviewed test source. Run them to establish results.");
 add(has("JAVA_VALIDATION","JAVA_ERROR_HANDLING","PY_VALIDATION","PY_ERROR_HANDLING","PY_PYDANTIC_SCHEMA","PY_DJANGO_VALIDATION","JS_VALIDATION","JS_ERROR_HANDLING"),"Input or failure-handling evidence","Static validation or error-handling cues are visible. Demonstrate what happens on invalid input.");
 if(!staticStrengths.length)add(has("JAVA_IMPLEMENTATION","PY_IMPLEMENTATION","JS_IMPLEMENTATION"),"Implementation evidence","Reviewed source contains substantive method/function shapes.");
 add(has("PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_URLS","PY_DJANGO_FORM"),"Django application structure","Reviewed source contains Django model, view, URL or form declarations. Trace one actual request between these components.");
 const strengths=[...staticStrengths,...view.strengths.filter(x=>!staticStrengths.some(y=>y.title.includes("test")&&x.title.includes("testing")))].slice(0,5);
 const criteria=projectInterviewEvidence(project,profile,view);
 const assessment=interviewEvidenceCoverage(criteria,profile);
 const needed=criteria.filter(c=>c.status==="needs").sort((a,b)=>b.priority-a.priority);
 const yr=profile?.currentYear;
 const foundation=!view.sourceAssessment.hasSubstantiveCue||project?.status!=="COMPLETED"||!project?.individualContribution?.trim();
 const stageOrder=foundation?["contribution","architecture","tests","readme"]:({"1st Year":["architecture","readme","tests"],"2nd Year":["architecture","security","tests"],"3rd Year":["tests","outcome","architecture"],"4th Year":["deployment","tests","outcome"]}[yr]||["architecture","tests","readme"]);
 const priorities=[...needed.map(c=>c.action),...stageOrder,...view.actions.map(x=>x.id)].filter(Boolean);
 const actionMap=new Map(view.actions.map(x=>[x.id,x]));
 const chosen=[...new Set(priorities)].filter(x=>actionMap.has(x)).slice(0,3);
 if(chosen.length===3&&!chosen.some(id=>["tests","architecture","security","deployment","quality"].includes(id))){chosen[2]=["PLANNED","IN_PROGRESS"].includes(project?.status)?"architecture":"tests";}
 const actions=chosen.map(id=>{
  const aligned=criteria.filter(c=>c.action===id),priority=needed.find(c=>c.action===id);
  const action=actionMap.get(id),details=MENTOR_TASKS[id];
  const scope=foundation||yr==="1st Year"?"Start with one small workflow you can explain, and a real input and output.":yr==="2nd Year"?"Compare one design choice, exercise an invalid input and capture the observed response.":yr==="3rd Year"?"Show one technical decision and a measured or reproducible result, including a limitation.":yr==="4th Year"?"Reproduce one workflow from a clean start, include a failure/recovery check and rehearse your interview explanation.":"Choose one manageable workflow and record its result.";
  return {...action,...details,done:details.done+" "+scope,focus:priority?.title||aligned[0]?.title||action.title,evidenceStatus:priority?"needs":"unknown",criterionIds:aligned.map(c=>c.id),action:priority?.id==="ml"?priority.next:action.action};
 });
 const verdict=view.sourceAssessment.hasImplementationCue?"Recognized implementation cues are available. Reproduce one actual workflow and verify its boundaries and test results before making quality claims.":view.staticEvidence.status==="NOT_REQUESTED"?"Start with one clear, demonstrable workflow. A public review is optional; private projects can be demonstrated locally.":view.staticEvidence.explanation;
 const questions=[];
 if(has("PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_URLS","PY_DJANGO_FORM"))questions.push("How does a Django URL reach the view, form, model and template in your own workflow?");
 if(has("PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY"))questions.push("Trace your FastAPI request through the route, dependency, schema and service where present. How do you verify an invalid request?");
 else if(has("JAVA_WEB_HANDLER","JS_WEB_HANDLER","PY_WEB_HANDLER"))questions.push("Trace one actual HTTP request: what does each layer do if the input is invalid?");
 if(has("JAVA_PERSISTENCE","JS_PERSISTENCE","PY_PERSISTENCE"))questions.push("Explain one data operation: what happens when it fails or the input is repeated?");
 if(has("JS_UI_STATE"))questions.push("How does your actual UI recover from a failure?");
 else if(has("JS_API_CALL"))questions.push("How does the API client handle a failed response?");
 if(has("PY_ML_WORKFLOW","PY_EVALUATION"))questions.push("How did you avoid leakage, choose a baseline and evaluate held-out data?");
 if(has("JAVA_TEST_ASSERTION","PY_TEST_ASSERTION","PY_DJANGO_TEST","PY_FASTAPI_TEST","JS_TEST_ASSERTION","JAVA_WEB_TEST"))questions.push("Which real assertion matters most, and what result did you observe?");
 if(!questions.length){
  const declaredTech=view.technologies.join(" ").toLowerCase();
  if(/\bdjango\b/.test(declaredTech))questions.push("You listed Django: explain the actual role of one URL, view and model if you used them.");
  else if(/\b(?:react|javascript|typescript)\b/.test(declaredTech))questions.push("You listed web technologies: explain one component or request from your own implementation and its failure state.");
  else if(/\b(?:tensorflow|scikit-learn|pytorch|yolo|machine learning)\b/.test(declaredTech))questions.push("You listed ML tools: explain your data split, baseline and evaluation metric if used.");
 }
 if(["PLANNED","IN_PROGRESS"].includes(project?.status))questions.push("Which smallest workflow do you intend to finish, and how will you demonstrate it?");
 if(questions.length<2)questions.push("What problem is this project solving and how can you reproduce a real input and output?");
 if(questions.length<3)questions.push("How would you test one invalid input or a failure case?");
 const focusedQuestions=[...questions.slice(0,3),"What did you personally implement, what trade-off did you make, and what would you change next?"];
 const current=project?.publicEvidence?.archiveCoverage,previous=project?.publicEvidence?.previousReview;
 const comparison=current&&previous&&project.publicEvidence.sourceStatus==="CHECKED_ARCHIVE"&&current.commitSha!==previous.commitSha?{
   date:previous.fetchedAt,commit:previous.commitSha,added:(view.staticEvidence.ids||[]).filter(id=>!(previous.indicators||[]).includes(id)),priorImplementation:previous.meaningfulImplementation,currentImplementation:current.meaningfulImplementation,priorTests:previous.meaningfulTests,currentTests:current.meaningfulTests
 }:null;
 return {...view,assessment,verdict,strengths,actions,criteria,questions:focusedQuestions,comparison};
}
export function nextProjects(profile,rows){
 if(!Array.isArray(rows))return {status:"unavailable",ideas:[]};
 const projects=rows.filter(x=>x?.status!=="ARCHIVED");
 const active=projects.find(x=>x.status==="IN_PROGRESS")||projects.find(x=>x.status==="PLANNED");
 const goal=profile?.exploring===true?null:canonicalProjectRole(profile?.dreamRole);
 const known=terms(profile?.skills);
 const recorded=new Set(known.map(skillKey));
 const existing=new Set(projects.flatMap(p=>terms(p.techStack).map(skillKey)));
 const finished=projects.filter(x=>x.status==="COMPLETED"),completed=finished.length;
 const finalYear=profile?.currentYear==="4th Year";
 const incompleteEvidence=finished.find(x=>!x.individualContribution||!x.achievements||!improvementIds(x).includes("tests")||!improvementIds(x).includes("readme"));
 const sourceProjects=finished.filter(x=>sourceEvidence(x.publicEvidence).implementation>0);
 const testedProject=sourceProjects.find(x=>sourceEvidence(x.publicEvidence).ids.some(id=>/TEST|ASSERTION/.test(id)));
 const evidenceGap=sourceProjects.find(x=>reviewedSourceEvidence(x.publicEvidence).rows.some(r=>r.id==="testSource"&&r.status!=="observed"));
 const paused=profile?.weeklyHours===0;
 const small=!profile||profile.currentYear==="1st Year"||!Number.isInteger(profile.weeklyHours)||profile.weeklyHours<=2;
 const ideas=[];
 if(active)ideas.push({title:"Finish or narrow "+active.projectName,skills:terms(active.techStack).slice(0,6),task:"Choose one core workflow, finish only that, test one success and failure, then record your own contribution and actual result.",reason:"You already have a project marked "+active.status.toLowerCase().replace("_"," ")+". Completing one clear outcome can be more useful than starting another.",kind:"existing",projectId:active.id});
 if(!active&&incompleteEvidence&&(finalYear||completed>=2))ideas.push({
  title:"Strengthen evidence for "+incompleteEvidence.projectName,skills:terms(incompleteEvidence.techStack).slice(0,6),
  task:"Document your individual contribution, reproduce a core workflow and record an actual test or outcome. Add only useful improvements before considering another project.",
  reason:finalYear?"Your recorded final year makes clear evidence from existing work a useful priority.":"You have several completed records; deepen one before accumulating more projects.",
  kind:"existing",projectId:incompleteEvidence.id});
 if(!active&&!ideas.length&&evidenceGap&&completed>0)ideas.push({title:"Level up "+evidenceGap.projectName+" with one tested failure case",skills:terms(evidenceGap.techStack).slice(0,6),task:"Use your current stack to add or verify one real failure/edge case and record an assertion/result. Check existing tests first; sampled evidence is not the full repository.",reason:"The saved static sample includes implementation evidence but not demonstrated test assertions. Deepen a real existing workflow rather than collect more tools.",kind:"existing",projectId:evidenceGap.id});
 if(!active&&!ideas.length&&testedProject&&goal==="Backend Engineer")ideas.push({title:"Level up to a reliable import or recovery workflow",skills:["REST APIs","SQL","Testing"],task:"Build a small local import or processing workflow using fictional records, reject invalid input, support safe reruns and test a recovery boundary.",reason:"An existing project has sampled implementation/test signals. A different failure-focused workflow expands practice without assuming mastery.",kind:"new",prerequisites:["REST APIs","SQL","Testing"].filter(s=>!recorded.has(skillKey(s)))});
 if(goal&&Object.hasOwn(CATALOG,goal)){
   const candidates=CATALOG[goal].map(([title,skills,task])=>({title,skills,task,novel:skills.filter(s=>!existing.has(skillKey(s))),prerequisites:skills.filter(s=>!recorded.has(skillKey(s)))}))
      .filter(x=>!projects.some(p=>normalize(p.projectName)===normalize(x.title)))
      .sort((a,b)=>completed?b.novel.length-a.novel.length:a.prerequisites.length-b.prerequisites.length);
   if((!active||(!small&&!finalYear))&&!(finalYear&&ideas.length))for(const c of candidates.slice(0,ideas.length?1:finalYear?1:2))ideas.push({...c,kind:"new",reason:completed?(c.novel.length?"Practise topics not listed in your portfolio yet; check whether you have already used them.":"Deepen practice with a different workflow, rather than collect more technologies."):"A reviewed role-relevant practice idea, not a prediction of market demand."});
 } else if(!active&&ideas.length===0){
   const python=recorded.has("python"),web=recorded.has("html")||recorded.has("javascript"),sql=recorded.has("sql");
   const title=python?"Tiny Python task organizer":web?"Simple personal study checklist":sql?"Fictional study-hours table":"One small career exploration artifact";
   const skills=python?["Python","Testing"]:web?["HTML","CSS"]:sql?["SQL"]:["Git","Documentation"];
   const task=python?"Use fictional tasks, print/filter a list and test an empty list.":web?"Make a tiny static checklist; try it on a narrow screen.":sql?"Create fictional study records and query one summary, then check the total.":"Explore a reviewed role, complete one tiny starter activity, and write what you enjoyed.";
   ideas.push({title,skills,task,kind:"new",prerequisites:skills.filter(s=>!recorded.has(skillKey(s))),reason:goal?"This goal is outside the reviewed technical project catalogue; this is optional general practice, not a personalised role recommendation.":"A small experiment lets you explore without committing to a career direction."});
 }
 const effort=paused?"You recorded zero weekly study hours. Save an idea for later, with no deadline.":small?"Start with one small 20–30 minute practice session, or less if needed.": "Start with a 30–60 minute practice session, then split the remaining work across your available weeks.";
 return {status:paused?"paused":goal&&!Object.hasOwn(CATALOG,goal)?"unsupported":"ready",ideas,effort,timing:guidanceTiming(profile),completed};
}
export function resumeProjectDraft(project){
 if(project?.status!=="COMPLETED"||!project.projectName?.trim())return null;
 const parts=[project.projectName.trim().slice(0,150), "• "+(project.individualContribution?.trim()||"[Describe what you personally implemented]")];
 if(project.techStack?.length)parts.push("• Technologies used (confirm you can explain each): "+terms(project.techStack).join(", "));
 if(project.achievements?.trim())parts.push("• "+project.achievements.trim());
 else parts.push("• [Add an actual tested result or outcome if you have evidence]");
 return parts.join("\n");
}

export function reviewDownload(project,profile){
 const review=projectReview(project,profile),e=project?.publicEvidence,interview=mentorReview(project,profile);
 return ["CareerOS — Private project review",project?.projectName||"Untitled project",
  "Status (self-reported): "+(project?.status||"UNSPECIFIED"),"Description: "+(project?.description||"Not recorded"),
  "Individual contribution (self-reported): "+(project?.individualContribution||"Not recorded"),
  "Actual achievements (self-reported): "+(project?.achievements||"Not recorded"),
  "Declared technologies: "+(review.technologies.join(", ")||"None recorded"),
  e?"Public GitHub evidence snapshot retrieved: "+e.fetchedAt+" | "+e.repositoryUrl:"No saved public evidence.",
  e?manifestExplanation(e.manifestStatus):"", "Checked manifests: "+review.manifestFiles.join(", "), "Recognized dependency declarations: "+review.dependencySignals.join("; "), "File indicators: "+review.fileIndicators.join(", "),
  "README: "+readmeEvidence(e).explanation+" "+readmeEvidence(e).labels.join(", "),"Source review: "+review.staticEvidence.explanation,review.staticEvidence.coverage?"Pinned commit: "+review.staticEvidence.coverage.commitSha+" | implementation files with recognized implementation/model/validation cues: "+review.staticEvidence.coverage.meaningfulImplementation+"; test files with recognized cues: "+review.staticEvidence.coverage.meaningfulTests:"","Reviewed implementation files: "+review.staticEvidence.implementation+"; reviewed test files: "+review.staticEvidence.tests,...review.staticEvidence.details.map(x=>x.title+": "+x.evidence+" "+x.action),
  ...reviewScopeLines(e),"Overall project rating unavailable — static evidence cannot establish overall quality.",interview.assessment.basis,
  "Checklist evidence counts: "+Object.entries(interview.assessment.counts).map(([status,count])=>interviewEvidenceStatuses[status]+": "+count).join("; "),
  interview.assessment.scope,
  "Observed categories: "+review.observed.join(", "),"Signals not found: "+review.missing.join(", "),"Not assessed: "+review.unassessed.join(", "),
  "Filename signals and dependency declarations do not prove code quality, security, authorship, working tests or deployment.",...review.strengths.map(x=>x.title+": "+x.detail),review.roleNote||"",
  "Recorded improvement checks: "+review.checks.join(", "),"Top suggested actions:",...interview.actions.map(x=>x.title+": "+x.action),
  "Interview evidence checklist (not a hiring score):",...interview.criteria.map(c=>c.title+" — "+c.status+": "+c.evidence+" Next: "+c.next),
  review.timing?.reason||"No academic-year estimate is assumed.",review.timing?.graduation||"",review.timing?.availability||"",
  "No employer score, verified mastery or market prediction."].join("\n");
}

// The selected private project's declared metadata and saved public indicators are
// context, not proof of authorship or mastery. Recommendations are small local
// practice proposals: do not read a resume, contact a provider or infer hiring value.
export function contextualNextProjects(profile,rows,selectedProject=null){
 if(!Array.isArray(rows))return {status:"unavailable",ideas:[],timing:guidanceTiming(profile)};
 const base=nextProjects(profile,rows);
 const current=selectedProject&&rows.some(p=>p?.id===selectedProject.id)?selectedProject:null;
 const activeRows=rows.filter(p=>p&&p.status!=="ARCHIVED");
 const goal=profile?.exploring===true?null:canonicalProjectRole(profile?.dreamRole);
 const recorded=new Set(terms(profile?.skills).map(skillKey));
 const hours=Number.isInteger(profile?.weeklyHours)&&profile.weeklyHours>=0?profile.weeklyHours:null;
 const paused=hours===0,small=hours==null||hours<=2||profile?.currentYear==="1st Year",finalYear=profile?.currentYear==="4th Year";
 const countCompleted=activeRows.filter(p=>p.status==="COMPLETED").length;
 const immediate=nextGoal(profile?.nextGoal);
 const evidenceFirst=finalYear||["FIND_INTERNSHIP","PREPARE_PLACEMENTS"].includes(immediate?.id);
 const limit=small||evidenceFirst?1:2;
 const hoursLabel=hours+" "+(hours===1?"hour":"hours")+" per week";
 const scope=paused?"You set 0 hours per week. Keep this as an idea for later; no work is scheduled.":hours==null?"Weekly availability is not recorded. Start with one short optional practice session.":small?"Use one 20–30 minute starter session within your "+hoursLabel+"; grow only when it fits.":evidenceFirst?"Within your "+hoursLabel+", prioritize one demonstrable improvement and its evidence rather than a large new app.":"Within your "+hoursLabel+", begin with a 30–60 minute session, then split the remaining work over available weeks.";
 const priorTech=new Set(activeRows.flatMap(p=>terms(p.techStack)).map(skillKey));
 const portfolioContext=countCompleted===0?"No completed project is recorded yet; a small demonstrable outcome comes first.":countCompleted===1?"One completed project is recorded; deepen it before accumulating unrelated tutorials.":countCompleted+" completed projects are recorded; choose a distinct outcome instead of another similar project.";
 const seen=(pattern,except=null)=>activeRows.some(p=>p!==except&&pattern.test((p.projectName||"")+" "+(p.description||"")));
 const stageStep=profile?.currentYear==="1st Year"?"Keep the first version tiny: five fictional examples and one core workflow.":profile?.currentYear==="2nd Year"?"Add one invalid-input test and explain one design trade-off.":profile?.currentYear==="3rd Year"?"Compare a simple baseline or alternative and record one real result with its limitations.":finalYear?"Demonstrate a reliable local run and failure recovery; keep a concise interview evidence note.":"Start with one small practice case.";
 const make=(idea)=>({...idea,steps:idea.steps?[...idea.steps.slice(0,2),stageStep+" "+idea.steps[2]]:idea.steps,skills:terms(idea.skills).slice(0,6),prerequisites:terms(idea.skills).filter(s=>!recorded.has(skillKey(s))),scope,reason:idea.reason+" "+portfolioContext});
 const enrich=idea=>make({...idea,steps:["Define one input/output example or a small fictional dataset.","Implement the smallest workflow described above; reuse your current tools where practical.","Check a normal and invalid case, save actual results and explain your personal contribution."],resumeEvidence:"After completing it, describe the problem, your specific implementation and a reproducible outcome. Do not claim metrics unless you measured them."});
 if(!current||current.status==="ARCHIVED"){
   return {...base,ideas:base.ideas.slice(0,limit).map(enrich),scope};
 }
 const title=String(current.projectName||"your selected project").trim().slice(0,100)||"your selected project";
 const text=(title+" "+(typeof current.description==="string"?current.description:"")).toLowerCase();
 const declared=terms(current.techStack),deps=strings(current.publicEvidence?.dependencySignals),ids=new Set(sourceEvidence(current.publicEvidence).ids);
 const declaredText=declared.join(" ").toLowerCase(),reviewedText=deps.join(" ").toLowerCase();
 const has=(...x)=>x.some(id=>ids.has(id));
 const webPattern=/\b(?:spring boot|spring mvc|react|flask|fastapi|express|next\.js|node\.js)\b/,mlPattern=/\b(?:pytorch|scikit-learn|tensorflow|yolo|opencv|machine learning)\b/;
 const djangoObserved=/\bdjango\b/.test(reviewedText)||has("PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_URLS");
 const django=djangoObserved||/\bdjango\b/.test(declaredText);
 const webObserved=djangoObserved||webPattern.test(reviewedText)||has("JAVA_WEB_HANDLER","JS_WEB_HANDLER","PY_WEB_HANDLER","JS_UI_STATE","JS_API_CALL");
 const web=django||webObserved||webPattern.test(declaredText);
 const mlObserved=mlPattern.test(reviewedText)||has("PY_ML_WORKFLOW","PY_EVALUATION");
 const ml=mlObserved||mlPattern.test(declaredText);
 const isLibrary=/\b(?:books?|bookstore|reading room|local library|library management|library catalog)\b/.test(text);
 const isClassifier=/\b(?:classification|classifier|image recognition|computer vision|crop|pest)\b/.test(text);
 const domain=isLibrary?"book":/\b(?:product|store|shop|ecommerce|e-commerce)\b/.test(text)?"product":/\b(?:bus|transport|transit)\b/.test(text)?"route":/\b(?:task|study|student|career)\b/.test(text)?"task":"fictional record";
 const grounding=django?djangoObserved?"The saved source/dependency evidence includes Django signals.":"Your declared technologies include Django; that is self-reported.":ml?mlObserved?"The saved source/dependency evidence includes ML/computer-vision signals.":"Your declared technologies include ML/computer-vision tools; these are self-reported.":web?webObserved?"The saved source/dependency evidence includes web-development signals.":"Your declared technologies include web-development tools; these are self-reported.":declared.length?"Your declared technologies include "+declared.slice(0,3).join(", ")+"; these are self-reported.":"Your recorded project description gives a starting point for practice.";
 const focus=(goal?"Your recorded goal is "+goal+".":"Your career direction is open; use this as an exploration rather than a commitment.")+(immediate?.id&&immediate.id!=="NOT_SURE"?" Your current priority is "+immediate.label.toLowerCase()+".":"");
 const outcomeContext=current.individualContribution?.trim()&&current.achievements?.trim()?"You have recorded a contribution and result; add new measured evidence only after verifying it.":"Your own contribution and outcome are not both recorded; use this task to capture them truthfully.";
 const byRole=(key)=>goal===key;
 const ideas=[];
 const extension=({name,skills,task,steps,resumeEvidence,reason})=>make({title:name,kind:"existing",projectId:current.id,skills,task,steps,resumeEvidence,reason:grounding+" "+focus+" "+reason+" "+outcomeContext});
 const coreEvidence=()=>extension({name:"Finish one demonstrable workflow in "+title,skills:declared.length?declared.slice(0,4):terms(profile?.skills).slice(0,3),task:"Choose one actual workflow you personally own and make it reproducible before starting a new project.",steps:["Write its intended input, output and what currently fails.","Finish that one workflow using fictional data, then check a normal and invalid input.","Save actual output/test results and a short note about your own change."],resumeEvidence:"A specific implemented workflow, tested failure case and reproducible result can support a truthful project bullet after you complete it.",reason:"Strengthen the selected project’s demonstrable evidence and your own contribution before expanding."});
 if(current.status!=="COMPLETED"||(finalYear&&sourceEvidence(current.publicEvidence).implementation===0&&!current.individualContribution?.trim())){
  return {...base,status:paused?"paused":base.status,ideas:[coreEvidence()],scope};
 }
 if((byRole("AI/ML Engineer")||byRole("Data Scientist"))&&web&&!ml){
  const recommendationCue=/\b(?:recommend(?:ation|er|ations)?|ranking|relevance)\b/i;
  const existingRecommendation=activeRows.some(p=>{const description=(p.projectName||"")+" "+(p.description||"");return recommendationCue.test(description)&&(!isLibrary||p.id===current.id||/\b(?:books?|bookstore|reading room|local library|library catalog|library management)\b/i.test(description));});
  const topic=isLibrary?"book search and recommendation":domain==="fictional record"?"search relevance":domain+" ranking";
  const verb=existingRecommendation?"Compare or extend recorded": "Build an evaluated";
  ideas.push(extension({name:verb+" "+topic+" baseline alongside "+title,skills:["Python","Data preprocessing","Model evaluation","Information retrieval"],task:"Build a small independent ranking experiment using fictional "+domain+" data before connecting it to the web app. "+(existingRecommendation?"Your portfolio already mentions recommendation or ranking; reuse or compare that work instead of duplicating it.": "A keyword/content baseline is enough for the first scope."),steps:profile?.currentYear==="1st Year"||hours!=null&&hours<=2?["Make five fictional "+domain+" examples and pick three simple queries.","Write one keyword search rule and check its output on the three examples.","Show one match and one failure; explain why the keyword rule is limited."]:profile?.currentYear==="2nd Year"?["Construct a small fictional dataset with known expected matches.","Choose a keyword or content rule, explain its design and test an empty query.","Compare expected versus actual output; document how you would improve the design."]:finalYear?["Freeze one tiny held-out fictional dataset and a simple keyword baseline.","Reproduce actual ranking results from a clean local run and handle invalid or missing input.","Record one measured metric, recovery behavior and a concise trade-off for interviews."]:["Create a small synthetic "+domain+" dataset and a handful of relevance labels you define; keep evaluation examples separate.","Implement a simple keyword baseline and, only if manageable, a content-similarity variant. Compare actual ranked results on held-out examples.","Document one real metric (e.g. precision@k: the fraction of top-k results labeled relevant), one failure case and your own integration decision."],resumeEvidence:"A reproducible baseline comparison, evaluation methodology and limitations would show applied ML/information-retrieval reasoning in addition to web development. Use measured results only.",reason:"This connects the selected "+(django?"Django":"web")+" work to the AI/data goal without forcing another generic classifier project."}));
 }else if((byRole("AI/ML Engineer")||byRole("Data Scientist"))&&ml){
  ideas.push(extension({name:"Make the evaluation of "+title+" reproducible",skills:["Python","Model evaluation","Data preprocessing","Statistics"],task:"Compare one simple baseline to the existing model on a separate synthetic or appropriately permitted held-out set; avoid inventing accuracy or using real private records.",steps:["Write the task and a baseline, then separate held-out examples before tuning.","Measure one relevant metric and inspect "+(isClassifier?"two misclassifications":"two actual errors")+".","Save data-split methodology, true results and one limitation you would address."],resumeEvidence:"A measured baseline comparison and honest error analysis demonstrate evaluation depth rather than only a model/library name.",reason:"The current project already has declared or observed ML signals. Strengthen evaluation, not another similar training demo."}));
 }else{
  const specs={
   "Backend Engineer":{name:"Make one "+domain+" API workflow reliable in "+title,skills:["REST APIs","SQL","Testing"],task:"Use one real local request/data workflow from your project; exercise valid, invalid and repeated inputs.",steps:["Trace the actual request and data boundary.","Implement or extend one validation and one repeat/recovery case using fictional records.","Run existing or new appropriate tests and document actual results."],resumeEvidence:"A reproducibly tested validation/recovery boundary and documented API behavior would strengthen your backend evidence."},
   "Full-stack Engineer":{name:"Build a tested end-to-end "+domain+" workflow in "+title,skills:["REST APIs","JavaScript","SQL","Testing"],task:"Connect one small actual UI interaction to a validated API and data operation; demonstrate failure recovery.",steps:["Choose one real interaction and map UI → API → data.","Implement loading, invalid input and a safe rejected response with fictional data.","Check the end-to-end outcome and record your own change and results."],resumeEvidence:"One traceable, tested vertical slice supports a more specific full-stack project bullet."},
   "Frontend Engineer":{name:"Make one real interaction in "+title+" accessible and recoverable",skills:["HTML","CSS","JavaScript","Accessibility","Testing"],task:"Improve a single existing interface with keyboard support, loading/empty/error behavior and narrow-screen layout.",steps:["Identify a real interaction or view; try it on keyboard and mobile.","Add a clear empty/error/retry state using a fictional failed response.","Document a real accessibility or interaction test outcome."],resumeEvidence:"A concrete before/after interaction and verified accessibility/error behavior would demonstrate frontend engineering beyond styling."},
   "Data Analyst":{name:"Build a checked "+domain+" metrics report from "+title,skills:["SQL","Data visualization","Statistics"],task:"Create fictional records inspired by the domain and calculate two explainable metrics; cross-check totals.",steps:["Define metric meaning and sample fictional rows.","Query and visualize two metrics; handle missing rows.","Cross-check totals independently and document uncertainty."],resumeEvidence:"A clear metric definition, validated SQL calculation and explanatory visualization can support a measurable analysis example."},
   "Data Engineer":{name:"Add a reliable fictional "+domain+" data import beside "+title,skills:["Python","SQL","Data quality","Data pipelines"],task:"Build a small repeatable import with schema validation and safe reruns; use synthetic records.",steps:["Define a small input schema and expected output.","Reject malformed rows and avoid duplicate inserts on rerun.","Record a normal run and recovery scenario with real results."],resumeEvidence:"A reproducible ingestion and recovery demonstration supports a concrete data-engineering outcome."},
   "DevOps Engineer":{name:"Reproduce and verify a local delivery workflow for "+title,skills:["Linux","Docker","CI/CD","Observability"],task:"Reuse existing build/run tools where possible; demonstrate a local health check and recovery, not paid hosting.",steps:["Identify existing setup; choose one local runnable workflow.","Add or verify one startup/health check with fictional config.","Record a real failed startup and recovery, and document local setup."],resumeEvidence:"Actual reproducible delivery instructions and a verified recovery example would support DevOps evidence."},
   "Cybersecurity Engineer":{name:"Verify one defensive boundary in "+title,skills:["Security fundamentals","Threat modeling","Testing"],task:"In your own local toy workflow, test a rejected input or unauthorized synthetic access if relevant. Do not probe external systems.",steps:["Identify your own data/input boundary and expected rejection.","Use fictional input or two synthetic accounts to check a permitted and rejected behavior.","Document actual results, remediation and remaining limitations without exposing secrets."],resumeEvidence:"A documented defensive test and verified correction can support secure-development evidence, not a claim of a full audit."},
   "Mobile Engineer":{name:"Add offline or error recovery to one workflow from "+title,skills:["Mobile UI","Accessibility","Testing"],task:"Implement a small mobile interaction or companion local screen and demonstrate offline/error recovery with fictional records.",steps:["Sketch one workflow and its narrow-screen states.","Implement local initial, empty and failed states.","Test touch/keyboard behavior and recovery; record actual output."],resumeEvidence:"One demonstrated mobile failure-recovery workflow and interface test adds specific practical evidence."},
   "Software Engineer":{name:"Make one core operation in "+title+" robust",skills:["OOP","DSA","Testing"],task:"Choose an actual algorithm or core workflow and make its inputs, outputs and failure cases reproducible.",steps:["Write expected behavior and a tiny fictional example.","Implement or improve the operation and compare one design trade-off.","Run boundary tests and document actual results."],resumeEvidence:"A clear design decision, tested edge case and reproducible result is more valuable than a longer tool list."}
  };
  const spec=(goal&&Object.hasOwn(specs,goal)?specs[goal]:null)||{name:"Strengthen one demonstrable workflow in "+title,skills:declared.length?declared.slice(0,3):terms(profile?.skills).slice(0,3),task:"Choose one actual feature you personally understand; document and test its behavior using fictional data.",steps:["Identify a workflow and what you expect it to do.","Work on one meaningful change and reproduce it locally.","Record one success/failure case and explain what you enjoyed or learned."],resumeEvidence:"A specific personal contribution and actual verified result help you explain a project truthfully."};
  ideas.push(extension({...spec,reason:goal&&Object.hasOwn(CATALOG,goal)?"This is a focused next step for the selected project and role, not a separate generic tutorial.": "This is exploration or general practice; your career direction is not forced."}));
 }
 // Prefer one improvement for tight availability, final year, and early exploration.
 // More time permits a distinct second candidate only if its topic is not already
 // in the recorded portfolio and it contributes a complementary skill.
 if(limit>1&&goal&&Object.hasOwn(CATALOG,goal)){
  const candidates=(CATALOG[goal]||[]).map(([name,skills,task])=>({name,skills,task,novel:skills.filter(s=>!priorTech.has(skillKey(s)))}))
    .filter(c=>!activeRows.some(p=>normalize(p.projectName)===normalize(c.name)))
    .filter(c=>!c.name.toLowerCase().includes("classifier")&&!c.name.toLowerCase().includes("error analysis")&&!c.name.toLowerCase().includes("baseline experiment") || !ml&&!web)
    .sort((a,b)=>b.novel.length-a.novel.length);
  const c=candidates.find(x=>x.novel.length>0&&x.skills.some(s=>recorded.has(skillKey(s))));
  if(c&&!seen(new RegExp(c.name.split(" ").filter(w=>w.length>5).map(w=>w.replace(/[^a-zA-Z0-9]/g,"")).filter(Boolean).join("|")||"(?!)","i")))ideas.push(enrich({title:c.name,skills:c.skills,task:c.task,kind:"new",reason:"After completing the improvement above, this distinct practice introduces "+c.novel.slice(0,2).join(" and ")+" not listed in prior portfolio technologies; confirm what you already know. "+focus}));
 }
 return {...base,status:paused?"paused":base.status,ideas:ideas.slice(0,limit),scope};
}
