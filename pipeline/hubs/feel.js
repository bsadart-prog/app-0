/* WanoFeel: one small module for how WANO feels under the thumb.
   1. Haptics: a short tick for every card a swipe lands on (roulette detent), every wheel or picker step, the orbit, the page edges and taps on buttons.
      Android (Chrome) uses the vibration API. iPhone has no such API; Safari there only answers taps, through a hidden switch, so scroll ticks do not play on iPhone.
      Off if the phone asks for reduced motion or if localStorage wano-haptics is "off". Never fires before the first touch (browsers block it).
   2. Roulette: swipable card rows turn like a wheel (depth, tilt, dim) as they pass the middle. */
(function () {
  if (window.WanoFeel) return;
  var D = document, W = window, active = false, off = false, rm = false, sw = null, lastT = 0;
  try { off = localStorage.getItem('wano-haptics') === 'off' } catch (e) { }
  try { rm = W.matchMedia && W.matchMedia('(prefers-reduced-motion: reduce)').matches } catch (e) { }
  ['pointerdown', 'touchstart', 'keydown'].forEach(function (ev) { D.addEventListener(ev, function () { active = true }, { passive: true, capture: true }) });
  function ios() { try { if (!sw) { var l = D.createElement('label'); l.setAttribute('aria-hidden', 'true'); l.style.cssText = 'position:fixed;left:-120px;top:0;width:1px;height:1px;opacity:0;pointer-events:none'; var i = D.createElement('input'); i.type = 'checkbox'; i.setAttribute('switch', ''); l.appendChild(i); D.body.appendChild(l); sw = l } sw.click() } catch (e) { } }
  function tick(ms) {
    if (off || rm || !active) return; var n = Date.now(); if (n - lastT < 35) return; lastT = n;
    try { if (navigator.vibrate) { navigator.vibrate(ms || 9); return } } catch (e) { }
    ios()
  }
  /* detents: any scroller that snaps (hero cards, rows, wheels, pickers) ticks when the card or row under it changes */
  var seen = typeof WeakMap === 'function' ? new WeakMap() : null, pend = new Set ? new Set() : null, raf = 0;
  function snapIdx(t) {
    var st = W.getComputedStyle(t).scrollSnapType || ''; if (!st || st === 'none') return -1;
    var k = t.children; if (!k || k.length < 2) return -1; var x = st.indexOf('x') === 0 || st.indexOf('inline') === 0;
    var pitch = x ? (k[1].offsetLeft - k[0].offsetLeft) : (k[1].offsetTop - k[0].offsetTop); if (!pitch) return -1;
    return Math.round((x ? t.scrollLeft : t.scrollTop) / pitch)
  }
  D.addEventListener('scroll', function (e) {
    var t = e.target; if (!t || t.nodeType !== 1 || !seen) return; pend.add(t);
    if (!raf) raf = requestAnimationFrame(function () { raf = 0; pend.forEach(function (el) { var i = snapIdx(el); if (i < 0) return; var p = seen.get(el); if (p !== undefined && p !== i) tick(18); seen.set(el, i) }); pend.clear() })
  }, { passive: true, capture: true });
  /* page edges */
  var atEdge = 0;
  W.addEventListener('scroll', function () {
    var y = W.scrollY, max = D.documentElement.scrollHeight - W.innerHeight, e = y <= 0 ? 1 : (max > 0 && y >= max - 1 ? 2 : 0);
    if (e && e !== atEdge) tick(14); atEdge = e
  }, { passive: true });
  /* active scroll: while the page itself is moving, no roulette or orbit takes the touch, so a scroll never spins a wheel; they wake when it stops */
  (function () { var t = 0, R = D.documentElement; W.addEventListener('scroll', function () { R.classList.add('wf-scrolling'); clearTimeout(t); t = setTimeout(function () { R.classList.remove('wf-scrolling') }, 160) }, { passive: true }) })();
  var st0 = D.createElement('style'); st0.textContent = 'html.wf-scrolling .hb-bb-track,html.wf-scrolling .bb-track,html.wf-scrolling .ob-stage,html.wf-scrolling [data-wheel]{pointer-events:none}'; D.head.appendChild(st0);
  /* taps */
  D.addEventListener('pointerdown', function (e) { var t = e.target && e.target.closest && e.target.closest('button,a,[role=button],[data-go],[data-ud],[data-sx],[data-fx]'); if (t) tick(6) }, { passive: true, capture: true });
  /* roulette */
  function wheel(track, sel, o) {
    if (!track || track.getAttribute('data-wheel')) return; o = o || {}; track.setAttribute('data-wheel', '1');
    var ang = o.angle == null ? 34 : o.angle, sc = o.scale == null ? .1 : o.scale, dim = o.dim == null ? .4 : o.dim, busy = false;
    function paint() {
      busy = false; var its = track.querySelectorAll(sel), mid = track.clientWidth / 2;
      for (var i = 0; i < its.length; i++) {
        var it = its[i], c = (it.offsetLeft - track.offsetLeft) - track.scrollLeft + it.offsetWidth / 2, a = (c - mid) / (it.offsetWidth || 1); a = Math.max(-1.3, Math.min(1.3, a)); var q = Math.min(1, Math.abs(a));
        if (o.morph) { /* billboards: every slide is held in place and the next one dissolves into it, so there is no sliding edge and no dark gap; the swipe still scrolls underneath */
          var raw = (c - mid); it.style.transform = 'translate3d(' + (-raw).toFixed(1) + 'px,0,0) scale(' + (1 + q * .045).toFixed(3) + ')'; it.style.opacity = Math.min(1, 2 * (1 - q)).toFixed(2); it.style.zIndex = Math.round((1 - q) * 100); it.style.pointerEvents = q >= 1 ? 'none' : ''; continue
        }
        it.style.transform = 'perspective(900px) rotateY(' + (-a * ang).toFixed(2) + 'deg) scale(' + (1 - q * sc).toFixed(3) + ')'; it.style.opacity = (1 - q * dim).toFixed(2)
      }
    }
    track.addEventListener('scroll', function () { if (!busy) { busy = true; requestAnimationFrame(paint) } }, { passive: true }); W.addEventListener('resize', paint); paint(); setTimeout(paint, 300); track._wheel = paint;
    /* settle: the browser's own snapping aims at the destination card while it is still tilted, so it can stop tens of pixels short and leave
       a card cut off with a sliver of the next one showing. Once motion has stopped (and no finger is down), nudge onto the exact card start. */
    var held = false, st = 0, snapWas = null;
    function lx(e) { return e.offsetLeft - (e.offsetParent === track ? 0 : track.offsetLeft) }
    function snapBack() { if (snapWas !== null) { track.style.scrollSnapType = snapWas; snapWas = null } }
    function aim(e) { var mx = track.scrollWidth - track.clientWidth; return Math.max(0, Math.min(mx, lx(e) + e.offsetWidth / 2 - track.clientWidth / 2)) }   // where this card sits centred
    function settle() {
      if (held) return; var its = track.querySelectorAll(sel), sx = track.scrollLeft, best = null, bd = 1e9;
      for (var i = 0; i < its.length; i++) { var d = Math.abs(aim(its[i]) - sx); if (d < bd) { bd = d; best = its[i] } }
      if (!best || bd < .6 || bd > track.clientWidth * .45) { snapBack(); return }
      if (snapWas === null) snapWas = track.style.scrollSnapType; track.style.scrollSnapType = 'none';
      track.scrollTo({ left: aim(best), behavior: 'smooth' }); setTimeout(function () { if (!held) snapBack() }, 320)
    }
    track.addEventListener('scroll', function () { clearTimeout(st); st = setTimeout(settle, 150) }, { passive: true });
    ['touchstart', 'pointerdown'].forEach(function (ev) { track.addEventListener(ev, function () { held = true; clearTimeout(st); snapBack() }, { passive: true }) });
    ['touchend', 'touchcancel', 'pointerup', 'pointercancel'].forEach(function (ev) { track.addEventListener(ev, function () { held = false; clearTimeout(st); st = setTimeout(settle, 220) }, { passive: true }) })
  }
  function scan() {
    D.querySelectorAll('.hb-bb-track:not([data-wheel])').forEach(function (t) { wheel(t, '.hb-bb-s', { morph: true }) });
    D.querySelectorAll('.bb-track:not([data-wheel])').forEach(function (t) { wheel(t, '.bb-slide', { morph: true }) })
  }
  if (W.MutationObserver) new MutationObserver(function () { scan() }).observe(D.documentElement, { childList: true, subtree: true });
  if (D.readyState !== 'loading') scan(); else D.addEventListener('DOMContentLoaded', scan);
  W.WanoFeel = { tick: tick, wheel: wheel, scan: scan, set: function (on) { off = !on; try { localStorage.setItem('wano-haptics', on ? 'on' : 'off') } catch (e) { } } };
})();
