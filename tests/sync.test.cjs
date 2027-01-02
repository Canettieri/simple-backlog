'use strict';
const test=require('node:test'),assert=require('node:assert/strict'),{randomUUID}=require('node:crypto');
const {LibraryStore,personal}=require('../backend/store.cjs'),{mapGame}=require('../backend/igdb.cjs'),{identity,applyEdit,key}=require('../backend/sync.cjs');
function setup(){const store=new LibraryStore(':memory:');store.addOnline(mapGame({id:29,name:'Test game',summary:'Test',platforms:[{name:'PC'}]}),['owned']);const libraryId=identity(store);const op=(base,changes,gameId=29)=>({version:1,opId:randomUUID(),libraryId,gameId,base,changes});return{store,libraryId,op}}
test('sync: concurrent changes to different fields merge; replay does not change revision',()=>{
 const {store,libraryId,op}=setup();try{
 const g=store.get(29);store.save(29,g.rev,{...personal(g),notes:'desktop'});
 const edit=op({rating:null},{rating:8});assert.equal(applyEdit(store,edit,libraryId),'applied');assert.equal(store.get(29).rating,8);assert.equal(store.get(29).notes,'desktop');
 const rev=store.setting('data_revision');assert.equal(applyEdit(store,edit,libraryId),'applied');assert.equal(store.setting('data_revision'),rev);
 }finally{store.close()}
});
test('sync: conflicting edits are preserved as a receipt, PC data unchanged',()=>{
 const {store,libraryId,op}=setup();try{
 const g=store.get(29);store.save(29,g.rev,{...personal(g),notes:'desktop'});
 const edit=op({notes:'',rating:null},{notes:'mobile',rating:9});assert.equal(applyEdit(store,edit,libraryId),'conflict');assert.equal(store.get(29).notes,'desktop');assert.equal(store.get(29).rating,null);assert.equal(store.setting(key(edit.opId)),'conflict');
 }finally{store.close()}
});
test('sync: classification rules, completion history and library identity are enforced',()=>{
 const {store,libraryId,op}=setup();try{
 assert.equal(applyEdit(store,op({status:['owned']},{status:['playing','next']}),libraryId),'conflict');
 assert.equal(applyEdit(store,op({status:['owned']},{status:['finished']}),libraryId),'conflict');
 const end={date:'',time:'',platform:'PC'};
 assert.equal(applyEdit(store,op({status:['owned'],history:[]},{status:['finished','owned'],history:[end]}),libraryId),'applied');
 assert.equal(store.get(29).history.length,1);assert.equal(store.get(29).played,'PC');
 assert.equal(applyEdit(store,op({history:[end]},{history:[]}),libraryId),'conflict');
 assert.throws(()=>applyEdit(store,{...op({rating:null},{rating:1}),libraryId:randomUUID()},libraryId),/Invalid sync operation/);
 assert.equal(applyEdit(store,op({rating:null},{rating:1},999),libraryId),'missing');
 }finally{store.close()}
});

