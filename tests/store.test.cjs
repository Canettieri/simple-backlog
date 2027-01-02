'use strict';
const test=require('node:test');const assert=require('node:assert/strict');const fs=require('node:fs');const os=require('node:os');const path=require('node:path');const {LibraryStore,personal}=require('../backend/store.cjs');const {route}=require('../backend/server.cjs');
function dbFile(){return path.join(fs.mkdtempSync(path.join(os.tmpdir(),'simple-backlog-data-test-')),'biblioteca.sqlite')}
test('first completion requires a record, permits unknown dates and persists edits',()=>{
 const file=dbFile();let s=new LibraryStore(file,{demo:true}),g=s.get(2),p=personal(g);
 p.status.push('finished');assert.throws(()=>s.save(g.id,g.rev,p),/Completion record required/);
 p.history=[{date:'',time:'',platform:'PC'}];g=s.save(g.id,g.rev,p);assert.equal(g.history[0].date,'');assert.throws(()=>s.save(g.id,g.rev,{...p,history:[{date:'',time:'12:00',platform:'PC'}]}),/Time with approximate date/);
 p.history[0].date='2020-04-17';g=s.save(g.id,g.rev,p);assert.equal(g.history[0].date,'2020-04-17');
 const newGame=personal(s.state().catalog.find(x=>x.id===12));newGame.status=['finished'];newGame.history=[];
 assert.throws(()=>s.addDemo(12,newGame),/Completion record required/);
 newGame.history=[{date:'2019',time:'',platform:''}];s.addDemo(12,newGame);const unknown=personal(s.state().catalog.find(x=>x.id===13));unknown.status=['finished'];unknown.history=[{date:'',time:'',platform:'PC'}];assert.equal(s.addDemo(13,unknown).history[0].date,'');
 s.db.prepare("UPDATE completions SET date_text='',time_text='' WHERE game_id=?").run(1);
 let old=s.get(1);old=s.save(1,old.rev,{...personal(old),notes:'Legacy note'});assert.equal(old.history[0].date,'');
 old.history[0].date='2018-01-01';old=s.save(1,old.rev,personal(old));assert.equal(old.history.length,1);
 s.close();s=new LibraryStore(file,{demo:true});assert.equal(s.get(2).history[0].date,'2020-04-17');assert.equal(s.get(12).history[0].date,'2019');assert.equal(s.get(1).history[0].date,'2018-01-01');s.close();
});
test('SQLite persists personal data, history, status, expansion and language after closing and reopening',()=>{const file=dbFile();let s=new LibraryStore(file,{demo:true});assert.equal(s.list().length,10);let g=s.get(1),p=personal(g);p.notes='Macete: caminho secreto 🗝️';p.rating=9.7;p.hours=31.5;p.status.push('playing');p.favorite=true;p.complete=true;p.history.unshift({date:'2026-12-30',time:'16:30',platform:'Nintendo Switch'});p.dlcs[1].status='done';g=s.save(1,g.rev,p);assert.equal(g.rev,2);s.language('en');s.close();s=new LibraryStore(file,{demo:true});g=s.get(1);assert.equal(g.notes,p.notes);assert.equal(g.rating,9.7);assert.equal(g.hours,31.5);assert.equal(g.history.length,2);assert.equal(g.history[0].platform,'Nintendo Switch');assert.deepEqual(g.status,['finished','playing']);assert.equal(g.dlcs[1].status,'done');assert.equal(g.favorite,true);assert.equal(g.complete,true);assert.equal(s.setting('language'),'en');assert.equal(s.list().length,10);s.close()});
test('duplicate and invalid records are rejected; edits cannot overwrite game metadata or discard history',()=>{const s=new LibraryStore(':memory:',{demo:true});let existing=s.get(1),p=personal(existing);assert.throws(()=>s.addDemo(1,p),/already exists/);assert.throws(()=>s.save(1,existing.rev,{...p,rating:11}),/Invalid number/);assert.throws(()=>s.save(1,existing.rev,{...p,status:[]}),/classification/);assert.throws(()=>s.save(1,existing.rev,{...p,history:[]}),/discarded/);assert.throws(()=>s.save(1,existing.rev,{...p,history:[{date:'2026-02-31',time:'',platform:'PC'}]}),/Invalid date/);let changed=s.save(1,existing.rev,{...p,notes:'changed',name:'NOT ALLOWED'});assert.equal(changed.name,existing.name);assert.equal(changed.notes,'changed');assert.throws(()=>s.save(1,existing.rev,{...p,notes:'conflict'}),/another window/);s.close()});
test('trash retains records and duplicate checks; permanent delete only when trashed',()=>{const file=dbFile();let s=new LibraryStore(file,{demo:true});let g=s.get(1);assert.throws(()=>s.purge(1,g.rev),/trash/);g=s.save(1,g.rev,{...personal(g),trash:true});assert.throws(()=>s.addDemo(1,personal(g)),/already exists/);s.close();s=new LibraryStore(file,{demo:true});g=s.get(1);assert.equal(g.trash,true);assert.equal(g.history.length,1);g=s.save(1,g.rev,{...personal(g),trash:false});assert.equal(g.trash,false);g=s.save(1,g.rev,{...personal(g),trash:true});s.purge(1,g.rev);assert.equal(s.get(1),null);s.close();s=new LibraryStore(file,{demo:true});assert.equal(s.get(1),null);assert.equal(s.list().length,9);s.close()});
test('real database starts empty and is isolated from demonstration',()=>{const f=dbFile();const real=new LibraryStore(f);assert.equal(real.state().games.length,0);assert.equal(real.state().catalog.length,0);assert.throws(()=>real.addDemo(11,{}),/not connected/);real.close();assert.throws(()=>new LibraryStore(f,{demo:true}),/mode mismatch/)});
test('API router returns persisted state and supports add, update, trash, purge',()=>{const s=new LibraryStore(':memory:',{demo:true});let state=route(s,'GET','/api/state',{}),g=state.catalog.find(x=>x.id===12);let p={...personal(g),status:['owned'],rating:null,hours:null,notes:'',history:[],trash:false};let added=route(s,'POST','/api/games',{id:12,personal:p});assert.equal(added.id,12);let changed=route(s,'PUT','/api/games/12',{revision:added.rev,personal:{...p,notes:'persistent note'}});assert.equal(changed.notes,'persistent note');assert.throws(()=>route(s,'DELETE','/api/games/12',{revision:changed.rev}),/trash/);changed=route(s,'PUT','/api/games/12',{revision:changed.rev,personal:{...personal(changed),trash:true}});assert.deepEqual(route(s,'DELETE','/api/games/12',{revision:changed.rev}),{ok:true});assert.equal(route(s,'GET','/api/state',{}).games.length,10);assert.throws(()=>route(s,'POST','/api/invalid',{}),/Not found/);s.close()});

