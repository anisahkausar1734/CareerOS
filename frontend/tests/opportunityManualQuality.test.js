import test from "node:test";
import assert from "node:assert/strict";
import {manualMetadataError,manualLabelError,hasCustomOpportunityDetails,updateOpportunityField,requirementsQualityError,manualLocationChoices,manualLocationSuggestions,manualLabelSuggestions,MANUAL_TITLE_CHOICES,knownManualOrganization} from "../src/utils/opportunityManualQuality.js";
import {assessOpportunity} from "../src/utils/opportunityAssessment.js";

test("screenshot noise cannot produce analysis or an evidence score, including headings",()=>{
 for(const listing of ["gfcvbn","Required skills:\ngfcvbn","!!!","hhhhhhhh","   ","nbvgfcv hcgvhbkj"]){
  assert.ok(requirementsQualityError(listing,{required:true}),listing);
  const result=assessOpportunity({listing,title:"Softjhgvgh",profile:{skills:["Python"],dreamRole:"Backend Engineer"}});
  assert.equal(result.valid,false,listing);assert.equal(result.score,null);
  assert.deepEqual(result.requirements,[]);
 }
 for(const listing of ["Java","C++","SQL","Node.js.","Required skills:\nNode.js.","Python or Java","Required skills:\nPython\nSQL","Graduation year: 2028","Minimum CGPA: 7/10","Experience with cryogenic equipment","研究経験が必要です","Rust required","CGPA ≥ 8","No experience required"]){
  assert.equal(requirementsQualityError(listing,{required:true}),"",listing);
 }
 assert.equal(requirementsQualityError(""),"","clearing saved tracker requirements allowed");
});
test("catalog suggestions and explicit custom acknowledgement preserve names, Unicode and acronyms",()=>{
 const real={title:"Backend Engineer",company:"Google",location:"Bengaluru"};
 assert.equal(manualMetadataError(real),"");assert.equal(knownManualOrganization("TCS"),true);
 for(const values of [{title:"Softjhgvgh",company:"hcgvhbkj",location:"nbvgfcv"},{title:"RF FPGA Fellow",company:"新しい研究所",location:"Zürich"}]){
  assert.equal(hasCustomOpportunityDetails(values),true);assert.ok(manualMetadataError(values));
  assert.equal(manualMetadataError({...values,manualMetadataConfirmed:true}),"");
  assert.ok(manualMetadataError(updateOpportunityField({...values,manualMetadataConfirmed:true},"location",values.location+" 2")));
  assert.equal(manualLabelError(values.title,"Title",true),"");
 }
 assert.ok(manualLabelError("abc\u202e","Title",true));
 assert.equal(manualLabelError("世界大学","Company",true),"");
 assert.deepEqual(manualLocationSuggestions("bang",manualLocationChoices),["Bengaluru"]);
 const options=manualLocationSuggestions("",manualLocationChoices),display=x=>x==="India"?"Anywhere in India":x;
 assert.deepEqual(options,[...options].sort((a,b)=>display(a).localeCompare(display(b),"en",{sensitivity:"base"})));
 assert.ok(manualLabelSuggestions("backend",MANUAL_TITLE_CHOICES).includes("Backend Developer"));
});
