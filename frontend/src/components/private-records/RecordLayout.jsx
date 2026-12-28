import {PageHeader} from "../PageLayout.jsx";
import {FolderGit2} from "lucide-react";
import {cloneElement,isValidElement,useId} from "react";
export const panel="career-panel rounded-3xl bg-white border border-[#ECEAF5] p-6 shadow-sm";
export const field="w-full bg-white border border-[#E4E0F5] rounded-xl px-3 py-2";
export const primary="px-4 py-3 rounded-xl bg-[#7367F0] text-white font-semibold disabled:opacity-50";
export const secondary="px-4 py-2 rounded-xl border border-[#E4E0F5] font-semibold text-[#6B5CF6] disabled:opacity-50";
export function RecordLayout({title,description,icon=FolderGit2,actions,children}) {
  return <main className="career-workspace min-h-screen"><div className="career-content career-feature-content space-y-6"><PageHeader icon={icon} title={title} description={description} actions={actions}/>{children}</div></main>;
}
export function RecordStats({items}){return <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">{items.map(([label,value])=><section className={panel} key={label}><p className="text-sm text-slate-600">{label}</p><p className="font-bold text-3xl mt-2">{value}</p></section>)}</div>;}
export function RecordNotice({text,error=false}){return text?<p role={error?"alert":"status"} className={"p-4 rounded-xl "+(error?"bg-red-50 text-red-800":"bg-violet-50 text-violet-900")}>{text}</p>:null;}
export function RecordField({label,children,error="",help=""}){
 const id=useId(),description=[help?id+"-help":null,error?id+"-error":null].filter(Boolean).join(" ");
 return <label className="grid gap-2 text-sm font-semibold"><span id={id+"-label"}>{label}</span>{isValidElement(children)?cloneElement(children,{"aria-labelledby":id+"-label","aria-invalid":error?true:undefined,"aria-describedby":description||children.props["aria-describedby"]}):children}{help&&<span id={id+"-help"} className="text-xs font-normal text-slate-600">{help}</span>}{error&&<span id={id+"-error"} className="text-sm font-normal text-red-700">{error}</span>}</label>;
}
