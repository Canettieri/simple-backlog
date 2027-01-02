'use strict';
const path=require('node:path');
const fs=require('node:fs');
const os=require('node:os');
const {spawn}=require('node:child_process');
const {LibraryStore}=require('./store.cjs');
const {createServer}=require('./server.cjs');
const {CredentialVault}=require('./credentials.cjs');
const {IgdbClient}=require('./igdb.cjs');
const {BackupManager}=require('./backup.cjs');
const {OneDriveBackup,OneDriveVault}=require('./onedrive.cjs');
const {BackupKeyVault}=require('./backup-credentials.cjs');
const {BrowserSession}=require('./session.cjs');
const dialogs=require('./dialogs.cjs');
const demo=!process.argv.includes('--real');
const hosted=process.argv.includes('--hosted');
const base=process.env.LOCALAPPDATA;
if(!base)throw Error('LOCALAPPDATA não encontrado. Inicie pelo Windows.');
const mode=path.join(base,'Simple Backlog',demo?'demo':'library');
fs.mkdirSync(mode,{recursive:true});
const lockFile=path.join(mode,'app.lock');
let lock;
function acquire(){
  try{return fs.openSync(lockFile,'wx')}
  catch(e){
    if(e.code!=='EEXIST')throw e;
    try{
      const pid=Number(fs.readFileSync(lockFile,'utf8'));
      if(!Number.isSafeInteger(pid)||pid<=0)throw Error('Registro de execução inválido.');
      process.kill(pid,0);
      throw Error('O Simple Backlog já está aberto.');
    }catch(test){if(test.code!=='ESRCH')throw test}
    fs.unlinkSync(lockFile);return fs.openSync(lockFile,'wx');
  }
}
try{lock=acquire();fs.writeFileSync(lock,String(process.pid))}
catch(e){console.error(e.message);process.exit(1)}
const logFile=path.join(mode,'launch.log');
function log(message){try{fs.appendFileSync(logFile,new Date().toISOString()+' '+message+'\n')}catch{}}
try{fs.writeFileSync(logFile,'')}catch{}
let store,server,child,backups,profile,monitor,finished=false;
const session=new BrowserSession();
async function stop(code=0){
  if(finished)return;finished=true;
  clearInterval(monitor);
  if(hosted){process.stdin.pause();process.stdin.destroy();}
  if(child&&!child.killed&&child.exitCode===null)child.kill();
  if(server){server.close();server.closeAllConnections?.()}
  try{if(backups){backups.stop();await backups.wait()}}catch(e){log('Backup shutdown: '+e.message);code=1}
  try{if(store)store.close()}catch(e){log('Database shutdown: '+e.message);code=1}
  try{fs.closeSync(lock);fs.unlinkSync(lockFile)}catch{}
  // Only this launch's newly created temporary browser profile, never the library.
  if(profile){
    const parent=path.resolve(os.tmpdir());
    const target=path.resolve(profile);
    if(path.dirname(target)===parent&&path.basename(target).startsWith('simple-backlog-edge-')){
      try{fs.rmSync(target,{recursive:true,force:true,maxRetries:2,retryDelay:100})}catch{log('Temporary browser profile could not be removed.')}
    }
  }
  log('Service stopped (code '+code+').');
  process.exitCode=code;
}
process.on('SIGINT',()=>stop());process.on('SIGTERM',()=>stop());
if(hosted){process.stdin.once('end',()=>stop());process.stdin.once('error',()=>stop());process.stdin.resume();}
try{
  log('Service starting.');
  store=new LibraryStore(path.join(mode,'biblioteca.sqlite'),{demo});
  const igdb=demo?null:new IgdbClient({vault:new CredentialVault(path.join(mode,'igdb.credentials.enc')),coverDir:path.join(mode,'covers')});
  backups=new BackupManager(store,{root:mode,dialogs,igdb,keyVault:igdb?new BackupKeyVault(path.join(mode,'backup-key.enc')):null});
  if(!demo)backups.cloud=new OneDriveBackup(backups,{root:mode,vault:new OneDriveVault(path.join(mode,'onedrive-token.enc'))});
  const result=createServer(store,{igdb,backups,onPulse:()=>{if(session.lastSeen===null)log('Interface connected.');session.pulse()}});
  server=result.server;
  const edgePaths=[process.env.EDGE_PATH,path.join(process.env['ProgramFiles(x86)']||'C:\\Program Files (x86)','Microsoft','Edge','Application','msedge.exe'),path.join(process.env.ProgramFiles||'C:\\Program Files','Microsoft','Edge','Application','msedge.exe')].filter(Boolean);
  const edge=hosted?null:edgePaths.find(p=>fs.existsSync(p));
  if(!hosted&&!edge)throw Error('Microsoft Edge não encontrado. Defina EDGE_PATH para o executável.');
  server.on('error',e=>{log('Server error: '+e.message);console.error('Erro na interface local:',e.message);stop(1)});
  server.listen(0,'127.0.0.1',()=>{
    try{
      backups.start();
      const url='http://127.0.0.1:'+server.address().port+'/#session='+result.token;
      log('Loopback service ready.');
      if(hosted){console.log('SLB_READY '+url);return;}
      // A fresh profile prevents a previous Edge process from receiving the new window.
      profile=fs.mkdtempSync(path.join(os.tmpdir(),'simple-backlog-edge-'));
      console.log('Simple Backlog — serviço local iniciado.');
      child=spawn(edge,['--app='+url,'--user-data-dir='+profile,'--no-first-run','--no-default-browser-check','--disable-background-mode','--disable-background-timer-throttling','--disable-renderer-backgrounding','--disable-features=msEdgeStartupBoost','--window-size=1440,960'],{stdio:'ignore',windowsHide:false});
      child.once('error',e=>{log('Edge launch error: '+e.message);console.error('Não foi possível abrir a janela:',e.message);stop(1)});
      child.once('exit',code=>{log('Edge launcher exited (code '+code+'). Waiting for interface.');session.browserExited(code)});
      monitor=setInterval(()=>{const outcome=session.outcome();if(outcome){log(outcome.reason);if(outcome.code)console.error('A interface não se conectou ao serviço local. Consulte launch.log na pasta de dados.');stop(outcome.code)}},1000);
    }catch(e){log('Startup error: '+e.message);console.error(e.message);stop(1)}
  });
}catch(e){log('Startup error: '+e.message);console.error(e.message);stop(1)}