import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {displayIdentity,createProfileNameCache} from "../src/utils/headerIdentity.js";
test("prefer own chosen profile name, use authenticated full name fallback, no email shown",()=>{
 const a={email:"fictional@example.test",fullName:"Student"};
 assert.deepEqual(displayIdentity(a,"Anisah Kausar"),{name:"Anisah Kausar",initial:"A"});
 assert.deepEqual(displayIdentity({...a,fullName:"Felix Example"},null),{name:"Felix Example",initial:"F"});
 assert.deepEqual(displayIdentity({...a,fullName:a.email},a.email),{name:"Student",initial:"S"});
 assert.deepEqual(displayIdentity(null,null),{name:"Student",initial:"S"});
 assert.deepEqual(displayIdentity(null,"Old account name"),{name:"Student",initial:"S"});
 assert.deepEqual(displayIdentity(a,"  Élodie  Example  "),{name:"Élodie Example",initial:"É"});
 assert.deepEqual(displayIdentity(a,"अनीशा"),{name:"अनीशा",initial:"अ"});
});
test("cache is account-instance scoped, rejects mismatched email, old requests and stale same-email session",async()=>{
 const cache=createProfileNameCache(),a={email:"a@example.test"},b={email:"b@example.test"},a2={email:a.email};
 let release,reads=0;
 cache.reset(a);
 const old=cache.ensure(a,()=>{reads++;return new Promise(r=>release=r)});
 await cache.ensure(a,()=>{reads++;return Promise.resolve({email:a.email,fullName:"Wrong"})});
 assert.equal(reads,1);
 cache.reset(b);cache.publish(b,{email:b.email,fullName:"B Student"});release({email:a.email,fullName:"Old A"});await old;
 assert.equal(cache.getSnapshot(),"B Student");
 cache.reset(a2);assert.equal(cache.publish(a,{email:a.email,fullName:"Stale"}),false);
 assert.equal(cache.publish(a2,{email:b.email,fullName:"Wrong owner"}),false);
 assert.equal(cache.getSnapshot(),null);
});
test("profile edit supersedes pending read and successful login cache avoids another read",async()=>{
 const cache=createProfileNameCache(),a={email:"a@example.test"};cache.reset(a);
 let release,reads=0;
 const old=cache.ensure(a,()=>{reads++;return new Promise(r=>release=r)});
 assert.equal(cache.publish(a,{email:a.email,fullName:"Edited Name"}),true);
 release({email:a.email,fullName:"Old Name"});await old;
 await cache.ensure(a,()=>{reads++;return Promise.resolve({email:a.email,fullName:"Wrong"})});
 assert.equal(reads,1);assert.equal(cache.getSnapshot(),"Edited Name");
 cache.reset(null);assert.equal(cache.getSnapshot(),null);
});
test("header uses account-scoped private profile service and updates on existing login read and saved profile",()=>{
 const read=p=>readFileSync(new URL("../src/"+p,import.meta.url),"utf8");
 const header=read("components/dashboard/HomeTopbar.jsx"),service=read("services/profileDisplayName.js");
 assert.match(header,/useSyncExternalStore\(subscribeAccount,getAccount,getAccount\)/);assert.match(header,/displayIdentity\(currentAccount,profileName\)/);assert.match(header,/aria-hidden="true">\{initial\}/);
 assert.match(service,/encodeURIComponent\(email\)/);assert.match(service,/subscribeAccount\(\(\)=>cache.reset\(getAccount\(\)\)\)/);
 assert.match(read("services/studentProfileService.js"),/recordProfileDisplayName\(account,response.data\)/);
 assert.match(read("components/profile/StudentPlanForm.jsx"),/recordProfileDisplayName\(account,saved.data\)/);
 assert.doesNotMatch(service,/localStorage|sessionStorage/);
});
