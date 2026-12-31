'use strict';
const {app,BrowserWindow,dialog,shell,safeStorage}=require('electron');
const fs=require('node:fs');
const os=require('node:os');
const path=require('node:path');
const assert=require('node:assert/strict');
const {LibraryStore}=require('../../backend/store.cjs');
const {createServer}=require('../../backend/server.cjs');
const {IgdbClient}=require('../../backend/igdb.cjs');
const {BackupManager}=require('../../backend/backup.cjs');
const {BackupKeyVault}=require('../../backend/backup-credentials.cjs');
const {LinuxCredentialVault}=require('./vault.cjs');

const selfTest=process.argv.includes('--self-test');
const demo=selfTest||process.argv.includes('--demo');
const dataHome=process.env.XDG_DATA_HOME&&path.isAbsolute(process.env.XDG_DATA_HOME)?process.env.XDG_DATA_HOME:path.join(os.homedir(),'.local','share');
const testRoot=selfTest?fs.mkdtempSync(path.join(os.tmpdir(),'simple-backlog-linux-test-')):null;
const root=path.join(testRoot||path.join(dataHome,'Simple Backlog'),demo?'demo':'library');
fs.mkdirSync(root,{recursive:true,mode:0o700});
const profile=path.join(root,'electron-profile');fs.mkdirSync(profile,{recursive:true,mode:0o700});
app.setPath('userData',profile);
app.enableSandbox();

