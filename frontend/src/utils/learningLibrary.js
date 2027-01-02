import {journeyTextError} from "./journeyInputs.js";
import {learningCatalogue} from "./learningCatalogue.js";
import {practiceTask,skillKey} from "./skillDevelopment.js";

export const learningReviewedDate="24 Dec 2026";
export const learningFormats={ALL:"Any format",DOC:"Documentation",COURSE:"Structured course",VIDEO:"Video lesson / YouTube search",INTERACTIVE:"Interactive exercises",PRACTICE:"Hands-on task"};
export const learningLevels={ALL:"Any level",FOUNDATION:"Foundations / beginner-friendly",EXTEND:"Further study / practice"};
const item=(title,url,format,reason,access="Public learning material; no certificate claimed.")=>({title,url,format,reason,access,reviewed:true});
const cs50Access="Free OpenCourseWare to study. A separate free CS50 certificate requires eligible submitted work (at least 70% on required assignments/project); edX verified certificate is paid. Submission accounts are optional for self-study.";
const cs50Lesson="Public lecture and notes; this lesson alone is not a certificate. No purchase required to study.";
const noCloud="Read the learning material only. Do not create a paid account, start a cloud trial or deploy resources; certification exams and hosted services are separate.";
const webVideo=item("Harvard CS50x — Web fundamentals lecture","https://cs50.harvard.edu/x/weeks/8/","VIDEO","A public lecture with examples, notes and shorter sections; choose the portion for this topic.",cs50Lesson);
const mlCourse=item("Google Machine Learning Crash Course","https://developers.google.com/machine-learning/crash-course/","COURSE","Modular video explanations, visualizations and practice. Review Python, NumPy, pandas, algebra and statistics prerequisites.", "Public training; use open lessons. Some programming exercises use Colab; account and usage limits may apply. No certificate claimed or paid compute required.");
const mlPractice=item("Google ML Crash Course exercises","https://developers.google.com/machine-learning/crash-course/exercises","INTERACTIVE","Choose one visual exercise or concept check for the relevant module.","Public concept checks and interactive exercises. Colab coding may require an account; skip anything asking for payment.");
const linux=item("Ubuntu — Linux command line for beginners","https://ubuntu.com/desktop/docs/en/latest/tutorial/the-linux-command-line-for-beginners/","COURSE","A guided introduction to shell commands and file handling; practise inside a safe local folder.");
const extra={
 C:[{...item("Harvard CS50x — C lecture","https://cs50.harvard.edu/x/weeks/1/","VIDEO","Introduction to C syntax, types, conditionals and loops. Choose one small example and practise locally.",cs50Lesson),reviewedDate:"2 Jan 2027"}],
 "C++":[{...item("Microsoft Learn — C++ tutorials and reference","https://learn.microsoft.com/en-us/cpp/cpp/","DOC","Start with language concepts and a small console program; the reference includes Microsoft-specific implementation details.","Public learning material; use your existing local compiler."),reviewedDate:"2 Jan 2027"}],
 "C#":[{...item("Microsoft Learn — Hello World C# tutorial","https://learn.microsoft.com/en-us/dotnet/csharp/tour-of-csharp/tutorials/hello-world","DOC","Start with a first program and simple string operations.","Public learning material; use an existing local .NET SDK. Optional hosted coding accounts are separate."),reviewedDate:"2 Jan 2027"}],
 SQL:[item("SQLBolt — interactive SQL lessons","https://sqlbolt.com/","INTERACTIVE","Start with a browser-based query exercise, then compare your result. Excellent for first hands-on SQL practice.","Public interactive lessons; no certificate claimed."),item("Harvard CS50 SQL","https://cs50.harvard.edu/sql/","COURSE","Structured lectures and problem sets progress from basic queries to relational design.",cs50Access)],
 "Relational databases":[item("Harvard CS50 SQL","https://cs50.harvard.edu/sql/","COURSE","Shows keys, joins, tables and database design with examples.",cs50Access),item("SQLBolt — interactive SQL lessons","https://sqlbolt.com/","INTERACTIVE","Use sample tables to practise relationships, joins and schema changes.","Public interactive lessons; no certificate claimed.")],
 "Data modeling":[item("Harvard CS50 SQL","https://cs50.harvard.edu/sql/","COURSE","Follow the lessons on relationships and schema design.",cs50Access)],
 Python:[item("Harvard CS50P — Python programming","https://cs50.harvard.edu/python/","COURSE","Beginner-oriented sequence with lectures, examples and hands-on assignments.",cs50Access),item("CS50P problem sets","https://cs50.harvard.edu/python/psets/","PRACTICE","Choose one public exercise and attempt it locally before reviewing the lecture.","Problems are publicly readable; make your own local solution. Submission for feedback requires registration.")],
 Git:[item("Learn Git Branching","https://learngitbranching.js.org/","INTERACTIVE","Visual simulated repository helps you understand branching and merges without affecting your own files.","Public browser simulation; no certificate claimed.")],
 DSA:[item("Virginia Tech OpenDSA","https://opendsa-server.cs.vt.edu/home/","INTERACTIVE","Free open-source visualizations, sample textbooks and exercises for independent learners.","Public sample books and exercises; optional course accounts are separate."),item("Harvard CS50x — Data Structures lecture","https://cs50.harvard.edu/x/weeks/5/","VIDEO","Worked examples of stacks, queues, lists, trees and hash tables. Some prior programming will help.",cs50Lesson)],
 HTML:[item("MDN — Structuring content with HTML","https://developer.mozilla.org/en-US/docs/Learn_web_development/Core/Structuring_content","COURSE","A focused module on document structure, semantics, forms and challenges."),webVideo],
 CSS:[item("MDN — Test your CSS layout skills","https://developer.mozilla.org/en-US/docs/Learn_web_development/Core/CSS_layout/Test_your_skills","INTERACTIVE","Practical layout and responsive design tasks; read the linked basics first."),webVideo],
 JavaScript:[item("MDN — Test your JavaScript skills","https://developer.mozilla.org/en-US/docs/Learn_web_development/Core/Scripting/Test_your_skills","INTERACTIVE","Practise one exact programming concept, such as functions, conditionals or arrays, with linked explanations."),webVideo],
 "Responsive design":[item("MDN — Test your CSS layout skills","https://developer.mozilla.org/en-US/docs/Learn_web_development/Core/CSS_layout/Test_your_skills","INTERACTIVE","Try the responsive design and media-query exercises."),webVideo],
 HTTP:[webVideo],
 Networking:[webVideo],
 Testing:[item("Python unittest — official documentation","https://docs.python.org/3/library/unittest.html","DOC","Concrete example of expected results, test cases and assertions; use the ideas in your own language."),item("MDN web testing introduction","https://developer.mozilla.org/en-US/docs/Learn_web_development/Extensions/Testing","COURSE","For browser applications, choose a simple compatibility or automated testing example.")],
 "Machine learning":[mlCourse,mlPractice],
 "Model evaluation":[mlPractice,mlCourse],
 "Deep learning":[mlCourse,mlPractice],
 "Feature engineering":[mlCourse,mlPractice],
 "Data preprocessing":[mlPractice],
 Linux:[linux],
 "Automation scripting":[linux],
 "BI dashboards":[item("Microsoft Learn — Get started building with Power BI","https://learn.microsoft.com/training/modules/get-started-with-power-bi/","COURSE","Introduces key concepts and reports; sketch a dashboard or use a local tool.",noCloud)],
 "Cloud fundamentals":[item("Microsoft Learn — Describe cloud computing","https://learn.microsoft.com/en-us/training/modules/describe-cloud-compute/","COURSE","Core deployment models, service types and shared responsibility.",noCloud)],
 "Incident response":[item("NIST SP 800-61 Rev. 3 — Incident response recommendations","https://csrc.nist.gov/pubs/sp/800/61/r3/final","DOC","Authoritative defensive risk-management and response guidance; use it to sketch a fictional incident runbook.")],
 "Infrastructure as code":[item("OpenTofu — Getting started concepts","https://opentofu.org/docs/intro/","DOC","Open-source infrastructure-as-code concepts; sketch a local configuration rather than provisioning.",noCloud)],
 Spreadsheets:[item("LibreOffice — Getting started with Calc","https://books.libreoffice.org/en/GS262/GS26203-GettingStartedWithCalc.html","COURSE","Public guide to spreadsheet cells, formulas and analysis with a free local application.")],
 "System design":[item("Google SRE book — Distributed systems practices","https://sre.google/sre-book/part-III-practices/","DOC","Read a section on reliability and tradeoffs, then sketch a small system. This is further study, not a complete beginner system design course.")]
};
// These are existing reviewed public documentation URLs in the current backend
// catalogue. They are fallback choices, not live ratings or provider endorsements.
const originalOption=([title,url])=>({title,url,format:"DOC",reason:"Previously reviewed primary documentation or a public learning guide. Choose the relevant section, then try a small example.",access:"Public reference material; no certificate or paid service needed for this practice.",reviewed:false});
const byTopic=new Map(learningCatalogue.map(row=>[row.topic,row]));
// Only the exact reviewed public catalogue vocabulary is accepted. No raw
// student search string, identity, server-supplied URL, key or tracker is used.
export function youtubeTopicUrl(topic){
 if(typeof topic!=="string"||!byTopic.has(topic))return null;
 const fixed={
  "Build a role-relevant project":"software engineering project planning testing README tutorial",
  "Review and demonstrate your work":"explain software engineering project code review tutorial",
  "DSA":"data structures and algorithms beginner tutorial"
 };
 const query=Object.hasOwn(fixed,topic)?fixed[topic]:topic+" beginner practical tutorial";
 const url=new URL("https://www.youtube.com/results");
 url.searchParams.set("search_query",query);
 return url.href;
}
const staticURLs=new Set([...learningCatalogue.flatMap(row=>row.docs.map(x=>x[1])),...Object.values(extra).flat().map(x=>x.url)]);
export function validLearningUrl(url){
 if(!staticURLs.has(url))return null;
 try{const u=new URL(url);return u.protocol==="https:"&&!u.username&&!u.password?u.href:null}catch{return null}
}
export function topicOptions(topic){
 const base=byTopic.get(topic);
 if(!base)return [];
 const official=(base.docs||[]).map(originalOption);
 // Keep existing docs but offer a focused reviewed resource first where present.
 const picked=[...(Object.hasOwn(extra,topic)?extra[topic]:[]),...official];
 const seen=new Set();
 return picked.filter(x=>validLearningUrl(x.url)&&!seen.has(x.url)&&(seen.add(x.url),true)).slice(0,3);
}
const canonical=s=>skillKey(String(s||"").trim().replace(/^(practice|review)\s+/i,""));
const topicSearchAliases=Object.freeze({"c programming":"c","c++ programming":"c++","c# programming":"c#","c plus plus":"c++","c sharp":"c#","java language":"java","javascript language":"javascript","python language":"python"});
const searchKey=value=>{const key=canonical(value);return Object.hasOwn(topicSearchAliases,key)?topicSearchAliases[key]:key;};
// Exact catalogue records remain intact for roadmap completions, role-specific
// docs and links. Only the browse presentation groups equivalent generic labels.
const genericGroups=new Map([
 ["Backend language/runtime (Java/Python/Go/C#/Node.js)","Backend language/runtime"],
 ["Backend language/runtime (Java/Python/Node.js/Go/C#)","Backend language/runtime"],
 ["Backend framework","Backend framework"],
 ["Backend framework (Spring Boot/Django/FastAPI/Express/ASP.NET)","Backend framework"]
]);
const groupTopic=topic=>genericGroups.get(topic)||topic;
function knownTopic(value){
 if(typeof value!=="string"||value.length>150)return null;
 if(byTopic.has(value))return value;
 return learningCatalogue.find(row=>canonical(row.topic)===searchKey(value))?.topic||null;
}
/** Keep roadmap URLs stable without rewriting saved milestone titles or IDs.
 * Unknown subjects stay explicitly unknown; old Practice/Review URLs remain supported. */
