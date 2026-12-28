import test from "node:test";
import assert from "node:assert/strict";
import {contextualNextProjects} from "../src/utils/projectIntelligence.js";
const profile={dreamRole:"AI Engineer",currentYear:"3rd Year",weeklyHours:4,skills:["Python","Java"],graduationYear:2028};
const library={id:"library",projectName:"Django Local Library",description:"A book catalog",status:"COMPLETED",techStack:["Python","Django"],publicEvidence:{dependencySignals:["Django — requirements.txt"],sourceIndicators:["PY_IMPLEMENTATION","PY_DJANGO_MODEL","PY_DJANGO_VIEW"]}};
const classifier={id:"model",projectName:"Plant classifier",description:"An image classifier",status:"COMPLETED",techStack:["Python","PyTorch"],publicEvidence:{sourceIndicators:["PY_IMPLEMENTATION","PY_ML_WORKFLOW","PY_EVALUATION"]}};
test("same student gets different concrete extensions based on selected project, not generic role ideas",()=>{
 const rows=[library,classifier];
 const a=contextualNextProjects(profile,rows,library),b=contextualNextProjects(profile,rows,classifier);
 assert.match(a.ideas[0].title,/book search and recommendation.*Django Local Library/);
 assert.match(a.ideas[0].reason,/Django signals/);assert.match(a.ideas[0].steps.join(" "),/held-out examples/);
 assert.match(a.ideas[0].resumeEvidence,/evaluation methodology/);
 assert.match(b.ideas[0].title,/evaluation of Plant classifier/);assert.match(b.ideas[0].steps.join(" "),/misclassifications/);
 assert.notEqual(a.ideas[0].title,b.ideas[0].title);
 assert.equal(a.ideas[0].prerequisites.includes("Python"),false);
 assert.ok(a.ideas.every(x=>x.steps.length===3&&x.resumeEvidence));
});
test("recognizes prior recommendation work and avoids starting a duplicate; no fabricated metrics",()=>{
 const prior={id:"prior",status:"COMPLETED",projectName:"Book recommendation prototype",description:"A ranking baseline",techStack:["Python","Machine learning"]};
 const result=contextualNextProjects(profile,[library,prior],library);
 assert.match(result.ideas[0].title,/Compare or extend recorded/);
 assert.match(result.ideas[0].task,/instead of duplicating/);
 assert.match(result.ideas[0].steps.join(" "),/actual ranked results/);
 assert.doesNotMatch(result.ideas[0].resumeEvidence,/\d+%|ATS score|guarantee/i);
});
test("planned/in-progress, tight time, final year, no role or profile remain useful and non-judgmental",()=>{
 const wip={...library,status:"IN_PROGRESS"};
 assert.match(contextualNextProjects(profile,[wip],wip).ideas[0].title,/Finish one demonstrable workflow/);
 assert.equal(contextualNextProjects(profile,[wip],wip).ideas.length,1);
 const small=contextualNextProjects({...profile,weeklyHours:1,currentYear:"1st Year"},[library],library);
 assert.equal(small.ideas.length,1);assert.match(small.scope,/20–30 minute.*1 hour/);
 const zero=contextualNextProjects({...profile,weeklyHours:0},[library],library);
 assert.equal(zero.status,"paused");assert.match(zero.scope,/no work is scheduled/);
 const final=contextualNextProjects({...profile,currentYear:"4th Year"},[library],library);
 assert.equal(final.ideas.length,1);assert.match(final.scope,/prioritize one/);
 const internship=contextualNextProjects({...profile,nextGoal:"FIND_INTERNSHIP"},[library],library);assert.equal(internship.ideas.length,1);assert.match(internship.ideas[0].reason,/find an internship/);
 const unknown=contextualNextProjects(null,[library],library);
 assert.match(unknown.scope,/not recorded/);assert.match(unknown.ideas[0].reason,/career direction is open/);
 const unsupported=contextualNextProjects({dreamRole:"__proto__",weeklyHours:2},[library],library);assert.ok(unsupported.ideas[0].title.includes("Django Local Library"));
 const novice=contextualNextProjects({exploring:true,skills:[]},[],null);
 assert.ok(novice.ideas.length);assert.ok(novice.ideas[0].steps.length);
 assert.equal(contextualNextProjects(profile,null,library).status,"unavailable");
});

test("declared framework is not attributed to unrelated reviewed evidence",()=>{
 const owned={...library,publicEvidence:{dependencySignals:["JUnit Jupiter — pom.xml"],sourceIndicators:[]}};
 const idea=contextualNextProjects(profile,[owned],owned).ideas[0];
 assert.match(idea.reason,/declared technologies include Django; that is self-reported/);
 assert.doesNotMatch(idea.reason,/saved source\/dependency evidence includes Django/);
});

test("same substantive project gets genuinely different concrete practice by academic stage",()=>{
 const owned={...library,individualContribution:"Implemented the catalog",publicEvidence:{...library.publicEvidence,sourceImplementationCount:5}};
 const years=["1st Year","2nd Year","3rd Year","4th Year"];
 const ideas=years.map(currentYear=>contextualNextProjects({...profile,currentYear},[owned],owned).ideas[0]);
 assert.match(ideas[0].steps.join(" "),/five fictional.*three simple queries/);
 assert.match(ideas[1].steps.join(" "),/empty query.*design/);
 assert.match(ideas[2].steps.join(" "),/held-out examples/);
 assert.match(ideas[3].steps.join(" "),/clean local run.*recovery/);
 assert.equal(new Set(ideas.map(x=>x.steps.join(" "))).size,4);
});
