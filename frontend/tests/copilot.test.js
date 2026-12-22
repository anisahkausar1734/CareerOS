import {test} from "node:test";
import assert from "node:assert/strict";
import {copilotSuggestions,safeCopilotLink,copilotError} from "../src/utils/copilot.js";
test("original five prompts are preserved",()=>assert.deepEqual(copilotSuggestions,["Why am I not getting interviews?","What skills should I learn next?","How can I reach my dream company?","How strong is my profile?","What projects should I build?"]));
test("only known internal navigation paths are allowed",()=>{assert.equal(safeCopilotLink({label:"Projects",path:"/projects"}),true);for(const path of ["https://evil.test","//evil.test","/admin","javascript:alert(1)","/projects?email=x"])assert.equal(safeCopilotLink({label:"Unsafe",path}),false);});
test("errors do not invent answers",()=>{assert.match(copilotError({response:{status:401}}),/sign in/);assert.match(copilotError({}),/No answer was invented/);});
