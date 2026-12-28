import {Link} from "react-router-dom";
import {Sparkles} from "lucide-react";
import {IS_HOSTED_BUILD} from "../../config/apiOrigin.js";
import {aiFeaturePath} from "../../utils/aiFeatureLinks.js";
export default function AiFeatureLink({feature,children,className="resume-review-button",disabled=false,onClick}){
 const path=aiFeaturePath(feature);
 if(!path||IS_HOSTED_BUILD)return null;
 return <Link className={className} to={path} aria-disabled={disabled||undefined} tabIndex={disabled?-1:undefined} onClick={e=>{if(disabled){e.preventDefault();return;}onClick?.(e);}} title="Optional guidance only. Review the requested data and approve before any external processing."><Sparkles size={15} aria-hidden="true"/>{children}</Link>;
}
