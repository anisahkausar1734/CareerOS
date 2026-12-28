export function normalizeRepository(value){
 if(typeof value!=="string"||value.length>160)return null;
 const m=value.trim().match(/^https:\/\/github\.com\/([a-z0-9][a-z0-9-]{0,38})\/([a-z0-9_.-]{1,100})\/?$/i);
 if(!m||m[1].endsWith("-")||m[1].includes("--"))return null;
 const name=m[2].replace(/\.git$/i,"");if(!name||name==="."||name==="..")return null;
 return "https://github.com/"+m[1].toLowerCase()+"/"+name.toLowerCase();
}
export function reviewError(e){
 const code=e.response?.status;
 if(code===400)return "Use only the exact HTTPS URL of a public GitHub repository.";
 if(code===401)return "Please sign in again.";
 if(code===403)return "Session security check failed. Refresh and sign in again.";
 if(code===404)return "Public repository not found. Private repositories are not supported.";
 if(code===429)return "Shared GitHub rate limit reached. Try later or next UTC hour; no retry was sent.";
 if(code===503)return "The public evidence service is busy or the request budget is unavailable. Wait briefly and try again; your saved review was not changed.";
 if(e.code==="ECONNABORTED")return "The public evidence request took too long. Refresh your portfolio before requesting another review.";
 return "Public GitHub evidence is temporarily unavailable. No fabricated report was generated.";
}
