/* WANO billboards, customer side: asks the server which ads and WANO slides to show in a carousel, and draws them as ordinary slides.
   If the server cannot be reached or has nothing, the carousel stays exactly as built (WANO's own slides). Self-contained. */
(function (W, D) {
  if (W.WanoAds) return;
  var TONE = { mint: ['#0f6f66', '#2dd6c1'], coral: ['#9a3b2b', '#ff7a59'], gold: ['#7a5a12', '#f0c860'], sky: ['#1d4f8a', '#5fb0ff'], rose: ['#8a2a55', '#ff7acb'], violet: ['#4b3a99', '#9a8cff'], sand: ['#6b5a3e', '#d9c7a0'] };
  function base() { return W.WANO_API || 'https://wano-api.wanoapp.workers.dev' }
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] }) }
  function slug(s) { return String(s || '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '').slice(0, 40) }
  function cell() { var h = W.WANO_HERE; if (!h) { try { var c = JSON.parse(localStorage.getItem('wano.place.v1') || 'null'); h = c && c.h } catch (e) { } } return h && h.village ? slug(h.village) : '' }
  function seed() { try { var s = sessionStorage.getItem('wano.adseed'); if (!s) { s = String(Math.floor(Math.random() * 1e6)); sessionStorage.setItem('wano.adseed', s) } return s } catch (e) { return '0' } }
  function interests() { try { return (JSON.parse(localStorage.getItem('wano.interests') || '[]') || []).map(slug).filter(Boolean).slice(0, 8).join(',') } catch (e) { return '' } }
  // placement: 'home' | 'cat' (o.hub) | 'biz' (o.biz). Resolves to an array of slides, [] on any trouble.
  function feed(placement, o) {
    o = o || {}; var q = 'placement=' + placement + '&s=' + seed() + (o.hub ? '&hub=' + encodeURIComponent(o.hub) : '') + (o.biz ? '&biz=' + encodeURIComponent(o.biz) : '') + (cell() ? '&cell=' + cell() : '') + (placement === 'home' && interests() ? '&interests=' + encodeURIComponent(interests()) : '');
    return fetch(base() + '/v1/ads/feed?' + q).then(function (r) { return r.ok ? r.json() : { slides: [] } }).then(function (j) { W.WANO_ADS_OFF = j.off || []; return j.slides || [] }).catch(function () { return [] });
  }
  function grad(t) { var c = TONE[t] || TONE.mint; return 'linear-gradient(150deg,' + c[0] + ',' + c[1] + ')' }
  // '#/H9-C03' -> where it opens. On a hub page of the same hub: just the route; otherwise the hub's own address.
  function open(route) {
    var m = /^#\/(H(\d+))(?:-[\w-]+)?$/.exec(route || ''); if (!m) return;
    var dir = (W.WANO_HUBDIR || {})[m[1]], here = /\/hub-([\w-]+)\//.exec(location.pathname);
    if ((W.WANO_HUBID && W.WANO_HUBID === m[1]) || (here && dir && here[1] === dir)) { location.hash = route.slice(1); return }
    if (dir) location.href = (here ? '../' : '../') + 'hub-' + dir + '/' + route;
  }
  function tag(s) { return s.kind === 'house' ? 'WANO' : (s.nation ? 'Promoted · Nationwide' : 'Promoted') + (s.by ? ' · ' + esc(s.by) : '') }
  // landing slide (inside .bb-track)
  // a picture the owner uploaded sits behind the words, with a dark wash so the text stays readable in light and dark
  // The owner chooses how the photo sits: "fill" covers the visible area around a point they tapped (the faces), "whole" shows the entire photo on the slide's colour.
  // The photo gets its own layer that starts below the header (on the main billboard the slide runs underneath the header and search bar, which hid the top of every picture).
  function pic(d, s, top) {
    var u = s.img; if (!u) return; if (/^m:M-/.test(u)) u = base() + '/v1/media/' + u.slice(2); if (!/^(https:|data:image\/|http:\/\/localhost[:\/])/.test(u)) return;
    var wash = 'linear-gradient(0deg,rgba(0,0,0,0),rgba(0,0,0,0))', q = 'url("' + u.replace(/"/g, '') + '")', ph = D.createElement('i');
    ph.className = 'bb-ph'; ph.setAttribute('aria-hidden', 'true');
    ph.style.cssText = 'position:absolute;left:0;right:0;bottom:0;top:' + (top || 0) + ';z-index:0;pointer-events:none;background:' + (s.fit === 'whole' ? wash + ',' + q + ' center/contain no-repeat' : wash + ',' + q + ' ' + (s.fx == null ? 50 : +s.fx) + '% ' + (s.fy == null ? 50 : +s.fy) + '%/cover no-repeat');
    if (getComputedStyle(d).position === 'static') d.style.position = 'relative';
    d.insertBefore(ph, d.firstChild)
  }
  // video: a muted YouTube clip that plays only while its slide is on screen, stops at the seconds cap and starts over. On data saver it stays a still.
  function vid(d, s, top) {
    var m = /^yt:([\w-]{11})$/.exec(s.video || ''); if (!m) return; var id = m[1], cap = Math.max(3, Math.min(60, +s.vsecs || 15));
    var box = D.createElement('div'); box.className = 'bb-vid'; box.setAttribute('aria-hidden', 'true');
    box.style.cssText = 'position:absolute;left:0;right:0;bottom:0;top:' + (top || 0) + ';z-index:0;pointer-events:none;overflow:hidden;background:#000 url("https://i.ytimg.com/vi/' + id + '/hqdefault.jpg") center/cover no-repeat';
    var wash = D.createElement('i'); wash.style.cssText = 'position:absolute;inset:0;background:none;z-index:2'; 
    if (getComputedStyle(d).position === 'static') d.style.position = 'relative';
    d.insertBefore(box, d.firstChild); box.appendChild(wash);
    var c = W.navigator.connection, saver = !!(c && (c.saveData || /(^|-)2g$/.test(c.effectiveType || ''))), on = false, f = null;
    if (saver || !W.IntersectionObserver) return;
    function play(yes) {
      if (yes && !f) { f = D.createElement('iframe'); f.setAttribute('allow', 'autoplay'); f.setAttribute('tabindex', '-1'); f.setAttribute('title', ''); f.loading = 'lazy';
        f.style.cssText = 'position:absolute;left:50%;top:50%;width:177.8%;height:100%;min-width:100%;min-height:56.25vw;transform:translate(-50%,-50%);border:0;pointer-events:none;opacity:0;transition:opacity .5s';
        f.src = 'https://www.youtube-nocookie.com/embed/' + id + '?autoplay=1&mute=1&controls=0&playsinline=1&rel=0&modestbranding=1&disablekb=1&iv_load_policy=3&start=0&end=' + cap + '&loop=1&playlist=' + id;
        f.addEventListener('load', function () { setTimeout(function () { if (f) f.style.opacity = '1' }, 900) }); box.insertBefore(f, wash) }
      else if (!yes && f) { f.remove(); f = null }
    }
    new IntersectionObserver(function (es) { play(es[0].intersectionRatio > .6 && !D.hidden) }, { threshold: [0, .6, 1] }).observe(d);
  }
  function landingSlide(s) {
    var d = D.createElement('div'); d.className = 'bb-slide bb-live'; d.setAttribute('data-ad', s.id);
    d.style.background = grad(s.tone);
    d.innerHTML = '<div class="bb-copy"><span class="bb-tag">' + tag(s) + '</span><h1>' + esc(s.headline) + '</h1>' + (s.line ? '<p>' + esc(s.line) + '</p>' : '') + (s.cta && s.route ? '<button class="bb-cta" type="button">' + esc(s.cta) + '</button>' : '') + '</div>';
    var b = d.querySelector('button'); if (b) b.addEventListener('click', function () { open(s.route) });
    if (s.video) vid(d, s, 0); else pic(d, s, 0);
    return d;
  }
  // hub slide (inside .hb-bb-track)
  function hubSlide(s) {
    var d = D.createElement('div'); d.className = 'hb-bb-s hb-bb-live'; d.setAttribute('data-ad', s.id); d.style.background = grad(s.tone);
    d.innerHTML = '<div class="hb-bb-c"><span class="hb-tag"><span class="hb-dot"></span>' + tag(s) + '</span><h2>' + esc(s.headline) + '</h2>' + (s.line ? '<p>' + esc(s.line) + '</p>' : '') + (s.cta && s.route ? '<div class="hb-bb-cta">' + esc(s.cta) + '</div>' : '') + '</div>';
    var b = d.querySelector('.hb-bb-cta'); if (b) b.addEventListener('click', function (e) { e.stopPropagation(); open(s.route) });
    if (s.video) vid(d, s, 0); else pic(d, s, 0);
    return d;
  }
  // put slides between the existing ones (every other position) so WANO's own and paid slides alternate.
  // The slides arrive after the person may already be looking at the carousel. Inserting in front of the one on screen would
  // slide the view sideways and let scroll-snap settle between two slides, so: wait while it is moving, switch snapping off,
  // insert, put the same slide back exactly where it was, then give snapping back. done() runs after that.
  function weave(track, kids, make, slides, done) {
    if (!track) { if (done) done(); return }
    if (!track.__wst) { track.__wst = 1; track.addEventListener('scroll', function () { track.__wt = Date.now() }, { passive: true }) }
    if (Date.now() - (track.__wt || 0) < 300 || track.matches(':active')) { setTimeout(function () { weave(track, kids, make, slides, done) }, 320); return }
    // positions by layout (offsetLeft), not by getBoundingClientRect: the cards tilt in 3D while they pass, which moves their drawn edges
    var kidsNow = [].slice.call(track.children), anchor = null, best = 1e9, sx = track.scrollLeft;
    function lx(e) { return e.offsetLeft - (e.offsetParent === track ? 0 : track.offsetLeft) }
    kidsNow.forEach(function (c) { var d = Math.abs(lx(c) - sx); if (d < best) { best = d; anchor = c } });
    var off = anchor ? lx(anchor) - sx : 0, snap = track.style.scrollSnapType, beh = track.style.scrollBehavior;
    track.style.scrollSnapType = 'none'; track.style.scrollBehavior = 'auto';
    var ex = [].slice.call(kids); slides.forEach(function (s, k) { var ref = ex[Math.min(1 + k * 2, ex.length)]; var n = make(s); if (ref) track.insertBefore(n, ref); else track.appendChild(n) });
    if (anchor) track.scrollLeft = lx(anchor) - off;
    if (track._wheel) track._wheel();   // re-tilt every card for the new positions before snapping is allowed to look at them
    requestAnimationFrame(function () { requestAnimationFrame(function () { track.style.scrollSnapType = snap; track.style.scrollBehavior = beh; if (done) done() }) });
  }
  (function () { var st = D.createElement('style'); st.textContent = '.bb-live h1{font-size:clamp(26px,8vw,34px);font-weight:500;line-height:1.08;letter-spacing:-.015em;color:#fff;margin:6px 0 8px;text-wrap:balance;max-width:14ch}.bb-live p,.bb-live .bb-tag{color:#fff}.bb-live p{font-size:15px;opacity:.92;margin:0 0 10px}.bb-live{box-shadow:inset 0 -120px 90px -50px rgba(0,0,0,.4)}.hb-bb-live{box-shadow:inset 0 -110px 80px -50px rgba(0,0,0,.4)}.hb-bb-live::before,.hb-bb-live::after{display:none!important}.hb-bb-live .hb-bb-cta{background:rgba(255,255,255,.22)!important}.hb-bb-live .hb-bb-c,.hb-bb-live .hb-bb-cta,.hb-bb-live h2,.hb-bb-live p,.hb-bb-live .hb-tag{color:#fff!important}'; D.head.appendChild(st) })();
  W.WanoAds = { feed: feed, open: open, landingSlide: landingSlide, hubSlide: hubSlide, weave: weave, slug: slug };
})(window, document);
