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
