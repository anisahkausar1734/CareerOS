import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {initialStudentPlanName} from "../src/utils/profileSetupName.js";
import {markInitialHomeWelcome,hasInitialHomeWelcome,consumeInitialHomeWelcome} from "../src/utils/initialHomeWelcome.js";
import {getAccount,setAccount} from "../src/services/session.js";
import {nameError} from "../src/utils/inputValidation.js";
const src=p=>readFileSync(new URL("../src/"+p,import.meta.url),"utf8");
test("fresh signup canonical Student fallback is blank, not an automatic valid display name",()=>{
 for(const name of [undefined,null,"","Student"," Student "])assert.equal(initialStudentPlanName(name),"");
 assert.ok(nameError(initialStudentPlanName("Student")));
 for(const name of ["Fictional Student","अनिशा","Felix"," Student Name "])assert.equal(initialStudentPlanName(name),name);
 // Existing saved profile values are untouched; a student may deliberately choose this name.
 assert.equal(initialStudentPlanName("Student",true),"Student");
 assert.equal(initialStudentPlanName("Actual Name",true),"Actual Name");
 assert.equal(nameError("Student"),"");
});
test("one-time initial Home arrival is bound to the exact session and clears on refresh/account changes",()=>{
 const a={email:"fictional-a@example.test"},b={email:"fictional-b@example.test"};
 setAccount(a);assert.equal(hasInitialHomeWelcome(a),false);
 assert.equal(markInitialHomeWelcome(b),false);
 assert.equal(markInitialHomeWelcome(a),true);
 assert.equal(hasInitialHomeWelcome(a),true);assert.equal(hasInitialHomeWelcome(a),true); // pure StrictMode render check
 assert.equal(consumeInitialHomeWelcome(b),false);assert.equal(consumeInitialHomeWelcome(a),true);
 assert.equal(hasInitialHomeWelcome(a),false);assert.equal(consumeInitialHomeWelcome(a),false);
 assert.equal(markInitialHomeWelcome(a),true);
 setAccount({...a});assert.equal(hasInitialHomeWelcome(getAccount()),false); // new session or refresh
 setAccount(b);assert.equal(hasInitialHomeWelcome(b),false);setAccount(null);
});
test("only successful initial profile creation marks first Home, existing profile names load verbatim and Home consumes once",()=>{
 const form=src("components/profile/StudentPlanForm.jsx"),home=src("pages/DashboardPage.jsx");
 assert.match(form,/fullName:initialStudentPlanName\(getIdentity\("fullName"\),edit\)/);
 assert.match(form,/fullName:nameError\(form.fullName\)/);
 assert.match(form,/input\("fullName",\{required:true,maxLength:150\}\)/);
 assert.match(form,/if\(getAccount\(\)!==account\)return;\s*recordProfileDisplayName\(account,saved.data\);\s*if\(!edit\)markInitialHomeWelcome\(account\);/);
 assert.match(form,/setForm\(\{\.\.\.blank,\.\.\.Object.fromEntries\(Object.entries\(data\)/);
 assert.match(home,/useState\(\(\)=>hasInitialHomeWelcome\(account\)\)/);
 assert.match(home,/if\(firstWelcome\)consumeInitialHomeWelcome\(account\)/);
 assert.match(home,/firstWelcome\?"Welcome":"Welcome back"/);
});
