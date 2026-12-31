'use strict';
const {CredentialVault,validateCredentials}=require('../../backend/credentials.cjs');
const {StoreError}=require('../../backend/store.cjs');

// A Linux desktop without a usable keyring must never fall back to basic_text.
class LinuxCredentialVault {
  constructor(file,safeStorage){
    this.safeStorage=safeStorage;this.memory=null;this.sessionOnly=false;
    this.disk=new CredentialVault(file,(operation,bytes)=>{
      if(!this.secureAvailable())throw new StoreError('Secure Linux keyring is not available',503);
      return operation==='protect'?safeStorage.encryptString(bytes.toString('utf8')):Buffer.from(safeStorage.decryptString(bytes),'utf8');
    });
  }
  secureAvailable(){try{return this.safeStorage.isEncryptionAvailable()&&['gnome_libsecret','kwallet','kwallet5','kwallet6'].includes(this.safeStorage.getSelectedStorageBackend())}catch{return false}}
  exists(){return !!this.memory||this.disk.exists()}
  load(){return this.memory||this.disk.load()}
  save(value){
    const credentials=validateCredentials(value);
    if(this.secureAvailable()){this.disk.save(credentials);this.memory=null;this.sessionOnly=false;return}
    this.memory=credentials;this.sessionOnly=true;
  }
  clear(){this.disk.clear();this.memory=null;this.sessionOnly=false}
}
module.exports={LinuxCredentialVault};
