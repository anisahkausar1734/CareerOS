import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {learningCatalogue} from "../src/utils/learningCatalogue.js";
import {learningRows,learningTask,topicOptions,validLearningUrl,youtubeTopicUrl,selectedLearningTopic,nextLearningTopic,filterLearningRows,learningSearchResults,groupLearningRows,learningResourcePath,relatedLearningTopics} from "../src/utils/learningLibrary.js";

test("static public browse covers every currently reviewed backend rubric topic including project and review",()=>{
 const java=readFileSync(new URL("../../backend/src/main/java/com/careeros/careeros_backend/skillgap/RoleSkillRubric.java",import.meta.url),"utf8");
 const reviewed=[...new Set([...java.matchAll(/(?:req|any)\("([^"]+)"/g)].map(x=>x[1]))];
 const names=learningCatalogue.map(x=>x.topic);
 assert.equal(new Set(names).size,names.length);
 for(const topic of [...reviewed,"Build a role-relevant project","Review and demonstrate your work"])assert.ok(names.includes(topic),topic);
 assert.equal(new Set(learningCatalogue.flatMap(x=>x.roles)).size,11);
 assert.ok(learningRows(null).length>60);
});
test("exact roadmap context outranks general library; no fabricated role or status if profile unavailable",()=>{
 const data={status:"READY",nextAction:"Practice SQL",cards:[{title:"Practice Git",topic:"Git",state:"CHECKED",phase:1},{title:"Practice SQL",topic:"SQL",state:"NEXT",phase:2}]};
 const rows=learningRows(data);
 assert.equal(rows[0].topic,"SQL");assert.equal(rows[0].state,"NEXT");
 assert.equal(nextLearningTopic(rows,data).topic,"SQL");
 assert.equal(selectedLearningTopic(rows,"Practice SQL").title,"Practice SQL");
 assert.equal(selectedLearningTopic(rows,"Review Git").state,"CHECKED");
 assert.equal(selectedLearningTopic(rows,"Practice Java").state,"LIBRARY");
 assert.equal(selectedLearningTopic(rows,"private arbitrary value"),null);
 assert.equal(nextLearningTopic(learningRows(null),null),null);
 assert.ok(learningRows(null).every(x=>x.state==="LIBRARY"));
 const starters=learningRows({status:"ROLE_REQUIRED",cards:[{title:"Practice Python",topic:"Python",state:"STARTER"}]});assert.equal(starters[0].topic,"Python");
});
test("search aliases and exact tokens do not confuse Java/JavaScript; all role topics searchable",()=>{
 const rows=learningRows(null);
 const java=filterLearningRows(rows,{query:"Java"});assert.ok(java.some(x=>x.topic==="Java"));assert.ok(!java.some(x=>x.topic==="JavaScript"));
 assert.ok(filterLearningRows(rows,{query:"JS"}).some(x=>x.topic==="JavaScript"));
 assert.ok(filterLearningRows(rows,{query:"data structures and algorithms"}).some(x=>x.topic==="DSA"));
 assert.ok(filterLearningRows(rows,{query:"postgresql"}).some(x=>x.topic==="Relational databases"));
 assert.ok(filterLearningRows(rows,{query:"frontend engineer"}).some(x=>x.topic==="HTML"));
 assert.deepEqual(filterLearningRows(rows,{query:"not-a-topic-1234"}),[]);
});
test("format, level, estimated sample time and roadmap status filters compose honestly",()=>{
 const rows=learningRows({cards:[{topic:"SQL",title:"Practice SQL",state:"NEXT"}]});
 assert.ok(filterLearningRows(rows,{format:"INTERACTIVE"}).every(x=>x.options.some(o=>o.format==="INTERACTIVE")));
 assert.ok(filterLearningRows(rows,{level:"FOUNDATION",time:15}).length>0);
 assert.ok(filterLearningRows(rows,{level:"FOUNDATION",time:15}).every(x=>x.level==="FOUNDATION"&&x.minutes<=15));
 assert.deepEqual(filterLearningRows(rows,{state:"NEXT"}).map(x=>x.topic),["SQL"]);
 assert.ok(filterLearningRows(rows,{query:"SQL",format:"VIDEO"}).some(x=>x.topic==="SQL"));
 assert.equal(filterLearningRows(rows,{format:"VIDEO"}).length,rows.length);
});
test("recommended reviewed public resources, at most three distinct choices, strict local URL allowlist and truthful costs",()=>{
 for(const row of learningRows(null)){
  assert.ok(row.options.length<=3);assert.equal(new Set(row.options.map(x=>x.url)).size,row.options.length);
  assert.ok(row.options.every(o=>validLearningUrl(o.url)&&o.reason&&o.access&&!Object.hasOwn(o,"rating")));
  assert.ok(learningTask(row).length>20);
 }
 const sql=topicOptions("SQL");assert.equal(sql[0].title,"SQLBolt — interactive SQL lessons");
 assert.ok(sql.some(x=>x.title==="Harvard CS50 SQL"&&x.access.includes("edX verified certificate is paid")));
 assert.ok(sql.some(x=>x.format==="DOC"));
 assert.equal(topicOptions("Machine learning")[0].format,"COURSE");
 for(const bad of ["https://evil.example/a","https://sqlbolt.com/?private=student","https://learngitbranching.js.org.evil.test/","http://sqlbolt.com/","https://user@sqlbolt.com/","javascript:alert(1)"])assert.equal(validLearningUrl(bad),null);
 const malicious=learningRows({cards:[{topic:"SQL",state:"NEXT",documentation:[{label:"Injected",url:"https://evil.example"}],youtubeSearchUrl:"https://evil.example"}]});
 assert.equal(malicious[0].options[0].title,sql[0].title);assert.ok(!malicious[0].options.some(o=>o.url.includes("evil")));
 assert.ok(learningTask({topic:"Cloud fundamentals"}).includes("Do not create cloud resources"));
});

test("YouTube is an explicit unranked search for exact public subjects only, with no appended identity or arbitrary search input",()=>{
 for(const row of learningCatalogue){
  const raw=youtubeTopicUrl(row.topic),url=new URL(raw);
  assert.equal(url.origin,"https://www.youtube.com");
  assert.equal(url.pathname,"/results");
  assert.deepEqual([...url.searchParams.keys()],["search_query"]);
  assert.ok(url.searchParams.get("search_query").length>5);
 }
 assert.equal(new URL(youtubeTopicUrl("SQL")).searchParams.get("search_query"),"SQL beginner practical tutorial");
 assert.equal(new URL(youtubeTopicUrl("DSA")).searchParams.get("search_query"),"data structures and algorithms beginner tutorial");
 for(const bad of ["sql","Practice SQL","SQL&email=student@example.test","private raw search text","https://evil.test","__proto__",null,{}])assert.equal(youtubeTopicUrl(bad),null);
 assert.equal(topicOptions("SQL")[0].title,"SQLBolt — interactive SQL lessons");
 assert.ok(topicOptions("SQL").every(o=>!o.url.includes("youtube.com")));
});


test("exact topics and aliases rank before role categories and keep unrelated languages separate",()=>{
 const rows=learningRows({cards:[{topic:"Backend language/runtime (Java/Python/Node.js/Go/C#)",state:"NEXT"}]});
 for(const [query,topic] of [["Java","Java"],["java programming","Java"],["Python","Python"],["python3","Python"],["JS","JavaScript"],["C","C"],["C language","C"],["C++","C++"],["cpp","C++"],["C#","C#"],["C sharp","C#"],["data structures and algorithms","DSA"]]){
  const results=learningSearchResults(rows,{query,format:"VIDEO"});
  assert.equal(results.focused,true,query);
  assert.deepEqual(results.primary.map(g=>g.row.topic),[topic],query);
  assert.equal(filterLearningRows(rows,{query,format:"VIDEO"})[0].topic,topic);
  assert.ok(!results.related.some(g=>["Java","JavaScript","C","C++","C#"].includes(g.row.topic)&&g.row.topic!==topic),query);
 }
 const java=learningSearchResults(rows,{query:"Java",format:"VIDEO"});
 assert.ok(java.related.some(g=>g.key==="Backend language/runtime"&&g.variants.length===1));
 assert.deepEqual(java.related.filter(g=>g.key==="Backend language/runtime").flatMap(g=>[g.row.topic,...g.variants.map(v=>v.topic)]).sort(),rows.filter(r=>r.topic.startsWith("Backend language/runtime")).map(r=>r.topic).sort());
});
test("grouping is display-only, retains both roadmap variants and respects each filter before grouping",()=>{
 const a="Backend language/runtime (Java/Python/Go/C#/Node.js)",b="Backend language/runtime (Java/Python/Node.js/Go/C#)";
 const rows=learningRows({cards:[{topic:a,title:"Practice "+a,state:"CHECKED"},{topic:b,title:"Practice "+b,state:"NEXT"}]});
 const groups=groupLearningRows(rows),backend=groups.find(g=>g.key==="Backend language/runtime");
 assert.equal(backend.row.topic,b);assert.deepEqual(backend.variants.map(r=>r.topic),[a]);
 assert.equal(groups.filter(g=>g.key==="Backend framework").length,1);
 assert.equal(selectedLearningTopic(rows,"Practice "+a).state,"CHECKED");assert.equal(selectedLearningTopic(rows,b).state,"NEXT");
 assert.equal(selectedLearningTopic(rows,"java programming").topic,"Java");
 const filtered=learningSearchResults(rows,{query:"Java",state:"NEXT"});
 assert.equal(filtered.focused,true);assert.deepEqual(filtered.primary,[]);assert.deepEqual(filtered.related.map(g=>g.row.topic),[b]);
 const direct=learningSearchResults(rows,{query:"Java",level:"EXTEND"});
 assert.deepEqual(direct.primary,[]);
 assert.ok(direct.related.every(g=>[g.row,...g.variants].every(r=>r.level==="EXTEND")));
 assert.equal(groupLearningRows(filterLearningRows(rows,{state:"CHECKED"}))[0].row.topic,a);
 assert.equal(learningSearchResults(rows,{query:"backend language/runtime"}).primary[0].key,"Backend language/runtime");
 assert.ok(learningSearchResults(rows,{query:"frontend engineer"}).primary.some(g=>g.row.topic==="HTML"));
 assert.deepEqual(learningSearchResults(rows,{query:"private unknown topic"}).primary,[]);
 assert.deepEqual(learningSearchResults(rows,{query:"Java\u0000"}).primary,[]);
});

test("canonical roadmap destinations retain old practice deep links and distinguish related suggestions",()=>{
 const rows=learningRows({cards:[{topic:"Statistics",title:"Practice Statistics",state:"NEXT"}]});
 for(const [input,target] of [["Practice Statistics","Statistics"],["Review Java","Java"],["Practice JS","JavaScript"],["Practice C#","C#"],["Practice Backend language/runtime (Java/Python/Node.js/Go/C#)","Backend language/runtime (Java/Python/Node.js/Go/C#)"]]){
  assert.equal(new URL(learningResourcePath(input),"https://example.test").searchParams.get("topic"),target);
  assert.equal(selectedLearningTopic(rows,input).topic,target);
 }
 assert.equal(selectedLearningTopic(rows,"Practice Statistics").title,"Practice Statistics");
 assert.equal(selectedLearningTopic(rows,"Practice Statistics in projects"),null);
 assert.deepEqual(relatedLearningTopics(rows,"Practice Statistics in projects").map(g=>g.row.topic),["Statistics"]);
 assert.deepEqual(relatedLearningTopics(rows,"fictional unrelated").map(g=>g.row.topic),[]);
});
