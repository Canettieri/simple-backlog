'use strict';
const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');const os=require('node:os');const path=require('node:path');
const {LinuxCredentialVault}=require('../packaging/linux/vault.cjs');
const creds={clientId:'dummyClientId',clientSecret:'dummySecretValue'};
function harness(t,backend){const dir=fs.mkdtempSync(path.join(os.tmpdir(),'slb-linux-vault-'));t.after(()=>fs.rmSync(dir,{recursive:true,force:true}));const file=path.join(dir,'credentials.enc');return {file,storage:{isEncryptionAvailable:()=>true,getSelectedStorageBackend:()=>backend,encryptString:s=>Buffer.from(s).map(x=>x^17),decryptString:b=>Buffer.from(b).map(x=>x^17).toString('utf8')}}}
test('Linux keyring-backed credentials persist and reload',t=>{const {file,storage}=harness(t,'gnome_libsecret');let vault=new LinuxCredentialVault(file,storage);vault.save(creds);assert.equal(vault.sessionOnly,false);assert.ok(!fs.readFileSync(file).includes(Buffer.from(creds.clientSecret)));vault=new LinuxCredentialVault(file,storage);assert.deepEqual(vault.load(),creds);vault.clear();assert.equal(vault.exists(),false)});
test('Linux basic_text and unknown storage use memory only',t=>{const {file,storage}=harness(t,'basic_text');storage.encryptString=()=>{throw Error('insecure encryption must not be called')};const vault=new LinuxCredentialVault(file,storage);vault.save(creds);assert.equal(vault.exists(),true);assert.equal(vault.sessionOnly,true);assert.deepEqual(vault.load(),creds);assert.equal(fs.existsSync(file),false);assert.equal(new LinuxCredentialVault(file,storage).exists(),false);vault.clear();assert.equal(vault.exists(),false);storage.getSelectedStorageBackend=()=> 'unknown';vault.save(creds);assert.equal(fs.existsSync(file),false)});
