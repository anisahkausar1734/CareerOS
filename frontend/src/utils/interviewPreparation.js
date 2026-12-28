import {levels,supportedPracticeRoles,resolvePracticeRole,practiceSet} from './interviewBank.js';
export {levels,supportedPracticeRoles};
export const INTERVIEW_BANK_VERSION='interview-practice-v1';
const clean=v=>typeof v==='string'?v.trim():'';
const key=v=>clean(v).toLowerCase();
const arr=v=>Array.isArray(v)?v:[];
export const interviewPracticeCategories=Object.freeze([
 ['MIXED','Mixed practice'],['TECHNICAL','Role technical practice'],['APTITUDE','Aptitude & reasoning'],['HR','HR & behavioral'],['RESEARCH','Research & higher studies'],['CORE_ENGINEERING','Core engineering'],['PROJECT','Project defense'],['RESUME','Resume defense'],['OPPORTUNITY','Opportunity preparation']
].map(([id,label])=>Object.freeze({id,label})));
const objective=(id,topic,question,options,answerId,explanation,level='Beginner')=>Object.freeze({id,category:'APTITUDE',topic,level,kind:'OBJECTIVE',question,hint:'Work it out independently before checking the explanation.',options:Object.freeze(options.map((label,index)=>Object.freeze({id:String(index+1),label}))),answerId:String(answerId),explanation,checkpoints:[explanation]});
const open=(id,category,topic,question,hint,checkpoints,level='Beginner',branch=null)=>Object.freeze({id,category,topic,question,hint,checkpoints:Object.freeze(checkpoints),level,kind:'OPEN',branch});
const aptitude=[
 objective('apt-pct-1','Percentages','A ₹800 item has a 15% discount. What is the discounted price?',['₹620','₹680','₹700','₹720'],2,'15% of 800 is 120; 800 − 120 = ₹680.'),
 objective('apt-ratio-1','Ratios','A class has 18 girls and 12 boys. What fraction of the class are girls?',['2/5','3/5','3/2','5/3'],2,'The total is 30; 18/30 simplifies to 3/5.'),
 objective('apt-avg-1','Averages','The mean of 6, 8, 10 and x is 9. What is x?',['10','11','12','14'],3,'Total = 4 × 9 = 36; known sum = 24; x = 12.'),
 objective('apt-time-1','Work rates','A completes a task in 6 hours and B in 3 hours. At constant independent rates, how long together?',['1 hour','1.5 hours','2 hours','4.5 hours'],3,'Combined rate is 1/6 + 1/3 = 1/2 task per hour, so 2 hours.'),
 objective('apt-prob-1','Probability','Two fair six-sided dice are rolled. What is the probability that the sum equals 7?',['1/12','1/6','1/5','7/36'],2,'There are six ordered pairs totaling 7 among 36 equally likely outcomes: 6/36 = 1/6.','Intermediate'),
 objective('apt-logic-1','Deduction','All metal samples in a box are labeled. Some labeled items are blue. Which conclusion follows?',['All metal samples are blue','Some metal samples are blue','No metal samples are blue','None of these color claims must follow'],4,'The blue labeled items need not be metal samples, so no color claim about metal follows.','Intermediate'),
 objective('apt-seq-1','Patterns','For the stated rule add consecutive odd numbers starting with 3, what follows 2, 5, 10, 17?',['24','25','26','27'],3,'The differences are 3,5,7; the next difference is 9, giving 26.','Intermediate'),
 objective('apt-rate-1','Speed and distance','A cyclist travels 20 km at 10 km/h and returns 20 km at 20 km/h. Average speed for the entire trip?',['13⅓ km/h','15 km/h','16 km/h','30 km/h'],1,'Total distance 40 km; total time 2+1=3 h; average speed 40/3 km/h.','Intermediate'),
 objective('apt-bayes-1','Conditional probability','Box A contains 3 red and 1 blue ball; box B contains 1 red and 3 blue balls. Choose a box uniformly, then a ball uniformly. Given red, probability the box was A?',['1/4','1/2','2/3','3/4'],4,'The two joint red probabilities are 3/8 and 1/8; conditional probability is (3/8)/(4/8)=3/4.','Advanced'),
 objective('apt-comb-1','Combinations','From six distinct topics, how many unordered groups of three can be selected?',['18','20','36','120'],2,'6 choose 3 = 6!/(3!3!) = 20.','Advanced'),
 objective('apt-mixture-1','Weighted proportions','Mix 200 mL of 20% solution with 300 mL of 40% solution; assume volumes add. What concentration results?',['28%','30%','32%','36%'],3,'Solute equivalent is 40+120 = 160 mL out of 500 mL, or 32%.','Advanced'),
 objective('apt-expect-1','Expected value','A fair game pays ₹90 with probability 1/3, otherwise ₹0. If entry costs ₹35, what is expected net gain?',['−₹5','₹5','₹30','₹55'],1,'Expected payout is 90/3=30; after the cost the net expectation is −₹5.','Advanced')
];
const authored=[
 open('hr-intro-1','HR','Self introduction','Introduce yourself in about one minute for the opportunity you are considering.','Choose only real context and one relevant example.',['State current education and direction briefly.','Give one truthful experience or learning example and what you contributed.','Connect your interest to the opportunity without inventing an achievement.']),
 open('hr-star-1','HR','STAR: challenge','Describe a real challenge you encountered in coursework, a project or another activity.','Situation, task, action, result.',['Explain context and your responsibility, distinguishing team work from your own.','Describe your actual action and outcome; if there is no measured result, describe what changed or was learned.']),
 open('hr-feedback-1','HR','Learning from feedback','Describe a time you received constructive feedback. What did you do afterward?','Use a genuine example, including what you changed.',['Explain the feedback fairly without sharing private details.','Describe your response, next action and the observed outcome or lesson.']),
 open('hr-conflict-1','HR','Team disagreement','Describe a disagreement in a team and how you handled it, or explain how you would handle a hypothetical one if you have none.','Listen, clarify constraints, then choose a principled action.',['Distinguish hypothetical answer from experience.','Explain the competing priorities, respectful discussion and how a decision could be tested.'],'Intermediate'),
 open('hr-priority-1','HR','Prioritization','If a course deadline and an internship deliverable conflict, how would you plan your response?','Consider commitments and communication without overpromising.',['Clarify urgency, scope and dependencies.','Propose a realistic schedule and transparent communication; do not promise impossible simultaneous delivery.'],'Intermediate'),
 open('research-question-1','RESEARCH','Research question','Turn an interesting topic into a specific, testable research question.','Specify variables, scope and what evidence could challenge your idea.',['Define the question and measurable outcome.','Describe a feasible comparison, source or experiment, and possible limitations.']),
 open('research-method-1','RESEARCH','Method and evidence','Explain how you would compare two methods fairly in a small study.','Hold relevant conditions constant where possible.',['Describe comparable data or experimental settings and metrics.','Record assumptions, uncertainty and alternative explanations.']),
 open('research-paper-1','RESEARCH','Reading a paper','How would you decide if a paper supports a claim relevant to your proposed work?','Read methods and results, not just abstract.',['Identify question, population/data, design and actual findings.','Evaluate limitations and distinguish association from causation; avoid overclaiming generalization.'],'Intermediate'),
 open('research-repro-1','RESEARCH','Reproducibility','What would you document so another student could reproduce a computation or experiment?','Think inputs, procedures and environment.',['Record versioned code or methods, data provenance and parameters where appropriate.','Document ethical access limits, randomness, uncertainty and the exact evaluation procedure.'],'Advanced'),
 open('core-ee-1','CORE_ENGINEERING','Circuit fundamentals','A 12 V ideal supply is connected to 4 Ω and 8 Ω resistors in series. Find circuit current and voltage across each.','Use Ohm’s law and conservation of voltage.',['Total R = 12 Ω and I = 1 A.','Drops are 4 V and 8 V; the sum equals 12 V.'],'Beginner','Electrical'),
 open('core-ee-2','CORE_ENGINEERING','Electrical power','Compare power dissipated by 10 Ω resistors connected separately to ideal 5 V and 10 V sources.','Use P=V²/R.',['At 5 V, 2.5 W; at 10 V, 10 W.','Doubling voltage quadruples power for constant resistance. Real ratings and safety constraints matter.'],'Intermediate','Electrical'),
 open('core-ece-1','CORE_ENGINEERING','Digital logic','Explain the difference between combinational and sequential logic. Give an example of each.','Does output depend on stored state?',['Combinational output depends on present inputs (e.g., adder).','Sequential output depends on present inputs and stored state (e.g., register).']),
 open('core-me-1','CORE_ENGINEERING','Mechanics','A 2 kg object has a net force of 6 N horizontally. Under Newtonian assumptions, what is acceleration?','Apply Newton’s second law to net force.',['a = F/m = 3 m/s² in the force direction.','Use net force, not an arbitrary applied force when other forces act.'],'Beginner','Mechanical'),
 open('core-me-2','CORE_ENGINEERING','Thermodynamics','What is the difference between heat and work in the first law for a closed system?','Both are energy transfer, not stored properties.',['Heat crosses due to temperature difference; work transfers via other mechanisms.','With work by system positive, ΔU = Q − W for a closed stationary system with negligible kinetic/potential changes.'],'Intermediate','Mechanical'),
 open('core-ce-1','CORE_ENGINEERING','Statics','A simply supported 6 m beam carries a centered vertical 12 kN point load. Find vertical reactions under ideal supports.','Use force and moment equilibrium.',['Symmetry and equilibrium give 6 kN upward at each support.','State assumptions: beam self-weight neglected and static load.'],'Beginner','Civil'),
 open('core-ce-2','CORE_ENGINEERING','Materials','Distinguish engineering stress and engineering strain in a uniaxial tensile test.','Use original area and original gauge length.',['Engineering stress = force/original cross-sectional area.','Engineering strain = extension/original gauge length; linear elasticity applies only where justified.'],'Intermediate','Civil'),
 open('core-chem-1','CORE_ENGINEERING','Mass balance','A steady non-reacting tank receives 10 kg/min and discharges one stream. What discharge gives constant mass?','Accumulation equals inflow minus outflow.',['At steady state with no other streams, discharge is 10 kg/min.','For changing inventory, accumulation must be included.'],'Beginner','Chemical'),
 open('core-ece-2','CORE_ENGINEERING','Sampling','Why must practical sampling choose an appropriate rate and anti-alias filtering?','Think bandlimited signal and frequency overlap.',['Ideal Nyquist condition requires sampling above twice highest frequency of a strictly bandlimited signal.','Anti-alias filtering limits input bandwidth; practical transition bands require margin.'],'Intermediate','Electronics')
];
// Append-only additions to the reviewed v1 library. Prior IDs, order and
// answer keys stay unchanged so existing private sessions remain comparable.
const expandedAptitude=[
 objective('apt-verbal-2','Verbal ability','Choose the sentence with correct subject–verb agreement.',['The list of tasks are ready.','The list of tasks is ready.','The list of tasks were ready.','The list of tasks have ready.'],2,'The singular subject is “list”; the intervening phrase “of tasks” does not change agreement.'),
 objective('apt-verbal-3','Verbal inference','A note says: “The workshop is limited to enrolled participants. Registration does not guarantee a seat.” What follows?',['Every registered person has a seat.','A non-enrolled person has a guaranteed seat.','Registration alone is insufficient to establish a seat.','No enrolled participant may attend.'],3,'The note explicitly distinguishes registration from confirmed seating; no seat is guaranteed by registration alone.','Intermediate'),
 objective('apt-table-2','Data interpretation','A fictional club records 12 participants Monday, 18 Tuesday and 15 Wednesday. What is the mean daily count?',['12','14','15','16'],3,'The three observations sum to 45; divide by three days to obtain 15.'),
 objective('apt-table-3','Data interpretation','Team A completed 18 of 24 fictional tasks. Team B completed 20 of 30. Which completed a greater proportion?',['Team A','Team B','Both equal','Cannot compare ratios'],1,'A completed 18/24 = 75%; B completed 20/30 ≈ 66.7%. A has the larger proportion, not the larger count.','Intermediate'),
 objective('apt-table-4','Data interpretation','In a fictional dataset, 10 of 20 cases in group A have a label and 30 of 100 in group B have it. What is the combined proportion?',['40%','33⅓%','30%','50%'],2,'Combined numerator is 40 and denominator 120; 40/120 = 1/3. Do not average group percentages without weighting.','Advanced'),
 objective('apt-order-2','Analytical reasoning','Three fictional tasks obey: X finishes before Y, and Z finishes after Y. Which order satisfies both?',['Z, X, Y','Y, X, Z','X, Y, Z','Y, Z, X'],3,'X precedes Y and Y precedes Z; the only satisfying listed order is X, Y, Z.'),
 objective('apt-logic-2','Analytical reasoning','If a fictional report is approved, it has been reviewed. A report has not been reviewed. What follows under that rule?',['It has been approved.','It has not been approved.','It may be both approved and unreviewed.','Every reviewed report is approved.'],2,'Approval implies review. The contrapositive is that not reviewed implies not approved; review alone does not imply approval.','Intermediate'),
 objective('apt-quant-2','Quantitative reasoning','A price rises by 20% from ₹500 and then falls by 20% of the new price. What is the final price?',['₹400','₹480','₹500','₹520'],2,'The new price is ₹600; a 20% decrease is ₹120, leaving ₹480. The percentage bases differ.','Intermediate'),
 objective('apt-quant-3','Quantitative reasoning','A fictional account contains ₹1,000. At simple interest of 6% per year for 2 years, with no other transactions, what is the total?',['₹1,060','₹1,100','₹1,120','₹1,123.60'],3,'Simple interest equals 1000 × 0.06 × 2 = 120; adding it to the original amount gives ₹1,120.'),
 objective('apt-code-2','Pseudocode interpretation','Pseudocode initializes sum = 0, then adds each value from [2, 5, 3] once. What is sum afterward?',['3','5','7','10'],4,'The accumulator receives three additions: 0 + 2 + 5 + 3 = 10. No actual code execution is needed.'),
 objective('apt-code-3','Pseudocode interpretation','Pseudocode sets count = 0. For each integer n in [1,2,3,4,5], if n is even, increment count. What is count?',['1','2','3','5'],2,'Only 2 and 4 meet the even condition. The counter increments twice.','Intermediate'),
 objective('apt-code-4','Pseudocode interpretation','A loop visits i = 1,2,3 and, for each i, visits j = 1 through i inclusive. It increments a counter once per pair. How many increments?',['3','5','6','9'],3,'The inner loop runs 1, 2 and 3 times respectively. The sum of visits is 6; this is a trace, not executed code.','Advanced')
];

