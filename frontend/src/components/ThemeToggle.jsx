import {useSyncExternalStore} from "react";
import {Moon,Sun} from "lucide-react";
import {getTheme,subscribeTheme,setTheme} from "../utils/themePreference.js";
export default function ThemeToggle({standalone=false}){
 const dark=useSyncExternalStore(subscribeTheme,getTheme,getTheme)==="dark";
 return <button type="button" className={"career-theme-toggle"+(standalone?" career-theme-standalone":"")} aria-label="Dark mode" aria-pressed={dark} title={dark?"Switch to light mode":"Switch to dark mode"} onClick={()=>setTheme(dark?"light":"dark")}>{dark?<Sun size={18} aria-hidden="true"/>:<Moon size={18} aria-hidden="true"/>}<span className="sr-only">{dark?"Dark mode enabled":"Dark mode disabled"}</span></button>;
}
