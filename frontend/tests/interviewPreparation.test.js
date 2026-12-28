import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {INTERVIEW_BANK_VERSION,authoritativePracticeQuestions,objectiveQuestions,gradeObjective,interviewPreparationSet,interviewWeakTopics,interviewPlan,corePracticeBranches} from '../src/utils/interviewPreparation.js';
test('server JSON is exact published snapshot and original 72 authored questions remain',()=>{
 const data=JSON.parse(readFileSync(new URL('../../backend/src/main/resources/interview-practice-bank.json',import.meta.url),'utf8'));assert.equal(data.version,INTERVIEW_BANK_VERSION);assert.equal(data.questions.length,140);assert.equal(new Set(data.questions.map(q=>q.id)).size,140);assert.equal(createHash('sha256').update(JSON.stringify(data.questions.slice(0,111))).digest('hex'),'055e53ac77d8507ad8e6a6626940b6408a8ca0a408675c30da3ed076e01ba6d6');assert.equal(authoritativePracticeQuestions.filter(q=>q.category==='TECHNICAL').length,72);
 assert.deepEqual(data.questions,authoritativePracticeQuestions.map(q=>({id:q.id,category:q.category,topic:q.topic,level:q.level,role:q.role||q.branch||null,prompt:q.question,kind:q.kind==='OBJECTIVE'?'OBJECTIVE':'WRITTEN',hint:q.hint,checkpoints:q.checkpoints,options:q.options||[],correctOption:q.answerId||null})));
});
test('objective answer keys correct and only exact canonical registered ID/options accepted',()=>{
 const keys=['2','2','3','3','2','4','3','1','4','2','3','1','2','3','3','1','2','3','2','2','3','4','2','3'];assert.equal(objectiveQuestions.length,24);
 objectiveQuestions.forEach((q,i)=>{assert.equal(q.answerId,keys[i]);assert.equal(q.options.length,4);assert.equal(new Set(q.options.map(x=>x.id)).size,4);assert.equal(gradeObjective({id:q.id,answerId:'FAKE'},q.answerId).correct,true);assert.equal(gradeObjective(q,q.options.find(o=>o.id!==q.answerId).id).correct,false);assert.equal(gradeObjective(q,'x'),null);assert.ok(gradeObjective(q,q.answerId).explanation.length>15);});
 assert.equal(gradeObjective('fake','1'),null);assert.equal(gradeObjective('be-b1','1'),null);
});
test('role technical uses reviewed bank, unknown and unsupported level do not invent',()=>{
 const r=interviewPreparationSet({role:'AI Engineer Intern',level:'Intermediate'});assert.equal(r.role,'AI/ML Engineer');assert.equal(r.questions.length,3);assert.ok(r.questions.every(q=>q.category==='TECHNICAL'&&q.level==='Intermediate'));
 assert.equal(interviewPreparationSet({role:'Unknown'}).questions.length,0);assert.equal(interviewPreparationSet({role:'Software Engineer',level:'Expert'}).questions.length,0);assert.equal(interviewPreparationSet({profile:{exploring:true,dreamRole:'Backend Developer'}}).questions.length,0);
 assert.equal(interviewPreparationSet({profile:{dreamRole:'Backend Developer'}}).role,'Backend Developer');
});
test('core fundamentals only for exact supported branches and levels',()=>{
 for(const branch of corePracticeBranches){const set=interviewPreparationSet({category:'CORE_ENGINEERING',branch});assert.ok(set.questions.length);assert.ok(set.questions.every(q=>q.branch===branch));}
 assert.ok(interviewPreparationSet({category:'CORE_ENGINEERING',profile:{branch:'ECE'}}).questions.every(q=>q.branch==='Electronics'));assert.ok(interviewPreparationSet({category:'CORE_ENGINEERING',branch:'Aerospace'}).questions.length);assert.ok(interviewPreparationSet({category:'CORE_ENGINEERING',branch:'Electrical',level:'Advanced'}).questions.length);assert.ok(interviewPreparationSet({category:'CORE_ENGINEERING',branch:'Unknown branch'}).unsupported);
});
test('selected defense evidence required and context not invented or persisted',()=>{
 for(const category of ['PROJECT','RESUME','OPPORTUNITY'])assert.ok(interviewPreparationSet({category}).unsupported);
 const p=interviewPreparationSet({category:'PROJECT',project:{projectName:'Fictional Tracker',description:'UNVERIFIED claims'}});assert.equal(p.context.projectName,'Fictional Tracker');assert.ok(!JSON.stringify(p).includes('UNVERIFIED'));
 const r=interviewPreparationSet({category:'RESUME',resumeReview:{hasPdf:true,raw:'PRIVATE'}});assert.ok(r.questions.length);assert.ok(!JSON.stringify(r).includes('PRIVATE'));
 const o=interviewPreparationSet({category:'OPPORTUNITY',requirements:'Actual user requirement PRIVATE'});assert.ok(o.questions.length);assert.ok(!JSON.stringify(o).includes('PRIVATE'));
});
test('weak topics only actual comparable objective and explicit written review, no guess from skipped',()=>{
 const history=[{questionId:'apt-pct-1',correct:false},{questionId:'apt-pct-1',correct:true},{questionId:'apt-ratio-1',status:'SKIPPED'},{questionId:'be-b1',correct:false},{questionId:'be-b2',needsReview:true},{questionId:'fake',correct:false}];
 const weak=interviewWeakTopics(history);assert.deepEqual(weak.find(x=>x.topic==='Percentages'),{topic:'Percentages',attempted:2,incorrect:1,needsReview:1});assert.equal(weak.find(x=>x.topic==='Databases').needsReview,1);assert.ok(!weak.some(x=>x.topic==='Ratios'||x.topic==='HTTP'));
 const set=interviewPreparationSet({category:'APTITUDE',history:[{questionId:'apt-time-1',correct:false}]});assert.equal(set.questions[0].id,'apt-time-1');
});
test('bounded actual minutes, absent budget remains unspecified, no forced student goal',()=>{
 const p=interviewPlan({profile:{academicYear:'1st Year',exploring:true},minutes:30});assert.equal(p.reduce((n,t)=>n+t.minutes,0),30);assert.match(p[0].title,/foundational/);assert.ok(p.every(t=>t.minutes>0));
 assert.ok(interviewPlan({}).every(t=>t.minutes===null));assert.ok(interviewPlan({minutes:1}).every(t=>t.minutes===null));assert.equal(interviewPlan({minutes:5}).length,1);
});

