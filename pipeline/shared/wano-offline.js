/* wano-offline.js: answers to public GET calls on the WANO API are kept on the phone, and when there is no connection the last answer is shown instead (response header x-wano-cache: 1, and window event "wano-offline-served"). Nothing signed-in, live or money-related is ever kept: only requests without an Authorization header to the allowed paths. At most 80 answers, newest kept, each under 200 KB, thrown away after 14 days. */
(function (W) {
  if (W.__wanoOffline || !W.fetch) return; W.__wanoOffline = 1;
  var API = W.WANO_API || 'https://wano-api.wanoapp.workers.dev', PFX = 'wano.oc.', IDX = 'wano.oc.idx', MAX = 80, MAXB = 200000, TTL = 14 * 864e5,
    OK = /^\/v1\/(ads\/(feed|rates)|geo\/places|businesses(\/search)?|listings|ticker)(\?|$)/, real = W.fetch.bind(W);
  function ls(f) { try { return f() } catch (e) { return null } }
  function idx() { return ls(function () { return JSON.parse(localStorage.getItem(IDX) || '[]') }) || [] }
  function key(u) { return PFX + u.slice(API.length) }
  function keep(k, body) {
    ls(function () {
      var i = idx().filter(function (x) { return x.k !== k }); i.push({ k: k, t: Date.now() });
      while (i.length > MAX) { var o = i.shift(); localStorage.removeItem(o.k) }
      localStorage.setItem(k, JSON.stringify({ t: Date.now(), b: body })); localStorage.setItem(IDX, JSON.stringify(i));
    });
  }
  W.fetch = function (input, init) {
    var url = typeof input === 'string' ? input : (input && input.url) || '', method = ((init && init.method) || (input && input.method) || 'GET').toUpperCase(),
      hdr = (init && init.headers) || (input && input.headers), auth = false;
    if (hdr) { try { auth = !!(hdr.get ? hdr.get('authorization') : (hdr.Authorization || hdr.authorization)) } catch (e) { } }
    if (method !== 'GET' || auth || url.indexOf(API) !== 0 || !OK.test(url.slice(API.length))) return real(input, init);
    var k = key(url);
    return real(input, init).then(function (r) {
      if (r && r.ok) r.clone().text().then(function (b) { if (b.length < MAXB) keep(k, b) }).catch(function () { });
      return r;
    }, function (err) {
      var c = ls(function () { return JSON.parse(localStorage.getItem(k) || 'null') });
      if (c && Date.now() - c.t < TTL) { try { W.dispatchEvent(new CustomEvent('wano-offline-served', { detail: { url: url, saved: c.t } })) } catch (e) { } return new Response(c.b, { status: 200, headers: { 'content-type': 'application/json', 'x-wano-cache': '1', 'x-wano-saved': String(c.t) } }) }
      throw err;
    });
  };
})(window);
