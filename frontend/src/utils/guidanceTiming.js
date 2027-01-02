// Academic year and expected graduation year are student-declared. Never infer
// an exact date, programme length, admission deadline, or time-to-employability.
const yearFocus={
 "1st Year":"In your first year, prioritise exploration, foundations and small practice tasks. There is no need to rush into a final role.",
 "2nd Year":"In your second year, focus on core skills and one manageable project that demonstrates what you practise.",
 "3rd Year":"In your third year, combine skill-building with documented projects, resume evidence and exploring internships.",
 "4th Year":"In your final year, prioritise actionable evidence, application preparation and interview practice alongside your current learning.",
 "Unknown":"Your academic year is not specified. Start at your own pace with the priority you selected."
};
export function guidanceTiming(profile,calendarYear=new Date().getFullYear()){
 if(!profile)return null;
 const year=Object.hasOwn(yearFocus,profile.currentYear)?profile.currentYear:"Unknown";
 const reason=yearFocus[year];
 const expected=Number.isInteger(profile.graduationYear)&&profile.graduationYear>=1900&&profile.graduationYear<=2100?profile.graduationYear:null;
 let graduation="No expected graduation year recorded; an exact time remaining is not assumed.";
 if(expected!==null){
   const difference=expected-calendarYear;
   if(difference<0)graduation="Your recorded graduation year ("+expected+") has passed. Check your profile; no time-left estimate is assumed.";
   else if(difference>8||(/\bb\.?\s*tech\b|\bb\.?\s*e\.?\b/i.test(profile.degree||"")&&((year==="1st Year"&&difference===0)||(year==="4th Year"&&difference>2))))graduation="Your recorded academic year and expected graduation year ("+expected+") may need checking. Update if needed; no countdown is assumed.";
   else if(difference===0)graduation="Your expected graduation is in this calendar year ("+expected+"). The month and exact time remaining are not recorded.";
   else graduation="Your expected graduation year is "+expected+" — "+difference+" calendar year"+(difference===1?"":"s")+" after "+calendarYear+". The month and exact time remaining are not recorded.";
 }
 const availability=profile.weeklyHours===0?"You have recorded zero study hours this week; these are optional ideas, not a schedule.":Number.isInteger(profile.weeklyHours)&&profile.weeklyHours>0&&profile.weeklyHours<=40?"Suggestions respect your recorded "+profile.weeklyHours+" hours per week.":"Weekly time is unspecified, so use these suggestions at your own pace.";
 return {reason,graduation,availability};
}
