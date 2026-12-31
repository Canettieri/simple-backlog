'use strict';
const test=require('node:test');const assert=require('node:assert/strict');
const fs=require('node:fs');const os=require('node:os');const path=require('node:path');
const rules=require('../app/shortcuts.js');const {LibraryStore}=require('../backend/store.cjs');const {route}=require('../backend/server.cjs');
const key=(key,extra={})=>({key,...extra});
test('shortcut matching respects reserved keys, modifiers, typing and repeat',()=>{
 assert.equal(rules.match(rules.defaults,key('z',{ctrlKey:true})),'add');
 assert.equal(rules.match(rules.defaults,key('x',{ctrlKey:true})),'search');
 assert.equal(rules.match(rules.defaults,key('c',{ctrlKey:true})),'settings');
 assert.equal(rules.match({...rules.defaults,add:'G'},key('g'),true),null);
 assert.equal(rules.match({...rules.defaults,add:'G'},key('g')),'add');
 assert.equal(rules.match(rules.defaults,key('z',{ctrlKey:true,repeat:true})),null);
 assert.equal(rules.match(rules.defaults,key('z',{ctrlKey:true,isComposing:true})),null);
 for(const value of ['Tab','Escape','Ctrl+Tab','Ctrl+W','Ctrl+Q','Alt+F4','F5','F11'])assert.equal(rules.validKey(value),false,value);
 assert.equal(rules.fromEvent(key('n',{ctrlKey:true,altKey:true})),null);
 assert.equal(rules.fromEvent(key('N',{ctrlKey:true,shiftKey:true})),'Ctrl+Shift+N');
 assert.equal(rules.fromEvent(key('F8')),'F8');
 assert.equal(rules.match(rules.defaults,key('v',{ctrlKey:true})),'filters');
 for(const [value,k,shift] of [['Ctrl+Z','z',false],['Ctrl+C','c',false],['Ctrl+V','v',false],['Ctrl+X','x',false],['Ctrl+Y','y',false],['Ctrl+A','a',false],['Ctrl+Shift+Z','Z',true]]){
  assert.equal(rules.validKey(value),true,value);
  const custom={add:value,search:'F7',settings:'F8',filters:'F9'},event=key(k,{ctrlKey:true,shiftKey:shift});
  assert.equal(rules.match(custom,event),'add');
  assert.equal(rules.match(custom,event,true),null);
 }
});
test('shortcut defaults upgrade existing libraries, custom values persist, conflicts and malformed updates are rejected',()=>{
 const dir=fs.mkdtempSync(path.join(os.tmpdir(),'slb-shortcuts-'));const file=path.join(dir,'library.sqlite');let store;
 try{
  store=new LibraryStore(file,{demo:true});assert.deepEqual(store.state().shortcuts,rules.defaults);
  const legacy={add:'F8',search:'Ctrl+Shift+F',settings:'G'};
  store.db.prepare('INSERT INTO app_settings(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value').run('shortcuts',JSON.stringify(legacy));
  assert.deepEqual(store.state().shortcuts,{...legacy,filters:'Ctrl+V'});
  assert.deepEqual(rules.normalizeSaved({...legacy,search:'Ctrl+V'}),{...legacy,search:'Ctrl+V',filters:'Ctrl+Shift+G'});
  const custom={...legacy,add:'Ctrl+Z',filters:'Ctrl+Shift+G'},revision=store.setting('data_revision');
  assert.deepEqual(route(store,'PUT','/api/shortcuts',{shortcuts:custom}),{shortcuts:custom});
  assert.notEqual(store.setting('data_revision'),revision);
  for(const value of [{...custom,search:custom.add},{...custom,add:'Tab'},{add:'G'},null,{...custom,extra:'Z'}])assert.throws(()=>route(store,'PUT','/api/shortcuts',{shortcuts:value}),/Invalid or conflicting/);
  assert.throws(()=>route(store,'PUT','/api/shortcuts',{}),/required/);
  store.close();store=new LibraryStore(file,{demo:true});assert.deepEqual(store.state().shortcuts,custom);
  store.shortcuts({...rules.defaults});assert.deepEqual(store.state().shortcuts,rules.defaults);
  store.db.prepare('UPDATE app_settings SET value=? WHERE key=?').run('{invalid','shortcuts');assert.deepEqual(store.state().shortcuts,rules.defaults);
 }finally{store?.close();fs.rmSync(dir,{recursive:true,force:true})}
});
