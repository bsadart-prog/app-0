/* WANO header search (shell-level). Alibaba-style: the hint rolls through ideas while idle, completions update on every key with the rest of each word in bold,
   an arrow on each row drops the suggestion into the box, recent searches are remembered on this phone, and a camera button opens photo search.
   Sources are read lazily: window.WANO_HUBS, window.WANO_BIZ, window.WANO_PLACES. Everything shown is SAMPLE until real village and listing data feeds in.
   Photo search sends a small picture to the WANO server (POST /v1/search/photo, free Workers AI classifier) and shows categories to tap; when the server cannot answer it says so and offers the usual chips. */
(function(){
var H=document.querySelector("header.hdr2");if(!H)return;
var sb=H.querySelector(".sb"),inp=H.querySelector("#searchInput"),panel=H.querySelector(".sg"),scrim=document.querySelector(".sg-scrim"),
    xb=H.querySelector(".sb-x"),pb=H.querySelector(".sb-ph"),file=H.querySelector("#sbFile"),pic=H.querySelector(".pic"),hs=H.querySelector(".h-search"),roll=H.querySelector("#rollTxt");
var live=[],liveQ='',liveT=0,lseq=0;   // real businesses from the WANO server, found by name, area or village
var photo=null,vis=null,seq=0,act=-1,KEY="wano_recent",API=window.WANO_API||"https://wano-api.wanoapp.workers.dev";
var SYN={charity:["Charity & Fundraisers"],donate:["Charity & Fundraisers"],donation:["Charity & Fundraisers"],fundraiser:["Charity & Fundraisers"],fundraising:["Charity & Fundraisers"],ngo:["Charity & Fundraisers","Community Groups"],orphanage:["Charity & Fundraisers"],boda:["Boda mechanics","Boda spares","Go rides"],fundi:["Handyman","Construction"],dawa:["Pharmacy","Clinics"],duka:["Groceries"],posho:["Groceries","Milling & Processing"],matooke:["Groceries"],chapati:["Street Food"],rolex:["Street Food"],hair:["Salons"],barber:["Salons"],loan:["SACCOs & Loans"],money:["Agent Banking","Forex & Transfers"],momo:["Agent Banking"],doctor:["Clinics","Hospitals"],teeth:["Dental"],glasses:["Eye Care"],gym:["Fitness"],football:["Sports Pitches"],church:["Faith"],mosque:["Faith"],school:["Schools","Tutoring"],lawyer:["Legal"],taxi:["Go rides","Car rental with driver"],cab:["Go rides"],ride:["Go rides"],electricity:["Solar & power"],fix:["Handyman","Electronics repair"],wedding:["Wedding Planners","Event Planning"],dog:["Pet Shops","Veterinary"],cow:["Veterinary","Animal Feed"],chicken:["Butcher & Poultry"],milk:["Dairy & Bakery"],cake:["Dairy & Bakery","Catering"],tailor:["Tailoring"],clothes:["Boutiques","Tailoring"],phone:["Phones","Electronics repair"],house:["Real Estate","Construction"],rent:["Real Estate"]};
var TRY=["Pharmacy","Salons","Groceries","Boda mechanics","Solar & power","Handyman","Tutoring","Go rides"];
var HINTS=["Pharmacy near me","Boda mechanics","Fresh groceries","Fundi for hire","Tutoring in Kira","Salons","Solar & power","Go rides"];
function esc(s){return String(s).replace(/[&<>"]/g,function(c){return{"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}[c]})}
/* Alibaba style: typed part stays normal, the rest of the word is bold */
function bold(s,q){if(!q)return esc(s);var i=s.toLowerCase().indexOf(q);if(i<0)return esc(s);return esc(s.slice(0,i+q.length))+"<b class=\"rest\">"+esc(s.slice(i+q.length))+"</b>"}
function cats(){var out=[],hubs=window.WANO_HUBS||[];hubs.forEach(function(h){h.sub.forEach(function(s){s[1].forEach(function(n){out.push({n:n,hub:h.s,c:h.c})})})});return out}
function quattro(){return[{n:"Faith",sub:"Quattro",k:"mosque",c:"#2DD6C1"},{n:"Sports",sub:"Quattro",k:"ball",c:"#FF7A59"},{n:"State of Affairs",sub:"Quattro",k:"bank",c:"#9DB0A3"},{n:"Trivia (UID)",sub:"Quattro",k:"talk",c:"#F3E6C8"},{n:"Barter Trade",sub:"HEXA",k:"swap",c:"#F3C969"},{n:"MealShare",sub:"HEXA",k:"cloche",c:"#7BD88F"},{n:"Free Stuff",sub:"HEXA",k:"box",c:"#FF7A59"},{n:"Classifieds",sub:"HEXA",k:"store",c:"#2DD6C1"},{n:"News & Announcements",sub:"HEXA",k:"mega",c:"#C8A8FF"}]}
function recent(){try{return JSON.parse(localStorage.getItem(KEY)||"[]")}catch(e){return[]}}
function remember(v){v=(v||"").trim();if(!v)return;try{var r=recent().filter(function(x){return x!==v});r.unshift(v);localStorage.setItem(KEY,JSON.stringify(r.slice(0,5)))}catch(e){}}
function forget(){try{localStorage.removeItem(KEY)}catch(e){}}
function row(g,c,title,sub,fill,q,i){return '<button type="button" class="sg-i" style="--gc:'+c+';--i:'+i+'" data-fill="'+esc(fill||title)+'"><span class="sg-g">'+g+'</span><span class="sg-t"><span class="sg-l">'+bold(title,q)+'</span>'+(sub?'<small>'+esc(sub)+'</small>':'')+'</span><span class="sg-up" data-put="'+esc(fill||title)+'" aria-label="Use in search box">'+WG.svg("arrowul")+'</span></button>'}
function chip(n,k){var h=window.WANO_HUBS||[],c="#2DD6C1";h.forEach(function(x){x.sub.forEach(function(s){if(s[1].indexOf(n)>=0)c=x.c})});return '<button type="button" class="sg-chip" data-fill="'+esc(n)+'" style="--gc:'+c+'">'+(k?WG.svg(k):WG.forCat(n))+esc(n)+'</button>'}
function findLive(q){clearTimeout(liveT);if(q.length<2){live=[];liveQ="";return}if(q===liveQ)return;var my=++lseq;liveT=setTimeout(function(){fetch(API+"/v1/businesses/search?q="+encodeURIComponent(q)).then(function(r){return r.ok?r.json():{businesses:[]}}).then(function(j){if(my!==lseq)return;live=(j.businesses||[]).slice(0,5);liveQ=q;if(H.classList.contains("searching")&&inp.value.trim().toLowerCase()===q)render()}).catch(function(){})},250)}
function render(){
  var raw=inp.value.trim(),q=raw.toLowerCase(),h="",n=0;act=-1;findLive(q);
  if(photo&&!q){
    var note=!vis||vis.st==="busy"?"Looking at your photo…":vis.st==="done"?"This looks like <b>"+esc(vis.seen.join(", "))+"</b>. Tap what you are after:":vis.st==="none"?"We could not tell what is in this photo. Tell WANO what it is:":"Photo search is not reachable right now. Tell WANO what it is:";
    var cs2=vis&&vis.st==="done"&&vis.terms.length?vis.terms:TRY;
    h='<div class="sg-photo"><img src="'+photo+'" alt=""><div class="sg-note'+(vis&&vis.st==="busy"?" busy":"")+'" style="margin:0">'+note+'</div></div><div class="sg-chips">'+cs2.map(function(x){return chip(x)}).join("")+'</div>';
  }else if(!q){
    var rc=recent();
    if(rc.length)h+='<h4>Recent <button type="button" class="sg-clear" data-clear="1">Clear</button></h4>'+rc.map(function(x){return row(WG.svg("clock"),"#8aa39a",x,"",x,"",n++)}).join("");
    h+='<h4>Try searching</h4><div class="sg-chips">'+TRY.map(function(x){return chip(x,x==="Go rides"?"moped":null)}).join("")+'</div><p class="sg-note">Type anything: a trade, a shop, a place or an everyday word like <b>fundi</b>, <b>dawa</b> or <b>boda</b>.</p>';
  }else{
    var C=cats(),want={},hit=[];
    Object.keys(SYN).forEach(function(w){if(w.indexOf(q)===0||(q.length>2&&q.indexOf(w)===0))SYN[w].forEach(function(x){want[x]=1})});
    C.forEach(function(c){var l=c.n.toLowerCase(),s=-1;if(l.indexOf(q)===0)s=0;else if(l.split(/[ ,&]+/).some(function(w){return w.indexOf(q)===0}))s=1;else if(l.indexOf(q)>0)s=2;else if(want[c.n])s=3;if(s>=0)hit.push({c:c,s:s})});
    hit.sort(function(a,b){return a.s-b.s||a.c.n.length-b.c.n.length});
    var cs=hit.slice(0,6);
    var biz=(window.WANO_BIZ||[]).filter(function(b){var l=(b.n+" "+b.c).toLowerCase();return l.indexOf(q)>=0||want[b.c]}).slice(0,3);
    var pl=(window.WANO_PLACES||[]).filter(function(p){return p.toLowerCase().indexOf(q)===0}).slice(0,3);
    var qt=quattro().filter(function(x){return x.n.toLowerCase().indexOf(q)>=0}).slice(0,2);
    var lv=liveQ===q?live:[];if(lv.length){h+='<h4>Businesses on WANO</h4>';lv.forEach(function(b,i){h+='<button type="button" class="sg-i" style="--gc:#2DD6C1;--i:'+(n++)+'" data-live="'+i+'"><span class="sg-g">'+WG.forCat(b.role||b.name)+'</span><span class="sg-t"><span class="sg-l">'+bold(b.name,q)+'</span><small>'+esc([b.village||b.area,b.district].filter(Boolean).join(", ")+(b.verified?" · Verified":" · Not verified yet"))+'</small></span></button>'})}
    if(cs.length)cs.forEach(function(x){h+=row(WG.forCat(x.c.n),x.c.c,x.c.n,x.c.hub,x.c.n,x.s<3?q:"",n++)});
    if(biz.length){h+='<h4>Businesses</h4>';biz.forEach(function(b){h+=row(WG.forCat(b.c),b.col||"#2DD6C1",b.n,b.c+" · "+b.p,b.n,q,n++)})}
    if(pl.length){h+='<h4>Places</h4>';pl.forEach(function(p){h+=row(WG.svg("pin"),"#FF7A59",p,"Village or town",p,q,n++)})}
    if(qt.length){h+='<h4>On WANO</h4>';qt.forEach(function(x){h+=row(WG.svg(x.k),x.c,x.n,x.sub,x.n,q,n++)})}
    if(!h)h='<div class="sg-empty">Nothing for “'+esc(raw)+'” yet. Try a simpler word, or tap the camera to search with a photo.</div>';
    else h+='<button type="button" class="sg-all" data-fill="'+esc(raw)+'">'+WG.svg("search")+'<span>Search “<b>'+esc(raw)+'</b>”</span></button>';
  }
  panel.innerHTML=h;
}
function sync(){sb.classList.toggle("filled",!!(inp.value||photo));sb.classList.toggle("hasphoto",!!photo);sb.classList.toggle("typing",!!inp.value||document.activeElement===inp)}
function open(){H.classList.add("searching");scrim.classList.add("on");render()}
function close(){H.classList.remove("searching");scrim.classList.remove("on");inp.blur();sync()}
function pick(v){inp.value=v;remember(v);sync();close()}
function items(){return[].slice.call(panel.querySelectorAll(".sg-i,.sg-all"))}
function mark(i){var L=items();L.forEach(function(e){e.classList.remove("act")});if(!L.length)return;act=(i+L.length)%L.length;L[act].classList.add("act");L[act].scrollIntoView({block:"nearest"})}
inp.addEventListener("focus",function(){open()});
inp.addEventListener("input",function(){sync();open()});
inp.addEventListener("keydown",function(e){
  if(e.key==="Escape")close();
  else if(e.key==="ArrowDown"){e.preventDefault();mark(act+1)}
  else if(e.key==="ArrowUp"){e.preventDefault();mark(act-1)}
  else if(e.key==="Enter"){var L=items(),t=L[act>=0?act:0];if(t&&t.getAttribute("data-live")!==null)t.click();else pick(t?t.getAttribute("data-fill"):inp.value)}
});
xb.addEventListener("click",function(e){e.preventDefault();inp.value="";if(photo){URL.revokeObjectURL(photo);photo=null;vis=null;seq++;file.value=""}sync();render();inp.focus()});
pb.addEventListener("click",function(e){e.preventDefault();file.click()});
/* photo search: shrink the picture on the phone (this also drops the location hidden in it), ask the WANO server what is in it, show categories to tap */
function shrink(f){return new Promise(function(ok,no){var u=URL.createObjectURL(f),im=new Image();im.onload=function(){URL.revokeObjectURL(u);var k=Math.min(1,256/Math.max(im.width,im.height)),c=document.createElement("canvas");c.width=Math.max(1,Math.round(im.width*k));c.height=Math.max(1,Math.round(im.height*k));c.getContext("2d").drawImage(im,0,0,c.width,c.height);c.toBlob(function(b){b?ok(b):no()},"image/jpeg",.8)};im.onerror=function(){URL.revokeObjectURL(u);no()};im.src=u})}
function look(f){var id=++seq;vis={st:"busy"};shrink(f).then(function(b){var ac=window.AbortController?new AbortController():null;if(ac)setTimeout(function(){ac.abort()},12000);return fetch(API+"/v1/search/photo",{method:"POST",headers:{"content-type":"image/jpeg"},body:b,signal:ac&&ac.signal})}).then(function(r){return r.json()}).then(function(j){if(id===seq)vis=j&&j.ok?(j.terms.length?{st:"done",terms:j.terms,seen:j.seen}:{st:"none"}):{st:"off"}}).catch(function(){if(id===seq)vis={st:"off"}}).then(function(){if(id===seq&&photo&&!inp.value)render()})}
file.addEventListener("change",function(){var f=file.files&&file.files[0];if(!f)return;if(photo)URL.revokeObjectURL(photo);photo=URL.createObjectURL(f);pic.src=photo;vis=null;sync();open();look(f)});
panel.addEventListener("click",function(e){
  if(e.target.closest("[data-clear]")){forget();render();return}
  var u=e.target.closest("[data-put]");if(u){e.stopPropagation();inp.value=u.getAttribute("data-put");sync();render();inp.focus();return}
  var lb=e.target.closest("[data-live]");if(lb){var bz=live[+lb.getAttribute("data-live")];if(bz){remember(bz.name);close();if(window.WANO_OPEN_LIVE_BIZ)window.WANO_OPEN_LIVE_BIZ(bz)}return}
  var b=e.target.closest("[data-fill]");if(b)pick(b.getAttribute("data-fill"))});
panel.addEventListener("pointerover",function(e){var b=e.target.closest(".sg-i");if(b){items().forEach(function(x){x.classList.remove("act")});act=items().indexOf(b);b.classList.add("act")}});
scrim.addEventListener("click",close);
inp.addEventListener("blur",sync);
/* the tools slot at the right end of the bar turns over by itself, one tool after another: photo search, my QR code, light or dark, notifications.
   Tapping it opens all four as a short list, so a person picks the one they want. It rests while the list is open, while typing, and a few seconds after a touch. */
(function(){var T=H.querySelector("#tools"),tl=[].slice.call(T.querySelectorAll(".tl")),i=0,hold=0,open=false,bell=T.querySelector(".tbell");if(tl.length<2)return;
  tl.forEach(function(b,k){b.style.setProperty("--i",k)});tl[0].classList.add("on");
  function count(){var e=bell&&bell.querySelector(".nbadge");return e?parseInt(e.textContent,10)||0:0}
  function dot(){T.classList.toggle("has-note",count()>0)}
  /* a short buzz when the bell turns up with something new in it: once per new arrival, never on every turn, and only on phones that allow it */
  function buzz(){var n=count(),last=0;try{last=parseInt(localStorage.getItem("wano.buzzed"),10)||0}catch(e){}
    if(n!==last){try{localStorage.setItem("wano.buzzed",String(n))}catch(e){}
      if(n>last&&navigator.vibrate&&(!navigator.userActivation||navigator.userActivation.hasBeenActive))try{navigator.vibrate([16,70,16])}catch(e){}}}
  function go(){if(document.hidden||open||H.classList.contains("searching")||Date.now()<hold)return;var o=tl[i];i=(i+1)%tl.length;o.classList.remove("on");o.classList.add("out");tl[i].classList.remove("out");tl[i].classList.add("on");setTimeout(function(){o.classList.remove("out")},560);if(tl[i]===bell)buzz()}
  function setOpen(v){if(open===v)return;open=v;T.classList.toggle("open",v);hold=Date.now()+7000}
  T.addEventListener("click",function(e){if(!open){e.preventDefault();e.stopPropagation();setOpen(true);return}setOpen(false)},true);
  document.addEventListener("pointerdown",function(e){if(open&&!T.contains(e.target))setOpen(false)},{passive:true});
  document.addEventListener("keydown",function(e){if(e.key==="Escape")setOpen(false)});
  addEventListener("scroll",function(){if(open)setOpen(false)},{passive:true});
  inp.addEventListener("focus",function(){setOpen(false)});
  if(bell&&window.MutationObserver)new MutationObserver(dot).observe(bell,{childList:true,characterData:true,subtree:true});
  dot();setTimeout(dot,600);setInterval(go,3300)})();
/* rolling hint: shows what people could search while the box is idle */
var hi=0,reduce=matchMedia("(prefers-reduced-motion: reduce)").matches;
function tick(){if(document.hidden||sb.classList.contains("filled")||document.activeElement===inp)return;hi=(hi+1)%HINTS.length;roll.textContent=HINTS[hi];roll.classList.remove("in");void roll.offsetWidth;roll.classList.add("in")}
if(!reduce)setInterval(tick,2600);
sync();
})();
