import test from "node:test";
import assert from "node:assert/strict";
import {assessOpportunity,rankOpportunities,opportunitySkillKey,OPPORTUNITY_WEIGHTS} from "../src/utils/opportunityAssessment.js";
const listing=`Required skills:
Java or Python
SQL
Git
Preferred skills:
Docker`;
const profile={skills:["Python","SQL","Git","Docker"],dreamRole:"Backend Engineer",currentYear:"3rd Year",graduationYear:2028,degree:"B.Tech",branch:"CSE",email:"private@example.test",studentId:"PRIVATE-ID"};
const base=opts=>assessOpportunity({listing,profile,role:"Backend Engineer",...opts});
const doc=(coverage,terms)=>({status:"READY",catalogEvidence:{version:"literal-skills-v1",coverage,terms}});
const row=(label,status)=>({label,status});
test("clear required and preferred evidence, exact OR, explicit role, transparent weights and no identity leakage",()=>{
 const r=base({});
 assert.equal(r.score,100);assert.equal(r.coverage,100);assert.equal(r.profileStage,"3rd Year");
 const alternative=r.requirements[0];assert.equal(alternative.source,"Java or Python");assert.equal(alternative.relation,"OR");assert.equal(alternative.credit,1);assert.deepEqual(alternative.terms.map(t=>[t.label,t.recorded]),[["Java",false],["Python",true]]);
 assert.equal(r.roleAlignment.status,"SAME_REVIEWED_DIRECTION");assert.equal(r.dimensions.find(d=>d.id==="required").assessed,3);
 assert.equal(r.dimensions.find(d=>d.id==="preferred").score,100);assert.equal(r.dimensions.find(d=>d.id==="eligibility").weight,0);
 assert.equal(Object.values(OPPORTUNITY_WEIGHTS).reduce((a,b)=>a+b,0),100);assert.match(r.scoreScope,/not employer eligibility/);
 assert.doesNotMatch(JSON.stringify(r),/private@example|PRIVATE-ID/);
});
test("true aliases retain original listing, Java/JavaScript and database vendors stay distinct",()=>{
 const r=assessOpportunity({listing:`Required skills:
Java
JS
MySQL
PostgreSQL
Git`,profile:{skills:["JavaScript","Postgres","Git"]},role:"",title:"Synthetic role"});
 assert.equal(opportunitySkillKey("JS"),opportunitySkillKey("JavaScript"));assert.notEqual(opportunitySkillKey("Java"),opportunitySkillKey("JS"));
 assert.notEqual(opportunitySkillKey("MySQL"),opportunitySkillKey("PostgreSQL"));
 const lookup=source=>r.requirements.find(x=>x.source===source);
 assert.equal(lookup("Java").credit,0);assert.equal(lookup("Java").terms[0].recorded,false);
 assert.equal(lookup("JS").credit,1);assert.equal(lookup("JS").terms[0].label,"JavaScript");
 assert.equal(lookup("MySQL").credit,0);assert.equal(lookup("PostgreSQL").credit,1);
 assert.equal(r.score,null); // only one independently supported scoring dimension
});
test("actual owned project metadata can supply recorded evidence without inferred qualification",()=>{
 const r=base({profile:{...profile,skills:["SQL","Git"]},projects:[{projectName:"Own practice artifact",status:"COMPLETED",techStack:["Python","Docker"],githubUrl:"https://github.com/private/secret",description:"PRIVATE"}]});
 assert.equal(r.requirements[0].terms.find(t=>t.label==="Python").project,true);
 assert.equal(r.requirements[0].credit,1);assert.equal(r.requirements.at(-1).credit,1);
 assert.doesNotMatch(JSON.stringify(r),/github\.com|PRIVATE/);
 const planned=base({profile:{...profile,skills:["SQL","Git"]},projects:[{projectName:"Future artifact",status:"PLANNED",techStack:["Python","Docker"]}]});
 assert.equal(planned.requirements[0].credit,0);assert.equal(planned.requirements[0].evidenceStatus,"NOT_RECORDED");
});
test("selected actual resume positive wording and partial absence never become missing ability",()=>{
 const complete=base({resumeReview:doc("COMPLETE",[row("Java","NOT_DETECTED"),row("Python","OBSERVED"),row("SQL","NOT_DETECTED"),row("Git","OBSERVED"),row("Docker","OBSERVED")])});
 const sql=complete.requirements.find(r=>r.source==="SQL");assert.equal(sql.evidenceStatus,"DOCUMENTATION_GAP");assert.equal(sql.credit,1);assert.equal(sql.resumeCredit,0);
 assert.equal(complete.dimensions.find(d=>d.id==="resume").score,75);assert.equal(complete.resumeCoverage,"COMPLETE");
 const partial=base({resumeReview:doc("PARTIAL",[row("Java","NOT_DETECTED"),row("Python","OBSERVED"),row("SQL","NOT_DETECTED"),row("Git","NOT_ASSESSED"),row("Docker","NOT_DETECTED")])});
 assert.equal(partial.requirements[0].resumeCredit,1);assert.equal(partial.requirements.find(r=>r.source==="SQL").terms[0].pdf,"NOT_ASSESSED");
 assert.equal(partial.dimensions.find(d=>d.id==="resume").score,null);assert.notEqual(partial.requirements.find(r=>r.source==="SQL").evidenceStatus,"DOCUMENTATION_GAP");
 const onlyDoc=base({profile:null,resumeReview:doc("COMPLETE",[row("Python","OBSERVED"),row("SQL","OBSERVED"),row("Git","OBSERVED"),row("Docker","OBSERVED")])});
 assert.equal(onlyDoc.score,null);assert.equal(onlyDoc.requirements[0].evidenceStatus,"DOCUMENT_ONLY");
});
test("AND partial evidence, explicit skill gaps, conflicts and OR alternatives remain conservative",()=>{
 const r=assessOpportunity({listing:`Required skills:
Java and SQL
Python or Docker
Git`,profile:{skills:["SQL","Git"]},confirmedUnpracticed:["Java","Python"]});
 assert.equal(r.requirements[0].credit,.5);assert.equal(r.requirements[0].evidenceStatus,"CONFIRMED_GAP");
 assert.equal(r.requirements[1].credit,0);assert.notEqual(r.requirements[1].evidenceStatus,"CONFIRMED_GAP");
 const both=assessOpportunity({listing:`Required skills:
Python or Docker
Git`,profile:{skills:["Git"]},confirmedUnpracticed:["Python","Docker"]});
 assert.equal(both.requirements[0].evidenceStatus,"CONFIRMED_GAP");
 const conflict=base({confirmedUnpracticed:["Python"]});assert.equal(conflict.requirements[0].credit,null);assert.equal(conflict.requirements[0].evidenceStatus,"REQUIRES_CONFIRMATION");
});
test("explicit mandatory eligibility fail is noncompensatory; unknown is not failure, supplied factual values only",()=>{
 const failed=base({listing:listing+"\nEligibility:\nGraduation year: 2027"});
 assert.equal(failed.eligibility.blocking,true);assert.equal(failed.eligibility.blockingRows[0].status,"NOT_SATISFIED");assert.equal(failed.rankStatus,"MANDATORY_CONDITION_NOT_SATISFIED");
 assert.equal(failed.score,base({}).score);
 const unknown=base({listing:listing+"\nEligibility:\nMinimum CGPA 8/10"});assert.equal(unknown.eligibility.blocking,false);assert.equal(unknown.eligibility.mandatoryUnknown,1);assert.equal(unknown.rankStatus,"REVIEW_MANDATORY_CONDITIONS");
 const scoreFail=base({listing:listing+"\nEligibility:\nMinimum CGPA 8/10",candidateInfo:"CGPA: 7/10"});assert.equal(scoreFail.eligibility.blocking,true);
 const same=base({listing:listing+"\nEligibility:\nMinimum CGPA 8/10",candidateInfo:"CGPA: 9/10"});assert.equal(same.eligibility.blocking,false);assert.equal(same.eligibility.status,"SATISFIED");assert.equal(same.score,failed.score);
 assert.equal(rankOpportunities([failed,same,unknown])[2],failed);
});
test("unsupported/ambiguous/complex clauses, duplicate/conflicting group, no score on sparse scope",()=>{
 const r=assessOpportunity({listing:`Required skills:
Python
Python programming
Python and Java or SQL
Excellent experience using React
Preferred skills:
Python
Company-specific eligibility may vary`,profile,role:"Backend Engineer"});
 assert.equal(r.requirements[1].duplicate,true);assert.equal(r.requirements[0].conflicting,true);assert.equal(r.requirements.find(x=>x.source.includes("Python and Java")).credit,null);
 assert.equal(r.requirements.find(x=>x.source.includes("Excellent experience")).needsManual,true);
 assert.equal(r.score,null);assert.equal(base({listing:"Required skills:\nPython"}).score,null);
 assert.equal(base({listing:"Unclassified random description"}).score,null);
 assert.equal(assessOpportunity({listing:""}).valid,false);assert.equal(assessOpportunity({listing:"x".repeat(5001)}).valid,false);
 const capped=base({listing:Array.from({length:101},(_,i)=>"Required: Python "+i).join("\n")});assert.equal(capped.score,null);
});
test("explicit opportunity categories select distinct transparent weights and stage advice without title-based role guessing",()=>{
 const industry=base({opportunityType:"Industry internship",internship:true}),research=base({purpose:"Research internship / fellowship",internship:true}),graduate=base({opportunityType:"Fresher graduate job"});
 assert.equal(industry.weightProfile.id,"industry");assert.equal(research.weightProfile.id,"research");assert.equal(graduate.weightProfile.id,"graduate");
 assert.notDeepEqual(industry.weightProfile.weights,research.weightProfile.weights);assert.notDeepEqual(research.weightProfile.weights,graduate.weightProfile.weights);
 for(const value of [industry,research,graduate]){assert.equal(value.weightProfile.weights.eligibility,0);assert.equal(Object.values(value.weightProfile.weights).reduce((a,b)=>a+b,0),100);assert.match(value.stageGuidance.text,/project contribution/);}
 assert.match(research.stageGuidance.text,/research question/);assert.match(graduate.stageGuidance.text,/actual opening/);
 const titleOnly=base({role:"",title:"Backend Engineer"});assert.equal(titleOnly.roleAlignment.applicable,false);assert.equal(titleOnly.dimensions.find(d=>d.id==="role").total,0);
});
test("truncated descriptions suppress overall scores and satisfied eligibility; keep known actual failures",()=>{
 const satisfied=base({listing:listing+"\nEligibility:\nGraduation year: 2028",listingPartial:true});
 assert.equal(satisfied.score,null);assert.equal(satisfied.eligibility.status,"UNKNOWN");assert.equal(satisfied.eligibility.blocking,false);assert.equal(satisfied.eligibility.coverageIncomplete,true);assert.match(satisfied.coverageScope,/visible supplied criteria only/);
 const failed=base({listing:listing+"\nEligibility:\nGraduation year: 2027",listingPartial:true});
 assert.equal(failed.score,null);assert.equal(failed.eligibility.status,"NOT_SATISFIED");assert.equal(failed.eligibility.blocking,true);
 const attemptedRewrite=base({listing:listing+"\nEligibility:\nGraduation year: 2027",eligibilityOverrides:{"condition-0":{criterion:"2028",actual:"2028",confirmed:true,removed:true}}});
 assert.equal(attemptedRewrite.eligibility.blocking,true);assert.equal(attemptedRewrite.eligibility.blockingRows[0].value,"2027");
});
