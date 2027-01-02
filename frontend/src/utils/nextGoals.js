export const nextGoals=Object.freeze([
 {id:"EXPLORE_CAREERS",label:"Explore careers",priority:"compare"},
 {id:"LEARN_SKILLS",label:"Learn skills",priority:"gap"},
 {id:"BUILD_PROJECTS",label:"Build projects",priority:"project"},
 {id:"FIND_INTERNSHIP",label:"Find an internship",priority:"opportunity"},
 {id:"PREPARE_PLACEMENTS",label:"Prepare for placements",priority:"prep"},
 {id:"HIGHER_STUDIES",label:"Higher studies",priority:"study"},
 {id:"NOT_SURE",label:"Not sure yet",priority:null}
]);
export function nextGoal(value){return nextGoals.find(g=>g.id===value)||null}
export function nextGoalLabel(value){return nextGoal(value)?.label||"Not specified"}

// Old profiles contained only the scalar. Inconsistent lists never override it.
export function profileGoals(profile){
 const primary=nextGoal(profile?.nextGoal)?.id;
 const list=profile?.nextGoals;
 if(Array.isArray(list)&&list.length<=6&&list.every(id=>nextGoal(id))&&new Set(list).size===list.length&&(!list.includes("NOT_SURE")||list.length===1)&&(list[0]||undefined)===primary)return [...list];
 return primary?[primary]:[];
}
export function toggleGoal(list,id){
 if(!nextGoal(id))return list;
 if(list.includes(id))return list.filter(item=>item!==id);
 return id==="NOT_SURE"?[id]:[...list.filter(item=>item!=="NOT_SURE"),id];
}
export function prioritizeGoal(list,id){
 return list.includes(id)?[id,...list.filter(item=>item!==id)]:list;
}
export function goalShortcut(id){
 return {EXPLORE_CAREERS:"/career-explorer",LEARN_SKILLS:"/resources",BUILD_PROJECTS:"/projects",FIND_INTERNSHIP:"/internships",PREPARE_PLACEMENTS:"/interview-prep",HIGHER_STUDIES:"/profile/edit"}[id]||null;
}
