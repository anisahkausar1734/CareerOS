import test from "node:test";
import assert from "node:assert/strict";
import {newProfessionalEntry,professionalEntryErrors,normalizeProfessionalEntry,validateProfessionalRecordsView,professionalRecordProjection} from "../src/utils/professionalRecords.js";
const entry=()=>({...newProfessionalEntry(),title:" Fictional prize ",issuer:" Example university ",skills:["SQL"],credentialId:"private credential",verificationUrl:"https://example.test/verify",description:"Private\r\nnotes",issueDate:"2026-02-28",expiryDate:"2027-02-28"});
test("bounded exact normalized record and private projection",()=>{
 const raw=entry(),valid=normalizeProfessionalEntry(raw);
 assert.equal(valid.title,"Fictional prize");assert.equal(valid.description,"Private\nnotes");assert.deepEqual(valid.skills,["SQL"]);
 assert.deepEqual(Object.keys(professionalRecordProjection(raw)),["id","title","type","issuer","issueDate","expiryDate","skills"]);
 assert.equal(validateProfessionalRecordsView({revision:1,entries:[raw]}).entries[0].issuer,"Example university");
});
test("independent dates, type, safe links, duplicate skill and Unicode controls",()=>{
 for(const patch of [{issueDate:"2025-02-29"},{expiryDate:"2025-02-28"},{title:"\u202ePrize"},{description:"x\u200by"},{title:" ".repeat(151)},{type:"FAKE"},{verificationUrl:"https://example.test@other.test/"},{verificationUrl:"https://127.0.0.1"},{verificationUrl:"javascript:alert(1)"},{skills:["Java","java"]},{skills:[" "]},{skills:Array.from({length:11},(_,i)=>"Skill "+i)}]){
  assert.ok(Object.values(professionalEntryErrors({...entry(),...patch})).some(Boolean),JSON.stringify(patch));
  assert.equal(normalizeProfessionalEntry({...entry(),...patch}),null);
 }
 assert.equal(normalizeProfessionalEntry({...entry(),issueDate:null,expiryDate:null,credentialId:null,verificationUrl:null}).verificationUrl,null);
});
test("malformed or duplicate saved view never becomes an editable empty list",()=>{
 const raw=entry();
 assert.equal(validateProfessionalRecordsView({revision:0,entries:[raw,raw]}),null);
 assert.equal(validateProfessionalRecordsView({revision:-1,entries:[]}),null);
 assert.equal(validateProfessionalRecordsView({revision:0,entries:[null]}),null);
 assert.equal(validateProfessionalRecordsView({revision:1,entries:Array.from({length:21},entry)}),null);
 assert.deepEqual(validateProfessionalRecordsView({revision:0,entries:[]}),{revision:0,entries:[]});
});
