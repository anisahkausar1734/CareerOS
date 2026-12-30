import test from "node:test";
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
const source=readFileSync(new URL("../src/pages/LearningResourcesPage.jsx",import.meta.url),"utf8");
test("default Learning Resources search removes repeated explanatory copy, retains contextual accuracy and privacy",()=>{
 assert.doesNotMatch(source,/Search across \{rows.length\} reviewed technical topics/);
 assert.doesNotMatch(source,/Difficulty describes the suggested study scope/);
 const start=source.indexOf('<details className="career-clarity-disclosure">'),end=source.indexOf("</details>",start);
 const filters=source.slice(start,end);
 assert.match(filters,/Difficulty is a suggested study level/);assert.match(filters,/Minutes estimate one sample activity, not the whole resource or mastery/);
 const details=source.slice(source.indexOf('className={card+" career-clarity-stack text-sm"}'));
 assert.match(details,/How recommendations are chosen/);assert.match(details,/No personal profile, private roadmap or search text you enter is attached/);
 assert.match(source,/Optional video discovery · Unranked/);assert.match(source,/referrerPolicy="no-referrer"/);
});
