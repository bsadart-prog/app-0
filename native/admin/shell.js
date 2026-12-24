/* WANO admin shell: grouped menu, hash routes (#/docs/pending), attention counts, quick jump (Ctrl+K), light/dark. Panels live in ops.js as ADM[name](view, sub). */
(function (W, D) {
  var A = W.WanoAccount, root = D.getElementById('root'), tab = 'overview', sub = '', meta = {}, cnt = {};
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] }) }
  function ugx(n) { return 'UGX ' + String(Math.round(n)).replace(/\B(?=(\d{3})+(?!\d))/g, ',') }
  var IC = { menu: '<path d="M4 7h16M4 12h16M4 17h16"/>', home: '<path d="M4 11l8-7 8 7v9h-5v-6H9v6H4z"/>', check: '<path d="M5 12l4 4 10-10"/>', doc: '<path d="M7 3h7l4 4v14H7zM14 3v5h4"/>', more: '<circle cx="5" cy="12" r="1.4"/><circle cx="12" cy="12" r="1.4"/><circle cx="19" cy="12" r="1.4"/>', search: '<circle cx="11" cy="11" r="6"/><path d="M20 20l-4.5-4.5"/>', sun: '<circle cx="12" cy="12" r="4"/><path d="M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6L7 7M17 17l1.4 1.4M5.6 18.4L7 17M17 7l1.4-1.4"/>' };
  var ico = function (n) { return '<svg viewBox="0 0 24 24" aria-hidden="true">' + IC[n] + '</svg>' };
  /* every panel, grouped. [id, label, what it is for, badge key] */
  var NAV = [
    ['Today', [['overview', 'Overview', 'Who is on WANO right now and what needs you.'], ['in_review', 'Ads to check', 'Ads waiting for a decision.', 'adsInReview'], ['docs', 'Documents', 'Licences, permits and photos people uploaded, waiting to be checked.', 'docsPending'], ['paused', 'Reported ads', 'Ads that were reported or paused.', 'adsPaused']]],
    ['Marketplace', [['biz', 'Businesses', 'Verify, add and edit listed businesses.', 'businessesUnverified'], ['house', 'Billboard', 'The slides on the main screens.'], ['hero', 'Business pictures', 'Approve the pictures businesses want at the top of their page.'], ['ambfield', 'Ambassador clusters', 'Draw clusters, approve onboarded businesses.'], ['signals', 'Signals', 'Messages between shells: volume, failures, reset.'], ['chatgate', 'Chat rooms', 'Members-only gate, reports, mute and ban.'], ['builtin', 'Default slides', 'Switch WANO\'s own illustrated slides on or off.'], ['ticker', 'Ticker', 'The scrolling line at the top.'], ['rates', 'Ad prices', 'What ads cost per day, by tier.'], ['words', 'Word lists', 'Words that are turned down or sent to a person.']]],
    ['People', [['people', 'Ambassadors and partners', 'WANO Ground Ambassadors, partners and disputes.', 'peopleOpen'], ['health', 'System check', 'What is actually connected and running on the live site. Screenshot it and send it to Claude.'], ['ambfees', 'Ambassador fees', 'The UGX 5,000 finalist fee and how much of it has been credited back from cluster rent.'], ['riders', 'Riders and drivers', 'Applications, documents and approvals.'], ['visitors', 'Visitors', 'Who visits, from where.']]],
    ['Go', [['fares', 'Fares', 'Go fare settings.'], ['sellers', 'Material sellers', 'Building material sellers.'], ['hops', 'Haulage operators', 'Heavy haulage operators.'], ['bcos', 'Bus companies', 'Bus companies and routes.'], ['fcos', 'Truck owners', 'Freight truck owners.'], ['credit', 'Pay later', 'Cash advances and repayments.']]],
    ['Problems', [['bdisputes', 'Bus problems', 'Bus complaints.'], ['hdisputes', 'Haulage disputes', 'Haulage disputes.'], ['hclaims', 'Haulage claims', 'Damage and loss claims.'], ['mdisputes', 'Material disputes', 'Material buyer and seller disputes.'], ['fdisputes', 'Freight problems', 'Freight problems.']]],
    ['Map', [['places', 'Missing places', 'Places people searched for that are not on the map yet.']]],
    ['System', [['security', 'Security', 'Blocked addresses and sign-in checks.']]]
  ];
  NAV.forEach(function (g) { g[1].forEach(function (n) { meta[n[0]] = n }) });
  var BOT = [['overview', 'Overview', 'home'], ['in_review', 'Ads', 'check', 'adsInReview'], ['docs', 'Documents', 'doc', 'docsPending']];
  function route() { var h = String(location.hash || '').replace(/^#\/?/, '').split('/'); tab = meta[h[0]] ? h[0] : 'overview'; sub = h[1] || '' }
  function setRoute(t, s) { var nh = '#/' + t + (s ? '/' + s : ''); if (location.hash === nh) return show(); location.hash = nh }
  W.ADM_GO = function (t) { var q = String(t).split(':'); tab = q[0]; sub = q[1] || ''; history.replaceState(null, '', '#/' + tab + (sub ? '/' + sub : '')); return show() };
  function badge(k) { var n = k === 'peopleOpen' ? (cnt.disputesOpen || 0) + (cnt.presentersPending || 0) : cnt[k] || 0; return n }
  function navHtml() {
    return NAV.map(function (g) { return '<div class="ng">' + g[0] + '</div>' + g[1].map(function (n) { var b = n[3] ? badge(n[3]) : 0; return '<button class="ni' + (n[0] === tab ? ' on' : '') + '" data-t="' + n[0] + '"><span>' + esc(n[1]) + '</span>' + (b ? '<em>' + b + '</em>' : '') + '</button>' }).join('') }).join('');
  }
  function shell() {
    var u = (A.user() || {}).email || '';
    root.innerHTML = '<div class="sh" id="sh"><nav class="nv" aria-label="Admin menu"><div class="br"><i>W</i><div><b>WANO Admin</b><small>Operations console</small></div></div><div class="ns" id="ns">' + navHtml() + '</div><div class="nf"><b>' + esc(u) + '</b><button id="so">Sign out</button></div></nav><div class="sc" id="sc"></div>'
      + '<div class="mn"><header class="tb"><button class="ib mb" id="mb" aria-label="Open menu">' + ico('menu') + '</button><h1 id="ttl"></h1><button class="ib" id="qs" aria-label="Jump to a panel (Ctrl+K)">' + ico('search') + '</button><button class="ib" id="th" aria-label="Light or dark">' + ico('sun') + '</button></header><main class="pg"><div class="ph" id="ph"></div><div id="v"></div></main></div>'
      + '<div class="bt" id="bt">' + BOT.map(function (b) { return '<button data-t="' + b[0] + '">' + ico(b[2]) + b[1] + '<em id="bb_' + b[0] + '" hidden></em></button>' }).join('') + '<button id="bm">' + ico('more') + 'Menu</button></div></div>'
      + '<div class="cmd" id="cmd"><div><input id="cq" placeholder="Jump to a panel: type docs, riders, places..." autocomplete="off"><div class="o" id="co"></div></div></div>';
    var sh = D.getElementById('sh'), op = function (x) { sh.classList.toggle('open', x) };
    D.getElementById('mb').onclick = D.getElementById('bm').onclick = function () { op(true) }; D.getElementById('sc').onclick = function () { op(false) };
    D.getElementById('so').onclick = function () { A.signOut(); go() };
    D.getElementById('th').onclick = function () { var n = D.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark'; D.documentElement.setAttribute('data-theme', n); try { localStorage.setItem('wano_adm_theme', n) } catch (e) { } };
    root.addEventListener('click', function (e) { var b = e.target.closest('[data-t]'); if (!b || !b.closest('#ns,#bt')) return; op(false); setRoute(b.getAttribute('data-t')) });
    D.getElementById('qs').onclick = openCmd;
  }
  function openCmd() { var c = D.getElementById('cmd'), q = D.getElementById('cq'), o = D.getElementById('co'); c.classList.add('on'); q.value = ''; draw(); q.focus();
    function draw() { var f = q.value.trim().toLowerCase(), L = Object.keys(meta).map(function (k) { return meta[k] }).filter(function (n) { return !f || (n[1] + ' ' + n[2] + ' ' + n[0]).toLowerCase().indexOf(f) >= 0 }).slice(0, 12); o.innerHTML = L.map(function (n, i) { return '<button data-j="' + n[0] + '"' + (i === 0 ? ' class="on"' : '') + '>' + esc(n[1]) + '<small style="display:block;color:var(--mut)">' + esc(n[2]) + '</small></button>' }).join('') || '<p style="padding:10px">No panel by that name.</p>' }
    q.oninput = draw; q.onkeydown = function (e) { if (e.key === 'Escape') c.classList.remove('on'); if (e.key === 'Enter') { var b = o.querySelector('button'); if (b) { c.classList.remove('on'); setRoute(b.getAttribute('data-j')) } } };
    c.onclick = function (e) { var b = e.target.closest('[data-j]'); if (b) { c.classList.remove('on'); setRoute(b.getAttribute('data-j')) } else if (e.target === c) c.classList.remove('on') } }
  D.addEventListener('keydown', function (e) { if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k' && D.getElementById('cmd')) { e.preventDefault(); openCmd() } });
  function marks() {
    var ns = D.getElementById('ns'); if (ns) { var st = ns.scrollTop; ns.innerHTML = navHtml(); ns.scrollTop = st }
    BOT.forEach(function (b) { var e = D.getElementById('bb_' + b[0]), n = b[3] ? badge(b[3]) : 0, x = root.querySelector('#bt [data-t="' + b[0] + '"]'); if (e) { e.hidden = !n; e.textContent = n } if (x) x.classList.toggle('on', b[0] === tab) });
    var m = meta[tab] || meta.overview; D.getElementById('ttl').textContent = m[1]; D.getElementById('ph').innerHTML = ''; D.title = m[1] + ' · WANO Admin';
  }
  function counts() {
    A.api('GET', '/v1/admin/stats?range=1h').then(function (r) { if (r.ok) { cnt = Object.assign({}, r.data.pending || {}); marks() } });
    A.api('GET', '/v1/admin/docs?status=pending').then(function (r) { if (r.ok) { var L = r.data.docs || r.data.items || r.data.list || []; cnt.docsPending = L.length; marks() } });
  }
  function show() {
    var v = D.getElementById('v'); if (!v) return; marks(); W.scrollTo(0, 0); v.innerHTML = ''; if (W.ADM_STOP) W.ADM_STOP();
    if (W.ADM && W.ADM[tab]) return W.ADM[tab](v, sub);
if(tab==='in_review'||tab==='paused')return A.api('GET','/v1/admin/ads?status='+tab).then(function(r){var L=(r.data.ads||[]);v.innerHTML=L.length?L.map(function(a){return '<div class="c"><b>'+esc(a.creative.headline)+'</b><br>'+esc(a.creative.line)+'<small>'+esc(a.bizName)+' · '+esc(a.placement)+' · '+esc(a.scope)+' · '+ugx(a.price.total)+'</small><small>'+((a.mod&&a.mod.reasons)||[]).map(function(x){return esc(x.msg)}).join(' ')+'</small><input placeholder="Reason, if you turn it down" data-r><div class="r"><button class="b p" data-a="approve" data-id="'+a.id+'">Approve</button><button class="b" data-a="reject" data-id="'+a.id+'">Turn down</button></div></div>'}).join(''):'<p>Nothing waiting.</p>';
    v.querySelectorAll('[data-a]').forEach(function(b){b.onclick=function(){var c=b.closest('.c');A.api('POST','/v1/admin/ads/'+b.getAttribute('data-id'),{decision:b.getAttribute('data-a'),reason:c.querySelector('[data-r]').value}).then(show)}})});
  if(tab==='rates')return A.api('GET','/v1/admin/rates').then(function(r){var R=r.data.rates,h='';['home','cat','biz'].forEach(function(p){h+='<h2>'+p+' per day, by tier</h2>'+['A','B','C','D'].map(function(t){return '<label>'+t+' <input class="n" type="number" data-k="day.'+p+'.'+t+'" value="'+R.day[p][t]+'"></label>'}).join('')});
    h+='<h2>Nationwide multiplier</h2>'+['home','cat'].map(function(p){return '<label>'+p+' <input class="n" type="number" step="0.5" data-k="nationMult.'+p+'" value="'+R.nationMult[p]+'"></label>'}).join('')+'<h2>WanoTarget per target per week</h2><input type="number" data-k="targetWeek" value="'+R.targetWeek+'"><h2>Nationwide share of one viewer\'s slides (0 to 1)</h2><input type="number" step="0.05" data-k="natShare" value="'+R.natShare+'"><h2>Slides one viewer sees</h2>'+['home','cat','biz'].map(function(p){return '<label>'+p+' <input class="n" type="number" data-k="slides.'+p+'" value="'+R.slides[p]+'"></label>'}).join('')+'<h2>Discount by period (0 to 0.5)</h2>'+['week','month','quarter'].map(function(p){return '<label>'+p+' <input class="n" type="number" step="0.01" data-k="discount.'+p+'" value="'+R.discount[p]+'"></label>'}).join('')+'<button class="b p" id="sv" style="margin-top:14px">Save prices</button><p id="m"></p>';v.innerHTML=h;
    document.getElementById('sv').onclick=function(){var o={};v.querySelectorAll('[data-k]').forEach(function(i){var ks=i.getAttribute('data-k').split('.'),x=o;ks.slice(0,-1).forEach(function(k){x=x[k]=x[k]||{}});x[ks[ks.length-1]]=Number(i.value)});A.api('PUT','/v1/admin/rates',{rates:o}).then(function(r){document.getElementById('m').textContent=r.ok?'Saved':'Not saved: '+(r.data.error||'')})}});
  if(tab==='words')return A.api('GET','/v1/admin/mod').then(function(r){var d=r.data||{};v.innerHTML='<p>Words that are always turned down, and words that always go to a person. One per line, letters and numbers only.</p><h2>Always turned down</h2><textarea id="wr" rows="5">'+esc((d.reject||[]).join('\n'))+'</textarea><h2>Always checked by a person</h2><textarea id="wv" rows="5">'+esc((d.review||[]).join('\n'))+'</textarea><button class="b p" id="sv">Save</button><p id="m"></p>';document.getElementById('sv').onclick=function(){A.api('PUT','/v1/admin/mod',{reject:document.getElementById('wr').value.split('\n'),review:document.getElementById('wv').value.split('\n')}).then(function(r){document.getElementById('m').textContent=r.ok?'Saved':'Not saved'})}})}

  var tick = 0;
  function go() {
    clearInterval(tick); route();
    if (!A.signedIn()) { root.innerHTML = '<div class="lg"><div><div class="br"><i>W</i><div><b>WANO Admin</b><small>Operations console</small></div></div><p style="margin:18px 0">Sign in with the admin Google account.</p><button class="b p" id="si" style="width:100%">Sign in</button></div></div>'; D.getElementById('si').onclick = function () { A.open(go) }; return }
    A.api('GET', '/v1/admin/me').then(function (r) {
      if (!r.ok) { root.innerHTML = '<div class="lg"><div><div class="br"><i>W</i><div><b>WANO Admin</b></div></div><p style="margin:18px 0">This account (' + esc((A.user() || {}).email || '') + ') is not an admin.</p><button class="b" id="so2" style="width:100%">Sign out</button></div></div>'; D.getElementById('so2').onclick = function () { A.signOut(); go() }; return }
      shell(); counts(); tick = setInterval(function () { if (!D.hidden) counts() }, 60000); show();
    });
  }
  W.addEventListener('hashchange', function () { if (D.getElementById('v')) { route(); show() } });
  go(); W.addEventListener('wano-auth', go);
})(window, document);