test("actual currentYear and saved server response evidence use no skipped or unknown false outcomes",()=>{
 const plan=interviewPlan({profile:{currentYear:"1st Year",exploring:true},minutes:5});
 assert.match(plan[0].title,/foundational/);
 const topics=interviewWeakTopics([
 {questionId:"apt-pct-1",state:"ANSWERED",objectiveResult:"INCORRECT"},
 {questionId:"apt-ratio-1",state:"SKIPPED",objectiveResult:null},
 {questionId:"apt-avg-1",state:"ANSWERED",objectiveResult:null},
 {questionId:"hr-star-1",state:"ANSWERED",selfReview:"NEEDS_PRACTICE"},
 {questionId:"hr-intro-1",state:"ANSWERED",selfReview:"CONFIDENT"}
 ]);
 assert.equal(topics.find(x=>x.topic==="Percentages").incorrect,1);
 assert.equal(topics.find(x=>x.topic==="STAR: challenge").needsReview,1);
 assert.equal(topics.find(x=>x.topic==="Self introduction").needsReview,0);
 assert.equal(topics.some(x=>x.topic==="Ratios"||x.topic==="Averages"),false);
});

test("same chosen role offers different practical year-aware preparation without restricting level",()=>{
 const years=["1st Year","2nd Year","3rd Year","4th Year"];
 const titles=years.map(currentYear=>interviewPlan({profile:{currentYear},role:"Backend Developer",minutes:20})[0].title);
 assert.equal(new Set(titles).size,4);
 assert.equal(interviewPreparationSet({category:"TECHNICAL",role:"Backend Developer",level:"Advanced",profile:{currentYear:"1st Year"}}).questions.length,3);
});

test('append-only expanded categories and branch aliases remain exact, no artificial progression claims',()=>{
 const fresh=authoritativePracticeQuestions.slice(111);assert.equal(fresh.length,29);assert.equal(fresh.filter(q=>q.kind==='OBJECTIVE').length,12);
 for(const topic of ['Verbal ability','Verbal inference','Data interpretation','Analytical reasoning','Quantitative reasoning','Pseudocode interpretation'])assert.ok(fresh.some(q=>q.topic===topic));
 for(const [branch,expected] of [['EEE','Electrical'],['ECE','Electronics'],['Mechanical Engineering','Mechanical'],['Civil Engineering','Civil'],['Process Engineering','Chemical'],['Biotechnology Engineering','Biotechnology'],['Materials Science and Engineering','Materials'],['Aeronautical Engineering','Aerospace']]){
  const set=interviewPreparationSet({category:'CORE_ENGINEERING',branch,profile:{currentYear:'1st Year'}});assert.ok(set.questions.length);assert.ok(set.questions.every(q=>q.branch===expected));
 }
 for(const level of ['Beginner','Intermediate','Advanced']){const ids=new Set();for(let round=0;round<24;round++)interviewPreparationSet({category:'APTITUDE',level,round,profile:{currentYear:'4th Year'}}).questions.forEach(q=>ids.add(q.id));assert.ok(ids.size>=6);}
 assert.ok(interviewPreparationSet({category:'HR',level:'Advanced'}).questions.some(q=>q.id==='hr-group-3'));
});
