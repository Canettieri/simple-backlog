'use strict';
const fs=require('node:fs');const path=require('node:path');const crypto=require('node:crypto');
const {StoreError}=require('./store.cjs');const {dpapi,validateCredentials}=require('./credentials.cjs');

const AAD=Buffer.from('Simple Backlog API credentials v1','utf8');
function b64(value,min,max=min){if(typeof value!=='string'||value.length>Math.ceil(max/3)*4)return null;const b=Buffer.from(value,'base64');return b.length>=min&&b.length<=max&&b.toString('base64')===value?b:null}
const goodPassword=p=>typeof p==='string'&&p.length>=12&&p.length<=256;
function derive(password,salt=crypto.randomBytes(16)){
 if(!goodPassword(password))throw new StoreError('Backup password must be 12 to 256 characters',400);
 return {salt,key:crypto.scryptSync(password,salt,32,{N:32768,r:8,p:1,maxmem:64*1024*1024})};
}
function validEnvelope(e){return !!(e&&e.version===1&&b64(e.salt,16)&&b64(e.nonce,12)&&b64(e.tag,16)&&b64(e.ciphertext,1,1024))}
function seal(credentials,record){const nonce=crypto.randomBytes(12),cipher=crypto.createCipheriv('aes-256-gcm',record.key,nonce);cipher.setAAD(AAD);const ciphertext=Buffer.concat([cipher.update(JSON.stringify(validateCredentials(credentials)),'utf8'),cipher.final()]);return {version:1,salt:record.salt.toString('base64'),nonce:nonce.toString('base64'),tag:cipher.getAuthTag().toString('base64'),ciphertext:ciphertext.toString('base64')}}
function open(envelope,password){let key;try{if(!validEnvelope(envelope))throw Error('Invalid envelope');key=derive(password,b64(envelope.salt,16)).key;const decipher=crypto.createDecipheriv('aes-256-gcm',key,b64(envelope.nonce,12));decipher.setAAD(AAD);decipher.setAuthTag(b64(envelope.tag,16));return validateCredentials(JSON.parse(Buffer.concat([decipher.update(b64(envelope.ciphertext,1,1024)),decipher.final()]).toString('utf8')))}catch{throw new StoreError('Incorrect backup password or damaged encrypted credentials',400)}finally{key?.fill(0)}}

// Persist only the derived key, encrypted by the OS. Without a Linux keyring,
// the key is session-only; never fall back to a plaintext key file.
class BackupKeyVault{
 constructor(file,{crypt=dpapi,secureAvailable=()=>true}={}){this.file=file;this.crypt=crypt;this.secureAvailable=secureAvailable;this.memory=null;this.sessionOnly=false}
 load(){if(this.memory)return this.memory;if(!fs.existsSync(this.file)||!this.secureAvailable())return null;try{const data=JSON.parse(this.crypt('unprotect',fs.readFileSync(this.file)).toString('utf8')),salt=b64(data.salt,16),key=b64(data.key,32);if(!salt||!key)throw Error('Invalid key record');return {salt,key}}catch{return null}}
 save(record){if(!this.secureAvailable()){this.clear();this.memory=record;this.sessionOnly=true;return}const payload=Buffer.from(JSON.stringify({salt:record.salt.toString('base64'),key:record.key.toString('base64')}));let temp;try{const encrypted=this.crypt('protect',payload);fs.mkdirSync(path.dirname(this.file),{recursive:true});temp=this.file+'.'+crypto.randomBytes(6).toString('hex')+'.tmp';fs.writeFileSync(temp,encrypted,{mode:0o600,flag:'wx'});fs.renameSync(temp,this.file);this.memory=null;this.sessionOnly=false}finally{payload.fill(0);if(temp)try{fs.unlinkSync(temp)}catch{}}}
 clear(){try{fs.unlinkSync(this.file)}catch(e){if(e.code!=='ENOENT')throw e}this.memory=null;this.sessionOnly=false}
}
module.exports={BackupKeyVault,derive,seal,open,validEnvelope};
