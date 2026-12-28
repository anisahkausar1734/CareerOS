import {textError} from "./inputValidation.js";
export const emptyOrganization=()=>({tags:[],pinned:false,reminderLeadDays:null});
export const organizationKeys=["tags","pinned","reminderLeadDays"];
export const tagKey=value=>typeof value==="string"?value.trim().toLowerCase():"";
export function tagAdditionError(tags,value){
 const s=typeof value==="string"?value.trim():"";
 if(textError(value,{label:"Tag",required:true,max:40})||/[\p{Cf}\p{Cs}]/u.test(value??""))return "Enter a nonblank tag of at most 40 characters without control characters.";
 if(!Array.isArray(tags)||tags.length>=10)return "Use at most 10 tags.";
 return tags.some(t=>tagKey(t)===tagKey(s))?"This tag is already present.":"";
}
export function organizationErrors(form){
 const tags=form.tags??[],valid=Array.isArray(tags)&&tags.length<=10&&tags.every(t=>typeof t==="string"&&t.trim()===t&&t.length&&t.length<=40&&!textError(t,{label:"Tag",required:true,max:40})&&!/[\p{Cf}\p{Cs}]/u.test(t))&&new Set(tags.map(tagKey)).size===tags.length;
 return {tags:valid?"":"Use at most 10 unique, nonblank tags of 40 characters each.",pinned:typeof form.pinned==="boolean"?"":"Choose whether the application is pinned.",reminderLeadDays:form.reminderLeadDays==null||Number.isInteger(form.reminderLeadDays)&&form.reminderLeadDays>=0&&form.reminderLeadDays<=30?"":"Enter whole days from 0 to 30, or leave blank."};
}
export function organizationPayload(form,row){
 const defaults=emptyOrganization(),out={};
 for(const key of organizationKeys){const value=form[key]??defaults[key],old=row?.[key]??defaults[key];if(JSON.stringify(value)!==JSON.stringify(old))out[key]=value;}
 return out;
}
export function visibleSelectedRows(ids,visible){
 if(!Array.isArray(ids)||!Array.isArray(visible))return [];
 const selected=new Set(ids),seen=new Set();
 return visible.filter(row=>row&&typeof row.id==="string"&&selected.has(row.id)&&!seen.has(row.id)&&seen.add(row.id));
}
export function archiveSelection(ids,visible,archive){
 return visibleSelectedRows(ids,visible).filter(row=>Boolean(row.archived)!==archive);
}
