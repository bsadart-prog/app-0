/* WANO action sheets: one module, one look, used by the landing and by every hub.
   WanoActions.open(biz, opts)  the card shown when a business is tapped
   WanoActions.act(action, biz, opts)  one action: call, msg, book, order, reserve, quote, buy, dir, flag
   biz  = {n:name, c:category, p:village/place, k:'b'|'p', m:line, pill:label, lat?, lng?}
   opts = {noun:'shop|showcase|spot|practice...' (what this business type calls itself), rgb:'r,g,b', verb:'book|order|reserve|quote', explore:fn|href, sample:true, bank:{items:[[text,price]],slots:[..]},
           fav:{get:fn(biz),toggle:fn(biz)}, go:fn(biz)}
   Nothing here talks to a server: every flow ends in a clearly labelled preview and is logged on the device (wano.biz.log, wano.reports). */
(function(){
'use strict';
var D=document,W=window;
function esc(s){return String(s==null?'':s).replace(/[&<>"]/g,function(c){return{'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]})}
var IC={call:'<path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z"/>',
 voice:'<path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z"/>',
 video:'<rect x="3" y="6" width="13" height="12" rx="3"/><path d="M16 10.5l5-3v9l-5-3z"/>',
 msg:'<path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"/>',
 dir:'<path d="M12 21s7-6.2 7-11a7 7 0 0 0-14 0c0 4.8 7 11 7 11z"/><circle cx="12" cy="10" r="2.5"/>',
 fav:'<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.6l-1-1a5.5 5.5 0 0 0-7.8 7.8l1 1L12 21l7.8-7.8 1-1a5.5 5.5 0 0 0 0-7.6z"/>',
 flag:'<path d="M5 21V4"/><path d="M5 4h11l-2 4 2 4H5"/>',
 book:'<rect x="3" y="5" width="18" height="16" rx="3"/><path d="M8 3v4M16 3v4M3 10h18"/>',
 order:'<path d="M6 7h12l-1 13H7z"/><path d="M9 7a3 3 0 0 1 6 0"/>',
 buy:'<path d="M6 7h12l-1 13H7z"/><path d="M9 7a3 3 0 0 1 6 0"/>',
 reserve:'<path d="M5 4h14v17l-7-4-7 4z"/>',
 quote:'<path d="M5 4h14v16H5z"/><path d="M8 9h8M8 13h8M8 17h5"/>',
 explore:'<circle cx="12" cy="12" r="9"/><path d="M15.5 8.5l-2 5-5 2 2-5z"/>'};

/* live glyphs: the icon itself shows what the button does (phone rings, bubble types, route marches, pin hops, heart beats, compass swings). Transform/opacity only. */
var PH='<path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z"/>';
var LG={call:'<g class="ph">'+PH+'</g><path class="r1" d="M15 3.2a6 6 0 0 1 5.8 5.6"/><path class="r2" d="M14.6 6.6a2.8 2.8 0 0 1 2.8 2.7"/>',
 voice:'<g class="ph">'+PH+'</g><path class="r1" d="M15 3.2a6 6 0 0 1 5.8 5.6"/><path class="r2" d="M14.6 6.6a2.8 2.8 0 0 1 2.8 2.7"/>',
 msg:'<g class="bb">'+IC.msg+'</g><circle class="d d1" cx="8.4" cy="11.6" r="1.1"/><circle class="d d2" cx="12" cy="11.6" r="1.1"/><circle class="d d3" cx="15.6" cy="11.6" r="1.1"/>',
 dir:'<ellipse class="rg" cx="12" cy="21.4" rx="4.5" ry="1.1"/><g class="pn">'+IC.dir+'</g>',
 fav:'<g class="hr">'+IC.fav+'</g>',
 explore:'<circle cx="12" cy="12" r="9"/><g class="nd"><path d="M15.5 8.5l-2 5-5 2 2-5z"/></g>',
 book:'<rect x="3" y="5" width="18" height="16" rx="3"/><path d="M8 3v4M16 3v4M3 10h18"/><path class="ck" d="M8.6 15.6l2.4 2.4 4.4-4.6"/>',
 order:'<path d="M6 7h12l-1 13H7z"/><path d="M9 7a3 3 0 0 1 6 0"/><circle class="it" cx="12" cy="1.8" r="1.5"/>',
 buy:'<path d="M6 7h12l-1 13H7z"/><path d="M9 7a3 3 0 0 1 6 0"/><circle class="it" cx="12" cy="1.8" r="1.5"/>',
 reserve:'<g class="bm"><path d="M5 4h14v17l-7-4-7 4z"/></g>',
 quote:'<path d="M5 4h14v16H5z"/><path class="ln l1" d="M8 9h8"/><path class="ln l2" d="M8 13h8"/><path class="ln l3" d="M8 17h5"/>',
 video:'<rect x="3" y="6" width="13" height="12" rx="3"/><path d="M16 10.5l5-3v9l-5-3z"/><circle class="rec" cx="7.2" cy="10" r="1.3"/>'};
function live(k){return '<svg class="wa-lg" viewBox="0 0 24 24" aria-hidden="true">'+(LG[k]||IC[k]||'')+'</svg>'}
function svg(k){return '<svg viewBox="0 0 24 24" aria-hidden="true">'+(IC[k]||'')+'</svg>'}
var VERB={book:'Book',order:'Order',reserve:'Reserve',quote:'Request a quote',buy:'Buy now'};
var open_=0;
function shell(inner,rgb){
  var o=D.createElement('div');o.className='wa-ov';if(rgb)o.style.setProperty('--ca',rgb);
  o.innerHTML='<div class="wa-p" role="dialog" aria-modal="true">'+inner+'</div>';D.body.appendChild(o);D.documentElement.style.overflow='hidden';open_++;
  var S={el:o,p:o.firstChild,close:function(){if(!o.parentNode)return;o.remove();open_--;if(open_<=0){open_=0;D.documentElement.style.overflow=''}}};
  o.addEventListener('click',function(e){if(e.target===o||e.target.closest('[data-x]'))S.close()});o.addEventListener('wa-esc',S.close);return S}
function closeAll(){D.querySelectorAll('.wa-ov').forEach(function(o){o.remove()});open_=0;D.documentElement.style.overflow=''}
W.addEventListener('hashchange',closeAll);
/* the top sheet is whichever overlay is last among overlays; a toast or any other div appended later must never dim it (that was the flicker) */
function restack(){var a=D.querySelectorAll('.wa-ov');for(var i=0;i<a.length;i++)a[i].classList.toggle('wa-under',i<a.length-1)}
new MutationObserver(restack).observe(D.body,{childList:true});
D.addEventListener('keydown',function(e){if(e.key!=='Escape')return;var a=D.querySelectorAll('.wa-ov');if(a.length){a[a.length-1].dispatchEvent(new CustomEvent('wa-esc'))}});
function head(t,flag){return '<div class="wa-hd"><b>'+esc(t)+'</b>'+(flag?'<button class="wa-ic" type="button" data-a="flag" aria-label="Report">'+svg('flag')+'</button>':'')+'<button class="wa-ic" type="button" data-x aria-label="Close">×</button></div>'}
function log(a,b,x){try{var l=JSON.parse(localStorage.getItem('wano.biz.log')||'[]');l.push({a:a,n:b.n,t:Date.now(),x:x||''});localStorage.setItem('wano.biz.log',JSON.stringify(l.slice(-60)))}catch(e){}}
function addMsg(b,t){try{var l=JSON.parse(localStorage.getItem('wano.threads')||'[]'),x=l.filter(function(y){return y.n===b.n})[0];if(!x){x={n:b.n,c:b.c||'',m:[]};l.unshift(x)}else{l.splice(l.indexOf(x),1);l.unshift(x)}x.m.push({from:'me',x:t,t:Date.now()});localStorage.setItem('wano.threads',JSON.stringify(l.slice(0,40)))}catch(e){}}
function done(S,h,sub){S.p.innerHTML='<div class="wa-st"><b>'+esc(h)+'</b><span>'+esc(sub||'')+'</span></div><button class="wa-go" type="button" data-x>Done</button>'}
function chips(arr,def){return '<div class="wa-row">'+arr.map(function(x,i){return '<button type="button"'+(i===def?' class="on"':'')+'>'+esc(x)+'</button>'}).join('')+'</div>'}
function pick(S){S.p.addEventListener('click',function(e){var c=e.target.closest('.wa-row button');if(!c)return;[].forEach.call(c.parentNode.children,function(x){x.classList.toggle('on',x===c)})})}
function sel(S,i){var r=S.p.querySelectorAll('.wa-row')[i];return r?((r.querySelector('.on')||{}).textContent||''):''}
function days(){var o=[],N=['Sun','Mon','Tue','Wed','Thu','Fri','Sat'],d=new Date();for(var i=0;i<5;i++){var x=new Date(d.getTime()+i*864e5);o.push(i===0?'Today':i===1?'Tomorrow':N[x.getDay()]+' '+x.getDate())}return o}
var SLOTS=['9:00','11:00','14:00','16:00','18:00'];
function money(t){var m=/UGX\s*([\d,]+)/.exec(t||'');return m?+m[1].replace(/,/g,''):0}
function fmt(n){return 'UGX '+String(n).replace(/\B(?=(\d{3})+(?!\d))/g,',')}
function svc(o){return (o&&o.bank&&o.bank.items||[]).slice(0,4)}
function nn(o){return (o&&o.noun)||'business'}
function lab(t){return '<p class="wa-lab">'+t+'</p>'}
function act(a,b,o){
  o=o||{};var S,bank=o.bank||{},sl=(bank.slots&&bank.slots.length?bank.slots:SLOTS).slice(0,5),sv=svc(o);
  if(a==='explore'){if(typeof o.explore==='function')o.explore(b);else if(o.explore)location.href=o.explore;return}
  if(a==='fav'&&o.fav){return o.fav.toggle(b)}
  if(a==='call'){S=shell(head('Call '+b.n)+'<p class="wa-sub">Your number stays private.</p><div class="wa-two"><button type="button" data-k="voice">'+svg('voice')+'Voice call</button><button type="button" data-k="video">'+svg('video')+'Video call</button></div>',o.rgb);
    S.p.addEventListener('click',function(e){var k=e.target.closest('[data-k]');if(!k)return;var v=k.getAttribute('data-k')==='video';log('call',b,v?'video':'voice');
      S.p.innerHTML='<div class="wa-st"><b>'+(v?'Video calling ':'Calling ')+esc(b.n)+'</b><div class="wa-dots"><i></i><i></i><i></i></div><p class="wa-sub" style="margin-top:14px">Preview. Live calls connect once both sides have accounts.</p></div><button class="wa-go" type="button" data-x>End</button>'});return}
  if(a==='msg'){S=shell(head('Message '+b.n)+'<p class="wa-sub">Your message is kept in Chats.</p><textarea rows="3" placeholder="Hello, I would like to..."></textarea><button class="wa-go" type="button" style="margin-top:0">Send</button>',o.rgb);
    S.p.querySelector('.wa-go').onclick=function(){var t=S.p.querySelector('textarea').value.trim();if(!t){S.p.querySelector('textarea').focus();return}log('msg',b,t);addMsg(b,t);done(S,'Saved in Chats',o.live?'Messages to real businesses are not live yet, so this note stays in Chats on your phone only.':o.sample?'This is a sample business, so replies start once it joins WANO. Your message waits for it in Chats.':'Their reply will show in Chats.')};return}
  if(a==='inbox'){var thr=function(){try{return JSON.parse(localStorage.getItem('wano.threads')||'[]')}catch(e){return[]}},list=function(){var l=thr();S.p.innerHTML=head('Chats')+(l.length?l.map(function(x,i){var m=x.m[x.m.length-1];return '<button type="button" class="wa-it wa-th" data-i="'+i+'" style="width:100%;text-align:left;border:0;background:none;color:inherit"><b>'+esc(x.n)+'<small>'+esc((m.from==='me'?'You: ':'')+m.x.slice(0,60))+'</small></b></button>'}).join(''):'<div class="wa-st"><b>No chats yet</b><span>Message a business from its card and the conversation shows up here.</span></div>')};
    S=shell('',o.rgb);list();
    S.p.addEventListener('click',function(e){var t=e.target.closest('.wa-th');if(t){var x=thr()[+t.getAttribute('data-i')];if(!x)return;S.p.innerHTML=head(x.n)+'<div class="wa-msgs">'+x.m.map(function(m){return '<p class="wa-bub'+(m.from==='me'?' me':'')+'">'+esc(m.x)+'</p>'}).join('')+'</div><p class="wa-sub">Waiting for '+esc(x.n)+' to reply. Replies appear here once the business is live on WANO.</p><textarea rows="2" placeholder="Write a message"></textarea><button class="wa-go" type="button" data-send="'+esc(x.n)+'" style="margin-top:0">Send</button>';return}
      var sd=e.target.closest('[data-send]');if(sd){var ta=S.p.querySelector('textarea'),v=ta.value.trim();if(!v)return;addMsg({n:sd.getAttribute('data-send')},v);var l=thr(),x2=l.filter(function(y){return y.n===sd.getAttribute('data-send')})[0];S.p.querySelector('.wa-msgs').insertAdjacentHTML('beforeend','<p class="wa-bub me">'+esc(v)+'</p>');ta.value=''}});return}
  if(a==='book'){S=shell(head('Book '+b.n)+(sv.length?lab('Service')+chips(sv.map(function(x){return x[0]}),0):'')+lab('Day')+chips(days(),0)+lab('Time')+chips(sl,Math.min(1,sl.length-1))+'<button class="wa-go" type="button" style="margin-top:0">Request booking</button>',o.rgb);pick(S);
    S.p.querySelector('.wa-go').onclick=function(){var s=sv.length?sel(S,0):'',d=sel(S,sv.length?1:0),t=sel(S,sv.length?2:1);log('book',b,[s,d,t].join(' | '));done(S,'Booking requested',(s?s+'. ':'')+d+' at '+t+'. They confirm in Activity.')};return}
  if(a==='reserve'){var n=2;S=shell(head('Reserve at '+b.n)+lab('Day')+chips(days(),0)+lab('Time')+chips(sl,Math.min(1,sl.length-1))+'<div class="wa-it"><b>How many people<small>Spots held for you</small></b><div class="wa-q"><button type="button" data-q="-1">−</button><span>'+n+'</span><button type="button" data-q="1">+</button></div></div><button class="wa-go" type="button">Reserve</button>',o.rgb);pick(S);
    S.p.addEventListener('click',function(e){var q=e.target.closest('[data-q]');if(!q)return;n=Math.max(1,Math.min(20,n+(+q.getAttribute('data-q'))));S.p.querySelector('.wa-q span').textContent=n});
    S.p.querySelector('.wa-go').onclick=function(){var d=sel(S,0),t=sel(S,1);log('reserve',b,d+' '+t+' x'+n);done(S,'Reserved',d+' at '+t+' for '+n+(n>1?' people':' person')+'. They confirm in Activity.')};return}
  if(a==='order'||a==='buy'){
    if(sv.length&&a==='order'){var qs=sv.map(function(){return 0});
      var tot=function(){var t=0,p=0;sv.forEach(function(x,i){if(qs[i]){if(money(x[1]))t+=money(x[1])*qs[i];else p=1}});return t?fmt(t)+(p?' + items priced on confirm':''):(p?'Priced on confirm':'UGX 0')};
      S=shell(head('Order from '+b.n)+sv.map(function(x,i){return '<div class="wa-it"><b>'+esc(x[0])+'<small>'+esc(x[1]||'Price on confirm')+'</small></b><div class="wa-q"><button type="button" data-q="-1" data-i="'+i+'">−</button><span>0</span><button type="button" data-q="1" data-i="'+i+'">+</button></div></div>'}).join('')+'<div class="wa-tot"><span>Total</span><span class="wa-sum">UGX 0</span></div>'+'<div style="height:12px"></div>'+chips(['WanoGo delivery','Their own delivery','I will collect'],0)+'<button class="wa-go" type="button" style="margin-top:0" disabled>Place order</button>'+(W.WanoCart?'<button class="wa-go wa-alt" type="button" data-cart disabled>Add to cart and keep shopping</button>':''),o.rgb);pick(S);
      S.p.addEventListener('click',function(e){var q=e.target.closest('[data-q]');if(!q)return;var i=+q.getAttribute('data-i');qs[i]=Math.max(0,Math.min(20,qs[i]+(+q.getAttribute('data-q'))));q.parentNode.querySelector('span').textContent=qs[i];S.p.querySelector('.wa-sum').textContent=tot();[].forEach.call(S.p.querySelectorAll('.wa-go'),function(g){g.disabled=!qs.some(function(x){return x>0})})});
      var ac=S.p.querySelector('[data-cart]');if(ac)ac.onclick=function(){sv.forEach(function(x,i){if(qs[i])W.WanoCart.add(b.n,o.noun,x[0],x[1]||'',qs[i])});S.close();W.toast&&W.toast('Added to your cart')};
      S.p.querySelector('.wa-go').onclick=function(){var l=sv.map(function(x,i){return qs[i]?qs[i]+' x '+x[0]:''}).filter(Boolean).join(', ');log('order',b,l+' | '+sel(S,0));done(S,'Order placed',l+'. '+sel(S,0)+'. Follow it in Activity.')};return}
    var buy=a==='buy';S=shell(head((buy?'Buy now from ':'Order from ')+b.n)+'<p class="wa-sub">'+(buy?'Say what you want. You pay by mobile money when they confirm the price.':'List what you need.')+'</p><textarea rows="3" placeholder="'+(buy?'What do you want to buy?':'Your order')+'"></textarea>'+chips(buy?['Mobile money','Cash on collection']:['WanoGo delivery','Their own delivery','I will collect'],0)+'<button class="wa-go" type="button" style="margin-top:0">'+(buy?'Send buy request':'Place order')+'</button>',o.rgb);pick(S);
    S.p.querySelector('.wa-go').onclick=function(){log(a,b,S.p.querySelector('textarea').value+' | '+sel(S,0));done(S,buy?'Request sent':'Order placed',buy?'They confirm the price, then you pay '+(sel(S,0)==='Cash on collection'?'on collection':'by mobile money')+'.':'Follow it in Activity.')};return}
  if(a==='quote'||a==='rfq'){var open=a==='rfq',cat=b.c||b.n,direct=!open;
    S=shell(head(open?'Get quotes: '+cat:'Request a quote from '+b.n)+'<p class="wa-sub">'+(open?'Post what you need once. Up to 5 '+esc(cat)+' businesses nearby are alerted at once. Replies come in minutes, and the request stays open for 2 hours.':'Describe the job. They reply with a price.')+'</p><textarea rows="3" placeholder="What do you need done?"></textarea>'+lab('How')+chips(['Visit the site first','Quote from description'],1)+(open?lab('How far')+chips(['My village','Within 5 km','Within 10 km'],1):(o.rfq?lab('Send to')+chips(['Just '+b.n,'Up to 5 nearby'],0):''))+'<button class="wa-go" type="button" style="margin-top:0">'+(open?'Post request':'Request a quote')+'</button>',o.rgb);pick(S);
    S.p.querySelector('.wa-go').onclick=function(){var need=S.p.querySelector('textarea').value.trim();if(need.length<8){S.p.querySelector('textarea').focus();S.p.querySelector('textarea').placeholder='Say a little more so businesses can price it';return}
      var how=sel(S,0),to=open?'Up to 5 nearby':(o.rfq?sel(S,2):'Just '+b.n),wide=!direct||to==='Up to 5 nearby';
      try{var l=JSON.parse(localStorage.getItem('wano.rfq')||'[]');l.push({id:Date.now(),c:cat,n:need,h:how,to:wide?'Up to 5 nearby':b.n,t:Date.now()});localStorage.setItem('wano.rfq',JSON.stringify(l.slice(-30)))}catch(e){}
      log(wide?'rfq':'quote',b,need+' | '+how+' | '+to);
      done(S,wide?'Request posted':'Quote requested',wide?'Up to 5 nearby businesses are alerted now. Quotes land here in minutes, and the request stays open for 2 hours. If nobody replies, we widen the search for you. Preview: replies start once businesses are live in your area.':'They reply with a price, usually within minutes. '+how+'.')};return}
  if(a==='myrfq'){var draw=function(){var l=[];try{l=JSON.parse(localStorage.getItem('wano.rfq')||'[]')}catch(e){}
      S.p.innerHTML=head('My requests')+(l.length?l.slice().reverse().map(function(x){return '<div class="wa-it"><b>'+esc(x.n.length>70?x.n.slice(0,70)+'...':x.n)+'<small>'+esc(x.c)+' · '+esc(x.to)+' · open for quotes</small></b><div class="wa-q"><button type="button" data-d="'+x.id+'" aria-label="Cancel request">×</button></div></div>'}).join('')+'<p class="wa-sub" style="margin-top:12px">Requests stay open for 2 hours. Tap × to cancel one.</p>':'<p class="wa-sub">No requests yet. Post one from a category page.</p>')};
    S=shell('',o.rgb);draw();S.p.addEventListener('click',function(e){var d=e.target.closest('[data-d]');if(!d)return;try{var l=JSON.parse(localStorage.getItem('wano.rfq')||'[]').filter(function(x){return String(x.id)!==d.getAttribute('data-d')});localStorage.setItem('wano.rfq',JSON.stringify(l))}catch(x){}draw()});return}
  if(a==='dir'){log('dir',b,'go');if(o.go){o.go(b);return}location.href='/go/Go/go-sheet.html'+'?'+(b.p?'to='+encodeURIComponent(b.p)+'&':'')+'bn='+encodeURIComponent(b.n);return}
  if(a==='flag'){S=shell(head('Report '+b.n)+'<p class="wa-warn">Report this '+nn(o)+'?</p><p class="wa-sub">Reports are read by people. Only report a real problem: false reports can affect your account.</p><div class="wa-two2"><button class="wa-go wa-ghost" type="button" data-x>No, cancel</button><button class="wa-go" type="button" data-s="1">Yes, continue</button></div>',o.rgb);
    S.p.addEventListener('click',function(e){if(!e.target.closest('[data-s]'))return;
      var R=['Fake or scam','Wrong information','Unsafe or illegal','Abusive behaviour','Closed or moved','Something else'];
      S.p.innerHTML=head('Report '+b.n)+lab('Reason')+chips(R,-1)+lab('What happened?')+'<textarea rows="3" placeholder="Give the details. At least a sentence, or add a photo."></textarea><label class="wa-file"><input type="file" accept="image/*">Add a photo or screenshot</label><label class="wa-chk"><input type="checkbox"><span>I confirm this report is truthful</span></label><button class="wa-go" type="button" disabled>Submit report</button>';
      var ta=S.p.querySelector('textarea'),fi=S.p.querySelector('input[type=file]'),ck=S.p.querySelector('.wa-chk input'),go=S.p.querySelector('.wa-go'),fl=S.p.querySelector('.wa-file');
      function ok(){var r=sel(S,0);go.disabled=!(r&&(ta.value.trim().length>=15||fi.files.length)&&ck.checked)}
      pick(S);S.p.addEventListener('click',ok);S.p.addEventListener('input',ok);fi.addEventListener('change',function(){fl.classList.toggle('has',!!fi.files.length);fl.lastChild.textContent=fi.files.length?fi.files[0].name:'Add a photo or screenshot';ok()});
      go.onclick=function(){if(go.disabled)return;try{var l=JSON.parse(localStorage.getItem('wano.reports')||'[]');l.push({n:b.n,c:b.c,r:sel(S,0),x:ta.value.trim(),f:fi.files.length?fi.files[0].name:'',t:Date.now()});localStorage.setItem('wano.reports',JSON.stringify(l.slice(-40)))}catch(x){}
        done(S,'Report received','Thank you. Our team reviews every report. Preview: it is saved on this device until accounts are connected.')}},{once:false});return}
}
function fl(k,t){return '<i class="wa-fi">'+live(k)+'</i><span class="wa-fl">'+esc(t)+'</span>'}
var RM=W.matchMedia&&W.matchMedia('(prefers-reduced-motion:reduce)').matches;
/* only the tapped button animates: name flips away, the icon plays its own motion, the name flips back; the next sheet opens on top at ~240ms */
function flip(x,go){if(RM||!x.classList){if(go)go();return}
  if(x.__fl)return;x.__fl=1;x.classList.add('fl');var t=setTimeout(function(){if(go)go()},go?240:0);
  setTimeout(function(){x.classList.remove('fl');x.__fl=0},640)}
/* media: o.media = [{t:'i',u:dataOrUrl} | {t:'y',id:'11charID'}]. No real photos yet -> the illustrated art is the first slide.
   YouTube is a facade: only a thumbnail loads; the player is created on tap and removed when you swipe away (so video costs us nothing until it is played). */
var PLAY='<svg viewBox="0 0 24 24"><path d="M8 5.5v13l11-6.5z"/></svg>';
function media(b,o){var m=(o.media||[]).slice(0,7),sl=m.map(function(x){return x.t==='y'?'<div class="wa-sl wa-yt" data-yt="'+esc(x.id)+'"><img alt="" loading="lazy" src="https://i.ytimg.com/vi/'+esc(x.id)+'/hqdefault.jpg" onerror="this.remove()"><button class="wa-pl" type="button" aria-label="Play video">'+PLAY+'</button><span class="wa-vl">Video</span></div>':'<div class="wa-sl"><img alt="" loading="lazy" src="'+esc(x.u)+'"></div>'});
  var gen=false;
  if(!sl.length){ /* no real photos yet: a swipable run of sample product pictures, edge to edge, so the card shows how it will look */
    if(o.art)sl.push('<div class="wa-sl">'+o.art+'</div>');
    var seed=0,nm=String(b.n||b.c||'x');for(var q=0;q<nm.length;q++)seed=(seed*31+nm.charCodeAt(q))>>>0;
    var gl=(W.WG&&W.WG.forCat&&b.c)?W.WG.forCat(b.c,'wa-sg'):'';
    var rg=(o.rgb||'60,220,190').split(',');
    for(var k=sl.length;k<(o.live?1:5);k++){var h=(seed+k*67)%360,h2=(h+40+k*15)%360,rot=((seed>>k)%40)-20,sc=.55+((seed>>(k+3))%30)/100;
      sl.push('<div class="wa-sl wa-gen" style="background:linear-gradient(135deg,hsl('+h+',58%,34%),hsl('+h2+',62%,16%))"><i class="wa-b1" style="background:hsla('+h2+',80%,70%,.22)"></i><i class="wa-b2" style="background:hsla('+h+',80%,75%,.16)"></i><span class="wa-gg" style="transform:rotate('+rot+'deg) scale('+sc.toFixed(2)+')">'+gl+'</span><em class="wa-gn">'+(o.live?'No photos yet':'Sample photo '+(k+1))+'</em></div>')}
    gen=true}
  if(!sl.length)return '';
  var chips=o.chips&&o.chips.length?'<div class="wa-chips'+(sl.length>1?' up':'')+'">'+o.chips.map(function(c,i){return '<span'+(i===0?' class="on"':'')+'>'+esc(c)+'</span>'}).join('')+'</div>':'';
  return '<div class="wa-md" data-n="'+sl.length+'"><div class="wa-tr">'+sl.join('')+'</div>'+(o.live?'<span class="wa-tag">Listed on WANO</span>':o.sample?'<span class="wa-tag">Sample '+esc(nn(o))+'</span>':'')+chips+(sl.length>1?'<span class="wa-ct">1/'+sl.length+'</span><div class="wa-dt">'+sl.map(function(_,i){return '<i'+(i?'':' class="on"')+'></i>'}).join('')+'</div>':'')+'</div>'}
function mediaWire(p){var md=p.querySelector('.wa-md');if(!md)return;var tr=md.querySelector('.wa-tr'),ct=md.querySelector('.wa-ct'),dt=md.querySelectorAll('.wa-dt i'),n=+md.getAttribute('data-n'),cur=0;
  function stop(el){var f=el.querySelector('iframe');if(f){f.remove();var b=el.querySelector('.wa-pl'),v=el.querySelector('.wa-vl');if(b)b.style.display='';if(v)v.style.display=''}}
  tr.addEventListener('scroll',function(){var i=Math.round(tr.scrollLeft/tr.clientWidth);if(i===cur)return;cur=i;if(ct)ct.textContent=(i+1)+'/'+n;dt.forEach(function(d,j){d.classList.toggle('on',j===i)});tr.querySelectorAll('.wa-yt').forEach(function(y,j){if(y!==tr.children[i])stop(y)})},{passive:true});
  tr.addEventListener('click',function(e){var y=e.target.closest('.wa-yt');if(!y||y.querySelector('iframe'))return;var id=y.getAttribute('data-yt');if(!/^[\w-]{11}$/.test(id))return;
    var f=D.createElement('iframe');f.src='https://www.youtube-nocookie.com/embed/'+id+'?autoplay=1&playsinline=1&rel=0&modestbranding=1';f.allow='autoplay; encrypted-media; picture-in-picture';f.allowFullscreen=true;f.title='Product video';y.appendChild(f);var b=y.querySelector('.wa-pl'),v=y.querySelector('.wa-vl');if(b)b.style.display='none';if(v)v.style.display='none'})}
function open(b,o){
  o=o||{};var v=o.verb||'book',sv=o.fav&&o.fav.get?o.fav.get(b):false,noun=(o.noun&&o.noun!=='post')?o.noun:'shop';
  var rows=(o.rows||[]).map(function(r){return '<div class="wa-kv"><span>'+esc(r[0])+'</span><b>'+esc(r[1])+'</b></div>'}).join('');
  var more=o.about||('A '+(b.k==='p'?'posting':'business')+' in '+(b.c||'this category')+'. '+(o.live?'':o.sample?'Sample listing: real details, photos and prices appear when the business connects.':''));
  var md=media(b,o),pm=!!md,lk=(o.like&&o.like(b))||[];
  var top=pm?'<div class="wa-hd over"><button class="wa-ic" type="button" data-a="flag" aria-label="Report">'+svg('flag')+'</button><button class="wa-ic" type="button" data-x aria-label="Close">×</button></div>'+md+'<div class="wa-cap big"><strong>'+esc(b.n)+'</strong><b>'+esc(b.m||'')+'</b><span>'+esc([b.c,b.k==='p'?'Posting':'Business',b.pill].filter(Boolean).join(' · '))+'</span></div>'
    :head(b.n,true)+'<div class="wa-cap"><b>'+esc(b.m||'')+'</b><span>'+esc([b.c,b.k==='p'?'Posting':'Business',b.pill].filter(Boolean).join(' · '))+'</span></div>';
  var acts=pm?'<div class="wa-mini"><button type="button" class="pri" data-a="'+v+'">'+fl(v,VERB[v]||'Book')+'</button><button type="button" class="ic" data-a="call" aria-label="Call">'+fl('call','Call')+'</button><button type="button" class="ic" data-a="msg" aria-label="Message">'+fl('msg','Message')+'</button><button type="button" class="ic'+(sv?' on':'')+'" data-a="fav" aria-label="Save">'+fl('fav',sv?'Saved':'Save')+'</button></div>'
    :'<div class="wa-two"><button type="button" data-a="'+v+'">'+fl(v,VERB[v]||'Book')+'</button><button type="button" class="q" data-a="call">'+fl('call','Call')+'</button></div>';
  var likeH=lk.length?'<div class="wa-lk"><p class="wa-lab">More like this</p><div class="wa-lkr">'+lk.slice(0,12).map(function(x,i){return '<button type="button" class="wa-lc" data-lk="'+i+'"><span class="wa-la">'+(x.img?'<img alt="" loading="lazy" src="'+esc(x.img)+'">':(x.art||''))+'</span><b>'+esc(x.n)+'</b><small>'+esc(x.m||'')+'</small></button>'}).join('')+'</div></div>'
    :(pm?'':'<button class="wa-sim" type="button" data-a="similar"><b>See more like this</b></button>');
  var S=shell(top+'<div class="wa-dx"><button class="wa-dxb" type="button" data-dx>Details<i></i></button><div class="wa-dxc"><div><p class="wa-dxs">'+esc(more)+'</p>'+rows+
     '<div class="wa-sub3"><button type="button" data-a="dir">'+fl('dir','Directions')+'</button>'+(pm?'':'<button type="button" data-a="msg">'+fl('msg','Message')+'</button><button type="button" data-a="fav" class="'+(sv?'on':'')+'">'+fl('fav',sv?'Saved':'Save')+'</button>')+'</div></div></div></div>'+
   (o.explore?'<button class="wa-hero'+(pm?' sm':'')+'" type="button" data-a="explore">'+fl('explore','Explore '+noun)+'</button>':'')+acts+likeH,o.rgb);
  if(pm)S.p.classList.add('wa-pm');
  S.p.addEventListener('click',function(e){var c=e.target.closest('[data-lk]');if(c){var it=lk[+c.getAttribute('data-lk')];if(it&&it.go){e.stopPropagation();it.go()}}},true);
  mediaWire(S.p);
  S.p.addEventListener('click',function(e){var d=e.target.closest('[data-dx]');if(d){d.parentNode.classList.toggle('open');return}
    var x=e.target.closest('[data-a]');if(!x)return;var a=x.getAttribute('data-a');
    if(a==='similar'){if(o.similar){closeAll();o.similar(b)}else W.toast&&W.toast('No similar items yet');return}
    if(a==='fav'){var on=act('fav',b,o);x.classList.toggle('on',!!on);x.querySelector('.wa-fl').textContent=on?'Saved':'Save';flip(x);return}
    flip(x,function(){act(a,b,o)})});return S}
W.WanoActions={open:open,act:act,svg:svg,live:live,VERB:VERB,close:closeAll,ui:{shell:shell,head:head,done:done,chips:chips,pick:pick,sel:sel,lab:lab,days:days,money:money,fmt:fmt,log:log,esc:esc}};
})();
/* Quiet notes: explanatory lines tuck behind a small italic "i" so screens read like a finished product, not a walkthrough.
   Opt out with class "keep". Status lines (data-*, aria-live), errors and empty-state prompts stay visible. */
(function(){
var SEL='.hb-hint,.hb-note,.hb-note2,.wa-note',SKIP=/^(loading|nothing|no |tap |could not|couldn.t|allow|not |\d+ rows)|try again|failed/i;
function fit(el){
  if(el.getAttribute('data-wi')||el.classList.contains('keep')||el.classList.contains('hb-tn'))return false;
  if(el.closest('[aria-live]'))return false;
  for(var i=0;i<el.attributes.length;i++)if(el.attributes[i].name.indexOf('data-')===0)return false;
  var t=(el.textContent||'').trim();return t.length>=24&&!SKIP.test(t)}
function wrap(el){
  if(!fit(el))return;el.setAttribute('data-wi','1');
  var b=document.createElement('button');b.type='button';b.className='wi-b';b.setAttribute('aria-label','More information');b.setAttribute('aria-expanded','false');b.textContent='i';
  el.classList.add('wi-n');el.parentNode.insertBefore(b,el);
  if(FOC)FOC.observe(b);else b.classList.add('wi-near');
  b.addEventListener('click',function(e){e.preventDefault();e.stopPropagation();var o=el.classList.toggle('wi-open');b.setAttribute('aria-expanded',o?'true':'false');b.classList.toggle('on',o)})}
var FOC=window.IntersectionObserver?new IntersectionObserver(function(es){es.forEach(function(e){e.target.classList.toggle('wi-near',e.isIntersecting)})},{rootMargin:'-26% 0px -26% 0px'}):null;
function scan(n){if(n.nodeType!==1)return;if(n.matches&&n.matches(SEL))wrap(n);var l=n.querySelectorAll?n.querySelectorAll(SEL):[];for(var i=0;i<l.length;i++)wrap(l[i])}
function go(){scan(document.body);new MutationObserver(function(ms){for(var i=0;i<ms.length;i++)for(var j=0;j<ms[i].addedNodes.length;j++)scan(ms[i].addedNodes[j])}).observe(document.body,{childList:true,subtree:true})}
if(document.body)go();else document.addEventListener('DOMContentLoaded',go);
})();
