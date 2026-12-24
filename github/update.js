/* Only in the GitHub edition: the update button. */
(()=>{const U=window.Updates;if(!U)return;
const el=h=>{const t=document.createElement('template');t.innerHTML=h;return t.content.firstChild};
const top=el('<div class="card" id="upd" hidden style="padding:12px 14px;display:flex;align-items:center;justify-content:space-between;gap:12px"><span></span><button class="pill main">Update</button></div>');
document.querySelector('#p-alarm header').after(top);
const card=el('<div class="card" id="upd-set" style="padding:14px"><h2 style="padding-top:0">Updates</h2><p class="soft" style="padding-bottom:10px" aria-live="polite"></p><button class="pill"></button></div>');
const about=document.querySelector('#p-set .wrap').lastElementChild;about.before(card);
let asked=false;
const draw=()=>{const i=JSON.parse(U.info());
  top.hidden=!i.latest;top.style.display=i.latest?'flex':'none';top.querySelector('span').textContent='Version '+i.latest+' is ready';
  card.querySelector('p').textContent=i.busy?'Checking...':i.latest?'Version '+i.latest+' is ready. You have '+i.current+'.':asked&&i.failed?"Couldn't check. Are you online?":'You have version '+i.current+'.'+(asked&&i.checked?' It is the latest.':'');
  const b=card.querySelector('button');b.textContent=i.latest?'Update':'Check for updates';b.disabled=!!i.busy;b.classList.toggle('main',!!i.latest)};
top.querySelector('button').onclick=()=>U.get();
card.querySelector('button').onclick=e=>{e.stopPropagation(); /* not one of the look choices */
  if(JSON.parse(U.info()).latest)U.get();else{asked=true;U.check(true)}draw()};
const tick=()=>{U.check(false);draw()};tick();setInterval(tick,2000);
})();
