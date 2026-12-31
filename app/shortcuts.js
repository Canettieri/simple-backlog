'use strict';
// Shared by the renderer and backend so custom bindings are validated identically.
(()=>{
  const defaults=Object.freeze({add:'Ctrl+N',search:'Ctrl+F',settings:'Ctrl+,'});
  const actions=Object.freeze(Object.keys(defaults));
  const keyPattern=/^(?:Ctrl\+)?(?:Shift\+)?(?:[A-Z0-9,]|F[2346789]|F10)$/;
  const reserved=new Set(['Ctrl+A','Ctrl+C','Ctrl+V','Ctrl+X','Ctrl+Z','Ctrl+Y','Ctrl+W','Ctrl+Q','Ctrl+Shift+Z','Ctrl+Shift+W','Ctrl+Shift+Q','Ctrl+Shift+C','Ctrl+Shift+V']);
  const validKey=key=>typeof key==='string'&&keyPattern.test(key)&&!reserved.has(key);
  function validate(value){
    return !!value&&typeof value==='object'&&!Array.isArray(value)&&Object.keys(value).length===actions.length&&actions.every(a=>Object.hasOwn(value,a)&&validKey(value[a]))&&new Set(actions.map(a=>value[a])).size===actions.length;
  }
  function fromEvent(event){
    if(event.altKey||event.metaKey||event.isComposing||event.getModifierState?.('AltGraph'))return null;
    const key=event.key.length===1?event.key.toUpperCase():event.key;
    const value=(event.ctrlKey?'Ctrl+':'')+(event.shiftKey?'Shift+':'')+key;
    return validKey(value)?value:null;
  }
  function match(bindings,event,editing=false){
    if(event.repeat||event.defaultPrevented)return null;
    const key=fromEvent(event);
    // Unmodified and Shift-only keys must never interrupt text entry.
    if(!key||(editing&&!event.ctrlKey))return null;
    return actions.find(a=>bindings[a]===key)||null;
  }
  const api=Object.freeze({defaults,actions,validKey,validate,fromEvent,match});
  if(typeof module==='object'&&module.exports)module.exports=api;
  else window.BacklogShortcuts=api;
})();
