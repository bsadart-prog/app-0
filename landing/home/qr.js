/* WANO QR sheet + double-shake gesture (shell-level, like the Go button).
   - A double phone shake (or the header QR button) pulls the QR sheet up. What the QR is for depends on the screen:
       scope "landing"  -> pay at a shop's till, or collect an order (a GoErrand / GoList runner or the shopper at the shop)
       scope "relay"    -> GoRelay handshakes, pickup to final recipient (the Go screens set WanoQR.setScope("relay"))
   - The code is never a stored picture. It is drawn on the phone from a short-lived token (default 60 s) that WANO's own server mints for
     the signed-in person. The QR never carries an amount and never moves money: the shop enters the amount and the person approves it on their phone.
   - The QR is drawn by the vendored encoder in qrlib.js (no outside QR service, so no third party sees who shows a code where).
   - Real tokens: set WanoQR.provider = function(mode){ return Promise.resolve({payload:"...", ttl:60}) } (the Worker call). The built-in provider is a preview only. */
(function () {
  var D = document, W = window, LS = null;
  try { LS = W.localStorage } catch (e) {}
  var get = function (k) { try { return LS && LS.getItem(k) } catch (e) { return null } };
  var set = function (k, v) { try { LS && LS.setItem(k, v) } catch (e) {} };

  var SCOPES = {
    landing: {
      title: "Your WANO code",
      all: "One code covers everything waiting on you here: payments at a till and orders being collected.",
      modes: [
        { k: "pay", label: "Pay", head: "Pay at the till", text: "Show this at the shop's checkout. The shop scans it, then you approve the amount on your phone." },
        { k: "pickup", label: "Collect an order", head: "Collect an order", text: "Show this at the shop when an order you placed is collected, by you or by your runner. The shop scans it and hands the goods over." }
      ]
    },
    relay: {
      title: "Parcel handoff",
      all: "One code covers every parcel in your hands or on its way to you. Each scan is time-stamped and recorded.",
      modes: [{ k: "handoff", label: "Handoff", head: "Hand over the parcel", text: "Show this at every handoff, from pickup to the final recipient. Each scan is time-stamped and recorded." }]
    }
  };

  /* ---------- the sheet ---------- */
  var css = '.qrs{position:fixed;inset:0;z-index:200;display:none;font-family:var(--ff,system-ui,sans-serif)}.qrs.on{display:block}' +
    '.qrs-scrim{position:absolute;inset:0;background:rgba(2,6,4,.66);opacity:0;transition:opacity .3s}.qrs.show .qrs-scrim{opacity:1}' +
    '.qrs-sheet{position:absolute;left:0;right:0;bottom:0;margin:0 auto;max-width:520px;border-radius:28px 28px 0 0;background:var(--bg-mid,#0b1712);color:var(--ink,#eef7f4);border:1px solid var(--glass-border,rgba(255,255,255,.14));border-bottom:0;padding:10px 18px calc(18px + env(safe-area-inset-bottom,0px));transform:translateY(105%);transition:transform .42s cubic-bezier(.2,.9,.25,1);box-shadow:0 -18px 50px rgba(0,0,0,.45);display:grid;gap:12px;justify-items:center}' +
    '.qrs.show .qrs-sheet{transform:none}' +
    '.qrs-sheet{max-height:94vh;overflow-y:auto;overscroll-behavior:contain}' +
    '.qrs-pend{width:100%;display:grid;gap:8px;border-top:1px solid var(--glass-border,rgba(255,255,255,.14));padding-top:12px}.qrs-pend h4{margin:0;display:flex;align-items:center;justify-content:space-between;font-size:12px;font-weight:500;letter-spacing:.12em;text-transform:uppercase;color:var(--ink-dim,rgba(238,247,244,.8))}.qrs-pend h4 b{min-width:22px;height:22px;border-radius:99px;display:grid;place-items:center;font-size:12px;font-weight:500;background:rgb(var(--teal,45,214,193));color:#04120e;letter-spacing:0}' +
    '.qrs-pend ul{margin:0;padding:0;list-style:none;display:grid;gap:6px;max-height:150px;overflow-y:auto}.qrs-pend li{display:grid;gap:1px;padding:9px 12px;border-radius:14px;border:1px solid var(--glass-border,rgba(255,255,255,.16));font-size:14px;line-height:1.3}.qrs-pend li small{font-size:12.5px;color:var(--ink-dim,rgba(238,247,244,.8))}.qrs-pend p{margin:0;font-size:13px;line-height:1.45;color:var(--ink-dim,rgba(238,247,244,.8))}' +
    '.qrs-grab{width:42px;height:4px;border-radius:9px;background:var(--ink-faint,rgba(238,247,244,.4));opacity:.6}' +
    '.qrs-top{display:flex;align-items:center;justify-content:space-between;width:100%}.qrs-top h2{margin:0;font-size:18px;font-weight:600;letter-spacing:-.01em}' +
    '.qrs-x{width:36px;height:36px;border-radius:50%;border:1px solid var(--glass-border,rgba(255,255,255,.2));background:none;color:inherit;display:grid;place-items:center;cursor:pointer;padding:0}.qrs-x svg{width:18px;height:18px;stroke:currentColor;fill:none;stroke-width:2;stroke-linecap:round}' +
    '.qrs-tabs{display:grid;grid-auto-flow:column;grid-auto-columns:1fr;gap:4px;width:100%;padding:4px;border-radius:99px;border:1px solid var(--glass-border,rgba(255,255,255,.18))}' +
    '.qrs-tabs button{border:0;background:none;color:var(--ink-dim,rgba(238,247,244,.8));font:500 14px var(--ff,system-ui,sans-serif);padding:9px 8px;border-radius:99px;cursor:pointer}' +
    '.qrs-tabs button[aria-selected="true"]{background:rgb(var(--teal,45,214,193));color:#04120e;font-weight:600}' +
    '.qrs-card{position:relative;background:#fff;border-radius:24px;padding:10px;box-shadow:0 0 0 1px rgba(255,255,255,.25),0 14px 36px rgba(0,0,0,.35);line-height:0}' +
    '.qrs-card canvas{display:block;image-rendering:pixelated;border-radius:14px;transition:opacity .25s}.qrs-card.swap canvas{opacity:0}' +
    '.qrs-scan{position:absolute;left:14px;right:14px;top:14px;height:2px;border-radius:2px;background:linear-gradient(90deg,transparent,rgba(var(--teal,45,214,193),.95),transparent);box-shadow:0 0 12px rgba(var(--teal,45,214,193),.9);animation:qrs-scan 2.8s ease-in-out infinite;pointer-events:none}' +
    '@keyframes qrs-scan{0%,100%{transform:translateY(0);opacity:0}12%{opacity:1}50%{transform:translateY(var(--qs,220px));opacity:1}62%{opacity:0}}' +
    '.qrs-time{width:100%;display:grid;gap:6px;justify-items:center}.qrs-bar{width:min(232px,70%);height:4px;border-radius:9px;background:var(--glass-border,rgba(255,255,255,.18));overflow:hidden}.qrs-bar i{display:block;height:100%;width:100%;border-radius:9px;background:rgb(var(--teal,45,214,193));transform-origin:left;transform:scaleX(var(--p,1))}' +
    '.qrs-t{font-size:13px;color:var(--ink-dim,rgba(238,247,244,.8));font-variant-numeric:tabular-nums}' +
    '.qrs-h{margin:2px 0 0;font-size:16px;font-weight:600;text-align:center}.qrs-p{margin:0;font-size:14px;line-height:1.5;text-align:center;color:var(--ink-dim,rgba(238,247,244,.84));max-width:34ch}' +
    '.qrs-hint{display:flex;align-items:center;gap:10px;font-size:13px;color:var(--ink-dim,rgba(238,247,244,.8));padding:8px 14px;border-radius:99px;border:1px solid var(--glass-border,rgba(255,255,255,.16))}' +
    '.qrs-hint svg{width:20px;height:20px;stroke:rgb(var(--teal,45,214,193));fill:none;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round;animation:qrs-rock 1.4s ease-in-out infinite;transform-origin:50% 90%}' +
    '@keyframes qrs-rock{0%,60%,100%{transform:rotate(0)}10%{transform:rotate(-16deg)}20%{transform:rotate(14deg)}30%{transform:rotate(-12deg)}40%{transform:rotate(10deg)}}' +
    '.qrs-hint button{border:0;background:none;color:rgb(var(--teal,45,214,193));font:500 13px var(--ff,system-ui,sans-serif);padding:0;cursor:pointer}' +
    ':root[data-theme="light"] .qrs-sheet{background:#fff;box-shadow:0 -14px 40px rgba(16,32,27,.22)}:root[data-theme="light"] .qrs-scrim{background:rgba(16,32,27,.5)}:root[data-theme="light"] .qrs-card{box-shadow:0 0 0 1px rgba(16,32,27,.14),0 10px 28px rgba(16,32,27,.18)}:root[data-theme="light"] .qrs-tabs button[aria-selected="true"]{background:#0b7d70;color:#fff}:root[data-theme="light"] .qrs-bar i{background:#0b7d70}:root[data-theme="light"] .qrs-hint svg{stroke:#0b7d70}:root[data-theme="light"] .qrs-hint button{color:#0b7d70}' +
    '@media (prefers-reduced-motion:reduce){.qrs-sheet,.qrs-scrim{transition:none}.qrs-scan,.qrs-hint svg{animation:none}}';
  var st = D.createElement("style"); st.textContent = css; D.head.appendChild(st);

  var root = D.createElement("div"); root.className = "qrs"; root.setAttribute("role", "dialog"); root.setAttribute("aria-modal", "true"); root.setAttribute("aria-label", "Your WANO code");
  root.innerHTML = '<div class="qrs-scrim"></div><div class="qrs-sheet"><div class="qrs-grab"></div>' +
    '<div class="qrs-top"><h2 id="qrsTitle"></h2><button class="qrs-x" type="button" aria-label="Close"><svg viewBox="0 0 24 24"><path d="M6 6l12 12M18 6L6 18"/></svg></button></div>' +
    '<div class="qrs-tabs" id="qrsTabs" role="tablist"></div>' +
    '<div class="qrs-card" id="qrsCard"><canvas id="qrsCv"></canvas><i class="qrs-scan"></i></div>' +
    '<div class="qrs-time"><div class="qrs-bar"><i id="qrsBar"></i></div><div class="qrs-t" id="qrsT"></div></div>' +
    '<h3 class="qrs-h" id="qrsH"></h3><p class="qrs-p" id="qrsP"></p>' +
    '<div class="qrs-pend" id="qrsPend"><h4><span>Covered by this code</span><b id="qrsN">0</b></h4><ul id="qrsL"></ul><p id="qrsE"></p></div>' +
    '<div class="qrs-hint" id="qrsHint"><svg viewBox="0 0 24 24"><rect x="7" y="3" width="10" height="18" rx="2.4"/><path d="M11 18h2"/></svg><span>Shake your phone twice to open this from anywhere.</span><button type="button" id="qrsEn" hidden>Turn on</button></div></div>';
  D.body.appendChild(root);
  var $ = function (id) { return D.getElementById(id) };

  /* ---------- tokens ---------- */
  var rnd = function (n) { var a = new Uint8Array(n), s = "", i; (W.crypto || {}).getRandomValues ? W.crypto.getRandomValues(a) : a.forEach(function (_, j) { a[j] = Math.random() * 256 }); for (i = 0; i < n; i++) s += "abcdefghjkmnpqrstuvwxyz23456789"[a[i] % 31]; return s };
  /* preview provider only; the real one calls WANO's server for a signed, single-purpose token */
  var provider = function (mode) { return Promise.resolve({ payload: "wano://q/1/" + mode + "/" + rnd(14), ttl: 60 }) };

  /* what is waiting right now. The code itself carries one short-lived handle only; WANO's server resolves it to these items for whoever scans it.
     The real provider returns [{t:'Order at ...', s:'Ready for pickup'}]; the preview reads window.WANO_PENDING */
  var pending = function (sc, m) { var P = W.WANO_PENDING || {}; return Promise.resolve(((P[sc] || {})[m]) || []) };
  function paint(items) {
    var ul = $("qrsL"), c = cfg(); ul.innerHTML = ""; $("qrsN").textContent = items.length;
    items.forEach(function (it) { var li = D.createElement("li"), a = D.createElement("span"), b = D.createElement("small"); a.textContent = it.t; b.textContent = it.s || ""; li.appendChild(a); if (it.s) li.appendChild(b); ul.appendChild(li) });
    ul.style.display = items.length ? "" : "none";
    $("qrsE").textContent = items.length ? c.all : "Nothing is waiting right now. " + c.all
  }
  var scope = "landing", mode = null, tok = null, tmr = 0, raf = 0, lock = null, openAt = 0;
  function cfg() { return SCOPES[scope] || SCOPES.landing }

  // The encoder (28KB) is fetched the first time a code is drawn, so it never slows the landing's first paint. It is cached after that.
  var libWait = null;
  function withLib(fn) {
    if (W.WanoQRLib) return fn();
    if (!libWait) libWait = new Promise(function (ok, no) { var s = D.createElement("script"); s.src = "/home/qrlib.js"; s.onload = ok; s.onerror = function () { libWait = null; no() }; D.head.appendChild(s) });
    libWait.then(fn, function () { var c = $("qrsCard"); if (c) c.setAttribute("data-err", "1") })
  }
  function draw(text) { withLib(function () { drawNow(text) }) }
  function drawNow(text) {
    var cv = $("qrsCv"), dpr = Math.min(W.devicePixelRatio || 1, 3), q = new W.WanoQRLib(0, 0), n, ms, tot, c, r, k;
    q.addData(text); q.make(); n = q.getModuleCount();
    ms = Math.max(2, Math.floor(232 * dpr / (n + 8))); tot = ms * (n + 8);
    cv.width = cv.height = tot; cv.style.width = cv.style.height = (tot / dpr) + "px";
    c = cv.getContext("2d"); c.fillStyle = "#fff"; c.fillRect(0, 0, tot, tot); c.fillStyle = "#0a1411";
    for (r = 0; r < n; r++) for (k = 0; k < n; k++) if (q.isDark(r, k)) c.fillRect((k + 4) * ms, (r + 4) * ms, ms, ms);
    $("qrsCard").style.setProperty("--qs", (tot / dpr - 6) + "px")
  }

  function mint(first) {
    var m = mode, card = $("qrsCard");
    return Promise.resolve(W.WanoQR.provider(m)).then(function (t) {
      if (m !== mode || !root.classList.contains("on")) return;
      tok = { exp: performance.now() + (t.ttl || 60) * 1000, ttl: (t.ttl || 60) * 1000 };
      if (!first) { card.classList.add("swap"); setTimeout(function () { draw(t.payload); card.classList.remove("swap") }, 220) } else draw(t.payload);
      tick()
    })
  }
  function tick() {
    cancelAnimationFrame(raf);
    (function f() {
      if (!root.classList.contains("on") || !tok) return;
      var left = tok.exp - performance.now(), p = Math.max(0, left / tok.ttl);
      $("qrsBar").style.setProperty("--p", p.toFixed(4)); $("qrsT").textContent = left > 0 ? "New code in " + Math.ceil(left / 1000) + " s" : "Refreshing…";
      if (left <= 0) { tok = null; mint(false); return }
      raf = requestAnimationFrame(f)
    })()
  }

  function setMode(k) {
    mode = k; var m = cfg().modes.filter(function (x) { return x.k === k })[0] || cfg().modes[0];
    [].forEach.call($("qrsTabs").children, function (b) { b.setAttribute("aria-selected", b.getAttribute("data-k") === m.k ? "true" : "false") });
    $("qrsH").textContent = m.head; $("qrsP").textContent = m.text; tok = null; mint(true);
    paint([]); Promise.resolve(W.WanoQR.pending(scope, m.k)).then(function (it) { if (m.k === mode) paint(it || []) })
  }
  function build() {
    var c = cfg(), tabs = $("qrsTabs"); $("qrsTitle").textContent = c.title; tabs.innerHTML = ""; tabs.style.display = c.modes.length > 1 ? "" : "none";
    c.modes.forEach(function (m) { var b = D.createElement("button"); b.type = "button"; b.setAttribute("role", "tab"); b.setAttribute("data-k", m.k); b.textContent = m.label; b.addEventListener("click", function () { setMode(m.k) }); tabs.appendChild(b) });
  }
  function open(o) {
    o = o || {}; if (o.scope) scope = o.scope; if (root.classList.contains("on")) return;
    build(); root.classList.add("on"); openAt = performance.now(); void root.offsetWidth; root.classList.add("show");
    setMode(o.mode || cfg().modes[0].k);
    needsEnable();
    try { navigator.wakeLock && navigator.wakeLock.request("screen").then(function (l) { lock = l }).catch(function () {}) } catch (e) {}
    D.documentElement.style.overflow = "hidden"
  }
  function close() {
    if (!root.classList.contains("on")) return; root.classList.remove("show"); cancelAnimationFrame(raf); tok = null;
    setTimeout(function () { root.classList.remove("on") }, 420); D.documentElement.style.overflow = "";
    try { lock && lock.release(); lock = null } catch (e) {}
  }
  root.querySelector(".qrs-scrim").addEventListener("click", close); root.querySelector(".qrs-x").addEventListener("click", close);
  D.addEventListener("keydown", function (e) { if (e.key === "Escape") close() });

  /* ---------- the double shake ----------
     A "shake" is a burst of at least 3 hard jolts inside 1.1 s. A double shake is two bursts with a short still moment between them,
     after a quiet moment before the first one. A bumpy boda ride is a continuous rattle with no still moment, so it does not count. */
  function Shake(cb, o) {
    o = o || {}; var T = { jolt: o.jolt || 12, debounce: 60, burstGap: 230, burstMin: 3, burstMax: 1100, gapMin: 140, gapMax: 1000, quiet: 600, settle: 260, keep: 4000 }, peaks = [], fired = -1e9;
    function bursts() {
      var out = [], i, b = null;
      for (i = 0; i < peaks.length; i++) { if (b && peaks[i] - b.e <= T.burstGap) { b.e = peaks[i]; b.n++ } else { if (b) out.push(b); b = { s: peaks[i], e: peaks[i], n: 1 } } }
      if (b) out.push(b); return out
    }
    this.feed = function (t, x, y, z) {
      var dev = Math.abs(Math.sqrt(x * x + y * y + z * z) - 9.81);
      if (dev > T.jolt && (!peaks.length || t - peaks[peaks.length - 1] >= T.debounce)) peaks.push(t);
      while (peaks.length && t - peaks[0] > T.keep) peaks.shift();
      var bs = bursts(); if (bs.length < 2 || t - fired < (o.cooldown || 5000)) return;
      var b2 = bs[bs.length - 1], b1 = bs[bs.length - 2], i, quiet = true;
      if (b1.n < T.burstMin || b2.n < T.burstMin || b1.e - b1.s > T.burstMax || b2.e - b2.s > T.burstMax) return;
      var gap = b2.s - b1.e; if (gap < T.gapMin || gap > T.gapMax) return;
      if (t - b2.e < T.settle) return;
      for (i = 0; i < bs.length - 2; i++) if (b1.s - bs[i].e < T.quiet) quiet = false;
      if (!quiet) return;
      fired = t; peaks.length = 0; cb()
    }
  }

  var enabled = false, motionOn = false, sh = new Shake(function () {
    if (get("wano.shake") === "off" || D.visibilityState !== "visible" || root.classList.contains("on")) return;
    var a = D.activeElement; if (a && /^(INPUT|TEXTAREA|SELECT)$/.test(a.tagName)) return;
    try { navigator.vibrate && navigator.vibrate([16, 50, 16]) } catch (e) {}
    open({})
  });
  function onMotion(e) { var a = e.accelerationIncludingGravity; if (a && a.x != null) sh.feed(performance.now(), a.x, a.y, a.z) }
  function startMotion() { if (motionOn) return; motionOn = true; W.addEventListener("devicemotion", onMotion) }
  var needPerm = typeof W.DeviceMotionEvent !== "undefined" && typeof W.DeviceMotionEvent.requestPermission === "function";
  function askPerm() {
    if (!needPerm) { startMotion(); return Promise.resolve("granted") }
    return W.DeviceMotionEvent.requestPermission().then(function (r) { if (r === "granted") startMotion(); needsEnable(); return r }).catch(function () { return "denied" })
  }
  function needsEnable() { var b = $("qrsEn"); b.hidden = !(needPerm && !motionOn) }
  $("qrsEn").addEventListener("click", askPerm);
  if (!needPerm && "DeviceMotionEvent" in W) startMotion();   /* Android: no permission prompt */

  W.WanoQR = {
    open: open, close: close, provider: provider, pending: pending, scopes: SCOPES,
    setScope: function (s) { if (SCOPES[s]) scope = s },
    Shake: Shake,                      /* exposed so the detector can be tested without a phone */
    enableShake: askPerm
  };
  /* header button: also the iOS permission moment, since iOS only allows asking from a tap */
  D.addEventListener("click", function (e) { var b = e.target.closest && e.target.closest("#hQr"); if (!b) return; if (needPerm && !motionOn) askPerm(); open({}) });
})();
