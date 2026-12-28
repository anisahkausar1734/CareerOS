import {CAREER_CATALOG} from './careerExplorerCatalog.js';
export {CAREER_CATALOG};
const arr=v=>Array.isArray(v)?v:[];
const clean=v=>typeof v==='string'?v.normalize('NFKC').trim().replace(/\s+/g,' '):'';
const key=v=>clean(v).toLowerCase();
const byId=new Map(CAREER_CATALOG.map(c=>[c.id,c]));
export const careerDisciplines=Object.freeze([
 ['computing','Computer Science & IT'],['electrical','Electrical & Electronics'],['mechanical','Mechanical & Robotics'],['civil','Civil & Environment'],['chemical','Chemical & Process'],['biotech','Biotechnology & Biomedical'],['interdisciplinary','Interdisciplinary & Research']
].map(([id,label])=>Object.freeze({id,label})));
export const careerScenarios=Object.freeze([
 ['build-software','Build applications or solve problems with code'],['work-with-data','Find patterns and make sense of data'],['design-physical','Sketch, design or compare physical systems'],['work-with-electronics','Explore electronics, logic and hardware'],['investigate-research','Investigate questions and evaluate evidence'],['improve-processes','Improve reliability, quality or workflows'],['plan-products','Plan products and coordinate decisions'],['communicate-ideas','Explain complex ideas clearly'],['environment-sustainability','Study resource use and sustainability']
].map(([id,label])=>Object.freeze({id,label})));
const scenarioMap=new Map(careerScenarios.map(x=>[x.id,x.label]));
export const careerById=id=>byId.get(id)||null;
export const careerTargetRole=id=>{const c=careerById(id);return c?c.supportedRole||c.title:null;};
const branchAliases={
 computing:['cse','cs','it','computer science','computer science and engineering','computer science & engineering','information technology','computer engineering','artificial intelligence','ai and data science'],
 electrical:['eee','ece','ee','electrical','electrical engineering','electrical and electronics engineering','electrical & electronics engineering','electronics','electronics engineering','electronics and communication engineering','electronics & communication engineering'],
 mechanical:['me','mechanical','mechanical engineering','mechatronics','mechatronics engineering','robotics','robotics engineering'],
 civil:['ce','civil','civil engineering','environmental engineering'],
 chemical:['chemical','chemical engineering','process engineering'],
 biotech:['biotechnology','biotechnology engineering','biomedical','biomedical engineering','bioengineering','biotech'],
 interdisciplinary:['aerospace','aerospace engineering','materials science','materials engineering','industrial engineering']
};
export function careerBranchDiscipline(branch){
 const normalized=key(branch).replace(/[.]/g,'');return Object.keys(branchAliases).find(d=>branchAliases[d].includes(normalized))||null;
}
export function filterCareers({discipline='all',query='',scenario='all',branch=null,branchMode='all',savedIds=null}={}){
 const term=key(query).slice(0,200),mapped=careerBranchDiscipline(branch);
 return CAREER_CATALOG.filter(c=>{
  if(discipline!=='all'&&discipline!==''&&c.discipline!==discipline)return false;
  if(scenario!=='all'&&scenario!==''&&!c.scenarios.includes(scenario))return false;
  if(branchMode==='within'&&(!mapped||c.discipline!==mapped))return false;
  if(branchMode==='beyond'&&(!mapped||c.discipline===mapped))return false;
  if(Array.isArray(savedIds)&&!savedIds.includes(c.id))return false;
  if(!term)return true;
  const domain=careerDisciplines.find(d=>d.id===c.discipline)?.label||'';
  return [c.title,c.description,domain,...c.skills,...c.tools,...c.knowledge,...c.activities].some(v=>key(v).includes(term));
 });
}
const aliases={js:'javascript',ts:'typescript',cpp:'c++',csharp:'c#','react.js':'react',reactjs:'react','nodejs':'node.js','springboot':'spring boot','rest api':'rest apis','restful api':'rest apis','restful apis':'rest apis','scikit learn':'scikit-learn','powerbi':'power bi'};
const skillKey=v=>{const k=key(v);return Object.hasOwn(aliases,k)?aliases[k]:k;};
function labelsMatch(c,values){
 const supplied=new Set(arr(values).filter(v=>typeof v==='string'&&v.length<=80).map(skillKey).filter(Boolean));
 return [...new Map([...c.skills,...c.tools].filter(label=>supplied.has(skillKey(label))).map(label=>[skillKey(label),label])).values()];
}
export function careerOverlap(role,profile=null,projects=null,preferences=[]){
 const c=typeof role==='string'?careerById(role):careerById(role?.id);
 if(!c)return null;
 const skillsAvailable=Array.isArray(profile?.skills),projectsAvailable=Array.isArray(projects);
 const skillMatches=skillsAvailable?labelsMatch(c,profile.skills):[];
 const projectMatches=[],seen=new Set();
 if(projectsAvailable)for(const project of projects.slice(0,100)){
  if(!project||typeof project.id!=='string'||seen.has(project.id)||!Array.isArray(project.techStack))continue;
  seen.add(project.id);const labels=labelsMatch(c,project.techStack);if(labels.length)projectMatches.push({id:project.id,title:clean(project.projectName??project.name).slice(0,150)||'Private project',labels});
 }
 const selected=new Set(arr(preferences).filter(p=>scenarioMap.has(p))),preferenceMatches=c.scenarios.filter(p=>selected.has(p));
 const explicitBranch=careerBranchDiscipline(profile?.branch),branchMatch=explicitBranch?c.discipline===explicitBranch:null;
 const reasons=[];
 if(preferenceMatches.length)reasons.push('Matches selected activities: '+preferenceMatches.map(p=>scenarioMap.get(p)).join('; ')+'.');
 if(skillMatches.length)reasons.push('Overlaps with recorded skill/tool labels: '+skillMatches.join(', ')+'. These are self-reported, not assessed ability.');
 if(projectMatches.length)reasons.push(projectMatches.length+' saved project record'+(projectMatches.length===1?' has':'s have')+' overlapping technology labels; contribution and quality are not verified.');
 if(branchMatch)reasons.push('Related to your recorded engineering discipline; other paths remain possible.');
 if(!reasons.length)reasons.push('An option to explore; there is not enough recorded matching context to infer personal alignment.');
 return {skillMatches,skillsAvailable,projectMatches,projectsAvailable,preferenceMatches,branchMatch,reasons};
}
export function compareCareers(ids){
 if(!Array.isArray(ids)||ids.length<2||ids.length>4||new Set(ids).size!==ids.length||ids.some(id=>!byId.has(id)))return [];
 return ids.map(careerById);
}
export function careerSuggestions(profile=null,projects=null,preferences=[]){
 const rows=CAREER_CATALOG.map(career=>({career,overlap:careerOverlap(career,profile,projects,preferences)}));
 const included=rows.filter(({overlap:o})=>o.preferenceMatches.length||o.skillMatches.length||o.projectMatches.length||o.branchMatch===true);
 // Categories, not percentages: explicit activity choices first, then observed
 // matching labels, then same-discipline alternatives. Stable catalog order.
 if(included.length)return included.sort((a,b)=>Number(!!b.overlap.preferenceMatches.length)-Number(!!a.overlap.preferenceMatches.length)||Number(!!b.overlap.skillMatches.length||!!b.overlap.projectMatches.length)-Number(!!a.overlap.skillMatches.length||!!a.overlap.projectMatches.length)||Number(b.overlap.branchMatch===true)-Number(a.overlap.branchMatch===true)).slice(0,8).map(row=>({...row,reasons:row.overlap.reasons}));
 // No evidence: deliberately vary disciplines, never call these a personal fit.
 const seen=new Set();return rows.filter(r=>!seen.has(r.career.discipline)&&seen.add(r.career.discipline)).map(row=>({...row,reasons:row.overlap.reasons}));
}
export function careerForTarget(value){
 const target=key(value);if(!target)return null;
 return CAREER_CATALOG.find(c=>[c.title,c.supportedRole].filter(Boolean).some(label=>key(label)===target))||null;
}
