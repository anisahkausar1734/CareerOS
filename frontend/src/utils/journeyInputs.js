// Match reviewed backend field limits without excluding ordinary Unicode names,
// punctuation, code syntax, or pasted line breaks in multiline fields.
export const ROLE_INPUT_LIMIT=100;
export const QUESTION_INPUT_LIMIT=500;
export const PDF_LIMIT=2*1024*1024;
// Keep normal line breaks and tabs only for multiline text.
export function containsControl(value,multiline=false){
 for(const char of String(value??"")){
  const code=char.codePointAt(0);
  if((code<=31||code>=127&&code<=159)&&(!multiline||![9,10,13].includes(code)))return true;
 }
 return false;
}
export function journeyTextError(value,{label="Text",max,required=false,multiline=false,meaningful=false}={}){
 if(typeof value!=="string")return label+" must be text.";
 if(value.length>max)return label+" can contain up to "+max+" characters.";
 if(containsControl(value,multiline))return label+" contains unsupported control characters.";
 if(required&&!value.trim())return "Enter "+label.toLowerCase()+".";
 if(meaningful&&value.trim()&&!/[\p{L}\p{Nd}]/u.test(value))return label+" must contain at least one letter or digit.";
 return "";
}
export const roleInputError=value=>journeyTextError(value,{label:"A target role",max:ROLE_INPUT_LIMIT,required:true});
export const questionInputError=value=>journeyTextError(value,{label:"A career question",max:QUESTION_INPUT_LIMIT,required:true,multiline:true});
export function pdfSelectionError(file){
 if(!file||!Number.isInteger(file.size)||file.size<=0)return "Choose a nonempty PDF.";
 if(file.size>PDF_LIMIT)return "Choose a PDF no larger than 2 MB.";
 if(typeof file.type!=="string"||file.type.toLowerCase()!=="application/pdf")return "Choose a PDF file (application/pdf).";
 return "";
}
export async function pdfHeaderError(file){
 const invalid=pdfSelectionError(file);if(invalid)return invalid;
 try{
  const signature=new Uint8Array(await file.slice(0,5).arrayBuffer());
  return signature.length===5&&signature.every((byte,i)=>byte===[37,80,68,70,45][i])?"":"This file does not have a PDF header. Choose a genuine PDF.";
 }catch{return "Could not read the selected file. Choose it again.";}
}
