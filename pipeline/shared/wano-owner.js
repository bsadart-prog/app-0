/* WanoOwner: list your business, keep it up to date, and send the documents WANO checks. Everything is a pick except the business name, the phone number and a video link.
   Loaded only when someone opens it (from the account sheet), so it costs nothing at start-up. Needs WanoAccount and WanoImage. */
(function (W, D) {
  'use strict';
  if (W.WanoOwner) return;
  var DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'], LET = 'MTWTFSU', PHONE = /^(\+?256|0)7\d{8}$/;
  var cache = {}, S = null, root = null, step = 0, docs = [], view = 'mine', listCache = [];
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] }) }
  function base() { return W.WANO_API || 'https://wano-api.wanoapp.workers.dev' }
  function api(m, p, b) { return W.WanoAccount.api(m, p, b) }
  function j(u) { return cache[u] || (cache[u] = fetch(u).then(function (r) { if (!r.ok) throw 0; return r.json() }).catch(function () { delete cache[u]; return null })) }
  function $(s, r) { return (r || root).querySelector(s) }

  /* ---------- look: soft fills, no outlines, Figtree, follows the app's light/dark ---------- */
  function css() {
    if (D.getElementById('woCss')) return; var s = D.createElement('style'); s.id = 'woCss';
    s.textContent = '.wo{position:fixed;inset:0;z-index:95;display:flex;flex-direction:column;background:var(--bg-deep,#0b0f14);color:var(--ink,#eef7f4);font-family:Figtree,system-ui,sans-serif;animation:woIn .28s both}@keyframes woIn{from{opacity:0;transform:translateY(14px)}}' +
      '.wo *{box-sizing:border-box}.wo-top{display:flex;align-items:center;gap:12px;padding:calc(env(safe-area-inset-top,0px) + 12px) 14px 8px;flex:none}.wo-top b{font-weight:500;font-size:17px;flex:1}.wo-x{width:46px;height:46px;border:0;border-radius:16px;font:inherit;font-size:24px;color:inherit;background:rgba(120,200,180,.16)}' +
      '.wo-bar{height:5px;margin:2px 16px 0;border-radius:9px;background:rgba(120,200,180,.14);overflow:hidden}.wo-bar i{display:block;height:100%;border-radius:9px;background:rgba(80,220,190,.8);transition:width .3s}' +
      '.wo-sc{flex:1;overflow-y:auto;-webkit-overflow-scrolling:touch;padding:14px 16px calc(env(safe-area-inset-bottom,0px) + 120px)}.wo h2{font-size:24px;line-height:1.15;font-weight:600;letter-spacing:-.02em;margin:6px 0 4px}.wo p.s{margin:0 0 16px;opacity:.7;font-size:15px;line-height:1.45}' +
      '.wo label{display:block;font-size:12.5px;letter-spacing:.05em;text-transform:uppercase;opacity:.65;margin:16px 0 7px}' +
      '.wo input,.wo select,.wo textarea{width:100%;min-height:52px;border:0;border-radius:16px;padding:0 16px;font:inherit;font-size:16px;color:inherit;background:rgba(120,200,180,.12);outline:0;-webkit-appearance:none;appearance:none}.wo textarea{padding:14px 16px;min-height:110px;resize:none;line-height:1.45}.wo select{background-image:url("data:image/svg+xml,%3Csvg xmlns=%27http://www.w3.org/2000/svg%27 viewBox=%270 0 24 24%27%3E%3Cpath d=%27M6 9l6 6 6-6%27 fill=%27none%27 stroke=%27%2398b8ae%27 stroke-width=%272.4%27 stroke-linecap=%27round%27/%3E%3C/svg%3E");background-repeat:no-repeat;background-position:right 14px center;background-size:20px;padding-right:44px}.wo select:disabled{opacity:.45}.wo select option{color:#10201b;background:#fff}' +
      '.wo input:focus,.wo select:focus,.wo textarea:focus{background:rgba(120,200,180,.2)}.wo-row{display:flex;gap:10px}.wo-row>*{flex:1;min-width:0}' +
      '.wo-days{display:flex;gap:7px;flex-wrap:wrap}.wo-d{flex:1 0 12%;min-width:44px;min-height:48px;border:0;border-radius:14px;font:inherit;font-size:14px;color:inherit;background:rgba(120,200,180,.12)}.wo-d.on{background:rgba(80,220,190,.55);font-weight:600}' +
      '.wo-q{display:flex;gap:8px;flex-wrap:wrap;margin-top:10px}.wo-q button,.wo-g{min-height:44px;border:0;border-radius:99px;padding:0 16px;font:inherit;font-size:14px;color:inherit;background:rgba(120,200,180,.14)}.wo-q button.on{background:rgba(80,220,190,.5)}' +
      '.wo-pv{margin-top:16px;padding:14px 16px;border-radius:16px;background:rgba(120,200,180,.08);font-size:15px;line-height:1.45}' +
      '.wo-ph{display:grid;grid-template-columns:repeat(3,1fr);gap:9px}.wo-t{position:relative;aspect-ratio:1;border:0;border-radius:18px;padding:0;overflow:hidden;font:inherit;color:inherit;background:rgba(120,200,180,.12);display:grid;place-items:center;font-size:30px}.wo-t img{position:absolute;inset:0;width:100%;height:100%;object-fit:cover}.wo-t small{position:absolute;left:6px;right:6px;bottom:6px;font-size:11.5px;text-align:center;border-radius:99px;padding:3px 0;background:rgba(0,0,0,.55);color:#fff}.wo-t.lg{aspect-ratio:auto;width:96px;height:96px;border-radius:26px}.wo-t b{position:absolute;top:5px;right:5px;width:28px;height:28px;border-radius:50%;background:rgba(0,0,0,.6);color:#fff;display:grid;place-items:center;font-weight:400;font-size:17px}' +
      '.wo-card{display:flex;align-items:center;gap:14px;padding:14px;margin:0 0 10px;border-radius:22px;background:rgba(120,200,180,.1)}.wo-card .lg{flex:none;width:62px;height:62px;border-radius:18px;overflow:hidden;background:rgba(120,200,180,.16);display:grid;place-items:center;font-size:24px;font-weight:600}.wo-card .lg img{width:100%;height:100%;object-fit:cover}.wo-card div.m{flex:1;min-width:0}.wo-card b{display:block;font-weight:500;font-size:17px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.wo-card small{display:block;opacity:.7;font-size:13.5px;margin-top:3px}' +
      '.wo-chip{display:inline-block;padding:5px 11px;border-radius:99px;font-size:12.5px;background:rgba(120,200,180,.16);margin-top:7px}.wo-chip.ok{background:rgba(80,220,190,.45)}.wo-chip.no{background:rgba(255,120,110,.3)}.wo-chip.wt{background:rgba(255,200,90,.28)}' +
      '.wo-doc{padding:14px;margin:0 0 10px;border-radius:20px;background:rgba(120,200,180,.1)}.wo-doc b{font-weight:500;display:block;font-size:16px}.wo-doc small{display:block;opacity:.7;margin:3px 0 8px;font-size:13.5px;line-height:1.4}.wo-doc button{min-height:44px;border:0;border-radius:99px;padding:0 18px;font:inherit;font-size:14.5px;color:inherit;background:rgba(80,220,190,.4);margin-top:4px}' +
      '.wo-foot{position:fixed;left:12px;right:12px;bottom:calc(env(safe-area-inset-bottom,0px) + 14px);z-index:96;display:flex;gap:8px;padding:8px;border-radius:26px;background:color-mix(in srgb,var(--bg-deep,#0b0f14) 84%,transparent);backdrop-filter:blur(14px);box-shadow:0 10px 30px -10px rgba(0,0,0,.5)}.wo-foot button{flex:1;min-height:52px;border:0;border-radius:99px;font:inherit;font-size:16px;font-weight:500;color:inherit;background:rgba(120,200,180,.16)}.wo-foot .p{flex:1.6;background:rgba(80,220,190,.55)}.wo-foot button:disabled{opacity:.5}' +
      '.wo-pg{height:8px;border-radius:6px;background:rgba(255,255,255,.12);overflow:hidden;margin-bottom:6px}.wo-pg i{display:block;height:100%;background:currentColor;transition:width .2s}.wo-msg{margin-top:12px;font-size:14.5px;min-height:20px;color:#ff9d93}.wo-ok{color:inherit;opacity:.85}.wo-empty{padding:26px 6px;text-align:center;opacity:.7;line-height:1.5}';
    D.head.appendChild(s);
  }

  /* ---------- hours ---------- */
  function t12(t) { var h = +t.slice(0, 2), m = t.slice(3); return (h % 12 || 12) + (m === '00' ? '' : ':' + m) + (h < 12 ? 'am' : 'pm') }
  function timeOpts(sel) { var o = ''; for (var h = 4; h < 24; h++) for (var m = 0; m < 60; m += 30) { var v = ('0' + h).slice(-2) + ':' + ('0' + m).slice(-2); o += '<option value="' + v + '"' + (v === sel ? ' selected' : '') + '>' + t12(v) + '</option>' } return o }
  function dayText(d) {
    var on = d.map(function (x, i) { return x ? i : -1 }).filter(function (i) { return i >= 0 }); if (!on.length) return '';
    if (on.length === 7) return 'Every day'; var runs = [], a = on[0], b = on[0];
    for (var k = 1; k <= on.length; k++) { if (on[k] === b + 1) { b = on[k]; continue } runs.push([a, b]); a = b = on[k] }
    return runs.map(function (r) { return r[0] === r[1] ? DAYS[r[0]] : r[1] === r[0] + 1 ? DAYS[r[0]] + ', ' + DAYS[r[1]] : DAYS[r[0]] + '–' + DAYS[r[1]] }).join(', ');
  }
  function hoursText() { var d = dayText(S.days); if (!d) return ''; return d + ' · ' + (S.all ? 'Open 24 hours' : t12(S.open) + '–' + t12(S.close)) }
  function hz() { var z = S.days.map(function (x, i) { return x ? LET[i] : '-' }).join(''); return z + '|' + (S.all ? '24h' : S.open + '-' + S.close) }
  function fromHz(z) { var o = { days: [1, 1, 1, 1, 1, 1, 0], open: '08:00', close: '18:00', all: false }; if (!z) return o; var p = z.split('|'); o.days = p[0].split('').map(function (c) { return c === '-' ? 0 : 1 }); if (p[1] === '24h') o.all = true; else { var t = p[1].split('-'); o.open = t[0]; o.close = t[1] } return o }

  /* ---------- state ---------- */
  function blank() { var h = fromHz(''); return { id: null, name: '', hub: '', cat: '', role: '', district: '', sub: '', village: '', lat: null, lng: null, days: h.days, open: h.open, close: h.close, all: false, phone: '', about: '', aboutTouched: false, logo: '', media: [], yt: '' } }
  function fromBiz(b) {
    var h = fromHz(b.hz), s = blank(); s.id = b.id; s.name = b.name; s.hub = b.hub; s.cat = b.cat; s.role = b.role || ''; s.district = b.district || ''; s.sub = b.sub || ''; s.village = b.village || ''; s.lat = b.lat; s.lng = b.lng;
    s.days = h.days; s.open = h.open; s.close = h.close; s.all = h.all; s.phone = b.phone || ''; s.about = b.about || ''; s.aboutTouched = !!b.about; s.logo = b.logo || '';
    (b.media || []).forEach(function (m) { if (/^yt:/.test(m)) s.yt = 'https://youtu.be/' + m.slice(3); else s.media.push(m) }); return s;
  }
  function mediaUrl(ref, thumb) { return /^m:M-/.test(ref) ? base() + '/v1/media/' + ref.slice(2) + (thumb ? 'T' : '') : ref }
  function autoAbout() {
    var cat = catOf(), role = cat && cat.roles.filter(function (r) { return r[0] === S.role })[0], where = [S.village, S.district].filter(Boolean).join(', ');
    return (S.name || 'This business') + (role ? ' is a ' + role[1].toLowerCase().replace(/^core operations$/, (cat.name + ' business').toLowerCase()) : '') + (where ? ' in ' + where : '') + '.' + (hoursText() ? ' Open ' + hoursText().replace(' · ', ', ') + '.' : '');
  }
  function catOf() { var h = cache.hubs && cache.hubs.filter(function (x) { return x.id === S.hub })[0]; return h && h.cats.filter(function (c) { return c.id === S.cat })[0] }

  /* ---------- shell ---------- */
  function mount(title, body, foot, prog) {
    root.innerHTML = '<div class="wo-top"><button type="button" class="wo-x" data-a="close" aria-label="Close">×</button><b>' + esc(title) + '</b></div>' + (prog == null ? '' : '<div class="wo-bar"><i style="width:' + prog + '%"></i></div>') + '<div class="wo-sc">' + body + '</div>' + (foot ? '<div class="wo-foot">' + foot + '</div>' : '');
  }
  function open() {
    if (!W.WanoAccount) return;
    W.WanoAccount.ensure(function () {
      css(); if (root) root.remove(); root = D.createElement('div'); root.className = 'wo'; root.setAttribute('role', 'dialog'); D.body.appendChild(root);
      root.addEventListener('click', onClick); root.addEventListener('change', onChange); root.addEventListener('input', onInput);
      Promise.all([j('/home/hubs.json'), j('/home/requirements.json')]).then(function (r) { cache.hubs = r[0] && r[0].hubs; cache.req = r[1]; mine() });
    });
  }
  function closeAll() { if (root) { root.remove(); root = null } }

  /* ---------- my businesses ---------- */
  function mine() {
    mount('My businesses', '<div class="wo-empty">Loading…</div>', '');
    var notesP = api('GET', '/v1/notes').then(function (r) { return (r.ok && r.data && r.data.notes) || [] }, function () { return [] });
    api('GET', '/v1/businesses/mine').then(function (r) {
      if (!root) return; var list = (r.data && r.data.businesses) || [];
      Promise.all(list.map(function (b) { return api('GET', '/v1/businesses/' + b.id + '/docs').then(function (d) { b._docs = (d.data && d.data.docs) || [] }) })).then(function () {
        if (!root) return;
        var h = list.map(function (b) {
          var need = ((cache.req && cache.req.cats[b.cat]) || []).filter(function (x) { return x[1] === 'req' }), have = need.filter(function (x) { return b._docs.some(function (d) { return d.kind === x[0] }) }).length;
          var chip = b.verified ? '<span class="wo-chip ok">Verified by WANO</span>' : have >= need.length && need.length ? '<span class="wo-chip wt">Documents with the WANO team</span>' : '<span class="wo-chip">Get verified, optional: ' + have + ' of ' + need.length + ' added</span>';
          return '<div class="wo-card"><div class="lg">' + (b.logo ? '<img alt="" src="' + esc(mediaUrl(b.logo, true)) + '">' : esc(b.name.charAt(0).toUpperCase())) + '</div><div class="m"><b>' + esc(b.name) + '</b><small>' + esc([b.village, b.district].filter(Boolean).join(', ')) + '</small>' + chip + '<div class="wo-q"><button type="button" data-a="edit" data-id="' + b.id + '">Edit</button><button type="button" data-a="docs" data-id="' + b.id + '">Documents</button><button type="button" data-a="ann" data-id="' + b.id + '">Announce</button></div></div></div>';
        }).join('');
        listCache = list; view = 'mine';
        notesP.then(function (ns) { if (!root || view !== 'mine' || !ns.length) return; var un = ns.filter(function (n) { return !n.read }); var box = $('.wo-sc'); if (!box) return;
          box.insertAdjacentHTML('afterbegin', '<h2 style="font-size:18px;margin:0 0 8px">Messages from WANO</h2>' + ns.slice(0, 5).map(function (n) { return '<div class="wo-doc" style="' + (n.read ? '' : 'background:rgba(80,220,190,.2)') + '"><b>' + esc(n.title) + '</b><small>' + esc(n.text) + '</small></div>' }).join('') + '<div style="height:8px"></div>');
          if (un.length) api('POST', '/v1/notes/read', {}) });
        mount('My businesses', (h || '<div class="wo-empty">You have not listed a business yet.<br>It takes about three minutes and almost everything is a pick.</div>'), '<button type="button" class="p" data-a="new">List a business</button>');
      });
    });
  }

  /* ---------- the steps ---------- */
  var STEPS = ['What is it?', 'Where is it?', 'When are you open?', 'How people reach you', 'Show it off'];
  function go(n) { step = n; draw() }
  function draw() {
    var f = '<button type="button" data-a="back">Back</button><button type="button" class="p" data-a="next">' + (step === 4 ? (S.id ? 'Save changes' : 'Create listing') : 'Next') + '</button>', body = '', t = STEPS[step], pr = Math.round((step + 1) / 6 * 100);
    view = 'wizard';
    if (step === 0) body = s0(); else if (step === 1) body = s1(); else if (step === 2) body = s2(); else if (step === 3) body = s3(); else body = s4();
    mount(S.id ? 'Edit ' + S.name : 'List your business', '<h2>' + t + '</h2>' + body + '<div class="wo-msg" id="woM"></div>', f, pr);
    if (step === 1) geoFill();
  }
  function opt(v, t, sel) { return '<option value="' + esc(v) + '"' + (sel ? ' selected' : '') + '>' + esc(t) + '</option>' }
  function s0() {
    var hubs = (cache.hubs || []), h = hubs.filter(function (x) { return x.id === S.hub })[0], c = catOf();
    return '<p class="s">Only the name is typed. Everything else is a pick.</p><label>Business name</label><input id="woN" maxlength="60" autocomplete="off" value="' + esc(S.name) + '" placeholder="e.g. Mama Joy Duuka">' +
      '<label>What kind of business</label><select id="woH"' + (S.id ? ' disabled' : '') + '>' + opt('', 'Choose one', !S.hub) + hubs.map(function (x) { return opt(x.id, x.name, x.id === S.hub) }).join('') + '</select>' +
      '<label>Which category</label><select id="woC"' + (S.id || !h ? ' disabled' : '') + '>' + opt('', h ? 'Choose one' : 'Pick the kind first', !S.cat) + (h ? h.cats.map(function (x) { return opt(x.id, x.name, x.id === S.cat) }).join('') : '') + '</select>' +
      '<label>What best describes you</label><select id="woR"' + (!c ? ' disabled' : '') + '>' + opt('', c ? 'Choose one' : 'Pick the category first', !S.role) + (c ? c.roles.map(function (x) { return opt(x[0], x[1], x[0] === S.role) }).join('') : '') + '</select>';
  }
  function s1() {
    return '<p class="s">Pick your area. People nearby find you by it.</p><button type="button" class="wo-g" data-a="here">Use my location</button><label>District</label><select id="woD"><option>Loading…</option></select><label>Sub-county or division</label><select id="woS" disabled></select><label>Village or neighbourhood</label><select id="woV" disabled></select>' +
      '<div class="wo-pv" id="woPin">' + (S.lat != null ? 'Your pin is set.' : 'No pin yet. A pin lets customers tap Directions. Stand at your business and tap Use my location.') + '</div>';
  }
  function s2() {
    var q = function (id, t) { return '<button type="button" data-a="pre" data-p="' + id + '">' + t + '</button>' };
    return '<p class="s">Pick your days and your hours.</p><label>Days open</label><div class="wo-days">' + DAYS.map(function (d, i) { return '<button type="button" class="wo-d' + (S.days[i] ? ' on' : '') + '" data-a="day" data-i="' + i + '">' + d + '</button>' }).join('') + '</div>' +
      '<div class="wo-q">' + q('all', 'Every day') + q('mf', 'Mon to Fri') + q('ms', 'Mon to Sat') + '</div>' +
      '<div class="wo-q"><button type="button" class="' + (S.all ? 'on' : '') + '" data-a="all">Open 24 hours</button></div>' +
      (S.all ? '' : '<div class="wo-row"><div><label>Opens</label><select id="woO">' + timeOpts(S.open) + '</select></div><div><label>Closes</label><select id="woCl">' + timeOpts(S.close) + '</select></div></div>') +
      '<div class="wo-pv" id="woHp">' + esc(hoursText() || 'Pick at least one day') + '</div>';
  }
  function s3() {
    if (!S.aboutTouched) S.about = autoAbout();
    return '<p class="s">Customers call this number. It is not shown until they open your business.</p><label>Phone number</label><input id="woP" inputmode="tel" autocomplete="off" value="' + esc(S.phone) + '" placeholder="0772 123 456">' +
      '<label>About your business</label><textarea id="woA" maxlength="600">' + esc(S.about) + '</textarea><div class="wo-q"><button type="button" data-a="reabout">Write it again for me</button></div>';
  }
  function tile(ref, k) { return '<button type="button" class="wo-t" data-a="rm" data-k="' + k + '" aria-label="Remove photo"><img alt="" src="' + esc(mediaUrl(ref, true)) + '"><b>×</b></button>' }
  function s4() {
    return '<p class="s">A logo and a few clear photos make people trust you faster. All optional now; you can add them later.</p><label>Logo or profile picture</label>' +
      '<button type="button" class="wo-t lg" data-a="logo">' + (S.logo ? '<img alt="" src="' + esc(mediaUrl(S.logo, true)) + '">' : '+') + '</button>' +
      '<label>Photos of your business (up to ' + maxPh() + ')</label><div class="wo-ph">' + S.media.map(tile).join('') + (S.media.length < maxPh() ? '<button type="button" class="wo-t" data-a="photo">+</button>' : '') + '</div><p class="s">You can pick many photos at once. ' + S.media.length + ' of ' + maxPh() + ' added.</p>';
  }

  /* ---------- geography from WANO's own locality files ---------- */
  function geoFill() {
    var D1 = $('#woD'), S1 = $('#woS'), V1 = $('#woV');
    j('/home/geo/index.json').then(function (ix) {
      if (!root || !D1) return;
      if (!ix || !ix.d) { D1.innerHTML = opt('', 'Areas are not available right now'); D1.disabled = true; return }
      D1.innerHTML = opt('', 'Choose your district', !S.district) + ix.d.map(function (d) { return opt(d.n, d.n, d.n === S.district) }).join('');
      if (S.district) subs(ix.d.filter(function (d) { return d.n === S.district })[0]);
    });
    function subs(d) {
      if (!d) return; j('/home/geo/' + d.f + '.json').then(function (g) {
        if (!g || !root) return; S1.disabled = false; S1.innerHTML = opt('', 'Choose one', !S.sub) + g.s.map(function (s) { return opt(s.n, s.n, s.n === S.sub) }).join(''); S1._g = g;
        if (S.sub) vil(g);
      });
    }
    function vil(g) {
      var s = g.s.filter(function (x) { return x.n === S.sub })[0]; if (!s) return; V1.disabled = false;
      V1.innerHTML = opt('', 'Choose one', !S.village) + s.v.map(function (v) { return opt(v[0], v[0], v[0] === S.village) }).join(''); V1._s = s;
    }
    D1.onchange = function () { S.district = D1.value; S.sub = ''; S.village = ''; S1.innerHTML = ''; V1.innerHTML = ''; S1.disabled = V1.disabled = true; if (!S.district) return; j('/home/geo/index.json').then(function (ix) { subs(ix.d.filter(function (d) { return d.n === S.district })[0]) }) };
    S1.onchange = function () { S.sub = S1.value; S.village = ''; V1.innerHTML = ''; V1.disabled = true; if (S.sub && S1._g) vil(S1._g) };
    V1.onchange = function () { S.village = V1.value; var s = V1._s, v = s && s.v.filter(function (x) { return x[0] === S.village })[0]; if (v && v[1] != null && S.lat == null) { S.lat = v[1]; S.lng = v[2]; pin('Pin set from your village. Use my location for the exact spot.') } };
  }
  function pin(t) { var e = $('#woPin'); if (e) e.textContent = t }
  function here() {
    if (!navigator.geolocation) return pin('This phone cannot share its location.');
    pin('Finding you…');
    navigator.geolocation.getCurrentPosition(function (p) {
      S.lat = +p.coords.latitude.toFixed(6); S.lng = +p.coords.longitude.toFixed(6); pin('Your pin is set.');
      var h = W.WanoPlace && W.WanoPlace.here; if (h && h.district && !S.district) { S.district = h.district; S.sub = h.subcounty || ''; S.village = h.village || ''; draw() }
    }, function () { pin('We could not get your location. Allow location for WANO, or pick your area from the lists.') }, { enableHighAccuracy: true, timeout: 12000, maximumAge: 60000 });
  }

  /* ---------- saving ---------- */
  function msg(t, ok) { var e = $('#woM'); if (e) { e.className = 'wo-msg' + (ok ? ' wo-ok' : ''); e.textContent = t || '' } }
  var ERR = { bad_name: 'Give the business a name of at least two letters.', bad_phone: 'That phone number does not look right. Use a Ugandan mobile number like 0772 123 456.', bad_media: 'One of the photos or the video link could not be used.', too_large: 'That picture is too big to send. Try a different one.', bad_size: 'That picture is too big to send. Try a different one.', bad_file: 'That file type is not supported. Use a JPG, PNG or WebP picture.', rate_limited: 'You have done a lot just now. Try again in a little while.', too_many: 'You already have the most businesses one person can list.', offline: 'There is no connection. Check your data and try again.', bad_hours: 'Those hours could not be used. Pick them again.' };
  function check() {
    if (step === 0) { if ((S.name || '').trim().length < 2) return 'Type the business name.'; if (!S.hub) return 'Pick the kind of business.'; if (!S.cat) return 'Pick the category.'; if (!S.role) return 'Pick what best describes you.' }
    if (step === 1) { if (!S.district) return 'Pick your district.'; var sb = $('#woS'); if (!S.sub && sb && sb.options.length > 1) return 'Pick your sub-county or division.' }
    if (step === 2) { if (!S.days.some(Boolean)) return 'Pick at least one day.'; if (!S.all && S.close <= S.open) return 'Closing time must be after opening time.' }
    if (step === 3) { var p = S.phone.replace(/[\s-]/g, ''); if (!PHONE.test(p)) return ERR.bad_phone }
    return '';
  }
  function body() {
    var m = S.media.slice(); if (S.yt) m.push(S.yt);
    return { name: S.name.trim(), role: S.role, area: S.sub, sub: S.sub, village: S.village, district: S.district, hours: hoursText(), hz: hz(), phone: S.phone.replace(/[\s-]/g, ''), about: S.about.trim(), media: m, logo: S.logo || '', ...(S.lat != null ? { lat: S.lat, lng: S.lng } : {}) };
  }
  function save() {
    var b = body(), wasNew = !S.id, btn = $('[data-a=next]'); if (btn) btn.disabled = true; msg('Saving…', true);
    var req = S.id ? api('PUT', '/v1/businesses/' + S.id, b) : api('POST', '/v1/businesses', { hub: S.hub, cat: S.cat, ...b });
    req.then(function (r) {
      if (!root) return; if (btn) btn.disabled = false;
      if (!r.ok) { msg(ERR[(r.data || {}).error] || 'We could not save that. Check your connection and try again.'); return }
      S.id = r.data.id; documents(wasNew);
    });
  }

  /* ---------- announcements: one line from the business, mosque or church that shows on the landing ticker ---------- */
  var annKind = 'Announcement', annHours = 24;
  function announce() {
    api('GET', '/v1/businesses/' + S.id + '/announce').then(function (r) { drawAnn((r.data && r.data.items) || []) }, function () { drawAnn([]) });
  }
  function drawAnn(items) {
    var kinds = ['Announcement', 'Faith', 'Community', 'News', 'Sports', 'Market', 'Civic', 'Free'], hrs = [[6, '6 hours'], [24, '1 day'], [72, '3 days']];
    var cur = items.map(function (x) { return '<div class="wo-doc"><b>' + esc(x.text) + '</b><small>' + (x.st === 'live' ? 'Showing on the ticker' : 'Waiting for the WANO team') + '</small><br><button type="button" data-a="annrm" data-k="' + x.id + '">Take it down</button></div>' }).join('');
    mount('Announce', '<p class="s">One short line that scrolls across the top of the WANO home screen for everyone in Uganda. Good for prayer times, events, closures and news. Phone numbers and web links are not allowed here, put them on your business page.</p>' +
      '<label>Your announcement</label><textarea id="woN" maxlength="120" placeholder="Jumaa prayer moves to 1:30pm this week"></textarea>' +
      '<label>Type</label><div class="wo-q">' + kinds.map(function (k) { return '<button type="button" class="' + (k === annKind ? 'on' : '') + '" data-a="annk" data-k="' + k + '">' + k + '</button>' }).join('') + '</div>' +
      '<label>Stays up for</label><div class="wo-q">' + hrs.map(function (h) { return '<button type="button" class="' + (h[0] === annHours ? 'on' : '') + '" data-a="annh" data-k="' + h[0] + '">' + h[1] + '</button>' }).join('') + '</div>' +
      '<div class="wo-msg" id="woM"></div>' + (cur ? '<label>Your current announcements</label>' + cur : ''), '<button type="button" data-a="done">Back</button><button type="button" class="p" data-a="annpost">Post it</button>');
  }
  function annPost() {
    var t = ($('#woN').value || '').trim(); if (t.length < 8) return msg('Write at least a few words.'); msg('Posting…', true);
    api('POST', '/v1/businesses/' + S.id + '/announce', { text: t, kind: annKind, hours: annHours }).then(function (r) {
      if (r.ok) { announce(); setTimeout(function () { msg((r.data && r.data.note) || 'Posted.', true) }, 400); return }
      var e = r.data && r.data.error; msg(e === 'no_contact_details' ? 'Remove the phone number, email or link. Put those on your business page.' : e === 'rate_limited' ? 'You have posted a lot today. Try again tomorrow.' : e === 'too_short' ? 'Write at least a few words.' : 'That wording is not allowed on the ticker.');
    }, function () { msg('No connection. Try again.') });
  }

  /* ---------- documents ---------- */
  function documents(fresh) {
    api('GET', '/v1/businesses/' + S.id + '/docs').then(function (r) { docs = (r.data && r.data.docs) || []; if (root) drawDocs(fresh) });
  }
  function drawDocs(fresh) {
    view = 'docs';
    var req = (cache.req && cache.req.cats[S.cat]) || [], kinds = (cache.req && cache.req.kinds) || {};
    var rows = req.map(function (x) {
      var d = docs.filter(function (z) { return z.kind === x[0] })[0], k = kinds[x[0]] || { label: x[0], hint: '' };
      var chip = !d ? '<span class="wo-chip">' + (x[1] === 'req' ? 'Helps you get verified' : 'Optional') + '</span>' : d.status === 'approved' ? '<span class="wo-chip ok">Checked and approved</span>' : d.status === 'rejected' ? '<span class="wo-chip no">' + esc(d.reasonText || 'Please send it again') + '</span>' : '<span class="wo-chip wt">Waiting for the WANO team</span>';
      return '<div class="wo-doc"><b>' + esc(k.label) + '</b><small>' + esc(k.hint) + '</small>' + chip + '<br><button type="button" data-a="doc" data-k="' + x[0] + '">' + (d ? 'Send a new one' : 'Take or choose a photo') + '</button></div>';
    }).join('');
    mount(fresh ? 'Your listing is live' : 'Documents', '<h2>' + (fresh ? 'Now get verified' : 'Your documents') + '</h2><p class="s">' + (fresh ? 'You are listed. People can already find you. ' : '') + 'Documents are optional. You are listed without them. Verified businesses are shown first and carry the Verified badge, so send what you have when you have it. Nothing here is shown to the public. Only you and the WANO team can open your documents.</p>' + rows + '<div class="wo-msg" id="woM"></div><input type="file" id="woF" accept="image/*,application/pdf" hidden>', '<button type="button" class="p" data-a="done">' + (fresh ? 'Skip for now' : 'Done') + '</button>');
  }
  function sendDoc(kind, file) {
    msg('Preparing…', true);
    W.WanoImage.prepareDoc(file).then(function (o) {
      msg('Sending…', true); return api('POST', '/v1/businesses/' + S.id + '/docs', { kind: kind, mime: o.mime, data: o.data });
    }, function (e) { throw e === 'big' ? 'That file is too large. Take a photo of the page instead.' : 'That file could not be read. Use a photo or a PDF.' }).then(function (r) {
      if (!r.ok) throw ERR[(r.data || {}).error] || 'It did not go through. Try again.'; documents(false);
    }).catch(function (e) { msg(typeof e === 'string' ? e : 'It did not go through. Try again.') });
  }
  /* a progress bar with a percentage, for anything that loads or uploads */
  function prog(label, pct) { var e = $('#woM'); if (!e) return; e.className = 'wo-msg wo-ok'; pct = Math.max(0, Math.min(100, Math.round(pct))); e.innerHTML = '<div class="wo-pg"><i style="width:' + pct + '%"></i></div><span>' + label + ' ' + pct + '%</span>' }
  /* how many photos a business may show: more for what people buy after looking closely (homes, land, vehicles, auctions) */
  var BIG = /^(H1-C01|H5-C01|H5-C02|H5-C04|H5-C05|H7-C07|H4-C02|H11-C06)$/;
  function maxPh() { return BIG.test(S.cat || '') ? 30 : 12 }
  function uploadMany() {
    var room = maxPh() - S.media.length; if (room <= 0) { msg('That is the most photos for this kind of business. Remove one to add another.'); return }
    prog('Preparing', 0); var tot = 0, okN = 0, bad = '';
    W.WanoImage.pickMany(function (i, n, f) { tot = n; prog('Photo ' + (i + 1) + ' of ' + n + ', preparing', ((i + f * .4) / n) * 100) }, room).then(function (list) {
      var i = 0; (function next() {
        if (i >= list.length) { draw(); msg(okN + ' of ' + list.length + ' photos added.' + (bad ? ' ' + bad : '')); return }
        var o = list[i], n = i; W.WanoAccount.apiUp('POST', '/v1/media', { mime: o.full.mime, data: o.full.data, thumb: o.thumb }, function (f) { prog('Photo ' + (n + 1) + ' of ' + list.length + ', uploading', ((n + .4 + f * .6) / list.length) * 100) }).then(function (r) {
          if (r.ok && S.media.length < maxPh()) { S.media.push(r.data.ref); okN++ } else if (!r.ok) bad = ERR[(r.data || {}).error] || 'One did not upload. Try that one again.';
          i++; next() }, function () { bad = 'One did not upload. Try that one again.'; i++; next() })
      })()
    }, function (e) { if (e !== 'none') msg('Those pictures could not be read.'); else msg('') })
  }
  function upload(kind) {
    if (kind === 'photo') return uploadMany();
    prog('Preparing', 0);
    W.WanoImage.pick(function (p) { prog('Preparing', p * 30) }).then(function (o) {
      prog('Uploading', 30); return W.WanoAccount.apiUp('POST', '/v1/media', { mime: o.full.mime, data: o.full.data, thumb: o.thumb }, function (f) { prog('Uploading', 30 + f * 70) })
    }, function (e) { throw e === 'none' ? '' : 'That picture could not be read.' }).then(function (r) {
      if (!r.ok) throw (ERR[(r.data || {}).error] || 'The picture did not upload. Try again.'); var ref = r.data.ref;
      if (kind === 'logo') S.logo = ref; else if (S.media.length < maxPh()) S.media.push(ref); draw();
    }).catch(function (e) { msg(typeof e === 'string' ? e : 'The picture did not upload.') });
  }

  /* ---------- events ---------- */
  function onInput(e) {
    var t = e.target; if (t.id === 'woN') S.name = t.value; else if (t.id === 'woP') S.phone = t.value; else if (t.id === 'woA') { S.about = t.value; S.aboutTouched = true } 
  }
  function onChange(e) {
    var t = e.target;
    if (t.id === 'woH') { S.hub = t.value; S.cat = ''; S.role = ''; draw() } else if (t.id === 'woC') { S.cat = t.value; S.role = ''; draw() } else if (t.id === 'woR') S.role = t.value;
    else if (t.id === 'woO') { S.open = t.value; hp() } else if (t.id === 'woCl') { S.close = t.value; hp() }
    else if (t.id === 'woF' && t.files && t.files[0] && t._k) { sendDoc(t._k, t.files[0]); t.value = '' }
  }
  function hp() { var e = $('#woHp'); if (e) e.textContent = hoursText() || 'Pick at least one day' }
  function onClick(e) {
    var a = e.target.closest('[data-a]'); if (!a) return; var k = a.getAttribute('data-a');
    if (k === 'close') return view === 'mine' ? closeAll() : mine();
    if (k === 'done') return mine();
    if (k === 'new') { S = blank(); go(0) } else if (k === 'edit') { var b = listCache.filter(function (x) { return x.id === a.getAttribute('data-id') })[0]; if (b) { S = fromBiz(b); go(0) } }
    else if (k === 'docs') { var b2 = listCache.filter(function (x) { return x.id === a.getAttribute('data-id') })[0]; if (b2) { S = fromBiz(b2); documents(false) } }
    else if (k === 'ann') { var b3 = listCache.filter(function (x) { return x.id === a.getAttribute('data-id') })[0]; if (b3) { S = fromBiz(b3); announce() } }
    else if (k === 'annk') { annKind = a.getAttribute('data-k'); var v = $('#woN').value; announce(); setTimeout(function () { $('#woN').value = v }, 250) }
    else if (k === 'annh') { annHours = +a.getAttribute('data-k'); var v2 = $('#woN').value; announce(); setTimeout(function () { $('#woN').value = v2 }, 250) }
    else if (k === 'annpost') annPost();
    else if (k === 'annrm') api('DELETE', '/v1/businesses/' + S.id + '/announce/' + a.getAttribute('data-k')).then(announce);
    else if (k === 'back') { if (step === 0) mine(); else go(step - 1) }
    else if (k === 'next') { var er = check(); if (er) return msg(er); if (step === 4) { save() } else go(step + 1) }
    else if (k === 'here') here();
    else if (k === 'day') { var i = +a.getAttribute('data-i'); S.days[i] = S.days[i] ? 0 : 1; draw() }
    else if (k === 'pre') { var p = a.getAttribute('data-p'); S.days = p === 'all' ? [1, 1, 1, 1, 1, 1, 1] : p === 'mf' ? [1, 1, 1, 1, 1, 0, 0] : [1, 1, 1, 1, 1, 1, 0]; draw() }
    else if (k === 'all') { S.all = !S.all; draw() }
    else if (k === 'reabout') { S.aboutTouched = false; draw() }
    else if (k === 'logo' || k === 'photo') upload(k);
    else if (k === 'rm') { S.media.splice(+a.getAttribute('data-k'), 1); draw() }
    else if (k === 'doc') { var f = $('#woF'); f._k = a.getAttribute('data-k'); f.click() }
  }

  W.WanoOwner = { open: open, close: closeAll };
})(window, document);
