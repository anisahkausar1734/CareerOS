import {literalResumeEvidence} from "./resumeAnalyzer.js";
import {resumeChecklistScore,usefulResumeHighlights} from "./resumeChecklistScore.js";
const key=value=>typeof value==="string"?value.normalize("NFKC").trim().toLowerCase().replace(/\s+/gu," "):"";
const list=value=>Array.isArray(value)?value:[];
const labelList=items=>items.slice(0,6).join(", ");
/** Positive indications, never achievements inferred from a heading, contact
 * field or unverified claim. All printed terms come from the bounded literal
 * catalog; private descriptions and raw project titles never appear here. */
export function resumeStrengths(data,view,{personal=false,lens={}}={}){
 const literal=literalResumeEvidence(data),score=resumeChecklistScore(view),checks=new Map(list(view?.checks).map(c=>[c.id,c.status]));
 const observed=id=>checks.get(id)==="OBSERVED";
 const generic=new Set(["communication","teamwork","problem solving","critical thinking","presentation","documentation","leadership","management","research"]);
 const found=literal.found.filter(term=>!generic.has(key(term))),roleLabels=new Set(list(score.roleTerms).filter(t=>t.status==="found").map(t=>key(t.label)));
 const roleTerms=view?.roleKnown?found.filter(term=>roleLabels.has(key(term))):[];
 const cards=[],context=[];
 const complete=view?.ready&&literal.coverage==="COMPLETE"&&!view?.partial&&!view?.legacy;
 if(view?.ready){
  if(roleTerms.length)cards.push({id:"role",title:"Role-related wording you can build on",source:"Recognized PDF terms · reviewed role",detail:labelList(roleTerms)+" appear in extracted text. These are relevant wording cues, not verified proficiency or a match guarantee.",next:"Choose one term you have actually practiced. Explain where you used it, your contribution and how you checked the result."});
  else if(found.length)cards.push({id:"terms",title:"Technical or domain wording detected",source:"Recognized PDF terms",detail:labelList(found)+" occur in the extracted text. The document gives you concrete terms to review, not proof of skill or relevance to an employer.",next:"Keep relevant truthful terms and connect each to your real coursework, project, research or work where applicable."});
  const contribution=["projects","experience","coursework","research","lab","thesis","internships","part_time_work"].filter(observed);
  const outcome=observed("result_wording");
  // Reuse the established contribution highlight only when both action and
  // contribution cues exist; headings by themselves are never strengths.
  const highlight=usefulResumeHighlights(view,score).find(x=>x.label==="A contribution story to build on");
  if(contribution.length&&observed("action_wording")){
   const research=["research","lab","thesis"].some(observed)&&outcome;
   cards.push({id:"contribution",title:research?"Research contribution and possible result wording":outcome?"Contribution and possible result wording":"Contribution wording to build on",source:"Extracted PDF language cues",detail:research?"Research or laboratory wording and action/result cues appear in the PDF. This does not establish a publication, completed experiment, quality or ownership.":highlight?.detail||"Action wording and a project, coursework, experience or research cue were detected. The location, author, meaning and relationship of these cues are not verified.",next:research?"If this was your work, explain the actual question, method, observation and limitation; distinguish completed from planned investigation.":outcome?"Check that the same relevant entry clearly describes your own task, actual method and a genuinely observed outcome or limitation.":"Make one genuine task easier to explain: what you did, what you checked and what you learned."});
  }
  const model=view?.contextModel;
  if(personal&&model?.personal===true){
   const practiced=new Set(list(model.profile?.skills).map(key)),overlap=found.filter(t=>practiced.has(key(t)));
   if(overlap.length)context.push({id:"profile",title:"Document wording and recorded practice overlap",source:"Your recorded profile · self-reported",detail:labelList(overlap)+" appear both in PDF wording and recorded skill labels. Neither source establishes actual mastery.",next:"Prepare a real example for one relevant skill and make sure the profile and PDF describe it accurately."});
   const project=model.selectedProject;
   if(project&&(project.contributionRecorded===true||project.resultRecorded===true||project.publicReview?.observed?.length>0)){
    const parts=[project.contributionRecorded===true?"an individual contribution is recorded":null,project.resultRecorded===true?"a result is recorded":null,project.publicReview?.observed?.length>0?"saved public static indicators are available":null].filter(Boolean);
    context.push({id:"project",title:"Your explicitly linked project provides context",source:"Selected owned project · recorded or static evidence",detail:parts.join("; ")+". This is separate from the PDF; the record, authorship, functionality and outcome have not been independently verified.",next:"Check the original PDF for the relevant project, and explain what you personally implemented and actually tested. Only add a result if you can substantiate it."});
   }
  }
 }
 const hasEvidence=cards.length>0,hasContext=context.length>0;
 const encouragement=hasEvidence?"There is real wording to work with. Strengthen one accurate example at a time rather than adding impressive-sounding claims.":hasContext?"You have some recorded context to check. Start with what is real and decide what belongs in the document.":"A limited document review is not a judgment of your abilities. Start with one genuine example and make it understandable.";
 return {cards,context,hasEvidence,complete,encouragement,scope:complete?"Recognized text cues only; no ability, employer decision or eligibility is established.": "Text evidence is incomplete or unavailable. Only observed positive cues are described; unknown areas are not weaknesses.",focus:typeof lens.prompt==="string"?lens.prompt:"Choose an actual task you can explain with one example and a real result or limitation.",stage:typeof lens.stageNote==="string"?lens.stageNote:"Your stage is not specified; no stage-specific deficiency is assumed."};
}
