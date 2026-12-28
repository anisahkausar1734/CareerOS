import {learningRows,selectedLearningTopic} from "./learningLibrary.js";
import {validRoadmap} from "./weeklyRoadmap.js";

export function roadmapLearningHub(plan,weeklyHours){
 if(!validRoadmap(plan)||plan.status!=="READY")return {status:"UNAVAILABLE",milestone:null,topic:null,options:[]};
 const milestone=plan.milestones.find(step=>step.completed===false);
 if(!milestone)return {status:"COMPLETE",milestone:null,topic:null,options:[]};
 if(weeklyHours===0)return {status:"PAUSED",milestone:null,topic:null,options:[]};
 const row=selectedLearningTopic(learningRows(null),milestone.title);
 return {status:"NEXT",milestone,topic:row?.topic||null,options:row?.options.slice(0,2)||[]};
}

// Linked reading only; no copying course content, account, tracking, or
// certification claim. External resources are general discipline starters,
// not individually tailored requirements or a reviewed complete role roadmap.
const starterResources={
 electrical:{title:"MIT OpenCourseWare · Circuits and Electronics",url:"https://ocw.mit.edu/courses/6-002-circuits-and-electronics-spring-2007/video_galleries/video-lectures/",focus:"Watch an introductory circuit-analysis lecture and sketch a fictional low-voltage circuit on paper. Review basic electricity and mathematics first.",access:"Free lecture material; no enrollment, credit or certificate. No physical lab equipment needed for this starter."},
 mechanical:{title:"Engineering Statics · Open and Interactive",url:"https://engineeringstatics.org/",focus:"Review vectors and forces, then try a paper free-body diagram of a simple object.",access:"Free web textbook or PDF for private study. No certificate."},
 civil:{title:"Engineering Statics · Open and Interactive",url:"https://engineeringstatics.org/",focus:"Review equilibrium and moments; sketch a fictional beam and its support reactions on paper, not a real structure design.",access:"Free web textbook or PDF for private study. No certificate."},
 chemical:{title:"OpenStax · Chemistry 2e",url:"https://openstax.org/books/chemistry-2e/pages/preface",focus:"Review measurement, units and conservation concepts using the book's worked examples. No physical chemical experiment needed.",access:"Free online text and PDF; print editions cost money. No certificate."},
 biotech:{title:"OpenStax · Biology 2e",url:"https://openstax.org/books/biology-2e/pages/preface",focus:"Read introductory scientific method and cell or molecular biology material; summarize one concept in your own words.",access:"Free online text and PDF; print editions cost money. No certificate."}
};
export function disciplineStarterResource(discipline){
 return typeof discipline==="string"&&Object.hasOwn(starterResources,discipline)?starterResources[discipline]:null;
}