test('playing and abandoned cannot be newly combined; legacy records can be corrected without losing history',()=>{const s=new LibraryStore(':memory:',{demo:true});let g=s.get(2);assert.throws(()=>s.save(2,g.rev,{...personal(g),status:['playing','abandoned']}),/mutually exclusive/);g=s.save(2,g.rev,{...personal(g),status:['owned','abandoned']});assert.deepEqual(g.status,['owned','abandoned']);g=s.save(2,g.rev,{...personal(g),status:['owned','playing']});assert.deepEqual(g.status,['owned','playing']);let p=personal(s.state().catalog.find(x=>x.id===12));assert.throws(()=>s.addDemo(12,{...p,status:['playing','abandoned']}),/mutually exclusive/);s.db.prepare('INSERT INTO game_status VALUES(?,?,?)').run(2,'abandoned',2);g=s.get(2);g=s.save(2,g.rev,{...personal(g),notes:'legacy'});assert.equal(g.notes,'legacy');g=s.save(2,g.rev,{...personal(g),status:['abandoned','owned']});assert.deepEqual(g.status,['abandoned','owned']);s.close()});

test('playing and next cannot be newly combined but next and abandoned can coexist',()=>{const s=new LibraryStore(':memory:',{demo:true});let g=s.get(2);assert.throws(()=>s.save(2,g.rev,{...personal(g),status:['playing','next']}),/mutually exclusive/);g=s.save(2,g.rev,{...personal(g),status:['next','abandoned']});assert.deepEqual(g.status,['next','abandoned']);g=s.save(2,g.rev,{...personal(g),status:['playing']});s.db.prepare('INSERT INTO game_status VALUES(?,?,?)').run(2,'next',1);g=s.get(2);assert.throws(()=>s.save(2,g.rev,{...personal(g),status:['playing','next','abandoned']}),/mutually exclusive/);g=s.save(2,g.rev,{...personal(g),notes:'legacy next'});assert.equal(g.notes,'legacy next');g=s.save(2,g.rev,{...personal(g),status:['playing']});assert.deepEqual(g.status,['playing']);s.close()});

