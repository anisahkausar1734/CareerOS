import test from "node:test";
import assert from "node:assert/strict";
import {suggestedOpportunityRoles,suggestOpportunityRoles,suggestOpportunityCities,resolveOpportunityRole,resolveOpportunityCity,defaultOpportunityFilters,validateOpportunitySearch,rememberOpportunitySearch,classifyInternshipTitle,matchesInternshipCategory,INTERNSHIP_CATEGORIES} from "../src/utils/opportunitySearchInputs.js";
const context={roles:["Software Engineer","Software Developer","Backend Engineer","Frontend Engineer","Full-stack Engineer","AI/ML Engineer","AI Engineer","Machine Learning Engineer","Data Scientist","Data Analyst","Data Engineer","DevOps Engineer","Cloud Engineer","Cybersecurity Engineer","Mobile Engineer","Java Developer","Java Intern","Python Developer","C++ Developer","React Developer","QA Engineer","UI/UX Designer","Mechanical Engineer","Civil Engineer","Electrical Engineer","Electronics Engineer","Embedded Systems Engineer","VLSI Engineer","Instrumentation Engineer","Automotive Engineer","Aerospace Engineer","Manufacturing Engineer","Production Engineer","Quality Engineer","Chemical Engineer","Process Engineer","Structural Engineer","Environmental Engineer","Robotics Engineer","Mechatronics Engineer","Power Systems Engineer","Renewable Energy Engineer","Materials Engineer","Biomedical Engineer","Biotechnology Engineer","Industrial Engineer","Design Engineer","CAD Engineer","Construction Engineer","Site Engineer","Survey Engineer","Research Assistant"],cities:["India","Visakhapatnam","Hyderabad","Bengaluru","Chennai","Pune","Mumbai","Delhi","New Delhi","Noida","Gurugram","Kolkata","Ahmedabad","Kochi","Vijayawada","Bhubaneswar","Coimbatore","Indore","Jaipur","Lucknow","Chandigarh","Thiruvananthapuram"]};
test("typed role and location autocomplete only returns actual catalog, exact aliases case-insensitive",()=>{
 assert.equal(resolveOpportunityRole(" BACKEND developer ",context),"Backend Engineer");
 assert.equal(resolveOpportunityRole("ML Engineer",context),"Machine Learning Engineer");
 assert.equal(resolveOpportunityRole("Java developer",context),"Java Developer");
 assert.equal(resolveOpportunityRole("I want to be Backend Engineer",context),null);
 assert.equal(resolveOpportunityRole("Backend Developer",{roles:["Software Engineer"]}),null);
 assert.equal(resolveOpportunityCity("Anywhere in India",context),"India");
 assert.equal(resolveOpportunityCity("  VIZAG ",context),"Visakhapatnam");
 assert.equal(resolveOpportunityCity("Bangalore",context),"Bengaluru");assert.equal(resolveOpportunityCity("Gurgaon",context),"Gurugram");
 assert.equal(resolveOpportunityCity("Delhi NCR",context),null);
 assert.ok(suggestOpportunityRoles("back end",context).includes("Backend Engineer"));
 assert.ok(suggestOpportunityCities("bangal",context).includes("Bengaluru"));assert.ok(suggestOpportunityCities("Anywhere",context).includes("India"));
 assert.ok(suggestOpportunityRoles("engineer",context,{limit:4}).every(x=>context.roles.includes(x)));assert.equal(suggestOpportunityRoles("engineer",context,{limit:4}).length,4);
 assert.deepEqual(suggestOpportunityRoles("x@y.test",context),[]);assert.deepEqual(suggestOpportunityCities("Vizag",null),[]);
});
test("actual target, exact branch and practiced skills create explicit multi-domain suggestions, not qualification claims",()=>{
 const mechanical=suggestedOpportunityRoles(context,{branch:"Mechanical Engineering",skills:["AutoCAD","SolidWorks"]},[]);
 assert.equal(mechanical.length,6);assert.ok(mechanical.some(x=>x.role==="Mechanical Engineer"&&x.sources.includes("Recorded branch")));assert.ok(mechanical.some(x=>x.role==="CAD Engineer"&&x.matchedSkills.includes("AutoCAD")));
 const electronics=suggestedOpportunityRoles(context,{branch:"ECE",skills:["Verilog","VHDL","Arduino"]},[]);
 assert.ok(electronics.some(x=>x.role==="VLSI Engineer"&&x.matchedSkills.includes("Verilog")));assert.ok(electronics.some(x=>x.role==="Embedded Systems Engineer"&&x.matchedSkills.includes("Arduino")));
 const cse=suggestedOpportunityRoles(context,{branch:"Computer Science and Engineering (CSE)",dreamRole:"Backend Developer",skills:["Java","Spring Boot","SQL"]},[]);
 assert.equal(cse[0].role,"Backend Engineer");assert.equal(cse[0].kind,"target");assert.ok(cse[0].sources.includes("Recorded target role"));assert.ok(cse.some(x=>x.role==="Java Developer"&&x.matchedSkills.includes("Java")));
 assert.ok(!JSON.stringify(cse).includes("rank"));assert.ok(cse.every(x=>context.roles.includes(x.role)));
 const explored=suggestedOpportunityRoles(context,{exploring:true,dreamRole:"Backend Developer",skills:["Python"]},[]);assert.ok(explored.every(x=>x.kind!=="target"));
 const js=suggestedOpportunityRoles(context,{skills:["JS","React"]},[]);
 assert.ok(js.some(x=>x.role==="Frontend Engineer"&&x.matchedSkills.includes("JS")));assert.ok(!js.some(x=>x.role==="Java Developer"&&x.kind==="suggested"));
});
test("only current saved project tech metadata, no raw source/description or planned project association",()=>{
 const result=suggestedOpportunityRoles(context,{branch:"Mechanical Engineering",skills:[]},[
  {projectName:"Own CAD fixture",status:"COMPLETED",techStack:["SolidWorks","CAD"],description:"SECRET",githubUrl:"https://private.example.test"},
  {projectName:"Planned AI",status:"PLANNED",techStack:["Machine Learning"]},{projectName:"Archived",status:"ARCHIVED",techStack:["PyTorch"]}
 ]);
 assert.ok(result.some(x=>x.role==="CAD Engineer"&&x.projectNames.includes("Own CAD fixture")&&x.projectSkills.includes("CAD")));
 assert.doesNotMatch(JSON.stringify(result),/SECRET|private\.example|Planned AI|Archived/);
 assert.ok(!result.some(x=>x.role==="AI/ML Engineer"&&x.kind==="suggested"));
});
test("neutral fallback explicitly exploratory; even a saved goal never preselects a search role or location",()=>{
 const neutral=suggestedOpportunityRoles(context,null,null);assert.equal(neutral.length,6);assert.ok(neutral.every(x=>x.kind==="explore"&&x.sources[0]==="Generic exploration"));
 assert.equal(defaultOpportunityFilters(context,null,null).role,"");assert.equal(defaultOpportunityFilters(context,{skills:["Python"]},[]).role,"");
 assert.equal(defaultOpportunityFilters(context,{branch:"ECE"},[]).role,"");
 assert.equal(defaultOpportunityFilters(context,{dreamRole:"civil engineer",branch:"CSE"},[]).role,"");assert.equal(defaultOpportunityFilters(context,{dreamRole:"Backend Engineer"},[]).city,"");
 const limited={roles:["Civil Engineer","Mechanical Engineer"],cities:["Pune"]};assert.equal(suggestedOpportunityRoles(limited,{branch:"CSE",skills:["Python"]},[]).length,2);assert.equal(defaultOpportunityFilters(limited,null,null).city,"");
 assert.deepEqual(suggestedOpportunityRoles(null,null,null),[]);
});
test("custom typed terms never submitted; canonical safe generic payload, no local company or profile values",()=>{
 const valid=validateOpportunitySearch({role:"backend developer",city:"Vizag",workMode:"Remote",dreamCompany:"Example Corp",experience:"Fresher",employmentType:"PARTTIME",profile:{email:"private@example.test"}},context,false);
 assert.equal(valid.ok,true);assert.deepEqual(valid.payload,{role:"Backend Engineer",city:"Visakhapatnam",workMode:"Remote",employmentType:"PARTTIME",experience:"Fresher",dreamCompany:""});
 assert.equal(validateOpportunitySearch({role:"Java Intern",city:"Anywhere in India",employmentType:"anything"},context,true).payload.employmentType,"INTERN");
 for(const value of [{role:"Senior Unknown Engineer",city:"India"},{role:"Backend Engineer private@example.test",city:"India"},{role:"Backend Engineer",city:"Unknown city"},{role:"Backend Engineer",city:"India",workMode:"invalid"}]){
  const r=validateOpportunitySearch(value,context);assert.equal(r.ok,false);assert.equal(r.payload,null);
 }
 assert.equal(validateOpportunitySearch({role:"Backend Engineer",city:"India"},null).ok,false);
});
test("recent search list pure bounded canonical session data, aliases dedup, no company text",()=>{
 let recent=rememberOpportunitySearch([],{role:"Backend Engineer",city:"Vizag",dreamCompany:"Example Corp"},context);
 recent=rememberOpportunitySearch(recent,{role:"backend developer",city:"Visakhapatnam"},context);assert.equal(recent.length,1);assert.equal(recent[0].dreamCompany,"");
 for(const city of ["India","Delhi","Hyderabad","Bengaluru","Chennai","Pune"])recent=rememberOpportunitySearch(recent,{role:"Backend Engineer",city},context);
 assert.equal(recent.length,5);assert.equal(recent[0].city,"Pune");
 assert.deepEqual(rememberOpportunitySearch(recent,{role:"unknown",city:"India"},context),recent);
 assert.doesNotMatch(JSON.stringify(recent),/Example Corp/);
});
test("local internship category uses only explicit literal title cues, otherwise unknown",()=>{
 assert.deepEqual(classifyInternshipTitle("Summer Research Intern"),["research","summer"]);
 assert.ok(classifyInternshipTitle("Government Engineering Intern").includes("government"));
 assert.ok(classifyInternshipTitle("Industrial training programme").includes("industrial-training"));
 assert.deepEqual(classifyInternshipTitle("Software Engineer Intern"),["unknown"]);
 assert.deepEqual(classifyInternshipTitle("Summer Foods Software Engineer Intern"),["unknown"]);
 assert.equal(matchesInternshipCategory({title:"Winter Research Internship",description:"summer"}, "winter"),true);
 assert.equal(matchesInternshipCategory({title:"Software Engineer Intern",description:"Research internship"}, "research"),false);
 assert.equal(matchesInternshipCategory({title:"Software Engineer Intern"},"Category not specified"),true);
 assert.equal(matchesInternshipCategory({title:"Any"},""),true);
 assert.equal(matchesInternshipCategory({title:"Research Intern"},"unlisted"),false);
 assert.ok(INTERNSHIP_CATEGORIES.some(x=>x.id==="unknown"));
});

test("alphabetical role/city list on blank and first letter, national choice unselected",()=>{
 const labels=suggestOpportunityRoles("",context),alphabetical=[...context.roles].sort((a,b)=>a.localeCompare(b,"en",{sensitivity:"base"}));
 assert.deepEqual(labels,alphabetical);assert.ok(labels.length>20);
 const a=suggestOpportunityRoles("a",context);assert.deepEqual(a,[...a].sort((x,y)=>x.localeCompare(y,"en",{sensitivity:"base"})));assert.ok(a.includes("AI Engineer")&&a.includes("Aerospace Engineer"));
 const cities=suggestOpportunityCities("",context),display=label=>label==="India"?"Anywhere in India":label;
 assert.deepEqual(cities,[...context.cities].sort((a,b)=>display(a).localeCompare(display(b),"en",{sensitivity:"base"})));
 const c=suggestOpportunityCities("c",context);assert.deepEqual(c,[...c].sort((a,b)=>a.localeCompare(b,"en",{sensitivity:"base"})));assert.ok(c.includes("Chennai")&&c.includes("Chandigarh"));
 assert.equal(validateOpportunitySearch(defaultOpportunityFilters(),context).ok,false);
});
