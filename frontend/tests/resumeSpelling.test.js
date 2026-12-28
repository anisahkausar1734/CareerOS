import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync,readdirSync} from "node:fs";
import {join} from "node:path";
import {fileURLToPath} from "node:url";
test("all frontend student-facing source and generated text use plain Resume spelling",()=>{
 const files=[];const walk=path=>{for(const item of readdirSync(path,{withFileTypes:true})){const child=join(path,item.name);if(item.isDirectory())walk(child);else if(/\.(jsx?|css)$/.test(item.name))files.push(child)}};
 walk(fileURLToPath(new URL("../src",import.meta.url)));
 for(const f of files)assert.doesNotMatch(readFileSync(f,"utf8"),/r\u00e9sum\u00e9/i,f);
});

test("project add/edit form orders description, technologies, URLs and optional evidence without altering fields",()=>{
 const page=readFileSync(new URL("../src/pages/ProjectIntelligence/ProjectIntelligencePage.jsx",import.meta.url),"utf8");
 const form=page.split('<form id="portfolio-editor"')[1].split("</form>")[0];
 const labels=["Project description",'<SkillPicker variant="technology"',"Repository HTTPS link","Live demo HTTPS link","Individual contribution","Actual achievements / results"];
 const positions=labels.map(label=>form.indexOf(label));assert.ok(positions[0]>=0);assert.deepEqual(positions,[...positions].sort((a,b)=>a-b));
 for(const field of ["description","techStack","githubUrl","liveUrl","individualContribution","achievements"])assert.match(form,new RegExp("value=\{form\."+field+"\}"));
});