test('library state reports the version from the build manifest',()=>{const s=new LibraryStore(':memory:',{demo:true});assert.equal(s.state().version,fs.readFileSync(path.join(__dirname,'..','VERSION'),'utf8').trim());s.close()});

test('theme defaults to dark, persists across restarts, validates input and updates backup revision',()=>{const file=dbFile();let s=new LibraryStore(file,{demo:true});assert.equal(s.state().theme,'dark');const revision=s.setting('data_revision');assert.throws(()=>route(s,'PUT','/api/theme',{}),/required/);assert.throws(()=>route(s,'PUT','/api/theme',{theme:'invalid'}),/Invalid theme/);assert.deepEqual(route(s,'PUT','/api/theme',{theme:'light'}),{theme:'light'});assert.notEqual(s.setting('data_revision'),revision);s.close();s=new LibraryStore(file,{demo:true});assert.equal(s.state().theme,'light');assert.deepEqual(route(s,'PUT','/api/theme',{theme:'dark'}),{theme:'dark'});s.close()});

test('library order defaults to newest, persists and validates changes',()=>{const file=dbFile();let s=new LibraryStore(file,{demo:true});assert.equal(s.state().libraryOrder,'recent');assert.throws(()=>route(s,'PUT','/api/library-order',{}),/required/);assert.throws(()=>route(s,'PUT','/api/library-order',{order:'invalid'}),/Invalid library order/);assert.deepEqual(route(s,'PUT','/api/library-order',{order:'playingFirst'}),{libraryOrder:'playingFirst'});s.close();s=new LibraryStore(file,{demo:true});assert.equal(s.state().libraryOrder,'playingFirst');assert.deepEqual(route(s,'PUT','/api/library-order',{order:'alphabetical'}),{libraryOrder:'alphabetical'});s.close();s=new LibraryStore(file,{demo:true});assert.equal(s.state().libraryOrder,'alphabetical');assert.equal(s.libraryOrder('recent'),'recent');s.close()});

test('playing glow defaults on, validates boolean and persists in SQLite',()=>{const file=dbFile();let s=new LibraryStore(file,{demo:true});assert.equal(s.state().playingGlow,true);assert.throws(()=>route(s,'PUT','/api/playing-glow',{}),/required/);assert.throws(()=>route(s,'PUT','/api/playing-glow',{enabled:'false'}),/Invalid playing glow/);assert.deepEqual(route(s,'PUT','/api/playing-glow',{enabled:false}),{playingGlow:false});s.close();s=new LibraryStore(file,{demo:true});assert.equal(s.state().playingGlow,false);assert.equal(s.playingGlow(true),true);s.close()});

