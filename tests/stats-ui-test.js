'use strict';
(async()=>{
 const out=document.querySelector('#test-result');let count=0;
 const check=(yes,label)=>{if(!yes)throw Error(label);count++};
 const year=String(demoYear),past=String(demoYear-12),second=String(demoYear-1);
 const entry=(date,time='')=>({date,time,platform:'PC'});
 const select=year=>{const el=document.querySelector('#monthlyYear');el.value=year;el.dispatchEvent(new Event('change',{bubbles:true}))};
 const monthly=m=>Number(document.querySelector(`[data-month="${m}"]`).dataset.count);
 const total=()=>Number(document.querySelector('[data-month-total]').dataset.monthTotal);
 const annual=y=>Number(document.querySelector(`[data-year="${y}"]`).dataset.count);
 try{
  for(const g of testState.games){g.history=[];g.trash=false;g.myPlatforms=[]}testState.games[0].myPlatforms=['PC','Xbox Series'];testState.games[1].myPlatforms=['PC'];
  testState.games[0].history=[entry(year+'-01-01','00:00'),entry(year+'-01-31','23:59'),entry(year+'-12-31','23:59'),entry(year),entry('')];
  testState.games[1].history=[entry(second+'-02-15'),entry(past),entry(past+'-08-12')];
  testState.games[2].history=[entry(year+'-01-01','01:00')];testState.games[2].trash=true;
  await bootstrap();action('nav','stats');
  check(document.querySelector('#monthlyYear').value===year,'current year selected');const platformCounts=new Map([...document.querySelectorAll('.chart-platform .barrow')].map(row=>[row.querySelector('span').textContent,Number(row.querySelector('b').textContent)]));check(platformCounts.get('PC')===2&&platformCounts.get('Xbox Series')===1,'multi-platform games are counted once per personal platform');
  check(document.querySelectorAll('[data-month]').length===12,'12 months displayed');
  check(monthly(1)===2&&monthly(12)===1&&monthly(2)===0,'repeat completions, month boundaries and trash exclusion');
  check(total()===3&&annual(year)===4,'month total excludes year-only entry, annual includes it');check(document.querySelector('[data-undated]').dataset.undated==='1'&&document.querySelector('[data-metric="trophy"] .value').textContent==='8','undated completion counted in overall totals but not years');
  check(document.querySelector('[data-year-only]').dataset.yearOnly==='1','year-only explanation');
  check(annual(past)===2,'historical year included in annual chart');
  select(second);check(monthly(2)===1&&monthly(1)===0&&total()===1,'select another year');
  check(!document.querySelector('[data-year-only]'),'no unexplained month count');
  select(past);check(monthly(8)===1&&total()===1&&document.querySelector('[data-year-only]').dataset.yearOnly==='1','older historical month');
  check(await window.SimpleBacklogCanClose(),'changing year does not enqueue library changes');
  testState.language='en';await bootstrap();
  check(document.querySelector('#monthlyYear').value===past&&document.querySelector('.monthly-panel h2').textContent==='Completions by month','selection and English localization');
  check(document.querySelector('[data-month="8"]').textContent.includes('Aug'),'English month name');
  testState.games=[];await bootstrap();
  check(document.querySelector('#monthlyYear').value===year&&total()===0,'empty library falls back to current year');
  check([...document.querySelectorAll('[data-month]')].every(el=>el.dataset.count==='0'),'empty months zeroed');
  out.textContent=`PASS: ${count} checks`;
 }catch(e){out.textContent='FAIL: '+e.message;console.error(e)}
})();
