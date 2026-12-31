'use strict';
(()=>{
  const requested=document.documentElement.dataset.preview || new URLSearchParams(location.search).get('view');
  let attempts=0;
  const previewTimer=setInterval(()=>{
    const item=document.querySelector('.navbutton[data-value="'+(requested==='stats'?'stats':'library')+'"]');
    if(item){clearInterval(previewTimer);item.click();if(requested==='context'){const card=document.querySelector('.game');if(card){const r=card.getBoundingClientRect();card.dispatchEvent(new MouseEvent('contextmenu',{bubbles:true,cancelable:true,clientX:r.left+30,clientY:r.top+30}))}}if(requested==='detail'||requested==='delete'){document.querySelector('.game')?.click();if(requested==='delete')document.querySelector('[data-action="delete"]')?.click()}}
    else if(++attempts>100)clearInterval(previewTimer);
  },25);
})();