test('status hover defaults on and persists independently of playing glow',()=>{const file=dbFile();let s=new LibraryStore(file,{demo:true});assert.equal(s.state().statusHover,true);assert.throws(()=>route(s,'PUT','/api/status-hover',{}),/required/);assert.throws(()=>route(s,'PUT','/api/status-hover',{enabled:0}),/Invalid status hover/);assert.deepEqual(route(s,'PUT','/api/status-hover',{enabled:false}),{statusHover:false});assert.equal(s.playingGlow(),true);s.close();s=new LibraryStore(file,{demo:true});assert.equal(s.state().statusHover,false);assert.equal(s.statusHover(true),true);s.close()});

test('completion history deletion requires the explicit route and leaves other personal data intact',()=>{const file=dbFile();let s=new LibraryStore(file,{demo:true}),g=s.get(1),p={...personal(g),status:['owned'],history:[]};assert.throws(()=>s.save(g.id,g.rev,p),/Completion history cannot be discarded/);assert.throws(()=>route(s,'PUT','/api/games/1/clear-history',{revision:g.rev,personal:p}),/Explicit confirmation required/);assert.throws(()=>route(s,'PUT','/api/games/1/clear-history',{revision:g.rev,personal:{...p,status:['finished']},confirm:true}),/Remove Finished/);const cleared=route(s,'PUT','/api/games/1/clear-history',{revision:g.rev,personal:p,confirm:true});assert.deepEqual(cleared.status,['owned']);assert.equal(cleared.history.length,0);assert.equal(cleared.notes,g.notes);assert.equal(cleared.rating,g.rating);assert.throws(()=>s.save(1,cleared.rev,{...personal(cleared),status:['owned','finished']}),/Completion record required/);s.close();s=new LibraryStore(file,{demo:true});assert.equal(s.get(1).history.length,0);assert.deepEqual(s.get(1).status,['owned']);s.close()});

test('unclassified records are allowed only in trash and need classification to restore',()=>{const file=dbFile(),s=new LibraryStore(file,{demo:true}),g=s.get(1),p=personal(g);assert.throws(()=>s.save(g.id,g.rev,{...p,status:[]}),/classification/);let removed=s.save(g.id,g.rev,{...p,status:[],trash:true});assert.deepEqual(removed.status,[]);assert.equal(removed.trash,true);assert.deepEqual(removed.history,g.history);assert.throws(()=>s.save(g.id,removed.rev,{...personal(removed),trash:false}),/classification/);removed=s.save(g.id,removed.rev,{...personal(removed),trash:false,status:['owned']});assert.deepEqual(removed.status,['owned']);assert.equal(removed.trash,false);assert.deepEqual(removed.history,g.history);s.close()});

