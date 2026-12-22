import {test} from "node:test";
import assert from "node:assert/strict";
import {compareRequirements,evidencePercent,REQUIREMENTS_LIMIT,internshipAnalysisEndpoint} from "../src/utils/internshipAnalysis.js";
test("custom requirements compare declared and PDF evidence separately, exact literal terms",()=>{
 const result={currentSkills:["JavaScript","SQL","C++"],declaredMatched:["SQL"],declaredMissing:["Git","Java","Python","Backend language/runtime (Java/Python)"],resumeReview:{status:"READY",roleMentions:["Git"],roleNotFound:["SQL","Python"],profileMentions:["JavaScript","C++"],profileNotFound:["SQL"]}};
 const rows=compareRequirements(result,"JavaScript, SQL, Git, Python, C++, Kubernetes");
 const m=Object.fromEntries(rows.map(x=>[x.label,x]));
 assert.deepEqual(m.SQL,{label:"SQL",declared:true,observed:false});assert.deepEqual(m.Git,{label:"Git",declared:false,observed:true});
 assert.equal(m.Java,undefined);assert.equal(m.Kubernetes,undefined);assert.equal(m["C++"].observed,true);assert.deepEqual(m.Python,{label:"Python",declared:false,observed:false});
});
test("unsupported/no PDF avoids invented status or custom requirement coverage",()=>{
 const result={currentSkills:["Python"],declaredMatched:[],declaredMissing:[],resumeReview:{status:"RESUME_REQUIRED"}};
 assert.deepEqual(compareRequirements(result,"Python and SQL"),[{label:"Python",declared:true,observed:null}]);
 assert.equal(compareRequirements(result,"x".repeat(REQUIREMENTS_LIMIT+1)),null);assert.equal(compareRequirements(result," "),null);
 assert.equal(evidencePercent(null),"Not assessed");assert.equal(evidencePercent(0),"0%");assert.equal(internshipAnalysisEndpoint,"/api/internship-analysis/me");
});
