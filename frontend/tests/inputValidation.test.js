import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {emailError,nameError,phoneError,studentIdError,passwordError,codeError,textError,labelError,integerError,httpsUrlError,githubUrlError,listError,normalizeEmail,fieldErrorProps} from "../src/utils/inputValidation.js";
const source=p=>readFileSync(new URL("../src/"+p,import.meta.url),"utf8");

test("practical ASCII email syntax and normalized case; no network or ownership assertion",()=>{
 for(const v of ["name@example.test","First.Last+tag@Example.COM","personal%tag@example.com"])assert.equal(emailError(v),"",v);
 for(const v of ["", "x@localhost", ".name@example.com","a..b@example.com","a@-domain.com","a@domain-.com","a@one..com","a@domain.c","a@domain.123", "x@example.com@other.net","a b@example.com"])assert.ok(emailError(v),v);
 assert.equal(normalizeEmail("  Name@EXAMPLE.COM "),"name@example.com");
});

test("international display names, optional phone and self-reported ID",()=>{
 for(const v of ["José García","अनिशा","Nguyễn Thị Ánh","Dr. A. 2"])assert.equal(nameError(v),"",v);
 for(const v of ["","1234","...","Name\nBreak"])assert.ok(nameError(v),v);
 assert.equal(nameError("",{required:false}),"");
 for(const v of ["","9876543210","98765 43210","+91 98765-43210","+1 415 555 2671","+44 20 1234 5678"])assert.equal(phoneError(v),"",v);
 for(const v of [1234567890,{},"0000000000","+91 00000-00000","123","+0000000","+91 1234567","+9198765432100","91 9876543210","--","12++34567890","98765--43210","(98765) 43210","9876543210-","abc1234567"])assert.ok(phoneError(v),v);
 assert.equal(studentIdError(""),"");assert.equal(studentIdError("CSE/2028-01"),"");
 for(const v of ["---","ID SPACE","ID!".repeat(20)])assert.ok(studentIdError(v),v);
});

test("meaningful labels allow international names, numbers and punctuation-rich titles",()=>{
 for(const v of ["C++ / .NET","R&D","東京","شركة، ٢","3M","Remote / Hybrid",""])assert.equal(labelError(v),"",v);
 for(const v of ["...","---","& / +"])assert.ok(labelError(v),v);
 assert.equal(phoneError(null),"");assert.ok(phoneError("9876543210\n"));
});

test("auth password length by Unicode code point and UTF8 bytes; preserve shorter existing credentials",()=>{
 assert.equal(passwordError("A".repeat(12)),"");assert.equal(passwordError("🙂".repeat(12)),"");assert.equal(passwordError("🙂".repeat(18)),"");
 assert.ok(passwordError("🙂".repeat(6)));assert.ok(passwordError("🙂".repeat(19)));assert.ok(passwordError("A".repeat(11)));
 assert.ok(passwordError(" ".repeat(12)));assert.ok(passwordError("A".repeat(12)+"\n"));assert.ok(passwordError("\ud800"+"A".repeat(12)));
 assert.equal(passwordError("legacy",{newPassword:false}),"");assert.ok(passwordError("",{newPassword:false}));
 assert.equal(codeError("A".repeat(43)),"");assert.ok(codeError("A".repeat(42)+"!"));
});

test("number and list boundaries avoid accidental coercion, truncation or duplicate tags",()=>{
 for(const v of ["","0","40",4])assert.equal(integerError(v,{min:0,max:40}),"");
 for(const v of ["41","-1","1.2","1e1","0x10","abc"])assert.ok(integerError(v,{min:0,max:40}),v);
 assert.equal(listError(["Java","C++"],{label:"Skills",maxItems:80}),"");
 for(const v of [["Java"," java "],["Data  Science","data science"],[""],["A".repeat(81)],["a\n"],[null]])assert.ok(listError(v),JSON.stringify(v));
 assert.ok(listError(Array.from({length:13},(_,i)=>"item"+i)));
 assert.equal(textError("one\ntwo",{multiline:true}),"");assert.ok(textError("one\ntwo"));assert.ok(textError(" ",{required:true}));
});

test("strict HTTPS, GitHub repository parsing and no browser URL normalization surprises",()=>{
 for(const v of ["","https://demo.example.test","https://www.example.test:8443/path?q=hi%20there#sec","https://GitHub.com/owner/repo"])assert.equal(httpsUrlError(v),"",v);
 for(const v of ["http://example.test","https:///example.test","https://user:secret@example.test","https://127.0.0.1","https://[::1]","https://host.local","https://host.internal","https://localhost","https://a..test","https://-a.test","https://a.test.","https://a.test:0","https://a.test:65536","https://a.test/a%zz","https://a.test\\path","https://a.test/path with space"])assert.ok(httpsUrlError(v),v);
 assert.equal(githubUrlError("https://github.com/owner/My.repo.git"),"");assert.equal(githubUrlError(""),"");
 for(const v of ["https://github.com/owner/repo/tree/main","https://github.com/owner-/repo","https://github.com/a--b/repo","https://github.com/owner/repo?q=x","https://github.com.evil.test/owner/repo","https://github.com/owner/.."])assert.ok(githubUrlError(v),v);
});

test("field errors attached and no legacy profile silently normalized on load",()=>{
 assert.deepEqual(fieldErrorProps("sample","issue"),{id:"sample","aria-invalid":true,"aria-describedby":"sample-error"});
 const profile=source("components/profile/StudentPlanForm.jsx");
 assert.match(profile,/skills:Array.isArray\(data.skills\)\?data.skills:\[\]/);
 assert.match(profile,/Review and normalize saved skills/);
 assert.match(profile,/skills:form.skills/);
 assert.doesNotMatch(profile,/graduationYearText\(e.target.value\)/);
 assert.match(profile,/const issues=validate\(\)/);
 for(const page of ["LoginPage.jsx","RegisterPage.jsx","AccountSecurityPages.jsx"]){
  const v=source("pages/"+page);assert.match(v,/FormFieldError/);assert.match(v,/noValidate/);
 }
});