test('cloud sync: publication, offline-style queued edit, receipt, idempotent retry and unrelated library protection',async()=>{
 const fs=require('node:fs'),os=require('node:os'),path=require('node:path');
 const {BackupManager,readHeader}=require('../backend/backup.cjs'),{OneDriveBackup}=require('../backend/onedrive.cjs');
 const root=fs.mkdtempSync(path.join(os.tmpdir(),'slb-sync-test-'));
 const store=new LibraryStore(path.join(root,'biblioteca.sqlite'));const items=new Map();let uploads=0;
 const fake=async(url,opts)=>{
  if(url.endsWith('/special/approot'))return Response.json({id:'folder',folder:{}});
  if(url.includes('/children?'))return Response.json({value:[...items].map(([name,data])=>({id:name,name,size:data.length,file:{}}))});
  if(opts.method==='PUT'){const name=decodeURIComponent(/:\/([^/]+):\/content$/.exec(url)[1]);const chunks=[];for await(const b of opts.body)chunks.push(b);const data=Buffer.concat(chunks);items.set(name,data);uploads++;return Response.json({id:name,name,size:data.length});}
  const name=decodeURIComponent(/\/items\/([^/]+)\/content$/.exec(url)[1]);return new Response(items.get(name));
 };
 try{
  store.addOnline(mapGame({id:29,name:'Sync fixture'}),['owned']);
  const backups=new BackupManager(store,{root});
  const cloud=new OneDriveBackup(backups,{root,vault:{load:()=>({clientId:'3f2c90e1-fb88-4a47-8287-6d407311f1f2',refreshToken:'dummy'})},fetcher:fake});
  cloud.access={accessToken:'dummy',expires:Date.now()+3600000};backups.cloud=cloud;
  await cloud.sync();assert.equal(uploads,0);
  cloud.syncSettings(true);assert.equal(cloud.status().syncLocalPending,true);await cloud.sync();assert.equal(cloud.syncError,null);assert.equal(uploads,1);assert.equal(cloud.status().syncLocalPending,false);
  const libraryId=identity(store),snapshot='slb-sync-'+libraryId+'.slbbackup';
  assert.ok(items.has(snapshot));const opId=randomUUID(),name='slb-edit-'+libraryId+'-'+opId+'.json';
  items.set(name,Buffer.from(JSON.stringify({version:1,libraryId,opId,gameId:29,base:{favorite:false},changes:{favorite:true}})));
  await cloud.sync();assert.equal(cloud.syncError,null);assert.equal(store.get(29).favorite,true);assert.equal(store.setting(key(opId)),'applied');assert.equal(uploads,2);
  await cloud.sync();assert.equal(uploads,2);
  const file=path.join(root,'verify.slbbackup');fs.writeFileSync(file,items.get(snapshot));const h=await fs.promises.open(file,'r');try{assert.equal((await readHeader(h)).manifest.credentials,undefined)}finally{await h.close()}
  items.set('slb-sync-'+randomUUID()+'.slbbackup',Buffer.from('foreign'));store.touch();assert.equal(cloud.status().syncLocalPending,true);await cloud.sync();assert.equal(cloud.syncError,'sync_other_library');assert.equal(uploads,2);assert.equal(cloud.status().syncLocalPending,true);
 }finally{store.close()}
});
test('catalog: authenticated PC search returns only public metadata with matched request',async()=>{
 const {catalogSearch}=require('../backend/sync.cjs'),libraryId=randomUUID(),deviceId=randomUUID(),requestId=randomUUID(),now=Date.now();
 const request={version:1,libraryId,deviceId,requestId,createdAt:now,query:'Test game'};
 const igdb={search:async()=>[{id:54,name:'Test game',year:2020,platforms:['PC'],coverId:'abc',secret:'never'}]};
 const result=await catalogSearch(igdb,request,libraryId,deviceId,now);
 assert.equal(result.requestId,requestId);assert.equal(result.games[0].secret,undefined);
 assert.equal(await catalogSearch(igdb,{...request,createdAt:now-200000},libraryId,deviceId,now),null);
 assert.equal(await catalogSearch(igdb,request,randomUUID(),deviceId,now),null);
});
test('catalog: add preserves classifications, platforms, metadata and idempotence',async()=>{
 const {applyAdd}=require('../backend/sync.cjs'),{store,libraryId}=setup();
 try{
  const igdb={details:async id=>mapGame({id,name:'New game',platforms:[{name:'PC'}]}),cover:async()=>{}};
  const op={version:1,kind:'add',opId:randomUUID(),libraryId,gameId:83,status:['owned','next'],myPlatforms:['Steam','Xbox']};
  assert.equal(await applyAdd(store,op,libraryId,igdb),'applied');
  assert.deepEqual(store.get(83).status,['owned','next']);assert.deepEqual(store.get(83).myPlatforms,['Steam','Xbox']);
  assert.equal(await applyAdd(store,op,libraryId,igdb),'applied');
  assert.equal(await applyAdd(store,{...op,opId:randomUUID()},libraryId,igdb),'duplicate');
  assert.equal(await applyAdd(store,{...op,opId:randomUUID(),gameId:84,status:['playing','next']},libraryId,igdb),'conflict');
  const retry={...op,opId:randomUUID(),gameId:85};
  await assert.rejects(applyAdd(store,retry,libraryId,{details:async()=>{throw Error('offline')}}));
  assert.equal(await applyAdd(store,retry,libraryId,igdb),'applied');
 }finally{store.close()}
});
test('sync: paused may coexist with next and owned, but not playing or abandoned',()=>{
 const {store,libraryId,op}=setup();try{
  assert.equal(applyEdit(store,op({status:['owned']},{status:['owned','paused','next']}),libraryId),'applied');
  assert.deepEqual(store.get(29).status,['owned','paused','next']);
  for(const incompatible of ['playing','abandoned'])assert.equal(applyEdit(store,op({status:['owned','paused','next']},{status:['paused',incompatible]}),libraryId),'conflict');
  assert.deepEqual(store.get(29).status,['owned','paused','next']);
  assert.equal(applyEdit(store,op({status:['owned','paused','next']},{status:['owned','playing']}),libraryId),'applied');
 }finally{store.close()}
});
test('cloud sync: a queued mobile inclusion that initially fails reports the error, retries and publishes once',async()=>{
 const fs=require('node:fs'),os=require('node:os'),path=require('node:path');
 const {BackupManager}=require('../backend/backup.cjs'),{OneDriveBackup}=require('../backend/onedrive.cjs'),{StoreError}=require('../backend/store.cjs');
 const root=fs.mkdtempSync(path.join(os.tmpdir(),'slb-add-retry-')),store=new LibraryStore(path.join(root,'biblioteca.sqlite'));
 const items=new Map();let failure=503,uploads=0;
 const igdb={details:async id=>{if(failure)throw new StoreError('Simulated IGDB failure',failure);return mapGame({id,name:'Offline addition'})},cover:async()=>{}};
 const fake=async(url,opts)=>{
  if(url.endsWith('/special/approot'))return Response.json({id:'folder',folder:{}});
  if(url.includes('/children?'))return Response.json({value:[...items].map(([name,data])=>({id:name,name,size:data.length,file:{}}))});
  if(opts.method==='PUT'){const name=decodeURIComponent(/:\/([^/]+):\/content$/.exec(url)[1]);const chunks=[];for await(const b of opts.body)chunks.push(b);const data=Buffer.concat(chunks);items.set(name,data);uploads++;return Response.json({id:name,name,size:data.length})}
  const name=decodeURIComponent(/\/items\/([^/]+)\/content$/.exec(url)[1]);return new Response(items.get(name));
 };
 try{
  const backups=new BackupManager(store,{root,igdb}),cloud=new OneDriveBackup(backups,{root,vault:{load:()=>({clientId:'3f2c90e1-fb88-4a47-8287-6d407311f1f2',refreshToken:'dummy'})},fetcher:fake});
  cloud.access={accessToken:'dummy',expires:Date.now()+3600000};backups.cloud=cloud;cloud.syncSettings(true);
  const libraryId=identity(store),opId=randomUUID(),name='slb-edit-'+libraryId+'-'+opId+'.json';
  items.set(name,Buffer.from(JSON.stringify({version:1,kind:'add',opId,libraryId,gameId:973,status:['owned','next'],myPlatforms:['PC']})));
  for(const [code,reason] of [[503,'sync_igdb_unavailable'],[401,'sync_igdb_credentials'],[403,'sync_igdb_credentials'],[412,'sync_igdb_not_configured'],[429,'sync_igdb_rate_limit']]){
   failure=code;const status=await cloud.syncNow();assert.equal(status.syncError,reason);assert.equal(status.syncPendingCount,1);assert.equal(status.syncLastSuccess,null);assert.equal(store.get(973),null);assert.equal(store.setting(key(opId)),undefined);
  }
  failure=null;const status=await cloud.syncNow();assert.equal(status.syncError,null);assert.equal(status.syncPendingCount,0);assert.ok(status.syncLastSuccess);assert.equal(store.get(973).name,'Offline addition');assert.equal(store.setting(key(opId)),'applied');
  const n=uploads;await cloud.syncNow();assert.equal(uploads,n);
 }finally{store.close()}
});
test('sync: new wishes are exclusive and acquisition moves them into backlog',async()=>{
 const {applyAdd}=require('../backend/sync.cjs'),{store,libraryId,op}=setup();
 try{
  const igdb={details:async id=>mapGame({id,name:'Desired game',platforms:[{name:'PC'}]}),cover:async()=>{}};
  const add={version:1,kind:'add',opId:randomUUID(),libraryId,gameId:83,status:['wishlist'],myPlatforms:[]};
  assert.equal(await applyAdd(store,add,libraryId,igdb),'applied');
  assert.deepEqual(store.get(83).status,['wishlist']);
  assert.equal(await applyAdd(store,{...add,opId:randomUUID(),gameId:84,status:['wishlist','owned']},libraryId,igdb),'conflict');
  assert.equal(applyEdit(store,op({status:['wishlist']},{status:['wishlist','playing']},83),libraryId),'conflict');
  assert.equal(applyEdit(store,op({status:['wishlist']},{status:['owned','next']},83),libraryId),'applied');
  assert.deepEqual(store.get(83).status,['owned','next']);
 }finally{store.close()}
});
