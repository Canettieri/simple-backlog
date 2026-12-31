'use strict';
// Shared by the renderer and backend so custom bindings are validated identically.
(()=>{
  const defaults=Object.freeze({add:'Ctrl+Z',search:'Ctrl+X',settings:'Ctrl+C',filters:'Ctrl+V'});
  const actions=Object.freeze(Object.keys(defaults));
  const keyPattern=/^(?:Ctrl\+)?(?:Shift\+)?(?:[A-Z0-9,]|F[2346789]|F10)$/;
  const reserved=new Set(['Ctrl+W','Ctrl+Q','Ctrl+Shift+W','Ctrl+Shift+Q']);
  const textCommands=new Set(['Ctrl+A','Ctrl+C','Ctrl+V','Ctrl+X','Ctrl+Z','Ctrl+Y','Ctrl+Shift+Z','Ctrl+Shift+C','Ctrl+Shift+V','Ctrl+Shift+X','Ctrl+Shift+A','Ctrl+Shift+Y']);
  const validKey=key=>typeof key==='string'&&keyPattern.test(key)&&!reserved.has(key);
  function validate(value){
    return !!value&&typeof value==='object'&&!Array.isArray(value)&&Object.keys(value).length===actions.length&&actions.every(a=>Object.hasOwn(value,a)&&validKey(value[a]))&&new Set(actions.map(a=>value[a])).size===actions.length;
  }
  function normalizeSaved(value){
    if(validate(value))return {...value};
    // Preserve the three original bindings, including a customized search shortcut.
    const legacy=actions.filter(a=>a!=='filters');
    if(value&&typeof value==='object'&&!Array.isArray(value)&&Object.keys(value).length===legacy.length&&legacy.every(a=>Object.hasOwn(value,a)&&validKey(value[a]))&&new Set(legacy.map(a=>value[a])).size===legacy.length){
      const available=[defaults.filters,'Ctrl+Shift+G','Ctrl+Shift+H','Ctrl+Shift+J'].find(k=>!legacy.some(a=>value[a]===k));
      return {...value,filters:available};
    }
    return {...defaults};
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
    // Preserve native editing commands as well as ordinary typing.
    if(!key||(editing&&(!event.ctrlKey||textCommands.has(key))))return null;
    return actions.find(a=>bindings[a]===key)||null;
  }
  const api=Object.freeze({defaults,actions,validKey,validate,normalizeSaved,fromEvent,match});
  if(typeof module==='object'&&module.exports)module.exports=api;
  else window.BacklogShortcuts=api;
})();