test('personal platforms migrate from legacy played, persist independently, and allow explicit clearing',()=>{
 const file=dbFile();let s=new LibraryStore(file,{demo:true}),legacy=s.get(1),previousHistory=legacy.history;
 s.db.exec('ALTER TABLE games DROP COLUMN my_platforms');s.close();
 s=new LibraryStore(file,{demo:true});let g=s.get(1);assert.deepEqual(g.myPlatforms,legacy.played?[legacy.played]:[]);assert.deepEqual(g.history,previousHistory);
 const before=g.rev;g=s.save(1,before,{...personal(g),myPlatforms:['PC','Xbox Series']});assert.deepEqual(g.myPlatforms,['PC','Xbox Series']);
 const oldClient=personal(g);delete oldClient.myPlatforms;oldClient.notes='Old client edit';g=s.save(1,g.rev,oldClient);assert.deepEqual(g.myPlatforms,['PC','Xbox Series']);
 for(const invalid of [null,'PC',['PC','PC'],[''],[' PC '],Array(101).fill('PC')])assert.throws(()=>s.save(1,g.rev,{...personal(g),myPlatforms:invalid}),/Invalid personal platforms/);
 g=s.save(1,g.rev,{...personal(g),myPlatforms:[],played:'PlayStation 5'});assert.deepEqual(g.history,previousHistory);s.close();
 s=new LibraryStore(file,{demo:true});assert.deepEqual(s.get(1).myPlatforms,[]);assert.equal(s.get(1).played,'PlayStation 5');s.close();
});
test('paused: migrates an existing database without changing classifications or history',()=>{
 const file=dbFile();let s=new LibraryStore(file,{demo:true});const before=s.list();
 // Recreate the old CHECK constraint to simulate a pre-Paused installation.
 s.db.exec("CREATE TABLE game_status_old(game_id INTEGER NOT NULL REFERENCES games(id) ON DELETE CASCADE,status TEXT NOT NULL CHECK(status IN('finished','playing','next','owned','abandoned')),position INTEGER NOT NULL,PRIMARY KEY(game_id,status)); INSERT INTO game_status_old SELECT * FROM game_status; DROP TABLE game_status; ALTER TABLE game_status_old RENAME TO game_status;");
 const oldRevision=s.setting('data_revision');s.close();
 s=new LibraryStore(file,{demo:true});
 try{
  assert.deepEqual(s.list(),before);assert.notEqual(s.setting('data_revision'),oldRevision);
  const g=s.get(2);const history=g.history;
  const paused=s.save(2,g.rev,{...personal(g),status:['paused','next','owned','finished'],history:history.length?history:[{date:'',time:'',platform:'PC'}]});
  assert.deepEqual(paused.status,['paused','next','owned','finished']);
  for(const incompatible of ['playing','abandoned'])assert.throws(()=>s.save(2,paused.rev,{...personal(paused),status:['paused',incompatible]}),/mutually exclusive/);
  assert.equal(s.db.prepare('PRAGMA foreign_key_check').all().length,0);
  const p=personal(s.state().catalog.find(x=>x.id===12));assert.throws(()=>s.addDemo(12,{...p,status:['paused','abandoned']}),/mutually exclusive/);
  assert.throws(()=>s.addDemo(12,{...p,status:['paused','playing']}),/mutually exclusive/);
  assert.deepEqual(s.addDemo(12,{...p,status:['paused','next','owned']}).status,['paused','next','owned']);
 }finally{s.close()}
 s=new LibraryStore(file,{demo:true});try{assert.deepEqual(s.get(12).status,['paused','next','owned'])}finally{s.close()}
});
test('wishlist is exclusive, persists, and becomes backlog on acquisition',()=>{
 const file=dbFile();let s=new LibraryStore(file,{demo:true});
 try{
  assert.equal(s.state().showWishlist,false);
  assert.deepEqual(route(s,'PUT','/api/show-wishlist',{enabled:true}),{showWishlist:true});
  assert.throws(()=>route(s,'PUT','/api/show-wishlist',{enabled:'true'}));
  const p=personal(s.state().catalog.find(x=>x.id===12));
  for(const status of ['owned','next','playing','finished','paused','abandoned'])assert.throws(()=>s.addDemo(12,{...p,status:['wishlist',status]}),/mutually exclusive/);
  const wish=s.addDemo(12,{...p,status:['wishlist']});assert.deepEqual(wish.status,['wishlist']);
  for(const status of ['owned','next','playing','finished','paused','abandoned'])assert.throws(()=>s.save(12,wish.rev,{...personal(wish),status:['wishlist',status]}),/mutually exclusive/);
 }finally{s.close()}
 s=new LibraryStore(file,{demo:true});try{
  assert.equal(s.showWishlist(),true);const wish=s.get(12);assert.deepEqual(wish.status,['wishlist']);
  assert.deepEqual(s.save(12,wish.rev,{...personal(wish),status:['owned','next']}).status,['owned','next']);
  for(const order of ['recent','playingFirst','alphabetical','rating','hours','release','lastFinished','oldest']){assert.equal(s.libraryOrder(order),order);assert.equal(s.state().libraryOrder,order)}
 }finally{s.close()}
});
