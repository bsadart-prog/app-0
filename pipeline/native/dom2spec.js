/* DOM -> native display list. Reads a screen exactly as the browser lays it out (positions, fonts, colours, gradients, radii, borders, icons, images)
   and writes a JSON tree the Compose renderer draws with no WebView. Usage: node dom2spec.js <url> <out.json> [width] */
const { chromium } = require('playwright');
function extractInPage(OPT) {
  const FW = (w) => { /* the weight the browser REALLY paints: a page that embeds the static Figtree trio (Regular for 100-400, Medium for 500-800, Bold for 900) shows every 500-800 as Medium */
    try { const fs = [...document.fonts].filter(f => /figtree/i.test(f.family) && f.status === 'loaded' || /figtree/i.test(f.family) && f.status === 'unloaded');
      const f = fs.find(f => { const r = String(f.weight).split(/\s+/).map(Number); const a = r[0], b = r[1] == null ? r[0] : r[1]; return w >= a && w <= b });
      if (f) { const r = String(f.weight).split(/\s+/).map(Number); if (r.length === 2 && r[0] === 500 && r[1] === 800) return 500; if (r.length === 2 && r[0] === 100 && r[1] === 400) return 400; if (r.length === 1 && r[0] === 900) return 700 } } catch (e) { }
    return w };

  OPT = OPT || {};
  // in-flow painted pseudo-elements (list bullets, dots, rules drawn with ::before/::after) become real boxes so the builder measures them
  (function materialize() {
    try {
      const st = document.createElement('style'); st.textContent = '[data-wn-hp~="b"]::before{display:none!important}[data-wn-hp~="a"]::after{display:none!important}'; document.head.appendChild(st);
      const COPY = ['display', 'width', 'height', 'minWidth', 'minHeight', 'marginTop', 'marginRight', 'marginBottom', 'marginLeft', 'flexShrink', 'flexGrow', 'alignSelf', 'verticalAlign', 'backgroundColor', 'backgroundImage', 'borderTopLeftRadius', 'borderTopRightRadius', 'borderBottomRightRadius', 'borderBottomLeftRadius', 'boxShadow', 'opacity', 'borderTop', 'borderBottom', 'borderLeft', 'borderRight', 'boxSizing'];
      Array.from(document.body.querySelectorAll('*')).forEach(el => {
        if (el.closest('svg')) return; const cs0 = getComputedStyle(el); if (cs0.display === 'none') return;
        ['::before', '::after'].forEach(wh => {
          const ps = getComputedStyle(el, wh); if (!ps || ps.display === 'none' || ps.position === 'absolute' || ps.position === 'fixed' || ps.float !== 'none') return;
          const tm = /^"([^"\\]+)"$/.exec(ps.content || '');   // generated TEXT ("Back", "›", "•"): becomes a real text element
          if (tm) {
            if (ps.transform !== 'none' || ps.animationName !== 'none' || ps.visibility === 'hidden' || parseFloat(ps.opacity) === 0) return;
            const sp = document.createElement('span'); sp.setAttribute('data-wn-pe', wh); sp.textContent = tm[1];
            ['display', 'fontFamily', 'fontSize', 'fontWeight', 'fontStyle', 'color', 'letterSpacing', 'textTransform', 'lineHeight', 'marginTop', 'marginRight', 'marginBottom', 'marginLeft', 'paddingLeft', 'paddingRight', 'opacity', 'flexShrink', 'whiteSpace'].forEach(k => { sp.style[k] = ps[k] });
            if (sp.style.display === 'inline' || sp.style.display === 'block' && cs0.display.indexOf('flex') >= 0) sp.style.display = cs0.display.indexOf('flex') >= 0 ? 'block' : 'inline';
            if (wh === '::before') el.insertBefore(sp, el.firstChild); else el.appendChild(sp);
            el.setAttribute('data-wn-hp', ((el.getAttribute('data-wn-hp') || '') + ' ' + (wh === '::before' ? 'b' : 'a')).trim());
            return;
          }
          if (ps.content !== '""') return;
          if (ps.transform !== 'none' || ps.animationName !== 'none' || (ps.maskImage && ps.maskImage !== 'none')) return;
          const w = parseFloat(ps.width), h = parseFloat(ps.height); if (!(w > 0 && h > 0)) return;
          const paint = (ps.backgroundColor !== 'rgba(0, 0, 0, 0)' && ps.backgroundColor !== 'transparent') || (ps.backgroundImage && ps.backgroundImage !== 'none'); if (!paint) return;
          const i = document.createElement('i'); i.setAttribute('data-wn-pe', wh); COPY.forEach(k => { i.style[k] = ps[k] }); if (i.style.display === 'inline') i.style.display = 'inline-block'; i.style.flex = 'none';
          if (wh === '::before') el.insertBefore(i, el.firstChild); else el.appendChild(i);
          el.setAttribute('data-wn-hp', ((el.getAttribute('data-wn-hp') || '') + ' ' + (wh === '::before' ? 'b' : 'a')).trim());
        });
      });
    } catch (e) { }
  })();

  const ANIM = new Map(); const DASH = new Map();
  if (OPT.anim) {
    // looping CSS animations (transform/opacity) are recorded, then cancelled so every box is measured at rest; the app replays them natively
    const f6 = m => [m.a, m.b, m.c, m.d, m.e, m.f].map(v => Math.round(v * 10000) / 10000);
    document.querySelectorAll('*').forEach(el => {
      const list = [];
      (el.getAnimations ? el.getAnimations() : []).forEach(a => {
        if (!(window.CSSAnimation && a instanceof CSSAnimation)) return;
        const ef = a.effect, tm = ef.getComputedTiming();
        if (tm.iterations !== Infinity || !(tm.duration > 0)) { try { a.finish() } catch (e) { } return }
        const kfs = ef.getKeyframes(), out = []; let hasT = false, hasO = false, maxO = 0;
        kfs.forEach(k => {
          const o = { o: k.computedOffset, e: k.easing || 'linear' };
          if (k.transform !== undefined) {
            hasT = true; let M; try { M = new DOMMatrix(k.transform === 'none' ? '' : String(k.transform)) } catch (x) { M = new DOMMatrix() }
            const sx = Math.hypot(M.a, M.b) || 1e-6; o.tx = M.e; o.ty = M.f; o.sx = sx; o.sy = (M.a * M.d - M.b * M.c) / sx; o.r = Math.atan2(M.b, M.a) * 180 / Math.PI;
            const rm = [...String(k.transform).matchAll(/rotate\(\s*(-?[\d.]+)(deg|turn|rad)?/g)]; if (rm.length) { let t = 0; rm.forEach(m => { t += +m[1] * (m[2] === 'turn' ? 360 : m[2] === 'rad' ? 180 / Math.PI : 1) }); o.r = t }
          }
          if (k.opacity !== undefined) { hasO = true; o.op = +k.opacity; maxO = Math.max(maxO, o.op) }
          out.push(o);
        });
        { const dk = kfs.filter(k => k.strokeDashoffset !== undefined); if (dk.length) { const v0 = dk.length > 1 || dk[0].computedOffset > 0 ? 0 : parseFloat(dk[0].strokeDashoffset), v1 = parseFloat(dk[dk.length - 1].strokeDashoffset); DASH.set(el, (v1 - (dk[0].computedOffset === 0 ? parseFloat(dk[0].strokeDashoffset) : 0)) / (tm.duration / 1000)) } }
        if (hasT || hasO) list.push({ d: tm.duration / 1000, de: (tm.delay || 0) / 1000, di: tm.direction, fl: tm.fill, k: out, hasT, hasO, maxO });
        try { a.cancel() } catch (e) { }
      });
      if (list.length) ANIM.set(el, list);
    });
    ANIM.forEach((list, el) => {
      list.forEach(en => {
        if (en.hasO) { const base = +getComputedStyle(el).opacity; if (base < en.maxO - 1e-3) el.style.setProperty('opacity', String(en.maxO), 'important'); en.bo = +getComputedStyle(el).opacity }
        const cs = getComputedStyle(el), p = (cs.transformOrigin || '0px 0px').split(' ').map(parseFloat); let ox = p[0] || 0, oy = p[1] || 0;
        if (el instanceof SVGElement && cs.transformBox === 'fill-box') { try { const bb = el.getBBox(); ox += bb.x; oy += bb.y } catch (e) { } }
        en.ox = ox; en.oy = oy;
      });
    });
  }
  const anOut = (el, extra) => { const l = ANIM.get(el); return l ? l.map(en => Object.assign({}, en, extra || {})) : null };
  const SX = window.scrollX, SY = window.scrollY;
  const nodes = []; let nid = OPT.base || 0;
  const num = v => { const n = parseFloat(v); return isNaN(n) ? 0 : n };
  const round = n => Math.round(n * 10) / 10;
  const splitTop = s => { const out = []; let d = 0, cur = ''; for (const ch of s) { if (ch === '(') d++; if (ch === ')') d--; if (ch === ',' && d === 0) { out.push(cur.trim()); cur = '' } else cur += ch } if (cur.trim()) out.push(cur.trim()); return out };
  const COL = /(rgba?\([^)]*\)|color\([^)]*\)|#[0-9a-fA-F]{3,8}|transparent)/;
  function stops(parts, len) {
    const st = []; parts.forEach(p => { const m = p.match(COL); if (!m) return; const rest = p.replace(m[0], '').trim(); let pos = null; if (rest.endsWith('%')) pos = num(rest) / 100; else if (rest.endsWith('px') && len) pos = num(rest) / len; st.push([pos, m[0]]) });
    if (!st.length) return st; if (st[0][0] == null) st[0][0] = 0; if (st[st.length - 1][0] == null) st[st.length - 1][0] = 1;
    for (let i = 0; i < st.length; i++) if (st[i][0] == null) { let j = i; while (st[j][0] == null) j++; const a = st[i - 1][0], b = st[j][0]; for (let k = i; k < j; k++) st[k][0] = a + (b - a) * (k - i + 1) / (j - i + 1) } return st;
  }
  function grads(bi, w, h) {
    const out = []; if (!bi || bi === 'none') return out;
    splitTop(bi).forEach(g => {
      let m = g.match(/^(repeating-)?linear-gradient\((.*)\)$/s);
      if (m) { const parts = splitTop(m[2]); let ang = 180; const f = parts[0]; if (/^-?[\d.]+deg$/.test(f)) { ang = num(f); parts.shift() } else if (/^to /.test(f)) { const d = f.slice(3); const mp = { 'top': 0, 'right': 90, 'bottom': 180, 'left': 270, 'top right': 45, 'right top': 45, 'bottom right': 135, 'right bottom': 135, 'bottom left': 225, 'left bottom': 225, 'top left': 315, 'left top': 315 }; ang = mp[d] != null ? mp[d] : 180; parts.shift() }
        const rad = ang * Math.PI / 180, len = Math.abs(w * Math.sin(rad)) + Math.abs(h * Math.cos(rad)); out.push({ k: 'lin', a: ang, st: stops(parts, len) }); return }
      m = g.match(/^radial-gradient\((.*)\)$/s);
      if (m) { const parts = splitTop(m[1]); let cx = .5, cy = .5, r = Math.hypot(w, h) / 2; const f = parts[0];
        if (!COL.test(f.split(' ')[0]) || /^(circle|ellipse|closest|farthest|at )/.test(f)) { const at = f.match(/at\s+([\d.]+)(%|px)\s+([\d.]+)(%|px)/); if (at) { cx = at[2] === '%' ? num(at[1]) / 100 : num(at[1]) / w; cy = at[4] === '%' ? num(at[3]) / 100 : num(at[3]) / h } else { const kw = f.match(/at\s+(\w+)\s*(\w+)?/); if (kw) { const P = { left: 0, center: .5, right: 1, top: 0, bottom: 1 }; if (kw[1] in P) { if (kw[1] === 'top' || kw[1] === 'bottom') { cy = P[kw[1]]; if (kw[2] in P) cx = P[kw[2]] } else { cx = P[kw[1]]; if (kw[2] in P) cy = P[kw[2]] } } } }
          const sz = f.match(/([\d.]+)px/); if (sz && !at) r = num(sz[1]); else if (/closest-side/.test(f)) r = Math.min(w, h) / 2; else r = Math.hypot(Math.max(cx, 1 - cx) * w, Math.max(cy, 1 - cy) * h); parts.shift() }
        out.push({ k: 'rad', cx, cy, r, st: stops(parts, r) }) }
    });
    return out;
  }
  function radii(cs, w, h) {
    const p = (v, ref) => { const s = String(v).split(' ')[0]; return s.endsWith('%') ? num(s) / 100 * ref : num(s) };
    const r = [p(cs.borderTopLeftRadius, w), p(cs.borderTopRightRadius, w), p(cs.borderBottomRightRadius, w), p(cs.borderBottomLeftRadius, w)];
    const mx = Math.min(w, h) / 2; return r.map(x => round(Math.min(x, mx)));
  }
  function effOp(el) { let o = 1; for (let e = el; e && e.nodeType === 1; e = e.parentElement) { const v = num(getComputedStyle(e).opacity); o *= v } return o }
  function svgNode(svg, r) {
    const sh = []; const vb = svg.viewBox && svg.viewBox.baseVal && svg.viewBox.baseVal.width ? [svg.viewBox.baseVal.x, svg.viewBox.baseVal.y, svg.viewBox.baseVal.width, svg.viewBox.baseVal.height] : [0, 0, r.width, r.height];
    const par = (svg.getAttribute('preserveAspectRatio') || 'xMidYMid meet');
    function smilFor(el) {
      // SMIL <animateMotion> (the rider on the shop-rent road): sample its path so the app can ride it
      if (!OPT.anim) return [];
      for (let a = el; a && a !== svg && a.nodeType === 1; a = a.parentNode) {
        const am = Array.from(a.children).find(c => c.tagName && c.tagName.toLowerCase() === 'animatemotion'); if (!am) continue;
        try { const mp = am.querySelector('mpath'); const pid = mp && (mp.getAttribute('href') || mp.getAttribute('xlink:href') || '').replace('#', ''); const pe = pid && document.getElementById(pid); if (!pe || !pe.getTotalLength) return [];
          const L = pe.getTotalLength(), N = 60, ks = []; for (let i = 0; i <= N; i++) { const q = pe.getPointAtLength(L * i / N); ks.push({ o: i / N, tx: q.x, ty: q.y, e: 'linear' }) }
          const k0 = ks[0]; ks.forEach(k => { k.tx = Math.round((k.tx - k0.tx) * 100) / 100; k.ty = Math.round((k.ty - k0.ty) * 100) / 100 });
          const sc = svg.getCTM(), par = a.parentNode; let pm = [1, 0, 0, 1, 0, 0]; if (sc && par && par.getCTM && par !== svg) { const q = sc.inverse().multiply(par.getCTM()); pm = [q.a, q.b, q.c, q.d, q.e, q.f].map(v => Math.round(v * 10000) / 10000) }
          return [{ d: parseFloat(am.getAttribute('dur')) || 6, de: 0, di: 'normal', fl: 'none', k: ks, hasO: false, bo: 1, ox: 0, oy: 0, pm, ci: [1, 0, 0, 1, 0, 0] }] } catch (x) { return [] }
      }
      return [];
    }
    function walk(e, inh, via) {
      const myAn = (OPT.anim && ANIM.get(e)) ? anOut(e, (() => { const sc = svg.getCTM(); const par = e.parentNode; let pm = [1, 0, 0, 1, 0, 0], ci = [1, 0, 0, 1, 0, 0]; try { if (sc && par && par.getCTM && par !== svg) pm = f6(sc.inverse().multiply(par.getCTM())); const ce = e.getCTM(); if (sc && ce) ci = f6(sc.inverse().multiply(ce).inverse()) } catch (x) { } return { pm, ci } })()) : null;
      const chain = myAn ? (inh.an || []).concat(myAn) : (inh.an || []);
      if (e.nodeType !== 1) return; const tag = e.tagName.toLowerCase(); if (['defs', 'title', 'desc', 'mask', 'clippath', 'lineargradient', 'radialgradient', 'filter', 'style', 'symbol'].includes(tag)) return;
      const cs = getComputedStyle(e); if (cs.display === 'none' || cs.visibility === 'hidden') return;
      const ov = !!via; const st = { fill: ov && !e.getAttribute('fill') ? inh.fill : cs.fill, stroke: ov && !e.getAttribute('stroke') ? inh.stroke : cs.stroke, sw: ov && !e.getAttribute('stroke-width') ? inh.sw : num(cs.strokeWidth), op: num(cs.opacity) * (inh.op), fo: num(cs.fillOpacity), so: num(cs.strokeOpacity), cap: cs.strokeLinecap, join: cs.strokeLinejoin, fr: cs.fillRule };
      const mk = e.getAttribute('mask'); if (mk) { const mid = (mk.match(/#([^)"']+)/) || [])[1]; const me = mid && document.getElementById(mid); if (me) { Array.from(me.querySelectorAll('path,circle,rect,ellipse,polygon')).forEach(m => { let dd = m.getAttribute('d'); if (m.tagName.toLowerCase() === 'circle') { const cx = num(m.getAttribute('cx')), cy = num(m.getAttribute('cy')), rr = num(m.getAttribute('r')); dd = `M${cx - rr} ${cy}a${rr} ${rr} 0 1 0 ${2 * rr} 0a${rr} ${rr} 0 1 0 ${-2 * rr} 0z` } else if (m.tagName.toLowerCase() === 'rect') { const x = num(m.getAttribute('x')), y = num(m.getAttribute('y')), w = num(m.getAttribute('width')), h = num(m.getAttribute('height')); dd = `M${x} ${y}h${w}v${h}h${-w}z` } if (!dd) return; const fl = (m.getAttribute('fill') || '').toLowerCase(); if (fl === '#000' || fl === 'black') return; const ctm = (via || e).getCTM(), sctm = svg.getCTM(); let mat = null; if (ctm && sctm) { const inv = sctm.inverse().multiply(ctm); mat = [inv.a, inv.b, inv.c, inv.d, inv.e, inv.f].map(v => Math.round(v * 1000) / 1000) } sh.push({ d: dd, m: mat, f: st.fill, s: null, sw: 0, o: Math.round(st.op * 100) / 100, fo: st.fo, so: 1, cap: 'butt', join: 'miter', eo: 0 }) }); return } }
      let d = null;
      if (tag === 'use') { const href = (e.getAttribute('href') || e.getAttribute('xlink:href') || '').replace('#', ''); const tg = href && document.getElementById(href); if (tg) { const ux = num(e.getAttribute('x')), uy = num(e.getAttribute('y')); const sub = { op: st.op, fill: st.fill, stroke: st.stroke, sw: st.sw, useXY: [ux, uy], an: chain };
        if (tg.tagName.toLowerCase() === 'symbol' || tg.tagName.toLowerCase() === 'g') Array.from(tg.children).forEach(c => walk(c, sub, e)); else walk(tg, sub, e); } return; }
      if (tag === 'path') d = e.getAttribute('d');
      else if (tag === 'circle') { const cx = num(e.getAttribute('cx')), cy = num(e.getAttribute('cy')), rr = num(e.getAttribute('r')); d = `M${cx - rr} ${cy}a${rr} ${rr} 0 1 0 ${2 * rr} 0a${rr} ${rr} 0 1 0 ${-2 * rr} 0z` }
      else if (tag === 'ellipse') { const cx = num(e.getAttribute('cx')), cy = num(e.getAttribute('cy')), rx = num(e.getAttribute('rx')), ry = num(e.getAttribute('ry')); d = `M${cx - rx} ${cy}a${rx} ${ry} 0 1 0 ${2 * rx} 0a${rx} ${ry} 0 1 0 ${-2 * rx} 0z` }
      else if (tag === 'rect') { const x = num(e.getAttribute('x')), y = num(e.getAttribute('y')), w = num(e.getAttribute('width')), h = num(e.getAttribute('height')); let rx = num(e.getAttribute('rx')), ry = num(e.getAttribute('ry')) || rx; rx = rx || ry; d = rx ? `M${x + rx} ${y}h${w - 2 * rx}a${rx} ${ry} 0 0 1 ${rx} ${ry}v${h - 2 * ry}a${rx} ${ry} 0 0 1 ${-rx} ${ry}h${-(w - 2 * rx)}a${rx} ${ry} 0 0 1 ${-rx} ${-ry}v${-(h - 2 * ry)}a${rx} ${ry} 0 0 1 ${rx} ${-ry}z` : `M${x} ${y}h${w}v${h}h${-w}z` }
      else if (tag === 'line') d = `M${num(e.getAttribute('x1'))} ${num(e.getAttribute('y1'))}L${num(e.getAttribute('x2'))} ${num(e.getAttribute('y2'))}`;
      else if (tag === 'polyline' || tag === 'polygon') { const pts = (e.getAttribute('points') || '').trim().split(/[\s,]+/).map(Number); d = ''; for (let i = 0; i + 1 < pts.length; i += 2) d += (i ? 'L' : 'M') + pts[i] + ' ' + pts[i + 1]; if (tag === 'polygon') d += 'z' }
      if (d) { const ctm = (via || e).getCTM(), sctm = svg.getCTM(); let mat = null; if (ctm && sctm) { const inv = sctm.inverse().multiply(ctm); mat = [inv.a, inv.b, inv.c, inv.d, inv.e, inv.f].map(v => Math.round(v * 1000) / 1000) }
        const fill = st.fill === 'none' || /url\(/.test(st.fill) ? (/url\(/.test(st.fill) ? 'rgba(255,255,255,0.35)' : null) : st.fill; const stroke = st.stroke === 'none' || /url\(/.test(st.stroke) ? null : st.stroke;
        sh.push({ d, m: mat, f: fill, s: stroke, sw: st.sw, o: Math.round(st.op * 100) / 100, fo: st.fo, so: st.so, cap: st.cap, join: st.join, eo: st.fr === 'evenodd' ? 1 : 0, da: (cs.strokeDasharray && cs.strokeDasharray !== 'none') ? cs.strokeDasharray.split(/[ ,]+/).map(parseFloat).filter(x => x >= 0) : undefined, dsp: DASH.has(via || e) ? Math.round(DASH.get(via || e) * 100) / 100 : undefined, an: (() => { const c2 = chain.concat(smilFor(via || e)); return c2.length ? c2 : undefined })() }) }
      if (!via) Array.from(e.children).forEach(c => walk(c, { op: st.op, an: chain }));
    }
    Array.from(svg.children).forEach(c => walk(c, { op: 1 }));
    return { vb, par, sh };
  }
function bizCtx() { if (bizCtx.v) return bizCtx.v; let n = '', c = ''; try { const bz = document.querySelector('[data-biz]'); if (bz) { const j = JSON.parse(bz.getAttribute('data-biz')); n = j.n || ''; c = j.c || '' } } catch (x) { }
    if (!n) { const h = document.querySelector('h1'); n = h ? h.textContent.trim() : '' } if (!c) { const h = document.querySelector('h1'); c = h ? h.textContent.trim() : '' } return bizCtx.v = [n.replace(/[|]/g, ' '), c.replace(/[|]/g, ' ')] }
  function rolesOf() { if (rolesOf.v !== undefined) return rolesOf.v; let out = ''; try { const x = new XMLHttpRequest(); x.open('GET', location.pathname.split('/s/')[0] + '/d/_roles.json', false); x.send(); if (x.status === 200) { const j = JSON.parse(x.responseText); out = JSON.stringify(j.cats.map(c => [c.id, c.name, c.roles])) } } catch (e) { } return rolesOf.v = out }
  function actOf(el) { if (el.id === 'hbThm') return { h: null, id: 'theme', tx: 'Theme' };
  if (el.closest && el.closest('[data-theme-toggle]')) return { h: null, id: 'theme', tx: 'Light / dark' };
  if (el.classList && el.classList.contains('lk-cta') && !/[?&]open=1/.test(location.search)) return { h: location.pathname.split('/').pop() + '?open=1', id: null, tx: (el.textContent || '').trim() };
  if (el.classList && (el.classList.contains('hb-exf') || el.classList.contains('hb-exgo'))) { const ex = el.closest('.hb-ex'); if (ex) return { h: null, id: 'x:' + (el.classList.contains('hb-exf') ? 'open' : 'go') + '|' + (ex.getAttribute('data-hub') || '') + '|' + (ex.getAttribute('data-cat') || ''), tx: el.classList.contains('hb-exf') ? rolesOf() : '' } }
    // Go module screens: the logo leads to the Go landing (from the Go landing itself it leaves Go), the mode rows of the module switcher go to their landing
    if (el.classList && el.classList.contains('wano-eyebrow') && /\/go\/Go\//.test(location.pathname)) return /go-sheet\.html$/.test(location.pathname) ? { h: null, id: 'back', tx: 'WANO home' } : { h: '/go/Go/go-sheet.html', tx: 'WANO home' };
    if (el.matches && el.matches('.gm-sc button[data-i]')) { const MODES = [['go-sheet.html', 'boda'], ['go-sheet.html', 'cab'], ['go-sheet.html', 'hitch'], ['089-search-routes.html'], ['029-list-shopping-input.html'], ['../GoRelay/GC-001-landing.html'], ['050-browse-runners-nearby.html'], ['077-post-job.html'], ['106-post-cargo.html'], ['120-browse-charters.html'], ['134-ferry-browse.html'], ['140-speedboat-browse.html'], ['062-category-browse.html'], ['../GoEmergency/GE-003-goemergency-home.html'], ['146-trackme-setup.html']]; const m = MODES[+el.getAttribute('data-i')]; if (m) { const u = new URL(m[0], location.origin + '/go/Go/'); if (m[1]) u.searchParams.set('m', m[1]); return { h: u.pathname + u.search, tx: (el.textContent || '').trim().slice(0, 30) } } }
    if (el.hasAttribute && el.hasAttribute('data-x')) return { h: null, id: 'close', tx: '' };   // the sheet's own close button
    const cp = el.getAttribute && el.getAttribute('data-wn-cap'); if (cp && window.__caps && window.__caps[cp]) return { h: null, id: 'c:' + cp, tx: '', sheet: window.__caps[cp] };   // a button whose web sheet was opened at compile time
    const da = el.getAttribute && el.getAttribute('data-a'); if (da && !el.closest('a[href]')) { const [bn, bc] = bizCtx(); return { h: null, id: 'a:' + da + '|' + bn + '|' + bc, tx: (el.getAttribute('aria-label') || el.textContent || '').trim().slice(0, 40) } }
    const fg = el.getAttribute && el.getAttribute('data-fabgo'); if (fg && /^#\/H/.test(fg)) return { h: fg, tx: (el.textContent || '').trim().slice(0, 40) };   // rows that jump to another screen
    const a = el.closest('a[href],button,[data-href],[data-go],[data-route],[role="button"],[onclick]'); if (!a || a !== el) return null; const rt = a.getAttribute('data-route'); const href = a.getAttribute('href') || a.getAttribute('data-href') || a.getAttribute('data-go') || (rt ? '#/' + rt : null); return { h: href || null, id: a.id || null, tx: (a.getAttribute('aria-label') || a.textContent || '').trim().slice(0, 40) } }
  function textLines(tn, cs, op) {
    const out = []; const s = tn.nodeValue; if (!s.trim()) return out; const range = document.createRange();
    let line = null; const tt = cs.textTransform;
    for (let i = 0; i < s.length; i++) { range.setStart(tn, i); range.setEnd(tn, i + 1); const rs = range.getClientRects(); if (!rs.length) { if (line) line.t += s[i]; continue } const r = rs[0]; if (r.width === 0 && /\s/.test(s[i])) { if (line) line.t += s[i]; continue }
      if (!line || Math.abs(r.top - line.top) > r.height * 0.5) { if (line) out.push(line); line = { t: '', top: r.top, left: r.left, right: r.right, bottom: r.bottom } } line.t += s[i]; line.right = Math.max(line.right, r.right); line.left = Math.min(line.left, r.left); line.bottom = Math.max(line.bottom, r.bottom); if (!/\s/.test(s[i])) { if (line.nl == null) line.nl = r.left; line.nr = Math.max(line.nr == null ? r.right : line.nr, r.right) } }
    if (line) out.push(line);
    return out.map(l => { let t = l.t.replace(/\s+$/, '').replace(/^\s+/, ''); if (tt === 'uppercase') t = t.toUpperCase(); else if (tt === 'lowercase') t = t.toLowerCase(); const L = l.nl != null ? l.nl : l.left, R = l.nr != null ? l.nr : l.right; return { t, x: round(L + SX), y: round(l.top + SY), w: round(R - L), h: round(l.bottom - l.top) } }).filter(l => l.t);
  }
  function pseudoNodes(el, cs, r, fixed) {
    // ::before / ::after painted boxes (folder tabs, fades, sheens) are real parts of the web page: turn the absolute ones into ordinary boxes
    const out = []; if (cs.position === 'static' || el.matches('.nav-fab,.nav-fab-wrap,header')) return out;
    ['::before', '::after'].forEach(wh => {
      const ps = getComputedStyle(el, wh); if (!ps || ps.content === 'none' || ps.content === 'normal' || ps.display === 'none' || ps.position !== 'absolute') return;
      if (num(ps.opacity) === 0 || ps.transform !== 'none' || (ps.maskImage && ps.maskImage !== 'none') || (ps.webkitMaskImage && ps.webkitMaskImage !== 'none') || /blur\(/.test(ps.filter || '')) return;
      if (ps.animationName !== 'none' && ps.animationIterationCount === 'infinite') return;
      const w = num(ps.width), h = num(ps.height), l = parseFloat(ps.left), t = parseFloat(ps.top); if (!(w > 0 && h > 0) || isNaN(l) || isNaN(t)) return;
      const bgs = []; const bc = ps.backgroundColor; if (bc && bc !== 'rgba(0, 0, 0, 0)' && bc !== 'transparent') bgs.push({ k: 'c', c: bc });
      grads(ps.backgroundImage, w, h).reverse().forEach(g => bgs.push(g));
      const bw = num(ps.borderTopWidth), hasBd = bw > 0 && ps.borderTopStyle !== 'none';
      if (!bgs.length && !hasBd) return;
      const n = { id: ++nid, x: round(r.left + num(cs.borderLeftWidth) + l + (fixed ? 0 : SX)), y: round(r.top + num(cs.borderTopWidth) + t + (fixed ? 0 : SY)), w: round(w), h: round(h), pe: wh };
      const o = num(ps.opacity); if (o !== 1) n.o = round(o);
      const rad = radii(ps, w, h); if (rad.some(v => v > 0)) n.r = rad;
      if (bgs.length) n.bg = bgs;
      if (hasBd) { const b4 = [num(ps.borderTopWidth), num(ps.borderRightWidth), num(ps.borderBottomWidth), num(ps.borderLeftWidth)]; n.bd = [Math.max.apply(null, b4), ps.borderTopColor]}
      out.push(n);
    });
    return out;
  }
  function build(el, depth) {
    const cs = getComputedStyle(el); if (cs.display === 'none' || cs.visibility === 'hidden') return null;
    { const pe = el.parentElement; if (pe && pe.tagName === 'DETAILS' && !pe.open && el.tagName !== 'SUMMARY') return null }   // a closed <details> shows only its summary; its body is laid out but never painted
    const r = el.getBoundingClientRect(); const tag = el.tagName.toLowerCase();
    if (['script', 'style', 'noscript', 'template', 'link', 'meta', 'head'].includes(tag)) return null;
    if (num(cs.opacity) === 0) return null;
    if (OPT.skip && el.matches(OPT.skip)) return null;
    if (/blur\(/.test(cs.filter || '') && !el.children.length) return null;
    const fixed = cs.position === 'fixed';
    const node = { id: ++nid, x: round(r.left + (fixed ? 0 : SX)), y: round(r.top + (fixed ? 0 : SY)), w: round(r.width), h: round(r.height) };
    if (el.classList && el.classList.contains('ob-ring')) { const ow = el.offsetWidth, oh = el.offsetHeight, m = new DOMMatrix(cs.transform === 'none' ? undefined : cs.transform); node.x = round(r.left + r.width / 2 - ow / 2 + SX); node.y = round(r.top + r.height / 2 - oh / 2 + SY); node.w = ow; node.h = oh; node.ell = 1; node.rot = round(Math.atan2(m.b, m.a) * 180 / Math.PI) }
    const o = num(cs.opacity); if (o !== 1) node.o = round(o);
    if (fixed) { node.fx = 1; if (cs.bottom !== 'auto' && cs.top === 'auto') node.fb = 1 }
    if (cs.position === 'sticky') node.st = round(num(cs.top));
    const rad = radii(cs, r.width, r.height); if (rad.some(v => v > 0)) node.r = rad;
    const bgs = []; const bc = cs.backgroundColor; if (bc && bc !== 'rgba(0, 0, 0, 0)' && bc !== 'transparent') bgs.push({ k: 'c', c: bc });
    if (String(cs.backgroundSize).split(',').every(z => /^\s*(auto|100% 100%|auto auto|cover|contain)?\s*$/.test(z))) grads(cs.backgroundImage, r.width, r.height).reverse().forEach(g => bgs.push(g)); // later entries paint on top: CSS lists the top layer first
    const bi = cs.backgroundImage; const um = bi && bi.match(/url\("?([^")]+)"?\)/); if (um) node.bi = { u: um[1], sz: cs.backgroundSize, pos: cs.backgroundPosition };
    if (bgs.length) node.bg = bgs;
    const bw = [num(cs.borderTopWidth), num(cs.borderRightWidth), num(cs.borderBottomWidth), num(cs.borderLeftWidth)];
    if (bw.some(v => v > 0) && cs.borderTopStyle !== 'none') { if (bw.every(v => v === bw[0])) node.bd = [bw[0], cs.borderTopColor]; else node.bds = [[bw[0], cs.borderTopColor], [bw[1], cs.borderRightColor], [bw[2], cs.borderBottomColor], [bw[3], cs.borderLeftColor]] }
    if (cs.boxShadow && cs.boxShadow !== 'none') { const sh = splitTop(cs.boxShadow).map(s => { const c = s.match(COL); const inset = /inset/.test(s); const n = s.replace(COL, '').replace('inset', '').trim().split(/\s+/).map(num); return c ? { x: n[0] || 0, y: n[1] || 0, b: n[2] || 0, s: n[3] || 0, c: c[0], i: inset ? 1 : 0 } : null }).filter(Boolean); if (sh.length) node.sh = sh }
    const ox = cs.overflowX, oy = cs.overflowY; if ((ox !== 'visible' || oy !== 'visible') && (node.r || ox === 'hidden' || ox === 'auto' || ox === 'scroll' || oy === 'hidden')) node.cl = 1;
    if ((ox === 'auto' || ox === 'scroll') && el.scrollWidth > el.clientWidth + 2) { node.hs = { cw: el.scrollWidth }; node.cl = 1 }
    if ((oy === 'auto' || oy === 'scroll') && el.scrollHeight > el.clientHeight + 4) { node.vs = Math.round(el.scrollHeight - el.clientHeight); node.cl = 1 }   // a box that scrolls inside itself (the Go chooser sheet)
    const a = actOf(el); if (a) node.a = a;
    if (OPT.anim && ANIM.has(el) && tag !== 'svg' || (OPT.anim && ANIM.has(el) && tag === 'svg')) node.an = anOut(el);
    // a Go mode's small glyph (tile bubble, ride button, selector row): his picture replaces it. The mode is read from the label of the tile the glyph sits in.
    if (tag === 'svg' && r.width <= 60 && r.height <= 60 && r.width >= 12) {
      const SL = { GoBoda: 'goboda', GoCab: 'gocab', GoHitch: 'gohitch', GoBus: 'gobus', GoErrands: 'goerrands', GoRelay: 'gorelay', GoRunners: 'gorunners', GoHeavy: 'goheavy', GoFreight: 'gofreight', GoCharter: 'gocharter', GoWater: 'gowater', GoMaterials: 'gomaterials', GoEmergency: 'goemergency', GoTow: 'gotow', GoAssist: 'goassistroad', GoMed: 'gomed', GoFire: 'gofire' };
      let slug = null, hold = null; for (let a = el.parentElement, d = 0; a && d < 4 && !slug; a = a.parentElement, d++) { const t = (a.textContent || '').replace(/\s+/g, ' ').trim(); if (t.length > (/GoEmergency/.test(document.title || '') ? 220 : 70)) break; const cm = /^(Pearl|Rwenzori|Nile|Executive)\b/.exec(t); if (cm) { slug = { Pearl: 'cabpearl', Rwenzori: 'cabrwenzori', Nile: 'cabexecutive', Executive: 'cabexecutive' }[cm[1]]; hold = a; break } const m = /^(Go[A-Z][a-z]+)( Water)?/.exec(t); if (m && m[1] === 'GoCharter' && m[2]) { slug = 'gocharterwater'; hold = a } else if (m && !m[2] && SL[m[1]]) { slug = SL[m[1]]; hold = a } }
      if (slug && !el.closest('.lk-sc')) { const pr = el.parentElement.getBoundingClientRect(); const bubble = pr.width <= 64 && pr.height <= 64 && pr.width >= r.width;   // inside a tinted bubble: fill the bubble, else the glyph's own box
        const bx = bubble ? pr : r; const w = bubble ? bx.width : r.width * 1.7, h = bubble ? bx.height : r.height * 1.25; node.x = round(bx.left + bx.width / 2 - w / 2 + (fixed ? 0 : SX)); node.y = round(bx.top + bx.height / 2 - h / 2 + (fixed ? 0 : SY)); node.w = round(w); node.h = round(h);
        node.im = { u: 'asset:goico/' + slug, fit: 'contain' }; return node }
    }
    if (tag === 'svg' && el.parentElement && el.parentElement.classList.contains('lk-sc')) {   // a Go mode's hero picture: his own image replaces the drawn illustration
      const mm = /(Go[A-Za-z]+)/.exec(document.title || ''); const slug = mm && mm[1].toLowerCase();
      if (slug && ['goboda','gocab','gohitch','gobus','goerrands','gorelay','gorunners','goheavy','gofreight','gocharter','gowater','gomaterials','goemergency'].includes(slug)) { node.im = { u: 'asset:goico/' + (slug === 'gobus' ? 'herobus' : slug), fit: 'contain' }; return node }
    }
    if (tag === 'svg') { node.s = svgNode(el, r);
      // SVG <text> (price tags, badges): the path walker skips it, so emit it as ordinary text children
      const tch = []; el.querySelectorAll('text').forEach(te => { const s = (te.textContent || '').trim(); if (!s) return; const tcs = getComputedStyle(te); if (tcs.display === 'none' || tcs.visibility === 'hidden') return; const b = te.getBoundingClientRect(); if (!b.width || !b.height) return; let sc = 1; try { const m = te.getScreenCTM(); sc = Math.hypot(m.a, m.b) || 1 } catch (x) { }
        tch.push({ id: ++nid, x: round(b.left + SX), y: round(b.top + SY), w: round(b.width), h: round(b.height), tx: { t: s, fs: round(num(tcs.fontSize) * sc), fw: FW(num(tcs.fontWeight)), c: tcs.fill, ls: 0, f: /figtree/i.test(tcs.fontFamily) ? 1 : 0, it: 0, td: 0 } }) });
      if (tch.length) node.ch = tch;
      return node }
    if (tag === 'img') { const da = el.getAttribute('data-asset'); node.im = da ? { u: 'asset:' + da, fit: 'contain' } : { u: el.currentSrc || el.src, fit: cs.objectFit }; return node }
    if (tag === 'canvas') { try { node.cv = el.toDataURL('image/png') } catch (e) { } return node }
    if (tag === 'input' || tag === 'textarea') { node.inp = { ph: el.placeholder || '', v: el.value || '', type: el.type || 'text' }; node.tx = { fs: num(cs.fontSize), fw: FW(num(cs.fontWeight)), c: cs.color }; return node }
    const ch = [];
    el.childNodes.forEach(c => {
      if (c.nodeType === 3) { const ls = textLines(c, cs); ls.forEach(l => ch.push({ id: ++nid, x: l.x, y: l.y, w: l.w, h: l.h, tx: { t: l.t, fs: num(cs.fontSize), fw: FW(num(cs.fontWeight)), c: cs.color, ls: num(cs.letterSpacing), f: /black ops/i.test(cs.fontFamily) ? 2 : /figtree/i.test(cs.fontFamily) ? 1 : 0, it: cs.fontStyle === 'italic' ? 1 : 0, td: cs.textDecorationLine.includes('underline') ? 1 : 0 } })) }
      else if (c.nodeType === 1) { const n = build(c, depth + 1); if (n) ch.push(n) }
    });
    pseudoNodes(el, cs, r, fixed).forEach(n => { if (n.pe === '::before') ch.unshift(n); else ch.push(n) });
    if (ch.length) node.ch = ch;
    // a box that paints nothing and holds nothing is dropped; keep action boxes
    if (!node.bg && !node.bd && !node.bds && !node.sh && !node.bi && !node.ch && !node.a && !node.hs) return null;
    if (el.getAttribute('data-wn')) node.k = el.getAttribute('data-wn');
    if (el.id) node.eid = el.id; else if (el.classList && el.classList.contains('lk-ph')) { const sib = [...el.parentElement.children].filter(x => x.classList.contains('lk-ph')); node.eid = 'hph' + sib.indexOf(el) + '_' + sib.length; node.o = 1 } else if (el.classList && el.classList.contains('hb-kit')) node.eid = 'hbKit'; else if (el.classList && el.classList.contains('hb-cfd')) node.eid = 'hbDots'; else if (el.classList && el.classList.contains('hm-sheet')) node.eid = 'hmSheet';
    return node;
  }
  if (OPT.target) return build(document.getElementById(OPT.target), 0);
  const root = build(document.body, 0);
  const tkEl = document.getElementById('tk'); const tkSec = tkEl && tkEl.closest('.hm-sec'); const tkY = tkSec ? tkSec.getBoundingClientRect().top + SY : -1; const tkH = tkSec ? tkSec.getBoundingClientRect().height : 0;
  const ac = (() => { try {
      // the screen's own colour (his ruling: GoBus ocean blue, GoRelay purple): its main button, else its hero colour, else the nav's own seam
      for (const b of [...document.querySelectorAll('.lk-cta,.btn-primary,.btn.primary,button.primary'), ...[...document.querySelectorAll('button,a,[role=button],div')].filter(e => { const r = e.getBoundingClientRect(); return r.width >= 200 && r.height >= 40 && r.height <= 64 && getComputedStyle(e).cursor === 'pointer' })]) { const r = b.getBoundingClientRect(); if (r.width < 80) continue; const c = getComputedStyle(b).backgroundColor; const m = /rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?/.exec(c || ''); if (m && (m[4] === undefined || +m[4] > .5)) { const mx = Math.max(+m[1], +m[2], +m[3]), mn = Math.min(+m[1], +m[2], +m[3]); if (mx - mn > 40) return 'rgb(' + m[1] + ',' + m[2] + ',' + m[3] + ')' } }
      const hr = document.querySelector('.lk-hero'); const mc = hr && hr.style.getPropertyValue('--mc').trim(); if (mc) return 'rgb(' + mc + ')';
      for (const nv of document.querySelectorAll('.bottom-nav,nav,[class*=nav]')) { const cs = getComputedStyle(nv); if (cs.position !== 'fixed') continue; const m = /(rgba?\([^)]*\))\s+0px\s+2px\s+0px\s+0px\s+inset/.exec(cs.boxShadow || ''); if (m) return m[1].replace(/,\s*[\d.]+\)$/, ')').replace('rgba', 'rgb') }
    } catch (e) { } return null })();
  return { ac, tkY, tkH, w: window.innerWidth, vh: window.innerHeight, h: Math.max(document.documentElement.scrollHeight, document.body.scrollHeight), bg: getComputedStyle(document.body).backgroundColor, root };
}
async function main() {
  const [url, out, wArg] = process.argv.slice(2); const w = +(wArg || 412);
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: w, height: 900 } });
  await p.route('**/v1/**', r => r.abort());
  await p.route('**/v1/ticker*', r => r.fulfill({ status: 200, contentType: 'application/json', headers: { 'access-control-allow-origin': '*' }, body: JSON.stringify({ items: [{ kind: 'Market', text: 'Maize prices down at the market today' }] }) }));
  await p.goto(url); try { const fb = require('fs').readFileSync(require('path').join(__dirname, 'BlackOpsOne.ttf')).toString('base64'); await p.addStyleTag({ content: "@font-face{font-family:'Black Ops One';src:url(data:font/ttf;base64," + fb + ")}" }); await p.evaluate(() => document.fonts.load("20px 'Black Ops One'")) } catch (e) { } await p.waitForTimeout(2500);
  const H = await p.evaluate(() => document.documentElement.scrollHeight); for (let y = 0; y < H; y += 500) { await p.evaluate(y => window.scrollTo(0, y), y); await p.waitForTimeout(120) } await p.evaluate(() => { window.scrollTo(0, 0); document.querySelectorAll('.wp-off').forEach(e => e.classList.remove('wp-off')) }); await p.waitForTimeout(1500);
  await p.evaluate(() => { document.getAnimations().forEach(a => { try { const t = a.effect && a.effect.getComputedTiming(); if (t && t.iterations === Infinity) { } else a.finish() } catch (e) { } }) }); await p.waitForTimeout(300);
  await p.evaluate(() => document.querySelectorAll('.hm-sec').forEach(e => { e.style.setProperty('opacity', '1', 'important'); e.style.setProperty('transform', 'none', 'important') }));
  // every billboard slide is part of the page: show them all so the native pager has them to swipe through
  await p.evaluate(() => {
    // slides rest side by side with no morph transform (the app morphs them itself), and the header's curved backing is part of the page
    const st = document.createElement('style'); st.textContent = '.bb-slide{transform:none!important;opacity:1!important;visibility:visible!important}.bb-track{scroll-snap-type:none!important;scroll-behavior:auto!important}'; document.head.appendChild(st);
    const tr = document.querySelector('.bb-track'); if (tr) tr.scrollLeft = 0;
    document.querySelectorAll('.hdr-bg').forEach(e => { e.id = 'hdrBg'; e.style.setProperty('transition', 'none', 'important'); e.style.setProperty('opacity', '1', 'important') });
  });
  const LIGHT = process.env.WANO_THEME === 'light', SUF = LIGHT ? '.light' : '';
  if (LIGHT) { await p.evaluate(() => document.documentElement.setAttribute('data-theme', 'light')); await p.waitForTimeout(900); await p.evaluate(() => { document.getAnimations().forEach(a => { try { const t = a.effect && a.effect.getComputedTiming(); if (!(t && t.iterations === Infinity)) a.finish() } catch (e) { } }) }); await p.waitForTimeout(200) }
  await p.evaluate(() => { document.querySelectorAll('svg').forEach(v => { try { v.pauseAnimations(); v.setCurrentTime(0) } catch (e) { } }) });
  await p.evaluate(() => { const tr = document.querySelector('.bb-track'); if (tr) { tr.scrollTo({ left: 0, behavior: 'instant' }); tr.scrollLeft = 0 } window.scrollTo(0, 0) }); await p.waitForTimeout(120);
  const spec = await p.evaluate(extractInPage, { skip: '.ob-node,#tools', anim: true });
  require('fs').writeFileSync(out, JSON.stringify(spec));
  // the hub orbit: each folder in its front / label / plain look, and the category panel of every hub closed and open, so the native side can turn it with real hub data
  const wait = ms => p.waitForTimeout(ms), settle = () => p.evaluate(() => { document.getAnimations().forEach(a => { try { a.finish() } catch (e) { } }) });
  // the search bar's tools slot: all four tools (the web turns one over at a time) and the opened list, so the app can run the same slot
  const tools = await p.evaluate(async () => { return !!document.getElementById('tools') });
  let toolsPair = null;
  if (tools) {
    await p.evaluate(() => { const t = document.getElementById('tools'); Array.from(t.querySelectorAll('.tl')).forEach((b, k) => { b.id = 'tl' + k; b.style.setProperty('--i', k) }); const st = document.createElement('style'); st.id = 'toolsForce'; st.textContent = '.hdr2 .tools .tl{opacity:1!important;transform:none!important}.hdr2 .tools,.hdr2 .tools *,.hdr2 .tools::before{transition:none!important}'; document.head.appendChild(st) });
    const closed = await p.evaluate(extractInPage, { target: 'tools', base: 3000000 });
    await p.evaluate(() => { document.getElementById('toolsForce').remove(); const st = document.createElement('style'); st.id = 'toolsForce'; st.textContent = '.hdr2 .tools,.hdr2 .tools *,.hdr2 .tools::before{transition:none!important}'; document.head.appendChild(st); document.getElementById('tools').classList.add('open') });
    await wait(500);
    const open = await p.evaluate(extractInPage, { target: 'tools', base: 3100000 });
    await p.evaluate(() => { document.getElementById('tools').classList.remove('open'); document.getElementById('toolsForce').remove() });
    toolsPair = { closed, open };
  }
  // the header as the web shows it once the page has scrolled (class "compact": burger, pin + YOUR VILLAGE, round search, QR); the app crossfades to it on the same scroll thresholds
  let hdrC = null;
  try {
    await p.evaluate(() => { const h = document.querySelector('header.hdr2'); if (h) { h.id = 'hdr2c'; h.classList.add('compact'); const st = document.createElement('style'); st.id = 'cmpForce'; st.textContent = '.hdr2,.hdr2 *,.hdr2::before,.hdr2::after{transition:none!important}'   /* animations stay on: the pin's live ripples are recorded for the compact header too */; document.head.appendChild(st) } });
    await p.waitForTimeout(700);
    // the first capture cancelled every running animation; a cancelled CSS animation does not come back by itself, so the header's are restarted before it is read again (the pin's live ripples)
    await p.evaluate(() => { const h = document.getElementById('hdr2c'); if (!h) return; const all = [h, ...h.querySelectorAll('*')]; all.forEach(e => { e.style.setProperty('animation-name', 'none', 'important') }); void h.offsetWidth; all.forEach(e => { e.style.removeProperty('animation-name') }); void h.offsetWidth });
    hdrC = await p.evaluate(extractInPage, { target: 'hdr2c', base: 3300000, anim: true });
    await p.evaluate(() => { const h = document.getElementById('hdr2c'); if (h) { h.classList.remove('compact'); h.removeAttribute('id') } const x = document.getElementById('cmpForce'); if (x) x.remove() });
    await p.waitForTimeout(500);
  } catch (e) { console.log('hdrC failed', e.message) }
  const N = await p.evaluate(() => { const st = document.getElementById('obStage'); if (!st) return 0; Array.from(st.querySelectorAll('.ob-node')).forEach((n, i) => n.id = 'obn' + i); return st.querySelectorAll('.ob-node').length });
  if (N) {
    const orb = { N, nodes: [], panels: [], tools: toolsPair };
    for (let k = 0; k < N; k++) {
      const f = await p.evaluate(() => Array.from(document.querySelectorAll('.ob-node')).findIndex(n => n.classList.contains('front')));
      await settle(); await p.evaluate(extractInPage, { target: 'obPanel', base: 2000000 + f * 20000, anim: true }).then(t => { orb.panels[f] = { closed: t } });
      await p.evaluate(() => document.getElementById('obOpen').click()); await wait(1100); await settle();
      orb.panels[f].open = await p.evaluate(extractInPage, { target: 'obPanel', base: 2000000 + f * 20000 + 10000, anim: true });
      await p.evaluate(() => document.getElementById('obOpen').click()); await wait(800);
      await p.evaluate(() => document.getElementById('obR').click()); await wait(1100);
    }
    for (let i = 0; i < N; i++) {
      orb.nodes[i] = {};
      for (const [vi, v] of [['front', 'front'], ['lab', 'lab'], ['plain', '']]) {
        await p.evaluate(({ i, v }) => { const n = document.getElementById('obn' + i); n.classList.remove('front', 'lab'); if (v) n.classList.add(v); if (v === 'front') n.classList.add('lab'); n.style.setProperty('transform', 'none', 'important'); n.style.setProperty('opacity', '1', 'important'); n.style.setProperty('transition', 'none', 'important') }, { i, v });
        await settle(); orb.nodes[i][vi] = await p.evaluate(extractInPage, { target: 'obn' + i, base: 1000000 + (i * 3 + ['front', 'lab', 'plain'].indexOf(vi)) * 300, anim: true });
      }
    }
    orb.hdrC = hdrC;
    require('fs').writeFileSync(require('path').join(require('path').dirname(out), 'orbit' + SUF + '.json'), JSON.stringify(orb));
    console.log('orbit', N, 'hubs', require('fs').statSync(require('path').join(require('path').dirname(out), 'orbit' + SUF + '.json')).size, 'bytes');
  }
  let n = 0; (function c(x) { n++; (x.ch || []).forEach(c) })(spec.root);
  console.log('spec', spec.w + 'x' + spec.h, 'nodes', n, 'bytes', require('fs').statSync(out).size);
  await b.close();
}
if (require.main === module) main(); else module.exports = { extractInPage };