// Tag first logic question explicitly without modifying the original reviewed bank.
const bank=Object.freeze([...aptitude,...authored].map(q=>q.id==='core-ece-1'?Object.freeze({...q,branch:'Electronics'}):q));
export const prepQuestionBank=bank;
export const objectiveQuestions=Object.freeze([...aptitude,...expandedAptitude]);
export function gradeObjective(question,answerId){
 const q=objectiveQuestions.find(x=>x.id===(typeof question==='string'?question:question?.id));const choice=String(answerId??'');
 if(!q||!q.options.some(o=>o.id===choice))return null;
 return {correct:choice===q.answerId,answerId:q.answerId,explanation:q.explanation};
}
const defense=[
 open('project-explain-1','PROJECT','Project overview','Explain the purpose of your selected project and your actual contribution.','Distinguish personal work from team work.',['Describe the actual problem, scope and intended user.','Explain what you personally implemented and what remains unverified.']),
 open('project-test-1','PROJECT','Testing and debugging','Describe one genuine test or debugging decision from your selected project.','Use a concrete observation, not a hypothetical success claim.',['State the symptom, reproduction and your hypothesis.','Explain the change and how you checked whether it helped; acknowledge untested cases.']),
 open('project-tradeoff-1','PROJECT','Trade-offs','Explain one technical decision and an alternative you considered in your selected project.','Tie the trade-off to real constraints.',['Describe the decision and alternative.','Explain cost, reliability or maintainability trade-offs; do not claim measured benefits absent evidence.'],'Intermediate'),
 open('resume-evidence-1','RESUME','Document evidence','Choose a claim from the resume you selected and explain the concrete evidence supporting it.','Only describe facts you can defend.',['State the claim in your own words.','Give a real action, artifact or outcome and explain its limits.']),
 open('resume-skill-1','RESUME','Skill depth','Choose a skill appearing in the selected resume. Explain one real example of using it and a limitation you encountered.','A listed term is not proof of mastery.',['Explain where you used or practiced the skill.','Describe an actual challenge or honestly distinguish coursework from hands-on use.']),
 open('resume-gap-1','RESUME','Clarification','Which statement in this resume could an interviewer reasonably ask you to clarify?','Separate what is written from what actually happened.',['Identify the wording and why it may be ambiguous.','Prepare a truthful clarification, including any work you did not personally do.'],'Intermediate'),
 open('opp-criteria-1','OPPORTUNITY','Requirements','Choose one explicitly supplied opportunity requirement and explain the evidence you actually have for it.','Keep mandatory and optional wording distinct.',['Quote or paraphrase the actual criterion.','Explain relevant documented evidence or acknowledge what is missing or unconfirmed.']),
 open('opp-fit-1','OPPORTUNITY','Motivation','Explain why the opportunity you selected interests you and one area you want to develop.','Use actual opportunity details rather than guessing company policy.',['Connect genuine interests or work to a supplied responsibility.','State a realistic learning goal and avoid claiming employer expectations not documented.']),
 open('opp-clarify-1','OPPORTUNITY','Questions for interviewer','Prepare two thoughtful questions about the documented opportunity.','Ask to clarify actual work, selection or learning conditions.',['Identify a genuine unknown in the supplied description.','Ask a neutral question; do not assume a round, compensation or eligibility rule.'],'Intermediate'),
];
const tech=[];
for(const role of supportedPracticeRoles.filter(r=>r!=='Full-stack Developer'))for(const level of levels){
 const ids=new Set();
 for(let round=0;round<4;round++)for(const q of practiceSet(role,level,round).questions)if(!ids.has(q.id)){ids.add(q.id);tech.push(Object.freeze({...q,category:'TECHNICAL',kind:'OPEN',level,role}));}
}
const expandedWritten=[
 open('core-ee-3','CORE_ENGINEERING','Power and energy','Explain the difference between electrical power and energy using a hypothetical load rated at a constant 40 W for two hours.','Power is energy per unit time; keep units distinct.',['Power is a rate in watts. Two hours at 40 W corresponds to 80 Wh, or 0.08 kWh.','This is an ideal paper calculation, not a measurement or instruction for connecting electrical equipment.'],'Advanced','Electrical'),
 open('core-ece-3','CORE_ENGINEERING','Digital representation','Why can a circuit using four binary bits represent only a limited number of distinct patterns?','Count the combinations, then distinguish representation from interpretation.',['Four independent binary positions yield 2⁴ = 16 patterns.','Their numeric interpretation depends on encoding; the patterns alone do not establish a particular signed representation.'],'Advanced','Electronics'),
 open('core-me-3','CORE_ENGINEERING','Mechanical measurement','Two classroom sketches describe the same length as 2.0 cm and 20 mm. Explain whether they agree and why measurement uncertainty matters.','Convert units and consider precision.',['2.0 cm and 20 mm represent the same nominal length.','Precision and uncertainty depend on the measurement method and reported resolution; equal nominal values do not prove exact equality.'],'Advanced','Mechanical'),
 open('core-ce-3','CORE_ENGINEERING','Infrastructure evidence','In a hypothetical campus accessibility study, why would a sketch of a path not be enough to approve construction?','Separate conceptual planning from professional validation.',['A sketch expresses intent but lacks verified survey, site, materials and applicable safety/accessibility evidence.','Real construction requires qualified review and relevant approvals; do not infer safe dimensions or load capacity from a sketch.'],'Advanced','Civil'),
 open('core-chem-2','CORE_ENGINEERING','Process accounting','A fictional non-reacting inventory starts at 80 abstract units, receives 25 and releases 15. What is the final inventory, assuming no other flows?','Account for accumulation using abstract units.',['Final inventory = 80 + 25 − 15 = 90 units.','The simplified balance assumes all flows are measured and no other terms exist; this is not a chemical operating procedure.'],'Intermediate','Chemical'),
 open('core-chem-3','CORE_ENGINEERING','Model assumptions','Why might a steady-state material balance not describe a changing hypothetical processing system?','Consider accumulation over a time interval.',['At steady state, accumulation is zero under the model assumptions.','When inventory changes, accumulation must be included; a balance alone does not establish process safety or validate real equipment.'],'Advanced','Chemical'),
 open('core-bio-1','CORE_ENGINEERING','Biological information','What is the difference between a biological observation and an explanation of why it occurs?','Separate the measured or recorded fact from a hypothesis.',['An observation states what was measured or seen.','An explanation proposes a mechanism and needs evidence; a pattern alone is not proof of a biological cause.'],'Beginner','Biotechnology'),
 open('core-bio-2','CORE_ENGINEERING','Research data','A fictional table has missing values for several sample observations. Why should missing values not automatically be recorded as zero?','Missing usually means unavailable, not a measured absence.',['Zero represents an actual value under a defined measurement; missing means no valid observation is available.','Report missingness, examine why values are absent and explain any justified treatment before comparison.'],'Intermediate','Biotechnology'),
 open('core-bio-3','CORE_ENGINEERING','Reproducibility','What should a student record to make a purely computational analysis of synthetic biological-style data reproducible?','Think data origin, code version, assumptions and evaluation.',['Record synthetic data generation, preprocessing, software/version, parameters and evaluation method.','State limitations and avoid claiming biological or clinical validity from synthetic results; actual sensitive or laboratory work needs authorized supervision.'],'Advanced','Biotechnology'),
 open('core-mat-1','CORE_ENGINEERING','Materials properties','Explain why density and strength are different material properties.','Mass per volume is not resistance to deformation or failure.',['Density is mass divided by volume.','Strength describes response to specified loading and test conditions; density alone does not establish strength.'],'Beginner','Materials'),
 open('core-mat-2','CORE_ENGINEERING','Property comparisons','Two fictional material tables report different test temperatures. Why is directly ranking their strength values potentially misleading?','Compare measurement conditions as well as reported values.',['Material behavior can depend on conditions, specimen and test method.','Meaningful comparison needs compatible conditions and criteria; do not select a real safety-critical material from an incompatible toy table.'],'Intermediate','Materials'),
 open('core-aero-1','CORE_ENGINEERING','Systems thinking','Why is a civilian passenger aircraft best understood as interacting subsystems rather than one isolated component?','Think of interfaces and shared requirements, not design calculations.',['Different systems serve different functions and depend on interfaces and constraints.','A local improvement may affect other requirements; professional validation evaluates the integrated civilian system.'],'Beginner','Aerospace'),
 open('core-aero-2','CORE_ENGINEERING','Documentation and assumptions','A fictional textbook drawing shows a passenger cabin layout. What evidence is missing before it could represent an actual approved design?','Distinguish a conceptual layout from certified engineering evidence.',['A conceptual drawing omits verified requirements, material/installation evidence and formal safety review.','Qualified engineers and relevant authorities would need appropriate validation; no design approval follows from a classroom sketch.'],'Intermediate','Aerospace'),
 open('core-aero-3','CORE_ENGINEERING','Evidence and uncertainty','Why should an engineer distinguish a simplified classroom model from a validated model when discussing a civilian system?','State scope, assumptions and independent verification.',['A simplified model addresses a limited question under idealized assumptions.','Validation requires applicable evidence and documented uncertainty; actual civilian system decisions require professional review, not extrapolation from a toy model.'],'Advanced','Aerospace'),
 open('hr-communication-2','HR','Clear communication','Explain a familiar coursework concept to someone without your technical background.','Use a short explanation, one analogy and check understanding.',['Explain the idea without changing its meaning or inventing results.','Use a simple example, state its limitation and invite a clarifying question.']),
 open('hr-group-2','HR','Group discussion','In a fictional group discussion, two participants disagree about which campus service to prioritize. How would you contribute constructively?','Clarify the shared problem and listen before proposing a solution.',['Summarize both viewpoints fairly, ask what evidence would help and propose a practical comparison.','Avoid interrupting or claiming consensus; reflect on whether your contribution helped the group decide.'],'Intermediate'),
 open('hr-group-3','HR','Group discussion','A fictional team is debating a proposal and has limited time. How would you communicate uncertainty and help the team reach a reasoned next step?','Separate facts, assumptions and decisions.',['Identify what is confirmed, what is unknown and why the choice matters.','Suggest a bounded next step, invite disagreement and record unresolved questions instead of presenting assumptions as certainty.'],'Advanced')
];

