// The backend/planner still accepts exact integer minutes, 0–2400.
// Use decimal hours that resolve to whole minutes, or H:MM for every exact minute.
export const WEEKLY_PLANNING_HOURS_ERROR="Enter 0–40 hours per week in whole-minute increments (e.g. 1.5 or 1:20).";
const invalid=()=>({minutes:undefined,error:WEEKLY_PLANNING_HOURS_ERROR});
export function parseWeeklyPlanningHours(value){
 if(typeof value!=="string")return invalid();
 const raw=value.trim();
 if(!raw)return {minutes:undefined,error:""};
 const clock=raw.match(/^(\d{1,2}):([0-5]\d)$/);
 let minutes;
 if(clock)minutes=Number(clock[1])*60+Number(clock[2]);
 else{
  // Exact rational conversion avoids float rounding (e.g. 0.01 hour is 0.6 min).
  if(!/^(?:\d{1,2}(?:\.\d{0,6})?|\.\d{1,6})$/.test(raw))return invalid();
  const [whole,fraction=""]=raw.split(".");
  const scale=10**fraction.length,numerator=(Number(whole||"0")*scale+Number(fraction||"0"))*60;
  if(numerator%scale!==0)return invalid();
  minutes=numerator/scale;
 }
 return Number.isInteger(minutes)&&minutes>=0&&minutes<=2400?{minutes,error:""}:invalid();
}
