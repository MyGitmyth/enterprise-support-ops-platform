import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createDemo} from '../src/demo.js';
test("fault, incident, stale version, recovery and audit",async()=>{
 const a=createDemo();
 const view=await a.scenario("TRANSACTION_TIMEOUT");
 assert.equal(view.snapshot.services[2].status,"DEGRADED");
 const r=await a.create({title:"Test timeout",service:"transaction-processor",severity:"P1",description:"Fictional fault"});
 assert.equal((await a.summary()).critical,1);
 await assert.rejects(a.transition(r.id,{status:"CLOSED",version:0,note:"invalid"}));
 let i=await a.transition(r.id,{status:"INVESTIGATING",version:0,note:"Investigated"});
 await assert.rejects(a.transition(r.id,{status:"RESOLVED",version:0,note:"stale"}));
 assert.equal((await a.scenario("RECOVERED")).snapshot.services[2].status,"HEALTHY");
 i=await a.transition(r.id,{status:"RESOLVED",version:i.version,note:"Recovered"});
 assert.equal(i.status,"RESOLVED");assert.equal((await a.audit(r.id)).length,3);
});
test("viewer restrictions and admin account creation",async()=>{
 const a=createDemo();await a.login("viewer");
 await assert.rejects(a.scenario("TRANSACTION_TIMEOUT"));
 await assert.rejects(a.users());
 await a.login("admin");
 assert.equal((await a.createUser({username:"example",password:"fictional-test",role:"VIEWER"})).role,"VIEWER");
 assert.equal((await a.users()).length,4);
});
