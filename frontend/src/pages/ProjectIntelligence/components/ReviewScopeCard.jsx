import {reviewScope} from "../../../utils/reviewScope.js";

export default function ReviewScopeCard({snapshot}){
 const scope=reviewScope(snapshot);
 return <section className="rounded-2xl border border-[#ECEAF5] p-5 space-y-4" aria-labelledby="repository-scope-title">
  <div><h3 id="repository-scope-title" className="text-xl font-bold">Repository review scope</h3><p className="text-sm text-slate-600 mt-1">File counts describe what CareerOS could inspect, not how good your project is.</p></div>
  {!scope.known?<p role="status" className="text-sm text-slate-600">{scope.reason}</p>:<>
   <div className="grid sm:grid-cols-3 gap-3">
    {[["Regular repository files",scope.total],["Eligible source paths",scope.candidates],["Inspected unique source paths",scope.inspected]].map(([label,count])=>
     <div className="rounded-xl bg-[#F8F7FD] border border-[#ECEAF5] p-3" key={label}><p className="text-xs text-slate-600">{label}</p><strong className="text-xl">{count}</strong></div>)}
   </div>
   {scope.percent==null?<p className="text-sm">No eligible source paths; coverage percentage is not applicable.</p>:<div className="space-y-2">
     <p className="font-semibold">{scope.percent}% of eligible source paths inspected</p>
     <p className="text-xs text-slate-600">{scope.inspected} of {scope.candidates} eligible paths, counting duplicate content once. This is not project quality or readiness.</p>
     <progress className="w-full accent-[#7367F0]" max={scope.candidates} value={scope.inspected} aria-label="Eligible source path inspection coverage"/>
   </div>}
   {scope.wholePercent!=null&&<p className="text-xs text-slate-600">Compared with all regular repository files: {scope.wholePercent}% ({scope.inspected} of {scope.total}; includes non-source files and excluded content in the denominator).</p>}
   <div className="grid sm:grid-cols-2 gap-3 text-sm">
    <div><strong>{scope.implementation}</strong> implementation files reviewed · <strong>{scope.meaningfulImplementation}</strong> with recognized implementation/model/validation cues</div>
    <div><strong>{scope.tests}</strong> test files reviewed · <strong>{scope.meaningfulTests}</strong> with recognized test cues</div>
   </div>
   <details className="rounded-xl border border-[#ECEAF5] p-3">
    <summary className="font-bold cursor-pointer">Why some files are outside the inspected scope</summary>
    <div className="grid sm:grid-cols-2 gap-4 mt-3 text-sm">
     <div><h4 className="font-semibold">Not eligible for source inspection</h4><dl>{scope.outside.map(row=><div key={row.key} className="flex justify-between gap-3"><dt>{row.label}</dt><dd>{row.count}</dd></div>)}</dl></div>
     <div><h4 className="font-semibold">Eligible, but not independently inspected</h4><dl>{scope.skipped.map(row=><div key={row.key} className="flex justify-between gap-3"><dt>{row.label}</dt><dd>{row.count}</dd></div>)}</dl></div>
    </div><p className="text-xs text-slate-600 mt-3">Manifest and README checks are separate. Non-source files, vendor dependencies, excluded paths and duplicates are not weaknesses. Runtime was not executed.</p>
   </details>
  </>}
 </section>;
}
