// Match the existing backend's supported range, including older saved years.
// A text input avoids browser number-spinner and wheel changes.
export function graduationYearText(value){return String(value??"").replace(/[^0-9]/g,"").slice(0,4);}
export function parseGraduationYear(value){
 const text=String(value??"").trim();
 if(!text)return {value:null,error:""};
 if(!/^[0-9]{4}$/.test(text)||Number(text)<1900||Number(text)>2100)return {value:null,error:"Enter a four-digit graduation year from 1900 to 2100, or leave it blank."};
 return {value:Number(text),error:""};
}
