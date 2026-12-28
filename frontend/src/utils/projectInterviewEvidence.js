import {readmeEvidence} from "./projectReadme.js";
// A practical interview preparation checklist, not a universal employer score.
// Only use the private record and bounded public review already available on the page.
export const interviewEvidenceStatuses=Object.freeze({
 observed:"Observed cue",
 recorded:"Recorded context",
 needs:"Evidence to add",
 unknown:"Not assessed",
 conditional:"If relevant"
});
export function projectStatusLabel(status){
 const labels={PLANNED:"Planned",IN_PROGRESS:"In progress",COMPLETED:"Completed",ARCHIVED:"Archived"};
 return Object.hasOwn(labels,status)?labels[status]:"Unspecified";
}
const text=value=>typeof value==="string"&&value.trim().length>0;
export function projectInterviewEvidence(project,profile,view){
 const source=view.staticEvidence||{},ids=new Set(source.ids||[]),observed=new Set(view.observed||[]);
 const has=(...values)=>values.some(x=>ids.has(x));
 const rows=new Map((view.sourceAssessment?.rows||[]).map(x=>[x.id,x]));
 const role=view.role,roleKnown=!!role;
 const tech=[...(view.technologies||[]),...(view.dependencySignals||[]).map(s=>s.split(" — ")[0])].join(" ").toLowerCase();
 const web=has("JAVA_WEB_HANDLER","JS_WEB_HANDLER","PY_WEB_HANDLER","PY_DJANGO_VIEW","PY_FASTAPI_ROUTE","JS_API_CALL")||/\b(?:django|spring boot|flask|fastapi|express)\b/.test(tech);
 const data=has("JAVA_PERSISTENCE","PY_PERSISTENCE","PY_DATA_TRANSFORM","JS_PERSISTENCE","PY_DJANGO_MODEL","PY_SQLALCHEMY_MODEL")||/\b(?:sql|sqlalchemy|sqlmodel|mongodb|database|postgresql|mysql|pandas)\b/.test(tech);
 const ml=has("PY_ML_WORKFLOW","PY_EVALUATION")||/\b(?:machine learning|scikit-learn|pytorch|tensorflow|opencv|yolo|model evaluation)\b/.test(tech);
 // Backend routes, HTTP client/test calls, README HTML and repository language
 // statistics are not independent evidence of an actual user-facing UI.
 const ui=has("JS_UI_STATE")||/\b(?:react|angular|vue|next\.js|thymeleaf|android|flutter|swiftui|mobile ui|html|css)\b/.test(tech);
 const scale=ml||data||web||role==="DevOps Engineer"||/\b(?:performance|scalability|latency|throughput|large dataset)\b/i.test((project?.description||"")+" "+(project?.achievements||""));
 const completed=project?.status==="COMPLETED",inProgress=["PLANNED","IN_PROGRESS"].includes(project?.status);
 const placement=["3rd Year","4th Year"].includes(profile?.currentYear)||["FIND_INTERNSHIP","PREPARE_PLACEMENTS"].includes(profile?.nextGoal);
 const recordedContribution=text(project?.individualContribution),recordedResult=text(project?.achievements);
 const criteria=[];
 function add(id,title,status,evidence,next,action,priority=0){
  criteria.push({id,title,status,evidence,next,action,priority});
 }
 const rub=id=>rows.get(id);
 const rubricStatus=id=>rub(id)?.status||"unknown";
 const readme=readmeEvidence(project?.publicEvidence);
 const scopeStatus=readme.hasPurpose?"observed":text(project?.description)?"recorded":"unknown";
 add("purpose","Problem, purpose & scope",scopeStatus,
  readme.hasPurpose?"A recognizable public README purpose or introductory description cue was observed. Actual usefulness and scope remain unverified.":text(project?.description)?"You recorded a short project description. Its actual scope remains unverified.":"No purpose evidence was established. The description and README are optional.",
  "Write the user/problem, one core workflow, expected result and one deliberate out-of-scope decision.","readme",97);
 add("ownership","Personal contribution & decisions",recordedContribution?"recorded":"needs",
  recordedContribution?"Your own contribution is recorded; authorship and understanding are not independently verified.":"Your personal contribution is not yet recorded, including for team or tutorial work.",
  "Describe one specific change you made, an alternative you considered, why you chose it and how you verified it.","contribution",100);
 const substantial=view.sourceAssessment?.hasImplementationCue===true;
 const implementationCue=has("JAVA_IMPLEMENTATION","PY_IMPLEMENTATION","JS_IMPLEMENTATION","JAVA_WEB_HANDLER","PY_FASTAPI_ROUTE","PY_SERVICE","PY_DJANGO_VIEW","JS_WEB_HANDLER","JS_UI_STATE","PY_ML_WORKFLOW");
 const architectureCue=observed.has("Architecture / structure")||has("JAVA_SERVICE","PY_DJANGO_URLS","PY_FASTAPI_DEPENDENCY","PY_SERVICE","PY_PYDANTIC_SCHEMA","PY_SQLALCHEMY_MODEL");
 add("implementation","Implementation & demonstrable workflow",implementationCue?"observed":"unknown",
  implementationCue?"Substantive implementation shapes are present; working behavior and completeness were not tested. Your recorded status is "+projectStatusLabel(project.status)+".":inProgress?"Your recorded status is "+projectStatusLabel(project.status)+". A demonstrable result can be your next milestone.":substantial?"Some specialized implementation cues are visible elsewhere in the checklist. A distinct general implementation pattern or run was not established.":completed?"You marked the project completed, but sufficient implementation source or a verified run is unavailable.":"Working implementation was not assessed.",
  "Demonstrate one real input → processing → output in your own local project and show expected versus actual results.","architecture",98);
 add("architecture","Architecture & technical trade-offs",architectureCue?"observed":"unknown",
  architectureCue?"A source-directory, service, schema or URL mapping structure cue is visible. Design quality and trade-offs were not assessed.":"No independent structure cue was established by this review; other design evidence may exist.",
  "Sketch one concrete flow, responsibilities and a trade-off (simplicity, separation, storage or API choice). Avoid unnecessary layers.","architecture",84);
 add("quality","Readability & maintainability",observed.has("Code quality tooling")?"observed":"unknown",
  observed.has("Code quality tooling")?"A recognized lint/quality-tool configuration filename was observed; code readability and passing checks remain unverified.":"Readability, maintainability and actual tool output were not assessed; a small project need not use a particular checker.",
  "Review one real module for naming, duplication and error handling; run existing checks if available and explain one improvement.","quality",58);
 add("role","Role fit & sensible technology choices",!roleKnown?"conditional":(view.relevant||[]).length?"recorded":"unknown",
  !roleKnown?"No target role is required. A small project can help you find your direction.":(view.relevant||[]).length?"Declared technologies connect to the reviewed goal: "+view.relevant.join(", ")+". This does not verify proficiency.":view.roleNote||"A reviewed role-relevance connection was not established from the available evidence. This is not a hiring or fit judgment.",
  "Explain why you chose this technology for the project; connect the actual work to your goal without forcing unrelated technologies.","architecture",62);
 const designCue=has("JAVA_WEB_HANDLER","JAVA_PERSISTENCE","PY_DJANGO_MODEL","PY_DJANGO_VIEW","PY_DJANGO_FORM","PY_FASTAPI_ROUTE","PY_FASTAPI_DEPENDENCY","PY_PYDANTIC_SCHEMA","PY_SQLALCHEMY_MODEL","PY_PERSISTENCE","PY_DATA_TRANSFORM","JS_API_CALL","JS_PERSISTENCE");
 add("data","Data, API or interface design",designCue?"observed":web||data?"unknown":"conditional",
  designCue?"A reviewed handler, data, form or storage pattern is visible. The correctness of the contract or data model was not established.":web||data?"The declared work suggests a data/API use case, but its design was not verified.":"A data model or API may not be necessary for this project.",
  "Trace one actual request or data operation, specify its expected input/output or schema, and test an invalid case.","architecture",77);
 add("correctness","Correctness, validation & failure handling",rubricStatus("defensive"),
  rub("defensive")?.why||"Actual logic and failure behavior were not assessed.",
  "Exercise a normal input and one deliberately invalid/error case with fictional data; record the actual response and fix a real defect if found.","security",placement?94:86);
 const testSource=rubricStatus("testSource"),testArtifact=rubricStatus("testFiles");
 const testStatus=testSource==="observed"||testArtifact==="observed"?"observed":"unknown";
 add("tests","Meaningful testing & edge cases",testStatus,
  testSource==="observed"?"Recognized assertion/expectation patterns are present; no test was executed.":testArtifact==="observed"?"A test artifact was found, but assertions and test results were not established.":"Test evidence and actual results remain unassessed.",
  "Run existing tests first; verify one normal case, an edge/invalid case and actual pass/fail output. Add a test only for a genuine uncovered need.","tests",placement?96:91);
 add("security","Security & privacy",web||data?"unknown":"conditional",
  observed.has("Security practice")?"A security-related filename or policy cue is visible, not proof of safe authorization, privacy or dependencies.":web||data?"Access, secrets, privacy and dependency security were not audited. Missing configuration evidence is not a vulnerability.":"Review relevant input/secrets safeguards; authentication is not mandatory for every small local project.",
  "In your own local toy system check one relevant input or access boundary with fictional records; keep secrets and private data out of the repository.","security",79);
 const docStatus=readme.hasSetup?"observed":readme.status==="NO_ROOT_README"&&rubricStatus("documentation")==="needs"?"needs":"unknown";
 add("docs","Documentation & reproducibility",docStatus,
  readme.hasSetup?"README setup, usage or test instruction cues were observed; instructions were not run.":docStatus==="needs"?"No recognized README/docs filename was found in the complete inspected tree; other documentation may exist. This is a narrow missing cue, not a defect in project quality.":readme.explanation,
  "Document the problem, actual setup/run steps, fictional example, test commands and known limitations; reproduce the instructions yourself.","readme",placement?85:81);
 const hasBuild=rubricStatus("reproduce")==="observed",hasDemo=text(project?.liveUrl);
 add("demo","Local run, demo & deployment",hasBuild?"observed":hasDemo?"recorded":"unknown",
  hasBuild?"A build, entry or deployment artifact is visible; startup and deployment were not attempted."+(hasDemo?" A demo URL is also recorded but was not fetched.":""):hasDemo?"A demo URL is recorded by you; it was never fetched or verified.":"Actual runnable or deployment evidence was not assessed.",
  "Reproduce the application locally, record one smoke check and one recovery step. A paid deployment is not required.","deployment",placement?90:78);
 add("performance","Performance & scalability",scale?"unknown":"conditional",
  scale?"No performance, resource usage or scaling test was run; static file counts cannot establish speed or capacity.":"Large-scale infrastructure is not expected for a small practice project unless the problem requires it.",
  "If meaningful, choose one relevant workload, measure actual latency or resource use locally and explain limitations; no invented benchmarks.","outcome",54);
 add("usability","Accessibility & usability",ui?"unknown":"conditional",
  ui?"Actual interface usability, keyboard access and mobile layouts were not tested.":"Apply usability checks to any user-facing interface; visual UI may be out of scope.",
  "For a UI, check keyboard navigation, labels, mobile width, loading/error states and a real user workflow; document results.","tests",59);
 add("collaboration","Version control & collaboration",text(project?.publicEvidence?.archiveCoverage?.commitSha)||text(project?.publicEvidence?.repositoryUrl)?"observed":"unknown",
  text(project?.publicEvidence?.archiveCoverage?.commitSha)?"A public commit-pinned snapshot was reviewed; history, authorship and collaboration were not assessed.":text(project?.publicEvidence?.repositoryUrl)?"A public repository snapshot exists; commit history and authorship were not assessed.":"Commit history or team process was not assessed. Private projects can still demonstrate actual version control locally.",
  "Show a few meaningful changes, why they were made and your own contribution; distinguish team or tutorial work.","contribution",61);
 add("results","Actual results & limitations",recordedResult?"recorded":completed?"needs":"conditional",
  recordedResult?"An outcome is recorded by you. Values and claims were not independently verified.":completed?"No actual outcome was recorded for the completed project. Capture a truthful result rather than inventing numbers.":"Record the real outcome when the workflow is demonstrable.",
  "Save one actual output, test result, measured outcome or example, its method and one limitation; only use figures you measured.","outcome",placement?95:89);
 add("originality","Originality, learning & tutorial extension","unknown",
  "No authorship, plagiarism or originality comparison was performed. A public example or starter tutorial does not establish personal ownership.",
  "Identify what came from a tutorial/team, what you changed yourself and why. If learning, implement a distinct extension and document it.","contribution",76);
 add("ml","ML data, evaluation & reproducibility",!ml?"conditional":has("PY_EVALUATION")?"observed":"unknown",
  !ml?"This project does not establish an ML workflow from available cues. Do not force machine learning into an unrelated project.":has("PY_EVALUATION")?"Evaluation-call patterns were observed; held-out split, baseline, accuracy, leakage and reproducibility remain unverified.":has("PY_ML_WORKFLOW")?"ML implementation cues are visible, but no recognized evaluation call was established by this review; evaluation may exist elsewhere.":"ML is declared or indicated, but data preparation/evaluation evidence is unassessed.",
  "For ML work, define a baseline and held-out split, check leakage, compare a metric on fictional or permitted data and document errors, seed and limitations.","tests",placement?99:93);
 return criteria;
}

