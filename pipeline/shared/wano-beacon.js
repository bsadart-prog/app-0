/* WANO visit beacon: one small note per page view so WANO admin can see traffic, devices and places. It sends a random device id,
   the page, and where the visitor came from. No name, phone or account is attached. Respects Do Not Track. At most 40 notes per visit. */
(function (W, D) {
  try {
    if (W.navigator.doNotTrack === '1' || /\/admin\//.test(W.location.pathname)) return;
    var base = W.WANO_API || 'https://wano-api.wanoapp.workers.dev', vid = localStorage.getItem('wano.vid');
    if (!vid) { vid = 'v' + Math.random().toString(36).slice(2, 12) + Date.now().toString(36); localStorage.setItem('wano.vid', vid) }
    var last = '', n = 0, t0 = 0;
    function send() {
      var p = W.location.pathname + W.location.hash, now = Date.now();
      if (p === last || n >= 40 || now - t0 < 2500) return;
      last = p; n++; t0 = now;
      var b = JSON.stringify({ vid: vid, path: p.slice(0, 120), ref: D.referrer || '' });
      if (W.navigator.sendBeacon) W.navigator.sendBeacon(base + '/v1/hit', new Blob([b], { type: 'text/plain' }));
      else fetch(base + '/v1/hit', { method: 'POST', body: b, keepalive: true, mode: 'no-cors' });
    }
    send(); W.addEventListener('hashchange', send);
    /* one richer note per visit (phone details, location result, signed in or not); re-sent at most twice when the location or sign-in becomes known */
    var sid = ''; try { sid = sessionStorage.getItem('wano.sid'); if (!sid) { sid = 's' + Math.random().toString(36).slice(2, 10); sessionStorage.setItem('wano.sid', sid) } } catch (e) { sid = 's' + Date.now().toString(36) }
    var sent = 0, lastKey = '';
    function visit() {
      if (sent >= 3) return;
      var h = null, st = 'none', nav = W.navigator, c = nav.connection || {};
      try { var p = JSON.parse(localStorage.getItem('wano.place.v1') || 'null'); if (p && p.h && p.h.lat != null) h = p.h } catch (e) { }
      if (W.WANO_HERE && W.WANO_HERE.lat != null) h = W.WANO_HERE;
      function go(perm) {
        st = h ? (h.accuracy != null && h.accuracy <= 150 ? 'exact' : 'approx') : (perm === 'denied' ? 'denied' : (nav.geolocation ? 'none' : 'unsupported'));
        var signed = false; try { signed = !!JSON.parse(localStorage.getItem('wano.session') || 'null') } catch (e) { }
        var key = st + '|' + (h ? Math.round(h.lat * 1e4) : '') + '|' + signed; if (key === lastKey) return; lastKey = key; sent++;
        var b = JSON.stringify({ vid: vid, sid: sid, tz: (Intl.DateTimeFormat().resolvedOptions() || {}).timeZone || '', lang: nav.language || '', scr: (W.screen ? W.screen.width + 'x' + W.screen.height + '@' + (W.devicePixelRatio || 1) : ''), mem: nav.deviceMemory || null, cores: nav.hardwareConcurrency || null, conn: (c.effectiveType || '') + (c.downlink ? ' ' + c.downlink + 'Mbps' : ''), touch: nav.maxTouchPoints || 0, path: W.location.pathname + W.location.hash, ref: D.referrer || '', signed: signed, loc: h ? { state: st, lat: h.lat, lng: h.lng, acc: h.accuracy, village: h.village, district: h.district } : { state: st } });
        if (nav.sendBeacon) nav.sendBeacon(base + '/v1/visit', new Blob([b], { type: 'text/plain' })); else fetch(base + '/v1/visit', { method: 'POST', body: b, keepalive: true, mode: 'no-cors' });
      }
      try { if (nav.permissions && nav.permissions.query) nav.permissions.query({ name: 'geolocation' }).then(function (r) { go(r.state) }, function () { go('') }); else go('') } catch (e) { go('') }
    }
    setTimeout(visit, 1500); setTimeout(visit, 9000); W.addEventListener('wano:place', function () { setTimeout(visit, 400) }); W.addEventListener('wano-auth', function () { setTimeout(visit, 400) });
  } catch (e) { }
})(window, document);
