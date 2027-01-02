import {REFINEMENT_ROLE_TITLES} from "./refinementRoleSuggestions.js";
import {REFINEMENT_ORGANIZATION_NAMES} from "./refinementOrganizationSuggestions.js";
export const contextLabelKey=value=>typeof value==="string"?value.normalize("NFKC").trim().toLocaleLowerCase("en").replace(/\s+/gu," "):"";
const listed=(value,catalog)=>catalog.some(title=>{
 const name=contextLabelKey(title),key=contextLabelKey(value);
 const alias=title.match(/\(([A-Z0-9&.-]{2,12})\)$/)?.[1];
 return key===name||!!alias&&key===contextLabelKey(alias);
});
export function customContextLabels(role,organization){
 return {role:!!contextLabelKey(role)&&!listed(role,REFINEMENT_ROLE_TITLES),company:!!contextLabelKey(organization)&&!listed(organization,REFINEMENT_ORGANIZATION_NAMES)};
}
export function unclassifiedRequirementInfo(rows){
 const active=rows.filter(row=>!row.removed&&row.source?.trim());
 const unclassified=active.filter(row=>row.kind==="jd");
 return {count:unclassified.length,only:unclassified.length>0&&active.length===unclassified.length,
  // Exact scoped acknowledgement expires whenever the ignored lines change.
  stamp:JSON.stringify(unclassified.map(({id,source})=>[id,source]))};
}
