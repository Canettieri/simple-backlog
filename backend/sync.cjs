'use strict';
const {isDeepStrictEqual:equal}=require('node:util');
const {randomUUID}=require('node:crypto');
const {personal,StoreError,validateNewStatuses,validMyPlatforms,conflictingStatuses}=require('./store.cjs');
const uuid=/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
const fields=new Set(['status','rating','hours','myPlatforms','notes','favorite','complete','trash','history','dlcs']);
const key=id=>'sync_receipt_'+id;
const setting=(store,k,v)=>store.db.prepare('INSERT INTO app_settings(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value').run(k,v);
function identity(store){
 let id=store.setting('sync_library_id');
 if(!uuid.test(id||''))store.transaction(()=>{id=randomUUID();setting(store,'sync_library_id',id);store.touch()});
 return id;
}
function applyEdit(store,op,libraryId){
 if(!op||op.version!==1||op.libraryId!==libraryId||!uuid.test(op.opId||'')||!Number.isSafeInteger(op.gameId)||op.gameId<=0||!op.base||!op.changes||Array.isArray(op.base)||Array.isArray(op.changes))throw new StoreError('Invalid sync operation');
 const names=Object.keys(op.changes);
 if(!names.length||names.some(k=>!fields.has(k)||!Object.hasOwn(op.base,k))||Object.keys(op.base).length!==names.length)throw new StoreError('Invalid sync fields');
 return store.transaction(()=>{
  const existing=store.setting(key(op.opId));if(existing)return existing;
  const game=store.get(op.gameId);let result='applied';
  if(!game)result='missing';
  else {
   const original=JSON.parse(JSON.stringify(personal(game))),next={...original};
   const conflict=names.some(k=>!equal(original[k],op.base[k])&&!equal(original[k],op.changes[k]));
   if(conflict)result='conflict';
   else{
    for(const k of names)next[k]=op.changes[k];
    // Satisfy the same write invariants as the desktop; never drop history or overwrite a trashed game accidentally.
    try{
     store.validate(next,{dlcs:game.dlcs});
     if(conflictingStatuses(next.status).some(s=>!conflictingStatuses(original.status).includes(s)))throw new StoreError('Conflicting statuses');
     if(next.history.length<original.history.length||original.history.some((h,i)=>!equal(h,next.history[i])))throw new StoreError('Completion history cannot be discarded');
     if(next.status.includes('finished')&&!next.history.length)throw new StoreError('Completion required');
     if(game.trash&&!names.includes('trash'))throw new StoreError('Game in trash');
    }catch(e){if(!(e instanceof StoreError)&&!(e instanceof TypeError))throw e;result='conflict'}
    if(result==='applied'&&!equal(original,next)){
     store.db.prepare('UPDATE games SET rating=?,hours=?,played=?,my_platforms=?,notes=?,favorite=?,complete=?,trashed=?,revision=revision+1 WHERE id=?').run(next.rating,next.hours,next.history.length>original.history.length?next.history.at(-1).platform:next.played,JSON.stringify(next.myPlatforms),next.notes,+next.favorite,+next.complete,+next.trash,game.id);
     store.children(game.id,next);
    }
   }
  }
  setting(store,key(op.opId),result);store.touch();return result;
 });
}
async function applyAdd(store,op,libraryId,igdb){
 if(!op||op.version!==1||op.kind!=='add'||op.libraryId!==libraryId||!uuid.test(op.opId||'')||!Number.isSafeInteger(op.gameId)||op.gameId<=0)throw new StoreError('Invalid addition',400);
 const receipt=result=>{setting(store,key(op.opId),result);store.touch();return result};
 const existing=store.setting(key(op.opId));if(existing)return existing;
 if(store.get(op.gameId))return store.transaction(()=>receipt('duplicate'));
 let status;
 try{status=validateNewStatuses(op.status);if(!validMyPlatforms(op.myPlatforms))throw new StoreError('Invalid platforms');if(status.includes('finished')&&(!op.completion||typeof op.completion.date!=='string'||typeof op.completion.time!=='string'||typeof op.completion.platform!=='string'))throw new StoreError('Completion required')}
 catch(e){if(e instanceof StoreError)return store.transaction(()=>receipt('conflict'));throw e}
 if(!igdb||store.demo)throw new StoreError('sync_igdb_unavailable',503);
 let g;try{g=await igdb.details(op.gameId)}catch(e){if(e.status===404)return store.transaction(()=>receipt('missing'));throw e}
 if(g.source!=='igdb'||g.id!==op.gameId)throw new StoreError('Invalid catalog source',502);
 if(g.coverId)await igdb.cover(g.coverId,'big',{allowed:true});
 return store.transaction(()=>{
  const previous=store.setting(key(op.opId));if(previous)return previous;
  if(store.get(g.id))return receipt('duplicate');
  const finished=status.includes('finished'),p={status,rating:null,hours:null,played:finished?op.completion.platform:'',myPlatforms:op.myPlatforms,notes:'',favorite:false,complete:false,trash:false,history:finished?[op.completion]:[],dlcs:g.dlcs.map(d=>({name:d.name,status:'notPlayed'}))};
  try{store.validate(p,g)}catch(e){if(e instanceof StoreError||e instanceof TypeError)return receipt('conflict');throw e}
  store.insert(g,p);return receipt('applied');
 });
}
async function catalogSearch(igdb,request,libraryId,deviceId,now){
 if(!request||request.version!==1||request.libraryId!==libraryId||request.deviceId!==deviceId||!uuid.test(request.requestId||'')||typeof request.query!=='string'||request.query.trim().length<2||request.query.length>120||!Number.isFinite(request.createdAt)||request.createdAt<now-120000||request.createdAt>now+30000)return null;
 const result={version:1,libraryId,deviceId,requestId:request.requestId};
 try{if(!igdb)throw new Error();const games=await igdb.search(request.query.trim());return {...result,games:games.slice(0,40).map(({id,name,year,platforms,coverId})=>({id,name,year,platforms,coverId}))}}
 catch{return {...result,error:'Não foi possível consultar a IGDB no PC. Verifique a conexão e a configuração da IGDB.'}}
}
module.exports={identity,applyEdit,applyAdd,catalogSearch,uuid,key};
