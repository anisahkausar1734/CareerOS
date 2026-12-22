import Sidebar from "../Sidebar";
import Topbar from "../Topbar";
export const panel="rounded-3xl bg-white border border-[#ECEAF5] p-6 shadow-sm";
export const field="w-full bg-white border border-[#E4E0F5] rounded-xl px-3 py-2";
export const primary="px-4 py-3 rounded-xl bg-[#7367F0] text-white font-semibold disabled:opacity-50";
export const secondary="px-4 py-2 rounded-xl border border-[#E4E0F5] font-semibold text-[#6B5CF6] disabled:opacity-50";
export function RecordLayout({title,eyebrow,description,children}) {
  return <><Sidebar/><main className="md:ml-72 min-h-screen bg-[#F5F3F8] text-slate-900"><Topbar/><div className="max-w-7xl mx-auto p-4 md:p-8 space-y-6"><section className="p-8 rounded-3xl bg-gradient-to-r from-[#7367F0] to-[#9D8DFF] text-white"><p className="uppercase tracking-widest text-xs opacity-90">{eyebrow}</p><h1 className="text-3xl md:text-4xl font-bold mt-2">{title}</h1><p className="mt-3 opacity-90 max-w-3xl">{description}</p></section>{children}</div></main></>;
}
export function RecordStats({items}){return <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">{items.map(([label,value])=><section className={panel} key={label}><p className="text-sm text-slate-600">{label}</p><p className="font-bold text-3xl mt-2">{value}</p></section>)}</div>;}
export function RecordNotice({text,error=false}){return text?<p role={error?"alert":"status"} className={"p-4 rounded-xl "+(error?"bg-red-50 text-red-800":"bg-violet-50 text-violet-900")}>{text}</p>:null;}
export function RecordField({label,children}){return <label className="grid gap-2 text-sm font-semibold">{label}{children}</label>;}
