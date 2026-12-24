/* WANO admin cockpit tabs: overview, visitors, billboard slides (with images), businesses (with photos and video), ticker, people, security.
   Each tab is ADM[name](view); the page shell in admin.html calls it. Everything here talks to the WANO API through WanoAccount.api. */
(function (W, D) {
  var A = W.WanoAccount, ADM = W.ADM = {}, BASE = function () { return W.WANO_API || 'https://wano-api.wanoapp.workers.dev' }, timer = 0, range = '24h';
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] }) }
  function fmt(n) { return String(Math.round(n || 0)).replace(/\B(?=(\d{3})+(?!\d))/g, ',') }
  function ago(t) { var s = Math.max(0, Math.round((Date.now() - t) / 1000)); return s < 60 ? s + 's ago' : s < 3600 ? Math.round(s / 60) + ' min ago' : s < 86400 ? Math.round(s / 3600) + ' h ago' : Math.round(s / 86400) + ' d ago' }
  function $(i) { return D.getElementById(i) }
  function place(cc, city) { var n = cc; try { n = new Intl.DisplayNames(['en'], { type: 'region' }).of(cc) } catch (e) { } return [city, cc && cc !== '-' ? n : ''].filter(Boolean).join(', ') || 'Unknown' }
  function stop() { clearInterval(timer); timer = 0 }
  W.ADM_STOP = stop;
  function jump(t) { W.ADM_GO(t) }
  function mediaUrl(ref) { if (/^m:M-/.test(ref)) return BASE() + '/v1/media/' + ref.slice(2); if (/^yt:/.test(ref)) return 'https://i.ytimg.com/vi/' + ref.slice(3) + '/hqdefault.jpg'; return ref }

  /* ---- pick a photo, shrink it on the phone, upload it, give back the reference (m:...) ---- */
  function pickImage() {
    return W.WanoImage.pick().then(function (o) {
      return A.api('POST', '/v1/media', { mime: o.full.mime, data: o.full.data, thumb: o.thumb }).then(function (r) { if (r.ok) return r.data.ref; throw ((r.data || {}).error || 'upload') })
    })
  }
  var UPERR = { rate_limited: 'Too many uploads this hour. Try again later.', too_many: 'Upload limit reached for this account.', bad_size: 'That photo is too large even after shrinking.', bad_file: 'Use a normal photo (JPG, PNG or WebP).', none: '', type: 'That file is not a photo.' };
  function upErr(e) { return UPERR[e] != null ? UPERR[e] : 'Upload failed. Try again.' }

  /* ---- small drawing helpers ---- */
  function bars(list, fmtName) {
    if (!list || !list.length) return '<p>Nothing yet.</p>';
    var max = Math.max.apply(0, list.map(function (x) { return x.c })) || 1;
    return list.map(function (x) { return '<div class="bar"><i style="width:' + Math.max(5, 100 * x.c / max) + '%"></i><span>' + esc(fmtName ? fmtName(x.v) : x.v) + '</span><b>' + fmt(x.c) + '</b></div>' }).join('');
  }
  function spark(series, now) {
    var m0 = Math.floor(now / 60000) - 59, map = {}, i, pts = [], max = 1; series.forEach(function (s) { map[s.m] = s.c; max = Math.max(max, s.c) });
    for (i = 0; i < 60; i++) pts.push((map[m0 + i] || 0));
    var d = pts.map(function (v, k) { return (k ? 'L' : 'M') + (k * 300 / 59).toFixed(1) + ' ' + (46 - 40 * v / max).toFixed(1) }).join(' ');
    return '<svg viewBox="0 0 300 50" width="100%" height="64" preserveAspectRatio="none" role="img" aria-label="Page views per minute, last hour"><path d="' + d + ' L300 50 L0 50Z" fill="rgb(var(--ca))" opacity=".16"/><path d="' + d + '" fill="none" stroke="rgb(var(--ca))" stroke-width="2" stroke-linejoin="round"/></svg>';
  }
  function rangePills() { return '<div class="t">' + ['1h', '24h', '7d', '30d'].map(function (r) { return '<button data-rg="' + r + '" class="' + (range === r ? 'on' : '') + '">' + ({ '1h': 'Last hour', '24h': 'Today', '7d': '7 days', '30d': '30 days' })[r] + '</button>' }).join('') + '</div>' }
  function wireRange(v, again) { v.querySelectorAll('[data-rg]').forEach(function (b) { b.onclick = function () { range = b.getAttribute('data-rg'); again() } }) }
  function live(v, draw) { stop(); draw(); timer = setInterval(function () { if (!D.hidden) draw(true) }, 20000) }

  /* ---- Overview ---- */
  ADM.overview = function (v) {
    live(v, function draw(quiet) {
      A.api('GET', '/v1/admin/stats?range=' + range).then(function (r) {
        if (!r.ok) { v.innerHTML = '<p class="bad">Could not load the numbers.</p>'; return }
        var s = r.data, t = s.traffic, c = s.counts, p = s.pending, k = function (n, l, sub) { return '<div class="k"><b>' + n + '</b><span>' + l + '</span>' + (sub ? '<small>' + sub + '</small>' : '') + '</div>' };
        var att = [['in_review', p.adsInReview, 'Ads waiting for a decision'], ['paused', p.adsPaused, 'Ads reported or paused'], ['biz', p.businessesUnverified, 'Businesses not yet verified'], ['people:dispute', p.disputesOpen, 'Open disputes'], ['people:presenter', p.presentersPending, 'Ground Ambassadors waiting to be approved']];
        var n = att.reduce(function (a, x) { return a + x[1] }, 0);
        v.innerHTML = rangePills() + '<div class="kg">' + k(fmt(t.active), 'Online now', 'last 5 minutes') + k(fmt(t.visitors), 'Visitors', 'different devices') + k(fmt(t.hits), 'Page views', '') + k(fmt(c.biz.live), 'Businesses live', fmt(c.biz.verified) + ' verified') + k(fmt(c.users), 'Signed-in people', '') + k(fmt(c.ads.active || 0), 'Ads running', '') + '</div>'
          + '<h2>Page views, last hour</h2><div class="c">' + spark(t.series, s.now) + '</div>'
          + '<h2>Needs you' + (n ? ' (' + n + ')' : '') + '</h2>' + (n ? att.filter(function (x) { return x[1] }).map(function (x) { return '<button class="row" data-j="' + x[0] + '"><span>' + esc(x[2]) + '</span><b>' + x[1] + '</b></button>' }).join('') : '<div class="c">Nothing is waiting for you.</div>')
          + '<h2>People</h2><div class="kg">' + k(fmt(s.people.presentersActive), 'Ground Ambassadors active', '') + k(fmt(s.people.partnersActive), 'Partners active', '') + '</div>'
          + '<h2>Businesses by category group</h2><div class="c">' + bars(Object.keys(c.biz.byHub).map(function (h) { return { v: h, c: c.biz.byHub[h] } }).sort(function (a, b) { return b.c - a.c })) + '</div>'
          + '<p style="margin-top:14px">Updates every 20 seconds. Visits are kept for ' + s.retentionDays + ' days.</p>';
        wireRange(v, function () { draw() }); v.querySelectorAll('[data-j]').forEach(function (b) { b.onclick = function () { jump(b.getAttribute('data-j')) } });
      });
    });
  };

  /* ---- Visitors ---- */
  var visitorsOld = function (v) {
    live(v, function draw() {
      A.api('GET', '/v1/admin/stats?range=' + range).then(function (r) {
        if (!r.ok) { v.innerHTML = '<p class="bad">Could not load visits.</p>'; return }
        var s = r.data, t = s.traffic, blocked = {}; s.blocked.forEach(function (b) { blocked[b.ip] = 1 });
        v.innerHTML = rangePills()
          + '<h2>Most active addresses</h2><p>The addresses that are using WANO the most. Block one that looks like a scraper or an attack.</p>' + (t.ips.length ? t.ips.map(function (x) { return '<div class="c"><b>' + esc(x.ip) + '</b> · ' + fmt(x.c) + ' views<small>' + esc(place(x.cc, x.city)) + (x.asn ? ' · ' + esc(x.asn) : '') + ' · ' + ago(x.last) + '</small><div class="r" style="margin-top:8px"><button class="b" data-bl="' + esc(x.ip) + '"' + (blocked[x.ip] ? ' disabled' : '') + '>' + (blocked[x.ip] ? 'Blocked' : 'Block this address') + '</button></div></div>' }).join('') : '<p>No visits in this period.</p>')
          + '<h2>Where from</h2><div class="c">' + bars(t.countries, function (cc) { return place(cc, '') }) + '</div><div class="c">' + bars(t.cities) + '</div>'
          + '<h2>Devices</h2><div class="c">' + bars(t.devices) + '</div><h2>Browsers</h2><div class="c">' + bars(t.browsers) + '</div><h2>Systems</h2><div class="c">' + bars(t.systems) + '</div>'
          + '<h2>Came from</h2><div class="c">' + bars(t.refs) + '</div><h2>Busiest pages</h2><div class="c">' + bars(t.paths) + '</div>'
          + '<h2>Latest visits</h2>' + t.recent.map(function (x) { return '<div class="c"><b>' + esc(x.path || '/') + '</b><small>' + ago(x.t) + ' · ' + esc(x.dev) + ' · ' + esc(x.br) + ' on ' + esc(x.os) + '</small><small>' + esc(place(x.cc, x.city)) + ' · ' + esc(x.ip) + (x.ref ? ' · from ' + esc(x.ref) : '') + '</small></div>' }).join('');
        wireRange(v, function () { draw() });
        v.querySelectorAll('[data-bl]').forEach(function (b) {
          b.onclick = function () { b.disabled = true; var l = s.blocked.concat([{ ip: b.getAttribute('data-bl'), note: 'Blocked from the visitors list', t: Date.now() }]); A.api('PUT', '/v1/admin/blocked', { ips: l }).then(function () { draw() }) };
        });
      });
    });
  };


  /* ---- Visitors: who came, what they did, from where, exact point, device, VPN or not (CnB, Dec 1) ---- */
  var LOCN = { exact: 'Located: exact', approx: 'Located: approx', denied: 'Location refused', none: 'No location result', unsupported: 'Phone cannot share location' }, FROMN = { ug: 'Uganda network', vpn_ug: 'Likely Uganda, hidden by VPN', vpn: 'Outside Uganda, using VPN or data centre', out: 'Outside Uganda' };
  var vqDays = 7, vqText = '', vqVpn = false;
  function kv(a, b) { return b == null || b === '' ? '' : '<div class="r2"><small>' + a + '</small> ' + esc(String(b)) + '</div>' }
  function when(t) { var d = new Date(t + 3 * 36e5); return d.toISOString().slice(5, 10) + ' ' + d.toISOString().slice(11, 16) }
  ADM.visitors = function (v) {
    stop(); v.innerHTML = '<div id="vzTop"></div><div id="vzOld"></div>';
    var top = $('vzTop');
    function draw() {
      A.api('GET', '/v1/admin/visitors?days=' + vqDays + '&q=' + encodeURIComponent(vqText) + '&vpn=' + (vqVpn ? 1 : 0)).then(function (r) {
        if (!r.ok) { top.innerHTML = '<p class="bad">Could not load the visitor log.</p>'; return }
        var d = r.data, cnt = function (o, N) { return Object.keys(o).sort(function (a, b) { return o[b] - o[a] }).map(function (k) { return '<div class="row"><span>' + esc(N[k] || k) + '</span><b>' + o[k] + '</b></div>' }).join('') || '<div class="c">None yet.</div>' };
        top.innerHTML = '<p>Every visit in the last ' + d.days + ' days, newest first. Times are East Africa time. Tap a visitor to see everything about that visit.</p>'
          + '<div class="t">' + [1, 7, 30].map(function (n) { return '<button data-vd="' + n + '" class="' + (vqDays === n ? 'on' : '') + '">' + (n === 1 ? 'Today' : n + ' days') + '</button>' }).join('') + '</div>'
          + '<div class="c"><table style="width:100%;font-size:13px"><tr><th align="left">Day</th><th>Visits</th><th>Located</th><th>Signed in</th><th>VPN</th></tr>' + d.byDay.map(function (x) { return '<tr><td>' + x.day + '</td><td align="center">' + x.visits + '</td><td align="center">' + x.located + '</td><td align="center">' + x.signed + '</td><td align="center">' + x.vpn + '</td></tr>' }).join('') + '</table></div>'
          + '<h2>Where they came from</h2>' + cnt(d.from, FROMN) + '<h2>Location result</h2>' + cnt(d.loc, LOCN)
          + '<h2>Networks and carriers</h2>' + (d.carriers.length ? d.carriers.map(function (c) { return '<div class="row"><span>' + esc(c[0]) + '</span><b>' + c[1] + '</b></div>' }).join('') : '<div class="c">None yet.</div>')
          + '<div class="c"><input id="vqT" placeholder="Find by IP, visitor id, village or network" value="' + esc(vqText) + '"><label style="display:block;margin:8px 0"><input type="checkbox" id="vqV"' + (vqVpn ? ' checked' : '') + '> VPN visitors only</label><button id="vqF">Find</button></div>'
          + '<h2>Visitors (' + d.rows.length + (d.total > d.rows.length ? ' of ' + d.total : '') + ')</h2>'
          + d.rows.map(function (x) {
            return '<details class="c" data-vid="' + esc(x.vid) + '"><summary><b>' + when(x.t) + '</b> · ' + esc(x.village || x.city || x.cc || '?') + ' · ' + esc(x.dev) + ' · ' + esc(x.br) + '<br><small>' + esc(LOCN[x.loc] || x.loc) + ' · ' + esc(FROMN[x.where] || x.where) + (x.signed ? ' · signed in' : '') + '</small></summary>'
              + kv('Visit', when(x.t) + ' to ' + when(x.t2 || x.t)) + kv('Village', x.village) + kv('District', x.district)
              + (x.lat != null ? '<div class="r2"><small>GPS point</small> ' + (+x.lat).toFixed(5) + ', ' + (+x.lng).toFixed(5) + (x.acc != null ? ' (within ' + Math.round(x.acc) + ' m)' : '') + ' <a href="https://www.google.com/maps?q=' + x.lat + ',' + x.lng + '" target="_blank" rel="noopener">open map</a></div>' : '')
              + kv('Network point (rough)', x.ilat != null ? (+x.ilat).toFixed(3) + ', ' + (+x.ilng).toFixed(3) : '') + kv('IP address', x.ip) + kv('Network', x.asn) + kv('Network place', [x.city, x.region, x.cc].filter(Boolean).join(', ')) + kv('Data centre', x.colo)
              + kv('VPN check', x.vpn || 'nothing suspicious') + kv('Device', x.dev + ' · ' + x.os) + kv('Browser', x.br) + kv('Screen', x.scr) + kv('Memory (GB)', x.mem) + kv('Processor cores', x.cores) + kv('Touch points', x.touch) + kv('Connection', x.conn)
              + kv('Phone clock zone', x.tz) + kv('Language', x.lang) + kv('Came from', x.ref || 'direct') + kv('First page', x.path) + kv('Visitor id', x.vid) + kv('Full agent', x.ua) + '<div class="r" style="margin:8px 0"><button class="b" data-bip="' + esc(x.ip) + '">Block this IP</button> <button class="b" data-bas="' + esc(x.asn) + '">Block this network</button></div><div class="trail"><small>Opening the pages this visitor viewed...</small></div></details>' }).join('')
          + (d.rows.length ? '' : '<div class="c">No visits match.</div>');
        top.querySelectorAll('[data-vd]').forEach(function (b) { b.onclick = function () { vqDays = +b.getAttribute('data-vd'); draw() } });
        top.querySelectorAll('[data-bip]').forEach(function (b) { b.onclick = function () { A.api('GET', '/v1/admin/blocked').then(function (g) { var L = ((g.data || {}).ips || []).concat([{ ip: b.getAttribute('data-bip'), note: 'Blocked from the visitor log', t: Date.now() }]); A.api('PUT', '/v1/admin/blocked', { ips: L }).then(function (x) { b.textContent = x.ok ? 'IP blocked' : 'Not blocked' }) }) } });
        top.querySelectorAll('[data-bas]').forEach(function (b) { b.onclick = function () { var n = b.getAttribute('data-bas'); if (!n) return; if (!W.confirm('Refuse everything from the network "' + n + '"? Real people on that network lose access too.')) return; A.api('GET', '/v1/admin/shield').then(function (g) { var C = g.data || {}; A.api('PUT', '/v1/admin/shield', { botUa: C.botUa !== false, countries: C.countries || [], asns: (C.asns || []).concat([n]) }).then(function (x) { b.textContent = x.ok ? 'Network blocked' : 'Not blocked' }) }) } });
        $('vqF').onclick = function () { vqText = $('vqT').value.trim(); vqVpn = $('vqV').checked; draw() };
        top.querySelectorAll('details').forEach(function (el) { var done = 0; el.addEventListener('toggle', function () { if (!el.open || done) return; done = 1; A.api('GET', '/v1/admin/visitors?vid=' + encodeURIComponent(el.getAttribute('data-vid'))).then(function (q) { var T = (q.data || {}).trail || []; el.querySelector('.trail').innerHTML = '<h2 style="font-size:14px">What they did</h2>' + (T.length ? T.map(function (h) { return '<div class="r2"><small>' + when(h.t) + '</small> ' + esc(h.path || '/') + '</div>' }).join('') : '<small>No page views kept for this visitor.</small>') }) }) });
      });
    }
    draw(); visitorsOld($('vzOld'));
  };

  /* ---- Security: the block list ---- */
  var securityOld = function (v) {
    stop();
    A.api('GET', '/v1/admin/blocked').then(function (r) {
      var L = (r.data || {}).ips || [];
      v.innerHTML = '<p>An address on this list gets nothing from WANO. You can never lock yourself out of this admin page.</p><div class="c"><input id="bi" placeholder="Address, like 41.210.150.20"><input id="bn" placeholder="Why (for your own record)"><button class="b p" id="ba">Block</button><p id="m" style="margin-top:8px"></p></div><h2>Blocked (' + L.length + ')</h2>'
        + (L.length ? L.map(function (b, i) { return '<div class="c"><b>' + esc(b.ip) + '</b><small>' + esc(b.note || '') + ' · ' + ago(b.t) + '</small><div class="r" style="margin-top:8px"><button class="b" data-un="' + i + '">Unblock</button></div></div>' }).join('') : '<p>No one is blocked.</p>');
      $('ba').onclick = function () { var ip = $('bi').value.trim(); if (!ip) return; A.api('PUT', '/v1/admin/blocked', { ips: L.concat([{ ip: ip, note: $('bn').value.trim(), t: Date.now() }]) }).then(function (x) { x.ok ? ADM.security(v) : $('m').textContent = 'That does not look like an address.' }) };
      v.querySelectorAll('[data-un]').forEach(function (b) { b.onclick = function () { L.splice(+b.getAttribute('data-un'), 1); A.api('PUT', '/v1/admin/blocked', { ips: L }).then(function () { ADM.security(v) }) } });
    });
  };

  /* ---- Ticker (the announcements strip on the main landing) ---- */
  ADM.security = function (v) {
    v.innerHTML = '<div id="shS"></div><div id="shO"></div>'; securityOld($('shO'));
    A.api('GET', '/v1/admin/shield').then(function (r) {
      var C = r.data || { countries: [], asns: [], botUa: true }, el = $('shS');
      el.innerHTML = '<h2>Shield against scrapers and attacks</h2><p>Known scraper programs are always refused when this is on. Add countries (two letters, like CN, RU) and network names (like M247, Alibaba) that should get nothing from WANO. Uganda can never be listed, and this admin page is never blocked. Changes apply within a minute.</p>'
        + '<div class="c"><label style="display:block;margin-bottom:8px"><input type="checkbox" id="shB"' + (C.botUa ? ' checked' : '') + '> Refuse known scraper programs</label><label class="fl"><span>Countries to refuse, separated by commas</span><input id="shC" value="' + esc((C.countries || []).join(', ')) + '"></label><label class="fl"><span>Network names to refuse, separated by commas</span><input id="shN" value="' + esc((C.asns || []).join(', ')) + '"></label><button id="shS2">Save shield</button> <small id="shM"></small></div>';
      $('shS2').onclick = function () { var sp = function (x) { return $(x).value.split(',').map(function (t) { return t.trim() }).filter(Boolean) }; A.api('PUT', '/v1/admin/shield', { botUa: $('shB').checked, countries: sp('shC'), asns: sp('shN') }).then(function (x) { $('shM').textContent = x.ok ? 'Saved. Applies within a minute.' : (x.data && x.data.error === 'cannot_block_uganda' ? 'Uganda cannot be blocked.' : 'Not saved.') }) };
    });
  };

  ADM.ticker = function (v) {
    stop();
    A.api('GET', '/v1/admin/ticker').then(function (r) {
      var L = (r.data || {}).items || [], K = (r.data || {}).kinds || [];
      function draw() {
        v.innerHTML = '<p>The strip of live lines under the main billboard. When this list has items, people see these instead of the sample lines. Each line shows for a few seconds.</p>'
          + L.map(function (x, i) { return '<div class="c"><select data-i="' + i + '" data-f="kind">' + K.map(function (k) { return '<option' + (x.kind === k ? ' selected' : '') + '>' + k + '</option>' }).join('') + '</select><input data-i="' + i + '" data-f="text" maxlength="120" placeholder="One short line" value="' + esc(x.text) + '"><label style="opacity:.7;font-size:13px">Stops showing on <input type="date" data-i="' + i + '" data-f="until" value="' + (x.until ? new Date(x.until).toISOString().slice(0, 10) : '') + '"></label><button class="b" data-del="' + i + '">Remove</button></div>' }).join('')
          + '<div class="r"><button class="b" id="ad">Add a line</button><button class="b p" id="sv">Save</button></div><p id="m" style="margin-top:8px"></p>';
        v.querySelectorAll('[data-f]').forEach(function (e) { e.oninput = e.onchange = function () { var o = L[+e.getAttribute('data-i')], f = e.getAttribute('data-f'); o[f] = f === 'until' ? (e.value ? new Date(e.value + 'T23:59:59').getTime() : 0) : e.value } });
        v.querySelectorAll('[data-del]').forEach(function (b) { b.onclick = function () { L.splice(+b.getAttribute('data-del'), 1); draw() } });
        $('ad').onclick = function () { L.push({ kind: K[0], text: '', until: 0 }); draw() };
        $('sv').onclick = function () { A.api('PUT', '/v1/admin/ticker', { items: L }).then(function (x) { $('m').textContent = x.ok ? 'Saved. It shows within a minute.' : 'Not saved: every line needs a kind and at least 4 letters.' }) };
      }
      draw();
    });
  };

  /* ---- WANO slides, with images ---- */
  ADM.house = function (v) {
    stop();
    Promise.all([A.api('GET', '/v1/admin/house'), fetch('hubs.json').then(function (x) { return x.json() }).catch(function () { return [] })]).then(function (rr) {
      var r = rr[0], HUBS = rr[1] || [];
      var L = r.data.slides || [], TONES = ['mint', 'coral', 'gold', 'sky', 'rose', 'violet', 'sand'];
      // how the photo will sit, drawn at the real shape of the slide it is for. The main billboard runs underneath the header and search bar,
      // so its top third cannot be seen: the photo is laid out below that band and the band is shown here.
      function look(s) {
        var u = esc(mediaUrl(s.img)), wash = 'linear-gradient(180deg,rgba(0,0,0,0) 0%,rgba(0,0,0,0) 45%,rgba(0,0,0,.62) 100%)';
        if (s.fit === 'whole') return wash + ',url(' + u + ') center/contain no-repeat';
        return wash + ',url(' + u + ') ' + (s.fx == null ? 50 : s.fx) + '% ' + (s.fy == null ? 50 : s.fy) + '%/cover no-repeat'
      }
      function tone(s) {
        var C = { mint: ['#0f6f66', '#2dd6c1'], coral: ['#9a3b2b', '#ff7a59'], gold: ['#7a5a12', '#f0c860'], sky: ['#1d4f8a', '#5fb0ff'], rose: ['#8a2a55', '#ff7acb'], violet: ['#4b3a99', '#9a8cff'], sand: ['#6b5a3e', '#d9c7a0'] }[s.tone] || ['#0f6f66', '#2dd6c1'];
        return 'linear-gradient(150deg,' + C[0] + ',' + C[1] + ')'
      }
      function frame(s, i) {
        var whole = s.fit === 'whole', ar = s.placement === 'cat' ? '9/8' : '1/1', tp = 0;
        return '<div class="fr" data-fr="' + i + '" style="position:relative;width:min(100%,260px);aspect-ratio:' + ar + ';border-radius:18px;overflow:hidden;margin:0 auto 10px;background:' + tone(s) + ';touch-action:manipulation;cursor:' + (whole ? 'default' : 'crosshair') + '">'
          + '<div class="ph" style="position:absolute;left:0;right:0;bottom:0;top:' + tp + '%;background:' + look(s) + '">'
          + (whole ? '' : '<i style="position:absolute;left:' + (s.fx == null ? 50 : s.fx) + '%;top:' + (s.fy == null ? 50 : s.fy) + '%;width:26px;height:26px;margin:-13px 0 0 -13px;border-radius:50%;background:rgba(255,255,255,.28);box-shadow:0 0 0 2px #fff;pointer-events:none"></i>') + '</div>'
          + (tp ? '<div style="position:absolute;left:0;right:0;top:0;height:' + tp + '%;background:rgba(0,0,0,.55);color:#fff;font-size:11px;display:grid;place-items:center;pointer-events:none">Under the header, not shown</div>' : '') + '</div>'
          + '<div class="r"><button class="b' + (whole ? '' : ' p') + '" data-fit="' + i + '" data-v="fill">Fill the slide</button><button class="b' + (whole ? ' p' : '') + '" data-fit="' + i + '" data-v="whole">Show the whole photo</button></div>'
          + '<p style="margin:6px 0 10px;font-size:13px;opacity:.75">' + (whole ? 'The entire photo is shown, with the slide colour around it. Nothing is cut off.' : 'Tap the photo on the faces or the part that must stay in view. That point stays on screen when the photo is cropped.') + '</p>'
      }
      function pk(i, k, ph, opts, cur) { var has = !cur || opts.some(function (o) { return o[0] === cur }); return '<select data-i="' + i + '" data-f="' + k + '"><option value="">' + ph + '</option>' + opts.map(function (o) { return '<option value="' + esc(o[0]) + '"' + (o[0] === cur ? ' selected' : '') + '>' + esc(o[1]) + '</option>' }).join('') + (has ? '' : '<option value="' + esc(cur) + '" selected>' + esc(cur) + '</option>') + '</select>' }
      function draw() {
        v.innerHTML = '<p>WANO\'s own slides. They show on the main billboard or a category billboard, never on a business\'s own. A photo fills the slide; the words sit on top of it.</p>'
          + L.map(function (s, i) {
            var f = function (k, ph) { return '<input data-i="' + i + '" data-f="' + k + '" placeholder="' + ph + '" value="' + esc(s[k]) + '">' };
            return '<div class="c">' + (s.img ? frame(s, i) : '') + '<div class="r"><button class="b" data-up="' + i + '">' + (s.img ? 'Change photo' : 'Add photo') + '</button>' + (s.img ? '<button class="b" data-rm="' + i + '">Remove photo</button>' : '') + '</div><p class="up" data-e="' + i + '"></p>'
              + '<select data-i="' + i + '" data-f="placement"><option value="home"' + (s.placement === 'home' ? ' selected' : '') + '>Main billboard</option><option value="cat"' + (s.placement === 'cat' ? ' selected' : '') + '>Category billboard</option></select>'
              + pk(i, 'hub', 'Shows on: one whole group, or a single category (for a category the photo becomes the picture behind its top banner)', HUBS.reduce(function (a, h) { a.push([h.id, h.name + ' (all categories)']); (h.cats || []).forEach(function (c) { a.push([c.id, '   ' + h.name + ' > ' + c.name]) }); return a }, []), s.hub) + f('headline', s.img ? 'Headline (optional with a photo)' : 'Headline') + f('line', 'Line (optional)') + f('cta', 'Button words (optional)') + pk(i, 'route', 'Button opens: nothing', [].concat.apply([], HUBS.map(function (h) { return (h.cats || []).map(function (c) { return ['#/' + c.id, h.name + ' · ' + c.name] }) })), s.route)
              + '<select data-i="' + i + '" data-f="tone">' + TONES.map(function (t) { return '<option' + (s.tone === t ? ' selected' : '') + '>' + t + '</option>' }).join('') + '</select><button class="b" data-del="' + i + '">Remove slide</button></div>';
          }).join('')
          + '<div class="r"><button class="b" id="ad">Add slide</button><button class="b p" id="sv">Save</button></div><p id="m" style="margin-top:8px"></p>';
        v.querySelectorAll('[data-f]').forEach(function (e) { e.oninput = e.onchange = function () { var k = e.getAttribute('data-f'); L[+e.getAttribute('data-i')][k] = e.value; if (k === 'tone' || k === 'placement') draw() } });
        v.querySelectorAll('[data-del]').forEach(function (b) { b.onclick = function () { L.splice(+b.getAttribute('data-del'), 1); draw() } });
        v.querySelectorAll('.fr').forEach(function (f) { f.onclick = function (e) { var i = +f.getAttribute('data-fr'); if (L[i].fit === 'whole') return; var ph = f.querySelector('.ph'), r = ph.getBoundingClientRect(); L[i].fx = Math.max(0, Math.min(100, Math.round((e.clientX - r.left) / r.width * 100))); L[i].fy = Math.max(0, Math.min(100, Math.round((e.clientY - r.top) / r.height * 100))); ph.style.background = look(L[i]); var d = ph.querySelector('i'); if (d) { d.style.left = L[i].fx + '%'; d.style.top = L[i].fy + '%' } } });
        v.querySelectorAll('[data-fit]').forEach(function (b) { b.onclick = function () { L[+b.getAttribute('data-fit')].fit = b.getAttribute('data-v'); draw() } });
        v.querySelectorAll('[data-rm]').forEach(function (b) { b.onclick = function () { L[+b.getAttribute('data-rm')].img = ''; draw() } });
        v.querySelectorAll('[data-up]').forEach(function (b) { b.onclick = function () { var i = +b.getAttribute('data-up'), e = v.querySelector('[data-e="' + i + '"]'); e.textContent = 'Uploading...'; pickImage().then(function (ref) { L[i].img = ref; draw() }, function (x) { e.textContent = upErr(x) }) } });
        $('ad').onclick = function () { L.push({ placement: 'home', hub: '', headline: '', line: '', cta: '', route: '', tone: 'mint', img: '', fit: 'fill', fx: 50, fy: 50 }); draw() };
        $('sv').onclick = function () {
          for (var n = 0; n < L.length; n++) { var s = L[n], h = String(s.headline || '').trim(); if (!s.img && h.length < 2) return $('m').textContent = 'Slide ' + (n + 1) + ' needs a headline of at least 2 letters, or add a photo.'; if (h.length > 70) return $('m').textContent = 'Slide ' + (n + 1) + ': the headline is over 70 letters.' }
          $('m').textContent = 'Saving…'; A.api('PUT', '/v1/admin/house', { slides: L }).then(function (x) { var E = { bad_image: 'A photo could not be used. Remove it and add it again.', bad_video: 'A video link could not be used.', bad_slide: 'A slide has something the server could not accept. Check the headline length and the two pickers.', rate_limited: 'Too many tries. Wait a minute.' }; $('m').textContent = x.ok ? 'Saved. Shows within a minute.' : (E[(x.data || {}).error] || 'Not saved (' + ((x.data || {}).error || 'no connection') + ').') }) };
      }
      draw();
    });
  };

  /* ---- Businesses: add (with photos and a video link), verify, suspend ---- */
  ADM.biz = function (v) {
    stop();
    return Promise.all([fetch('hubs.json').then(function (r) { return r.json() }), A.api('GET', '/v1/admin/businesses')]).then(function (x) {
      var H = x[0], L = (x[1].data || {}).businesses || [], hn = {}, cn = {}, photos = [];
      H.forEach(function (h) { hn[h.id] = h.name; h.cats.forEach(function (c) { cn[c.id] = c.name }) });
      var opts = function (a, f) { return a.map(f).join('') };
      v.innerHTML = '<h2>Add a business</h2><select id="fh">' + opts(H, function (h) { return '<option value="' + h.id + '">' + esc(h.name) + '</option>' }) + '</select><select id="fc"></select><select id="fr"></select><input id="fn" placeholder="Business name"><textarea id="fa" rows="3" placeholder="What it does, in a few lines"></textarea><div class="r"><input id="fl" placeholder="Area, like Ntinda"><input id="fp" placeholder="Phone, 07..."></div><input id="fo" placeholder="Opening hours"><div class="r"><input id="fy" placeholder="Latitude"><input id="fx" placeholder="Longitude"></div>'
        + '<h2>Photos and video</h2><div id="ph" class="ths"></div><button class="b" id="fu">Add a photo</button><p class="up" id="fe"></p><input id="fv" placeholder="Video link (YouTube), optional. Paste any YouTube link."><p>Photos swipe in the order you add them and the video comes last.</p>'
        + '<div class="r"><button class="b p" id="fs">Add business</button><button class="b" id="ff">Fill a sample</button></div><p id="m"></p><h2>All businesses (' + L.length + ')</h2><input id="bq" type="search" placeholder="Find by name, ID (B-...) or area" style="width:100%;margin:0 0 10px"><div id="bl"></div>';
      var fh = $('fh'), fc = $('fc'), fr = $('fr');
      function cats() { var h = H.filter(function (q) { return q.id === fh.value })[0]; fc.innerHTML = opts(h.cats, function (c) { return '<option value="' + c.id + '">' + esc(c.name) + '</option>' }); roles() }
      function roles() { var h = H.filter(function (q) { return q.id === fh.value })[0], c = h.cats.filter(function (q) { return q.id === fc.value })[0] || { roles: [] }; fr.innerHTML = '<option value="">Kind of business (optional)</option>' + opts(c.roles, function (r) { return '<option value="' + r[0] + '">' + esc(r[1]) + '</option>' }) }
      fh.onchange = cats; fc.onchange = roles; cats();
      function drawPh() { $('ph').innerHTML = photos.map(function (p, i) { return '<div class="th s" style="background-image:url(' + esc(mediaUrl(p)) + ')"><button data-x="' + i + '" aria-label="Remove photo">×</button></div>' }).join(''); $('ph').querySelectorAll('[data-x]').forEach(function (b) { b.onclick = function () { photos.splice(+b.getAttribute('data-x'), 1); drawPh() } }) }
      $('fu').onclick = function () { if (photos.length >= 30) { $('fe').textContent = 'Thirty photos is the limit.'; return } $('fe').textContent = 'Uploading...'; pickImage().then(function (ref) { photos.push(ref); $('fe').textContent = ''; drawPh() }, function (e) { $('fe').textContent = upErr(e) }) };
      function row(b) { return '<div class="c">' + ((b.media || [])[0] ? '<div class="th s" style="background-image:url(' + esc(mediaUrl(b.media[0])) + ')"></div>' : '') + '<b>' + esc(b.name) + '</b>' + (b.verified ? ' · verified' : '') + (b.status === 'suspended' ? ' · <span class="bad">suspended</span>' : '') + '<small>' + esc(hn[b.hub] || b.hub) + ' · ' + esc(cn[b.cat] || b.cat) + (b.area ? ' · ' + esc(b.area) : '') + '</small><small>' + esc(b.id) + ' · ' + (b.media || []).length + ' media</small><div class="r" style="margin-top:8px"><button class="b" data-v="' + b.id + '" data-on="' + (b.verified ? 0 : 1) + '">' + (b.verified ? 'Remove verification' : 'Verify') + '</button><button class="b" data-s="' + b.id + '" data-a="' + (b.status === 'suspended' ? 'restore' : 'suspend') + '">' + (b.status === 'suspended' ? 'Restore' : 'Suspend') + '</button></div></div>' }
      function drawBl() { var q = ($('bq').value || '').trim().toLowerCase(), F = q ? L.filter(function (b) { return (b.name + ' ' + b.id + ' ' + (b.area || '')).toLowerCase().indexOf(q) > -1 }) : L; $('bl').innerHTML = F.length ? F.map(row).join('') : '<p>' + (L.length ? 'Nothing matches that. The list shows the newest 200 businesses; if it was added long ago it may not be here.' : 'No businesses yet. Add one above.') + '</p>' }
      $('bq').oninput = drawBl; drawBl();
      var m = $('m');
      $('ff').onclick = function () { fh.value = 'H1'; cats(); var o = fc.options; for (var k = 0; k < o.length; k++) if (/construction/i.test(o[k].text)) fc.value = o[k].value; roles(); $('fn').value = 'Sample Hardware and Building Supplies'; $('fa').value = 'Cement, iron sheets, paint, tools and delivery within Kampala. Sample business for testing.'; $('fl').value = 'Ntinda'; $('fp').value = '0700000000'; $('fo').value = 'Mon to Sat, 8am to 6pm'; $('fy').value = '0.3476'; $('fx').value = '32.6168' };
      $('fs').onclick = function () {
        var g = function (i) { return $(i).value.trim() }, o = { hub: fh.value, cat: fc.value, role: fr.value, name: g('fn'), about: g('fa'), area: g('fl'), phone: g('fp'), hours: g('fo') };
        if (g('fy') && g('fx')) { o.lat = g('fy'); o.lng = g('fx') } o.media = photos.concat(g('fv') ? [g('fv')] : []);
        var E = { bad_name: 'Give it a name of at least 2 letters.', bad_phone: 'Phone must look like 0772123456.', bad_location: 'Location must be inside Uganda.', bad_media: 'Check the video link: paste a YouTube link.', one_video: 'Only one video per business.', rate_limited: 'Too many in one day. Try again later.', too_many: 'Five businesses per account is the limit.' };
        m.textContent = 'Adding...'; A.api('POST', '/v1/businesses', o).then(function (r) { if (r.ok) { var done = 'Added: ' + r.data.name + ' (' + r.data.id + '). It is live and shows as not yet verified.'; Promise.resolve(W.ADM_GO('biz')).then(function () { var q = $('m'); if (q) q.textContent = done }) } else m.textContent = E[(r.data || {}).error] || 'Could not add it. Check the fields and try again.' })
      };
      $('bl').onclick = function (e) { var b = e.target.closest('button'); if (!b) return; var id = b.getAttribute('data-v'), sid = b.getAttribute('data-s'); if (id) A.api('POST', '/v1/admin/biz/' + encodeURIComponent(id), { verified: b.getAttribute('data-on') === '1' }).then(function () { W.ADM_GO('biz') }); if (sid) A.api('POST', '/v1/admin/businesses/' + encodeURIComponent(sid), { action: b.getAttribute('data-a') }).then(function () { W.ADM_GO('biz') }) };
    });
  };


  /* ---- Business pictures: approve or turn down the hero pictures a business sends ---- */
  ADM.hero = function (v) {
    stop();
    return A.api('GET', '/v1/admin/hero').then(function (r) {
      var L = (r.data || {}).pending || [];
      v.innerHTML = '<h2>Held for a person to check (' + L.length + ')</h2>' + (L.length ? L.map(function (b) {
        return '<div class="c"><b>' + esc(b.name) + '</b> · ' + esc(b.id) + '<div class="ths">' + b.imgs.map(function (p) { return '<div class="th s" style="background-image:url(' + esc(mediaUrl(p)) + ')"></div>' }).join('') + '</div>'
          + '<input id="r-' + esc(b.id) + '" placeholder="If you turn them down, say why (the owner sees it)"><div class="r"><button class="b p" data-id="' + esc(b.id) + '" data-d="approve">Approve</button><button class="b" data-id="' + esc(b.id) + '" data-d="reject">Turn down</button></div></div>';
      }).join('') : '<p>Nothing held. Pictures go live by themselves when the owner uploads them. They land here when three people report them, or after you pull a business. Approve puts them back; Turn down keeps them off.</p>') + '<p id="m"></p>';
      v.onclick = function (e) { var b = e.target.closest('button[data-d]'); if (!b) return; var id = b.getAttribute('data-id'), why = ($('r-' + id) || {}).value || '';
        if (b.getAttribute('data-d') === 'reject' && !why.trim()) { $('m').textContent = 'Say why, so the owner can fix it.'; return }
        A.api('POST', '/v1/admin/hero/' + encodeURIComponent(id), { decision: b.getAttribute('data-d'), reason: why }).then(function (x) { if (x.ok) W.ADM_GO('hero'); else $('m').textContent = 'Not saved (' + ((x.data || {}).error || 'no connection') + ').' }) };
    });
  };

  /* ---- People: presenters, partners, disputes ---- */
  var PEOPLE = {
    presenter: { label: 'Ground Ambassadors', one: 'ambassador', note: 'Field pairs who cover a cluster of villages: onboarding businesses, residents and riders, and capturing local content.', fields: [['name', 'Full name'], ['phone', 'Phone'], ['email', 'Email'], ['district', 'District'], ['cluster', 'Cluster'], ['villages', 'Villages (separate with commas)'], ['share', 'Rent share, like 20%'], ['note', 'Notes']], title: 'name', sub: function (x) { return [x.district, x.cluster, (x.villages || []).join(', ')].filter(Boolean).join(' · ') } },
    partner: { label: 'Partners', one: 'partner', note: 'Companies and bodies WANO works with.', fields: [['name', 'Name'], ['type', 'Kind, like telecom, financier, supplier'], ['contact', 'Contact person'], ['phone', 'Phone'], ['email', 'Email'], ['terms', 'Terms in a few lines'], ['since', 'Since']], title: 'name', sub: function (x) { return [x.type, x.contact, x.phone].filter(Boolean).join(' · ') } },
    dispute: { label: 'Disputes', one: 'dispute', note: 'Problems people have raised, or you have opened yourself.', fields: [['subject', 'What happened'], ['parties', 'Who is involved'], ['ref', 'Order or listing number'], ['amount', 'Amount in UGX'], ['assignee', 'Handled by'], ['note', 'Notes']], title: 'subject', sub: function (x) { return [x.parties, x.ref, x.amount ? 'UGX ' + fmt(x.amount) : '', x.assignee ? 'with ' + x.assignee : ''].filter(Boolean).join(' · ') } },
  };
  var peopleKind = 'presenter';
  ADM.people = function (v, kind) {
    stop(); if (kind) peopleKind = kind; var P = PEOPLE[peopleKind];
    A.api('GET', '/v1/admin/reg/' + peopleKind).then(function (r) {
      var L = (r.data || {}).items || [], S = (r.data || {}).statuses || [], open = -1;
      v.innerHTML = '<div class="t">' + Object.keys(PEOPLE).map(function (k) { return '<button data-pk="' + k + '" class="' + (k === peopleKind ? 'on' : '') + '">' + PEOPLE[k].label + '</button>' }).join('') + '</div><p>' + P.note + '</p><button class="b p" id="pn">Add ' + P.one + '</button><div id="pf"></div><h2>' + P.label + ' (' + L.length + ')</h2>'
        + (L.length ? L.map(function (x, i) { return '<div class="c"><b>' + esc(x[P.title]) + '</b> · ' + esc(x.status) + '<small>' + esc(P.sub(x)) + '</small>' + (x.note ? '<small>' + esc(x.note) + '</small>' : '') + '<div class="r" style="margin-top:8px"><select data-st="' + i + '">' + S.map(function (s) { return '<option' + (x.status === s ? ' selected' : '') + '>' + s + '</option>' }).join('') + '</select><button class="b" data-ed="' + i + '">Edit</button><button class="b" data-rm="' + i + '">Delete</button></div></div>' }).join('') : '<p>None yet.</p>');
      v.querySelectorAll('[data-pk]').forEach(function (b) { b.onclick = function () { ADM.people(v, b.getAttribute('data-pk')) } });
      function form(x) {
        $('pf').innerHTML = '<div class="c">' + P.fields.map(function (f) { var val = x ? (Array.isArray(x[f[0]]) ? x[f[0]].join(', ') : (x[f[0]] == null ? '' : x[f[0]])) : ''; return f[0] === 'note' || f[0] === 'terms' ? '<textarea rows="2" data-k="' + f[0] + '" placeholder="' + f[1] + '">' + esc(val) + '</textarea>' : '<input data-k="' + f[0] + '" placeholder="' + f[1] + '" value="' + esc(val) + '">' }).join('') + '<select data-k="status">' + S.map(function (s) { return '<option' + ((x ? x.status : S[0]) === s ? ' selected' : '') + '>' + s + '</option>' }).join('') + '</select><button class="b p" id="ps">Save</button><p id="pm"></p></div>';
        $('ps').onclick = function () { var o = {}; $('pf').querySelectorAll('[data-k]').forEach(function (e) { o[e.getAttribute('data-k')] = e.value }); A.api(x ? 'PUT' : 'POST', '/v1/admin/reg/' + peopleKind + (x ? '/' + x.id : ''), o).then(function (res) { res.ok ? ADM.people(v) : $('pm').textContent = 'Not saved. Check the name and the amount.' }) };
      }
      $('pn').onclick = function () { form(null) };
      v.querySelectorAll('[data-ed]').forEach(function (b) { b.onclick = function () { form(L[+b.getAttribute('data-ed')]); $('pf').scrollIntoView({ block: 'center' }) } });
      v.querySelectorAll('[data-rm]').forEach(function (b) { b.onclick = function () { if (W.confirm('Delete this ' + P.one + '?')) A.api('DELETE', '/v1/admin/reg/' + peopleKind + '/' + L[+b.getAttribute('data-rm')].id).then(function () { ADM.people(v) }) } });
      v.querySelectorAll('[data-st]').forEach(function (s) { s.onchange = function () { A.api('PUT', '/v1/admin/reg/' + peopleKind + '/' + L[+s.getAttribute('data-st')].id, { status: s.value }).then(function () { ADM.people(v) }) } });
    });
  };

  /* ---- Documents: the licences, IDs and vehicle papers owners send. Approve, or reject with a preset reason; then verify the business. ---- */
  ADM.docs = function (v, st) {
    stop(); st = st || 'pending';
    A.api('GET', '/v1/admin/docs?status=' + st).then(function (r) {
      var L = (r.data || {}).docs || [], R = (r.data || {}).reasons || {};
      var by = {}; L.forEach(function (d) { (by[d.biz] = by[d.biz] || { name: d.name, hub: d.hub, cat: d.cat, id: d.biz, docs: [] }).docs.push(d) });
      var tabs = [['pending', 'Waiting'], ['approved', 'Approved'], ['rejected', 'Sent back']].map(function (x) { return '<button class="b' + (st === x[0] ? ' p' : '') + '" data-st="' + x[0] + '">' + x[1] + '</button>' }).join('');
      v.innerHTML = '<p>Documents owners have sent. Only you can open them, and every time you open one it is logged. Approve what is clear; send back what is not, with a reason from the list.</p><div class="r" style="margin-bottom:10px">' + tabs + '</div>'
        + (Object.keys(by).length ? Object.keys(by).map(function (k) {
          var g = by[k]; return '<div class="c"><b>' + esc(g.name) + '</b><small>' + esc(g.id) + ' · ' + esc(g.cat) + '</small>' + g.docs.map(function (d) {
            return '<div style="margin-top:10px;padding-top:10px;border-top:1px solid rgba(128,128,128,.15)"><b style="font-weight:500">' + esc(d.label) + '</b><small>' + ago(d.t) + (d.status === 'rejected' ? ' · ' + esc(d.reasonText) : '') + '</small><div class="r" style="margin-top:8px"><button class="b" data-v="' + d.id + '">Open</button>'
              + (d.status !== 'approved' ? '<button class="b p" data-ok="' + d.id + '">Approve</button>' : '') + (d.status !== 'rejected' ? '<select data-rs="' + d.id + '"><option value="">Send back because…</option>' + Object.keys(R).map(function (c) { return '<option value="' + c + '">' + esc(R[c]) + '</option>' }).join('') + '</select>' : '') + '</div></div>'
          }).join('') + (String(g.id).indexOf('DRV-') === 0 ? '<small style="margin-top:10px">After every document is approved, approve the driver under Riders.</small>' : '<div class="r" style="margin-top:12px"><button class="b" data-vb="' + g.id + '">Verify this business</button></div>') + '</div>'
        }).join('') : '<div class="c"><small>Nothing here.</small></div>') + '<p id="m"></p>';
      v.querySelectorAll('[data-st]').forEach(function (b) { b.onclick = function () { ADM.docs(v, b.getAttribute('data-st')) } });
      function say(t) { var e = $('m'); if (e) e.textContent = t }
      v.onclick = function (e) {
        var b = e.target.closest('button'); if (!b) return;
        if (b.hasAttribute('data-ok')) A.api('POST', '/v1/admin/docs/' + b.getAttribute('data-ok'), { status: 'approved' }).then(function () { ADM.docs(v, st) });
        else if (b.hasAttribute('data-vb')) A.api('POST', '/v1/admin/biz/' + encodeURIComponent(b.getAttribute('data-vb')), { verified: true }).then(function (x) { say(x.ok ? 'The business is now verified.' : 'Could not verify it.') });
        else if (b.hasAttribute('data-v')) view(b.getAttribute('data-v'), say);
      };
      v.onchange = function (e) { var sl = e.target; if (sl.hasAttribute('data-rs') && sl.value) A.api('POST', '/v1/admin/docs/' + sl.getAttribute('data-rs'), { status: 'rejected', reason: sl.value }).then(function () { ADM.docs(v, st) }) };
    });
  };
  function view(id, say) {
    say('Opening…');
    fetch(BASE() + '/v1/docs/' + id, { headers: { authorization: 'Bearer ' + A.token() } }).then(function (r) { if (!r.ok) throw 0; return r.blob() }).then(function (b) {
      say(''); var u = URL.createObjectURL(b), o = D.createElement('div'); o.style.cssText = 'position:fixed;inset:0;z-index:99;background:rgba(0,0,0,.92);display:flex;flex-direction:column;padding:12px';
      o.innerHTML = '<button style="align-self:flex-end;min-height:46px;border:0;border-radius:99px;padding:0 20px;font:inherit;background:#fff3;color:#fff">Close</button>' + (b.type === 'application/pdf' ? '<iframe src="' + u + '" style="flex:1;border:0;margin-top:10px;background:#fff"></iframe>' : '<img src="' + u + '" style="flex:1;min-height:0;object-fit:contain;margin-top:10px" alt="">');
      o.querySelector('button').onclick = function () { o.remove(); URL.revokeObjectURL(u) }; D.body.appendChild(o);
    }).catch(function () { say('That document could not be opened.') });
  }

  /* ---- Go fares: every price the Go screens and the trip engine use. Blank or out-of-range values fall back to the starting value. ---- */
  ADM.fares = function (v) {
    stop();
    A.api('GET', '/v1/go/fares').then(function (r) {
      var F = (r.data || {}).fares; if (!F) { v.innerHTML = '<p>Prices could not be loaded.</p>'; return }
      function row(label, path, val, step) { return '<label class="fl"><span>' + label + '</span><input type="number" inputmode="decimal" step="' + (step || 'any') + '" data-p="' + path + '" value="' + val + '"></label>' }
      var b = F.boda, c = F.cab, k = c.classes;
      v.innerHTML = '<p>Changes reach every phone within a minute. Fares are rounded to the nearest amount in the rounding box.</p>'
        + '<div class="c"><b>GoBoda</b>' + row('Under 1 km', 'boda.t1', b.t1) + row('1 to 2 km', 'boda.t2', b.t2) + row('Beyond 2 km, starting at', 'boda.base', b.base) + row('Then per extra km', 'boda.perKm', b.perKm) + '</div>'
        + '<div class="c"><b>GoCab</b>' + row('Under 1 km', 'cab.t1', c.t1) + row('1 to 2 km', 'cab.t2', c.t2) + row('Beyond 2 km, starting at', 'cab.base', c.base) + row('Then per extra km', 'cab.perKm', c.perKm)
        + row('Pearl (sedan) multiplier', 'cab.classes.std', k.std) + row('Rwenzori (SUV) multiplier', 'cab.classes.suv', k.suv) + row('Nile (7-seater) multiplier', 'cab.classes.van7', k.van7) + '</div>'
        + '<div class="c"><b>GoHitch</b>' + row('Lowest share of the hail fare', 'hitch.lo', F.hitch.lo) + row('Highest share of the hail fare', 'hitch.hi', F.hitch.hi) + '</div>'
        + '<div class="c"><b>GoRunners</b>' + row('Lowest price a runner may set, UGX', 'runner.minRate', F.runner.minRate) + row('Highest price a runner may set, UGX', 'runner.maxRate', F.runner.maxRate) + row('Area a runner covers, km', 'runner.radiusKm', F.runner.radiusKm) + row('Minutes a runner has to answer', 'runner.holdMin', F.runner.holdMin) + row('Longest queue job, hours', 'runner.maxHours', F.runner.maxHours) + row('Largest item budget, UGX', 'runner.maxBudget', F.runner.maxBudget) + '</div>'
        + '<div class="c"><b>Pay on delivery</b>' + row('On (1) or off (0)', 'runner.cod.on', F.runner.cod.on) + row('Completed jobs needed', 'runner.cod.minDone', F.runner.cod.minDone) + row('Small jobs allowed for new customers up to, UGX', 'runner.cod.newMax', F.runner.cod.newMax) + row('Never above, UGX', 'runner.cod.maxValue', F.runner.cod.maxValue) + row('Lowest customer rating, stars', 'runner.cod.minStars', F.runner.cod.minStars) + '</div>'
        + '<div class="c"><b>Customer standing: what a good record unlocks</b>' + row('Score for the Regular level (0-100)', 'perks.tiers.regular', F.perks.tiers.regular) + row('Score for the Trusted level', 'perks.tiers.trusted', F.perks.tiers.trusted) + row('Score for the VIP level', 'perks.tiers.vip', F.perks.tiers.vip) + row('Completed jobs needed for Regular', 'perks.regularMinDone', F.perks.regularMinDone) + row('Completed jobs needed for Trusted', 'perks.trustedMinDone', F.perks.trustedMinDone) + row('Completed jobs needed for VIP', 'perks.vipMinDone', F.perks.vipMinDone)
        + row('Pay on delivery up to, new customer, UGX', 'perks.cod.new', F.perks.cod.new) + row('Pay on delivery up to, Regular', 'perks.cod.regular', F.perks.cod.regular) + row('Pay on delivery up to, Trusted', 'perks.cod.trusted', F.perks.cod.trusted) + row('Pay on delivery up to, VIP', 'perks.cod.vip', F.perks.cod.vip)
        + row('A customer may go up to this many times their biggest paid job', 'perks.adapt', F.perks.adapt) + row('Pay-later credit, Trusted, UGX', 'perks.credit.trusted', F.perks.credit.trusted) + row('Pay-later credit, VIP, UGX', 'perks.credit.vip', F.perks.credit.vip)
        + row('Loyalty discount, Trusted, %', 'perks.discount.trusted', F.perks.discount.trusted) + row('Loyalty discount, VIP, %', 'perks.discount.vip', F.perks.discount.vip) + row('Days a missed payment holds limits back', 'perks.coolDays', F.perks.coolDays) + '</div>'
        + '<div class="c"><b>GoErrand</b>' + row('Errand fee, UGX', 'errand.fee', F.errand.fee) + row('Each extra shop, UGX', 'errand.shop', F.errand.shop) + row('Delivery within the free distance, UGX', 'errand.deliv', F.errand.deliv) + row('Free delivery distance, km', 'errand.freeKm', F.errand.freeKm) + row('Then per extra km, UGX', 'errand.perKm', F.errand.perKm) + row('Smallest budget, UGX', 'errand.minBudget', F.errand.minBudget) + row('Largest budget, UGX', 'errand.maxBudget', F.errand.maxBudget) + row('Minutes an errand waits for a runner', 'errand.holdMin', F.errand.holdMin) + '</div>'
        + '<div class="c"><b>Errands paid at the door</b>' + row('On (1) or off (0)', 'errand.advance.on', F.errand.advance.on) + row('Most shopping money WANO will advance per errand, UGX', 'errand.advance.maxBudget', F.errand.advance.maxBudget) + row('Most a runner may owe at once, UGX', 'errand.advance.runnerMax', F.errand.advance.runnerMax) + row('Hours a runner has to return it', 'errand.advance.dueHours', F.errand.advance.dueHours) + row('Rated jobs a runner needs first', 'errand.advance.minRunnerJobs', F.errand.advance.minRunnerJobs) + '</div>'
        + '<div class="c"><b>GoMaterials</b>' + row('Daily rent for a seller, UGX', 'materials.rentDay', F.materials.rentDay) + row('Newcomer discount on rent, %', 'materials.newcomerPct', F.materials.newcomerPct) + row('Days the newcomer discount lasts', 'materials.newcomerDays', F.materials.newcomerDays) + row('Pictures allowed per item', 'materials.photoMax', F.materials.photoMax) + row('Biggest picture, characters', 'materials.photoChars', F.materials.photoChars) + row('Seller papers required before approval: yes (1) or no (0)', 'materials.docsRequired', F.materials.docsRequired) + row('Most items in one order', 'materials.maxLines', F.materials.maxLines) + row('Lowest delivery distance a seller may set, km', 'materials.minKm', F.materials.minKm) + row('Highest delivery distance, km', 'materials.maxKm', F.materials.maxKm) + row('Distance offered to new sellers, km', 'materials.defaultKm', F.materials.defaultKm) + row('Most a buyer may offer under the list price, %', 'materials.offerPct', F.materials.offerPct) + row('Penalty for cancelling after the truck left, UGX', 'materials.cancelPenalty', F.materials.cancelPenalty) + row('Completed orders for the Verified Buyer badge', 'materials.verifiedAfter', F.materials.verifiedAfter) + row('Minutes a seller has to answer', 'materials.respondMin', F.materials.respondMin) + row('Minutes a buyer has to pay once agreed', 'materials.payMin', F.materials.payMin) + row('Hours before an undelivered order goes to staff', 'materials.outHours', F.materials.outHours) + row('Smallest order, UGX', 'materials.minOrder', F.materials.minOrder) + row('Largest order, UGX', 'materials.maxOrder', F.materials.maxOrder) + row('Highest price for one item, UGX', 'materials.maxItemPrice', F.materials.maxItemPrice) + row('Most items a seller may list', 'materials.maxItems', F.materials.maxItems) + row('Highest delivery starting charge, UGX', 'materials.delivMax.base', F.materials.delivMax.base) + row('Highest delivery charge per km, UGX', 'materials.delivMax.perKm', F.materials.delivMax.perKm)
        + row('Pay on delivery for materials: on (1) or off (0)', 'materials.cod.on', F.materials.cod.on) + row('Pay on delivery: times the customer\'s usual limit', 'materials.cod.mult', F.materials.cod.mult) + row('Pay on delivery: highest order, UGX', 'materials.cod.max', F.materials.cod.max) + row('Pay on delivery: completed orders needed first', 'materials.cod.minOrders', F.materials.cod.minOrders) + row('Materials on (1) or off (0)', 'materials.on', F.materials.on)
        + '<label class="fl"><span>Material categories (commas)</span><input data-p="materials.cats" value="' + esc((F.materials.cats || []).join(', ')) + '"></label></div>'
        + '<div class="c"><b>GoHeavy</b>' + row('On (1) or off (0)', 'heavy.on', F.heavy.on) + row('Daily rent for an operator, UGX', 'heavy.rentDay', F.heavy.rentDay) + row('Newcomer discount on rent, %', 'heavy.newcomerPct', F.heavy.newcomerPct) + row('Days the newcomer discount lasts', 'heavy.newcomerDays', F.heavy.newcomerDays) + row('Operator papers required before approval: yes (1) or no (0)', 'heavy.docsRequired', F.heavy.docsRequired)
        + ['pickup', 'van', 'canter'].map(function (k) { var c = F.heavy.classes[k]; return row(c.n + ': starting charge, UGX', 'heavy.classes.' + k + '.base', c.base) + row(c.n + ': per km, UGX', 'heavy.classes.' + k + '.perKm', c.perKm) + row(c.n + ': tonnes carried', 'heavy.classes.' + k + '.tonnes', c.tonnes) }).join('')
        + row('Fee per helper, UGX', 'heavy.helperFee', F.heavy.helperFee) + row('Most helpers', 'heavy.maxHelpers', F.heavy.maxHelpers) + row('Most drop-offs in one job', 'heavy.maxDrops', F.heavy.maxDrops) + row('Lowest price a customer may offer, % of guide', 'heavy.offerMinPct', F.heavy.offerMinPct) + row('Highest price a customer may offer, % of guide', 'heavy.offerMaxPct', F.heavy.offerMaxPct) + row('Lowest bid, % of guide', 'heavy.bidMinPct', F.heavy.bidMinPct) + row('Highest bid, % of guide', 'heavy.bidMaxPct', F.heavy.bidMaxPct)
        + row('Smallest job, UGX', 'heavy.minJob', F.heavy.minJob) + row('Largest job, UGX', 'heavy.maxJob', F.heavy.maxJob) + row('Minutes a job stays open for operators', 'heavy.openMin', F.heavy.openMin) + row('Minutes a customer has to pay once an operator is chosen', 'heavy.payMin', F.heavy.payMin) + row('Hours before an undelivered job goes to staff', 'heavy.outHours', F.heavy.outHours) + row('Most bids on one job', 'heavy.maxBids', F.heavy.maxBids) + row('Most operators told about a job', 'heavy.maxPing', F.heavy.maxPing) + row('Furthest ahead a job can be booked, days', 'heavy.whenMaxDays', F.heavy.whenMaxDays)
        + row('Penalty for cancelling with the truck at the pickup, UGX', 'heavy.cancelPenalty', F.heavy.cancelPenalty) + row('Operator pickup distance: lowest, km', 'heavy.minKm', F.heavy.minKm) + row('highest, km', 'heavy.maxKm', F.heavy.maxKm) + row('offered to new operators, km', 'heavy.defaultKm', F.heavy.defaultKm) + row('Pictures per job', 'heavy.photoMax', F.heavy.photoMax) + row('Biggest picture, characters', 'heavy.photoChars', F.heavy.photoChars)
        + row('Pay on delivery for heavy jobs: on (1) or off (0)', 'heavy.cod.on', F.heavy.cod.on) + row('Pay on delivery: times the customer\'s limit', 'heavy.cod.mult', F.heavy.cod.mult) + row('Pay on delivery: highest job, UGX', 'heavy.cod.max', F.heavy.cod.max) + row('Heavy jobs finished before pay on delivery opens', 'heavy.cod.minOrders', F.heavy.cod.minOrders)
        + row('Goods cover: on (1) or off (0)', 'heavy.cover.on', F.heavy.cover.on) + row('Cover price, % of the goods value', 'heavy.cover.pct', F.heavy.cover.pct) + row('Cheapest cover, UGX', 'heavy.cover.min', F.heavy.cover.min) + row('Highest goods value covered, UGX', 'heavy.cover.maxValue', F.heavy.cover.maxValue) + row('Hours after delivery a claim can be made', 'heavy.cover.claimHours', F.heavy.cover.claimHours) + row('Cover partner collection number (premiums are passed on here)', 'heavy.cover.account', F.heavy.cover.account)
        + row('Texts to receivers: on (1) or off (0)', 'heavy.smsOn', F.heavy.smsOn) + row('Put drop-offs in the shortest order: on (1) or off (0)', 'heavy.optimise', F.heavy.optimise) + row('Days before an unpaid penalty is marked against the customer', 'heavy.penDays', F.heavy.penDays)
        + row('Cold-chain jobs: on (1) or off (0)', 'heavy.reefer.on', F.heavy.reefer.on) + row('Temperature breaches forgiven before cold-chain jobs are switched off', 'heavy.reefer.warnings', F.heavy.reefer.warnings)
        + '<label class="fl"><span>What can be moved (commas)</span><input data-p="heavy.what" value="' + esc((F.heavy.what || []).join(', ')) + '"></label></div>'
        + '<div class="c"><b>Pay later and cashback (WANO\'s own money)</b>' + row('Pay later: on (1) or off (0)', 'credit.on', +F.credit.on) + row('Months on WANO before pay later opens', 'credit.minMonths', F.credit.minMonths) + row('Days to repay after a job', 'credit.repayDays', F.credit.repayDays) + row('Rent grace days for business owners', 'credit.graceDays', F.credit.graceDays) + row('Business owners need a verified business (1) or not (0)', 'credit.requireVerified', +F.credit.requireVerified) + row('Business owners need rent paid (1) or not (0)', 'credit.requireRent', +F.credit.requireRent) + row('Customer must accept the terms (1) or not (0)', 'credit.requireConsent', +F.credit.requireConsent) + row('Most WANO may have out on pay later at once, UGX', 'credit.floatMax', F.credit.floatMax) + row('Loyalty cashback: on (1) or off (0)', 'credit.rebate', +F.credit.rebate) + '<small>Pay later limits and cashback percentages by standing are under the standing settings above.</small></div>'
        + '<div class="c"><b>GoBus</b>' + row('On (1) or off (0)', 'bus.on', F.bus.on) + row('Mobile money fee added to the ticket, %', 'bus.feePct', F.bus.feePct) + row('Minutes a seat is held while the customer pays', 'bus.holdMin', F.bus.holdMin) + row('Most seats in one booking', 'bus.maxSeats', F.bus.maxSeats) + row('How many days ahead tickets are sold', 'bus.maxDays', F.bus.maxDays) + row('Sales close this many minutes before the bus leaves', 'bus.closeMin', F.bus.closeMin) + row('Boarding and leaving open this many minutes before', 'bus.boardOpenMin', F.bus.boardOpenMin)
        + row('How near a town must be to a stop, km', 'bus.nearKm', F.bus.nearKm) + row('Average speed for arrival times, km/h', 'bus.speedKmh', F.bus.speedKmh) + row('Daily rent: 1 to 5 buses, UGX', 'bus.rent.small', F.bus.rent.small) + row('Daily rent: mid fleet, UGX', 'bus.rent.mid', F.bus.rent.mid) + row('Mid fleet starts at this many buses', 'bus.rent.midFrom', F.bus.rent.midFrom) + row('Daily rent: large fleet, UGX', 'bus.rent.large', F.bus.rent.large) + row('Large fleet starts at this many buses', 'bus.rent.largeFrom', F.bus.rent.largeFrom) + row('Newcomer discount on rent, %', 'bus.newcomerPct', F.bus.newcomerPct) + row('Newcomer days', 'bus.newcomerDays', F.bus.newcomerDays)
        + F.bus.refund.map(function (x, i) { return row('Refund tier ' + (i + 1) + ': hours before departure', 'bus.refund.' + i + '.h', x.h) + row('Refund tier ' + (i + 1) + ': percent of fare back', 'bus.refund.' + i + '.pct', x.pct) }).join('')
        + row('A company cancelling within this many hours counts against it', 'bus.lateCancelH', F.bus.lateCancelH) + row('Hours after arrival before the company is paid', 'bus.payHoldH', F.bus.payHoldH) + row('Hours after arrival before a trip is closed for the driver', 'bus.autoDoneH', F.bus.autoDoneH) + row('Hours late before a bus that never left is cancelled', 'bus.neverLeftH', F.bus.neverLeftH) + row('Hours a shared link stays live after arrival', 'bus.shareHours', F.bus.shareHours) + row('Texts to passengers: on (1) or off (0)', 'bus.smsOn', F.bus.smsOn) + '</div>'
        + '<div class="c"><b>GoFreight</b>' + row('On (1) or off (0)', 'freight.on', F.freight.on) + row('Processing fee added to the freight, %', 'freight.feePct', F.freight.feePct) + row('Minutes a booking waits for payment', 'freight.holdMin', F.freight.holdMin) + row('Most receivers on one cargo', 'freight.maxPerCargo', F.freight.maxPerCargo) + row('Most receivers on one truck', 'freight.maxRecipients', F.freight.maxRecipients) + row('How many days ahead trips can be posted', 'freight.maxDays', F.freight.maxDays) + row('Booking closes this many minutes before the truck leaves', 'freight.closeMin', F.freight.closeMin) + row('How near a town must be to a stop, km', 'freight.nearKm', F.freight.nearKm) + row('Average speed for arrival times, km/h', 'freight.speedKmh', F.freight.speedKmh) + row('Minutes allowed at each stop', 'freight.stopMin', F.freight.stopMin) + row('Lowest price per tonne, UGX', 'freight.minPrice', F.freight.minPrice) + row('Highest price per tonne, UGX', 'freight.maxPrice', F.freight.maxPrice) + row('Smallest load, tonnes', 'freight.minTonnes', F.freight.minTonnes) + row('Biggest load, tonnes', 'freight.maxTonnes', F.freight.maxTonnes)
        + row('Monthly rent: 1 to 5 trucks, UGX', 'freight.rent.small', F.freight.rent.small) + row('Monthly rent: mid fleet, UGX', 'freight.rent.mid', F.freight.rent.mid) + row('Mid fleet starts at this many trucks', 'freight.rent.midFrom', F.freight.rent.midFrom) + row('Monthly rent: large fleet, UGX', 'freight.rent.large', F.freight.rent.large) + row('Large fleet starts at this many trucks', 'freight.rent.largeFrom', F.freight.rent.largeFrom) + row('Newcomer discount on rent, %', 'freight.newcomerPct', F.freight.newcomerPct) + row('Newcomer discount lasts, days', 'freight.newcomerDays', F.freight.newcomerDays)
        + F.freight.refund.map(function (x, i) { return row('Refund tier ' + (i + 1) + ': hours before departure', 'freight.refund.' + i + '.h', x.h) + row('Refund tier ' + (i + 1) + ': percent of freight back', 'freight.refund.' + i + '.pct', x.pct) }).join('')
        + row('A company cancelling within this many hours counts against it', 'freight.lateCancelH', F.freight.lateCancelH) + row('Hours after the last receiver confirms before the owner is paid', 'freight.payHoldH', F.freight.payHoldH) + row('Hours after arrival before a trip is closed', 'freight.autoDoneH', F.freight.autoDoneH) + row('Hours late before a truck that never left is cancelled', 'freight.neverLeftH', F.freight.neverLeftH) + row('Hours a receiver link stays live after arrival', 'freight.shareHours', F.freight.shareHours) + row('Amounts over this are flagged for card payment, UGX', 'freight.cardOver', F.freight.cardOver) + row('Texts to receivers: on (1) or off (0)', 'freight.smsOn', F.freight.smsOn) + '</div>'
        + '<div class="c"><b>All modes</b>' + row('Rounding, UGX', 'roundTo', F.roundTo) + row('Road distance factor', 'road', F.road) + row('Longest trip, km', 'maxKm', F.maxKm)
        + '<label class="fl"><span>Tip choices, UGX (commas)</span><input data-p="tips" value="' + esc((F.tips || []).join(', ')) + '"></label></div>'
        + '<div class="r"><button class="b p" id="sv">Save prices</button></div><p id="m" style="margin-top:8px"></p>';
      $('sv').onclick = function () {
        var o = {}; v.querySelectorAll('[data-p]').forEach(function (e) {
          var P = e.getAttribute('data-p').split('.'), val = P[0] === 'tips' ? e.value.split(',').map(function (x) { return +x.trim() }).filter(function (x) { return x >= 0 && isFinite(x) && x !== '' }) : (e.getAttribute('data-p') === 'materials.cats' || e.getAttribute('data-p') === 'heavy.what') ? e.value.split(',').map(function (x) { return x.trim() }).filter(Boolean) : e.getAttribute('data-p') === 'heavy.cover.account' ? e.value.replace(/\s/g, '') : +e.value, t = o;
          for (var i = 0; i < P.length - 1; i++) t = t[P[i]] = t[P[i]] || {}; t[P[P.length - 1]] = val
        });
        A.api('PUT', '/v1/admin/go/fares', o).then(function (x) { $('m').textContent = x.ok ? 'Saved.' : 'Not saved. Check the numbers.' })
      }
    })
  };

  /* ---- Riders: people who applied to drive. Approve, pause or send back to waiting. ---- */
  ADM.riders = function (v, st) {
    stop(); st = st || 'pending';
    A.api('GET', '/v1/admin/go/drivers?status=' + st).then(function (r) {
      var L = (r.data || {}).drivers || [], tabs = [['pending', 'Waiting'], ['approved', 'Approved'], ['suspended', 'Paused']].map(function (x) { return '<button class="b' + (st === x[0] ? ' p' : '') + '" data-st="' + x[0] + '">' + x[1] + '</button>' }).join('');
      v.innerHTML = '<p>People who asked to take Go trips. Check their documents under Documents first, then approve here.</p><div class="r" style="margin-bottom:10px">' + tabs + '</div>'
        + (L.length ? L.map(function (d) {
          var ds = d.dstate || [], ok = ds.filter(function (x) { return x.status === 'approved' }).length, exp = d.permitExp || '', late = exp && exp < new Date().toISOString().slice(0, 10);
          return '<div class="c"><b>' + esc(d.name) + '</b><small>' + esc(d.mode === 'runner' ? 'Runner on foot' : (d.mode === 'cab' ? 'Cab' : 'Boda')) + ' · ' + esc(d.plate) + (d.model ? ' · ' + esc(d.model) : '') + (d.colour ? ' · ' + esc(d.colour) : '') + ' · ' + esc(d.phone || '') + '</small>'
            + (d.idNo ? '<small>ID ' + esc(d.idNo) + ' · permit ' + esc(d.permitNo || '') + ' expires <b' + (late ? ' style="color:#ff8a78"' : '') + '>' + esc(exp) + (late ? ' (expired)' : '') + '</b></small><small>Home stage: ' + esc(d.home || '') + ' · next of kin ' + esc((d.kin || {}).name || '') + ' <a href="tel:' + esc((d.kin || {}).phone || '') + '" style="color:inherit">' + esc((d.kin || {}).phone || '') + '</a></small>' : '')
            + (ds.length ? '<small>' + ok + ' of ' + ds.length + ' required documents approved: ' + ds.filter(function (x) { return x.status !== 'approved' }).map(function (x) { return esc(x.label) + ' (' + (x.status === 'missing' ? 'missing' : x.status === 'rejected' ? 'sent back' : 'waiting') + ')' }).join(', ') + '</small>' : '') + '<small>applied ' + ago(d.t) + '</small><div class="r" style="margin-top:8px">'
            + (d.status !== 'approved' ? '<button class="b p" data-id="' + esc(d.id) + '" data-to="approved">Approve</button>' : '') + (d.status !== 'suspended' ? '<button class="b" data-id="' + esc(d.id) + '" data-to="suspended">Pause</button>' : '') + (d.status !== 'pending' ? '<button class="b" data-id="' + esc(d.id) + '" data-to="pending">Back to waiting</button>' : '') + '</div></div>' }).join('') : '<p>Nobody here.</p>') + '<p id="rm"></p>';
      v.querySelectorAll('[data-st]').forEach(function (b) { b.onclick = function () { ADM.riders(v, b.getAttribute('data-st')) } });
      v.querySelectorAll('[data-to]').forEach(function (b) { b.onclick = function () { A.api('PUT', '/v1/admin/go/drivers/' + b.getAttribute('data-id'), { status: b.getAttribute('data-to') }).then(function (x) {
        if (x.ok) return ADM.riders(v, st); var e = (x.data || {}), m = $('rm'); if (m) m.textContent = e.error === 'docs_not_approved' ? 'Not yet. Still to approve under Documents: ' + (e.missing || []).join(', ') + '.' : e.error === 'permit_expired' ? 'The driving permit is missing or expired.' : 'Could not change that.' }) } });
    })
  };
  /* ---- Material sellers: people who applied to sell building materials. Approve, pause, or send back to waiting. Rent starts at the newcomer price once approved. ---- */
  function sellersFor(C) { return function self(v, st) {
    stop(); st = st || 'pending';
    Promise.all([A.api('GET', C.base + '/' + C.list + '?status=' + st), C.dir ? A.api('GET', '/v1/go/bus/directory') : Promise.resolve({})]).then(function (rr) {
      var r = rr[0], DIRC = ((rr[1] || {}).data || {}).companies || [];
      var L = (r.data || {}).owners || [], tabs = [['pending', 'Waiting'], ['approved', 'Approved'], ['suspended', 'Paused']].map(function (x) { return '<button class="b' + (st === x[0] ? ' p' : '') + '" data-st="' + x[0] + '">' + x[1] + '</button>' }).join('');
      v.innerHTML = '<p>' + C.intro + '</p><div class="r" style="margin-bottom:10px">' + tabs + '</div>'
        + (L.length ? L.map(function (d) { return '<div class="c"><b>' + esc(d.name) + '</b><small>' + esc(d.truck || d.cap || '') + (d.plate ? ' · ' + esc(d.plate) : '') + ' · ' + esc(d.phone || '') + '</small><small>' + (d.area ? esc(d.area.label) : '') + ' · ' + (C.items ? (d.items || []).length + ' items · ' : (d.cls || '') + ' · ') + (d.done || 0) + ' deliveries · ' + (d.paidUntil > Date.now() ? 'rent paid to ' + new Date(d.paidUntil).toLocaleDateString('en-GB') : 'no rent paid') + '</small><small>Papers: ' + (C.docs || [['id', 'ID'], ['logbook', 'logbook']]).map(function (k) { return (d.docs || {})[k[0]] ? '<a href="#" data-doc="' + k[0] + '" data-id="' + esc(d.id) + '">' + k[1] + '</a>' : 'no ' + k[1] }).join(' · ') + '</small><div class="r" style="margin-top:8px">'
          + (d.status !== 'approved' ? '<button class="b p" data-id="' + esc(d.id) + '" data-to="approved">Approve</button>' : '') + (d.status !== 'suspended' ? '<button class="b" data-id="' + esc(d.id) + '" data-to="suspended">Pause</button>' : '') + (d.status !== 'pending' ? '<button class="b" data-id="' + esc(d.id) + '" data-to="pending">Back to waiting</button>' : '') + '</div>'
          + (C.dir && d.status === 'approved' && (d.docs || {}).licence ? '<div class="r" style="margin-top:8px"><select data-dsel="' + esc(d.id) + '"><option value="">Replace a grey name on the bus list…</option>' + DIRC.map(function (c) { return '<option value="' + esc(c.id) + '"' + (c.co === d.id ? ' selected' : '') + '>' + esc(c.name) + (c.joined ? (c.co === d.id ? ' (this company)' : ' (taken)') : '') + '</option>' }).join('') + '</select><button class="b" data-dlink="' + esc(d.id) + '">Link</button></div>' : '') + '</div>' }).join('') : '<p>Nobody here.</p>');
      v.querySelectorAll('[data-st]').forEach(function (b) { b.onclick = function () { self(v, b.getAttribute('data-st')) } });
      v.querySelectorAll('[data-to]').forEach(function (b) { b.onclick = function () { A.api('PUT', C.base + '/' + C.list + '/' + b.getAttribute('data-id'), { status: b.getAttribute('data-to') }).then(function (x) { if (!x.ok && x.data && x.data.error === 'docs_missing') W.alert('This one has not added both documents (ID and truck logbook) yet.'); self(v, st) }) } });
      v.querySelectorAll('[data-dlink]').forEach(function (b) { b.onclick = function () { var co = b.getAttribute('data-dlink'), sel = v.querySelector('[data-dsel="' + co + '"]'); if (!sel || !sel.value) return; A.api('POST', '/v1/admin/go/bus/directory/' + sel.value, { co: co }).then(function (x) { W.alert(x.ok ? 'Done. That name is no longer grey.' : (x.data && x.data.why) || 'Not linked.'); self(v, st) }) } });
      v.querySelectorAll('[data-doc]').forEach(function (a) { a.onclick = function (ev) { ev.preventDefault(); A.api('GET', C.base + '/docs/' + a.getAttribute('data-id') + '/' + a.getAttribute('data-doc')).then(function (r) { if (!r.ok) return; var w = W.open('', '_blank'); if (w) w.document.write('<img style="max-width:100%" src="' + r.data.data + '">') }) } });
    })
  } }
  ADM.sellers = sellersFor({ base: '/v1/admin/go/materials', list: 'owners', items: 1, intro: 'People who asked to sell building materials. Call them and check the yard and truck before approving.' });
  ADM.hops = sellersFor({ base: '/v1/admin/go/heavy', list: 'ops', items: 0, intro: 'People who asked to haul loads with a van, pickup or canter. Call them and check the ID, logbook and truck before approving. Cold-chain trucks should show their certificate.' });
  ADM.bcos = sellersFor({ base: '/v1/admin/go/bus', list: 'cos', items: 0, dir: 1, docs: [['licence', 'licence']], intro: 'Bus companies that asked to sell seats. Check the operating licence and call the office before approving.' });
  ADM.fcos = sellersFor({ base: '/v1/admin/go/freight', list: 'cos', items: 0, docs: [['licence', 'licence']], intro: 'Truck owners who asked to post trips. Check the operating licence and call the office before approving.' });
  ADM.fdisputes = function self(v) {
    stop();
    A.api('GET', '/v1/admin/go/freight/disputes').then(function (r) {
      var L = (r.data || {}).disputes || [];
      v.innerHTML = '<p>A cargo owner or receiver reported a problem. The truck owner is not paid for that cargo until you decide. Your decision says how much of the freight goes back; the rest goes to the truck owner.</p>'
        + (L.length ? L.map(function (d) { return '<div class="c"><b>' + esc(d.trip) + '</b><small>' + ago(d.t) + '</small><small>' + esc(d.note || '') + '</small><div class="r" style="margin-top:8px"><button class="b p" data-id="' + esc(d.id) + '" data-pct="100">Refund all</button><button class="b" data-id="' + esc(d.id) + '" data-pct="50">Refund half</button><button class="b" data-id="' + esc(d.id) + '" data-pct="0">No refund</button></div></div>' }).join('') : '<div class="c"><small>Nothing here.</small></div>');
      v.querySelectorAll('[data-pct]').forEach(function (b) { b.onclick = function () { var note = W.prompt('A short note, so it is on record.') || ''; A.api('PUT', '/v1/admin/go/freight/disputes/' + encodeURIComponent(b.getAttribute('data-id')), { pct: +b.getAttribute('data-pct'), note: note }).then(function () { self(v) }) } });
    })
  };
  /* ---- Pay later: who owes WANO, how much of WANO's money is out, the cashback WANO has paid, forgive a debt, record that a business's rent is paid ---- */
  ADM.credit = function self(v) {
    stop();
    A.api('GET', '/v1/admin/go/credit').then(function (r) {
      var d = r.data || {}, L = d.owing || [];
      v.innerHTML = '<p>Pay later is WANO\'s own money lent to customers. Here is how much is out, who owes it, and the loyalty cashback WANO has paid. The rules (months on WANO, days to repay, the cap, cashback on or off) are on the Go fares tab.</p>'
        + '<div class="c"><b>UGX ' + fmt(d.out || 0) + ' out of UGX ' + fmt(d.max || 0) + '</b><small>Cashback paid so far: UGX ' + fmt(d.rebates || 0) + ' over ' + fmt(d.nRebates || 0) + ' jobs</small></div>'
        + (L.length ? L.map(function (o) { return '<div class="c"><b>UGX ' + fmt(o.owed) + '</b><small>Customer ' + esc(o.uid) + (o.flagged ? ' · marked unpaid ' + ago(o.flagged) : '') + '</small><small>' + o.items.map(function (i) { return esc(i.trip) + ' UGX ' + fmt(i.amt) }).join(' · ') + '</small><div class="r" style="margin-top:8px"><button class="b" data-u="' + esc(o.uid) + '">Forgive</button></div></div>' }).join('') : '<div class="c"><small>Nobody owes anything.</small></div>')
        + '<div class="c"><b>Business rent paid</b><small>Until rent billing is connected, record here the date a business\'s rent is paid up to. Pay later for business owners stays shut without it.</small><label class="fl"><span>Business id</span><input id="rtB"></label><label class="fl"><span>Paid up to (YYYY-MM-DD)</span><input id="rtD" placeholder="2027-01-31"></label><button class="b p" id="rtGo">Save</button></div>';
      v.querySelectorAll('[data-u]').forEach(function (b) { b.onclick = function () { var n = W.prompt('Why is this debt being forgiven? A short note, so it is on record.'); if (n === null) return; A.api('PUT', '/v1/admin/go/credit/' + b.getAttribute('data-u') + '/forgive', { note: n }).then(function () { self(v) }) } });
      var g = v.querySelector('#rtGo'); if (g) g.onclick = function () { var t = Date.parse(v.querySelector('#rtD').value + 'T23:59:59+03:00'), id = v.querySelector('#rtB').value.trim(); if (!id || !(t > 0)) return W.alert('Type the business id and a date like 2027-01-31.'); A.api('PUT', '/v1/admin/go/credit/rent/' + encodeURIComponent(id), { paidUntil: t }).then(function (x) { W.alert(x.ok ? 'Saved.' : 'Could not save.') }) };
    });
  };
  ADM.bdisputes = function self(v, st) {
    stop(); st = st || 'open';
    A.api('GET', '/v1/admin/go/bus/disputes?status=' + st).then(function (r) {
      var L = (r.data || {}).disputes || [], tabs = [['open', 'Open'], ['resolved', 'Decided']].map(function (x) { return '<button class="b' + (st === x[0] ? ' p' : '') + '" data-st="' + x[0] + '">' + x[1] + '</button>' }).join('');
      v.innerHTML = '<p>A passenger reported a problem on a trip. The company is not paid for that trip until you decide. Your decision says how much of the fare goes back to the passenger; the rest stays with the company.</p><div class="r" style="margin-bottom:10px">' + tabs + '</div>'
        + (L.length ? L.map(function (d) { return '<div class="c"><b>' + esc(d.co) + ' · ' + esc(d.route) + ' · UGX ' + fmt(d.fare) + '</b><small>Passenger ' + esc(d.who) + ' · ' + ago(d.t) + '</small><small>' + esc(d.reason) + '</small>' + (d.status === 'open' ? '<div class="r" style="margin-top:8px"><button class="b p" data-id="' + esc(d.id) + '" data-pct="100">Refund all</button><button class="b" data-id="' + esc(d.id) + '" data-pct="50">Refund half</button><button class="b" data-id="' + esc(d.id) + '" data-pct="0">No refund</button></div>' : '<small>Decided: ' + d.pct + '% back' + (d.note ? ' · ' + esc(d.note) : '') + '</small>') + '</div>' }).join('') : '<div class="c"><small>Nothing here.</small></div>');
      v.querySelectorAll('[data-st]').forEach(function (b) { b.onclick = function () { self(v, b.getAttribute('data-st')) } });
      v.querySelectorAll('[data-pct]').forEach(function (b) { b.onclick = function () { var note = W.prompt('A short note, so it is on record.') || ''; A.api('PUT', '/v1/admin/go/bus/disputes/' + b.getAttribute('data-id'), { pct: +b.getAttribute('data-pct'), note: note }).then(function () { self(v, 'open') }) } });
    });
  };
  /* ---- Material disputes: the money is held. Decide who gets it. ---- */
  function disputesFor(C) { return function self(v, st) {
    stop(); st = st || 'open';
    A.api('GET', C.base + '/disputes?status=' + st).then(function (r) {
      var L = (r.data || {}).disputes || [], tabs = [['open', 'Open'], ['resolved', 'Decided']].map(function (x) { return '<button class="b' + (st === x[0] ? ' p' : '') + '" data-st="' + x[0] + '">' + x[1] + '</button>' }).join('');
      v.innerHTML = '<p>' + C.intro + ' For mobile money orders the money is held until you decide. For cash orders a decision for the seller adds the amount to what the buyer owes.</p><div class="r" style="margin-bottom:10px">' + tabs + '</div>'
        + (L.length ? L.map(function (d) { return '<div class="c"><b>UGX ' + fmt(d.total) + ' · ' + (d.pay === 'cash' ? 'cash order' : 'held in mobile money') + '</b><small>Raised by ' + esc(d.by) + ' ' + ago(d.t) + '</small><small>' + esc(d.reason) + '</small>'
          + (d.status === 'open' ? '<div class="r" style="margin-top:8px"><button class="b p" data-id="' + esc(d.id) + '" data-d="owner">Pay the seller</button><button class="b" data-id="' + esc(d.id) + '" data-d="buyer">Refund the buyer</button><button class="b" data-id="' + esc(d.id) + '" data-d="split">Split</button></div>' : '<small>Decided: ' + esc((d.decision || {}).to) + (d.decision && d.decision.to === 'split' ? ' (seller ' + d.decision.share + '%)' : '') + '</small>') + '</div>' }).join('') : '<p>Nothing here.</p>');
      v.querySelectorAll('[data-st]').forEach(function (b) { b.onclick = function () { self(v, b.getAttribute('data-st')) } });
      v.querySelectorAll('[data-d]').forEach(function (b) { b.onclick = function () { var to = b.getAttribute('data-d'), body = { to: to }; if (to === 'split') { var p = W.prompt('What percent goes to the seller? The rest is refunded.'); if (p === null) return; body.pct = +p } if (!W.confirm('Decide this one for: ' + (to === 'owner' ? 'the seller' : to === 'buyer' ? 'the buyer' : 'a split') + '? This pays out and cannot be undone.')) return; A.api('PUT', C.base + '/disputes/' + b.getAttribute('data-id'), body).then(function (x) { if (!x.ok) W.alert('That did not go through. Check the number.'); self(v, st) }) } });
    })
  } }
  ADM.mdisputes = disputesFor({ base: '/v1/admin/go/materials', intro: 'A buyer or seller reported a problem with a delivery.' });
  ADM.hclaims = function self(v, st) {
    stop(); st = st || 'open';
    A.api('GET', '/v1/admin/go/heavy/claims?status=' + st).then(function (r) {
      var L = (r.data || {}).claims || [], tabs = [['open', 'Open'], ['paid', 'Paid'], ['declined', 'Declined']].map(function (x) { return '<button class="b' + (st === x[0] ? ' p' : '') + '" data-st="' + x[0] + '">' + x[1] + '</button>' }).join('');
      v.innerHTML = '<p>Damage claims on covered jobs. The cover partner pays the customer straight; nothing comes out of WANO money. Look at the pictures and decide how much to approve, up to what the customer asked for.</p><div class="r" style="margin-bottom:10px">' + tabs + '</div>'
        + (L.length ? L.map(function (d) { return '<div class="c"><b>Asked for UGX ' + fmt(d.amount) + ' (goods worth ' + fmt(d.value) + ')</b><small>Policy ' + esc(d.policy) + ' · ' + ago(d.t) + '</small><small>' + esc(d.reason) + '</small>' + (d.photos || []).map(function (p) { return '<img src="' + ((W.WANO_API || 'https://wano-api.wanoapp.workers.dev') + '/v1/go/materials/photo/' + esc(p)) + '" alt="" style="max-width:100%;border-radius:12px;margin-top:6px">' }).join('')
          + (d.status === 'open' ? '<div class="r" style="margin-top:8px"><button class="b p" data-id="' + esc(d.id) + '" data-pay="' + d.amount + '">Approve in full</button><button class="b" data-id="' + esc(d.id) + '" data-part="1">Approve part</button><button class="b" data-id="' + esc(d.id) + '" data-pay="0">Decline</button></div>' : '<small>' + esc(d.status) + (d.paid ? ': UGX ' + fmt(d.paid) : '') + '</small>') + '</div>' }).join('') : '<p>Nothing here.</p>');
      v.querySelectorAll('[data-st]').forEach(function (b) { b.onclick = function () { self(v, b.getAttribute('data-st')) } });
      function send(id, pay) { var note = pay > 0 ? '' : (W.prompt('Say why, so the customer is told.') || ''); A.api('PUT', '/v1/admin/go/heavy/claims/' + id, { pay: pay, note: note }).then(function (x) { if (!x.ok) W.alert(x.data && x.data.error === 'insurer_down' ? 'The cover partner did not answer. Try again in a moment.' : 'That did not go through. Check the amount.'); self(v, st) }) }
      v.querySelectorAll('[data-pay]').forEach(function (b) { b.onclick = function () { var p = +b.getAttribute('data-pay'); if (W.confirm(p > 0 ? 'Approve UGX ' + fmt(p) + '? The partner pays the customer and this cannot be undone.' : 'Decline this claim?')) send(b.getAttribute('data-id'), p) } });
      v.querySelectorAll('[data-part]').forEach(function (b) { b.onclick = function () { var p = W.prompt('How much to approve, in UGX?'); if (p === null) return; p = +String(p).replace(/\D/g, ''); if (p > 0 && W.confirm('Approve UGX ' + fmt(p) + '? This cannot be undone.')) send(b.getAttribute('data-id'), p) } });
    })
  };
  ADM.hdisputes = disputesFor({ base: '/v1/admin/go/heavy', intro: 'A customer or operator reported a problem with a job.' });
  /* ---- Missing places: what people searched for in Go and we did not have. Stand at the place, tap "I am here", and it is added for everyone. ---- */
  var PK = [['school', 'School'], ['fuel', 'Fuel station'], ['church', 'Church'], ['mosque', 'Mosque'], ['hospital', 'Hospital'], ['clinic', 'Clinic'], ['market', 'Market'], ['stage', 'Taxi or boda stage'], ['bank', 'Bank'], ['hotel', 'Hotel'], ['shop', 'Shop'], ['restaurant', 'Restaurant'], ['office', 'Office'], ['university', 'University'], ['stadium', 'Stadium'], ['park', 'Park'], ['junction', 'Junction'], ['landmark', 'Landmark'], ['place', 'Other place']];
  /* WANO's own illustrated slides on the main screen: switch any off (so paying businesses get the space) and back on. Nothing is deleted. */
  ADM.chatgate = function (v) {
    stop(); v.innerHTML = '<p>Loading...</p>';
    Promise.all([A.api('GET', '/v1/admin/chat/config'), A.api('GET', '/v1/admin/chat/reports')]).then(function (X) {
      if (!X[0].ok) { v.innerHTML = '<p>Could not load (' + (X[0].status || 'no connection') + ').</p>'; return }
      var C = X[0].data, R = X[1].ok ? X[1].data.reports : [];
      Promise.all(C.gated.map(function (g) { return A.api('GET', '/v1/chat/leader/requests?grp=' + encodeURIComponent(g)).then(function (q) { return (q.ok ? q.data.requests : []).map(function (x) { x.grp = g; return x }) }) })).then(function (Q) { Q = [].concat.apply([], Q); drawCg(C, R, Q) });
    });
    function drawCg(C, R, Q) {
      function save(on) { var L = {}; C.gated.forEach(function (g) { var e = v.querySelector('[data-ld="' + g + '"]'); if (e) L[g] = e.value }); A.api('PUT', '/v1/admin/chat/config', { on: on, gated: v.querySelector('#cgG').value.split(','), leaders: L, muteHours: +v.querySelector('#cgM').value }).then(function (x) { if (x.ok) ADM.chatgate(v); else v.querySelector('#cgS').textContent = 'Not saved. Check the numbers.' }) }
      v.innerHTML = '<div class="c"><b>Members-only rooms</b> <small>' + (C.on ? 'ON' : 'OFF') + '</small><p>When on, people must send their National ID number and be approved by a room leader before they can enter a gated room. WANO stores only a scrambled copy and the last 4 characters. WANO does not check the number against NIRA: the leader who approves is the check. Rooms not listed stay open to every signed-in user.</p>'
        + '<small>Gated groups (comma separated)</small><input id="cgG" value="' + esc(C.gated.join(',')) + '" placeholder="Gated groups, comma separated"><small>Groups are the start of the room name: faith, sports, state-of-affairs, trivia.</small>'
        + C.gated.map(function (g) { return '<small>Leader emails for ' + esc(g) + '</small><input data-ld="' + esc(g) + '" value="' + esc(((C.leaders || {})[g] || []).join(',')) + '" placeholder="Leader emails for ' + esc(g) + ', comma separated">' }).join('')
        + '<small>Mute length (hours)</small><input id="cgM" inputmode="numeric" value="' + C.muteHours + '" placeholder="Mute length in hours (1-720)"><div class="r"><button class="b p" id="cgSw">' + (C.on ? 'Switch OFF' : 'Switch ON') + '</button><button class="b" id="cgSv">Save without switching</button></div><small id="cgS"></small></div>'
        + '<h3>Waiting to join (' + Q.length + ')</h3>' + (Q.length ? Q.map(function (q) { return '<div class="c"><b>' + esc(q.grp) + '</b> <small>NIN ending ' + esc(q.nin4) + ' · member ' + esc(q.uid.slice(0, 8)) + '</small><div class="r"><button class="b p" data-jd="' + esc(q.grp) + '|' + esc(q.uid) + '|1">Approve</button><button class="b" data-jd="' + esc(q.grp) + '|' + esc(q.uid) + '|0">Decline</button></div></div>' }).join('') : '<p>Nobody waiting.</p>')
        + '<h3>Reports (' + R.length + ')</h3>' + (R.length ? R.map(function (r) { return '<div class="c"><small>' + esc(r.ch) + '</small><br>' + esc(r.text || '(no text)') + '<br><small>' + esc(r.reason || '') + '</small><div class="r"><button class="b" data-ra="' + r.id + '|dismiss">Dismiss</button><button class="b" data-ra="' + r.id + '|remove">Remove message</button><button class="b" data-ra="' + r.id + '|mute">Remove and mute</button><button class="b" data-ra="' + r.id + '|ban">Remove and ban</button></div></div>' }).join('') : '<p>No reports waiting.</p>')
        + '<p><small>A mute or ban stops the next entry and closes the person\'s live connection. Muting or banning works for gated rooms only, because only there does WANO know who is who.</small></p>';
      v.querySelector('#cgSw').onclick = function () { save(!C.on) }; v.querySelector('#cgSv').onclick = function () { save(C.on) };
      v.querySelectorAll('[data-jd]').forEach(function (b) { b.onclick = function () { var q = b.getAttribute('data-jd').split('|'); A.api('POST', '/v1/chat/leader/decide', { grp: q[0], uid: q[1], ok: q[2] === '1' }).then(function () { ADM.chatgate(v) }) } });
      v.querySelectorAll('[data-ra]').forEach(function (b) { b.onclick = function () { var q = b.getAttribute('data-ra').split('|'); A.api('POST', '/v1/admin/chat/reports/' + q[0] + '/' + q[1], {}).then(function (x) { if (x.ok) ADM.chatgate(v); else alert(x.data && x.data.error === 'cannot_identify' ? 'Cannot tell who this is: the room is not gated.' : 'Not done. Try again.') }) } });
    }
  };
  ADM.signals = function (v) {
    stop(); v.innerHTML = '<p>Loading...</p>';
    A.api('GET', '/v1/admin/signals/health').then(function (r) {
      if (!r.ok) { v.innerHTML = '<p>Could not load (' + (r.status || 'no connection') + ').</p>'; return }
      var H = r.data, br = H.breakers || [], dd = H.dead || [];
      v.innerHTML = '<div class="c"><b>Signals between shells</b><p>Shells publish signals and other shells read them, so one broken shell never slows the rest. Signals are kept ' + H.keepDays + ' days, then deleted automatically (checked once an hour).</p>'
        + '<p>Last 24 hours: <b>' + H.total + '</b> signals' + (H.capped ? ' (counted up to 5,000: at least this many)' : '') + '. Each costs one database write, and one more each time a shell confirms it.</p>'
        + (H.last24h.length ? H.last24h.map(function (x) { return '<div class="ln"><span>' + esc(x.name) + '</span><b>' + x.n + '</b></div>' }).join('') : '<small>Nothing published yet.</small>') + '</div>'
        + '<h3>Shells switched off by errors (' + br.filter(function (b) { return b.open }).length + ')</h3>'
        + (br.length ? br.map(function (b) { return '<div class="c"><b>' + esc(b.consumer) + '</b> <small>' + (b.open ? 'OFF for now' : 'on') + ' · ' + b.fails + ' failures in a row</small><div class="r"><button class="b" data-br="' + esc(b.consumer) + '">Switch back on and clear errors</button></div></div>' }).join('') : '<p>No shell has failed.</p>')
        + '<h3>Signals that failed to deliver (' + dd.length + ')</h3>' + (dd.length ? dd.slice(0, 30).map(function (d) { return '<div class="c"><small>' + esc(d.consumer) + ' · ' + esc(d.id) + ' · tried ' + d.tries + ' times</small><br>' + esc(d.err || '') + '</div>' }).join('') : '<p>None.</p>');
      v.querySelectorAll('[data-br]').forEach(function (b) { b.onclick = function () { A.api('POST', '/v1/admin/signals/breaker/' + b.getAttribute('data-br') + '/reset', {}).then(function () { ADM.signals(v) }) } });
    });
  };
  ADM.builtin = function (v) {
    stop(); v.innerHTML = '<p>Loading...</p>';
    var NAMES = { bbS0: 'My Block. My Way. (radar)', bbS1: 'Make it yours (shop owner or rider)', bbRent: 'Rent only, no commission', bbCom: 'Community', bbS3: 'Slide 5', bbIns: 'Insurance', bbRelay: 'GoRelay parcels' };
    A.api('GET', '/v1/admin/builtin').then(function (r) {
      if (!r.ok) { v.innerHTML = '<p>Could not load (' + (r.status || 'no connection') + ').</p>'; return }
      var C = r.data, off = C.off.slice(), hubOff = !!C.hubOff;
      function save(msg) { $('bm').textContent = 'Saving...'; A.api('PUT', '/v1/admin/builtin', { off: off, hubOff: hubOff }).then(function (x) { $('bm').textContent = x.ok ? (msg || 'Saved. Phones pick it up within a minute.') : 'Not saved. Try again.' }) }
      function draw() {
        v.innerHTML = '<p>WANO\'s own default slides on the main screen and on category pages. Turn one off and it stops showing; turn it back on whenever you like. Paid and WANO-made slides (Billboard screen) are not affected. If every default is off and there is nothing else to show, one default stays so the billboard is never empty.</p>'
          + '<div class="r"><button class="b" id="bAll">Turn all main-screen defaults off</button><button class="b" id="bNone">Turn all back on</button></div>'
          + C.ids.map(function (id) { var on = off.indexOf(id) < 0; return '<div class="r" style="padding:9px 0;border-top:1px solid var(--line,#243040)"><span style="flex:1"><b>' + esc(NAMES[id] || id) + '</b><br><small>' + (on ? 'Showing' : 'Hidden') + '</small></span><button class="b' + (on ? ' p' : '') + '" data-id="' + id + '">' + (on ? 'On' : 'Off') + '</button></div>' }).join('')
          + '<div class="r" style="padding:9px 0;border-top:1px solid var(--line,#243040)"><span style="flex:1"><b>Category-page default slides</b><br><small>' + (hubOff ? 'Hidden' : 'Showing') + '</small></span><button class="b' + (hubOff ? '' : ' p') + '" id="bHub">' + (hubOff ? 'Off' : 'On') + '</button></div><p id="bm" style="margin-top:8px"></p>';
        v.querySelectorAll('[data-id]').forEach(function (b) { b.onclick = function () { var id = b.getAttribute('data-id'), i = off.indexOf(id); if (i < 0) off.push(id); else off.splice(i, 1); draw(); save() } });
        $('bHub').onclick = function () { hubOff = !hubOff; draw(); save() };
        $('bAll').onclick = function () { off = C.ids.slice(); draw(); save() };
        $('bNone').onclick = function () { off = []; hubOff = false; draw(); save() };
      }
      draw();
    });
  };
  /* Ground Ambassador field work: draw each cluster (centre + radius, picked by location, not typed areas) and approve or reject the businesses ambassadors onboard. */
  ADM.ambfield = function (v) {
    stop(); v.innerHTML = '<p>Loading...</p>'; var list = [];
    function draw() {
      Promise.all([A.api('GET', '/v1/admin/amb/subs?status=pending'), A.api('GET', '/v1/admin/amb/subs?status=approved'), A.api('GET', '/v1/admin/amb/escalations'), A.api('GET', '/v1/admin/amb/auto'), A.api('GET', '/v1/admin/amb/claims')]).then(function (X) {
        var CL = X[4] && X[4].ok ? X[4].data.claims : [];
        var subs = X[0].ok ? X[0].data.subs : [], appr = X[1].ok ? X[1].data.subs : [], esc2 = X[2].ok ? X[2].data.items : [], AU = X[3].ok ? X[3].data : { on: false, perDay: 15, firstManual: 3, maxAcc: 50, requireSign: false };
        v.innerHTML = '<div class="c"><b>Automatic approval by AI</b> <small>' + (AU.on ? 'ON' : 'OFF') + '</small><p>When on, an AI looks at the storefront photo and WANO checks the rest. A business is approved at once only if every condition is met: the photo shows a shop or business premises, it is not a photo of a screen or print, the GPS is precise enough, no business with the same name is within 100 m' + (AU.requireSign ? ', and the signboard shows the business name' : '') + '. If any condition fails, or the AI is unavailable, the business waits for you with the reason written on it. You can revoke any approved business below.</p>' + (AU.ai === false ? '<p class="bad">The AI is not connected to the Worker, so nothing will be approved automatically.</p>' : '') + '<small>Largest GPS error allowed (metres)</small><input id="auAc" inputmode="numeric" value="' + (AU.maxAcc || 50) + '" placeholder="Largest GPS error allowed, metres"><small>Automatic approvals per ambassador per day</small><input id="auPd" inputmode="numeric" value="' + AU.perDay + '" placeholder="Automatic approvals per ambassador per day"><small>Hand approvals needed first</small><input id="auFm" inputmode="numeric" value="' + AU.firstManual + '" placeholder="Hand approvals needed first"><small>GPS error 5-150 m, per day limit 1-1000, hand approvals needed first 0-50 (0 lets the AI approve a new ambassador).</small><div class="r"><button class="b' + (AU.requireSign ? ' p' : '') + '" id="auSg">Signboard must show the name: ' + (AU.requireSign ? 'ON' : 'OFF') + '</button></div><div class="r"><button class="b' + (AU.on ? '' : ' p') + '" id="auSw">' + (AU.on ? 'Switch OFF' : 'Switch ON') + '</button></div><small id="auM"></small></div>'
          + '<h3>Owners claiming their business (' + CL.length + ')</h3>' + (CL.length ? CL.map(function (c) { return '<div class="c"><b>' + esc(c.name) + '</b> <small>' + esc(c.cat || '') + ' · ' + esc(c.cluster) + '</small><br><small>Claimed by ' + esc(c.email || 'unknown') + '. Phone on record ' + esc(c.phone) + '. The claimer only proved they know this number, so call it before approving.</small><input data-hub="' + c.id + '" placeholder="Hub, for example H7"><div class="r"><button class="b p" data-cok="' + c.id + '">Approve and publish</button><button class="b" data-cno="' + c.id + '">Reject</button></div></div>' }).join('') : '<p>No claims waiting.</p>')
          + (esc2.length ? '<h3>Asking WANO for help (' + esc2.length + ')</h3>' + esc2.map(function (e) { return '<div class="c"><small>' + esc(e.cluster) + '</small><br>' + esc(e.text) + '<input data-rt="' + e.id + '" placeholder="Your answer"><div class="r"><button class="b p" data-ans="' + e.id + '">Answer in their chat</button></div></div>' }).join('') : '')
          + '<h3>Clusters</h3><p>An ambassador can only onboard inside their cluster. The cluster name must match the cluster saved on the ambassador.</p>'
          + list.map(function (c, i) { return '<div class="c"><b>' + esc(c.name) + '</b> <small>(' + esc(c.id) + ')</small><br><small>' + c.lat.toFixed(5) + ', ' + c.lng.toFixed(5) + ' · radius ' + c.radiusKm + ' km</small><div class="r"><button class="b" data-rm="' + i + '">Remove</button></div></div>' }).join('')
          + '<div class="c"><b>Add a cluster</b><input id="cid" placeholder="Cluster id (same as on the ambassador)"><input id="cnm" placeholder="Name shown to ambassadors"><input id="crd" inputmode="decimal" placeholder="Radius in km (0.1 to 60)"><div class="r"><button class="b" id="cpos">Use my location as the centre</button></div><small id="cps"></small><div class="r"><button class="b p" id="cadd">Add and save</button></div><small id="cm"></small></div>'
          + '<h3>Held for a person to check (' + subs.length + ')</h3>' + (subs.length ? subs.map(function (b) { return '<div class="c"><b>' + esc(b.name) + '</b> <small>' + esc(b.cat || '') + ' · ' + esc(b.cluster) + '</small><br><small>Owner ' + esc(b.phone) + ' · NIN ending ' + esc(b.nin4) + ' · pays by ' + esc(b.pay) + ' · GPS ±' + Math.round(b.acc) + ' m</small>' + (b.note ? '<br><small class="bad">' + esc(b.note) + '</small>' : '') + (b.photo ? '<br><img alt="" style="width:100%;border-radius:12px;margin-top:8px" src="' + (window.WANO_API || 'https://wano-api.wanoapp.workers.dev') + '/v1/media/' + esc(b.photo.slice(2)) + '">' : '') + '<div class="r"><button class="b p" data-ok="' + b.id + '">Approve</button><button class="b" data-no="' + b.id + '">Reject</button></div></div>' }).join('') : '<p>Nothing waiting.</p>') + '<h3>Recently approved</h3>' + (appr.length ? appr.slice(0, 20).map(function (b) { return '<div class="c"><b>' + esc(b.name) + '</b> <small>' + esc(b.cluster) + ' · ' + (b.note === 'auto' ? 'approved automatically' : 'approved by hand') + '</small><div class="r"><button class="b" data-rv="' + b.id + '">Revoke</button></div></div>' }).join('') : '<p>None yet.</p>');
        v.querySelectorAll('[data-ans]').forEach(function (b) { b.onclick = function () { var id = b.getAttribute('data-ans'), t = v.querySelector('[data-rt="' + id + '"]').value.trim(); if (t) A.api('POST', '/v1/admin/amb/chat/' + id + '/reply', { text: t }).then(draw) } });
        v.querySelectorAll('[data-rv]').forEach(function (b) { b.onclick = function () { A.api('POST', '/v1/admin/amb/subs/' + b.getAttribute('data-rv') + '/revoke', { note: 'revoked' }).then(draw) } });
        function auSave(on, sg) { A.api('PUT', '/v1/admin/amb/auto', { on: on, perDay: +$('auPd').value, firstManual: +$('auFm').value, maxAcc: +$('auAc').value, requireSign: sg }).then(function (x) { if (x.ok) draw(); else $('auM').textContent = 'Not saved: check the three numbers.' }) }
        v.querySelectorAll('[data-cok]').forEach(function (b) { b.onclick = function () { var id = b.getAttribute('data-cok'); A.api('POST', '/v1/admin/amb/claims/' + id + '/approve', { hub: v.querySelector('[data-hub="' + id + '"]').value }).then(function (x) { if (x.ok) draw(); else alert('Not approved. Enter the hub like H7.') }) } });
        v.querySelectorAll('[data-cno]').forEach(function (b) { b.onclick = function () { A.api('POST', '/v1/admin/amb/claims/' + b.getAttribute('data-cno') + '/reject', {}).then(draw) } });
        $('auSw').onclick = function () { auSave(!AU.on, !!AU.requireSign) };
        $('auSg').onclick = function () { auSave(!!AU.on, !AU.requireSign) };
        var pos = null;
        function save(msg) { A.api('PUT', '/v1/admin/amb/clusters', { list: list }).then(function (r) { $('cm').textContent = r.ok ? (msg || 'Saved.') : 'Not saved: check the radius and location.'; }) }
        v.querySelectorAll('[data-rm]').forEach(function (b) { b.onclick = function () { list.splice(+b.getAttribute('data-rm'), 1); A.api('PUT', '/v1/admin/amb/clusters', { list: list }).then(draw) } });
        $('cpos').onclick = function () { $('cps').textContent = 'Finding...'; navigator.geolocation.getCurrentPosition(function (p) { pos = { lat: p.coords.latitude, lng: p.coords.longitude }; $('cps').textContent = 'Centre set: ' + pos.lat.toFixed(5) + ', ' + pos.lng.toFixed(5) }, function () { $('cps').textContent = 'Location not available. Allow it for this site.' }, { enableHighAccuracy: true, timeout: 20000 }) };
        $('cadd').onclick = function () { var id = $('cid').value.trim(), r = +$('crd').value; if (!id || !pos || !(r >= 0.1 && r <= 60)) { $('cm').textContent = 'Needs an id, a centre (use my location) and a radius.'; return } list.push({ id: id, name: $('cnm').value.trim() || id, lat: pos.lat, lng: pos.lng, radiusKm: r }); A.api('PUT', '/v1/admin/amb/clusters', { list: list }).then(function (x) { if (x.ok) draw(); else { list.pop(); $('cm').textContent = 'Not saved: id already used or bad values.' } }) };
        function dec(id, what) { var note = what === 'reject' ? (prompt('Reason (shown to the ambassador)') || '') : ''; A.api('POST', '/v1/admin/amb/subs/' + id + '/' + what, { note: note }).then(draw) }
        v.querySelectorAll('[data-ok]').forEach(function (b) { b.onclick = function () { dec(b.getAttribute('data-ok'), 'approve') } });
        v.querySelectorAll('[data-no]').forEach(function (b) { b.onclick = function () { dec(b.getAttribute('data-no'), 'reject') } });
      });
    }
    A.api('GET', '/v1/admin/amb/clusters').then(function (r) { list = r.ok ? r.data.list : []; draw() });
  };
  ADM.health = function (v) {
    stop(); v.innerHTML = '<p>Checking...</p>';
    function row(k, ok, note) { return '<div class="r" style="padding:7px 0;border-top:1px solid var(--line,#243040)"><span style="flex:0 0 22px">' + (ok ? '✓' : '✗') + '</span><span style="flex:1"><b>' + esc(k) + '</b>' + (note ? '<br><small>' + esc(note) + '</small>' : '') + '</span></div>' }
    Promise.all([A.api('GET', '/v1/admin/health'), fetch('/go/assets/vibe/tiles.json', { cache: 'no-cache' }).then(function (r) { return r.ok ? r.json() : null }).catch(function () { return null })]).then(function (x) {
      var r = x[0], t = x[1], R = [];
      if (!r.ok) { v.innerHTML = '<p>The API did not answer the system check (' + (r.status || 'no connection') + '). Either wano-api has not been rebuilt with the newest code, or you are not signed in as the admin.</p>'; return }
      var tiles = t && t.url && /\S/.test(t.url);
      R.push([ 'Map tiles address (real maps)', tiles, tiles ? '' : 'not set: every map falls back to the drawn one' ]);
      (r.data.rows || []).forEach(function (q) { R.push([q.k, q.ok, q.note]) });
      v.innerHTML = '<p>' + new Date(r.data.at).toLocaleString('en-GB') + '. ✗ means something is missing or not connected.</p>' + R.map(function (q) { return row(q[0], q[1], q[2]) }).join('') + '<div class="r" style="margin-top:12px"><button class="b" id="hcp">Copy as text</button></div>';
      $('hcp').onclick = function () { var txt = R.map(function (q) { return (q[1] ? 'OK  ' : 'BAD ') + q[0] + (q[2] ? ' - ' + q[2] : '') }).join('\n'); try { navigator.clipboard.writeText(txt); $('hcp').textContent = 'Copied' } catch (e) { $('hcp').textContent = 'Could not copy' } };
    });
  };
  ADM.ambfees = function (v) {
    stop();
    function ts(t) { return t ? new Date(t > 1e12 ? t : t * 1000).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) : '-' }
    A.api('GET', '/v1/admin/amb/fees').then(function (r) {
      if (!r.ok) { v.innerHTML = '<p>' + (r.status === 503 ? 'The places database is not connected to this Worker yet.' : 'Could not load the fees.') + '</p>'; return }
      var C = r.data.clusters || [];
      v.innerHTML = '<p>Every rent paid in a cluster puts 15% into the ambassador pool of that cluster, shared equally (7.5% each for two). When the first rent lands in a cluster, WANO returns the UGX 5,000 fee of each ambassador in full from its own revenue, on top of the share, and the share goes to the wallet, paid out automatically every two weeks. Total still to return: <b>UGX ' + fmt(r.data.owed) + '</b>.</p>'
        + (C.length ? C.map(function (c) { return '<div class="c"><b>' + esc(c.cluster) + '</b><small>' + c.count + ' finalist' + (c.count === 1 ? '' : 's') + ' · UGX ' + fmt(c.owed) + ' still owed</small>' + c.people.map(function (p) { return '<div class="r" style="margin-top:6px"><span style="flex:1">' + esc(p.id) + ' · ' + esc(p.email || p.phone || '') + '</span><span>' + (p.owed ? 'UGX ' + fmt(p.owed) + ' owed' : 'returned ' + ts(p.returned_at)) + '</span><button class="b" data-l="' + esc(p.id) + '">Lines</button></div><div id="L' + esc(p.id) + '"></div>' }).join('') + '</div>' }).join('') : '<div class="c">No selected finalists have paid yet.</div>')
        + '<div class="c"><b>Record rent paid in a cluster</b><small>Use this until business rent is collected through WANO automatically. The reference must be unique: sending it twice credits nothing the second time.</small><label class="fl"><span>Cluster (exactly as on the application)</span><input id="afC"></label><label class="fl"><span>Rent amount (UGX)</span><input id="afA" inputmode="numeric"></label><label class="fl"><span>Reference</span><input id="afR" placeholder="e.g. receipt number"></label><div class="r"><button class="b" id="afS">Credit back</button></div><div id="afM"></div></div>';
      A.api('GET', '/v1/admin/amb/payouts').then(function (q) { var P = (q.data || {}).payouts || [], el = document.createElement('div'); el.className = 'c'; el.innerHTML = '<b>Bi-weekly payouts (queued automatically)</b><small>Next payout day: ' + esc((q.data || {}).next || '-') + '. Pay each by mobile money, then mark it paid.</small>' + (P.length ? P.map(function (p) { return '<div class="r" style="margin-top:6px"><span style="flex:1">' + esc(p.email || p.applicant_id) + ' · ' + esc(p.cluster || '') + '<br><small>' + esc(p.cycle) + ' · ' + esc(p.phone || '') + '</small></span><span>UGX ' + fmt(p.amount) + '</span>' + (p.status === 'requested' ? '<button class="b" data-pp="' + esc(p.id) + '">Mark paid</button>' : '<span>paid</span>') + '</div>' }).join('') : '<small>No requests yet.</small>'); v.appendChild(el); el.querySelectorAll('[data-pp]').forEach(function (b) { b.onclick = function () { A.api('POST', '/v1/admin/amb/payouts/' + encodeURIComponent(b.getAttribute('data-pp')) + '/paid').then(function () { ADM.ambfees(v) }) } }) });
      v.querySelectorAll('[data-l]').forEach(function (b) { b.onclick = function () { var id = b.getAttribute('data-l'); A.api('GET', '/v1/admin/amb/fees/' + encodeURIComponent(id)).then(function (x) { var L = (x.data || {}).lines || []; $('L' + id).innerHTML = L.length ? L.map(function (l) { return '<small>' + ts(l.at) + ' · ' + esc(l.ref) + ' · UGX ' + fmt(l.amount) + '</small>' }).join('<br>') : '<small>Nothing credited yet.</small>' }) } });
      $('afS').onclick = function () { var o = { cluster: $('afC').value.trim(), amount: +$('afA').value.replace(/[^\d]/g, ''), ref: $('afR').value.trim() }; if (!o.cluster || !o.amount || !o.ref) { $('afM').textContent = 'Fill in all three.'; return } A.api('POST', '/v1/admin/amb/rent', o).then(function (x) { if (!x.ok) { $('afM').textContent = 'Not recorded.'; return } $('afM').textContent = x.data.total ? 'Pool UGX ' + fmt(x.data.pool) + ' shared by ' + x.data.shares.length + ': UGX ' + fmt(x.data.fee_returned) + ' returned as fee, UGX ' + fmt(x.data.to_wallets) + ' to wallets.' : 'Nothing credited: already recorded, or no selected and paid ambassador in that cluster.'; setTimeout(function () { ADM.ambfees(v) }, 1800) }) };
      A.api('GET', '/v1/admin/amb/config').then(function (q) {
        var C = q.data || {}, el = document.createElement('div'); el.className = 'c';
        el.innerHTML = '<b>Ambassador pay settings</b><small>' + (C.saved ? 'Saved by you.' : 'Not saved yet: showing the starting values.') + ' Pool = share of every business rent paid in a cluster, split equally between its ambassadors.</small>'
          + '<label class="fl"><span>Pool (% of each rent)</span><input id="acP" inputmode="decimal" value="' + (C.poolPct || 15) + '"></label><label class="fl"><span>Pay out every (days)</span><input id="acE" inputmode="numeric" value="' + (C.everyDays || 14) + '"></label><label class="fl"><span>First payout day (YYYY-MM-DD)</span><input id="acA" value="' + esc(C.anchor || '2027-01-10') + '"></label><button id="acS">Save settings</button> <small id="acM"></small>';
        v.appendChild(el);
        $('acS').onclick = function () { A.api('PUT', '/v1/admin/amb/config', { poolPct: +$('acP').value.replace(',', '.'), everyDays: +$('acE').value, anchor: $('acA').value.trim() }).then(function (x) { $('acM').textContent = x.ok ? 'Saved.' : 'Not saved: check the three values.' }) };
      });
      A.api('GET', '/v1/admin/geo/copy').then(function (q) {
        var C = q.data || {}, el = document.createElement('div'); el.className = 'c';
        var top = document.createElement('div'); top.className = 'c';
        top.innerHTML = '<b>Named places copy</b> <small>' + (C.done ? 'Finished.' : C.on ? 'Running.' : 'Switched off.') + ' Today: ' + (C.writesToday || 0) + ' written.</small><div class="r" style="margin-top:8px"><button class="b" id="gcIx">Speed up place search</button></div><small>The Worker builds this index by itself the first time a search needs it (one write per place, once). Tap to build it now, ideally in the last hour before the 03:00 reset. Searches never scan the whole table.</small><div class="r" style="margin-top:8px"><button class="b' + (C.on ? '' : ' p') + '" id="gcSw">' + (C.on ? 'Switch OFF' : 'Switch ON') + '</button></div><small id="gcSwM"></small>';
        v.insertBefore(top, v.firstChild);
        $('gcIx').onclick = function () { $('gcSwM').textContent = 'Building the index...'; A.api('POST', '/v1/admin/geo/index', {}).then(function (x) { $('gcSwM').textContent = x.ok && x.data && x.data.ok ? (x.data.done ? 'All 4 parts of the search index are built.' : 'Built part ' + x.data.band + '. Built: ' + (x.data.built || []).join(', ') + (x.data.remaining && x.data.remaining.length ? '. Still to build: ' + x.data.remaining.join(', ') + '. One part is built by itself each day just after the 03:00 reset.' : '.')) : 'Not built: ' + ((x.data && x.data.why) || 'the free daily write limit is probably used up; it retries after the reset'); }) };
        $('gcSw').onclick = function () { $('gcSwM').textContent = 'Saving...'; A.api('PUT', '/v1/admin/geo/copy', { on: !C.on, dailyWrites: +C.dailyWrites || 10000, dailyReads: +C.dailyReads || 300000, windowMin: C.windowMin != null ? +C.windowMin : 60, reserve: C.reserve != null ? +C.reserve : 7000, perTick: +C.perTick || 8000 }).then(function (x) { $('gcSwM').textContent = x.ok ? 'Saved. Reopen this screen to see it.' : 'Not saved.' }) };
        el.innerHTML = '<b>Copy named places into the app</b><small>' + (C.done ? 'Finished: every place is copied.' : (C.on ? 'Running' : 'Switched off') + '. Today: ' + (C.writesToday || 0) + ' written, ' + (C.readsToday || 0) + ' rows read. ' + (C.stopped || '')) + ' Writes are the limit, so start low, check the numbers tomorrow, then raise it.</small>'
          + '<label class="fl"><span>Copy is on (1 = yes, 0 = no)</span><input id="gcO" inputmode="numeric" value="' + (C.on ? 1 : 0) + '"></label><label class="fl"><span>Writes allowed per day</span><input id="gcW" inputmode="numeric" value="' + (C.dailyWrites || 10000) + '"></label><label class="fl"><span>Rows read allowed per day</span><input id="gcR" inputmode="numeric" value="' + (C.dailyReads || 300000) + '"></label><label class="fl"><span>Copy only in the last N minutes before the daily reset (0 = any time)</span><input id="gcN" inputmode="numeric" value="' + (C.windowMin != null ? C.windowMin : 60) + '"></label><label class="fl"><span>Writes per 5-minute run (500 to 20000)</span><input id="gcT" inputmode="numeric" value="' + (C.perTick || 8000) + '"></label><label class="fl"><span>Writes always kept free for the app</span><input id="gcV" inputmode="numeric" value="' + (C.reserve != null ? C.reserve : 7000) + '"></label><button id="gcS">Save copy settings</button> <small id="gcM"></small>';
        v.appendChild(el);
        $('gcS').onclick = function () { A.api('PUT', '/v1/admin/geo/copy', { on: $('gcO').value.trim() === '1', dailyWrites: +$('gcW').value.replace(/[^\d]/g, ''), dailyReads: +$('gcR').value.replace(/[^\d]/g, ''), windowMin: +$('gcN').value.replace(/[^\d]/g, ''), reserve: +$('gcV').value.replace(/[^\d]/g, ''), perTick: +$('gcT').value.replace(/[^\d]/g, '') }).then(function (x) { $('gcM').textContent = x.ok ? 'Saved.' : 'Not saved: writes 100 to 100000, reads 1000 to 4000000.' }) };
      });
      A.api('GET', '/v1/admin/bizrent').then(function (q) {
        var T = ((q.data || {}).cfg || {}).tiers || {}, el = document.createElement('div'); el.className = 'c';
        el.innerHTML = '<b>Business rent per day (UGX)</b><small>Set by you, never fixed in code. 0 means not set yet and that tier cannot pay rent. Every rent a business pays feeds its cluster ambassadors.</small>'
          + ['base', 'growth', 'professional', 'enterprise'].map(function (k) { return '<label class="fl"><span>' + k + '</span><input id="br_' + k + '" inputmode="numeric" value="' + (T[k] || 0) + '"></label>' }).join('') + '<button id="brS">Save rent</button> <small id="brM"></small>'
          + '<hr><b>Put a business in a cluster</b><small>Its rent then credits that cluster ambassadors. Cluster exactly as on the applications.</small><label class="fl"><span>Business ID</span><input id="bcI"></label><label class="fl"><span>Cluster</span><input id="bcC"></label><button id="bcS">Save cluster</button> <small id="bcM"></small>';
        v.appendChild(el);
        $('brS').onclick = function () { var t = {}; ['base', 'growth', 'professional', 'enterprise'].forEach(function (k) { t[k] = +$('br_' + k).value.replace(/[^\d]/g, '') }); A.api('PUT', '/v1/admin/bizrent', { tiers: t }).then(function (x) { $('brM').textContent = x.ok ? 'Saved.' : 'Not saved.' }) };
        $('bcS').onclick = function () { var i = $('bcI').value.trim(); if (!i) return; A.api('PUT', '/v1/admin/bizrent/biz/' + encodeURIComponent(i), { cluster: $('bcC').value.trim() }).then(function (x) { $('bcM').textContent = x.ok ? 'Saved.' : x.status === 404 ? 'No such business.' : 'Not saved.' }) };
      });
    });
  };
  ADM.places = function self(v) {
    stop();
    A.api('GET', '/v1/admin/geo/misses').then(function (r) {
      var L = (r.data || {}).misses || [], N = (r.data || {}).places || 0, ko = PK.map(function (k) { return '<option value="' + k[0] + '">' + k[1] + '</option>' }).join('');
      v.innerHTML = '<p>Words people typed in Go that matched no place. Most-searched first. Stand at the place and tap <b>I am here</b>, or add it at the spot the person was standing when they searched. ' + fmt(N) + ' named places are on the map so far.' + ((r.data || {}).loading ? ' The places already stored in your locality database are still being copied in, a few hundred every five minutes, within the free daily write limit.' : '') + '</p>'
        + (L.length ? L.map(function (d, i) { return '<div class="c"><b>' + esc(d.q) + '</b><small>searched ' + fmt(d.n) + ' time' + (d.n === 1 ? '' : 's') + ' · last ' + ago(d.last) + (d.area ? ' · near ' + esc(d.area) : '') + '</small><div class="r" style="margin-top:8px"><select data-k="' + i + '" aria-label="What kind of place">' + ko + '</select></div><div class="r" style="margin-top:8px"><button class="b p" data-here="' + i + '">I am here</button>' + (d.lat != null ? '<button class="b" data-at="' + i + '">Add where they searched</button>' : '') + '<button class="b" data-no="' + i + '">Not a place</button></div></div>' }).join('') : '<div class="c"><small>Nothing missing right now.</small></div>')
        + '<div class="c"><b>Add a place that nobody searched for yet</b><label class="fl"><span>Name</span><input id="gpN" placeholder="Raynor Junior School"></label><label class="fl"><span>Area (found from your location; type only if it is wrong)</span><input id="gpA" placeholder="Finding where you are..."></label><div class="r" style="margin-top:8px"><select id="gpK" aria-label="What kind of place">' + ko + '</select></div><div class="r" style="margin-top:8px"><button class="b p" id="gpGo">I am here</button></div><small id="gpM"></small></div>'
        + '<div class="c"><b>Find or remove a place</b><label class="fl"><span>Search</span><input id="gpQ" placeholder="shell kawempe"></label><div id="gpR"></div></div>';
      function add(body, done) { A.api('POST', '/v1/admin/geo/places', body).then(function (x) { if (!x.ok) { var e = (x.data || {}).error; return W.alert(e === 'bad_location' ? 'That spot is outside Uganda. Check your location.' : e === 'bad_name' ? 'Type the place name first.' : 'Not saved. Try again.') } done(x.data || {}) }) }
      function here(cb) { if (!W.navigator || !navigator.geolocation) return W.alert('This phone will not share its location here.'); navigator.geolocation.getCurrentPosition(function (p) { cb(p.coords.latitude, p.coords.longitude, p.coords.accuracy) }, function () { W.alert('Could not get your location. Allow location for this page and try again.') }, { enableHighAccuracy: true, timeout: 20000, maximumAge: 0 }) }
      v.querySelectorAll('[data-here]').forEach(function (b) { b.onclick = function () { var d = L[+b.getAttribute('data-here')], kind = v.querySelector('[data-k="' + b.getAttribute('data-here') + '"]').value, nm = W.prompt('Name of the place as people say it:', d.q); if (!nm) return; here(function (la, lo, ac) { if (ac > 80 && !W.confirm('Your phone is only sure to about ' + Math.round(ac) + ' m. Add it anyway?')) return; add({ name: nm, kind: kind, lat: la, lng: lo, area: d.area || ((W.WANO_HERE && W.WANO_HERE.village) ? W.WANO_HERE.village + (W.WANO_HERE.district ? ', ' + W.WANO_HERE.district : '') : ''), miss: d.q }, function () { self(v) }) }) } });
      v.querySelectorAll('[data-at]').forEach(function (b) { b.onclick = function () { var d = L[+b.getAttribute('data-at')], kind = v.querySelector('[data-k="' + b.getAttribute('data-at') + '"]').value, nm = W.prompt('Name of the place as people say it:', d.q); if (!nm) return; if (!W.confirm('This puts the place where the person was when they searched, which may be a few hundred metres off. Add it?')) return; add({ name: nm, kind: kind, lat: d.lat, lng: d.lng, area: d.area || '', miss: d.q }, function () { self(v) }) } });
      v.querySelectorAll('[data-no]').forEach(function (b) { b.onclick = function () { var d = L[+b.getAttribute('data-no')]; A.api('POST', '/v1/admin/geo/misses/dismiss', { q: d.q }).then(function () { self(v) }) } });
      function autoArea() { var h = W.WANO_HERE, a = v.querySelector('#gpA'); if (!a) return; if (h && h.village) { var t = h.village + (h.district ? ', ' + h.district : ''); if (!a.value || a.getAttribute('data-auto') === a.value) { a.value = t; a.setAttribute('data-auto', t) } } else if (!a.value) a.placeholder = 'Waiting for your location. Allow it when asked.' }
      autoArea(); W.addEventListener('wano:place', autoArea); setTimeout(autoArea, 2500);
      v.querySelector('#gpGo').onclick = function () { var nm = v.querySelector('#gpN').value.trim(); if (nm.length < 2) return W.alert('Type the place name first.'); here(function (la, lo) { add({ name: nm, kind: v.querySelector('#gpK').value, lat: la, lng: lo, area: v.querySelector('#gpA').value.trim() }, function (x) { v.querySelector('#gpM').textContent = x.already ? 'Already on the map.' : 'Added.'; v.querySelector('#gpN').value = ''; }) }) };
      var qi = v.querySelector('#gpQ'), tm = null; qi.oninput = function () { clearTimeout(tm); tm = setTimeout(function () { var q = qi.value.trim(); if (q.length < 2) { v.querySelector('#gpR').innerHTML = ''; return } A.api('GET', '/v1/admin/geo/places?q=' + encodeURIComponent(q)).then(function (x) { var P = (x.data || {}).places || []; v.querySelector('#gpR').innerHTML = P.length ? P.map(function (p) { return '<div class="r" style="margin-top:8px;justify-content:space-between"><span>' + esc(p.name) + '<small> ' + esc(p.label) + (p.area ? ' · ' + esc(p.area) : '') + '</small></span><button class="b" data-del="' + esc(p.id) + '">Remove</button></div>' }).join('') : '<small>No place by that name.</small>'; v.querySelectorAll('[data-del]').forEach(function (b) { b.onclick = function () { if (!W.confirm('Remove this place from the map?')) return; A.api('DELETE', '/v1/admin/geo/places/' + b.getAttribute('data-del')).then(function () { qi.oninput() }) } }) }) }, 250) };
    })
  };
})(window, document);
