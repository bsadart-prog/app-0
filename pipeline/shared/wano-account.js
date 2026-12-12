/* WANO account: Google sign-in sheet + the one API door for signed-in actions. Self-contained (own styles, no other script needed).
   The session lives in localStorage "wano.session" ({token,user}); every page on this address shares it.
   WanoAccount.open(cb) shows the sheet; ensure(cb) runs cb now if signed in, else after sign-in; api(method,path,body) calls the WANO API. */
(function (W, D) {
  if (W.WanoAccount) return;
  var CID = '55562515274-97v0u95ogo7t61fnlr5am1jsbopvvuqa.apps.googleusercontent.com', SK = 'wano.session';
  function base() { return W.WANO_API || 'https://wano-api.wanoapp.workers.dev' }
  function sess() { try { return JSON.parse(localStorage.getItem(SK) || 'null') } catch (e) { return null } }
  function put(x) { try { if (x) localStorage.setItem(SK, JSON.stringify(x)); else localStorage.removeItem(SK) } catch (e) { } }
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] }) }
  function api(m, p, b) {
    var s = sess(), h = { 'content-type': 'application/json' }; if (s) h.authorization = 'Bearer ' + s.token;
    return fetch(base() + p, { method: m, headers: h, body: b ? JSON.stringify(b) : (m === 'GET' ? undefined : '{}') }).then(function (r) {
      return r.json().catch(function () { return {} }).then(function (j) { if (r.status === 401 && s && p !== '/v1/auth/google') put(null); return { ok: r.ok, status: r.status, data: j } })
    }).catch(function () { return { ok: false, status: 0, data: { error: 'offline' } } })
  }
  /* upload with a real percentage: fetch cannot report progress, XHR can */
  function apiUp(m, p, b, onp) {
    return new Promise(function (ok) {
      var s = sess(), x = new XMLHttpRequest(); x.open(m, base() + p); x.setRequestHeader('content-type', 'application/json'); if (s) x.setRequestHeader('authorization', 'Bearer ' + s.token);
      if (x.upload && onp) x.upload.onprogress = function (e) { if (e.lengthComputable) onp(e.loaded / e.total) };
      x.onload = function () { var j = {}; try { j = JSON.parse(x.responseText) } catch (e) { } if (x.status === 401 && s) put(null); if (onp) onp(1); ok({ ok: x.status >= 200 && x.status < 300, status: x.status, data: j }) };
      x.onerror = x.ontimeout = function () { ok({ ok: false, status: 0, data: { error: 'offline' } }) }; x.timeout = 60000;
      x.send(JSON.stringify(b));
    })
  }
  function css() {
    if (D.getElementById('waccCss')) return;
    var s = D.createElement('style'); s.id = 'waccCss';
    s.textContent = '.wacc-ov{--r:var(--ca,60,220,190);--bg:var(--bg-mid,#0b1712);--wi:var(--ink,#eef7f4);position:fixed;inset:0;z-index:400;display:flex;align-items:flex-end;justify-content:center;padding:0 12px calc(24px + env(safe-area-inset-bottom,0px));background:rgba(3,7,5,.6);animation:waccF .25s both;font-family:Figtree,system-ui,sans-serif;color:var(--wi)}' +
      'html[data-theme=light] .wacc-ov{--bg:#fcfbf8;--wi:#14100a}@keyframes waccF{from{opacity:0}}@keyframes waccU{from{transform:translateY(36px);opacity:0}}' +
      '.wacc-p{position:relative;width:100%;max-width:406px;border-radius:30px;padding:26px 20px 22px;animation:waccU .4s cubic-bezier(.2,.8,.2,1) backwards;box-shadow:0 28px 64px rgba(0,0,0,.5),inset 0 1px 0 rgba(255,255,255,.14);background:radial-gradient(120% 62% at 0% 0%,rgba(var(--r),.30),transparent 62%),radial-gradient(95% 58% at 100% 100%,rgba(255,124,104,.18),transparent 66%),var(--bg)}' +
      '.wacc-p h3{margin:0 40px 8px 0;font-size:21px;font-weight:600;letter-spacing:-.02em}.wacc-p p{margin:0 0 14px;font-size:14.5px;line-height:1.5;opacity:.8}.wacc-p .f{font-size:12.5px;opacity:.6;margin:12px 0 0}' +
      '.wacc-x{position:absolute;right:14px;top:14px;width:36px;height:36px;border:0;border-radius:50%;font:inherit;font-size:20px;color:inherit;cursor:pointer;background:rgba(var(--r),.2)}' +
      '.wacc-g{min-height:46px;display:flex;justify-content:center;margin:4px 0 6px}.wacc-st{min-height:20px;font-size:13.5px;margin:6px 0 0;text-align:center}.wacc-st.bad{color:#ff8a78}' +
      '.wacc-me{display:flex;align-items:center;gap:12px;margin:0 0 16px}.wacc-av{width:48px;height:48px;border-radius:50%;display:grid;place-items:center;font-size:20px;font-weight:600;color:#14100a;background:linear-gradient(150deg,rgb(var(--r)),#ff7c68);overflow:hidden;flex:none}.wacc-av img{width:100%;height:100%;object-fit:cover}' +
      '.wacc-me b{display:block;font-size:16px}.wacc-me small{opacity:.65;font-size:13px}.wacc-p label{display:block;margin:0 0 12px;font-size:12.5px;letter-spacing:.04em;opacity:.9}' +
      '.wacc-p input{display:block;width:100%;box-sizing:border-box;margin-top:6px;min-height:46px;padding:0 14px;border:0;border-radius:16px;font:inherit;font-size:15px;color:inherit;background:rgba(var(--r),.12)}.wacc-p input:focus{outline:none;box-shadow:0 0 0 3px rgba(var(--r),.3)}' +
      '.wacc-b{display:flex;gap:10px;margin-top:6px}.wacc-b button{flex:1;min-height:50px;border:0;border-radius:999px;font:inherit;font-size:15px;font-weight:600;color:inherit;cursor:pointer;background:linear-gradient(180deg,rgba(var(--r),.38),rgba(var(--r),.12));box-shadow:inset 0 1px 0 rgba(255,255,255,.25)}.wacc-b button.g{background:rgba(var(--r),.1);font-weight:500}.wacc-biz,.wacc-biz,.wacc-adm{box-sizing:border-box;width:100%;display:flex;align-items:center;justify-content:center;min-height:50px;margin-top:6px;border-radius:999px;font-size:15px;font-weight:600;color:inherit;text-decoration:none;background:linear-gradient(180deg,rgba(var(--r),.38),rgba(var(--r),.12))}.wacc-loc{display:flex;align-items:center;gap:10px;margin-top:10px;font-size:14px;opacity:.9}.wacc-loc b{font-weight:600}.wacc-loc button{margin-left:auto;border:0;background:none;color:inherit;font:inherit;font-size:13px;text-decoration:underline;cursor:pointer;opacity:.8}.wacc-adm{display:flex;align-items:center;justify-content:center;min-height:50px;margin-top:6px;border-radius:999px;font-size:15px;font-weight:600;color:inherit;text-decoration:none;background:linear-gradient(180deg,rgba(var(--r),.38),rgba(var(--r),.12))}';
    D.head.appendChild(s);
  }
  var gsi = null;
  function loadGsi() {
    if (W.google && W.google.accounts && W.google.accounts.id) return Promise.resolve();
    if (gsi) return gsi;
    gsi = new Promise(function (ok, no) { var s = D.createElement('script'); s.src = 'https://accounts.google.com/gsi/client'; s.async = true; s.onload = ok; s.onerror = function () { gsi = null; no() }; D.head.appendChild(s) });
    return gsi;
  }
  var pending = null;
  function close(el) { el.remove() }
  var pendPhone = null; /* a request that was refused only for want of a phone number: runs again the moment the number is saved */
  function needPhone(retry) { pendPhone = retry; open(); setTimeout(function () { var st = D.querySelector('.wacc-ov #waccS'), f = D.querySelector('.wacc-ov #waccP'); if (st) { st.className = 'wacc-st'; st.textContent = 'Add your phone number and tap Save. Your request then goes through by itself.' } if (f) try { f.focus() } catch (e) { } }, 60) }
  function open(cb) {
    css(); if (cb) pending = cb;
    var old = D.querySelector('.wacc-ov'); if (old) old.remove();
    var ov = D.createElement('div'); ov.className = 'wacc-ov'; D.body.appendChild(ov);
    ov.addEventListener('click', function (e) { if (e.target === ov) close(ov) });
    paint(ov);
  }
  function paint(ov) {
    var s = sess();
    if (!s) {
      ov.innerHTML = '<div class="wacc-p"><button type="button" class="wacc-x" aria-label="Close">×</button><h3>Sign in to WANO</h3><p>Sign in to post, reply to listings and keep your account on any phone. We use your name and email only.</p><div class="wacc-g" id="waccG"></div><div class="wacc-st" id="waccS"></div><p class="f">Browsing and the tools that stay on this phone work without signing in.</p></div>';
      ov.querySelector('.wacc-x').onclick = function () { close(ov) };
      var g = ov.querySelector('#waccG'), st = ov.querySelector('#waccS');
      var NG = W.Capacitor && W.Capacitor.isNativePlatform && W.Capacitor.isNativePlatform() && W.Capacitor.Plugins && W.Capacitor.Plugins.GoogleAuth;
      if (NG) { /* inside the installed app: Google's own sign-in sheet, the web button is blocked in a WebView */
        var nb = D.createElement('button'); nb.type = 'button'; nb.className = 'wacc-gb'; nb.textContent = 'Continue with Google';
        nb.style.cssText = 'border:0;border-radius:999px;padding:12px 22px;font:700 15px Figtree,system-ui,sans-serif;background:#fff;color:#1f1f1f;width:100%;max-width:300px;cursor:pointer'; g.appendChild(nb);
        nb.onclick = function () {
          st.className = 'wacc-st'; st.textContent = 'Opening Google...';
          NG.initialize({ clientId: CID, scopes: ['profile', 'email'], grantOfflineAccess: false }).then(function () { return NG.signIn() }).then(function (r) {
            var tok = r && r.authentication && r.authentication.idToken; if (!tok) throw new Error('no token');
            st.textContent = 'Signing you in...';
            return api('POST', '/v1/auth/google', { credential: tok }).then(function (x) {
              if (x.ok) { put({ token: x.data.token, user: x.data.user }); try { W.dispatchEvent(new CustomEvent('wano-auth')) } catch (e) { } paint(ov); var f = pending; pending = null; if (f) setTimeout(function () { f(x.data.user) }, 60) }
              else { st.className = 'wacc-st bad'; st.textContent = x.status === 0 ? 'No connection. Try again when you are online.' : 'Sign-in was not accepted (error ' + x.status + '). Try again.' }
            })
          }).catch(function (e) { st.className = 'wacc-st bad'; st.textContent = 'Google sign-in was cancelled or could not finish. Try again.' })
        };
        return;
      }
      loadGsi().then(function () {
        W.google.accounts.id.initialize({
          client_id: CID, auto_select: false, callback: function (r) {
            st.className = 'wacc-st'; st.textContent = 'Signing you in...';
            api('POST', '/v1/auth/google', { credential: r.credential }).then(function (x) {
              if (x.ok) { put({ token: x.data.token, user: x.data.user }); try { W.dispatchEvent(new CustomEvent('wano-auth')) } catch (e) { } paint(ov); var f = pending; pending = null; if (f) setTimeout(function () { f(x.data.user) }, 60) }
              else { st.className = 'wacc-st bad'; st.textContent = x.status === 0 ? 'No connection. Try again when you are online.' : x.status === 503 ? 'Sign-in is not ready yet. Try again shortly.' : x.status === 429 ? 'Too many tries. Wait a minute, then try again.' : x.status >= 500 ? 'WANO could not save your sign-in just now (error ' + x.status + '). Try again in a few minutes.' : 'Google sign-in was not accepted (' + x.status + (x.data && x.data.why ? ', ' + x.data.why : x.data && x.data.error ? ', ' + x.data.error : '') + '). Please try again.' }
            })
          }
        });
        var dark = D.documentElement.getAttribute('data-theme') !== 'light';
        W.google.accounts.id.renderButton(g, { type: 'standard', theme: dark ? 'filled_black' : 'outline', size: 'large', shape: 'pill', text: 'continue_with', logo_alignment: 'left', width: Math.min(300, g.clientWidth || 280) });
        setTimeout(function () { if (g.isConnected && !g.children.length) { st.className = 'wacc-st bad'; st.textContent = 'Sign-in could not load on this address. Try again, or open WANO from wano.africa.' } }, 5000);
      }, function () { st.className = 'wacc-st bad'; st.textContent = 'Could not reach Google. Check your connection and try again.' });
    } else {
      var u = s.user || {}, ini = (u.name || u.email || '?').trim().charAt(0).toUpperCase();
      ov.innerHTML = '<div class="wacc-p"><button type="button" class="wacc-x" aria-label="Close">×</button><div class="wacc-me"><span class="wacc-av">' + (u.picture ? '<img alt="" referrerpolicy="no-referrer" src="' + esc(u.picture) + '">' : esc(ini)) + '</span><span><b>' + esc(u.name || 'You') + '</b><small>' + esc(u.email || '') + '</small></span></div>' +
        (function () { var h = W.WANO_HERE, det = h && h.village ? h.village : ''; if (det && !u.area) u = Object.assign({}, u, { area: det }); return det ? '<div class="wacc-loc"><span>Where you are: <b>' + esc(det) + '</b> · from your location</span><button type="button" id="waccC">Change</button></div><label id="waccAL" hidden>Where you are<input id="waccA" value="' + esc(det) + '" placeholder="Village or area"></label>' : '<label>Where you are<input id="waccA" value="' + esc(u.area || '') + '" placeholder="Village or area"></label>' })() + '<label>Phone (optional, not shown to anyone)<input id="waccP" inputmode="tel" value="' + esc(u.phone || '') + '" placeholder="0772 123 456"></label><div class="wacc-st" id="waccS"></div>' +
        '<div class="wacc-b"><button type="button" class="g" id="waccO">Sign out</button><button type="button" id="waccV">Save</button></div></div>';
      var st2 = ov.querySelector('#waccS');
      /* owners: list a business, edit it, send documents. The screen loads only when this is tapped. */
      { var bz = D.createElement('button'); bz.type = 'button'; bz.className = 'wacc-biz'; bz.textContent = 'List or manage my business'; bz.style.border = '0'; bz.style.font = 'inherit'; bz.style.cursor = 'pointer';
        bz.onclick = function () { bz.textContent = 'Opening…'; loadOwner(function () { close(ov); W.WanoOwner.open() }, function () { bz.textContent = 'List or manage my business' }) };
        ov.querySelector('.wacc-b').parentNode.insertBefore(bz, ov.querySelector('.wacc-b'));
        api('GET', '/v1/notes').then(function (r) { var n = r.ok && r.data && r.data.unread; if (n) bz.textContent = 'List or manage my business · ' + n + ' new' }, function () { }) }
      /* only a WANO admin sees this, and only because the server said so */
      api('GET', '/v1/admin/me').then(function (x) { if (!x.ok || !ov.isConnected || ov.querySelector('.wacc-adm')) return; var bar = ov.querySelector('.wacc-b'), l = D.createElement('a'); l.className = 'wacc-adm'; l.href = '/admin/'; l.textContent = 'Open WANO admin'; bar.parentNode.insertBefore(l, bar) });
      { var ch = ov.querySelector('#waccC'); if (ch) ch.onclick = function () { ov.querySelector('#waccAL').hidden = false; ov.querySelector('.wacc-loc').hidden = true; ov.querySelector('#waccA').focus() } }
      ov.querySelector('.wacc-x').onclick = function () { close(ov) };
      ov.querySelector('#waccO').onclick = function () { put(null); try { W.dispatchEvent(new CustomEvent('wano-auth')) } catch (e) { } close(ov) };
      ov.querySelector('#waccV').onclick = function () {
        var ph = ov.querySelector('#waccP').value.trim().replace(/\s+/g, ''); st2.className = 'wacc-st'; st2.textContent = 'Saving...';
        api('PUT', '/v1/me', { area: ov.querySelector('#waccA').value.trim(), phone: ph }).then(function (x) {
          if (x.ok) { put({ token: s.token, user: x.data }); st2.textContent = 'Saved'; try { W.dispatchEvent(new CustomEvent('wano-auth')) } catch (e) { } if (ph && pendPhone) { var rt = pendPhone; pendPhone = null; setTimeout(function () { close(ov); try { rt() } catch (e) { } }, 350) } }
          else { st2.className = 'wacc-st bad'; st2.textContent = x.data && x.data.error === 'bad_phone' ? 'That phone number does not look right.' : 'Could not save. Try again.' }
        })
      };
    }
  }
  function loadOwner(ok, fail) {
    if (W.WanoOwner) return ok();
    function add(u, next) { var e = D.createElement('script'); e.src = u; e.onload = next; e.onerror = fail; D.head.appendChild(e) }
    add('/home/wano-image.js', function () { add('/home/wano-owner.js', function () { W.WanoOwner ? ok() : fail() }) });
  }
  function ensure(cb) { var s = sess(); if (s) { LV.start(); cb(s.user) } else open(function (u) { LV.start(); cb(u) }) }

  /* WANO realtime: one WebSocket per signed-in phone tells the screen "something changed" (no private data in it); the screen then reads the real thing through the normal API.
     Where the socket cannot open (offline, server refuses, old browser) everything keeps polling exactly as before: nothing depends on it.
     WanoLive.every(fn, ms) / after(fn, ms): use instead of setInterval / setTimeout for refreshes. They run on the timer, but 6 times slower while live, and at once on a nudge.
     They never run while the tab is hidden; coming back to the screen refreshes straight away. clearInterval / clearTimeout still cancel them. */
  var LV = { live: false }, reg = {}, ws = null, back = 1000, hb = null, want = false, ci = W.clearInterval, ct = W.clearTimeout, burst = 0;
  function fire() { var now = Date.now(); if (now - burst < 400) return; burst = now; Object.keys(reg).forEach(function (k) { var e = reg[k]; if (!e) return; if (e.once) { delete reg[k]; ct.call(W, +k) } try { e.fn() } catch (x) { } }) }
  W.clearInterval = function (id) { delete reg[id]; return ci.apply(W, arguments) }; W.clearTimeout = function (id) { delete reg[id]; return ct.apply(W, arguments) };
  LV.every = function (fn, ms) { var n = 0, id = setInterval(function () { if (D.hidden) return; if (LV.live && (++n % 6)) return; fn() }, ms); reg[id] = { fn: fn }; return id };
  LV.after = function (fn, ms) { var id = setTimeout(function () { delete reg[id]; if (!D.hidden) return fn(); D.addEventListener('visibilitychange', function o() { if (!D.hidden) { D.removeEventListener('visibilitychange', o); fn() } }) }, LV.live ? ms * 6 : ms); reg[id] = { fn: fn, once: true }; return id };
  function wsUrl(j) { return base().replace(/^http/, 'ws') + '/v1/live/ws?ch=' + encodeURIComponent(j.ch) + '&k=' + encodeURIComponent(j.k) }
  function shut() { LV.live = false; clearInterval(hb); if (ws) { try { ws.close() } catch (e) { } ws = null } }
  function connect() {
    if (ws || !want || D.hidden || !W.WebSocket || !sess()) return;
    ws = {}; api('POST', '/v1/live/ticket').then(function (r) {
      if (!r.ok || !r.data.on) { ws = null; if (r.ok) return; return setTimeout(connect, 30000) }   // server says realtime is off: keep polling, ask again later
      var s = new WebSocket(wsUrl(r.data)); ws = s;
      s.onopen = function () { LV.live = true; back = 1000; hb = setInterval(function () { try { s.send('ping') } catch (e) { } }, 25000); fire() };   // refresh once: we may have missed something while away
      s.onmessage = function (e) { if (e.data !== 'pong') fire() };
      s.onclose = s.onerror = function () { if (ws !== s) return; LV.live = false; clearInterval(hb); ws = null; setTimeout(connect, back); back = Math.min(back * 2, 30000) };
    });
  }
  LV.start = function () { want = true; connect() }; LV.stop = function () { want = false; shut() };
  D.addEventListener('visibilitychange', function () { if (D.hidden) shut(); else { connect(); fire() } });
  W.WanoLive = LV; if (sess()) LV.start();
  /* A Go screen that stays empty is never left silent: after a few seconds it says so, shows what went wrong, and offers a clean retry (saved screen data cleared, sign-in kept). */
  var EE = W.__wanoErrs = [];
  W.addEventListener('error', function (e) { EE.push(String(e.message || 'error').slice(0, 140) + ' @' + String(e.filename || '').split('/').pop().split('?')[0] + ':' + (e.lineno || 0)) });
  W.addEventListener('unhandledrejection', function (e) { EE.push('promise: ' + String(e.reason && e.reason.message || e.reason).slice(0, 140)) });
  function emptyGuard() {
    var c = D.querySelector('.content'); if (!c || !/\/go\//i.test(W.location.pathname) || D.querySelector('.wacc-ov')) return;
    var live = [].some.call(c.children, function (k) { var r = k.getBoundingClientRect(), st = W.getComputedStyle(k); return r.height > 20 && st.display !== 'none' && st.visibility !== 'hidden' }); if (live || c.querySelector('.wano-empty')) return;
    var d = D.createElement('div'); d.className = 'wano-empty'; d.style.cssText = 'margin:24px 16px;padding:18px;border-radius:16px;border:1px solid rgba(255,255,255,.18);background:rgba(127,127,127,.12);font:15px/1.45 system-ui,sans-serif;color:inherit';
    d.innerHTML = '<b style="display:block;font-size:17px;margin-bottom:6px">This screen did not load</b><span>Something on this phone got in the way. Tap the button to clear saved screen data and try again. You stay signed in.</span>' + (EE.length ? '<small style="display:block;margin:10px 0;opacity:.75;word-break:break-word">' + esc(EE.slice(0, 2).join(' | ')) + '</small>' : '<small style="display:block;margin:10px 0;opacity:.75">No error was reported. Page: ' + esc(W.location.pathname.split('/').pop()) + '</small>') + '<button type="button" style="min-height:44px;padding:0 18px;border-radius:12px;border:1px solid currentColor;background:transparent;color:inherit;font:inherit">Clear and retry</button>';
    d.querySelector('button').onclick = function () { try { Object.keys(localStorage).forEach(function (k) { if (k.indexOf('wano.') === 0 && k !== SK) localStorage.removeItem(k) }) } catch (e) { } try { W.sessionStorage.clear() } catch (e) { } W.location.reload() };
    c.appendChild(d);
  }
  W.setTimeout(function () { try { emptyGuard() } catch (e) { } }, 5000);
  W.WanoAccount = { open: open, needPhone: needPhone, ensure: ensure, openOwner: function () { loadOwner(function () { W.WanoOwner.open() }, function () { }) }, api: api, apiUp: apiUp, user: function () { var s = sess(); return s && s.user || null }, token: function () { var s = sess(); return s && s.token || null }, signedIn: function () { return !!sess() }, signOut: function () { put(null) } };
})(window, document);
