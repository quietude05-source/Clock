/* Only in the GitHub edition: the update button. */
(()=>{const U=window.Updates;if(!U)return;
const el=h=>{const t=document.createElement('template');t.innerHTML=h;return t.content.firstChild};
const top=el('<div class="card" id="upd" hidden style="padding:12px 14px;display:flex;align-items:center;justify-content:space-between;gap:12px"><span></span><button class="pill main">Update</button></div>');
document.querySelector('#p-alarm header').after(top);
const card=el('<div class="card" id="upd-set" style="padding:14px"><h2 style="padding-top:0">Updates</h2><p class="soft" style="padding-bottom:10px" aria-live="polite"></p><button class="pill"></button></div>');
const about=document.querySelector('#p-set .wrap').lastElementChild;about.before(card);
const style=el('<style>#upop{margin:auto;width:min(320px,calc(100% - 48px));border:0;border-radius:22px;padding:22px 20px 16px;background:var(--bg);color:inherit;box-shadow:0 12px 40px #0006}#upop::backdrop{background:#0008}#upop h2{padding:0 0 6px}#upop div{display:flex;justify-content:flex-end;gap:10px;padding-top:18px}</style>');
const pop=el('<dialog id="upop" aria-labelledby="upop-t"><h2 id="upop-t">Update available</h2><p class="soft"></p><div><button class="pill" id="upop-later">Later</button><button class="pill main" id="upop-go" autofocus>Update</button></div></dialog>');
document.head.append(style);document.body.append(pop);
pop.querySelector('#upop-later').onclick=()=>pop.close();
pop.querySelector('#upop-go').onclick=()=>{pop.close();U.get()};
const back=window.goBack;window.goBack=()=>pop.open?(pop.close(),true):!!(back&&back());
let asked=false,shown='';
const draw=()=>{const i=JSON.parse(U.info());
  top.hidden=!i.latest;top.style.display=i.latest?'flex':'none';top.querySelector('span').textContent='Version '+i.latest+' is ready';
  card.querySelector('p').textContent=i.busy?'Checking...':i.latest?'Version '+i.latest+' is ready. You have '+i.current+'.':asked&&i.failed?"Couldn't check. Are you online?":'You have version '+i.current+'.'+(asked&&i.checked?' It is the latest.':'');
  const b=card.querySelector('button');b.textContent=i.latest?'Update':'Check for updates';b.disabled=!!i.busy;b.classList.toggle('main',!!i.latest);
  /* pops once for each new version every time the app starts; never on top of another window */
  if(i.latest&&shown!==i.latest&&!document.querySelector('dialog[open]')){shown=i.latest;pop.querySelector('p').textContent='Version '+i.latest+' is ready. You have '+i.current+'.';pop.showModal()}};
top.querySelector('button').onclick=()=>U.get();
card.querySelector('button').onclick=e=>{e.stopPropagation(); /* not one of the look choices */
  if(JSON.parse(U.info()).latest)U.get();else{asked=true;U.check(true)}draw()};
const tick=()=>{U.check(false);draw()};tick();setInterval(tick,2000);
})();
