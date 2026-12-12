/* WANO Promote: a business owner buys a billboard. One sheet, five short steps: where it shows, how far and how long, the words, the price,
   then pay. Every ad is checked automatically first; nothing is charged until it passes. Prices and decisions always come from the server.
   WanoPromote.open({id,name,cat,hub,route,cluster,district,tone}) */
(function (W, D) {
  if (W.WanoPromote) return;
  var PL = [
    { k: 'biz', t: 'Your own billboard', s: 'Shown to everyone who opens your business page', scope: 'own' },
    { k: 'cat', t: 'Category billboard', s: 'On the front page of your category', scope: 'local' },
    { k: 'home', t: 'Main billboard', s: 'On the WANO home page, first thing people see', scope: 'local' },
    { k: 'target', t: 'WanoTarget', s: 'Reach chosen villages and interests, wherever they are', scope: 'target' }
  ], PER = [['week', 'Week'], ['month', 'Month'], ['quarter', 'Quarter']], TONES = ['mint', 'coral', 'gold', 'sky', 'rose', 'violet', 'sand'];
  var TC = { mint: '#2dd6c1', coral: '#ff7a59', gold: '#f0c860', sky: '#5fb0ff', rose: '#ff7acb', violet: '#9a8cff', sand: '#d9c7a0' };
  var ST = { in_review: 'Being checked by WANO', awaiting_payment: 'Approved, waiting for payment', paying: 'Payment in progress', active: 'Live', rejected: 'Not accepted', paused: 'Paused while checked', withdrawn: 'Withdrawn' };
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] }) }
  function ugx(n) { return 'UGX ' + String(Math.round(n)).replace(/\B(?=(\d{3})+(?!\d))/g, ',') }
  function api(m, p, b) { return W.WanoAccount.api(m, p, b) }
  function slug(s) { return String(s || '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '').slice(0, 40) }
  function css() {
    if (D.getElementById('wpmCss')) return; var s = D.createElement('style'); s.id = 'wpmCss';
    s.textContent = '.wpm{--r:var(--ca,60,220,190);--bg:var(--bg-mid,#0b1712);--wi:var(--ink,#eef7f4);position:fixed;inset:0;z-index:410;display:flex;align-items:flex-end;justify-content:center;background:rgba(3,7,5,.6);font-family:Figtree,system-ui,sans-serif;color:var(--wi);animation:wpmF .25s both}html[data-theme=light] .wpm{--bg:#fcfbf8;--wi:#14100a}@keyframes wpmF{from{opacity:0}}@keyframes wpmU{from{transform:translateY(30px);opacity:0}}' +
      '.wpm-p{position:relative;width:100%;max-width:430px;max-height:92vh;overflow:auto;border-radius:30px 30px 0 0;padding:22px 18px calc(26px + env(safe-area-inset-bottom,0px));animation:wpmU .35s cubic-bezier(.2,.8,.2,1) backwards;background:radial-gradient(120% 50% at 0 0,rgba(var(--r),.26),transparent 62%),var(--bg);box-shadow:0 -20px 60px rgba(0,0,0,.45)}' +
      '.wpm h3{margin:0 44px 4px 0;font-size:21px;font-weight:500;letter-spacing:-.02em}.wpm p{margin:0 0 14px;font-size:14px;line-height:1.5;opacity:.78}.wpm h4{margin:16px 0 8px;font-size:12.5px;font-weight:500;letter-spacing:.05em;text-transform:uppercase;opacity:.7}' +
      '.wpm-x{position:absolute;right:14px;top:14px;width:36px;height:36px;border:0;border-radius:50%;font:inherit;font-size:20px;color:inherit;cursor:pointer;background:rgba(var(--r),.2)}' +
      '.wpm-c{display:block;width:100%;text-align:left;border:0;border-radius:20px;padding:13px 15px;margin:0 0 8px;font:inherit;color:inherit;cursor:pointer;background:rgba(var(--r),.1)}.wpm-c b{display:block;font-size:15px;font-weight:500}.wpm-c small{display:block;margin-top:2px;opacity:.7;font-size:12.5px}.wpm-c.on{background:linear-gradient(150deg,rgba(var(--r),.34),rgba(var(--r),.12))}' +
      '.wpm-ch{display:flex;flex-wrap:wrap;gap:7px}.wpm-ch button{border:0;border-radius:99px;padding:9px 14px;font:inherit;font-size:13.5px;color:inherit;cursor:pointer;background:rgba(var(--r),.1)}.wpm-ch button.on{background:rgba(var(--r),.4)}' +
      '.wpm input,.wpm textarea{display:block;width:100%;box-sizing:border-box;margin:0 0 10px;min-height:46px;padding:12px 14px;border:0;border-radius:16px;font:inherit;font-size:15px;color:inherit;background:rgba(var(--r),.12)}.wpm input:focus,.wpm textarea:focus{outline:none;box-shadow:0 0 0 3px rgba(var(--r),.3)}' +
      '.wpm-pv{border-radius:22px;padding:18px 16px;color:#fff;min-height:110px;margin:0 0 12px}.wpm-pv small{opacity:.85;font-size:11.5px}.wpm-pv b{display:block;font-size:20px;font-weight:500;margin:5px 0 3px}.wpm-pv span{font-size:13.5px;opacity:.92}' +
      '.wpm-tot{display:flex;justify-content:space-between;align-items:baseline;margin:14px 0 4px;font-size:14px}.wpm-tot b{font-size:24px;font-weight:500}.wpm-ln{display:flex;justify-content:space-between;font-size:13px;opacity:.75;margin:2px 0}' +
      '.wpm-go{display:block;width:100%;min-height:52px;margin-top:12px;border:0;border-radius:99px;font:inherit;font-size:15.5px;font-weight:500;color:#06110d;cursor:pointer;background:linear-gradient(180deg,rgb(var(--r)),rgba(var(--r),.78))}.wpm-go[disabled]{opacity:.45}.wpm-go.g{background:rgba(var(--r),.14);color:inherit}' +
      '.wpm-st{min-height:20px;font-size:13.5px;margin:8px 0 0}.wpm-st.bad{color:#ff8a78}.wpm-li{padding:11px 14px;border-radius:16px;margin:0 0 7px;background:rgba(var(--r),.08);font-size:14px}.wpm-li small{display:block;opacity:.7;font-size:12.5px;margin-top:2px}.wpm-rs{margin:0 0 6px;padding:0 0 0 18px;font-size:14px}';
    D.head.appendChild(s);
  }
  function near() {
    var P = W.WanoPlace, out = [], seen = {};
    function nm(x) { return x && (x.village || (x.v && (x.v[0] || x.v.village)) || (Array.isArray(x) ? x[0] : (typeof x === 'string' ? x : ''))) || '' }
    var list = [].concat(P && P.here ? [P.here] : [], P && P.near ? P.near : []);
    list.forEach(function (x) { var n = nm(x), k = slug(n); if (n && k && !seen[k]) { seen[k] = 1; out.push({ k: k, n: n }) } });
    return out.slice(0, 20);
  }
  function open(b) {
    css(); b = b || {}; var old = D.querySelector('.wpm'); if (old) old.remove();
    var ov = D.createElement('div'); ov.className = 'wpm'; ov.innerHTML = '<div class="wpm-p"><button type="button" class="wpm-x" aria-label="Close">×</button><div id="wpmB"></div></div>'; D.body.appendChild(ov);
    var box = ov.querySelector('#wpmB'); try { fetch((window.WANO_API || 'https://wano-api.wanoapp.workers.dev') + '/v1/ads/rates').then(function (r) { return r.json() }).then(function (j) { if (j && j.rates && j.rates.videoSecs) S.cap = j.rates.videoSecs }).catch(function () { }) } catch (e) { }
    var S = { pl: null, scope: 'local', cells: [], targets: [], period: 'week', h: '', l: '', c: 'See more', tone: b.tone || 'mint', q: null, ad: null }, poll = null;
    ov.querySelector('.wpm-x').onclick = function () { clearInterval(poll); ov.remove() }; ov.addEventListener('click', function (e) { if (e.target === ov) { clearInterval(poll); ov.remove() } });
    function st(t, bad) { var e = box.querySelector('.wpm-st'); if (e) { e.textContent = t || ''; e.className = 'wpm-st' + (bad ? ' bad' : '') } }
    function key() { return 'k' + Date.now().toString(36) + Math.random().toString(36).slice(2, 8) }
    function bind(map) { Object.keys(map).forEach(function (sel) { box.querySelectorAll(sel).forEach(function (e) { e.addEventListener('click', function (ev) { map[sel](e, ev) }) }) }) }
    function need(msg) { box.innerHTML = '<h3>Promote</h3><p>' + msg + '</p>' }
    function start() {
      box.innerHTML = '<h3>Promote</h3><p>Loading...</p>';
      api('GET', '/v1/biz/' + encodeURIComponent(b.id) + '/profile').then(function (r) {
        if (r.ok && r.data && r.data.name) { S.prof = r.data; list() }
        else if (r.status === 403 || r.status === 404 || (r.ok && r.data && !r.data.name)) claim();
        else need(r.status === 0 ? 'No connection. Try again when you are online.' : 'Could not load. Try again shortly.');
      });
    }
    function claim() {
      box.innerHTML = '<h3>Add your business to your WANO account</h3><p>Billboards are bought by the business owner. WANO checks every new business once before its first billboard goes live.</p><input id="wpmNm" maxlength="80" placeholder="Your business name" value=""><button class="wpm-go" id="wpmC">This is my business</button><div class="wpm-st"></div>';
      box.querySelector('#wpmC').onclick = function () {
        var nm = box.querySelector('#wpmNm').value.trim(); if (nm.length < 3) return st('Type your business name.', 1); st('Saving...'); api('PUT', '/v1/biz/' + encodeURIComponent(b.id) + '/profile', { name: nm, cat: slug(b.cat || b.hub), hub: b.hub, route: b.route, cluster: b.cluster || (near()[0] || {}).k, district: b.district, tone: b.tone, assist: false }).then(function (r) {
          if (r.ok) { S.prof = r.data; list() } else st(r.status === 403 ? 'This business already belongs to another account.' : 'Could not save. Check the details and try again.', 1) })
      };
    }
    function list() {
      box.innerHTML = '<h3>Promote ' + esc(S.prof.name) + '</h3><p>' + (S.prof.verified ? 'Your business is verified.' : 'Your business is waiting for WANO to verify it. Billboards can be set up now and are checked before they go live.') + '</p><div id="wpmL"></div><button class="wpm-go" id="wpmN">New billboard</button>';
      box.querySelector('#wpmN').onclick = place;
      api('GET', '/v1/biz/' + encodeURIComponent(b.id) + '/ads').then(function (r) {
        var L = box.querySelector('#wpmL'); if (!L || !r.ok) return; var ads = r.data.ads || [];
        L.innerHTML = ads.slice(0, 6).map(function (a) { return '<div class="wpm-li" data-id="' + a.id + '"><b>' + esc(a.creative.headline) + '</b><small>' + esc((PL.filter(function (p) { return p.k === a.placement })[0] || {}).t || '') + ' · ' + esc(ST[a.status] || a.status) + ' · ' + ugx(a.price.total) + '</small></div>' }).join('');
        L.querySelectorAll('.wpm-li').forEach(function (e) { e.onclick = function () { var a = ads.filter(function (x) { return x.id === e.getAttribute('data-id') })[0]; S.ad = a; result(a) } });
      });
    }
    function place() {
      box.innerHTML = '<h3>Where should it show?</h3><p>Pick one. You can buy more than one billboard.</p>' + PL.map(function (p) { return '<button class="wpm-c" data-k="' + p.k + '"><b>' + p.t + '</b><small>' + p.s + '</small></button>' }).join('') + '<button class="wpm-go g" id="wpmBk">Back</button>';
      bind({ '.wpm-c': function (e) { S.pl = e.getAttribute('data-k'); S.where = ''; S.scope = PL.filter(function (p) { return p.k === S.pl })[0].scope; if (S.scope === 'local') S.cells = near().slice(0, 1).map(function (x) { return x.k }); S.targets = []; reach() } });
      box.querySelector('#wpmBk').onclick = list;
    }
    function reach() {
      var P = PL.filter(function (p) { return p.k === S.pl })[0], nv = near(), h = '<h3>' + P.t + '</h3>';
      if (S.scope === 'local') h += '<h4>Who sees it</h4><button class="wpm-c' + (S.where !== 'nation' ? ' on' : '') + '" data-w="area"><b>Chosen villages</b><small>Only people in the villages you pick</small></button><button class="wpm-c' + (S.where === 'nation' ? ' on' : '') + '" data-w="nation"><b>Nationwide</b><small>Every village in Uganda. Higher price, for verified businesses.</small></button>' + (S.where !== 'nation' ? '<h4>Villages</h4><div class="wpm-ch" id="wpmV">' + nv.map(function (v) { return '<button data-k="' + v.k + '" class="' + (S.cells.indexOf(v.k) >= 0 ? 'on' : '') + '">' + esc(v.n) + '</button>' }).join('') + '</div>' + (nv.length ? '' : '<p>Turn on your location on the home page so we can list villages near you.</p>') : '');
      if (S.scope === 'target') h += '<h4>Aim at</h4><div class="wpm-ch" id="wpmT">' + nv.map(function (v) { return '<button data-t="cell:' + v.k + '" class="' + (S.targets.indexOf('cell:' + v.k) >= 0 ? 'on' : '') + '">' + esc(v.n) + '</button>' }).join('') + S.targets.filter(function (t) { return t.indexOf('interest:') === 0 }).map(function (t) { return '<button data-t="' + t + '" class="on">' + esc(t.slice(9)) + '</button>' }).join('') + '</div><input id="wpmI" placeholder="Add an interest, like weddings or football" maxlength="30">';
      h += '<h4>For how long</h4><div class="wpm-ch" id="wpmP">' + PER.map(function (p) { return '<button data-p="' + p[0] + '" class="' + (S.period === p[0] ? 'on' : '') + '">' + p[1] + '</button>' }).join('') + '</div><div id="wpmQ" class="wpm-tot"></div><button class="wpm-go" id="wpmNx">Next: write it</button><button class="wpm-go g" id="wpmBk">Back</button><div class="wpm-st"></div>';
      box.innerHTML = h;
      bind({ '[data-w]': function (e) { S.where = e.getAttribute('data-w'); S.scope = S.where === 'nation' ? 'nation' : 'local'; reach() }, '#wpmV button': function (e) { var k = e.getAttribute('data-k'), i = S.cells.indexOf(k); if (i >= 0) S.cells.splice(i, 1); else if (S.cells.length < 20) S.cells.push(k); e.classList.toggle('on'); price() }, '#wpmT button': function (e) { var k = e.getAttribute('data-t'), i = S.targets.indexOf(k); if (i >= 0) S.targets.splice(i, 1); else S.targets.push(k); e.classList.toggle('on'); price() }, '#wpmP button': function (e) { S.period = e.getAttribute('data-p'); box.querySelectorAll('#wpmP button').forEach(function (x) { x.classList.toggle('on', x === e) }); price() }, '#wpmBk': place, '#wpmNx': function () { if (!S.q || S.q.error) return st('Pick where it should reach first.', 1); words() } });
      var I = box.querySelector('#wpmI'); if (I) I.addEventListener('keydown', function (e) { if (e.key === 'Enter') { var v = slug(I.value); if (v && S.targets.length < 50) { S.targets.push('interest:' + v); reach() } } });
      price();
    }
    function body() { return { placement: S.pl, scope: S.scope === 'nation' ? 'nation' : (S.pl === 'biz' || S.pl === 'target' ? undefined : 'local'), period: S.period, cells: S.scope === 'local' ? S.cells : undefined, targets: S.scope === 'target' ? S.targets.map(function (t) { var i = t.indexOf(':'); return { kind: t.slice(0, i), value: t.slice(i + 1) } }) : undefined } }
    function price() {
      var Q = box.querySelector('#wpmQ'); S.q = null;
      if ((S.scope === 'local' && !S.cells.length) || (S.scope === 'target' && !S.targets.length)) { Q.innerHTML = '<span>Pick at least one</span>'; return }
      api('POST', '/v1/biz/' + encodeURIComponent(b.id) + '/ads/quote', body()).then(function (r) {
        if (!Q.isConnected) return; if (!r.ok) { S.q = { error: 1 }; Q.innerHTML = '<span>Price not available</span>'; return }
        S.q = r.data.quote; S.over = r.data.overLimit; Q.innerHTML = '<span>Price, shown before you pay</span><b>' + ugx(S.q.total) + '</b>' + (S.over ? '' : '');
        if (S.over) st('This is above the single Mobile Money limit. Choose a shorter period.', 1); else st('')
      });
    }
    function words() {
      box.innerHTML = '<h3>Write your billboard</h3><input id="wH" maxlength="60" placeholder="Headline" value="' + esc(S.h) + '"><input id="wL" maxlength="120" placeholder="One line about it (optional)" value="' + esc(S.l) + '"><input id="wC" maxlength="24" placeholder="Button text, like See the shop" value="' + esc(S.c) + '"><input id="wV" maxlength="120" inputmode="url" placeholder="YouTube link for a short video (optional)" value="' + esc(S.v || '') + '"><small class="wpm-vn">A video plays muted, up to ' + (S.cap || 15) + ' seconds, and starts over. Use a YouTube link.</small><h4>Colour</h4><div class="wpm-ch" id="wpmK">' + TONES.map(function (t) { return '<button data-t="' + t + '" class="' + (S.tone === t ? 'on' : '') + '" style="box-shadow:inset 0 0 0 99px ' + TC[t] + '55">' + t + '</button>' }).join('') + '</div><h4>Preview</h4><div class="wpm-pv" id="wpmPv"></div><p>The button opens your business page. Phone numbers and web links are not allowed in a billboard, put them on your business page.</p><button class="wpm-go" id="wpmGo">Check and continue</button><button class="wpm-go g" id="wpmBk">Back</button><div class="wpm-st"></div>';
      function pv() { S.h = box.querySelector('#wH').value; S.l = box.querySelector('#wL').value; S.c = box.querySelector('#wC').value; S.v = box.querySelector('#wV').value.trim(); box.querySelector('#wpmPv').style.background = 'linear-gradient(150deg,#123,' + TC[S.tone] + ')'; box.querySelector('#wpmPv').innerHTML = '<small>Promoted · ' + esc(S.prof.name) + '</small><b>' + esc(S.h || 'Your headline') + '</b><span>' + esc(S.l) + '</span>' }
      ['#wH', '#wL', '#wC', '#wV'].forEach(function (s) { box.querySelector(s).addEventListener('input', pv) }); pv();
      bind({ '#wpmK button': function (e) { S.tone = e.getAttribute('data-t'); box.querySelectorAll('#wpmK button').forEach(function (x) { x.classList.toggle('on', x === e) }); pv() }, '#wpmBk': reach, '#wpmGo': submit });
    }
    function submit() {
      var g = box.querySelector('#wpmGo'); g.disabled = true; st('Checking...');
      var o = body(); o.creative = { headline: S.h, line: S.l, cta: S.c, route: b.route || S.prof.route, tone: S.tone };
      if (S.v) { o.creative.video = S.v; o.creative.vsecs = S.cap || 15 }
      W.WanoAccount.api('POST', '/v1/biz/' + encodeURIComponent(b.id) + '/ads', o).then(function (r) {
        g.disabled = false;
        if (r.status === 422 && r.data.error === 'over_limit') return st(r.data.msg, 1);
        if (!r.ok) return st(r.status === 429 ? 'Too many tries. Please wait a little.' : r.status === 0 ? 'No connection. Try again when you are online.' : 'Could not submit. Check the details and try again.', 1);
        S.ad = r.data; result(r.data)
      });
    }
    function result(a) {
      var h = '<h3>' + esc(a.creative.headline) + '</h3><p>' + esc(ST[a.status] || a.status) + ' · ' + ugx(a.price.total) + '</p>';
      if (a.status === 'rejected') h += '<h4>Why it was not accepted</h4><ul class="wpm-rs">' + ((a.mod && a.mod.reasons) || []).map(function (x) { return '<li>' + esc(x.msg) + '</li>' }).join('') + '</ul><p>Nothing was charged. Change the words and try again.</p><button class="wpm-go" id="wpmEd">Edit and try again</button>';
      else if (a.status === 'in_review') h += '<p>' + (((a.mod && a.mod.reasons) || []).map(function (x) { return esc(x.msg) }).join(' ') || 'A person at WANO will look at this.') + ' You will not be charged until it is approved. Check back here for the result.</p><button class="wpm-go g" id="wpmWd">Withdraw</button>';
      else if (a.status === 'awaiting_payment') h += '<p>It passed the checks. Pay to put it live.</p><input id="wpmPh" inputmode="tel" placeholder="Mobile Money number, like 0772 123 456"><button class="wpm-go" id="wpmPy">Pay ' + ugx(a.price.total) + '</button><button class="wpm-go g" id="wpmWd">Withdraw</button>';
      else if (a.status === 'paying') h += '<p>Confirm the payment on your phone. This page updates by itself.</p>';
      else if (a.status === 'active') h += '<p>Your billboard is live for ' + a.price.days + ' days from ' + new Date(a.starts).toLocaleDateString() + '.</p>';
      h += '<button class="wpm-go g" id="wpmLs">All my billboards</button><div class="wpm-st"></div>'; box.innerHTML = h;
      bind({ '#wpmLs': function () { clearInterval(poll); list() }, '#wpmEd': function () { S.pl = a.placement; words() },
        '#wpmWd': function () { api('POST', '/v1/ads/' + a.id + '/withdraw').then(function (r) { if (r.ok) list(); else st('Could not withdraw.', 1) }) },
        '#wpmPy': function () { var ph = box.querySelector('#wpmPh').value.replace(/\s+/g, ''); st('Starting payment...'); W.WanoAccount.api('POST', '/v1/ads/' + a.id + '/pay', { phone: ph }).then(function (r) { if (r.ok) { S.ad = r.data; result(r.data) } else st(r.data && r.data.error === 'bad_phone' ? 'That number does not look right.' : r.status === 503 ? 'Payment is not available right now. Try again shortly.' : 'Could not start the payment.', 1) }) } });
      clearInterval(poll); if (a.status === 'paying') { var n = 0; poll = setInterval(function () { if (!box.isConnected || ++n > 40) return clearInterval(poll); api('GET', '/v1/ads/' + a.id).then(function (r) { if (r.ok && r.data.status !== 'paying') { clearInterval(poll); result(r.data) } }) }, 3000) }
    }
    W.WanoAccount.ensure(start);
  }
  W.WanoPromote = { open: open };
})(window, document);
