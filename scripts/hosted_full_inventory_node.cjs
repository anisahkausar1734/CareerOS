"use strict";
// Read-only planner bridge: input is projected by the Java Mongo driver, not mongosh.
// Never print input, record values or raw parser/driver errors.
const {plan}=require('./hosted_full_cleanup_plan.cjs');
const chunks=[];let size=0;
process.stdin.on('data',chunk=>{size+=chunk.length;if(size>2*1024*1024){console.error('FULL_CLEANUP_REFUSED:INPUT_BOUND');process.exit(1);}chunks.push(chunk);});
process.stdin.on('end',()=>{
 try{const {inventory,options}=JSON.parse(Buffer.concat(chunks).toString('utf8'));console.log(JSON.stringify(plan(inventory,options)));}
 catch(e){const message=String(e?.message||'');console.error(/^FULL_CLEANUP_REFUSED:[A-Z_]+$/.test(message)?message:'FULL_CLEANUP_REFUSED:INVALID_INPUT');process.exitCode=1;}
});
