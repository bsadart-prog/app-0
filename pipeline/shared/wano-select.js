/* WANO select: every dropdown in the app opens the same tall, tappable list instead of the phone's small native picker.
   It works on the real <select> underneath, so each screen keeps its own code, values and change events. Lists of more than 7 choices get a search box.
   Add this one file to a page and every select on it, including ones drawn later, behaves the same way. */
(function (W, D) {
  'use strict';
  if (W.WanoSelect) return;
  var CSS = 'select[data-ws]{-webkit-appearance:none;appearance:none;min-height:50px;border-radius:14px;padding-right:44px!important;cursor:pointer;background-repeat:no-repeat!important;background-position:right 16px center!important;background-size:14px 9px!important;background-image:url("data:image/svg+xml,%3Csvg xmlns=\'http://www.w3.org/2000/svg\' width=\'14\' height=\'9\' viewBox=\'0 0 14 9\'%3E%3Cpath d=\'M1.5 1.5 7 7l5.5-5.5\' fill=\'none\' stroke=\'%23888\' stroke-width=\'2\' stroke-linecap=\'round\' stroke-linejoin=\'round\'/%3E%3C/svg%3E")!important}' +
    '.ws-o{position:fixed;inset:0;z-index:2147483000;background:rgba(0,0,0,.5);display:flex;align-items:flex-end;justify-content:center;animation:wsf .16s ease-out}' +
    '.ws-s{width:100%;max-width:560px;max-height:78vh;display:flex;flex-direction:column;border-radius:26px 26px 0 0;box-shadow:0 -10px 40px rgba(0,0,0,.35);animation:wsu .2s cubic-bezier(.2,.8,.2,1);padding:10px 14px calc(14px + env(safe-area-inset-bottom,0px));box-sizing:border-box}' +
    '.ws-h{width:44px;height:5px;border-radius:5px;background:currentColor;opacity:.22;margin:0 auto 12px;flex:none}' +
    '.ws-t{font:500 13px/1.2 inherit;letter-spacing:.06em;text-transform:uppercase;opacity:.6;margin:2px 6px 10px;flex:none}' +
    '.ws-q{flex:none;width:100%;box-sizing:border-box;min-height:48px;border:0;border-radius:14px;padding:0 16px;margin:0 0 10px;font:inherit;font-size:16px;color:inherit;background:rgba(128,128,128,.16);outline:0}' +
    '.ws-l{overflow:auto;-webkit-overflow-scrolling:touch;overscroll-behavior:contain;display:grid;gap:7px;align-content:start;padding:2px 0}' +
    '.ws-g{font-size:12px;letter-spacing:.06em;text-transform:uppercase;opacity:.55;margin:10px 6px 2px}' +
    '.ws-r{display:flex;align-items:center;justify-content:space-between;gap:12px;min-height:54px;border:0;border-radius:16px;padding:0 16px;font:inherit;font-size:16px;text-align:left;color:inherit;background:rgba(128,128,128,.1);cursor:pointer;width:100%;box-sizing:border-box}' +
    '.ws-r:active{background:rgba(128,128,128,.24)}.ws-r[disabled]{opacity:.38;cursor:default}.ws-r.on{background:var(--ws-a,rgba(43,138,120,.22));font-weight:600}' +
    '.ws-r svg{flex:none;width:20px;height:20px}.ws-e{padding:18px 8px;opacity:.6;font-size:15px}' +
    '@keyframes wsu{from{transform:translateY(40px);opacity:.4}to{transform:none;opacity:1}}@keyframes wsf{from{opacity:0}to{opacity:1}}@media (prefers-reduced-motion:reduce){.ws-s,.ws-o{animation:none}}';
  var CHK = '<svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M4 10.5l4 4 8-9"/></svg>';
  var open = null;
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] }) }
  function css() { if (D.getElementById('wsCss')) return; var s = D.createElement('style'); s.id = 'wsCss'; s.textContent = CSS; (D.head || D.documentElement).appendChild(s) }
  function lum(c) { var m = String(c).match(/[\d.]+/g); if (!m || m.length < 3) return 0; return (.299 * m[0] + .587 * m[1] + .114 * m[2]) / 255 }
  function plain(sel) { return sel && sel.tagName === 'SELECT' && !sel.multiple && !(sel.size > 1) && !sel.hasAttribute('data-native') }
  function mark(root) { [].forEach.call((root || D).querySelectorAll ? (root || D).querySelectorAll('select') : [], function (s) { if (plain(s)) s.setAttribute('data-ws', '') }) }
  function title(sel) {
    var t = sel.getAttribute('aria-label'); if (t) return t;
    if (sel.id) { var l = D.querySelector('label[for="' + sel.id.replace(/"/g, '') + '"]'); if (l) return l.textContent.trim() }
    var p = sel.previousElementSibling; if (p && /^(LABEL|SMALL|SPAN|DIV|P)$/.test(p.tagName) && p.textContent.trim().length < 40) return p.textContent.trim();
    return ''
  }
  function close(focus) { if (!open) return; var o = open; open = null; D.removeEventListener('keydown', o.key, true); if (o.root.parentNode) o.root.parentNode.removeChild(o.root); D.documentElement.style.overflow = o.ov; if (focus) try { o.sel.focus({ preventScroll: true }) } catch (e) { } }
  function pick(sel, i) { if (sel.selectedIndex !== i) { sel.selectedIndex = i; sel.dispatchEvent(new Event('input', { bubbles: true })); sel.dispatchEvent(new Event('change', { bubbles: true })) } }
  function show(sel) {
    css(); close();
    var cs = getComputedStyle(sel), fg = cs.color, dark = lum(fg) > .55, bg = dark ? '#202226' : '#ffffff', ro = D.createElement('div'), many = sel.options.length > 7;
    var items = [].map.call(sel.options, function (o, i) { return { i: i, t: o.textContent.trim() || o.value, d: o.disabled, g: o.parentNode.tagName === 'OPTGROUP' ? o.parentNode.label : '', ph: o.value === '' && o.disabled } }).filter(function (x) { return !x.ph });
    ro.className = 'ws-o'; ro.innerHTML = '<div class="ws-s" role="dialog" aria-modal="true" style="background:' + bg + ';color:' + (dark ? '#f4f4f5' : '#1b1c1f') + '"><div class="ws-h"></div>' + (title(sel) ? '<div class="ws-t">' + esc(title(sel)) + '</div>' : '') + (many ? '<input class="ws-q" type="search" placeholder="Search" aria-label="Search the list" autocomplete="off">' : '') + '<div class="ws-l" role="listbox"></div></div>';
    var L = ro.querySelector('.ws-l'), q = ro.querySelector('.ws-q');
    function draw() {
      var f = q ? q.value.trim().toLowerCase() : '', h = '', g = null, n = 0;
      items.forEach(function (x) { if (f && x.t.toLowerCase().indexOf(f) < 0) return; if (x.g && x.g !== g) { g = x.g; h += '<div class="ws-g">' + esc(g) + '</div>' } n++; h += '<button type="button" class="ws-r' + (x.i === sel.selectedIndex ? ' on' : '') + '" role="option" aria-selected="' + (x.i === sel.selectedIndex) + '"' + (x.d ? ' disabled' : '') + ' data-i="' + x.i + '"><span>' + esc(x.t) + '</span>' + (x.i === sel.selectedIndex ? CHK : '') + '</button>' });
      L.innerHTML = h || '<div class="ws-e">Nothing matches that.</div>';
    }
    draw(); if (q) q.oninput = draw;
    ro.addEventListener('click', function (e) { var b = e.target.closest('.ws-r'); if (b && !b.disabled) { var i = +b.getAttribute('data-i'); close(true); pick(sel, i); return } if (e.target === ro) close(true) });
    var key = function (e) { if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); close(true) } };
    D.addEventListener('keydown', key, true);
    open = { root: ro, sel: sel, key: key, ov: D.documentElement.style.overflow }; D.documentElement.style.overflow = 'hidden'; D.body.appendChild(ro);
    var on = L.querySelector('.on'); if (on) on.scrollIntoView({ block: 'center' }); if (q && W.matchMedia && !W.matchMedia('(pointer:coarse)').matches) q.focus();
  }
  function hit(e) { var s = e.target && e.target.closest ? e.target.closest('select') : null; return s && plain(s) && !s.disabled ? s : null }
  function swallow(e) { var s = hit(e); if (!s) return; e.preventDefault(); e.stopPropagation() }
  D.addEventListener('mousedown', swallow, true);
  D.addEventListener('touchstart', function (e) { if (hit(e)) e.stopPropagation() }, { capture: true, passive: true });
  D.addEventListener('click', function (e) { var s = hit(e); if (!s) return; e.preventDefault(); e.stopPropagation(); show(s) }, true);
  D.addEventListener('keydown', function (e) { var s = hit(e); if (s && (e.key === 'Enter' || e.key === ' ' || e.key === 'ArrowDown')) { e.preventDefault(); show(s) } }, true);
  function boot() { css(); mark(D); try { new MutationObserver(function (ms) { ms.forEach(function (m) { [].forEach.call(m.addedNodes, function (n) { if (n.nodeType === 1) { if (n.tagName === 'SELECT') { if (plain(n)) n.setAttribute('data-ws', '') } else mark(n) } }) }) }).observe(D.documentElement, { childList: true, subtree: true }) } catch (e) { } }
  if (D.readyState === 'loading') D.addEventListener('DOMContentLoaded', boot); else boot();
  W.WanoSelect = { open: show, close: close };
})(window, document);
