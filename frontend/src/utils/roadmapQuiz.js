import {skillKey} from "./skillDevelopment.js";
// Short, stable foundational concepts. No exam score, generated assessment,
// personal answers, or external service. Wrong answers get a useful explanation.
const q=(question,choices,answer,explanation)=>({question,choices,answer,explanation});
const bank={
 sql:q("Which clause filters rows before grouping in a SELECT query?",["ORDER BY","WHERE","SELECT DISTINCT"],1,"WHERE selects rows before grouping. ORDER BY sorts the result, while DISTINCT removes duplicate result rows."),
 "relational databases":q("What is the purpose of a foreign key?",["Reference a key in a related table","Sort a table automatically","Encrypt every column"],0,"A foreign key constrains a relationship to an existing referenced key (subject to its nullability and constraint rules)."),
 git:q("What does a Git commit represent?",["A deployment to production","A deleted remote repository","A snapshot of staged changes and its metadata"],2,"A commit records staged content and metadata; it is local until you share it."),
 testing:q("A function accepts integers 1–10 inclusive. Which set covers both valid boundaries and just-outside inputs?",["1, 10, 0, 11","5, 6, 7, 8","Only 1"],0,"1 and 10 are the valid boundaries; 0 and 11 are just outside them. This catches off-by-one errors."),
 dsa:q("How many items may a linear search inspect in the worst case for n items?",["1","n","log₂ n"],1,"If the item is at the end or absent, linear search may inspect all n items."),
 html:q("Which element provides a native action control that supports keyboard interaction?",["A plain span","A static image","A button"],2,"A native button has keyboard and accessibility behavior by default."),
 css:q("In the default content-box model, what is added outside the specified content width?",["Padding and border","Only text color","The element's font family"],0,"Padding and border add to content width. With border-box, the specified width includes them."),
 javascript:q("What does a function return if it reaches the end without a return statement?",["Always zero","undefined","Always null"],1,"In JavaScript a function without an explicit returned value yields undefined."),
 python:q("In Python, what is len([2, 4, 6])?",["6","2","3"],2,"len returns the number of elements, not their sum or last value."),
 java:q("Which Java type holds either true or false?",["boolean","int","String"],0,"boolean is the primitive logical type."),
 "rest apis":q("Which HTTP status is commonly appropriate when a new resource is created successfully?",["404 Not Found","201 Created","500 Internal Server Error"],1,"201 indicates that a request created a resource; 404 and 500 are error responses."),
 http:q("What does HTTP 404 mean?",["Request successful","Authentication necessarily succeeded","Requested resource not found"],2,"404 reports that the requested resource was not found; it does not by itself establish authentication."),
 "authentication & authorization":q("A user signs in successfully but tries to read another user's private record. What must still be checked?",["Whether that user is authorized for the record","Only whether the button is hidden","Only whether the browser is new"],0,"Authentication identifies an account; authorization must separately enforce access to each private record on the server."),
 statistics:q("Which statistic is generally more resistant to a single extreme outlier?",["Arithmetic mean","Median","Sum"],1,"The median is based on ordered position, so one extreme value usually affects it less than the mean."),
 "data preprocessing":q("Before transforming a dataset, what is useful to inspect?",["Only file name","Only chart colors","Missing values, types and duplicates"],2,"These checks reveal data quality issues and help choose appropriate transformations."),
 "machine learning":q("Why reserve a held-out test set?",["To evaluate on data not used to fit the model","To guarantee perfect predictions","To replace training data"],0,"A held-out test set estimates generalization; it should not be used repeatedly to tune the model."),
 "model evaluation":q("For a binary classifier, what does precision measure?",["All negatives divided by all examples","True positives divided by predicted positives","Training time"],1,"Precision = TP / (TP + FP), when there are predicted positives."),
 docker:q("Which best describes an image and container?",["They are identical to a physical server","An image is always a running process","A container is a runnable instance of an image"],2,"Images describe packaged files/configuration; containers are instances that can run from them."),
 accessibility:q("Why test a page using only the keyboard?",["To verify keyboard users can navigate and activate controls","To prove every accessibility requirement","To make pointer input faster"],0,"Keyboard tests help assess focus and activation, but do not by themselves establish complete accessibility."),
 networking:q("What is the main purpose of DNS?",["Compress every packet","Resolve names to records such as IP addresses","Replace application authentication"],1,"DNS maps names to resource records such as A and AAAA addresses; it does not authenticate application users."),
 "data visualization":q("Which makes a chart easier to interpret?",["Remove axis labels","Change values to match a preferred conclusion","Label units and use a suitable scale"],2,"Clear units and appropriate scales help readers interpret values and avoid misleading comparisons."),
};
const project=q("What makes a small project easier for someone else to review?",["A reproducible example, test, and clear README","A title with no code or result","A claimed score without evidence"],0,"Reproducible examples and tests help others understand what worked and what did not; they do not by themselves prove proficiency.");
const review=q("Which is useful evidence of independent understanding?",["Number of tutorials watched","Explain and reproduce a result or fix with its limitations","An unverified skill rating"],1,"Being able to explain and reproduce work is more useful evidence than a self-rating.");
export function practiceQuiz(item){
 // For partial actions, avoid quizzing material not yet covered. A small
 // reflection prompt is available, but technical questions appear after the
 // actual milestone is checked.
 if(!item.final)return null;
 if(item.step.category==="project")return project;
 if(item.step.category==="review")return review;
 const key=skillKey(item.step.title.replace(/^Practice\s+/i,""));
 return Object.hasOwn(bank,key)?bank[key]:null;
}
