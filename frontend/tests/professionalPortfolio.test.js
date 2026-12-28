import test from "node:test";
import assert from "node:assert/strict";
import {newProfessionalPortfolio,portfolioSourceChoices,mergePortfolioChoices,validProfessionalPortfolio,portfolioHtml,portfolioHeadline,addBuilderProfessionalRecords} from "../src/utils/professionalPortfolio.js";
import {newResumeDraft,builderDraftError} from "../src/utils/resumeBuilder.js";
const record={id:"12345678-1234-4abc-8abc-123456789abc",title:"Fictional workshop",type:"WORKSHOP",issuer:"Fictional Institute",issueDate:"2026-12-20",expiryDate:null,credentialId:"PRIVATE-CREDENTIAL-ID",verificationUrl:"https://example.test/PRIVATE-VERIFICATION",skills:["Java"],description:"PRIVATE-RECORD-DESCRIPTION"};
const choices=portfolioSourceChoices({fullName:"Fictional Student",degree:"B.Tech",branch:"CSE",collegeName:"Fictional University",graduationYear:2028,skills:["Java","java","SQL"],email:"PRIVATE-EMAIL@example.test",phoneNumber:"PRIVATE-PHONE"},[{id:"p1",projectName:"Toy project",status:"COMPLETED",techStack:["Java"],individualContribution:"Created fictional feature",achievements:"Recorded test result",githubUrl:"https://example.test/PRIVATE-REPO",publicEvidence:{raw:"PRIVATE-REVIEW"}},{id:"p2",projectName:"Planned not built",status:"PLANNED"}],[record]);
test("source choices are minimal; no automatic inclusion and selected fields preserve prior edits",()=>{
 assert.equal(choices.projects.length,1);assert.equal(choices.records.length,1);assert.deepEqual(choices.profile.skills,["java","SQL"]);
 for(const marker of ["PRIVATE-EMAIL","PRIVATE-PHONE","PRIVATE-CREDENTIAL","PRIVATE-VERIFICATION","PRIVATE-RECORD","PRIVATE-REPO","PRIVATE-REVIEW"])assert.equal(JSON.stringify(choices).includes(marker),false);
 const blank=newProfessionalPortfolio();assert.deepEqual(mergePortfolioChoices(blank,choices,{fields:[],projects:[],records:[]}),blank);
 const chosen=mergePortfolioChoices({...blank,name:"Manually chosen name"},choices,{fields:["name","education","skills"],projects:["p1"],records:[record.id]});
 assert.equal(chosen.name,"Manually chosen name");assert.equal(chosen.projects[0].contribution,"");assert.equal(chosen.projects[0].result,"");
 assert.equal(chosen.records[0].date,"2026-12-20");assert.equal(Object.hasOwn(chosen.records[0],"id"),false);
 assert.equal(validProfessionalPortfolio(chosen),true);
 assert.deepEqual(mergePortfolioChoices(chosen,choices,{fields:["skills"],projects:["p1"],records:[record.id],includeContribution:true}),chosen);
 const explicit=mergePortfolioChoices(blank,choices,{fields:[],projects:["p1"],records:[],includeContribution:true});
 assert.equal(explicit.projects[0].contribution,"Created fictional feature");
});
test("standalone portfolio escapes every selected string, blank content and private source IDs omitted",()=>{
 const draft=mergePortfolioChoices({...newProfessionalPortfolio(),name:"<script>alert(1)</script>",summary:"<img src=x onerror=alert(1)>",contact:"example.test"},choices,{fields:[],projects:["p1"],records:[record.id]});
 const html=portfolioHtml(draft);
 for(const marker of ["<script>","<img src","PRIVATE-CREDENTIAL","PRIVATE-REPO",record.id,'href="','src="'])assert.equal(html.includes(marker),false,marker);
 assert.match(html,/&lt;script&gt;alert\(1\)&lt;\/script&gt;/);
 assert.match(html,/Fictional workshop/);
 assert.equal(portfolioHtml(newProfessionalPortfolio()),null);
 assert.equal(validProfessionalPortfolio({...draft,hidden:"not exported"}),false);
 assert.equal(validProfessionalPortfolio({...draft,summary:"X".repeat(1001)}),false);
 assert.equal(portfolioHtml({...draft,version:99}),null);
 assert.equal(portfolioHeadline({...draft,education:"B.Tech · CSE",skills:["SQL"]}),"B.Tech · CSE | Practiced SQL");
});
test("Resume import explicitly adds metadata to correct sections and retains source-independent draft",()=>{
 const d=newResumeDraft();assert.deepEqual(addBuilderProfessionalRecords(d,choices.records,[]),d);
 const next=addBuilderProfessionalRecords(d,choices.records,[record.id]);assert.equal(builderDraftError(next),"");
 const row=next.sections.find(s=>s.kind==="CERTIFICATIONS").entries[0];assert.equal(row.title,record.title);assert.equal(row.subtitle,record.issuer);assert.equal(row.dates,record.issueDate);assert.deepEqual(row.bullets,[]);
 for(const marker of ["PRIVATE-CREDENTIAL","PRIVATE-VERIFICATION","PRIVATE-RECORD-DESCRIPTION"])assert.equal(JSON.stringify(next).includes(marker),false);
 assert.deepEqual(addBuilderProfessionalRecords(next,choices.records,[record.id]),next);
 const partial={...d,contact:{...d.contact,email:"unfinished"}};assert.equal(addBuilderProfessionalRecords(partial,[{...choices.records[0],type:"CERTIFICATE"}],[record.id]).sections.find(s=>s.kind==="CERTIFICATIONS").entries[0].title,record.title);
 assert.notEqual(builderDraftError(partial),"");
});
