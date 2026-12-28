// A feature link carries only an allowlisted feature enum. It never transfers
// a private record, starts a model call, or bypasses the exact data preview.
import {AI_FEATURES} from "./centralAiUi.js";
export function aiFeaturePath(feature){
 return AI_FEATURES.includes(feature)?"/copilot?tab=guidance&aiFeature="+feature:null;
}
