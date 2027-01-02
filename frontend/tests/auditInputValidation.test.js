import test from "node:test";
import assert from "node:assert/strict";
import {trackerInputErrors,projectInputErrors} from "../src/utils/privateRecordInput.js";
import {compareEligibility} from "../src/utils/resumeAnalyzer.js";
import {newResumeDraft,mergeBuilderProfile,builderDraftError} from "../src/utils/resumeBuilder.js";
import {journeyTextError} from "../src/utils/journeyInputs.js";
import {guidanceTiming} from "../src/utils/guidanceTiming.js";
import {addSkill} from "../src/utils/skillSuggestions.js";
import {documentedCriteria,candidateEvidence} from "../src/utils/refinementOpportunity.js";
test("tracker and project labels reject punctuation, preserve valid punctuation and Unicode",()=>{
 const f={company:"R&D 会社",role:"C++ / .NET",status:"SAVED"};
 assert.ok(Object.values(trackerInputErrors(f,["SAVED"])).every(x=>!x));
 assert.ok(trackerInputErrors({...f,company:"---"},["SAVED"]).company);
 assert.ok(trackerInputErrors({...f,role:"..."},["SAVED"]).role);
 assert.ok(projectInputErrors({projectName:"---",status:"PLANNED",techStack:[]},["PLANNED"]).projectName);
 assert.equal(journeyTextError("東京 / Remote",{max:100,meaningful:true}),"");
 assert.ok(journeyTextError("...",{max:100,meaningful:true}));
 assert.equal(journeyTextError("...",{max:100}),"");
});
test("graduation bound consistent, builder preserves old draft for correction",()=>{
 const c={confirmedCriteria:true,confirmedActual:true,batches:"2100",actualBatch:"2100"};
 assert.equal(compareEligibility(c).status,"SATISFIED");
 assert.equal(compareEligibility({...c,batches:"2101",actualBatch:"2101"}).status,"UNKNOWN");
 const d=newResumeDraft();
 const imported=mergeBuilderProfile(d,{graduationYear:2101},["education"]);
 assert.ok(!JSON.stringify(imported).includes("2101"));
 const legacy={...d,targetRole:"---",contact:{...d.contact,phone:"0000000000"}};
 assert.ok(builderDraftError(legacy));
 assert.equal(builderDraftError(legacy,{checkContact:false}),"");
});

test("shared labels and graduation/availability evidence keep meaning consistent",()=>{
 assert.ok(addSkill([],"---").error);
 assert.equal(addSkill([],"C++").error,"");
 assert.equal(addSkill(["Data Science"],"Data\u00a0Science").error,"That skill is already added.");
 const row=year=>({source:"Graduation year: "+year,kind:"required",eligibilityHeading:true});
 assert.equal(documentedCriteria([row(2100)])[0].field,"batches");
 assert.equal(documentedCriteria([row(2101)])[0].field,"manual");
 assert.equal(candidateEvidence("Graduation year: 2100",null,false).actualBatch[0].value,"2100");
 assert.match(guidanceTiming({graduationYear:2101,weeklyHours:41}).availability,/unspecified/);
 assert.match(guidanceTiming({graduationYear:2101,weeklyHours:41}).graduation,/No expected/);
});
