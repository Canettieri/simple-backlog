'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const http=require('node:http');
const {BrowserSession}=require('../backend/session.cjs');
const {createServer}=require('../backend/server.cjs');
const {LibraryStore}=require('../backend/store.cjs');
test('Edge exit during hand-off does not close a connecting or active interface',()=>{
  let now=0;const s=new BrowserSession({now:()=>now,startupMs:60_000,idleMs:30_000});
  s.browserExited(0);
  now=10_000;assert.equal(s.outcome(),null);
  s.pulse();
  for(now=15_000;now<=150_000;now+=5000){s.pulse();assert.equal(s.outcome(),null)}
  now=179_999;assert.equal(s.outcome(),null);
  now=180_000;assert.equal(s.outcome().code,0);
});
test('a failed startup is detected after grace period, not immediately',()=>{
  let now=0;const s=new BrowserSession({now:()=>now});
  s.browserExited(0);now=59_999;assert.equal(s.outcome(),null);
  now=60_000;assert.equal(s.outcome().code,1);
});
test('active browser is not stopped when UI is temporarily idle',()=>{
  let now=0;const s=new BrowserSession({now:()=>now});
  s.pulse();now=600_000;assert.equal(s.outcome(),null);
});
test('heartbeat is accessible only to the authenticated local interface',async()=>{
  const store=new LibraryStore(':memory:',{demo:true});let pulses=0;
  const {server,token}=createServer(store,{onPulse:()=>pulses++});
  const socketPath=process.platform==='win32'?'\\\\.\\pipe\\simple-backlog-session-'+process.pid:require('node:path').join(require('node:os').tmpdir(),'slb-'+process.pid+'-'+require('node:crypto').randomBytes(6).toString('hex')+'.sock');
  await new Promise((res,rej)=>{server.once('error',rej);server.listen(socketPath,res)});
  const req=(auth)=>new Promise((res,rej)=>{
    const r=http.request({socketPath,path:'/api/session/pulse',headers:{Host:'127.0.0.1',...(auth?{Authorization:'Bearer '+token}:{})}},x=>{x.resume();x.on('end',()=>res(x.statusCode))});r.on('error',rej);r.end();
  });
  try{assert.equal(await req(false),401);assert.equal(pulses,0);assert.equal(await req(true),200);assert.equal(pulses,1)}
  finally{await new Promise(res=>server.close(res));store.close()}
});