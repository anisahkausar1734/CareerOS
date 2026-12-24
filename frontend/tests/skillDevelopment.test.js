import test from "node:test";
import assert from "node:assert/strict";
import {skillDirections,startingPoint,priorityForReport,practiceTask,minimalPortfolio,projectSuggestion,validSkillReport} from "../src/utils/skillDevelopment.js";
import {courses,credentialOptions,occupationSource,reviewedDate} from "../src/utils/skillDevelopmentSources.js";
const roles=skillDirections([]).map(d=>d.title);
const report={analysisStatus:"READY",targetRole:"Backend Engineer",saved:false,currentSkills:["Java","Git"],supportedRoles:roles,matchedSkills:["Backend language/runtime (Java/Python/Go/C#/Node.js)","Git"],missingSkills:["SQL","Relational databases","Testing"],learningOrder:[{skill:"SQL",step:1},{skill:"Relational databases",step:2},{skill:"Testing",step:3}],prioritySkills:["SQL"],coreSkills:["SQL"],advancedSkills:[],unmappedSkills:[],skillMatchPercentage:20};
test("all reviewed directions, exact conservative connections, aliases but no role-fitting or score",()=>{
 const list=skillDirections(["Java","HTML5","SQL","git version control","random"],roles);
 assert.equal(list.length,11);
 const web=list.find(x=>x.title==="Frontend Engineer");
 assert.ok(web.connections.includes("HTML5"));assert.ok(!web.connections.includes("Java"));
 assert.ok(list.find(x=>x.title==="Backend Engineer").connections.includes("Java"));
 assert.ok(list.find(x=>x.title==="Data Analyst").connections.includes("SQL"));
 assert.ok(list.every(x=>!Object.hasOwn(x,"score")));
 assert.equal(skillDirections(["Java"],["Mobile Engineer"]).length,1);
 assert.ok(skillDirections(["nothing related"]).every(x=>x.connections.length===0));
});
test("all years no target or no skills offer small exploration steps without scores, actual zero-time pause",()=>{
 for(const currentYear of ["1st Year","2nd Year","3rd Year","4th Year","Unknown"]){
  const base={currentYear,graduationYear:2026,weeklyHours:4};
  const empty=startingPoint({analysisStatus:"ROLE_REQUIRED",currentSkills:[],supportedRoles:roles},base,2026);
  assert.equal(empty.actions.length,3);assert.match(empty.activity,/tiny/);assert.equal(empty.actions[0].path,"/roadmap?view=explore");assert.equal(empty.directions.length,11);
  const known=startingPoint({analysisStatus:"ROLE_REQUIRED",currentSkills:["Python"],supportedRoles:roles},base);
  assert.equal(known.title,"Discover your skill directions");assert.ok(known.directions.some(d=>d.connections.length));
  assert.equal(known.timing.reason.length>0,true);
 }
 assert.equal(startingPoint({analysisStatus:"SKILLS_REQUIRED",targetRole:"Backend Engineer",supportedRoles:roles}, {weeklyHours:0}).pause,true);
 assert.equal(startingPoint({analysisStatus:"SKILLS_REQUIRED",targetRole:"Backend Engineer",supportedRoles:roles},{weeklyHours:4}).actions[0].path,"/roadmap");
 assert.match(startingPoint({analysisStatus:"UNSUPPORTED_ROLE",targetRole:"Civil Engineer"},{}).text,/No coverage score/);
 assert.equal(startingPoint({analysisStatus:"PROFILE_REQUIRED"},null).actions[0].path,"/profile-setup");
 assert.equal(startingPoint(null,null).actions.length,0);
});
test("priority follows current missing order not saved marker, matched skill used for practice, incomplete report refused",()=>{
 assert.equal(priorityForReport(report).skill,"SQL");
 assert.equal(priorityForReport({...report,saved:true}).skill,"SQL");
 assert.equal(priorityForReport({...report,missingSkills:["Testing"],learningOrder:[{skill:"SQL"},{skill:"Testing"}]}).skill,"Testing");
 assert.equal(priorityForReport({...report,missingSkills:[],learningOrder:[]}).kind,"review");
 assert.equal(priorityForReport({...report,analysisStatus:"SKILLS_REQUIRED"}),null);
 assert.equal(validSkillReport(report),true);assert.equal(validSkillReport({...report,missingSkills:null}),false);
 assert.equal(validSkillReport(null),false);
 assert.match(practiceTask("SQL"),/fictional tables/);
});
test("project metadata only: extend matching actual record, never quality infer, no archive, fallback on missing",()=>{
 const data=minimalPortfolio([{projectName:"Synthetic SQL project",status:"IN_PROGRESS",techStack:["SQL"],description:"private fixture",githubUrl:"https://example.test/private"},{projectName:"Archived",status:"ARCHIVED",techStack:["SQL"]}]);
 assert.ok(data.every(p=>!Object.hasOwn(p,"description")&&!Object.hasOwn(p,"githubUrl")));
 const project=projectSuggestion(report,data);assert.match(project.title,/Extend Synthetic SQL project/);assert.match(project.reason,/No project quality/);assert.notEqual(project.task,practiceTask("SQL"));
 assert.match(projectSuggestion(report,null).reason,/unavailable/);
 assert.match(projectSuggestion(report,[data[1]]).title,/Build a small/);
 assert.equal(projectSuggestion({...report,analysisStatus:"ROLE_REQUIRED"},data),null);
});
test("optional official course selection by actual current gap, free/paid distinction, bounded safe external links",()=>{
 assert.equal(reviewedDate,"24 Dec 2026");
 for(const c of courses){for(const url of [c.url,c.source]){const parsed=new URL(url);assert.equal(parsed.protocol,"https:");assert.ok(["cs50.harvard.edu","www.freecodecamp.org","www.netacad.com","www.cisco.com","developer.android.com"].includes(parsed.hostname));assert.ok(!parsed.username&&!parsed.password);}assert.match(c.cost,/Free|free|Public/);}
 const selected=credentialOptions(report);assert.ok(selected.length>0&&selected.length<=3);assert.ok(selected.every(c=>report.missingSkills.includes(c.related)));
 assert.ok(selected.some(c=>c.id==="cs50sql"&&c.cost.includes("certificate")));
 assert.equal(credentialOptions({...report,missingSkills:[],learningOrder:[]}).length,0);
 assert.equal(credentialOptions({...report,analysisStatus:"ROLE_REQUIRED"}).length,0);
 assert.ok(credentialOptions({...report,targetRole:"Cybersecurity Engineer",missingSkills:["Networking"],learningOrder:[{skill:"Networking"}]}).some(c=>c.cost.includes("paid")));
 assert.equal(occupationSource("Civil Engineer"),null);assert.match(occupationSource("Software Engineer").url,/onetonline.org/);
});
