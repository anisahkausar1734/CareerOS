import {test} from "node:test";
import assert from "node:assert/strict";
import {confirmationOptions,onceDecision} from "../src/components/confirmation/dialogContract.js";

test("compact messages retain all explanatory consequences",()=>{
 const input="Delete this saved conversation? Its linked saved answers remain in CareerOS.";
 const options=confirmationOptions(input);
 assert.equal(options.title+" "+options.message,input);
 assert.equal(options.confirmLabel,"Delete");
 assert.equal(options.danger,true);
 assert.equal(confirmationOptions({title:"Delete PDF?",message:"Active database only.",details:"Backups remain.",confirmLabel:"Delete",danger:true}).details,"Backups remain.");
});
test("the decision resolves once and fails closed when stale",()=>{
 const calls=[];
 const finish=onceDecision(x=>calls.push(x),x=>x);
 finish(false);finish(true);assert.deepEqual(calls,[false]);
 const stale=onceDecision(x=>calls.push(x),()=>false);
 stale(true);stale(true);assert.deepEqual(calls,[false,false]);
});
