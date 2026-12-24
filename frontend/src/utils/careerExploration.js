// Small starter tasks for exploration, not job-readiness measurements.
const directions=[
 ["Backend Engineer","Design APIs, databases and service behavior.","Programming, SQL, API design","Sketch a study-tracker API with three endpoints; explain how you would validate input."],
 ["Frontend Engineer","Design usable, accessible interfaces.","HTML, CSS, JavaScript","Build a responsive form and test it with a keyboard."],
 ["Full-stack Engineer","Connect user interfaces, APIs and stored data.","Web fundamentals, APIs, SQL","Sketch both sides of a study tracker and how its data flows."],
 ["Software Engineer","Solve problems and design maintainable software.","Programming, data structures, Git","Write a tiny command-line task list and test two edge cases."],
 ["AI/ML Engineer","Build and evaluate predictive models.","Python, statistics, data preparation","Compare a simple prediction baseline and a small model on synthetic data."],
 ["Data Scientist","Investigate data and explain uncertainty.","Python or R, statistics, visualization","Pose a question about a public dataset and plot a result with limitations."],
 ["Data Analyst","Turn data into useful reports and insights.","SQL, spreadsheets, statistics","Summarize a fictional dataset and make a chart explaining one trend."],
 ["Data Engineer","Move, validate and organize data reliably.","Python, SQL, data modeling","Transform a small CSV and reject invalid rows with clear errors."],
 ["DevOps Engineer","Automate repeatable builds and reliable deployments.","Linux, Git, scripting","Write a local script to run tests and report a failing command."],
 ["Cybersecurity Engineer","Protect systems by evaluating and reducing risks.","Networking, Linux, access control","Draw a threat model for your own toy app and propose access-control checks."],
 ["Mobile Engineer","Build applications for mobile devices.","Programming, mobile UI, testing","Sketch an offline-friendly study checklist and its error states."]
];
const careerPaths=Object.freeze({
 "Backend Engineer":"API development, database-backed services, platform development",
 "Frontend Engineer":"Web interfaces, accessibility engineering, UI development",
 "Full-stack Engineer":"End-to-end web applications, product engineering",
 "Software Engineer":"Application development, systems and service development",
 "AI/ML Engineer":"Applied machine learning, model evaluation, ML systems",
 "Data Scientist":"Statistical modeling, experimentation, applied data science",
 "Data Analyst":"Reporting, business intelligence, data exploration",
 "Data Engineer":"Data pipelines, warehouse and platform engineering",
 "DevOps Engineer":"Build automation, infrastructure reliability, platform operations",
 "Cybersecurity Engineer":"Application security, security operations, risk assessment",
 "Mobile Engineer":"Mobile application engineering, offline/mobile UX"
});
export function explorationDirections(supportedRoles){
 const supported=Array.isArray(supportedRoles)?new Set(supportedRoles):null;
 return directions.filter(([title])=>!supported||supported.has(title)).map(([title,description,foundations,task])=>({title,description,foundations,task,careerPaths:careerPaths[title]}));
}
export function explorationPair(available,first,second){
 const left=available.find(d=>d.title===first)||available[0];
 const right=available.find(d=>d.title===second&&d.title!==left?.title)||available.find(d=>d.title!==left?.title);
 return [left,right].filter(Boolean);
}
