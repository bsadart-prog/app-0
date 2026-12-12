/* Speed layer. Three techniques, all invisible when they work:
   1. animations only run while their element is on screen (IntersectionObserver),
   2. sections below the fold are not styled or painted until they near the screen (content-visibility),
   3. on mid and low phones, animations that force a repaint every frame (shimmer, stroke draw, fill, filter, shadow) are switched off; compositor-only ones (transform, opacity) stay. */
(function () {
  try {
    var D = document, W = window, H = D.documentElement;
    var weak = !((navigator.hardwareConcurrency || 4) >= 8 && (navigator.deviceMemory || 4) >= 6);
    var HEAVY = /^(backgroundPosition|backgroundPositionX|backgroundPositionY|strokeDashoffset|strokeDasharray|fill|stroke|filter|boxShadow|textShadow|width|height|top|left|right|bottom|margin|padding|clipPath)$/;
    var st = D.createElement('style');
    st.textContent = '.wp-off{animation-play-state:paused!important}'
      + '.hm-sec:not(.nofade),.wp-cv{content-visibility:auto;contain-intrinsic-size:auto 420px}';
    (D.head || H).appendChild(st);
    var io = 'IntersectionObserver' in W ? new IntersectionObserver(function (es) { es.forEach(function (e) { e.target.classList.toggle('wp-off', !e.isIntersecting) }) }, { rootMargin: '80px' }) : null;
    var seen = new WeakSet(), tick = 0;
    function sweep() {
      tick = 0;
      var an; try { an = D.getAnimations() } catch (e) { return }
      for (var i = 0; i < an.length; i++) {
        var a = an[i], t = a.effect && a.effect.target; if (!t || seen.has(a)) continue; seen.add(a);
        if (weak && a.effect.getKeyframes) {
          var ks = a.effect.getKeyframes(), bad = false;
          for (var k = 0; k < ks.length && !bad; k++) for (var p in ks[k]) if (HEAVY.test(p)) { bad = true; break }
          if (bad && a.animationName) { try { a.cancel(); t.style.animation = 'none'; continue } catch (e) { } }
        }
        if (io && t.nodeType === 1 && !t.__wp) { t.__wp = 1; io.observe(t) }
      }
    }
    function later() { if (!tick) tick = setTimeout(sweep, 350) }
    function go() { sweep(); if ('MutationObserver' in W) new MutationObserver(later).observe(D.body, { childList: true, subtree: true }) }
    if (D.readyState === 'complete') setTimeout(go, 300); else W.addEventListener('load', function () { setTimeout(go, 300) });
  } catch (e) { }
})();
