import test from 'node:test';
import assert from 'node:assert/strict';
import {CAREER_CATALOG,careerDisciplines,careerScenarios,careerById,careerTargetRole,careerForTarget,careerBranchDiscipline,filterCareers,compareCareers,careerOverlap,careerSuggestions} from '../src/utils/careerExplorer.js';
test('32 unique authored roles, all seven disciplines, eleven exact local reviewed rubric roles and valid related links',()=>{
 assert.equal(CAREER_CATALOG.length,32);assert.equal(new Set(CAREER_CATALOG.map(c=>c.id)).size,32);assert.deepEqual(new Set(CAREER_CATALOG.map(c=>c.discipline)),new Set(careerDisciplines.map(c=>c.id)));
 assert.deepEqual(CAREER_CATALOG.filter(c=>c.supportedRole).map(c=>c.supportedRole),['Software Engineer','Frontend Engineer','Backend Engineer','Full-stack Engineer','Mobile Engineer','AI/ML Engineer','Data Scientist','Data Analyst','Data Engineer','DevOps Engineer','Cybersecurity Engineer']);
 for(const c of CAREER_CATALOG){assert.ok(c.description.length>25&&c.activities.length>=3&&c.skills.length>=4&&c.tools.length>=3&&c.knowledge.length>=3);assert.ok(c.activity.minutes>=15&&c.activity.minutes<=60&&c.activity.steps.length===3&&c.activity.reflection.length>=2);assert.ok(c.related.every(id=>id!==c.id&&careerById(id)));assert.ok(c.scenarios.every(id=>careerScenarios.some(x=>x.id===id)));assert.ok(c.sources.length&&c.sources.every(s=>new URL(s.url).protocol==='https:'&&['www.bls.gov','www.onetonline.org'].includes(new URL(s.url).hostname)&&s.reviewed==='2026-12-28'));}
});
test('search and discipline/scenario/branch filters are conjunctive, exact branch mapping and unknown remains unknown',()=>{
 assert.equal(filterCareers({discipline:'electrical'}).length,5);assert.ok(filterCareers({query:'Spring Boot'}).some(c=>c.id==='backend-engineer'));assert.ok(filterCareers({scenario:'investigate-research',discipline:'biotech'}).every(c=>c.discipline==='biotech'&&c.scenarios.includes('investigate-research')));
 assert.equal(careerBranchDiscipline('Electronics and Communication Engineering'),'electrical');assert.equal(careerBranchDiscipline('Unknown'),null);assert.ok(filterCareers({branch:'CSE',branchMode:'beyond'}).every(c=>c.discipline!=='computing'));assert.deepEqual(filterCareers({branch:'Unknown',branchMode:'within'}),[]);assert.deepEqual(filterCareers({savedIds:['robotics']}).map(c=>c.id),['robotics']);
});
test('exact explicit selection only, unsupported target titles remain genuine',()=>{
 assert.equal(careerTargetRole('backend-engineer'),'Backend Engineer');assert.equal(careerTargetRole('mechanical-design'),'Mechanical Design Engineer');assert.equal(careerTargetRole('made-up'),null);assert.equal(careerForTarget('Backend Engineer').id,'backend-engineer');assert.equal(careerForTarget('Unknown'),null);
 assert.deepEqual(compareCareers(['software-engineer','data-engineer']).map(c=>c.id),['software-engineer','data-engineer']);for(const ids of [[],['software-engineer'],['software-engineer','software-engineer'],['software-engineer','unknown'],CAREER_CATALOG.slice(0,5).map(c=>c.id)])assert.deepEqual(compareCareers(ids),[]);
});
test('literal overlap does not conflate Java and JavaScript or claimed experience',()=>{
 const p={branch:'CSE',skills:['Java','JS','SQL','javascript']},projects=[{id:'p1',projectName:'Fictional project',techStack:['Java','Spring Boot']},{id:'p1',techStack:['JavaScript']},{id:'p2',description:'React'}];
 const front=careerOverlap('frontend-engineer',p,projects,['build-software']);assert.ok(front.skillMatches.includes('JavaScript'));assert.ok(!front.skillMatches.includes('Java'));assert.equal(front.projectMatches.length,0);assert.equal(front.branchMatch,true);
 const back=careerOverlap('backend-engineer',p,projects,['work-with-data']);assert.ok(back.skillMatches.includes('Java'));assert.equal(back.projectMatches.length,1);assert.ok(back.reasons.join(' ').includes('not verified'));
 const unknown=careerOverlap('mechanical-design',null,null,[]);assert.equal(unknown.branchMatch,null);assert.equal(unknown.skillsAvailable,false);assert.equal(unknown.projectsAvailable,false);assert.equal(unknown.skillMatches.length,0);assert.ok(unknown.reasons[0].includes('not enough'));
});
test('recommendations explicit preference and observed overlaps, no scores and broad fallback',()=>{
 const rows=careerSuggestions({branch:'Mechanical Engineering',skills:['CAD']},[],['work-with-electronics']);assert.ok(rows[0].overlap.preferenceMatches.includes('work-with-electronics'));assert.ok(rows.every(r=>r.reasons.length&&!Object.hasOwn(r,'score')));
 const neutral=careerSuggestions(null,null,[]);assert.equal(new Set(neutral.map(r=>r.career.discipline)).size,7);assert.ok(neutral.every(r=>r.reasons[0].includes('not enough')));
});