let window,store,server,backups,closing=false,stopping,closed=false;
const portuguese=()=>app.getLocale().toLowerCase().startsWith('pt');
const bi=(pt,en)=>portuguese()?pt:en;
const dialogs={
  folder:async dir=>{const r=await dialog.showOpenDialog(window,{title:bi('Pasta de backup','Backup folder'),defaultPath:dir,properties:['openDirectory','createDirectory']});return r.canceled?null:r.filePaths[0]},
  save:async(dir,name)=>{const r=await dialog.showSaveDialog(window,{title:bi('Exportar backup','Export backup'),defaultPath:path.join(dir,name),filters:[{name:'Simple Backlog Backup',extensions:['slbbackup']}]});if(r.canceled)return null;const target=r.filePath.toLowerCase().endsWith('.slbbackup')?r.filePath:r.filePath+'.slbbackup';if(target!==r.filePath&&fs.existsSync(target)){const answer=await dialog.showMessageBox(window,{type:'question',message:bi('O arquivo de backup já existe. Deseja substituí-lo?','The backup file already exists. Replace it?'),buttons:[bi('Cancelar','Cancel'),bi('Substituir','Replace')],defaultId:0,cancelId:0});if(answer.response!==1)return null}return target},
  open:async dir=>{const r=await dialog.showOpenDialog(window,{title:bi('Restaurar backup','Restore backup'),defaultPath:dir,properties:['openFile'],filters:[{name:'Simple Backlog Backup',extensions:['slbbackup']}]});return r.canceled?null:r.filePaths[0]}
};
function approvedExternal(raw){try{const u=new URL(raw);return u.protocol==='https:'&&!u.username&&!u.password&&!u.port&&((u.hostname==='www.igdb.com'&&u.pathname==='/')||(u.hostname==='dev.twitch.tv'&&/^\/console\/apps\/?$/.test(u.pathname)))}catch{return false}}
async function stop(){
  if(stopping)return stopping;
  stopping=(async()=>{backups?.stop();await backups?.wait();if(server?.listening){const done=new Promise(resolve=>server.close(resolve));server.closeAllConnections();await done}store?.close();if(testRoot&&path.dirname(testRoot)===path.resolve(os.tmpdir())&&path.basename(testRoot).startsWith('simple-backlog-linux-test-')){try{fs.rmSync(testRoot,{recursive:true,force:true})}catch{}}})();return stopping;
}
async function finish(code){closed=true;try{await stop()}catch(e){console.error(e.message);code=1}if(window&&!window.isDestroyed())window.destroy();app.exit(code)}
async function requestClose(event){if(closed)return;event.preventDefault();if(closing)return;closing=true;try{for(let i=0;i<16;i++){if(window.isDestroyed()||await window.webContents.executeJavaScript('typeof window.SimpleBacklogCanClose === "function" && window.SimpleBacklogCanClose()')){await finish(0);return}await new Promise(r=>setTimeout(r,250))}await dialog.showMessageBox(window,{type:'warning',message:bi('Ainda há alterações ou backups em andamento. Aguarde e tente fechar novamente.','Changes or backups are still pending. Wait and try closing again.')})}catch{await dialog.showMessageBox(window,{type:'warning',message:bi('Não foi possível confirmar o salvamento. A janela permanecerá aberta.','Could not verify that changes were saved. The window will remain open.')})}finally{closing=false}}
async function start(){
  store=new LibraryStore(path.join(root,'biblioteca.sqlite'),{demo});
  const igdb=demo?null:new IgdbClient({vault:new LinuxCredentialVault(path.join(root,'igdb.credentials.enc'),safeStorage),coverDir:path.join(root,'covers')});
  backups=new BackupManager(store,{root,dialogs,igdb,keyVault:igdb?new BackupKeyVault(path.join(root,'backup-key.enc'),{crypt:igdb.vault.disk.crypt,secureAvailable:()=>igdb.vault.secureAvailable()}):null});
  const result=createServer(store,{igdb,backups,onPulse:()=>{}});server=result.server;
  await new Promise((resolve,reject)=>{server.once('error',reject);server.listen(0,'127.0.0.1',resolve)});
  const origin='http://127.0.0.1:'+server.address().port;
  backups.start();
  window=new BrowserWindow({width:1320,height:860,minWidth:850,minHeight:560,show:false,title:'Simple Backlog',backgroundColor:'#141a2a',icon:path.join(__dirname,'../../app/assets/app-icon.png'),autoHideMenuBar:true,webPreferences:{nodeIntegration:false,contextIsolation:true,sandbox:true,devTools:false,webSecurity:true}});
  window.removeMenu();
  const contents=window.webContents;
  contents.session.setPermissionRequestHandler((_c,_permission,callback)=>callback(false));
  contents.session.setPermissionCheckHandler(()=>false);
  contents.session.webRequest.onBeforeRequest((details,callback)=>{let allowed=false;try{allowed=new URL(details.url).origin===origin}catch{}callback({cancel:!allowed})});
  const internal=raw=>{try{return new URL(raw).origin===origin}catch{return false}};
  contents.on('will-navigate',(event,url)=>{if(!internal(url))event.preventDefault()});
  contents.on('will-redirect',(event,url)=>{if(!internal(url))event.preventDefault()});
  contents.setWindowOpenHandler(({url})=>{if(approvedExternal(url))shell.openExternal(url).catch(()=>{});return{action:'deny'}});
  contents.session.on('will-download',event=>event.preventDefault());
  window.on('close',requestClose);
  await window.loadURL(origin+'/#session='+result.token);
  if(selfTest){
    for(let i=0;i<80;i++){
      const state=await contents.executeJavaScript('({games:document.querySelectorAll(".game").length,ready:typeof window.SimpleBacklogCanClose==="function",node:typeof window.require})');
      if(state.games===10&&state.ready){
        assert.equal(state.node,'undefined');
        const tested=await contents.executeJavaScript(`(async()=>{
          const press=(key,ctrlKey=false,target=document.activeElement)=>target.dispatchEvent(new KeyboardEvent('keydown',{key,ctrlKey,bubbles:true,cancelable:true}));
          const check=(ok,label)=>{if(!ok)throw Error(label)};
          check(document.querySelector('.app-version')?.textContent==='v'+(await window.BacklogApi.state()).version,'package version visible');
          check(!document.body.dispatchEvent(new MouseEvent('contextmenu',{bubbles:true,cancelable:true})),'browser context menu suppressed');
          press('z',true,document.body);check(document.querySelector('#onlineSearch'),'default add');press('Escape');
          press('c',true,document.body);check(document.querySelector('#shortcutPanel'),'settings shortcut');
          document.querySelector('[data-action="editShortcut"][data-value="add"]').click();
          press('x',true,document.body);check(!document.querySelector('#shortcutError').hidden,'conflict rejected');press('g');
          for(let n=0;n<80&&!window.SimpleBacklogCanClose();n++)await new Promise(r=>setTimeout(r,50));
          check(window.SimpleBacklogCanClose(),'save completed');
          const state=await window.BacklogApi.state();check(state.shortcuts.add==='G','custom shortcut stored');
          press('x',true,document.body);const search=document.querySelector('#librarySearch');check(document.activeElement===search,'library search focused');
          press('g',false,search);check(!document.querySelector('#onlineSearch'),'typing protected');
          search.blur();press('g',false,document.body);check(document.querySelector('#onlineSearch'),'custom add');press('Escape');
          press('c',true,document.body);document.querySelector('[data-action="resetShortcuts"]').click();
          for(let n=0;n<80&&!window.SimpleBacklogCanClose();n++)await new Promise(r=>setTimeout(r,50));
          check((await window.BacklogApi.state()).shortcuts.add==='Ctrl+Z','defaults restored');
          document.querySelector('[data-action="nav"][data-value="stats"]').click();
          const monthYear=document.querySelector('#monthlyYear');check(monthYear,'monthly year selector');
          monthYear.value='2024';monthYear.dispatchEvent(new Event('change',{bubbles:true}));
          check(document.querySelectorAll('[data-month]').length===12,'twelve month columns');
          const expected=state.games.filter(g=>!g.trash).flatMap(g=>g.history).filter(h=>h.date?.startsWith('2024-')).length;
          check(Number(document.querySelector('[data-month-total]').dataset.monthTotal)===expected,'monthly history count');return true;
        })()`);
        assert.equal(tested,true);console.log('Linux Electron, SQLite, shortcuts, monthly statistics and UI self-test: OK');await finish(0);return
      }
      await new Promise(r=>setTimeout(r,250));
    }
    throw Error('Linux UI self-test timed out');
  }
  window.show();
}
if(!app.requestSingleInstanceLock()){app.exit(0)}else{
  app.on('second-instance',()=>{if(window&&!window.isDestroyed()){if(window.isMinimized())window.restore();window.focus()}});
  app.on('before-quit',e=>{if(!closed&&window&&!window.isDestroyed()){e.preventDefault();window.close()}});
  app.on('window-all-closed',()=>{if(!closed)finish(0)});
  process.on('SIGTERM',()=>finish(0));process.on('SIGINT',()=>finish(0));
  app.whenReady().then(start).catch(async e=>{console.error('Simple Backlog: '+e.message);if(!selfTest)dialog.showErrorBox('Simple Backlog',e.message);await finish(1)});
}
