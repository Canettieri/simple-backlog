'use strict';
const fs=require('node:fs');
const fsp=fs.promises;
const path=require('node:path');
const crypto=require('node:crypto');
const {StoreError}=require('./store.cjs');
const {identity,applyEdit,applyAdd,catalogSearch,uuid,key}=require('./sync.cjs');
const {dpapi}=require('./credentials.cjs');
const clientId='3f2c90e1-fb88-4a47-8287-6d407311f1f2';
const authority='https://login.microsoftonline.com/consumers/oauth2/v2.0';
const graph='https://graph.microsoft.com/v1.0';
const scope='https://graph.microsoft.com/Files.ReadWrite.AppFolder offline_access';
const maxUpload=250_000_000;
const check=(ok,message,status=400)=>{if(!ok)throw new StoreError(message,status)};
const clientIdValid=id=>typeof id==='string'&&/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/i.test(id);
const validSecret=s=>typeof s==='string'&&s.length>0&&s.length<=32000;
const day=d=>[d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-');
const backupName=now=>'simple-backlog-cloud-'+now.toISOString().replace(/[-:]/g,'').replace('.','-')+'-'+crypto.randomBytes(8).toString('hex')+'.slbbackup';
const validationLink=value=>{try{const u=new URL(value);return u.protocol==='https:'&&!u.username&&!u.password&&!u.port&&['microsoft.com','www.microsoft.com'].includes(u.hostname)&&['/link','/devicelogin'].includes(u.pathname.toLowerCase())&&!u.search&&!u.hash?u.href:null}catch{return null}};
class OneDriveVault{
 constructor(file,crypt=dpapi){this.file=file;this.crypt=crypt}
 load(){if(!fs.existsSync(this.file))return null;const data=JSON.parse(this.crypt('unprotect',fs.readFileSync(this.file)).toString('utf8'));check(clientIdValid(data.clientId)&&validSecret(data.refreshToken),'Invalid saved OneDrive connection');return data}
 save(data){check(clientIdValid(data.clientId)&&validSecret(data.refreshToken),'Invalid OneDrive connection');const encrypted=this.crypt('protect',Buffer.from(JSON.stringify({clientId:data.clientId,refreshToken:data.refreshToken})));fs.mkdirSync(path.dirname(this.file),{recursive:true});const tmp=this.file+'.tmp';try{fs.writeFileSync(tmp,encrypted,{mode:0o600});fs.renameSync(tmp,this.file)}finally{if(fs.existsSync(tmp))fs.unlinkSync(tmp)}}
 clear(){try{fs.unlinkSync(this.file)}catch(e){if(e.code!=='ENOENT')throw e}}
}
class OneDriveBackup{
 constructor(backups,{root,vault,fetcher=fetch,now=()=>new Date(),clock=()=>Date.now()}={}){
  this.backups=backups;this.root=path.resolve(root);this.vault=vault;this.fetcher=fetcher;this.now=now;this.clock=clock;this.configFile=path.join(this.root,'onedrive-settings.json');
  this.config=this.loadConfig();this.pending=null;this.access=null;this.running=null;this.authBusy=false;this.needsReconnect=false;this.error=null;this.interval=null;this.stopped=false;this.syncLastSuccess=null;this.syncPendingCount=0;this.syncLastCheck=null;
  try{this.connection=vault.load();if(this.connection&&this.connection.clientId.toLowerCase()!==clientId)this.needsReconnect=true}catch{this.connection=null;this.error='onedrive_vault'}
 }
 loadConfig(){const defaults={automatic:false,lastAuto:null,lastRevision:null,lastBackup:null,syncEnabled:false,syncRevision:null};try{const c=JSON.parse(fs.readFileSync(this.configFile,'utf8'));return{automatic:c.automatic===true,lastAuto:typeof c.lastAuto==='string'?c.lastAuto:null,lastRevision:typeof c.lastRevision==='string'?c.lastRevision:null,lastBackup:typeof c.lastBackup==='string'?c.lastBackup:null,syncEnabled:c.syncEnabled===true,syncRevision:typeof c.syncRevision==='string'?c.syncRevision:null}}catch{return defaults}}
 saveConfig(){fs.mkdirSync(this.root,{recursive:true});const tmp=this.configFile+'.tmp';try{fs.writeFileSync(tmp,JSON.stringify(this.config,null,2),{mode:0o600});fs.renameSync(tmp,this.configFile)}finally{if(fs.existsSync(tmp))fs.unlinkSync(tmp)}}
 status(){const syncEnabled=!!this.connection&&!this.needsReconnect&&this.config.syncEnabled===true;return{supported:true,connected:!!this.connection&&!this.needsReconnect,needsReconnect:this.needsReconnect,automatic:!!this.connection&&!this.needsReconnect&&this.config.automatic,lastBackup:this.config.lastBackup,error:this.error,busy:!!this.running||this.authBusy,clientId:this.connection?.clientId||null,syncEnabled,syncBusy:!!this.syncRunning,syncError:this.syncError||null,syncLastSuccess:this.syncLastSuccess,syncLastCheck:this.syncLastCheck,syncPendingCount:this.syncPendingCount,syncLocalPending:syncEnabled&&this.config.syncRevision!==this.backups.store.setting('data_revision')}}
 async request(url,options={},timeout=30_000){try{return await this.fetcher(url,{...options,redirect:'error',signal:AbortSignal.timeout(timeout)})}catch{throw new StoreError('onedrive_network',503)}}
 async oauth(endpoint,data){const res=await this.request(authority+'/'+endpoint,{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams(data)});let json;try{json=await res.json()}catch{throw new StoreError('onedrive_auth',502)}return{ok:res.ok,json}}
 async begin(){check(!this.stopped&&!this.running&&!this.authBusy,'onedrive_busy',409);check(!this.connection||this.needsReconnect,'onedrive_already_connected',409);this.authBusy=true;this.pending=null;try{
  const {ok,json}=await this.oauth('devicecode',{client_id:clientId,scope});check(ok,'onedrive_registration',400);const url=validationLink(json.verification_uri);
  check(validSecret(json.device_code)&&typeof json.user_code==='string'&&/^[A-Z0-9-]{4,20}$/i.test(json.user_code)&&url&&Number.isFinite(json.expires_in)&&json.expires_in>0&&json.expires_in<=3600,'onedrive_auth',502);
  const interval=Math.max(5,Math.min(60,Math.ceil(Number(json.interval)||5)));this.pending={clientId,deviceCode:json.device_code,expires:this.clock()+json.expires_in*1000,interval,next:this.clock()+interval*1000};this.error=null;
  return{userCode:json.user_code,verificationUrl:url,interval,expiresIn:json.expires_in};
 }finally{this.authBusy=false}}
 async poll(){const p=this.pending;check(p&&!this.stopped,'onedrive_expired',409);check(!this.authBusy&&!this.running,'onedrive_busy',409);
  if(this.clock()>=p.expires){this.pending=null;throw new StoreError('onedrive_expired',409)}if(this.clock()<p.next)return{pending:true,retryAfter:Math.ceil((p.next-this.clock())/1000)};
  this.authBusy=true;try{const {ok,json}=await this.oauth('token',{grant_type:'urn:ietf:params:oauth:grant-type:device_code',client_id:p.clientId,device_code:p.deviceCode});
   if(this.pending!==p||this.stopped)throw new StoreError('onedrive_expired',409);
   if(!ok){if(json.error==='authorization_pending'||json.error==='slow_down'){if(json.error==='slow_down')p.interval=Math.min(120,p.interval+5);p.next=this.clock()+p.interval*1000;return{pending:true,retryAfter:p.interval}}this.pending=null;throw new StoreError(json.error==='authorization_declined'||json.error==='access_denied'?'onedrive_denied':json.error==='expired_token'?'onedrive_expired':'onedrive_auth',400)}
   const token=this.parseToken(json);check(validSecret(json.refresh_token),'onedrive_auth',502);
   await this.appFolder(token.accessToken);
   if(this.pending!==p||this.stopped)throw new StoreError('onedrive_expired',409);
   const connection={clientId:p.clientId,refreshToken:json.refresh_token};try{this.vault.save(connection)}catch{throw new StoreError('onedrive_vault',503)}
   this.connection=connection;this.access=token;this.pending=null;this.needsReconnect=false;this.config={automatic:false,lastAuto:null,lastRevision:null,lastBackup:null,syncEnabled:false,syncRevision:null};this.saveConfig();this.error=null;return{connected:true,status:this.status()};
  }finally{this.authBusy=false}}
 cancel(){this.pending=null;return this.status()}
 parseToken(json){check(validSecret(json.access_token)&&Number.isFinite(Number(json.expires_in))&&Number(json.expires_in)>0&&String(json.token_type).toLowerCase()==='bearer','onedrive_auth',502);return{accessToken:json.access_token,expires:this.clock()+Math.min(86400,Number(json.expires_in))*1000}}
 async accessToken(){check(this.connection&&!this.needsReconnect,'onedrive_not_connected',409);if(this.access&&this.access.expires>this.clock()+60_000)return this.access.accessToken;
  const c=this.connection,{ok,json}=await this.oauth('token',{grant_type:'refresh_token',client_id:c.clientId,refresh_token:c.refreshToken,scope});
  if(!ok){if(['invalid_grant','interaction_required','invalid_client'].includes(json.error)){this.needsReconnect=true;this.access=null;throw new StoreError('onedrive_reconnect',409)}throw new StoreError('onedrive_auth',503)}
  const token=this.parseToken(json);if(validSecret(json.refresh_token)&&json.refresh_token!==c.refreshToken){const updated={clientId:c.clientId,refreshToken:json.refresh_token};try{this.vault.save(updated)}catch{throw new StoreError('onedrive_vault',503)}this.connection=updated}this.access=token;return token.accessToken
 }
 async appFolder(token){const res=await this.request(graph+'/me/drive/special/approot',{headers:{Authorization:'Bearer '+token}});if(!res.ok)this.graphError(res.status);let folder;try{folder=await res.json()}catch{throw new StoreError('onedrive_response',502)}check(folder&&typeof folder.id==='string'&&folder.id.length>0&&folder.id.length<=512&&folder.folder,'onedrive_response',502);return folder.id}
 graphError(status){if(status===401){this.access=null;throw new StoreError('onedrive_auth',503)}if(status===403)throw new StoreError('onedrive_permission',403);if(status===429)throw new StoreError('onedrive_rate_limit',429);if(status===507)throw new StoreError('onedrive_quota',507);throw new StoreError('onedrive_upload',502)}
 async upload(file,name){const stat=await fsp.lstat(file);check(stat.isFile()&&!stat.isSymbolicLink()&&stat.size>0,'onedrive_upload');check(stat.size<=maxUpload,'onedrive_size',413);
  const token=await this.accessToken(),folder=await this.appFolder(token);const body=fs.createReadStream(file);
  try{const url=graph+'/me/drive/items/'+encodeURIComponent(folder)+':/'+encodeURIComponent(name)+':/content';
   const res=await this.request(url,{method:'PUT',headers:{Authorization:'Bearer '+token,'Content-Type':'application/octet-stream','Content-Length':String(stat.size)},body,duplex:'half'},120_000);
   if(!res.ok)this.graphError(res.status);let result;try{result=await res.json()}catch{throw new StoreError('onedrive_response',502)}check(typeof result.id==='string'&&result.name===name&&result.size===stat.size,'onedrive_response',502);return{bytes:stat.size,name}
  }finally{body.destroy()}
 }
 invalidate(){this.config.lastRevision=null;this.config.lastAuto=null;this.saveConfig()}
 settings(automatic){check(!this.running&&!this.authBusy,'onedrive_busy',409);check(this.connection&&!this.needsReconnect,'onedrive_not_connected',409);check(typeof automatic==='boolean','onedrive_settings');this.config.automatic=automatic;this.saveConfig();return this.status()}
 disconnect(){check(!this.running&&!this.authBusy,'onedrive_busy',409);try{this.vault.clear()}catch{throw new StoreError('onedrive_vault',503)}this.pending=null;this.access=null;this.connection=null;this.needsReconnect=false;this.config={automatic:false,lastAuto:null,lastRevision:null,lastBackup:null,syncEnabled:false,syncRevision:null};this.saveConfig();this.error=null;return this.status()}
 async create(automatic=false){check(!this.stopped&&this.connection&&!this.needsReconnect,'onedrive_not_connected',409);check(!this.running&&!this.authBusy&&!this.backups.running,'onedrive_busy',409);
  const promise=this.backups.run(async()=>{let stage;try{stage=await this.backups.staging();const name=backupName(this.now()),file=path.join(stage,name);const result=await this.backups.create(file,automatic?'auto':'manual',{cloud:true});const uploaded=await this.upload(file,name);
   this.config.lastBackup=result.createdAt;this.config.lastRevision=result.revision;if(automatic)this.config.lastAuto=day(this.now());this.saveConfig();this.error=null;return{...uploaded,createdAt:result.createdAt,credentialsIncluded:result.credentialsIncluded,status:this.status()}
  }catch(e){this.error=e instanceof StoreError&&e.message.startsWith('onedrive_')?e.message:'onedrive_backup';throw new StoreError(this.error,e.status||500)}finally{await this.backups.clean(stage)}});
  this.running=promise;try{return await promise}finally{if(this.running===promise)this.running=null}
 }
 async auto(){if(this.stopped||!this.config.automatic||!this.connection||this.needsReconnect||this.running||this.authBusy||this.backups.running||!this.backups.store.list().length||this.config.lastAuto===day(this.now())||this.config.lastRevision===this.backups.store.setting('data_revision'))return{skipped:true};
  // Retry transient failures on a later interval, not on every library change.
  if(this.retryAfter&&this.clock()<this.retryAfter)return{skipped:true};
  try{return await this.create(true)}catch{this.retryAfter=this.clock()+15*60*1000;return{error:this.error}}
 }
 syncSettings(enabled){check(!this.running&&!this.authBusy,'onedrive_busy',409);check(this.connection&&!this.needsReconnect&&typeof enabled==='boolean','onedrive_not_connected',409);this.config.syncEnabled=enabled;this.config.syncRevision=null;this.syncError=null;this.syncLastSuccess=null;this.syncPendingCount=0;this.saveConfig();return this.status()}
 async listFiles(token,folder){
  let url=graph+'/me/drive/items/'+encodeURIComponent(folder)+'/children?$select=id,name,size,file',items=[],seen=new Set();
  while(url){const u=new URL(url);check(u.origin==='https://graph.microsoft.com'&&u.pathname.startsWith('/v1.0/')&&!seen.has(url)&&seen.size<500,'onedrive_response',502);seen.add(url);const res=await this.request(url,{headers:{Authorization:'Bearer '+token}});if(!res.ok)this.graphError(res.status);const j=await res.json();check(Array.isArray(j.value),'onedrive_response',502);items.push(...j.value.filter(x=>x.file&&typeof x.id==='string'&&typeof x.name==='string'));url=j['@odata.nextLink']||null}
  return items;
 }
 async readEdit(token,item){
  check(Number.isSafeInteger(item.size)&&item.size>0&&item.size<=1_500_000,'sync_invalid',400);
  let url=graph+'/me/drive/items/'+encodeURIComponent(item.id)+'/content';
  for(let i=0;i<6;i++){
   const u=new URL(url);check(u.protocol==='https:'&&!u.username&&!u.password&&!u.port,'onedrive_response',502);
   let res;try{res=await this.fetcher(url,{headers:i===0?{Authorization:'Bearer '+token}:{},redirect:'manual',signal:AbortSignal.timeout(30_000)})}catch{throw new StoreError('onedrive_network',503)}
   if([301,302,303,307,308].includes(res.status)){url=new URL(res.headers.get('location'),url).href;continue}
   if(!res.ok)this.graphError(res.status);
   let chunks=[],size=0;for await(const b of res.body){size+=b.length;check(size<=item.size,'sync_invalid',400);chunks.push(b)}check(size===item.size,'sync_invalid',400);
   try{return JSON.parse(Buffer.concat(chunks).toString('utf8'))}catch{throw new StoreError('sync_invalid',400)}
  }throw new StoreError('onedrive_response',502)
 }
 async syncNow(){
  check(this.connection&&!this.needsReconnect&&this.config.syncEnabled,'onedrive_not_connected',409);
  if(this.syncRunning)await this.syncRunning;
  else if(this.running||this.backups.running||this.authBusy)throw new StoreError('onedrive_busy',409);
  else await this.sync();
  return this.status();
 }
 async sync(){
  if(this.stopped||!this.config.syncEnabled||!this.connection||this.needsReconnect||this.running||this.authBusy||this.backups.running)return;
  this.syncLastCheck=this.now().toISOString();this.syncPendingCount=0;
  const promise=this.backups.run(async()=>{let stage;try{
   const store=this.backups.store,libraryId=identity(store),token=await this.accessToken(),folder=await this.appFolder(token),items=await this.listFiles(token,folder);
   const name='slb-sync-'+libraryId+'.slbbackup';
   // A different library on this account is never overwritten.
   check(!items.some(x=>/^slb-sync-[a-f0-9-]{36}\.slbbackup$/.test(x.name)&&x.name!==name),'sync_other_library',409);
   let issue=null;
   for(const item of items.filter(x=>x.name.startsWith('slb-edit-'+libraryId+'-')&&x.name.endsWith('.json'))){
    const opId=item.name.slice(('slb-edit-'+libraryId+'-').length,-5);if(!uuid.test(opId)||store.setting(key(opId)))continue;
    try{
     const op=await this.readEdit(token,item);check(op.opId===opId,'sync_invalid');
     if(op.kind==="add"){
      try{await applyAdd(store,op,libraryId,this.backups.igdb)}
      catch(e){
       this.syncPendingCount++;
       const reason=e.status===401||e.status===403?'sync_igdb_credentials':e.status===412?'sync_igdb_not_configured':e.status===429?'sync_igdb_rate_limit':e.status===400?'sync_invalid':'sync_igdb_unavailable';
       if(!issue||reason==='sync_igdb_credentials'||(reason==='sync_igdb_not_configured'&&issue!=='sync_igdb_credentials'))issue=reason;
       continue;
      }
     }else applyEdit(store,op,libraryId)
    }catch(e){if(e.status===400){this.syncPendingCount++;issue??='sync_invalid';continue}throw e}
   }
   if(this.config.syncRevision!==store.setting('data_revision')||!items.some(x=>x.name===name)){
    stage=await this.backups.staging();const file=path.join(stage,name);const result=await this.backups.create(file,'auto',{includeCredentials:false,cloud:false});await this.upload(file,name);this.config.syncRevision=result.revision;this.saveConfig();
   }
   this.syncError=issue;if(!issue)this.syncLastSuccess=this.now().toISOString();
    this.catalogSeen??=new Map();
    const prefix='slb-search-'+libraryId+'-';
    for(const item of items.filter(x=>x.name.startsWith(prefix)&&x.name.endsWith('.json'))){
     const deviceId=item.name.slice(prefix.length,-5);if(!uuid.test(deviceId))continue;
     let searchStage;
     try{
      const req=await this.readEdit(token,item);
      if(this.catalogSeen.get(deviceId)===req.requestId)continue;
      const response=await catalogSearch(this.backups.igdb,req,libraryId,deviceId,this.clock());
      if(!response)continue;
      searchStage=await this.backups.staging();
      const output='slb-results-'+libraryId+'-'+deviceId+'.json',file=path.join(searchStage,output);
      await fsp.writeFile(file,JSON.stringify(response),{mode:0o600});await this.upload(file,output);
      this.catalogSeen.set(deviceId,req.requestId);
     }catch{}finally{await this.backups.clean(searchStage)}
    }
  }catch(e){this.syncError=e.status?e.message:'sync_failed'}finally{await this.backups.clean(stage)}});
  this.syncRunning=this.running=promise;try{await promise}finally{this.syncRunning=null;if(this.running===promise)this.running=null}
 }  start(){if(this.interval)return;this.stopped=false;this.auto().catch(()=>{});this.interval=setInterval(()=>this.auto().catch(()=>{}),60_000);this.interval.unref?.();this.sync().catch(()=>{});this.syncInterval=setInterval(()=>this.sync().catch(()=>{}),10000);this.syncInterval.unref?.()}
 stop(){this.stopped=true;this.pending=null;if(this.interval)clearInterval(this.interval);this.interval=null;if(this.syncInterval)clearInterval(this.syncInterval);this.syncInterval=null}
}
module.exports={OneDriveBackup,OneDriveVault,clientIdValid,maxUpload};
