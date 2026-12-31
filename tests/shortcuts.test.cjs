'use strict';
const test=require('node:test');const assert=require('node:assert/strict');
const fs=require('node:fs');const os=require('node:os');const path=require('node:path');
const rules=require('../app/shortcuts.js');const {LibraryStore}=require('../backend/store.cjs');const {route}=require('../backend/server.cjs');
const key=(key,extra={})=>({key,...extra});
test('shortcut matching respects reserved keys, modifiers, typing and repeat',()=>{
 assert.equal(rules.match(rules.defaults,key('n',{ctrlKey:true})),'add');
 assert.equal(rules.match(rules.defaults,key('f',{ctrlKey:true})),'search');
 assert.equal(rules.match(rules.defaults,key(',',{ctrlKey:true})),'settings');
 assert.equal(rules.match({...rules.defaults,add:'G'},key('g'),true),null);
 assert.equal(rules.match({...rules.defaults,add:'G'},key('g')),'add');
 assert.equal(rules.match(rules.defaults,key('n',{ctrlKey:true,repeat:true})),null);
 assert.equal(rules.match(rules.defaults,key('n',{ctrlKey:true,isComposing:true})),null);
 for(const value of ['Tab','Escape','Ctrl+Tab','Ctrl+C','Ctrl+V','Ctrl+W','Alt+F4','F5','F11','Ctrl+Shift+Z'])assert.equal(rules.validKey(value),false,value);
 assert.equal(rules.fromEvent(key('n',{ctrlKey:true,altKey:true})),null);
 assert.equal(rules.fromEvent(key('N',{ctrlKey:true,shiftKey:true})),'Ctrl+Shift+N');
 assert.equal(rules.fromEvent(key('F8')),'F8');
});
test('shortcut defaults upgrade existing libraries, custom values persist, conflicts and malformed updates are rejected',()=>{
 const dir=fs.mkdtempSync(path.join(os.tmpdir(),'slb-shortcuts-'));const file=path.join(dir,'library.sqlite');let store;
 try{
  store=new LibraryStore(file,{demo:true});assert.deepEqual(store.state().shortcuts,rules.defaults);
  const custom={add:'F8',search:'Ctrl+Shift+F',settings:'G'},revision=store.setting('data_revision');
  assert.deepEqual(route(store,'PUT','/api/shortcuts',{shortcuts:custom}),{shortcuts:custom});
  assert.notEqual(store.setting('data_revision'),revision);
  for(const value of [{...custom,search:'F8'},{...custom,add:'Tab'},{add:'G'},null,{...custom,extra:'Z'}])assert.throws(()=>route(store,'PUT','/api/shortcuts',{shortcuts:value}),/Invalid or conflicting/);
  assert.throws(()=>route(store,'PUT','/api/shortcuts',{}),/required/);
  store.close();store=new LibraryStore(file,{demo:true});assert.deepEqual(store.state().shortcuts,custom);
  store.shortcuts({...rules.defaults});assert.deepEqual(store.state().shortcuts,rules.defaults);
  store.db.prepare('UPDATE app_settings SET value=? WHERE key=?').run('{invalid','shortcuts');assert.deepEqual(store.state().shortcuts,rules.defaults);
 }finally{store?.close();fs.rmSync(dir,{recursive:true,force:true})}
});
