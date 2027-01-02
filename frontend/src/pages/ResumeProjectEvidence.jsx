import {Briefcase} from "lucide-react";
import {projectSectionEvidence,projectRoleWording,projectRoleWithoutAction,projectWordingAdvice} from "../utils/resumeProjectSectionEvidence.js";

const card="career-panel resume-review-panel resume-result-card";
function Terms({values,label}){
 return <div><strong>{label}</strong>{values.length?<><p>{values.slice(0,12).join(", ")}</p>{values.length>12&&<details className="resume-review-details"><summary>Show {values.length-12} more labels</summary><p>{values.slice(12).join(", ")}</p></details>}</>:<p className="resume-review-muted">None detected in the assessed text.</p>}</div>;
}
function Evidence({summary,view}){
 const role=projectRoleWording(summary,view),unlinked=projectRoleWithoutAction(summary,view);
 return <>
  <div className="resume-review-two-column">
   <Terms label="Recognized skill and method wording" values={summary.terms}/>
   <Terms label="Wording on recognized action lines" values={summary.actionTerms}/>
  </div>
  {role.length>0&&<p><strong>Exact overlap with reviewed role wording:</strong> {role.slice(0,8).join(", ")}{role.length>8?" and "+(role.length-8)+" more":""}. Check the actual examples; this is not verified role fit.</p>}
  {unlinked.length>0&&<p><strong>Reviewed role labels outside recognized action lines:</strong> {unlinked.slice(0,8).join(", ")}{unlinked.length>8?" and "+(unlinked.length-8)+" more":""}. If actually used in the project, explain the specific task, method and outcome.</p>}
  <ul className="resume-review-stack">
   <li>Action wording: {summary.actionLines?summary.actionLines+" line(s) detected":"Not detected"}</li>
   <li>Testing or evaluation wording: {summary.testingLines?summary.testingLines+" line(s) detected":"Not detected"}</li>
   <li>Action with possible numerical result: {summary.numericResultLines?summary.numericResultLines+" line(s) detected":"Not detected"}</li>
  </ul>
  <h4>How to strengthen the description</h4><ul>{projectWordingAdvice(summary).map(text=><li key={text}>{text}</li>)}</ul>
 </>;
}
const unavailable={
 EMPTY:"A recognizable Projects heading was detected, but there was no assessable description after it.",
 NOT_DETECTED:"No recognized standalone Projects heading was detected. Projects may appear under a different heading or in the layout. This does not mean the applicant has no projects.",
 AMBIGUOUS:"The project section could not be reliably identified in the extracted text. Open the original PDF and check the project headings and reading order.",
 LIMITED:"The recognized project block exceeded the bounded review limit. Its contents were not partially attributed.",
 UNAVAILABLE:"There is insufficient readable PDF text for project evidence."
};
export default function ResumeProjectEvidence({data,view,personal,onNavigate}){
 const model=projectSectionEvidence(data);
 return <section className={card} aria-label="Projects in this Resume">
  <h2 className="resume-result-title"><Briefcase size={19} aria-hidden="true"/>Projects in this Resume</h2>
  {!model?<p>Project-section evidence is not available in this review. Re-analyze the PDF with a current review engine.</p>:model.status!=="REVIEWABLE"?<p>{unavailable[model.status]}</p>:<>
   <p className="resume-review-muted">Based on text following the recognized Projects heading {model.boundary==="NEXT_RECOGNIZED_HEADING"?"until the next recognized section":"through the end of the extracted text"}. Check the original layout; wording does not establish authorship, functioning code or proficiency.</p>
   {model.textCoverage!=="COMPLETE"&&<p role="status" className="resume-review-muted">Text extraction is incomplete or its coverage is unknown. Only available wording is shown; unseen content was not assessed.</p>}
   <div className="resume-review-signal"><h3>Project-section feedback</h3><Evidence summary={model.summary} view={view}/></div>
   {model.entries.length>0?<><h3>Explicitly labeled project entries</h3><p className="resume-review-muted">Numbers follow the extracted order of explicit Project: / Project 1: labels; confirm each against the PDF. Original titles are not returned by this text review.</p>{model.entries.map((entry,i)=><details className="resume-review-details resume-review-signal" key={i}><summary>Project entry {i+1} · review wording</summary><Evidence summary={entry} view={view}/></details>)}</>:<p className="resume-review-muted">Individual entry boundaries were not confirmed, so feedback is section-wide. No project titles or skills are guessed.</p>}
  </>}
  {personal&&onNavigate&&<button type="button" className="resume-review-button" onClick={()=>onNavigate("/project-intelligence")}>Open Project Intelligence for deeper review</button>}
 </section>;
}
