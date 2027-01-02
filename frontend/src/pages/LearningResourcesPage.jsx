import {PageHeader} from "../components/PageLayout.jsx";
import {journeyTextError} from "../utils/journeyInputs.js";
import {useEffect,useRef,useState,useSyncExternalStore} from "react";
import {Link,useSearchParams} from "react-router-dom";
import axios from "axios";
import {BookOpen,Search,Lightbulb,ArrowRight,ExternalLink,RefreshCw,Target} from "lucide-react";
import {API_ORIGIN} from "../config/apiOrigin.js";
import {getAccount,subscribeAccount} from "../services/session.js";
import {learningRows,learningTask,selectedLearningTopic,nextLearningTopic,learningSearchResults,relatedLearningTopics,learningFormats,learningLevels,validLearningUrl,youtubeTopicUrl,learningReviewedDate} from "../utils/learningLibrary.js";
import "./SkillGapDevelopment.css";

const states={NEXT:"Next unchecked roadmap topic",UPCOMING:"In your roadmap",CHECKED:"Milestone checked (self-reported)",DECLARED:"Review recorded skills",STARTER:"Starter topic",LIBRARY:"Browse learning library"};
const card="career-panel skill-development-card";
const primary="skill-development-primary",secondary="skill-development-secondary",muted="skill-development-muted";
const defaults={query:"",level:"ALL",format:"ALL",time:"ALL",state:"ALL"};
const filtered=f=>Object.keys(defaults).some(key=>f[key]!==defaults[key]);

