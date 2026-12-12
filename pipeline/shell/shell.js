/* WANO module shell runtime. Deterministic; no network except same-origin fragments. */
(function(){
'use strict';
var APP=document.getElementById('app-content'),MOD=null,CUR=null,STACK=[];
var ICON={
 home:'<path d="M3 11l9-8 9 8"/><path d="M5 10v10h14V10"/>',
 heart:'<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.6l-1-1a5.5 5.5 0 0 0-7.8 7.8l1 1L12 21l7.8-7.8 1-1a5.5 5.5 0 0 0 0-7.6z"/>',
 chat:'<path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"/>',
 user:'<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
 work:'<rect x="5" y="4" width="14" height="17" rx="2"/><path d="M9 4v2h6V4M9 11h6M9 15h6"/>',
 gear:'<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3h0a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8v0a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>',
 shield:'<path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"/>',
 list:'<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>'
};
function $(s,r){return (r||document).querySelector(s)}
function $$(s,r){return [].slice.call((r||document).querySelectorAll(s))}
function toast(m){var t=$('.toast');t.textContent=m;t.classList.add('on');clearTimeout(toast._t);toast._t=setTimeout(function(){t.classList.remove('on')},2400)}
function routeId(){var h=location.hash.replace(/^#\/?/,'');return h||MOD.home}
function profileNav(info){
  var P=MOD.nav.profiles[info.profile]||MOD.nav.profiles.cockpit;
  var fam=MOD.nav.families[info.family]||null;
  var items=(fam&&fam.items)||P.items;
  return {items:items,badge:P.badge,label:P.fabLabel}
}
function renderNav(info){
  var n=profileNav(info),nav=$('.bottom-nav'),h='',i,seen=false;
  for(i=0;i<5;i++){
    if(i===2){h+='<div class="nav-fab-wrap" id="fab" data-fab="1"><div class="nav-fab"><svg class="fab-moped" viewBox="0 0 24 24" aria-hidden="true"><path d="M19 5c0-1.1-.9-2-2-2h-3v2h3v2.65L13.5 12H10V7H6c-2.21 0-4 1.79-4 4v3h2c0 1.66 1.34 3 3 3s3-1.34 3-3h4.5L19 8.35zM7 15c-.55 0-1-.45-1-1h2c0 .55-.45 1-1 1M5 4h5v2H5zm14 7c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3m0 4c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1M7 20h4v-2l6 3h-4v2z"/></svg></div><span class="fab-label">'+n.label+'</span><span class="fab-badge">'+n.badge+'</span></div>';continue}
    var it=n.items[i>2?i-1:i];
    var on=(it.route===info.id&&!seen);if(on)seen=true;
    h+='<div class="nav-item'+(on?' active':'')+'" data-route="'+it.route+'"><svg viewBox="0 0 24 24">'+ICON[it.icon]+'</svg><span>'+it.label+'</span></div>'
  }
  nav.innerHTML=h;nav.setAttribute('data-profile',info.profile);bindFab()
}
function setChrome(info){
  var hub=info.chrome==='hub';
  document.body.classList.toggle('hide-chrome',!hub);
  var bt=$('.back-title');if(bt)bt.textContent=info.title;
  APP.className=hub?'chrome-padding':'phone';
  var hd=$('header');if(hub&&hd)APP.style.paddingTop=hd.offsetHeight+'px';else APP.style.paddingTop='';
  document.documentElement.style.setProperty('--accent',MOD.theme.accent);
  $('#localityLabel').textContent=MOD.locality
}
function go(id){if(location.hash!=='#/'+id)location.hash='#/'+id;else load(id)}
function load(id){
  var info=MOD.routes[id];
  if(!info){APP.innerHTML='<div class="err">That screen is not available.</div>';return}
  info.id=id;CUR=info;
  APP.innerHTML='<div class="loading">Loading…</div>';
  fetch('s/'+id+'.html').then(function(r){if(!r.ok)throw 0;return r.text()}).then(function(t){
    if(CUR!==info)return;
    APP.innerHTML=t;setChrome(info);renderNav(info);window.scrollTo(0,0);document.title=info.title+' · WANO'
  }).catch(function(){APP.innerHTML='<div class="err">Offline. This screen opens once it has been loaded before.</div>';setChrome(info);renderNav(info)})
}
window.addEventListener('hashchange',function(){if(MOD)load(routeId())}); /* module.json may not have arrived yet on a slow network; its loader renders the current hash */
document.addEventListener('click',function(e){
  var r=e.target.closest('[data-route]');
  if(r&&!r.hasAttribute('data-fab')){go(r.getAttribute('data-route'));return}
  var tb=e.target.closest('.tab');if(tb){var tabs=tb.parentNode,i=$$('.tab',tabs).indexOf(tb);$$('.tab',tabs).forEach(function(x,j){x.classList.toggle('on',i===j)});var panes=$$('.pane',tabs.parentNode);panes.forEach(function(p,j){p.classList.toggle('on',i===j)});return}
  var ch=e.target.closest('.chips[data-multi] .chip');if(ch){ch.classList.toggle('on');return}
  var c1=e.target.closest('.chips:not([data-multi]) .chip');if(c1&&c1.parentNode.hasAttribute('data-single')){$$('.chip',c1.parentNode).forEach(function(x){x.classList.remove('on')});c1.classList.add('on');return}
  var dh=e.target.closest('.dh');if(dh){dh.parentNode.classList.toggle('on');return}
  var tg=e.target.closest('.tog');if(tg){tg.classList.toggle('on');return}
  var st=e.target.closest('.step i');if(st){var s=st.parentNode;s.classList.toggle('done');s.classList.remove('cur');return}
  var wk=e.target.closest('.wk div');if(wk){$$('div',wk.parentNode).forEach(function(x){x.classList.remove('on')});wk.classList.add('on');return}
  var b=e.target.closest('[data-act]');if(b){toast(b.getAttribute('data-act'));return}
});
/* theme */
function theme(t){document.documentElement.setAttribute('data-theme',t);try{localStorage.setItem('wano-theme',t)}catch(e){}$('meta[name=theme-color]').setAttribute('content',t==='light'?'#f6f4ef':'#050a08')}
function initTheme(){var t='dark';try{t=localStorage.getItem('wano-theme')||(matchMedia('(prefers-color-scheme: light)').matches?'light':'dark')}catch(e){}theme(t)}
/* FAB: tap -> Go, hold (~450ms) -> shell sheet, swipe left/right -> pinned screens */
var pins=[];
function bindFab(){
  var f=$('#fab');if(!f)return;var t0=0,x0=0,timer=null,held=false;
  function sheet(){
    var bg=$('.sheet-bg'),h='<div class="sheet"><h4>Switch shell</h4>';
    MOD.shells.forEach(function(s){h+='<div class="row" data-shell="'+s.id+'"><b>'+s.label+'</b><span class="v">'+(s.route?'open':'soon')+'</span></div>'});
    h+='<div class="row" data-theme-toggle="1"><b>Light / dark</b><span class="v">toggle</span></div></div>';
    bg.innerHTML=h;bg.classList.add('on')}
  f.addEventListener('pointerdown',function(e){t0=Date.now();x0=e.clientX;held=false;f.classList.add('hold');timer=setTimeout(function(){held=true;if(navigator.vibrate)navigator.vibrate(12);sheet()},450)});
  f.addEventListener('pointerup',function(e){clearTimeout(timer);f.classList.remove('hold');if(held)return;var dx=e.clientX-x0;
    if(Math.abs(dx)>40){var L=MOD.pins;if(L.length){var i=L.indexOf(CUR.id);go(L[((i<0?0:i)+(dx<0?1:L.length-1))%L.length])}return}
    if(MOD.fabRoute)go(MOD.fabRoute);else toast('Go opens here once the Go shell is connected')});
  f.addEventListener('pointercancel',function(){clearTimeout(timer);f.classList.remove('hold')});
  f.addEventListener('contextmenu',function(e){e.preventDefault()})
}
document.addEventListener('click',function(e){
  var bg=$('.sheet-bg');
  if(e.target===bg){bg.classList.remove('on');return}
  var s=e.target.closest('[data-shell]');if(s){var sh=MOD.shells.filter(function(x){return x.id===s.getAttribute('data-shell')})[0];bg.classList.remove('on');if(sh&&sh.route)go(sh.route);else toast(sh.label+' opens when it is connected');return}
  if(e.target.closest('[data-theme-toggle]')){theme(document.documentElement.getAttribute('data-theme')==='light'?'dark':'light');bg.classList.remove('on')}
});
$('#backBtn').addEventListener('click',function(){if(history.length>1)history.back();else go(MOD.home)});
$('#menuBtn').addEventListener('click',function(){theme(document.documentElement.getAttribute('data-theme')==='light'?'dark':'light')});
$('#notifBtn').addEventListener('click',function(){toast('No new notifications')});
$('#searchInput').addEventListener('keydown',function(e){if(e.key==='Enter'){var q=this.value.trim().toLowerCase();if(!q)return;var hit=Object.keys(MOD.routes).filter(function(k){return MOD.routes[k].title.toLowerCase().indexOf(q)>=0})[0];if(hit){this.value='';go(hit)}else toast('Nothing matched')}});
initTheme();
document.documentElement.classList.add('icons-ready');
fetch('module.json').then(function(r){return r.json()}).then(function(m){MOD=m;load(routeId())});
if('serviceWorker' in navigator)navigator.serviceWorker.register('sw.js').catch(function(){});
})();
