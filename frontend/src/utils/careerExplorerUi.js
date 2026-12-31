import {CAREER_CATALOG} from "./careerExplorerCatalog.js";
import {careerScenarios} from "./careerExplorer.js";
export const EXPLORER_STATUSES=Object.freeze({INTERESTED:"Interested",EXPLORING:"Exploring",SHORTLISTED:"Shortlisted",ALTERNATIVE:"Alternative option",NOT_PURSUING:"Not currently pursuing"});
const roleIds=new Set(CAREER_CATALOG.map(x=>x.id)),preferenceIds=new Set(careerScenarios.map(x=>x.id));
export const MAX_EXPLORER_ENTRIES=20;
export function explorerReflectionError(value){
 if(typeof value!=="string"||value.length>400)return "Use up to 400 characters.";
 if([...value].some(c=>{const n=c.codePointAt(0);return n<=9||n>=11&&n<=31||n>=127&&n<=159||/\p{Cf}/u.test(c)||n>=0xd800&&n<=0xdfff;}))return "Use ordinary text and line breaks, without control characters.";
 return "";
}
export function validExplorerEntry(row){return !!row&&roleIds.has(row.roleId)&&Object.hasOwn(EXPLORER_STATUSES,row.status)&&typeof row.activityTried==="boolean"&&!explorerReflectionError(row.reflection);}
export function validExplorerView(view){return !!view&&Number.isSafeInteger(view.revision)&&view.revision>=0&&Array.isArray(view.entries)&&view.entries.length<=MAX_EXPLORER_ENTRIES&&view.entries.every(validExplorerEntry)&&new Set(view.entries.map(x=>x.roleId)).size===view.entries.length&&Array.isArray(view.preferences)&&view.preferences.length<=preferenceIds.size&&view.preferences.every(x=>preferenceIds.has(x))&&new Set(view.preferences).size===view.preferences.length;}
export function explorerSavePayload(draft,expectedRevision){if(!validExplorerView({...draft,revision:expectedRevision}))return null;return {expectedRevision,entries:draft.entries.map(({roleId,status,activityTried,reflection})=>({roleId,status,activityTried,reflection:reflection.trim()})),preferences:[...draft.preferences]};}
export function explorerError(error){return ({400:"Check your selected careers, preferences and reflection length.",403:"Private saved exploration is unavailable in this environment.",404:"Your saved exploration is no longer available.",409:"Your exploration list changed elsewhere. Reload the current saved revision before saving.",413:"Your exploration list exceeds the allowed size.",503:"Private exploration records are currently unavailable."})[error?.response?.status??error]||"Your exploration list could not be loaded or saved. You can still browse careers.";}
export function changeCompareSelection(ids,id){if(!roleIds.has(id))return ids;return ids.includes(id)?ids.filter(x=>x!==id):ids.length<4?[...ids,id]:ids;}

// A roadmap star only changes the status of one existing catalogue entry. Never
// delete its reflection, activity, other roles, preferences or current goal.
export function toggleRoadmapShortlist(view,roleId){
 if(!validExplorerView(view)||!roleIds.has(roleId))return null;
 const existing=view.entries.find(e=>e.roleId===roleId);
 if(!existing&&view.entries.length>=MAX_EXPLORER_ENTRIES)return null;
 const status=existing?.status==="SHORTLISTED"?"INTERESTED":"SHORTLISTED";
 const entries=existing?view.entries.map(e=>e.roleId===roleId?{...e,status}:e):[...view.entries,{roleId,status,reflection:"",activityTried:false}];
 return {...view,entries};
}
