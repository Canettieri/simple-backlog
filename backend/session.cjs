'use strict';
// Edge can hand off its window to another process and exit successfully.
// The local service must survive that hand-off until the UI stops responding.
class BrowserSession {
  constructor({now=Date.now,startupMs=60_000,idleMs=30_000}={}){
    this.now=now;this.startupMs=startupMs;this.idleMs=idleMs;
    this.started=now();this.lastSeen=null;this.exited=false;this.exitCode=0;
  }
  pulse(){this.lastSeen=this.now()}
  browserExited(code){this.exited=true;this.exitCode=code||0}
  outcome(){
    if(!this.exited)return null;
    if(this.lastSeen===null)return this.now()-this.started>=this.startupMs?{code:this.exitCode||1,reason:'Edge closed before the interface connected.'}:null;
    return this.now()-this.lastSeen>=this.idleMs?{code:0,reason:'Interface closed.'}:null;
  }
}
module.exports={BrowserSession};