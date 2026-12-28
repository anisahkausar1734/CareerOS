/** Group existing observations, never manufacture a grade or infer an activity. */
export const REVIEW_GROUPS=Object.freeze([
 {id:"education",title:"Education",ids:["education","degree","institution","graduation","education_dates","academic_results","coursework","identity-manual"]},
 {id:"skills",title:"Skills & contribution",ids:["skills","action_wording","contribution-manual"]},
 {id:"projects",title:"Projects & portfolio",ids:["projects","portfolio"]},
 {id:"experience",title:"Experience & activities",ids:["experience","internships","part_time_work","activities","volunteering","leadership"]},
 {id:"research",title:"Research & achievements",ids:["research","lab","thesis","publications","presentations","achievements","competitions","certifications","result_wording"]},
 {id:"contact",title:"Contact & other details",ids:["email","phone","link","languages","references"]},
 {id:"readability",title:"Readability & manual checks",ids:["usable_text","repeated_lines","layout","ats","clarity-manual","eligibility-manual"]}
]);
const OPTIONAL=new Set(["projects","result_wording","phone","link","academic_results","coursework","portfolio","experience","internships","part_time_work","activities","volunteering","leadership","research","lab","thesis","publications","presentations","achievements","competitions","certifications","languages","references"]);
const MANUAL=new Set(["layout","ats","identity-manual","contribution-manual","clarity-manual","eligibility-manual"]);
export function presentationStatus(check){
 if(!check||check.status==="NOT_ASSESSED")return MANUAL.has(check?.id)?"Check manually":"Not assessed";
 if(check.id==="repeated_lines")return check.status==="OBSERVED"?"Review repeated wording":"No repeat cue detected";
 if(check.status==="OBSERVED")return "Found";
 if(OPTIONAL.has(check.id))return "Optional · Not detected";
 return "Needs evidence";
}
export function presentationGroups(view){
 const checks=Array.isArray(view?.checks)?view.checks:[],byId=new Map(checks.map(c=>[c.id,c]));
 const groups=REVIEW_GROUPS.map(group=>({...group,checks:group.ids.map(i=>byId.get(i)).filter(Boolean)}));
 const known=new Set(REVIEW_GROUPS.flatMap(x=>x.ids)),other=checks.filter(c=>!known.has(c.id));
 if(other.length)groups.push({id:"other",title:"Other checks",ids:other.map(c=>c.id),checks:other});
 return groups.filter(g=>g.checks.length).map(g=>({...g,
  found:g.checks.filter(c=>presentationStatus(c)==="Found").length,
  label:g.checks.some(c=>presentationStatus(c)==="Found")?"Text cues found":g.checks.some(c=>presentationStatus(c)==="Needs evidence")?"Review evidence":g.checks.every(c=>presentationStatus(c)==="Optional · Not detected")?"Optional": "Check details"
 }));
}
export function presentationGlance(view){
 const checks=Array.isArray(view?.checks)?view.checks:[],ids=["education","skills","projects","experience","internships","research","achievements","certifications"];
 return ids.map(id=>checks.find(c=>c.id===id&&c.status==="OBSERVED")).filter(Boolean).map(c=>c.label);
}
