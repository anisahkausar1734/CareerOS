import {useMemo} from "react";
import {Target,ShieldCheck,FileSearch,BookOpen,BriefcaseBusiness,UserRound,ClipboardCheck} from "lucide-react";
import {EMPTY_ELIGIBILITY,analyzeListing,compareEligibility,literalResumeEvidence,roleDirections,skillEvidenceRows} from "../utils/resumeAnalyzer.js";
import "../styles/resumeAnalyzerEvidence.css";
const card="career-panel resume-review-panel",btn="resume-review-button";
function Heading({icon:Icon,title}){return <h2 className="resume-review-heading"><span><Icon size={18} aria-hidden="true"/></span>{title}</h2>;}
const displayPdf=value=>value==="OBSERVED"?"Detected in PDF":value==="NOT_DETECTED"?"Not detected in PDF":"Not assessed";
function Field({label,value,onChange,placeholder="",max=100,inputMode,area=false}){
 return <label className="resume-review-field">{label}{area?<textarea rows={2} maxLength={max} value={value} onChange={e=>onChange(e.target.value)} placeholder={placeholder}/>:<input maxLength={max} value={value} onChange={e=>onChange(e.target.value)} placeholder={placeholder} inputMode={inputMode}/>}</label>;
}
function Scale({label,value,onChange}){return <label className="resume-review-field">{label}<select value={value} onChange={e=>onChange(e.target.value)}><option value="10">10-point scale</option><option value="4">4-point scale</option><option value="100">100-point scale</option></select></label>;}
export function EligibilityInput({value,onChange,personal}){
 const set=(field,val)=>onChange({...value,[field]:val});
 return <details className={card+" resume-review-details"}><summary>Documented academic eligibility (optional)</summary>
  <p className="resume-review-muted">Enter only mandatory criteria explicitly stated in the actual opportunity. Compare them with values you can confirm about the applicant. No company lookup, equivalence or grade conversion. Leave any field blank if unknown. These values stay in this review session, not the profile, PDF or report.</p>
  <label className="resume-review-authority"><input type="checkbox" checked={value.confirmedCriteria} onChange={e=>set("confirmedCriteria",e.target.checked)}/>I confirmed these are the documented mandatory criteria (including complete allowed lists where entered).</label>
  <label className="resume-review-authority"><input type="checkbox" checked={value.confirmedActual} onChange={e=>set("confirmedActual",e.target.checked)}/>{personal?"I confirm my actual academic and experience values below.":"I confirm the actual applicant values below, independently of this account."}</label>
  <div className="resume-review-signal"><strong>Graduation batch</strong><div className="resume-review-two-column"><Field label="Allowed graduation years" value={value.batches} onChange={val=>set("batches",val)} placeholder="2027, 2028"/><Field label="Actual graduation year" value={value.actualBatch} onChange={val=>set("actualBatch",val)} placeholder="2028" max={4} inputMode="numeric"/></div></div>
  <div className="resume-review-signal"><strong>Minimum academic score / CGPA</strong><div className="resume-review-two-column"><Field label="Minimum CGPA or academic score" value={value.cgpaMin} onChange={val=>set("cgpaMin",val)} max={8} inputMode="decimal"/><Scale label="Required score scale" value={value.requiredScale} onChange={val=>set("requiredScale",val)}/><Field label="Actual CGPA or academic score" value={value.cgpaActual} onChange={val=>set("cgpaActual",val)} max={8} inputMode="decimal"/><Scale label="Actual score scale" value={value.actualScale} onChange={val=>set("actualScale",val)}/></div></div>
  <div className="resume-review-signal"><strong>Degree and branch</strong><p className="resume-review-muted">Enter exact allowed names separated by commas; confirm any equivalence yourself.</p><div className="resume-review-two-column"><Field label="Allowed degrees" value={value.degrees} onChange={val=>set("degrees",val)} max={300} area placeholder="B.Tech, B.E."/><Field label="Actual degree" value={value.actualDegree} onChange={val=>set("actualDegree",val)}/><Field label="Allowed branches" value={value.branches} onChange={val=>set("branches",val)} max={300} area/><Field label="Actual branch" value={value.actualBranch} onChange={val=>set("actualBranch",val)}/></div></div>
  <div className="resume-review-signal"><strong>Relevant experience if explicitly required</strong><div className="resume-review-two-column"><Field label="Minimum relevant years" value={value.experienceMin} onChange={val=>set("experienceMin",val)} inputMode="decimal" max={8}/><Field label="Actual relevant years" value={value.experienceActual} onChange={val=>set("experienceActual",val)} max={8} inputMode="decimal"/></div></div>
  <button type="button" className={btn} onClick={()=>onChange({...EMPTY_ELIGIBILITY})}>Clear eligibility criteria</button>
 </details>;
}
export function EligibilityGateNotice({eligibility}){
 const result=compareEligibility(eligibility);
 return result.status==="NOT_SATISFIED"?<p className="resume-review-caution" role="status"><strong>Documented mandatory eligibility check: not satisfied.</strong> A technical/document checklist cannot override the confirmed failure. See Role &amp; Company Match for the entered threshold and actual value.</p>:null;
}
export function EligibilityResults({eligibility}){
 const result=compareEligibility(eligibility);
 return <section className="resume-analyzer-evidence-box" aria-label="Academic eligibility comparison">
  <h3><ShieldCheck size={18} aria-hidden="true"/>Academic eligibility comparison</h3>
  {!result.rows.length?<p>Not assessed. No documented mandatory academic or experience value was entered.</p>:<>
   <p role="status" className={"resume-analyzer-status "+(result.status==="NOT_SATISFIED"?"is-fail":result.status==="SATISFIED"?"is-observed":"is-neutral")}>{result.status==="NOT_SATISFIED"?"At least one documented mandatory criterion is not satisfied":result.status==="SATISFIED"?"All entered mandatory comparisons are satisfied":"Eligibility needs confirmation or more information"}</p>
   <p className="resume-review-muted">This compares only the criteria and actual values you confirmed. A technical match cannot override a mandatory failure. It is not an employer eligibility or hiring determination.</p>
   <div className="resume-analyzer-list">{result.rows.map(row=><article className="resume-analyzer-row" key={row.label}><div><strong>{row.label}</strong><span className={"resume-analyzer-status "+(row.status==="NOT_SATISFIED"?"is-fail":row.status==="SATISFIED"?"is-observed":"is-neutral")}>{row.status==="NOT_SATISFIED"?"Not satisfied":row.status==="SATISFIED"?"Satisfied":"Unknown"}</span></div><p>Criterion: {row.criterion||"Not entered"} · Actual: {row.actual||"Not entered"}</p><p className="resume-review-muted">{row.reason}</p></article>)}</div>
  </>}
 </section>;
}
export function CompanyMatchPanel({data,view,jd="",required="",preferred="",responsibilities="",company="",companyDescription="",eligibility=EMPTY_ELIGIBILITY,onEdit}){
 const listing=useMemo(()=>analyzeListing(data,view,{jd,required,preferred,responsibilities}),[data,view,jd,required,preferred,responsibilities]);
 return <section className={card} aria-label="Company and job match">
   <Heading icon={BriefcaseBusiness} title="Company & job match"/>
   <p className="resume-review-muted">{company.trim()?"Target company supplied by you: "+company.trim()+". No company lookup or internal hiring criteria.":"No company selected. Compare the actual opportunity only if you have its stated requirements."}</p>{companyDescription.trim()&&<details className="resume-review-details"><summary>Your optional company description (not verified)</summary><p>{companyDescription}</p></details>}
   <EligibilityResults eligibility={eligibility}/>
   <h3 className="resume-review-heading">Requirements compared to document and recorded evidence</h3>
   <p className="resume-review-muted">Mandatory and preferred labels are explicitly entered, not inferred from a company name or raw listing. An OR group is one alternative group; an AND group requires both labels to appear for full literal coverage. This is wording evidence, not proof of skill, experience or whether an employer accepts you.</p>
   {!listing.rows.length?<p>No requirements supplied. Paste the actual listing or explicitly enter documented criteria for a contextual review.</p>:<>
    <div className="resume-analyzer-list">{listing.rows.map(row=><article key={row.id} className="resume-analyzer-row" aria-label={"Requirement "+(Number(row.id.split("-").at(-1))+1)}><div><strong>{row.kind}</strong><span className={"resume-analyzer-status is-neutral"}>{row.relation==="OR"?"At least one alternative":row.relation==="AND"?"All listed labels":row.relation==="single"?"One recognized label":"Relationship not assessed"}</span></div><p className="resume-analyzer-source">{row.source}</p><p><strong>Document wording:</strong> {row.pdf}</p>{row.terms.length?<ul className="resume-analyzer-term-list">{row.terms.map(term=><li key={term.key}><strong>{term.label}</strong><span>{displayPdf(term.pdf)}</span><span>{term.recorded?"In saved profile (self-reported)":term.described?"Described as practiced":view?.contextModel?.personal?"Not recorded / practice unknown":"No practice declaration"}</span>{term.project&&<span>Linked project records this label; contribution not verified</span>}</li>)}</ul>:<p className="resume-review-muted">No safely reviewed literal skill label found in this line. Compare manually.</p>}
    {(row.needsManual||row.conflicting)&&<p className="resume-review-muted">{row.conflicting?"Conflicting labels entered; clarify the actual listing.":"Check the complete requirement, meaning and level manually. Literal wording cannot assess responsibility, degree, duration or proficiency."}</p>}</article>)}</div>{listing.limited&&<p className="resume-review-muted">Only the first bounded set of lines is shown. Review remaining listing text manually.</p>}</>}
   {onEdit&&<button type="button" className={btn} onClick={onEdit}>Edit opportunity context</button>}
 </section>;
}
export function SourceEvidencePanel({data,view,listingProvided=false}){
 const model=view?.contextModel,literal=literalResumeEvidence(data);
 return <section className={card} aria-label="Review evidence sources"><Heading icon={FileSearch} title="Five evidence sources"/><ul className="resume-analyzer-source-grid">
  <li><strong>Uploaded PDF</strong><span>{literal.coverage==="COMPLETE"?"Every recorded page yielded usable text; literal review only.":literal.coverage==="PARTIAL"?"Partial usable text; unmatched terms unknown.":"Literal catalog coverage unavailable or unknown."}</span></li>
  <li><strong>Applicant context</strong><span>{model?.personal?"Your recorded profile and any self-description; self-reported, not PDF proof.":"Manual context only; this account's saved fields are not used."}</span></li>
  <li><strong>Project evidence</strong><span>{model?.selectedProject?"You explicitly selected an existing project; only its recorded metadata and saved review indicators are used.":"No project linked to this review."}</span></li>
  <li><strong>Role requirements</strong><span>{view?.roleKnown?"Reviewed curated role rubric, not a universal employer list.":"No supported role selected; general review."}</span></li>
  <li><strong>Opportunity</strong><span>{listingProvided?"Actual user-entered criteria, not fetched or verified by CareerOS.":"No specific listing comparison supplied."}</span></li>
 </ul><p className="resume-review-muted">The document checklist uses observable PDF cues only. Applicant evidence, linked project indicators, listing comparison and eligibility stay separate, and none proves ability or hiring decisions.</p></section>;
}
export function DirectionPanel({data,view,navigate,personal}){
 if(view?.roleKnown)return null;
 const directions=roleDirections(data,view);
 return <section className={card} aria-label="Explore supported role directions"><Heading icon={Target} title="Explore possible role directions"/>
 <p className="resume-review-muted">Connections only to the existing eleven reviewed technical pathways. PDF wording and recorded skills are shown separately; no career-fit score, job market prediction or assumption about your branch.</p>
 {directions.length?<div className="resume-analyzer-list">{directions.map(direction=><article className="resume-analyzer-row" key={direction.title}><strong>{direction.title}</strong><p>{direction.description}</p><p>Detected PDF starter terms: {direction.pdf.join(", ")||"None detected / not assessed"}</p>{personal&&<p>Recorded starter skills: {direction.recorded.join(", ")||"None recorded"}</p>}<p className="resume-review-muted">{direction.task}</p></article>)}</div>:<p>No supported starter overlap was established. Your branch or chosen direction is still valid; explore the available pathways only if relevant, or continue general review.</p>}{personal&&<button type="button" className={btn} onClick={()=>navigate("/career-explorer")}>Explore all reviewed directions</button>}</section>;
}
export function SkillGapsPanel({data,view,jd="",required="",preferred="",responsibilities="",confirmed,setConfirmed,navigate,personal}){
 const listing=analyzeListing(data,view,{jd,required,preferred,responsibilities}),rows=skillEvidenceRows(data,view,listing,confirmed);
 return <section className={card} aria-label="Skill gaps and document gaps"><Heading icon={BookOpen} title="Skill gaps vs. document gaps"/><p className="resume-review-muted">A missing PDF label or unrecorded profile skill is not a genuine skill gap. Mark a skill only if you confirm the applicant has not practiced it; changes stay in this review only. Alternatives in a listing are not automatically both required.</p>
 {rows.length?<div className="resume-analyzer-list">{rows.map(row=><article key={row.id} className="resume-analyzer-row"><div><strong>{row.label}</strong><span className={"resume-analyzer-status "+(row.gap==="CONFIRMED"?"is-fail":row.gap==="DOCUMENTATION"?"is-attention":row.gap==="RECORDED"?"is-observed":"is-neutral")}>{row.gap==="CONFIRMED"?"Confirmed practice gap":row.gap==="CONFLICT"?"Conflicting evidence; clarify":row.gap==="DOCUMENTATION"?"Document wording gap":row.gap==="RECORDED"?"Practice recorded, not verified":"Practice unknown"}</span></div><p className="resume-review-muted">{row.source} · {displayPdf(row.pdf)}{row.recorded?" · Saved profile label":""}{row.described?" · Described practice":""}{row.project?" · Linked project label":""}</p>
 <label className="resume-review-authority"><input type="checkbox" checked={confirmed.includes(row.id)} onChange={e=>setConfirmed(old=>e.target.checked?[...old.filter(id=>id!==row.id),row.id]:old.filter(id=>id!==row.id))}/>{personal?"I confirm I haven't practiced this yet":"I confirm the applicant hasn't practiced this yet"}</label>
 <p>{row.gap==="CONFIRMED"?row.task:row.gap==="CONFLICT"?"Reconcile the confirmed gap with the existing wording or self-reported record rather than changing the Resume or score automatically.":row.gap==="DOCUMENTATION"?"If this experience genuinely applies to the target, add an accurate example of how it was used.":"Check what the applicant can actually explain; do not add an unsupported claim."}</p></article>)}</div>:<p>No concrete supported role or listing labels to compare. Choose a reviewed target or enter the actual listing; no gap is assumed.</p>}
 {personal&&<div className="resume-review-actions"><button type="button" className={btn} onClick={()=>navigate("/profile/edit")}>Update recorded skills</button><button type="button" className={btn} onClick={()=>navigate("/skill-gap")}>Open skills-only analysis</button><button type="button" className={btn} onClick={()=>navigate("/resources")}>Find learning resources</button></div>}</section>;
}
export function RecruiterPanel({data,view}){
 const observed=id=>view?.checks?.some(row=>row.id===id&&row.status==="OBSERVED"),literal=literalResumeEvidence(data);
 const detected=[observed("education")?"education section":null,observed("projects")?"project section":null,observed("experience")?"experience section":null,observed("research")||observed("lab")?"research or laboratory section":null].filter(Boolean);
 return <section className={card} aria-label="Simulated recruiter first pass"><Heading icon={UserRound} title="Simulated recruiter first pass"/><p className="resume-review-muted">A practice perspective based on actual text cues, not a real recruiter opinion or screening decision. The original visual document and truth of your claims still need human review.</p><p>{detected.length?"A reader can look for the detected "+detected.join(", ")+".":"No substantive section cue from this shortlist was established."} {literal.found.length?"Recognized technical or domain wording includes "+literal.found.slice(0,6).join(", ")+".":"No concrete catalog labels were established."}</p>
 <p className="resume-review-muted">Check the Interview Insights tab for evidence-linked preparation questions.</p></section>;
}
export function OpportunityImprovements({data,view,required,preferred,responsibilities,jd,eligibility,onEdit}){
 const listing=analyzeListing(data,view,{required,preferred,responsibilities,jd}),eligible=compareEligibility(eligibility);
 const missing=listing.rows.filter(r=>r.kind==="Mandatory"&&r.terms.some(t=>t.pdf==="NOT_DETECTED")&&!(r.relation==="OR"&&r.terms.some(t=>t.pdf==="OBSERVED"))).slice(0,3);
 return <section className={card} aria-label="Opportunity-specific next steps"><Heading icon={ClipboardCheck} title="Opportunity-specific next steps"/>
 {eligible.status==="NOT_SATISFIED"&&<div className="resume-review-caution"><strong>Check eligibility first.</strong> At least one entered mandatory criterion is not satisfied. Verify the actual listing or consider a suitable opportunity; do not edit truthful values to fit it.</div>}
 {missing.length>0&&<div className="resume-review-signal"><strong>Edit now / verify actual evidence</strong><ul>{missing.map(row=><li key={row.id}>{row.source} — check which wording/alternative truly applies; missing text is not missing skill.</li>)}</ul></div>}
 <p><strong>Confirm evidence:</strong> Verify your actual contribution, document dates, and any stated requirements before submitting. Build a confirmed practice gap separately rather than inventing evidence.</p>
 <div className="resume-review-actions">{onEdit&&<button type="button" className={btn} onClick={onEdit}>Review documented criteria</button>}</div></section>;
}
