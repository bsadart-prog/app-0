/* FAB guide. The ghost fingertip is stationed ON the Go button and beckons it (a faint tap, every few seconds) until the user has used a swipe or a hold once.
   Touching the button brings the gesture card up and the ghost demonstrates the swipe while the finger is down; letting go folds it away. A plain tap still just opens Go. */
(function(){
var D=document,K='wano.fabguide2';
function g(k){try{return localStorage.getItem(k)}catch(e){return null}}function s(k,v){try{localStorage.setItem(k,v)}catch(e){}}
if(/[?&]embed=1/.test(location.search)||/[?&]noguide/.test(location.search))return;
var t0=+g(K)||0,LEARNED=!!(t0&&Date.now()-t0<14*864e5); /* learned: the fingertip settles into the middle of the button for 14 days, then it beckons again */
var ST=[{k:'tap',t:'Tap',d:'opens Go'},{k:'hold',t:'Hold',d:'switches cockpit'},{k:'swipe',t:'Swipe',d:'jumps between pinned screens'}];
var css=D.createElement('style');css.textContent=
'.fg-gh{position:fixed;z-index:91;width:44px;height:44px;margin:-22px 0 0 -22px;border-radius:50%;background:radial-gradient(circle,rgba(255,255,255,.07),transparent 70%);border:1px solid rgba(255,255,255,.06);pointer-events:none;opacity:0}'
+'.fg-gh::after{content:"";position:absolute;inset:-9px;border-radius:50%;border:1.5px solid rgba(255,255,255,.62);opacity:0}'
+'.fg-gh.beck{animation:fgB 5.5s ease-in-out infinite}.fg-gh.beck::after{animation:fgBr 5.5s ease-out infinite}'
+'.fg-gh.swipe{animation:fgGs 1.8s ease-in-out infinite}'
+'@keyframes fgB{0%,60%{opacity:0;transform:translateY(16px) scale(1)}70%{opacity:.6;transform:translateY(2px)}78%{opacity:.6;transform:scale(.82)}86%{opacity:.6;transform:scale(1)}100%{opacity:0;transform:translateY(-6px)}}'
+'@keyframes fgBr{0%,76%{opacity:0;transform:scale(.8)}82%{opacity:.75}100%{opacity:0;transform:scale(2.2)}}'
+'@keyframes fgGs{0%{opacity:0;transform:translateX(0)}15%{opacity:.7}40%{transform:translateX(-52px)}70%{transform:translateX(52px)}90%{opacity:.7}100%{opacity:0;transform:translateX(0)}}'
+'.fg-card{position:fixed;left:50%;bottom:calc(132px + env(safe-area-inset-bottom,0px));transform:translate(-50%,10px);width:min(86vw,320px);z-index:92;padding:11px 14px 10px;border-radius:20px;background:rgba(18,28,24,.62);color:rgba(255,255,255,.82);border:1px solid rgba(255,255,255,.16);-webkit-backdrop-filter:blur(14px);backdrop-filter:blur(14px);font:400 13px/1.4 "Figtree",system-ui,sans-serif;opacity:0;pointer-events:none;transition:opacity .22s,transform .22s}'
+'.fg-card.on{opacity:1;transform:translate(-50%,0)}html[data-theme=light] .fg-card{background:rgba(255,255,255,.7);color:rgba(16,32,27,.8);border-color:rgba(16,32,27,.12)}'
+'.fg-card h4{margin:0 0 5px;font:400 11px "Figtree",system-ui,sans-serif;letter-spacing:.14em;text-transform:uppercase;opacity:.7}.fg-r{display:flex;gap:10px;padding:3px 2px}.fg-r b{min-width:48px;font-weight:400;color:#ff9a3c}'
+'.fg-gh.settle{width:30px;height:30px;margin:-15px 0 0 -15px;border:1px solid rgba(255,255,255,.07);background:radial-gradient(circle,rgba(255,255,255,.06),transparent 70%);animation:fgS 2.8s ease-in-out infinite}.fg-gh.settle::after{inset:-8px;border-color:rgba(255,255,255,.62);animation:fgSr 2.8s ease-out infinite}'
+'@keyframes fgS{0%,100%{opacity:.7;transform:scale(.9)}50%{opacity:1;transform:scale(1.05)}}@keyframes fgSr{0%{opacity:.15;transform:scale(.7)}35%{opacity:.7}100%{opacity:0;transform:scale(2.3)}}'
+'@media (prefers-reduced-motion:reduce){.fg-gh{animation:none!important;opacity:.35}}';
D.head.appendChild(css);
function init(){var fab=D.querySelector('.nav-fab');if(!fab||fab.__fg)return;fab.__fg=1;
 var gh=D.createElement('div');gh.className='fg-gh '+(LEARNED?'settle':'beck');D.body.appendChild(gh);
 var c=D.createElement('div');c.className='fg-card';c.innerHTML='<h4>Your Go button</h4>'+ST.map(function(x){return '<div class="fg-r"><b>'+x.t+'</b><span>'+x.d+'</span></div>'}).join('');D.body.appendChild(c);
 function place(){var r=fab.getBoundingClientRect();gh.style.left=(r.left+r.width/2)+'px';gh.style.top=(r.top+r.height/2)+'px'}
 place();addEventListener('resize',place);setInterval(place,1500);
 if(LEARNED)return;
 var down=0,sx=0,moved=false;
 fab.addEventListener('pointerdown',function(e){down=Date.now();sx=e.clientX;moved=false;c.classList.add('on');gh.className='fg-gh swipe';place()},{passive:true});
 fab.addEventListener('pointermove',function(e){if(Math.abs(e.clientX-sx)>24)moved=true},{passive:true});
 function up(){if(!down)return;var held=Date.now()-down>450;down=0;c.classList.remove('on');var L=moved||held;gh.className='fg-gh '+(L?'settle':'beck');if(L)s(K,String(Date.now()))}
 ['pointerup','pointercancel','pointerleave'].forEach(function(ev){fab.addEventListener(ev,up,{passive:true})})}
if(D.readyState==='loading')D.addEventListener('DOMContentLoaded',init);else init();
setTimeout(init,1500);
})();