export const interviewEvidenceGroups=Object.freeze([
 {title:"1. Problem & purpose",ids:["purpose"]},
 {title:"2. Ownership, originality & collaboration",ids:["ownership","originality","collaboration"]},
 {title:"3. Implementation & demonstrable workflow",ids:["implementation"]},
 {title:"4. Architecture & maintainability",ids:["architecture","quality"]},
 {title:"5. Role relevance & technology choice",ids:["role"]},
 {title:"6. Data & API design",ids:["data"]},
 {title:"7. Correctness, robustness & tests",ids:["correctness","tests"]},
 {title:"8. Reproducibility & demo",ids:["docs","demo"]},
 {title:"9. Security & privacy",ids:["security"]},
 {title:"10. Performance & usability",ids:["performance","usability"]},
 {title:"11. Results & limitations",ids:["results"]},
 {title:"12. Domain-specific ML evaluation",ids:["ml"]}
]);
export function interviewStageGuidance(profile){
 const year=profile?.currentYear,stages={
  "1st Year":"First year: a small working workflow and your own explanation are enough to start. No enterprise deployment, large-scale system or advanced features are expected here.",
  "2nd Year":"Second year: deepen a core workflow with simple module decisions, validation and reproducible tests.",
  "3rd Year":"Third year: emphasize a tested workflow, individual contribution and relevant technical decisions for internship conversations.",
  "4th Year":"Final year: prioritize clear verified outcomes, reliable behavior and evidence you can explain for placements; do not add technology simply to increase scale."
 };
 const stage=Object.hasOwn(stages,year)?stages[year]:"Academic year not recorded: choose one manageable workflow and prove its actual result before expanding.";
 return stage+(profile?.weeklyHours===0?" Your current availability is zero; keep these suggestions for later.":"");
}

/** Evidence coverage is a set of independent statuses, not a score or ranking. */
export function interviewEvidenceCoverage(criteria,profile){
 const year=["1st Year","2nd Year","3rd Year","4th Year"].includes(profile?.currentYear)?profile.currentYear:"Unknown";
 const counts=Object.fromEntries(Object.keys(interviewEvidenceStatuses).map(status=>[status,criteria.filter(c=>c.status===status).length]));
 return {year,counts,criteria,basis:interviewStageGuidance(profile),scope:"These are independent checklist cues, not points or a grade. A recorded fact is self-reported; a static cue is not verified quality. Unknown and conditional areas are not failures."};
}
export const interviewEvidenceRating=interviewEvidenceCoverage;