export function learningResourcePath(value){
 const topic=knownTopic(value);
 const fallback=typeof value==="string"&&value.trim()&&value.length<=150?value:"unavailable";
 return "/resources?topic="+encodeURIComponent(topic||fallback);
}
export function learningRows(data){
 const cards=Array.isArray(data?.cards)?data.cards:[];
 const matched=new Map();
 for(const c of cards){
  const topic=knownTopic(c?.topic||c?.title);
  if(topic&&!matched.has(topic))matched.set(topic,c);
 }
 const rows=learningCatalogue.map(base=>{
  const card=matched.get(base.topic),state=card&&["NEXT","UPCOMING","CHECKED","DECLARED","STARTER"].includes(card.state)?card.state:"LIBRARY";
  const phase=Number.isInteger(card?.phase)?card.phase:null;
  return {...base,title:card?.title===("Practice "+base.topic)||card?.title===("Review "+base.topic)||card?.title===base.topic?card.title:base.topic,state,phase,options:topicOptions(base.topic),minutes:state==="CHECKED"||state==="DECLARED"||["Git","Python","SQL","HTTP"].includes(base.topic)?15:base.level==="EXTEND"?60:30};
 });
 const order=new Map(cards.map((c,i)=>[knownTopic(c?.topic||c?.title),i]));
 const starter=new Map([["Python",0],["Git",1],["DSA",2],["SQL",3],["HTML",4]]);
 const rank=r=>r.state==="NEXT"?-1000:r.state!=="LIBRARY"?order.get(r.topic)??99:1000+(starter.get(r.topic)??100);
 return rows.sort((a,b)=>rank(a)-rank(b));
}
export function selectedLearningTopic(rows,requested){
 const topic=knownTopic(requested);
 return topic?rows.find(x=>x.topic===topic)||null:null;
}
export function nextLearningTopic(rows,data){
 const next=selectedLearningTopic(rows,data?.nextAction);
 return next&&next.state==="NEXT"?next:rows.find(row=>row.state==="NEXT")||null;
}
const words=s=>String(s||"").toLowerCase().match(/[\p{L}\p{N}+#.]+/gu)||[];
function matches(row,query){
 if(journeyTextError(query??"",{label:"Search",max:100}))return false;
 const raw=query?.trim()||"";
 if(!raw)return true;
 const k=searchKey(raw),needle=words(k);
 if(!needle.length)return false;
 const hay=words([row.topic,canonical(row.topic),...row.roles,...row.options.map(o=>o.title)].join(" "));
 // Exact token matching prevents Java from accidentally finding JavaScript.
 // Preserve punctuation in programming languages; a short C search must not
 // silently match the separate C++ and C# languages.
 return needle.every(word=>hay.includes(word));
}
export function filterLearningRows(rows,{query="",level="ALL",format="ALL",time="ALL",state="ALL"}={}){
 const exact=journeyTextError(query,{label:"Search",max:100})?null:knownTopic(query);
 return rows.filter(row=>(row.topic===exact||matches(row,query))&&(level==="ALL"||row.level===level)&&(state==="ALL"||row.state===state)&&(format==="ALL"||format==="PRACTICE"||(format==="VIDEO"&&!!youtubeTopicUrl(row.topic))||row.options.some(o=>o.format===format))&&(time==="ALL"||row.minutes<=Number(time)))
  .sort((a,b)=>Number(b.topic===exact)-Number(a.topic===exact));
}
export function groupLearningRows(rows){
 const groups=new Map();
 for(const row of rows){
  const key=groupTopic(row.topic),existing=groups.get(key);
  if(existing)existing.variants.push(row);
  else groups.set(key,{key,row,variants:[]});
 }
 return [...groups.values()];
}
export function learningSearchResults(rows,filters={},excludedTopic=null){
 const query=filters.query??"";
 const safe=!journeyTextError(query,{label:"Search",max:100});
 const exact=safe?knownTopic(query):null;
 // Generic category queries can select a group even where no bare catalogue
 // label exists. An explicit role-specific milestone still takes precedence.
 const exactGroup=exact?groupTopic(exact):safe?[...new Set(genericGroups.values())].find(name=>canonical(name)===searchKey(query)):null;
 const matching=filterLearningRows(rows,filters).filter(row=>row.topic!==excludedTopic);
 const groups=groupLearningRows(matching);
 if(!exactGroup)return {focused:false,primary:groups,related:[]};
 return {focused:true,primary:groups.filter(g=>g.key===exactGroup),related:groups.filter(g=>g.key!==exactGroup)};
}
export function relatedLearningTopics(rows,requested){
 if(typeof requested!=="string"||journeyTextError(requested,{label:"Topic",max:150})||knownTopic(requested))return [];
 const requestedWords=words(searchKey(requested));
 if(!requestedWords.length)return [];
 // Suggest only catalogue words literally present in an otherwise unknown
 // milestone. Not a match/redirect, and never send private text externally.
 const related=rows.filter(row=>{
  const topicWords=words(canonical(row.topic));
  return topicWords.length>0&&topicWords.every(w=>requestedWords.includes(w));
 });
 return groupLearningRows(related).slice(0,3);
}
const tasks={
 C:"Write and run a tiny C program using a fictional array of numbers. Check the expected sum and try an empty input; keep array bounds explicit.",
 "C++":"Write a small local C++ program with a vector of fictional values, a function and one assertion. Test an empty vector as well.",
 "C#":"Use a small local C# console program to turn fictional inputs into a formatted summary. Check a normal and empty input.",
 "Build a role-relevant project":"Choose a tiny local project using fictional input. Write one acceptance test and a short README with your decisions.",
 "Review and demonstrate your work":"Reproduce a result or bug fix independently. Explain the limitation and how you would test it.",
 "Cloud fundamentals":"Sketch a fictional application with computing, storage and networking components. Label who manages each boundary. Do not create cloud resources.",
 "Infrastructure as code":"Sketch a tiny hypothetical infrastructure configuration and explain its intended state. Do not run apply or create external resources.",
 "BI dashboards":"Sketch or build a dashboard locally from fictional rows. Define two metrics, check totals and label units. Do not buy a license.",
 "Incident response":"Write a fictional incident runbook: detection, containment, recovery and documentation. Do not touch real systems.",
 "System design":"Draw a small fictional service and its data flow; identify a failure path and one reliability tradeoff.",
 "Automation scripting":"Write a safe local script that reads fictional files and reports a success/failure result. Avoid administrator privileges and remote jobs."
};
export function learningTask(row){
 return Object.hasOwn(tasks,row.topic)?tasks[row.topic]:practiceTask(row.topic);
}
