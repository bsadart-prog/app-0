/* WanoPlace: where the person is, fast, from WANO's own village tiles (no outside API, no database call per visit).
   Why it is quick: (1) the last known village is read synchronously from this phone, so the first paint already has it;
   (2) the position request accepts a cached network fix instead of waiting for GPS; (3) only the one map tile under the person is fetched,
   neighbours only when the nearest village is far; (4) tiles live in the Cache API, so repeat visits cost nothing and work offline.
   Nothing shows a made-up place: until a village is known, text reads "Your village" / "Nearby", never a sample name.
   API: WanoPlace.here (or null), .near (nearest villages, here first), .state ('cached' | 'ok' | 'denied' | 'none'),
        .on(fn) (called with here on every change), .set({village,...}) (manual pick), .swap(sampleNames) (replace sample place names in the DOM). */
(function () {
  if (window.WanoPlace) return;
  var KEY = 'wano.place.v1', CELL = 0.2, CACHE = 'wano-geo-1', subs = [], dead = false;
  var BASE = window.WANO_GEO_BASE || (/\/go\//.test(location.pathname) ? '../../home/geo/' : 'geo/');
  var P = { here: null, near: [], state: 'none', manual: false };
  function ls(k, v) { try { if (v === undefined) return localStorage.getItem(k); localStorage.setItem(k, v); } catch (e) { return null; } }
  function km(a, b, c, d) { var dy = (c - a) * 110.57, dx = (d - b) * 111.32 * Math.cos(a * Math.PI / 180); return Math.sqrt(dx * dx + dy * dy); }
  function notify() { subs.forEach(function (f) { try { f(P.here); } catch (e) {} }); try { dispatchEvent(new CustomEvent('wano:place', { detail: P.here })); } catch (e) {} }
  function commit(h, near, state, manual) {
    P.here = h; P.near = near || []; P.state = state; P.manual = !!manual; window.WANO_HERE = h;
    if (h) ls(KEY, JSON.stringify({ h: h, n: P.near.slice(0, 14), m: P.manual ? 1 : 0, t: Date.now() }));
    notify();
  }
  /* 1. instant: what we knew last time */
  try { var c = JSON.parse(ls(KEY) || 'null'); if (c && c.h && c.h.village) { P.here = c.h; P.near = c.n || []; P.state = 'cached'; P.manual = !!c.m; window.WANO_HERE = c.h; } } catch (e) {}

  /* 2. tiles: cache first, network once */
  function getTile(i, j) {
    var u = BASE + 'cells/' + i + '_' + j + '.json';
    var net = function () { return fetch(u).then(function (r) { return r.ok ? r : null; }).catch(function () { return null; }); };
    if (!window.caches) return net().then(function (r) { return r ? r.json() : []; });
    return caches.open(CACHE).then(function (cc) {
      return cc.match(u).then(function (hit) {
        if (hit) return hit.json();
        return net().then(function (r) { if (!r) return []; cc.put(u, r.clone()); return r.json(); });
      });
    }).catch(function () { return net().then(function (r) { return r ? r.json() : []; }); });
  }
  function resolve(la, ln, accuracy) {
    var i = Math.floor((la + 2) / CELL), j = Math.floor(ln / CELL);
    function rank(lists) {
      return [].concat.apply([], lists).filter(function (v) { return v[0] && !/^(village|zone|cell|unknown)\s*[\dA-Za-z]{0,3}$/i.test(v[0].trim()); }).map(function (v) { return { v: v, d: km(la, ln, v[1], v[2]) }; }).sort(function (x, y) { return x.d - y.d; });
    }
    function finish(all) {
      if (!all.length || all[0].d > 8) { if (P.state !== 'cached') commit(null, [], 'none'); return; }
      var seen = {}, near = [];
      all.forEach(function (x) { if (near.length < 14 && !seen[x.v[0].toLowerCase()]) { seen[x.v[0].toLowerCase()] = 1; near.push({ n: x.v[0], la: x.v[1], ln: x.v[2], p: x.v[3], s: x.v[4], d: x.v[5], km: +x.d.toFixed(2) }); } });
      var t = near[0];
      commit({ village: t.n, parish: t.p, subcounty: t.s, district: t.d, lat: la, lng: ln, accuracy: accuracy, km: t.km }, near, 'ok', false);
    }
    getTile(i, j).then(function (center) {
      var all = rank([center]), quick = all.length && all[0].d < 3;
      if (quick) finish(all);                                   /* answer from the centre tile now, do not wait for eight more */
      if (all.length >= 6 && all[0].d < 2.5) return;
      var req = [], a, b;
      for (a = -1; a <= 1; a++) for (b = -1; b <= 1; b++) if (a || b) req.push(getTile(i + a, j + b));
      Promise.all(req).then(function (rest) { var all2 = rank([center].concat(rest)); if (!quick || (all2.length && P.here && all2[0].v[0] !== P.here.village)) finish(all2); });
    });
  }
  /* 3. position: a cached network fix is plenty for a village */
  function locate() {
    if (dead || !navigator.geolocation || !window.fetch || location.protocol === 'file:') return;
    function ok(pos) {
      var la = pos.coords.latitude, ln = pos.coords.longitude;
      if (P.manual && P.here && km(la, ln, P.here.lat, P.here.lng) < 5) return;               /* a village they picked stays until they really move */
      if (P.state === 'cached' && P.here && P.here.lat != null && km(la, ln, P.here.lat, P.here.lng) < 0.8 && P.near.length) { P.state = 'ok'; notify(); return; } /* same spot: nothing to fetch */
      resolve(la, ln, pos.coords.accuracy);
    }
    var got = false, fails = 0;
    function once(pos) { if (got) return; got = true; ok(pos); }
    function bad(e) { fails++; if (e && e.code === 1) { if (!P.here && !got) { P.state = 'denied'; notify(); } return; } if (fails > 1 && !got && !P.here) { P.state = 'none'; notify(); } }
    navigator.geolocation.getCurrentPosition(once, bad, { enableHighAccuracy: false, timeout: 5000, maximumAge: 1800000 });
    navigator.geolocation.getCurrentPosition(once, bad, { enableHighAccuracy: true, timeout: 12000, maximumAge: 600000 });   /* raced, not chained: first answer wins */
  }
  P.on = function (f) { subs.push(f); if (P.here) { try { f(P.here); } catch (e) {} } };
  P.set = function (o) { var v = o && (o.village || o.n); if (!v) return; commit({ village: v, parish: o.parish || '', subcounty: o.subcounty || '', district: o.district || '', lat: o.lat == null ? null : o.lat, lng: o.lng == null ? null : o.lng, km: 0 }, P.near, 'ok', true); };
  P.names = function () { var out = [], s = {}; if (P.here) { out.push(P.here.village); s[P.here.village.toLowerCase()] = 1; } P.near.forEach(function (x) { if (!s[x.n.toLowerCase()]) { s[x.n.toLowerCase()] = 1; out.push(x.n); } }); return out; };
  P.distTo = function (i) { var x = P.near[i]; return x ? x.km : null; };

  /* 4. swap: sample place names written into screens become the person's own neighbourhood */
  P.swap = function (samples, opts) {
    opts = opts || {};
    var list = samples.slice().sort(function (a, b) { return b.length - a.length; });
    var idx = {}; samples.forEach(function (n, i) { idx[n] = i; });
    var rx = new RegExp('(^|[^A-Za-z])(' + list.map(function (s) { return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'); }).join('|') + ')(?![A-Za-z])', 'g');
    var orig = new WeakMap(), outs = new WeakMap(), busy = false, SKIP = /^(SCRIPT|STYLE|NOSCRIPT|TEXTAREA)$/;
    function real(i) {
      var nm = P.names();
      if (!nm.length) return i === 0 ? 'Your village' : 'Nearby';
      return nm[i % nm.length];
    }
    function isReal(name) {
      var l = name.toLowerCase(), h = P.here;
      if (h && [h.village, h.parish, h.subcounty, h.district].some(function (x) { return x && x.toLowerCase() === l; })) return true;
      return P.near.some(function (x) { return x.n.toLowerCase() === l || (x.p && x.p.toLowerCase() === l) || (x.s && x.s.toLowerCase() === l); });
    }
    function conv(s) {
      var reals = P.names().concat(P.here ? [P.here.parish, P.here.subcounty, P.here.district] : []).filter(Boolean).sort(function (a, b) { return b.length - a.length; }), hold = [];
      reals.forEach(function (r) { var q = new RegExp('(^|[^A-Za-z])(' + r.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + ')(?![A-Za-z])', 'g'); s = s.replace(q, function (m, pre, name) { hold.push(name); return pre + '\u0001' + (hold.length - 1) + '\u0002'; }); });
      s = s.replace(rx, function (m, pre, name) { return pre + (isReal(name) ? name : real(idx[name])); });
      return s.replace(/\u0001(\d+)\u0002/g, function (m, i) { return hold[+i]; });
    }
    function walk(n) {
      if (n.nodeType === 3) {
        var cur = n.nodeValue, o = orig.get(n);
        if (o === undefined || (outs.get(n) !== cur)) { o = cur; orig.set(n, o); }
        if (!rx.test(o)) { rx.lastIndex = 0; return; } rx.lastIndex = 0;
        var nv = conv(o); outs.set(n, nv); if (nv !== cur) n.nodeValue = nv; return;
      }
      if (n.nodeType !== 1 || SKIP.test(n.nodeName) || (n.closest && n.closest('[data-noswap]'))) return;
      ['placeholder', 'aria-label', 'title', 'data-v'].forEach(function (a) { var v = n.getAttribute && n.getAttribute(a); if (v && rx.test(v)) { n.setAttribute(a, conv(v)); } rx.lastIndex = 0; });
      if (n.tagName === 'INPUT' && n.value && rx.test(n.value) && !n.__wps) { n.value = conv(n.value); } rx.lastIndex = 0;
      for (var c = n.firstChild; c; c = c.nextSibling) walk(c);
    }
    function run() { busy = false; walk(document.body); if (opts.after) opts.after(); }
    function sched() { if (!busy) { busy = true; requestAnimationFrame(run); } }
    var mo = new MutationObserver(function (ms) { for (var k = 0; k < ms.length; k++) { if (ms[k].type === 'childList' || ms[k].type === 'characterData') { sched(); break; } } });
    function start() { run(); mo.observe(document.body, { childList: true, characterData: true, subtree: true }); }
    if (document.body) start(); else document.addEventListener('DOMContentLoaded', start);
    P.on(function () { sched(); });
  };
  /* 5. picker: reads like a ride app's "Where to?" list. Current location first, saved Home and Work, then suggested places,
        each with the name on top and a grey address line (parish, sub-county, district and distance) under it. All from WANO's own village data. */
  var SK = 'wano.place.saved.v1';
  function saved() { try { return JSON.parse(ls(SK) || '{}') || {}; } catch (e) { return {}; } }
  function save(k, v) { var o = saved(); o[k] = v; ls(SK, JSON.stringify(o)); }
  function addr(x) { return [x.p || x.parish, x.s || x.subcounty, x.d || x.district].filter(Boolean).filter(function (v, i, a) { return a.indexOf(v) === i; }).join(', '); }
  function esc(t) { return String(t == null ? '' : t).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]; }); }
  var IC = { cur: '<path d="M12 3v3M12 18v3M3 12h3M18 12h3"/><circle cx="12" cy="12" r="4.5"/>', home: '<path d="M4 11l8-7 8 7v9H4z"/><path d="M10 20v-6h4v6"/>', work: '<rect x="3" y="7" width="18" height="13" rx="2"/><path d="M9 7V5h6v2M3 13h18"/>', pin: '<path d="M12 21s7-6.6 7-11a7 7 0 0 0-14 0c0 4.4 7 11 7 11z"/><circle cx="12" cy="10" r="2.4"/>' };
  function ico(k) { return '<span class="wp-i"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">' + IC[k] + '</svg></span>'; }
  function css() {
    if (document.getElementById('wpCss')) return; var st = document.createElement('style'); st.id = 'wpCss';
    st.textContent = '.wp-ov{position:fixed;inset:0;z-index:520;display:flex;align-items:flex-end;justify-content:center;background:rgba(3,7,5,.55);animation:wpF .2s both}@keyframes wpF{from{opacity:0}}@keyframes wpU{from{transform:translateY(30px)}}' +
      '.wp-sh{width:100%;max-width:480px;max-height:86vh;display:flex;flex-direction:column;border-radius:26px 26px 0 0;background:var(--bg-mid,#0f1a15);color:var(--ink,#eef7f4);font-family:Figtree,system-ui,sans-serif;animation:wpU .3s cubic-bezier(.2,.8,.2,1) both;padding-bottom:env(safe-area-inset-bottom,0)}' +
      'html[data-theme=light] .wp-sh{background:#fcfbf8;color:#14100a}.wp-h{display:flex;align-items:center;gap:10px;padding:16px 16px 8px}.wp-h b{flex:1;font-size:19px;font-weight:600}.wp-x{border:0;background:rgba(127,127,127,.16);color:inherit;width:40px;height:40px;border-radius:14px;font-size:22px}' +
      '.wp-q{margin:4px 16px 8px;border:0;border-radius:16px;padding:14px 16px;font:inherit;font-size:16px;background:rgba(127,127,127,.14);color:inherit;outline:0}.wp-l{overflow:auto;padding:0 8px 16px}' +
      '.wp-r{display:flex;align-items:center;gap:14px;width:100%;border:0;background:none;color:inherit;font:inherit;text-align:left;padding:12px 10px;border-radius:16px}.wp-r:active{background:rgba(127,127,127,.14)}' +
      '.wp-i{flex:none;width:42px;height:42px;border-radius:50%;display:grid;place-items:center;background:rgba(127,127,127,.16)}.wp-i svg{width:21px;height:21px}.wp-t{flex:1;min-width:0}.wp-t b{display:block;font-weight:500;font-size:16px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}' +
      '.wp-t span{display:block;font-size:13.5px;opacity:.62;margin-top:2px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.wp-k{font-size:12.5px;opacity:.55;flex:none}.wp-sep{height:1px;background:rgba(127,127,127,.18);margin:6px 10px}.wp-set{font-size:13px;font-weight:600;opacity:.85;flex:none;padding:6px 12px;border-radius:99px;background:rgba(127,127,127,.18)}';
    document.head.appendChild(st);
  }
  /* P.picker(fn): opens the sheet; fn(place) is called with {village,parish,subcounty,district,lat,lng} when one is chosen */
  P.picker = function (fn, title) {
    css(); var ov = document.createElement('div'); ov.className = 'wp-ov';
    ov.innerHTML = '<div class="wp-sh" role="dialog" aria-label="Choose a place"><div class="wp-h"><b>' + esc(title || 'Where are you?') + '</b><button type="button" class="wp-x" aria-label="Close">×</button></div><input class="wp-q" placeholder="Search a village, parish or district" autocomplete="off"><div class="wp-l"></div></div>';
    document.body.appendChild(ov); var L = ov.querySelector('.wp-l'), Q = ov.querySelector('.wp-q'), rows = [];
    function done(o) { ov.remove(); if (o) { P.set(o); try { fn && fn(o); } catch (e) {} } }
    function asPlace(x) { return { village: x.n || x.village, parish: x.p || x.parish || '', subcounty: x.s || x.subcounty || '', district: x.d || x.district || '', lat: x.la != null ? x.la : x.lat, lng: x.ln != null ? x.ln : x.lng }; }
    function draw() {
      var q = Q.value.trim().toLowerCase(), h = P.here, sv = saved(), out = [], used = {}; rows = [];
      function R(ic, t, sub, km_, o) { rows.push(o); out.push('<button type="button" class="wp-r" data-i="' + (rows.length - 1) + '">' + ico(ic) + '<span class="wp-t"><b>' + esc(t) + '</b>' + (sub ? '<span>' + esc(sub) + '</span>' : '') + '</span>' + (km_ != null ? '<span class="wp-k">' + (km_ < 10 ? km_.toFixed(1) : Math.round(km_)) + ' km</span>' : '') + '</button>'); }
      if (!q) {
        if (h) { R('cur', 'Current location', h.village + (addr(h) ? ', ' + addr(h) : ''), null, asPlace(h)); used[h.village.toLowerCase()] = 1; }
        else out.push('<div class="wp-r" style="opacity:.7">' + ico('cur') + '<span class="wp-t"><b>Current location</b><span>' + (P.state === 'denied' ? 'Location is off for WANO. Pick a place below.' : 'Finding you…') + '</span></span></div>');
        ['home', 'work'].forEach(function (k) {
          var v = sv[k], nm = k === 'home' ? 'Home' : 'Work';
          if (v) R(k, nm, v.village + (addr(v) ? ', ' + addr(v) : ''), null, v);
          else if (h) out.push('<button type="button" class="wp-r" data-set="' + k + '">' + ico(k) + '<span class="wp-t"><b>Set ' + nm.toLowerCase() + '</b><span>Use your current place</span></span><span class="wp-set">Set</span></button>');
        });
        out.push('<div class="wp-sep"></div>');
      }
      var seen = {}, list = (P.near || []).filter(function (x) { return !q || (x.n + ' ' + addr(x)).toLowerCase().indexOf(q) > -1; });
      list.forEach(function (x) { var k = x.n.toLowerCase(); if (seen[k] || (!q && used[k])) return; seen[k] = 1; R('pin', x.n, addr(x), x.km, asPlace(x)); });
      if (q && !list.length && q.length > 1) R('pin', Q.value.trim(), 'Use this as your place', null, { village: Q.value.trim() });
      L.innerHTML = out.join('');
    }
    L.addEventListener('click', function (e) {
      var b = e.target.closest('.wp-r[data-i],.wp-r[data-set]'); if (!b) return;
      var set = b.getAttribute('data-set'); if (set) { if (P.here) { save(set, asPlace(P.here)); draw(); } return; }
      var o = rows[+b.getAttribute('data-i')]; if (o) done(o);
    });
    Q.addEventListener('input', draw); ov.querySelector('.wp-x').onclick = function () { done(); }; ov.addEventListener('click', function (e) { if (e.target === ov) done(); });
    P.on(function () { if (document.body.contains(ov) && !Q.value) draw(); }); draw();
  };
  window.WanoPlace = P;
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', locate); else locate();
})();
