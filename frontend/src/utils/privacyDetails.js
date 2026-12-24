// Only the explicitly entered optional details are submitted. A blank value
// clears the active profile field instead of retaining previously stored data.
export function optionalPrivateDetails(form){
 const optional=value=>typeof value==="string"?value.trim()||null:null;
 return {phoneNumber:optional(form.phoneNumber),studentId:optional(form.studentId)};
}
