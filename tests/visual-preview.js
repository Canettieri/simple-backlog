'use strict';
(()=>{
  const requested=document.documentElement.dataset.preview || new URLSearchParams(location.search).get('view');
  let attempts=0;
  const previewTimer=setInterval(()=>{
    const item=document.querySelector('.navbutton[data-value="'+(requested==='stats'?'stats':'library')+'"]');
    if(item){clearInterval(previewTimer);item.click();if(requested==='detail')document.querySelector('.game')?.click();}
    else if(++attempts>100)clearInterval(previewTimer);
  },25);
})();