function ResourceChoice({option,first}){
 const url=validLearningUrl(option.url);
 if(!url)return null;
 return <article className={"skill-development-subcard space-y-2"+(first?" learning-recommended":"")}>
  <div className="flex flex-wrap items-start gap-2"><span className={"skill-development-tag "+(first?"recorded":"")}>{first?"Recommended starting resource":"Alternative choice"}</span><span className="skill-development-tag">{option.format==="VIDEO"?"Video lesson":learningFormats[option.format]}</span></div>
  <h4 className="font-bold">{option.title}</h4>
  <p className="text-sm">{option.reason}</p><p className={muted+" text-xs"}>{option.access}</p>
  <p className={muted+" text-xs"}>{option.reviewed?"Source reviewed "+(option.reviewedDate||learningReviewedDate):"Existing CareerOS documentation resource (no live rating)."}</p>
  <a className={first?primary:secondary} href={url} target="_blank" rel="noopener noreferrer" referrerPolicy="no-referrer">Open learning resource <ExternalLink size={14}/></a>
 </article>
}
function YouTubeSearch({topic,compact=false}){
 const url=youtubeTopicUrl(topic);
 if(!url)return null;
 const link=<a className={compact?"skill-development-textlink":secondary} href={url} target="_blank" rel="noopener noreferrer" referrerPolicy="no-referrer">Search YouTube for {topic} <ExternalLink size={14}/></a>;
 if(compact)return <div><p className={muted+" text-xs"}>Optional, unranked video search.</p>{link}</div>;
 return <article className="skill-development-subcard space-y-2" aria-label="Optional YouTube search">
  <span className="skill-development-tag">Optional video discovery · Unranked</span>
  <h4 className="font-bold">Learn with YouTube, too</h4>
  <p className="text-sm">Video results vary; CareerOS does not verify, rate or rank them. Compare a tutorial with official material.</p>
  <p className={muted+" text-xs"}>Opens YouTube using only the public topic. No video loads here; YouTube may use ads, cookies or sign-in.</p>{link}
 </article>
}
function LearningPath({row,source,format="ALL",onBrowse,targetRef,highlight=false}){
 // Video browsing includes an optional search and does not remove trusted
 // alternatives merely because no individual video was reviewed.
 const choices=format==="ALL"||format==="VIDEO"?row.options:row.options.filter(o=>o.format===format);
 return <section ref={targetRef} id={highlight?"selected-learning-topic":undefined} tabIndex={highlight?-1:undefined} className={card+" space-y-4"+(highlight?" learning-path-target":"")} aria-label="Recommended learning path">
  <div className="flex flex-wrap gap-3 justify-between items-start"><div className="flex gap-3 min-w-0"><span className="skill-development-icon"><Lightbulb size={20}/></span><div className="min-w-0"><p className="text-xs font-semibold skill-development-accent">{source}</p>{highlight&&<p className="learning-path-label text-xs font-semibold">Selected topic</p>}<h2 className="text-xl md:text-2xl font-bold break-words">{row.title}</h2><p className={muted+" text-sm"}>{states[row.state]} · {learningLevels[row.level]}</p></div></div>{onBrowse&&<button type="button" className={secondary} onClick={onBrowse}>Show all resources</button>}</div>
  <div className="skill-development-note text-sm"><strong>Your study focus:</strong> Try one manageable example, not an entire course. About {row.minutes} minutes suggested for the sample activity below; adjust anytime.</div>
  <div className="space-y-3">
   <h3 className="font-bold text-lg">1. Learn</h3>
   {choices.length?<><p className={muted+" text-sm"}>Choose one resource. Ordered by relevance, not live popularity or ratings.</p><div className="space-y-3">{choices.map((o,i)=><ResourceChoice key={o.url} option={o} first={i===0}/>)}</div></>:<p className={muted+" text-sm"}>{format!=="ALL"?"No reviewed external resource in this format for this topic. Try the local practice below or browse other formats.":"No specific external guide has been reviewed for this topic yet. Start with the safe local practice; we won't make up a recommendation."}</p>}
   <YouTubeSearch topic={row.topic}/>
  </div>
  <div className="skill-development-subcard space-y-2"><h3 className="font-bold text-lg">2. Practice</h3><p className="text-sm">{learningTask(row)}</p><p className={muted+" text-xs"}>Use a small local example with fictional data and tools you already have. Take a break or split the task if it takes longer.</p></div>
  <div className="skill-development-subcard space-y-2"><h3 className="font-bold text-lg">3. Apply</h3><p className="text-sm">Save an actual example, test or observable result and what you learned. Apply it to a project if useful. Watching or opening a lesson does not complete a milestone or prove a skill.</p><div className="flex flex-wrap gap-2"><Link className={primary} to="/roadmap">Back to my roadmap <ArrowRight size={14}/></Link><Link className={secondary} to="/projects">Project Intelligence</Link></div></div>
 </section>
}
function BrowseCard({row,onChoose}){
 return <article className="skill-development-subcard space-y-2"><div className="flex flex-wrap gap-1"><span className={"skill-development-tag "+(row.state==="NEXT"?"recorded":"")}>{states[row.state]}</span></div>
  <h3 className="font-bold break-words">{row.title}</h3><p className={muted+" text-xs"}>{learningLevels[row.level]} · ~{row.minutes} min sample activity</p>
  <p className="text-sm">{row.options.length?row.options[0].title:"Local practice suggestion"}</p>
  <div className="flex flex-wrap gap-1">{[...new Set([...row.options.map(o=>o.format),"PRACTICE"])].map(f=><span key={f} className="skill-development-tag">{f==="VIDEO"?"Reviewed video lesson":learningFormats[f]}</span>)}</div>
  <YouTubeSearch topic={row.topic} compact/>
  <button type="button" className={secondary} onClick={()=>onChoose(row)} aria-label={"Open "+row.topic+" learning path"}>View learning path <ArrowRight size={14}/></button>
 </article>
}
function TopicGroup({group,onChoose}){
 return <div className="space-y-2"><BrowseCard row={group.row} onChoose={onChoose}/>
  {group.variants.length>0&&<details className="career-clarity-disclosure" aria-label="Other roadmap versions"><summary className="career-clarity-summary text-sm">Other roadmap versions ({group.variants.length})</summary><div className="space-y-2 mt-2">{group.variants.map(row=><BrowseCard key={row.topic} row={row} onChoose={onChoose}/>)}</div></details>}
 </div>
}
export default function LearningResourcesPage(){
 const [params,setParams]=useSearchParams(),requested=params.get("topic");
 const account=useSyncExternalStore(subscribeAccount,getAccount,getAccount);
 const [attempt,setAttempt]=useState(0),[record,setRecord]=useState(null),[filters,setFilters]=useState(defaults),[limit,setLimit]=useState(12);
 const matches=record?.account===account&&record?.attempt===attempt;
 const data=matches?record.data:null,error=matches?record.error:null,loading=!matches;
 useEffect(()=>{
  if(!account?.email)return;
  const controller=new AbortController(),active=()=>!controller.signal.aborted&&getAccount()===account;
  axios.get(API_ORIGIN+"/api/resources/me",{signal:controller.signal,timeout:8000}).then(({data})=>{
   if(active())setRecord(Array.isArray(data?.cards)?{account,attempt,data}:{account,attempt,error:"Personalized resources returned an incomplete response."});
  }).catch(e=>{if(active())setRecord({account,attempt,error:e.response?.status===401||e.response?.status===403?"Sign in again to load private roadmap suggestions.":"Your personalized learning plan is temporarily unavailable."})});
  return()=>controller.abort();
 },[account,attempt]);
 const rows=learningRows(data),selected=selectedLearningTopic(rows,requested),next=nextLearningTopic(rows,data);
 const targetRef=useRef(null),selectedTopic=selected?.topic;
 useEffect(()=>{
  if(!requested||!selectedTopic)return;
  const frame=requestAnimationFrame(()=>{
   const target=targetRef.current;if(!target)return;
   target.focus({preventScroll:true});
   target.scrollIntoView({block:"start",behavior:window.matchMedia("(prefers-reduced-motion: reduce)").matches?"instant":"smooth"});
  });
  return()=>cancelAnimationFrame(frame);
 },[requested,selectedTopic]);
 const activeFilters=filtered(filters);
 const featured=selected||(!activeFilters&&!requested&&!loading?(next||rows.find(r=>r.state==="STARTER")||rows.find(r=>r.topic==="Python")):null);
 const searchError=journeyTextError(filters.query,{label:"Search",max:100});
 const unknownRelated=requested&&!selected?relatedLearningTopics(rows,requested):[];
 const unknownTopics=new Set(unknownRelated.flatMap(group=>[group.row.topic,...group.variants.map(row=>row.topic)]));
 const searchResults=learningSearchResults(rows.filter(row=>!unknownTopics.has(row.topic)),filters,featured?.topic);
 const visible=searchResults.primary,related=searchResults.related;
 const showBrowse=!selected||!!filters.query;
 function updateFilter(key,value){setFilters(old=>({...old,[key]:value}));setLimit(12);if(requested)setParams({})}
 function reset(){setFilters(defaults);setLimit(12);setParams({})}
 function choose(row){setFilters(old=>({...defaults,format:old.format}));setLimit(12);setParams({topic:row.topic})}
 return <main className="career-workspace skill-development min-h-screen"><div className="career-content career-feature-content skill-development-content space-y-5">
  <PageHeader icon={BookOpen} title="Learning Resources" description="Find a free-first resource, practise one small example and apply what you learn."/>
  <section className={card+" space-y-4"} aria-label="Find a learning topic">
   <h2 className="text-lg font-bold flex gap-2 items-center"><Search size={19}/> Find a topic quickly</h2>
   <form role="search" onSubmit={e=>e.preventDefault()} className="space-y-3">
    <label className="block text-sm font-semibold" htmlFor="learning-search">Search topics or skills</label><input id="learning-search" type="search" aria-invalid={!!searchError} aria-describedby="learning-search-feedback" maxLength={100} value={filters.query} onChange={e=>updateFilter("query",e.target.value)} placeholder="Try SQL, Java, React, DSA…" className="learning-filter w-full"/><p id="learning-search-feedback" role={searchError?"alert":undefined} className="text-xs text-slate-600">{searchError||filters.query.length+"/100 characters · Optional search"}</p>
    <details className="career-clarity-disclosure"><summary className="career-clarity-summary">More filters{Object.entries(filters).some(([key,value])=>key!=="query"&&value!==defaults[key])?" · Active":""}</summary><div className="grid sm:grid-cols-2 xl:grid-cols-4 gap-3 mt-3">
     <div><label className="text-sm font-semibold" htmlFor="learning-level">Difficulty</label><select id="learning-level" className="learning-filter block w-full mt-1" value={filters.level} onChange={e=>updateFilter("level",e.target.value)}>{Object.entries(learningLevels).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></div>
     <div><label className="text-sm font-semibold" htmlFor="learning-format">Format</label><select id="learning-format" className="learning-filter block w-full mt-1" value={filters.format} onChange={e=>updateFilter("format",e.target.value)}>{Object.entries(learningFormats).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></div>
     <div><label className="text-sm font-semibold" htmlFor="learning-time">Sample activity time</label><select id="learning-time" className="learning-filter block w-full mt-1" value={filters.time} onChange={e=>updateFilter("time",e.target.value)}><option value="ALL">Flexible</option><option value="15">Up to 15 min</option><option value="30">Up to 30 min</option><option value="60">Up to 60 min</option></select></div>
     <div><label className="text-sm font-semibold" htmlFor="learning-state">Roadmap status</label><select id="learning-state" className="learning-filter block w-full mt-1" value={filters.state} onChange={e=>updateFilter("state",e.target.value)}><option value="ALL">All topics</option>{Object.entries(states).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></div>
    </div><p className={muted+" text-xs mt-3"}>Difficulty is a suggested study level. Minutes estimate one sample activity, not the whole resource or mastery.</p></details>
    {(activeFilters||requested)&&<button type="button" className={secondary} onClick={reset}>Clear search and filters</button>}
   </form>
  </section>
  {requested&&!selected&&<section className={card+" space-y-3"} aria-label="Unmatched learning topic"><p className="skill-development-note text-sm">That topic is not in the reviewed library. {unknownRelated.length?"These may be related, but are not exact matches.":"Browse or search for a related topic below; no specific resource has been assumed."}</p>{unknownRelated.length>0&&<><h2 className="text-lg font-semibold">Possible related topics</h2><div className="grid sm:grid-cols-2 xl:grid-cols-3 gap-3">{unknownRelated.map(group=><TopicGroup key={group.key} group={group} onChoose={choose}/>)}</div></>}</section>}
  {featured&&<LearningPath row={featured} source={selected?(selected.state==="LIBRARY"?"Selected library topic · Not a current roadmap item":"Selected roadmap topic"):next?"Recommended from your current roadmap":"Optional starter suggestion"} format={filters.format} onBrowse={selected?reset:null} targetRef={selected?targetRef:undefined} highlight={!!selected}/>}
  <section className={card+" space-y-3"}>
   <div className="flex flex-wrap justify-between gap-3 items-start"><div><p className={muted+" text-sm"}>Your roadmap context</p><h2 className="text-xl font-bold">{data?.targetRole||"Explore at your own pace"}</h2><p className={muted+" text-sm"}>{next?"Next unchecked milestone: "+next.topic+". Open a specific weekly task from Roadmap for its exact topic.":loading?"Loading your private roadmap suggestions…":"Choose any reviewed topic. No career direction, skill list or study hours are required to browse."}</p></div><div className="flex flex-wrap gap-2"><Link className={primary} to="/roadmap">View Roadmap</Link><Link className={secondary} to="/skill-gap">Skill Gap</Link>{data?.status==="PROFILE_REQUIRED"?<Link className={secondary} to="/profile-setup">Set up my profile</Link>:data&&data.status!=="READY"&&<Link className={secondary} to="/profile/edit">Update Profile</Link>}</div></div>
   {next&&featured?.topic!==next.topic&&<button className={secondary} type="button" onClick={()=>choose(next)}><Target size={16}/> Open next roadmap topic</button>}
   {error&&<div role="alert" className="skill-development-note text-sm space-y-2"><p>{error} The public catalogue is still available below; no personalized status is inferred.</p><button type="button" className={secondary} onClick={()=>setAttempt(n=>n+1)}><RefreshCw size={15}/> Retry personal suggestions</button></div>}
  </section>
  {showBrowse&&<section className={card+" space-y-4"} aria-label="Learning topic library"><div className="flex flex-wrap justify-between gap-2 items-center"><h2 className="text-xl font-bold">{searchResults.focused?"Exact topic":"Browse all learning topics"}</h2><p role="status" className={muted+" text-sm"}>{visible.length} {visible.length===1?"topic":"topics"} {featured?"besides the featured topic":"found"}</p></div>
   {visible.length?<><div className="grid sm:grid-cols-2 xl:grid-cols-3 gap-3">{visible.slice(0,limit).map(group=><TopicGroup key={group.key} group={group} onChoose={choose}/>)}</div>{visible.length>limit&&<button type="button" className={secondary} onClick={()=>setLimit(n=>n+12)}>Show more topics ({visible.length-limit} remaining)</button>}</>:<div className="skill-development-note space-y-2"><h3 className="font-semibold">{related.length?"Exact topic does not match these filters":"No matching topics"}</h3><p className="text-sm">{related.length?"Review related topics below or change a filter.":"Try a shorter skill name or change a filter. We won't send your search to another provider or invent a resource."}</p><button type="button" className={secondary} onClick={reset}>Reset filters</button></div>}
   {related.length>0&&<details key={filters.query} className="career-clarity-disclosure"><summary className="career-clarity-summary">Related topics ({related.length})</summary><div className="grid sm:grid-cols-2 xl:grid-cols-3 gap-3 mt-3">{related.map(group=><TopicGroup key={group.key} group={group} onChoose={choose}/>)}</div></details>}
  </section>}
  <details className={card+" career-clarity-stack text-sm"}><summary className="career-clarity-summary">How recommendations are chosen</summary><p>CareerOS prioritizes relevant primary documentation, public university or provider learning material, and practical exercises. Named links show their individual source review date; existing documentation links are retained from the earlier curated catalogue. We do not display star ratings, popularity rankings or unverified reviews.</p><p className={muted}>External sites open only when you choose a link. No personal profile, private roadmap or search text you enter is attached. Clicking a YouTube search sends only a generic, reviewed topic phrase. A destination may receive your IP address, browser information and any cookies or sign-in on that site. Study free public material; submission accounts, paid certificates, cloud products and trials are separate and never required by CareerOS.</p></details>
 </div></main>
}
