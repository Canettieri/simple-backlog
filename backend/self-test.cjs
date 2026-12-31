'use strict';
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const {LibraryStore}=require('./store.cjs');
require('./server.cjs');require('./session.cjs');require('./backup.cjs');require('./igdb.cjs');require('./credentials.cjs');require('./dialogs.cjs');
assert.equal(process.platform,'win32');
assert.equal(process.arch,'x64');
const store=new LibraryStore(':memory:',{demo:true});
try {
  assert.ok(Array.isArray(store.state().games));
  assert.match(store.state().version,/^\d+\.\d+\.\d+(?:-(?:preview|alpha|beta|rc)(?:\.\d+)?)?$/);
  assert.equal(store.state().version,fs.readFileSync(path.join(__dirname,'..','VERSION'),'utf8').trim());
  assert.equal(store.db.prepare('SELECT 1 AS ok').get().ok,1);
} finally {store.close()}
for(const file of ['index.html','app.js','storage.js','shortcuts.js','style.css','assets/covers.png','assets/app-icon.png']){
  assert.ok(fs.statSync(path.join(__dirname,'..','app',file)).size>0,file);
}
console.log('Runtime, SQLite and bundled application files: OK');