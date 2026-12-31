'use strict';
const fs=require('node:fs');const path=require('node:path');const {spawnSync}=require('node:child_process');const {StoreError}=require('./store.cjs');
function dpapi(operation,bytes){if(process.platform!=='win32')throw new StoreError('Credential protection requires Windows',503);const method=operation==='protect'?'Protect':'Unprotect';const script=`$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; $bytes=[Convert]::FromBase64String([Console]::In.ReadToEnd().Trim()); $output=[System.Security.Cryptography.ProtectedData]::${method}($bytes,$null,[System.Security.Cryptography.DataProtectionScope]::CurrentUser); [Console]::Write([Convert]::ToBase64String($output))`;const result=spawnSync('powershell.exe',['-NoProfile','-NonInteractive','-Command',script],{input:Buffer.from(bytes).toString('base64'),encoding:'utf8',windowsHide:true,timeout:15000,maxBuffer:65536});if(result.error||result.status!==0||!result.stdout?.trim())throw new StoreError('Windows could not protect or unlock the API credentials',503);return Buffer.from(result.stdout.trim(),'base64')}
function validateCredentials(c){if(!c||typeof c.clientId!=='string'||typeof c.clientSecret!=='string'||!/^[A-Za-z0-9_-]{8,128}$/.test(c.clientId)||!/^[A-Za-z0-9_-]{8,256}$/.test(c.clientSecret))throw new StoreError('Enter a valid Client ID and Client Secret',400);return{clientId:c.clientId,clientSecret:c.clientSecret}}
class CredentialVault{
 constructor(file,crypt=dpapi){this.file=file;this.crypt=crypt}
 exists(){return fs.existsSync(this.file)}
 load(){if(!this.exists())return null;try{return validateCredentials(JSON.parse(this.crypt('unprotect',fs.readFileSync(this.file)).toString('utf8')))}catch{throw new StoreError('Saved API credentials could not be unlocked. Enter them again.',503)}}
 save(c){const encrypted=this.crypt('protect',Buffer.from(JSON.stringify(validateCredentials(c)),'utf8'));fs.mkdirSync(path.dirname(this.file),{recursive:true});const temp=this.file+'.tmp';fs.writeFileSync(temp,encrypted,{mode:0o600});fs.renameSync(temp,this.file)}
 clear(){try{fs.unlinkSync(this.file)}catch(e){if(e.code!=='ENOENT')throw e}}
}
module.exports={CredentialVault,validateCredentials,dpapi};
