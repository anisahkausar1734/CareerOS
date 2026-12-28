import test from "node:test";
import assert from "node:assert/strict";
import {applicationDateError,projectInputErrors,trackerInputErrors,opportunityInputErrors,todayIndia,repositoryError,technologyError} from "../src/utils/privateRecordInput.js";
const projectStates=["PLANNED","IN_PROGRESS","COMPLETED","ARCHIVED"],trackerStates=["SAVED","APPLIED","INTERVIEW"];
const validProject={projectName:"Project 2048",status:"PLANNED",description:"",techStack:["C++",".NET"],githubUrl:"",liveUrl:"",individualContribution:"",achievements:""};
const good=x=>Object.values(x).every(v=>!v);
test("manual project optional blanks and valid repository/demo fields, reject malformed Github and unsafe links",()=>{
 assert.ok(good(projectInputErrors(validProject,projectStates)));
 for(const val of ["https://github.com/my-team/repo.git/","https://gitlab.com/team/repo","https://example.test/demo?view=1"])assert.equal(repositoryError(val),"");
 for(const val of ["http://github.com/team/repo","https://github.com/team","https://github.com/team/repo/issues","https://github.com/team/repo?q=1","https://github.com/owner-/repo","https://github.com/ow--ner/repo","https://www.github.com/team/repo","https://user:pass@example.test/demo","https://127.0.0.1/demo","https://example.test:99999/demo"])assert.ok(repositoryError(val),val);
 const invalid=projectInputErrors({...validProject,projectName:"  ",status:"UNKNOWN",githubUrl:"https://github.com/team/repo/tree/main",liveUrl:"http://example.test",techStack:["Java","java"]},projectStates);
 for(const field of ["projectName","status","githubUrl","liveUrl","techStack"])assert.ok(invalid[field],field);
 assert.ok(technologyError(Array.from({length:31},(_,i)=>"Tech "+i)));
 assert.ok(technologyError(["",null]));
});
test("tracker validates genuine calendar date, optional blank, link and required labels",()=>{
 const form={company:"Fictional Ltd",role:"Software Intern",status:"SAVED",notes:"Multi\nline",listingUrl:"https://example.test/apply",applicationDate:"2024-02-29"};
 assert.ok(good(trackerInputErrors(form,trackerStates,"2026-12-25")));
 assert.equal(applicationDateError("","2026-12-25"),"");
 for(const value of ["2025-02-29","2026-02-30","2999-01-01","1899-01-01","25-01-2026"])assert.ok(applicationDateError(value,"2026-12-25"));
 assert.equal(todayIndia(new Date("2026-12-25T20:00:00Z")),"2026-12-26");
 assert.ok(trackerInputErrors({...form,company:"  "},trackerStates,"2026-12-25").company);
 assert.ok(trackerInputErrors({...form,listingUrl:"https://user:pass@example.test"},trackerStates).listingUrl);
});
test("catalog filters only, preferred company local and malformed fields rejected",()=>{
 const context={roles:["Software Engineer"],cities:["India"]};
 const filters={role:"Software Engineer",city:"India",workMode:"Remote",employmentType:"FULLTIME",experience:"Fresher",dreamCompany:"Example & Co"};
 assert.ok(good(opportunityInputErrors(filters,context,false)));
 assert.ok(good(opportunityInputErrors({...filters,dreamCompany:"3M"},context,false)));
 assert.ok(opportunityInputErrors({...filters,dreamCompany:"12345678"},context,false).dreamCompany);
 const invalid=opportunityInputErrors({...filters,role:"private@example.test",city:"Unknown",dreamCompany:"private@example.test",experience:"unspecified"},context,false);
 for(const key of ["role","city","dreamCompany","experience"])assert.ok(invalid[key]);
});

test("local search, Copilot and tag inputs reject control characters but keep ordinary free text",async()=>{
 const {searchFeatures}=await import("../src/utils/featureSearch.js");
 const {guidanceForSituation}=await import("../src/utils/situationGuidance.js");
 const {addSkill}=await import("../src/utils/skillSuggestions.js");
 assert.ok(searchFeatures("resume").length);assert.deepEqual(searchFeatures("resume\u0000"),[]);
 assert.equal(guidanceForSituation({exploring:true},{},{},"interview\u0000").kind,"clarify");
 assert.ok(addSkill([],"Java\nScript").error);
 assert.deepEqual(addSkill([],"C++").values,["C++"]);
});
