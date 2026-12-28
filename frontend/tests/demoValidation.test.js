import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {demoLink,demoChecks,updateDemoResult} from "../src/utils/demoValidation.js";

test("demo link is an explicit syntax-only HTTPS link; invalid host and credentials are rejected",()=>{
 assert.equal(demoLink("https://demo.example.test/app?q=practice"),"https://demo.example.test/app?q=practice");
 for(const url of ["",null,"http://demo.example.test","javascript:alert(1)","https://user:pass@demo.example.test","https://127.0.0.1","https://[::1]","https://host.local","https:///demo.example.test","https://demo.example.test/%xx","https:\\demo.example.test"])assert.equal(demoLink(url),null,String(url));
});
test("manual checklist covers normal behavior, invalid input, reproducible startup, actual result and limitations",()=>{
 assert.deepEqual(demoChecks.map(x=>x.id),["workflow","invalid","startup","outcome"]);
 assert.ok(demoChecks.every(x=>x.guide&&x.options.length>=3));
 assert.match(demoChecks.find(x=>x.id==="invalid").guide,/expressly permitted/);
 assert.match(demoChecks.find(x=>x.id==="outcome").guide,/limitation/);
});
test("local results require an explicitly authorized test and reject arbitrary values",()=>{
 const initial={};
 assert.equal(updateDemoResult(initial,false,"workflow","expected"),initial);
 assert.equal(updateDemoResult(initial,true,"alien","expected"),initial);
 assert.equal(updateDemoResult(initial,true,"workflow","raw private notes"),initial);
 const local=updateDemoResult(initial,true,"workflow","different");
 assert.deepEqual(local,{workflow:"different"});assert.deepEqual(initial,{});
 assert.deepEqual(updateDemoResult(local,true,"workflow",""),{});
});
test("active private review includes isolated optional guidance and no demo networking or persistence",()=>{
 const page=readFileSync(new URL("../src/pages/ProjectIntelligence/ProjectIntelligencePage.jsx",import.meta.url),"utf8");
 const component=readFileSync(new URL("../src/pages/ProjectIntelligence/components/DemoValidation.jsx",import.meta.url),"utf8");
 assert.match(page,/<DemoValidation key=\{JSON\.stringify\(\[project\.id,project\.liveUrl\]\)\} liveUrl=\{project\.liveUrl\}\/>/);
 assert.match(component,/target="_blank" rel="noopener noreferrer" referrerPolicy="no-referrer"/);
 assert.match(component,/disabled=\{!authorized\}/);assert.match(component,/Clear manual outcomes/);assert.match(component,/not assessed/);
 assert.doesNotMatch(component,/fetch\(|axios|localStorage|sessionStorage|<iframe|<form|<textarea|\bwindow\.open\(/);
 assert.doesNotMatch(component,/\/100|\bscore\b/i);
});