export const authoritativePracticeQuestions=Object.freeze([...tech,...bank,...defense,...expandedAptitude,...expandedWritten]);
const branchAliases={electrical:['electrical','electrical engineering','eee','ee','electrical and electronics engineering'],electronics:['electronics','electronics and communication engineering','ece','electronics engineering'],mechanical:['mechanical','mechanical engineering','me'],civil:['civil','civil engineering','ce'],chemical:['chemical','chemical engineering','process engineering'],biotechnology:['biotechnology','biotech','biotechnology engineering','bioengineering','biomedical engineering'],materials:['materials','materials science','materials engineering','materials science and engineering','metallurgical engineering'],aerospace:['aerospace','aerospace engineering','aeronautical engineering','aeronautics']};
export const corePracticeBranches=Object.freeze(['Electrical','Electronics','Mechanical','Civil','Chemical','Biotechnology','Materials','Aerospace']);
function branchOf(input){const value=key(input);return corePracticeBranches.find(b=>branchAliases[key(b)].includes(value))||null;}
export function interviewWeakTopics(history){
 const rows=new Map();for(const x of arr(history)){
  const id=clean(x?.questionId??x?.id),known=authoritativePracticeQuestions.find(q=>q.id===id);
  if(!known)continue;
  const status=key(x.status??x.outcome);
  // Only recorded, comparable objective answers or explicit written review
  // flags count. Empty, revealed or skipped prompts are not wrong answers.
  if(x.state&&x.state!=="ANSWERED")continue;
  const objective=known.kind==="OBJECTIVE";
  const outcome=objective?(["CORRECT","INCORRECT"].includes(x.objectiveResult)?x.objectiveResult==="CORRECT":typeof x.correct==="boolean"?x.correct:null):null;
  const explicitReview=!objective&&(x.needsReview===true||status==="needs_review"||x.selfReview==="NEEDS_PRACTICE");
  const reviewed=!objective&&(status==="reviewed"||["OK","CONFIDENT"].includes(x.selfReview));
  if(outcome===null&&!explicitReview&&!reviewed)continue;
  const topic=known.topic,r=rows.get(topic)||{topic,attempted:0,incorrect:0,needsReview:0};
  r.attempted++;if(outcome===false)r.incorrect++;if(explicitReview||outcome===false)r.needsReview++;rows.set(topic,r);
 }
 return [...rows.values()].sort((a,b)=>b.needsReview-a.needsReview||a.topic.localeCompare(b.topic));
}
const safeContext=(value,max)=>typeof value==='string'&&value.length<=max&&!/[\p{Cc}\p{Cf}\p{Cs}]/u.test(value)?value.trim():'';
export function interviewPreparationSet({category='TECHNICAL',role='',level='Beginner',round=0,profile=null,project=null,resumeReview=null,requirements='',history=[],branch=''}={}){
 const unsupported=reason=>({questions:[],category,role:clean(role)||null,level,round,setCount:0,unsupported:reason,provenance:'Reviewed practice library; not actual employer questions',context:null});
 if(!interviewPracticeCategories.some(c=>c.id===category)||!levels.includes(level)||!Number.isInteger(round)||round<0)return unsupported('Select a supported category, difficulty and practice set.');
 const chosen=clean(role)||(!profile?.exploring?clean(profile?.dreamRole):''),resolved=resolvePracticeRole(chosen);
 let candidates=[],context=null;
 if(category==='TECHNICAL'){
  const set=practiceSet(chosen,level,round);
  if(!set)return unsupported('Select a supported role; no questions are invented for unknown roles.');
  return {...set,category,questions:set.questions.map(q=>({...authoritativePracticeQuestions.find(x=>x.id===q.id)})),unsupported:null,provenance:'Reviewed role-specific practice library',context:null};
 }
 if(category==='CORE_ENGINEERING'){
  const b=branchOf(branch||profile?.branch);if(!b)return unsupported('Choose one of the reviewed engineering branches.');
  candidates=authoritativePracticeQuestions.filter(q=>q.category===category&&q.branch===b&&q.level===level);
  if(!candidates.length)return unsupported('This branch has no authored questions at the selected level.');
  context={branch:b};
 }else if(['PROJECT','RESUME','OPPORTUNITY'].includes(category)){
  if(category==='PROJECT'){
   const name=safeContext(project?.projectName??project?.name,150);
   if(!name)return unsupported('Select a project you want to defend before starting.');
   context={projectName:name,scope:'Only the selected project title is context. Claims must be confirmed by you.'};
  }else if(category==='RESUME'){
   if(!resumeReview||resumeReview.hasPdf!==true)return unsupported('Select a saved resume review before practicing resume defense.');
   context={scope:'Use the selected resume to answer; document wording is not verified experience.'};
  }else{
   const text=clean(requirements);
   if(!text||text.length>5000||/[\p{Cf}\p{Cs}]/u.test(text))return unsupported('Supply actual opportunity requirements first.');
   context={scope:'Refer to your supplied opportunity criteria; no employer-specific round is predicted.'};
  }
  candidates=defense.filter(q=>q.category===category&&q.level===level);
 }else if(category==='MIXED'){
  candidates=authoritativePracticeQuestions.filter(q=>q.level===level&&['APTITUDE','HR'].includes(q.category));
  if(resolved)candidates=[...practiceSet(chosen,level,round).questions.map(q=>tech.find(x=>x.id===q.id)),...candidates].filter(Boolean);
 }else candidates=authoritativePracticeQuestions.filter(q=>q.category===category&&q.level===level);
 if(!candidates.length)return unsupported('There are no reviewed questions for this combination. Choose another difficulty.');
 const weak=new Map(interviewWeakTopics(history).map(r=>[r.topic,r.needsReview]));candidates=[...candidates].sort((a,b)=>(weak.get(b.topic)||0)-(weak.get(a.topic)||0));
 const start=round%candidates.length;
 return {category,role:resolved?.label||null,level,round,setCount:candidates.length,questions:Array.from({length:Math.min(3,candidates.length)},(_,i)=>candidates[(start+i)%candidates.length]),unsupported:null,provenance:'Authored practice questions; not actual employer rounds',context};
}
export function interviewPlan({profile=null,role='',category='MIXED',minutes=null,history=[]}={}){
 const budget=Number.isInteger(minutes)&&minutes>=5&&minutes<=240?minutes:null;
 const chosen=resolvePracticeRole(clean(role)||(!profile?.exploring?clean(profile?.dreamRole):'')),weak=interviewWeakTopics(history).find(t=>t.needsReview>0);
 const year=key(profile?.currentYear??profile?.academicYear??profile?.year);
 const stage=/^(?:1|1st|first)(?: year)?$/.test(year)?1:/^(?:2|2nd|second)(?: year)?$/.test(year)?2:/^(?:3|3rd|third)(?: year)?$/.test(year)?3:/^(?:4|4th|fourth|final)(?: year)?$/.test(year)?4:0;
 const stageFirst=[
  ["Practice a clear answer independently","Begin with a topic you choose, not a guessed readiness level."],
  ["Practice one foundational explanation","Use a concrete coursework or learning example; internships are not expected."],
  ["Explain one practical decision","Connect a concept to coursework or a small actual project; do not force project experience."],
  ["Practice defending an actual contribution","Use one genuine project, course or lab example and explain the evidence and limitations."],
  ["Practice a role or opportunity answer","Prioritize documented requirements, actual resume/project claims and a clear explanation; this is not a placement prediction."]
 ][stage];
 const tasks=[
  {title:weak?"Revisit "+weak.topic:stageFirst[0],reason:weak?"Based on an actual recorded incorrect answer or review flag.":stageFirst[1],path:"/interview-prep"},
  {title:chosen?"Review "+chosen.label+" fundamentals":category==="RESEARCH"?"Clarify a research question":"Choose a practice topic",reason:chosen?"The role was explicitly selected or recorded.":"No target role is assumed.",path:chosen?"/resources":"/interview-prep"},
  {title:"Reflect and choose one improvement",reason:"Record only what you actually practiced; do not infer interview readiness.",path:"/interview-prep"}
 ];
 const allocation=budget===null?[null,null,null]:budget<10?[budget]:[Math.floor(budget*.5),Math.floor(budget*.3),budget-Math.floor(budget*.5)-Math.floor(budget*.3)];
 return tasks.slice(0,allocation.length).map((task,i)=>({...task,minutes:allocation[i]}));
}
