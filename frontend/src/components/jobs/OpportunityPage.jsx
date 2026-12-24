import { useEffect, useRef, useState } from "react";
import axios from "axios";
import {Link} from "react-router-dom";
import { API_ORIGIN, IS_HOSTED_BUILD } from "../../config/apiOrigin.js";
import "../../services/session.js";
import JobCard from "./JobCard";
import JobSkeleton from "./JobSkeleton";
import { opportunityError, opportunityTime } from "./opportunityUtils.js";

const emptyFilters = { role: "", city: "India", workMode: "", employmentType: "", experience: "", dreamCompany: "" };
export default function OpportunityPage({ internship = false }) {
  const noun = internship ? "internships" : "jobs";
  const [context, setContext] = useState(null);
  const [contextError, setContextError] = useState("");
  const [filters, setFilters] = useState(emptyFilters);
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const pending = useRef(false);
  const change=(key,value)=>{if(pending.current)return;setResult(null);setError("");setFilters(prev=>({...prev,[key]:value}))};

  useEffect(() => {
    let active = true;
    axios.get(`${API_ORIGIN}/api/opportunities/context`).then(({data}) => {
      if (!active) return;
      setContext(data);
      setFilters(prev => ({ ...prev, role: data.suggestedRole }));
    }).catch(e => { if (active) setContextError(opportunityError(e)); });
    return () => { active = false; };
  }, []);

  async function search(event) {
    event.preventDefault();
    if (IS_HOSTED_BUILD || !context?.configured || pending.current || !filters.role) return;
    pending.current = true;
    setLoading(true); setResult(null); setError("");
    try {
      const payload = {
        role: filters.role, city: filters.city, workMode: filters.workMode,
        employmentType: internship ? "INTERN" : filters.employmentType,
        experience: filters.experience, dreamCompany: filters.dreamCompany
      };
      const {data} = await axios.post(`${API_ORIGIN}/api/${noun}/search`,payload);
      if (!Array.isArray(data?.jobs)) throw new Error("Invalid search response");
      setResult(data);
    } catch (e) { setError(opportunityError(e)); }
    finally { setLoading(false); pending.current = false; }
  }

  return <div className="career-page-layout flex bg-slate-100 min-h-screen">

    <main className="career-workspace career-workspace-inset ml-72 flex-1 p-6 md:p-8 min-w-0">
      <div className="max-w-7xl mx-auto">
        <section className="career-hero bg-gradient-to-r from-[#7367F0] to-[#9D8DFF] text-white rounded-3xl p-8 mb-6">
          <p className="uppercase tracking-wider text-white/80 text-sm font-medium mb-2">Opportunity Intelligence</p>
          <h1 className="text-4xl font-bold mb-3">{internship ? "🎓 Internship Opportunities" : "💼 Real Job Recommendations"}</h1>
          <p className="text-white/90 max-w-3xl">Explore recent {noun} in India by role, location and work preference. CareerOS arranges returned listings locally using explicit title keywords from your career goal and declared skills. Always review the original posting.</p>
          <div className="flex flex-wrap gap-3 mt-5">
            {["Role and location search","Original listing links","Free-plan safeguards","Local keyword relevance"].map(t=><span key={t} className="bg-white/20 px-4 py-2 rounded-xl text-sm">{t}</span>)}
          </div>
        </section>

        {contextError && <p role="alert" className="rounded-xl bg-red-50 text-red-800 p-4 mb-4">{contextError} Reload this page or sign in again.</p>}
        {!context && !contextError && <p className="bg-white rounded-xl p-4 mb-4" role="status">Checking search configuration…</p>}
        {context && <section className="career-panel bg-white rounded-2xl shadow p-6 mb-6">
          <h2 className="text-xl font-bold mb-4">Career Snapshot</h2>
          <div className="grid md:grid-cols-3 gap-4">
            <div className="bg-blue-50 p-4 rounded-xl"><p className="text-sm text-gray-600">{context.recognizedRole ? "Suggested role from your profile" : "Generic starting role"}</p><p className="font-bold mt-1">{context.suggestedRole}</p></div>
            <div className="bg-purple-50 p-4 rounded-xl"><p className="text-sm text-gray-600">Declared skills</p><p className="font-bold mt-1">{context.declaredSkillCount}</p></div>
            <div className="bg-green-50 p-4 rounded-xl"><p className="text-sm text-gray-600">Live provider</p><p className="font-bold mt-1">{IS_HOSTED_BUILD?"Disabled in pilot":context.configured ? "Configured (not yet checked)" : "Not configured"}</p></div>
          </div>
          {!context.hasProfile && <p className="mt-3 text-sm text-gray-600">Complete your student profile for local keyword ordering. You can still choose a generic search role.</p>}
          <p className="mt-3 text-sm text-slate-600">When enabled, a submitted search sends the chosen catalog role, location and selected work-mode, employment and experience filters to JSearch (OpenWeb Ninja); the provider may record the query. Preferred company filtering stays within CareerOS. Your account, email, student ID, résumé and declared skills are not sent to this search provider. Opening an original listing in another tab leaves CareerOS and that site applies its own privacy practices.</p>
        </section>}

        {(IS_HOSTED_BUILD||context&&!context.configured) && <section role="status" className="rounded-2xl border border-amber-300 bg-amber-50 text-amber-900 p-5 mb-6">
          <h2 className="font-bold">{IS_HOSTED_BUILD?"Live search disabled in this pilot":"Live search setup required"}</h2>
          {IS_HOSTED_BUILD?<p className="mt-2">Outbound opportunity requests are intentionally disabled. You can still track fictional opportunities manually or compare role requirements.</p>:<p className="mt-2">This app has no active search credential. Filters and role suggestions are available, but real listings require an administrator to confirm a free, hard-limit JSearch plan and configure its key on the backend. No sample vacancies or fabricated matches will be shown.</p>}<div className="flex flex-wrap gap-4 mt-3"><Link className="font-semibold underline" to="/application-tracker">Open application tracker</Link><Link className="font-semibold underline" to="/internship-analyzer">Review role requirements</Link></div>
        </section>}

        {context && <form onSubmit={search} className="career-panel bg-white/90 backdrop-blur-md rounded-[32px] shadow-xl border border-slate-200 p-8 mb-6">
          <h2 className="text-xl font-bold mb-4">Find Your Next Opportunity</h2><fieldset disabled={loading||IS_HOSTED_BUILD} className="min-w-0">
          <div className="flex flex-wrap gap-2 mb-5">
            {Array.from(new Set([context.suggestedRole,"Software Engineer","AI/ML Engineer","Backend Engineer","Frontend Engineer","Data Scientist"])).filter(role => context.roles.includes(role)).map(role=><button type="button" key={role} onClick={()=>change("role",role)} className={`px-3 py-2 rounded-full text-sm font-medium ${filters.role===role?"bg-indigo-600 text-white":"bg-blue-100 text-blue-700"}`}>{role}</button>)}
          </div>
          <div className="grid md:grid-cols-2 gap-4">
            <label className="grid gap-1 text-sm font-medium">Role<select required value={filters.role} onChange={e=>change("role",e.target.value)} className="border p-3 rounded-lg bg-white"><option value="">Choose a role</option>{context.roles.map(x=><option key={x}>{x}</option>)}</select></label>
            <label className="grid gap-1 text-sm font-medium">Location in India<select value={filters.city} onChange={e=>change("city",e.target.value)} className="border p-3 rounded-lg bg-white">{context.cities.map(x=><option key={x}>{x}</option>)}</select></label>
            <label className="grid gap-1 text-sm font-medium">Work mode<select value={filters.workMode} onChange={e=>change("workMode",e.target.value)} className="border p-3 rounded-lg bg-white"><option value="">Any work mode</option><option>Remote</option><option>Hybrid</option><option>Onsite</option></select></label>
            {!internship && <label className="grid gap-1 text-sm font-medium">Employment type<select value={filters.employmentType} onChange={e=>change("employmentType",e.target.value)} className="border p-3 rounded-lg bg-white"><option value="">Any employment type</option><option value="PARTTIME">Part-time</option><option value="FULLTIME">Full-time</option><option value="CONTRACTOR">Contract</option></select></label>}
            {internship && <div className="p-3 rounded-lg bg-indigo-50 text-indigo-800 flex items-center">Internship listings only</div>}
            <label className="grid gap-1 text-sm font-medium">Experience (approximate provider filter)<select value={filters.experience} onChange={e=>change("experience",e.target.value)} className="border p-3 rounded-lg bg-white"><option value="">Any experience</option><option value="Fresher">No experience</option><option value="1-3 Years">Under 3 years</option><option value="3-5 Years">More than 3 years</option></select></label>
            <label className="grid gap-1 text-sm font-medium">Preferred company (local filter)<input maxLength={80} value={filters.dreamCompany} onChange={e=>change("dreamCompany",e.target.value)} className="border p-3 rounded-lg" placeholder="Optional employer name"/></label>
          </div>
          <p className="text-sm text-slate-600 mt-4">Up to 10 results from a single page, posted within the past month. Specific city and remote/hybrid/onsite filters require matching provider metadata, so some real listings may be excluded. Employer filter only narrows the returned page.</p>
          <p className="text-sm text-slate-600 mt-2">Shared free allowance: at most {context.dailyAttemptCap} external attempts per UTC day; provider hard cap {context.providerMonthlyCap}/month. Identical searches may reuse a 12-hour cache. Neither opening this page nor changing a filter uses a credit.</p>
          </fieldset><button type="submit" disabled={IS_HOSTED_BUILD||!context.configured||loading||!filters.role} className="mt-6 w-full bg-gradient-to-r from-indigo-600 to-purple-600 text-white py-4 rounded-2xl font-semibold text-lg shadow-lg disabled:opacity-50">{loading?"Searching…":`Search ${internship?"Internships":"Jobs"}`}</button>
        </form>}

        {loading && <div aria-label="Loading listings" className="grid md:grid-cols-2 gap-4"><JobSkeleton/><JobSkeleton/></div>}
        {error && <section role="alert" className="bg-amber-50 border border-amber-200 rounded-2xl p-5 text-amber-900"><h2 className="font-bold">Search unavailable</h2><p>{error}</p><p className="mt-2 text-sm">No invented or stale results are displayed. Check filters or try again later.</p></section>}
        {result && !loading && <section aria-live="polite">
          <div className="career-panel bg-white rounded-2xl p-5 mb-4 shadow-sm"><h2 className="text-xl font-bold">{result.jobs.length} returned {noun}</h2><p className="text-sm text-slate-600 mt-1">{result.source} · {result.cacheHit ? "Cached search" : "New provider response"} · Retrieved {opportunityTime(result.fetchedAt)} · Cache expires {opportunityTime(result.expiresAt)}</p><p className="text-sm text-slate-600 mt-2">{result.personalization}</p></div>
          {result.jobs.length ? <div className="grid md:grid-cols-2 gap-5">{result.jobs.map(job=><JobCard key={job.id} job={job}/>)}</div> : <div className="career-panel bg-white rounded-2xl shadow p-10 text-center"><h3 className="text-xl font-bold">No listings returned</h3><p className="text-slate-600 mt-2">Try a wider location or work mode, or remove the employer filter. This does not mean no jobs exist in the market.</p></div>}
        </section>}
      </div>
    </main>
  </div>;
}
