// Missing signup names are represented by the canonical account fallback "Student".
// Keep that authentication fallback intact; require a deliberate display name
// when creating the first private profile. Actual saved profile data is loaded separately.
export function initialStudentPlanName(accountName,edit=false){
 const name=typeof accountName==="string"?accountName:"";
 return !edit&&name.trim()==="Student"?"":name;
}
