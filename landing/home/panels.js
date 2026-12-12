/* panels.js: the landing's working nav, menu and bell. Home / Favorites / Chats / Profile, the hamburger menu and the notification bell.
   Everything here is sample content marked "Sample" until the live feeds exist; real routes are used wherever the module is built. */
(function () {
  var D = document, B = D.body, $ = function (s, r) { return (r || D).querySelector(s); }, $$ = function (s, r) { return [].slice.call((r || D).querySelectorAll(s)); };
  var esc = function (s) { return String(s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]; }); };
  var GO = '../go/Go/', ST = function (k, v) { try { if (v === undefined) return JSON.parse(localStorage.getItem(k)); localStorage.setItem(k, JSON.stringify(v)); } catch (e) {} return null; };
  var css = 'html.pn-open header{filter:blur(7px) saturate(.8);opacity:.55;pointer-events:none;transition:filter .25s,opacity .25s}header{transition:filter .25s,opacity .25s}.pn{position:fixed;left:50%;transform:translateX(-50%);top:max(calc(env(safe-area-inset-top,0px) + 54px),calc(var(--hdr-h,64px) - 70px));bottom:0;border-radius:24px 24px 0 0;box-shadow:0 -10px 40px rgba(0,0,0,.35);width:100%;max-width:430px;z-index:45;display:flex;flex-direction:column;background:var(--bg-mid,#0b1712);color:var(--ink);padding-bottom:calc(env(safe-area-inset-bottom,0px) + 92px);opacity:0;pointer-events:none;transition:opacity .25s}' +
    '.pn.on{opacity:1;pointer-events:auto}.pn.dr{right:auto;left:0;transform:translateX(-102%);max-width:340px;width:86%;border-radius:0 26px 26px 0;box-shadow:24px 0 60px rgba(0,0,0,.45);transition:transform .32s cubic-bezier(.2,.9,.3,1),opacity .2s;opacity:1}.pn.dr.on{transform:none}' +
    '.pn-bd{position:fixed;inset:0;z-index:44;background:rgba(0,0,0,.38);-webkit-backdrop-filter:blur(14px) saturate(.85);backdrop-filter:blur(14px) saturate(.85);opacity:0;pointer-events:none;transition:opacity .25s}.pn-bd.on{opacity:1;pointer-events:auto}' +
    '.pn-h{display:flex;align-items:center;gap:10px;padding:12px 14px 8px}.pn-h h2{flex:1;margin:0;font:600 20px var(--ff,Figtree,sans-serif);letter-spacing:-.01em}.pn-h small{display:block;font:400 12px var(--ff);color:var(--ink-dim);margin-top:2px}' +
    '.pn-x{width:40px;height:40px;border-radius:50%;border:1px solid var(--hm-line,rgba(255,255,255,.14));background:none;color:var(--ink);display:grid;place-items:center;cursor:pointer;flex:none}.pn-x svg{width:18px;height:18px;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round}' +
    '.pn-b{flex:1;overflow:auto;padding:4px 14px 18px;overscroll-behavior:contain}.pn-s{width:100%;box-sizing:border-box;padding:12px 14px;border-radius:14px;border:1px solid var(--hm-line);background:rgba(255,255,255,.04);color:var(--ink);font:400 15px var(--ff);margin:0 0 10px}' +
    '.pn-g{margin:14px 2px 6px;font:500 11px var(--ff);letter-spacing:.14em;text-transform:uppercase;color:var(--ink-faint,var(--ink-dim))}' +
    '.pn-r{display:flex;align-items:center;gap:12px;width:100%;box-sizing:border-box;padding:11px 12px;margin:0 0 6px;border-radius:16px;border:1px solid var(--hm-line);background:var(--hm-card,rgba(255,255,255,.04));color:var(--ink);font:inherit;text-align:left;cursor:pointer;text-decoration:none}' +
    '.pn-r i{width:34px;height:34px;border-radius:12px;display:grid;place-items:center;flex:none;font:600 14px var(--ff);font-style:normal;background:color-mix(in srgb,var(--pc,#2DD6C1) 20%,transparent);color:var(--pc,#2DD6C1)}.pn-r>span{flex:1;min-width:0}.pn-r b{display:block;font:500 14.5px/1.2 var(--ff)}.pn-r small{display:block;font:400 12px/1.35 var(--ff);color:var(--ink-dim);margin-top:2px}' +
    '.pn-r em{font:400 11.5px var(--ff);font-style:normal;color:var(--ink-dim);flex:none}.pn-r u{width:9px;height:9px;border-radius:50%;background:#ff7a59;flex:none;text-decoration:none}.pn-r .ch{width:16px;height:16px;fill:none;stroke:var(--ink-dim);stroke-width:2;flex:none}' +
    '.pn-dr{display:grid;gap:12px;margin:8px 0}.pn-door{display:flex;align-items:center;gap:14px;padding:18px 16px;border-radius:22px;border:1px solid color-mix(in srgb,var(--pc) 45%,transparent);background:linear-gradient(150deg,color-mix(in srgb,var(--pc) 18%,transparent),color-mix(in srgb,var(--pc) 4%,transparent));color:var(--ink);cursor:pointer;text-align:left;font:inherit}' +
    '.pn-door i{width:48px;height:48px;border-radius:16px;display:grid;place-items:center;background:color-mix(in srgb,var(--pc) 24%,transparent);color:var(--pc)}.pn-door i svg{width:24px;height:24px;fill:none;stroke:currentColor;stroke-width:1.8;stroke-linecap:round;stroke-linejoin:round}.pn-door b{display:block;font:600 17px var(--ff)}.pn-door small{display:block;font:400 13px/1.35 var(--ff);color:var(--ink-dim);margin-top:2px}' +
    '.pn-smp{display:inline-block;margin:0 0 8px;padding:4px 9px;border-radius:99px;background:rgba(255,184,76,.14);color:#ffb84c;font:500 11.5px var(--ff)}.pn-ft{display:flex;gap:8px;padding:10px 14px 0}.pn-ft input{flex:1;padding:12px 14px;border-radius:99px;border:1px solid var(--hm-line);background:rgba(255,255,255,.05);color:var(--ink);font:400 15px var(--ff)}' +
    '.pn-ft button{padding:0 18px;border-radius:99px;border:0;background:var(--hm-teal,#2DD6C1);color:#04100d;font:600 14px var(--ff);cursor:pointer}.pn-m{max-width:82%;padding:10px 13px;margin:0 0 8px;border-radius:18px;font:400 14.5px/1.4 var(--ff)}.pn-m.t{background:rgba(255,255,255,.07);border-bottom-left-radius:6px}.pn-m.me{margin-left:auto;background:color-mix(in srgb,var(--hm-teal,#2DD6C1) 28%,transparent);border-bottom-right-radius:6px}' +
    '.pn-m small{display:block;font:400 11px var(--ff);color:var(--ink-dim);margin-top:3px}.pn-emp{text-align:center;padding:34px 18px;color:var(--ink-dim);font:400 14px/1.5 var(--ff)}.pn-emp b{display:block;color:var(--ink);font:600 17px var(--ff);margin-bottom:6px}' +
    '.nav-item.active:not(.pn-keep){}.nbadge{position:absolute;top:-2px;right:-3px;min-width:16px;height:16px;padding:0 4px;box-sizing:border-box;border-radius:99px;background:#ff5a4a;color:#fff;font:500 10px/16px var(--ff);text-align:center}#notifBtn:not(.tl){position:relative}' +
    '.pn.sm{top:auto;max-height:78vh}.pn.sm .pn-b{flex:none;max-height:56vh}.pn.chat{padding-bottom:calc(env(safe-area-inset-bottom,0px) + 126px)}html.pn-kb .bottom-nav,html.pn-kb .nav-glass{display:none!important}html.pn-kb .pn{padding-bottom:env(safe-area-inset-bottom,0px)!important}.pn-ft{padding:10px 14px 12px}.pn-id{display:block;margin:0 0 10px;padding:9px 11px;border-radius:14px;border:1px dashed var(--hm-line);font:400 12.5px/1.35 var(--ff);color:var(--ink-dim)}.pn-id b{color:var(--ink);font-weight:600}.pn-id button{margin:0 4px 0 0;padding:5px 11px;border-radius:99px;border:1px solid var(--hm-line);background:none;color:var(--ink);font:500 12px var(--ff);cursor:pointer}.pn-id button.on{background:var(--hm-teal,#2DD6C1);color:#04100d;border-color:transparent}.pn-tr{display:flex;gap:6px;margin:0 0 8px;flex-wrap:wrap}' +
    '.pn-tg{display:flex;align-items:center;justify-content:space-between;padding:12px 4px;border-bottom:1px solid var(--hm-line);font:400 14.5px var(--ff)}.pn-tg button{padding:6px 14px;border-radius:99px;border:1px solid var(--hm-line);background:none;color:var(--ink);font:500 13px var(--ff);cursor:pointer}';
  var st = D.createElement('style'); st.textContent = css; D.head.appendChild(st);
  var CH = '<svg class="ch" viewBox="0 0 24 24"><path d="M9 6l6 6-6 6"/></svg>', X = '<svg viewBox="0 0 24 24"><path d="M6 6l12 12M18 6L6 18"/></svg>';
  var bd = D.createElement('div'); bd.className = 'pn-bd'; B.appendChild(bd);
  var cur = null, hist = false;
  function close(fromPop) { if (!cur) return; var c = cur; cur = null; c.el.classList.remove('on'); bd.classList.remove('on'); kb(false); D.documentElement.classList.remove('pn-open'); setTimeout(function () { c.el.remove(); }, 320); setNav(0); if (!fromPop && hist) { hist = false; try { history.back(); } catch (e) {} } else hist = false; }
  addEventListener('popstate', function () { if (cur) close(true); });
  bd.addEventListener('click', function () { close(); });
  function open(o) {   /* o: {title, sub, html, drawer, footer, nav, back} */
    if (cur) { cur.el.remove(); cur = null; }
    var el = D.createElement('section'); el.className = 'pn' + (o.drawer ? ' dr' : '') + (o.sm ? ' sm' : '') + (o.chat ? ' chat' : ''); el.setAttribute('role', 'dialog'); el.setAttribute('aria-label', o.title);
    el.innerHTML = '<div class="pn-h">' + (o.back ? '<button class="pn-x pn-bk" aria-label="Back"><svg viewBox="0 0 24 24"><path d="M15 6l-6 6 6 6"/></svg></button>' : '') + '<h2>' + esc(o.title) + (o.sub ? '<small>' + o.sub + '</small>' : '') + '</h2><button class="pn-x pn-cl" aria-label="Close">' + X + '</button></div><div class="pn-b">' + o.html + '</div>' + (o.footer || '');
    B.appendChild(el); cur = { el: el, o: o }; void el.offsetWidth; el.classList.add('on'); bd.classList.add('on'); D.documentElement.classList.add('pn-open');
    $('.pn-cl', el).onclick = function () { close(); }; if (o.back) $('.pn-bk', el).onclick = o.back;
    if (!hist) { hist = true; try { history.pushState({ pn: 1 }, ''); } catch (e) {} }
    setNav(o.nav); return el;
  }
  function setNav(i) { $$('.bottom-nav .nav-item').forEach(function (n, k) { n.classList.toggle('active', k === (i || 0)); }); }
  /* keyboard: hide the nav and FAB while typing so the field is never behind them */
  function kb(on) { D.documentElement.classList.toggle('pn-kb', !!on); }
  D.addEventListener('focusin', function (e) { if (e.target.closest && e.target.closest('.pn') && /^(INPUT|TEXTAREA)$/.test(e.target.tagName)) kb(true); });
  D.addEventListener('focusout', function (e) { if (e.target.closest && e.target.closest('.pn')) setTimeout(function () { var a = D.activeElement; if (!(a && a.closest && a.closest('.pn') && /^(INPUT|TEXTAREA)$/.test(a.tagName))) kb(false); }, 60); });
  if (window.visualViewport) visualViewport.addEventListener('resize', function () { var a = D.activeElement; if (cur && a && /^(INPUT|TEXTAREA)$/.test(a.tagName)) kb(visualViewport.height < innerHeight * 0.8); });
  function toast(m) { var t = $('.toast'); if (!t) return; t.textContent = m; t.classList.add('on'); clearTimeout(toast.t); toast.t = setTimeout(function () { t.classList.remove('on'); }, 2400); }
  function row(o) { var t = o.href ? 'a' : 'button'; return '<' + t + ' class="pn-r"' + (o.href ? ' href="' + o.href + '"' : ' type="button"') + (o.id !== undefined && o.id !== null && o.id !== '' ? ' data-id="' + o.id + '"' : '') + ' style="--pc:' + (o.c || '#2DD6C1') + '"><i>' + esc(o.i || (o.t || '?').charAt(0)) + '</i><span><b>' + esc(o.t) + '</b>' + (o.s ? '<small>' + esc(o.s) + '</small>' : '') + '</span>' + (o.r ? '<em>' + esc(o.r) + '</em>' : '') + (o.u ? '<u></u>' : '') + (o.chev === false ? '' : CH) + '</' + t + '>'; }
  function village() { var l = $('#localityLabel'); return (l && l.textContent.trim()) || 'Your village'; }

  /* ---------- menu ---------- */
  var MENU = [
    ['Around you', '#2DD6C1', [['Businesses near you', 'Everyone nearby, by type', '@bf'], ['Your area', 'Widen your reach and see who covers you', '@area'], ['Hub Stacks', 'Every kind of business, in six hubs', '@hub'], ['Quattro', 'Faith, sports, state of affairs, news', '@qt'], ['Favorites', 'Businesses you saved', '#fav']]],
    ['Go', '#FF7A59', [['All Go services', 'Every way to move, in one place', GO + 'go-sheet.html'], ['GoBoda', 'A rider at your stage', GO + 'go-sheet.html?m=boda'], ['GoCab', 'A car at your door', GO + 'go-sheet.html?m=cab'], ['GoHitch', 'Seats on a road already going', GO + 'go-sheet.html?m=hitch'], ['GoBus', 'Coaches across Uganda', GO + '089-search-routes.html'], ['GoErrands', 'A runner shops for you', GO + '029-list-shopping-input.html'], ['GoRunners', 'Abayiribi on your block', GO + '050-browse-runners-nearby.html'], ['GoRelay', 'Parcels, end to end', '../go/GoRelay/GC-001-landing.html'], ['GoHeavy', 'Pickups and vans', GO + '077-post-job.html'], ['GoFreight', 'Long haul, watched live', GO + '106-post-cargo.html'], ['GoCharter', 'A coaster for the day', GO + '120-browse-charters.html'], ['GoWater', 'Ferries to the islands', GO + '134-ferry-browse.html'], ['GoMaterials', 'Sand to steel, delivered', GO + '062-category-browse.html'], ['Track Me', 'Let people watch you arrive', GO + '146-trackme-setup.html'], ['GoEmergency', 'Tow, roadside fix, ambulance', '../go/GoEmergency/GE-003-goemergency-home.html']]],
    ['Your business', '#C8A8FF', [['List your business', 'Be seen in your village. Rent only, no cut of your sales', '*List your business|Pick your type, add your place and photos, and your business gets its own cockpit. Rent only; WANO takes no cut of your sales.'], ['My cockpit', 'Orders, jobs, staff and money in one place', GO + '016-operator-dashboard.html'], ['Promote', 'Be seen first in your hub', '*Promote|Promoted tiles appear first in the businesses feed and on the featured row. Pricing is set in your cockpit.'], ['WANO Target', 'Reach the people you want, by place', '*WANO Target|Choose who you want to reach and where. Set up from Promote in your cockpit.']]],
    ['Money and activity', '#F3C969', [['Activity', 'Orders, bookings, replies', '#activity'], ['Payments', 'Mobile money and cash, receipts', '*Payments|Pay by mobile money or cash. Every payment keeps a receipt you can show.'], ['QR', 'Show your QR to be found or to pay', '#qr']]],
    ['You', '#8FB7FF', [['Profile and settings', 'Language, theme, notifications', '#profile'], ['Language', 'English, Luganda, Kiswahili', '#profile'], ['Help and support', 'Ask a person, read a guide', '*Help and support|Ask us anything about WANO. A person answers, in English or Luganda.'], ['About WANO', 'Hyperlocal, rent only, no commission', '*About WANO|WANO is a place: your village, its businesses and the roads between them.']]]
  ];
  /* the menu opens with a short list of the things people reach for; the search box still finds every item */
  var SHORT = ['Businesses near you', 'Hub Stacks', 'All Go services', 'GoBoda', 'GoCab', 'GoEmergency', 'List your business', 'My cockpit', 'Activity', 'Profile and settings', 'Help and support'];
  function menu() {
    var h = '<input class="pn-s" id="pnq" placeholder="Search everything" autocomplete="off"><div id="pnl"></div>';
    var el = open({ title: 'Menu', sub: village(), html: h, drawer: true, nav: 0 });
    function draw(q) { q = (q || '').toLowerCase(); $('#pnl', el).innerHTML = MENU.map(function (g) { var rs = g[2].filter(function (x) { return q ? (x[0] + ' ' + x[1]).toLowerCase().indexOf(q) > -1 : SHORT.indexOf(x[0]) > -1; }); return rs.length ? '<div class="pn-g">' + g[0] + '</div>' + rs.map(function (x) { var r = x[2]; return row({ t: x[0], s: x[1], c: g[1], i: x[0].charAt(0), href: /^(\.\.|https?)/.test(r) ? r : null, id: /^(\.\.|https?)/.test(r) ? null : encodeURIComponent(r) }); }).join('') : ''; }).join('') || '<div class="pn-emp"><b>Nothing matches</b>Try another word.</div>'; }
    draw(''); $('#pnq', el).oninput = function () { draw(this.value); };
    el.addEventListener('click', function (e) { var b = e.target.closest('button[data-id]'); if (!b) return; var r = decodeURIComponent(b.getAttribute('data-id')); close();
      setTimeout(function () { if (r.charAt(0) === '@') { var map = { bf: 'bf', area: null, hub: 'obStage', qt: null }, id = map[r.slice(1)], t = id ? D.getElementById(id) : (r === '@qt' ? $('[aria-label="Quattro"]') : r === '@area' ? $('.area,[class*=area]') : null); if (t) t.scrollIntoView({ behavior: 'smooth', block: 'start' }); else toast('Scroll down to find it'); }
        else if (r === '#fav') favs(); else if (r === '#profile') profile(); else if (r === '#activity') activity(); else if (r === '#qr') { var q = $('#hQr'); q && q.click(); }
        else if (r.charAt(0) === '*') { var p = r.slice(1).split('|'); info(p[0], p[1]); } }, 340); });
  }
  function info(t, s) { var seen = ST('wano.notify') || [], on = seen.indexOf(t) > -1; var el = open({ title: t, html: '<div class="pn-emp"><b>' + esc(t) + '</b>' + esc(s) + '</div><span class="pn-smp">Opens fully when its module is connected</span><div class="pn-tg"><span>Tell me when it opens</span><button type="button" id="pnn">' + (on ? 'On' : 'Turn on') + '</button></div>', nav: 0 }); $('#pnn', el).onclick = function () { var a = ST('wano.notify') || []; if (a.indexOf(t) < 0) a.push(t); ST('wano.notify', a); this.textContent = 'On'; toast('We will tell you'); }; }

  /* ---------- bell ---------- */
  var NOTES = [
    ['Go', '#FF7A59', [['Your GoBoda trip receipt is ready', 'Kijjabijo B to Kasangati · UGX 4,500', 'Today', 1], ['A Hitch seat on your route tomorrow', 'Kasangati to Kampala · 7:00 · 3 seats left', 'Today', 1]]],
    ['Businesses', '#2DD6C1', [['Mama Rose Salon replied', 'Yes, 14:00 is free. See you then.', '2h', 1], ['Kato Fresh Groceries: order on its way', 'A runner is bringing your order', '3h', 0]]],
    ['Community', '#C8A8FF', [['Clean-up this Saturday', '8am at the playground', 'Yesterday', 0], ['Water is back in your village', 'Repairs finished', 'Yesterday', 0]]],
    ['WANO', '#F3C969', [['14 new businesses listed near you', 'See who joined this week', '2d', 0]]]
  ];
  function unread() { var r = ST('wano.notes.read') || []; var n = 0; NOTES.forEach(function (g, gi) { g[2].forEach(function (x, i) { if (x[3] && r.indexOf(gi + '.' + i) < 0) n++; }); }); return n; }
  function badge() { var b = $('#notifBtn'); if (!b) return; var n = unread(), e = $('.nbadge', b); if (!n) { e && e.remove(); return; } if (!e) { e = D.createElement('span'); e.className = 'nbadge'; b.appendChild(e); } e.textContent = n; }
  function bell() {
    var el = open({ title: 'Notifications', sub: unread() ? unread() + ' new' : 'All caught up', html: '<span class="pn-smp">Sample notifications until the live feed is connected</span><div id="pnn"></div><div style="padding:10px 0"><button class="pn-r" id="pnmr" style="justify-content:center"><b>Mark all as read</b></button></div>', nav: 0 });
    function draw() { var r = ST('wano.notes.read') || []; $('#pnn', el).innerHTML = NOTES.map(function (g, gi) { return '<div class="pn-g">' + g[0] + '</div>' + g[2].map(function (x, i) { var un = x[3] && r.indexOf(gi + '.' + i) < 0; return row({ t: x[0], s: x[1], r: x[2], c: g[1], i: g[0].charAt(0), u: un, id: gi + '.' + i, chev: false }); }).join(''); }).join(''); }
    draw(); el.addEventListener('click', function (e) { var b = e.target.closest('[data-id]'); if (!b) return; var r = ST('wano.notes.read') || [], id = b.getAttribute('data-id'); if (r.indexOf(id) < 0) r.push(id); ST('wano.notes.read', r); draw(); badge(); });
    $('#pnmr', el).onclick = function () { var r = []; NOTES.forEach(function (g, gi) { g[2].forEach(function (x, i) { r.push(gi + '.' + i); }); }); ST('wano.notes.read', r); draw(); badge(); };
  }

  /* ---------- favorites ---------- */
  function favs() {
    var f = ST('wano.fav') || [], B_ = window.WANO_BIZ || [];
    var html = f.length ? f.map(function (n) { var b = B_.filter(function (x) { return x.n === n; })[0] || { n: n, c: '', p: '' }; return row({ t: n, s: [b.c, b.p].filter(Boolean).join(' · '), c: b.col || '#2DD6C1', i: n.charAt(0), id: encodeURIComponent(n) }); }).join('') : '<div class="pn-emp"><b>Nothing saved yet</b>Open a business, tap Action, then Save. It shows up here.</div>';
    var el = open({ title: 'Favorites', sub: f.length + ' saved', html: html, nav: 1 });
    el.addEventListener('click', function (e) { var b = e.target.closest('[data-id]'); if (!b) return; var n = decodeURIComponent(b.getAttribute('data-id')); close(); setTimeout(function () { var c = $('.bc[data-bn="' + n.replace(/"/g, '') + '"]'); if (c) { c.scrollIntoView({ behavior: 'smooth', block: 'center' }); c.classList.add('ax-open'); } else toast(n); }, 340); });
  }

  /* ---------- chats: two doors ---------- */
  var THREADS = [['Mama Rose Salon', 'Yes, 14:00 is free. See you then.', '2h', '#FF7A59', 1], ['Kato Fresh Groceries', 'Your order is on its way', '3h', '#7BD88F', 0], ['Nakato Tailors', 'Measurements saved. Ready Friday.', 'Mon', '#C8A8FF', 0], ['Stage 3 Boda Chairman', 'Rider assigned: Moses K.', 'Sun', '#F3C969', 0]];
  var ROOMS = [['Kijjabijo B neighbours', 'Everyone in your village', 128, '#2DD6C1'], ['Boda stage talk', 'Riders and chairmen', 41, '#FF7A59'], ['Market traders', 'Prices and supply today', 77, '#F3C969'], ['Business owners', 'Tips, rent, promotions', 54, '#7BD88F']];
  function chats() {
    var un = THREADS.filter(function (t) { return t[4]; }).length;
    var el = open({ title: 'Chats', sub: 'Pick where to talk', nav: 2, sm: true, html: row({ t: 'Business chats', s: 'Shops, salons, riders and runners', r: un ? un + ' new' : '', c: '#FF7A59', i: 'B', id: 'b' }) + row({ t: 'Live chatrooms', s: 'Village, stage, market, faith, sports', c: '#2DD6C1', i: '#', id: 'r' }) + '<span class="pn-smp">Sample conversations until the chat service is connected</span>' });
    el.addEventListener('click', function (e) { var b = e.target.closest('[data-id]'); if (!b) return; b.getAttribute('data-id') === 'b' ? bizChats() : rooms(); });
  }
  function bizChats() {
    var el = open({ title: 'Business chats', nav: 2, back: chats, html: THREADS.map(function (t, i) { return row({ t: t[0], s: t[1], r: t[2], c: t[3], i: t[0].charAt(0), u: t[4], id: i }); }).join('') });
    el.addEventListener('click', function (e) { var b = e.target.closest('[data-id]'); if (b) thread(THREADS[+b.getAttribute('data-id')][0], bizChats, 'b'); });
  }
  /* Quattro rooms follow the deliberations: Faith/Sports are identity-bound (first name + initial, leader or team approval);
     State of Affairs and Trivia let you choose NIN name or alias. Every room needs a verified (NIN) account. Three levels each. */
  var QT = [
    { k: 'faith', n: 'Faith', s: 'Prayer, notices, fellowship', c: '#C8A8FF', r: 96, id: 'init', gate: 'Needs a verified account and approval from your clergy or leader.', tiers: [['Your institution', 'Your mosque, church or parish · village radius', 34], ['Your faith group', 'Islam, Catholic, Anglican and more · your district', 71], ['All of Faith', 'Everyone in Faith · countrywide', 214]] },
    { k: 'sports', n: 'Sports', s: 'Teams, leagues, match day', c: '#8FB7FF', r: 212, id: 'init', gate: 'Needs a verified account and approval from your team or league.', tiers: [['Your team', 'Players and fans · village radius', 52], ['Your sport', 'Football, netball and more · your district', 138], ['All of Sports', 'Countrywide match-day room', 412]] },
    { k: 'soa', n: 'State of Affairs', s: 'Governance, welfare, business', c: '#F3C969', r: 88, id: 'pick', gate: 'Needs a verified account (NIN). Choose your real name or an alias.', tiers: [['Local', 'Your parish · 5 km', 41], ['Regional', 'Your district', 96], ['National', 'Countrywide', 320]] },
    { k: 'uid', n: 'Trivia', s: 'Relationships, food, culture, random', c: '#7BD88F', r: 140, id: 'pick', gate: 'Needs a verified account (NIN). Choose your real name or an alias.', tiers: [['Local', 'Your parish · 5 km', 63], ['Regional', 'Your district', 150], ['National', 'Countrywide', 540]] }
  ];
  function rooms() {
    var html = '<div class="pn-g">Around you</div>' + ROOMS.map(function (r, i) { return row({ t: r[0], s: r[1], r: r[2] + ' here', c: r[3], i: '#', id: 'a' + i }); }).join('') +
      '<div class="pn-g">Quattro</div>' + QT.map(function (q) { return row({ t: q.n, s: q.s + ' · local, regional, national', r: q.r + ' here', c: q.c, i: q.n.charAt(0), id: 'q' + q.k }); }).join('');
    var el = open({ title: 'Live chatrooms', nav: 2, back: chats, html: html });
    el.addEventListener('click', function (e) { var b = e.target.closest('[data-id]'); if (!b) return; var id = b.getAttribute('data-id'); if (id.charAt(0) === 'a') thread(ROOMS[+id.slice(1)][0], rooms, 'r'); else tiers(QT.filter(function (q) { return 'q' + q.k === id; })[0]); });
  }
  function tiers(q) {
    var el = open({ title: q.n, sub: 'Choose how wide to talk', nav: 2, sm: true, back: rooms, html: q.tiers.map(function (t, i) { return row({ t: t[0], s: t[1], r: t[2] + ' here', c: q.c, i: ['1', '2', '3'][i], id: i }); }).join('') + '<span class="pn-smp">' + esc(q.gate) + '</span>' });
    el.addEventListener('click', function (e) { var b = e.target.closest('[data-id]'); if (b) { var t = q.tiers[+b.getAttribute('data-id')]; thread(q.n + ' · ' + t[0], function () { tiers(q); }, 'r', q); } });
  }
  var SEED = { b: [['t', 'Hello! How can we help?'], ['t', 'We are open until 7pm today.']], r: [['t', 'Good evening everyone'], ['t', 'Anyone heading to town later?'], ['t', 'Yes, leaving at 6 from the stage']] };
  function thread(name, back, kind, q) {
    var key = 'wano.chat.' + name, msgs = ST(key) || SEED[kind].map(function (m) { return { w: m[0], m: m[1] }; });
    var el = open({ title: q ? q.n : name, sub: q ? esc(name.split(' · ')[1] || '') + ' · Live room' : (kind === 'r' ? 'Live room' : 'Replies come here'), nav: 2, back: back, chat: true, html: (q ? '<div class="pn-id" id="pnid"></div>' : '') + '<div id="pnm"></div>', footer: '<div class="pn-ft"><input id="pni" placeholder="Write a message" autocomplete="off"><button type="button" id="pns">Send</button></div>' });
    function draw() { $('#pnm', el).innerHTML = msgs.map(function (m) { return '<div class="pn-m ' + (m.w === 'me' ? 'me' : 't') + '">' + esc(m.m) + '</div>'; }).join(''); var b = $('.pn-b', el); b.scrollTop = b.scrollHeight; }
    if (q) { var mk = 'wano.id.' + q.k;
      (function idp() { var m = ST(mk) || 'name', h; if (q.id === 'init') h = 'You appear as <b>first name + initial</b>, for example Aisha N. Your name reflects on your community.'; else h = 'You appear as: <button type="button" data-m="name" class="' + (m === 'name' ? 'on' : '') + '">Real name</button><button type="button" data-m="alias" class="' + (m === 'alias' ? 'on' : '') + '">Alias</button> Moderators still see who you are.'; $('#pnid', el).innerHTML = h; })();
      $('#pnid', el).onclick = function (e) { var b = e.target.closest('button[data-m]'); if (!b) return; ST(mk, b.getAttribute('data-m')); var m = b.getAttribute('data-m'); [].forEach.call(this.querySelectorAll('button'), function (x) { x.classList.toggle('on', x === b); }); toast(m === 'alias' ? 'You will appear with an alias' : 'You will appear with your real name'); }; }
    draw(); function send() { var i = $('#pni', el), v = i.value.trim(); if (!v) return; msgs.push({ w: 'me', m: v }); ST(key, msgs.slice(-60)); i.value = ''; draw(); }
    $('#pns', el).onclick = send; $('#pni', el).onkeydown = function (e) { if (e.key === 'Enter') send(); };
  }

  /* ---------- activity and profile ---------- */
  function activity() { var l = ST('wano.biz.log') || []; open({ title: 'Activity', sub: l.length + ' recent', nav: 0, html: l.length ? l.slice().reverse().map(function (x) { var L = { call: 'Call', msg: 'Message', buy: 'Buy request', order: 'Order', book: 'Booking' }[x.a] || x.a; return row({ t: L + ' · ' + x.n, s: x.x || '', r: new Date(x.t).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }), c: '#2DD6C1', i: L.charAt(0), chev: false }); }).join('') : '<div class="pn-emp"><b>No activity yet</b>Calls, messages, orders and bookings you make show here.</div>' }); }
  function acctU() { return window.WanoAccount && WanoAccount.user() }
  function acctT() { var u = acctU(); return u ? (u.name || u.email || 'My account') : 'Sign in' }
  function acctS() { var u = acctU(); return u ? (u.area || u.email || 'Signed in') : 'Post and reply with Google, one tap' }
  function profile() {
    var th = D.documentElement.getAttribute('data-theme') === 'light', lang = ST('wano.lang') || 'English';
    var el = open({ title: 'Profile', sub: village(), nav: 3, html: row({ t: acctT(), s: acctS(), c: '#8FB7FF', i: 'U', id: 'acct' }) + row({ t: 'My QR', s: 'Show it to be found or to pay', c: '#2DD6C1', i: 'Q', id: 'qr' }) + row({ t: 'Favorites', s: (ST('wano.fav') || []).length + ' saved', c: '#FF7A59', i: 'F', id: 'fav' }) + row({ t: 'Activity', s: 'Orders, bookings, replies', c: '#F3C969', i: 'A', id: 'act' }) +
      '<div class="pn-g">Settings</div><div class="pn-tg"><span>Dark and light</span><button type="button" id="pnth">' + (th ? 'Light' : 'Dark') + '</button></div><div class="pn-tg"><span>Language</span><button type="button" id="pnlg">' + esc(lang) + '</button></div>' +
      '<div class="pn-g">Go</div>' + row({ t: 'Open Go', s: 'Rides, parcels, errands, emergency', c: '#FF7A59', i: 'G', href: GO + 'go-sheet.html' }) + row({ t: 'Track Me', s: 'Let people watch you arrive', c: '#7BD88F', i: 'T', href: GO + '146-trackme-setup.html' }) + row({ t: 'My cockpit', s: 'For riders, drivers and operators', c: '#C8A8FF', i: 'C', href: GO + '016-operator-dashboard.html' }) +
      '<div class="pn-g">Help</div>' + row({ t: 'Help and support', s: 'A person answers', c: '#8FB7FF', i: 'H', id: 'help' }) });
    el.addEventListener('click', function (e) { var b = e.target.closest('[data-id]'); if (!b) return; var id = b.getAttribute('data-id'); close(); setTimeout(function () { if (id === 'acct') { window.WanoAccount ? WanoAccount.open() : toast('Sign-in is not available right now.') } else if (id === 'qr') { var q = $('#hQr'); q && q.click(); } else if (id === 'fav') favs(); else if (id === 'act') activity(); else info('Help and support', 'Ask us anything about WANO. A person answers, in English or Luganda.'); }, 340); });
    $('#pnth', el).onclick = function () { var t = $('#thm'); t && t.click(); this.textContent = D.documentElement.getAttribute('data-theme') === 'light' ? 'Light' : 'Dark'; };
    $('#pnlg', el).onclick = function () { var L = ['English', 'Luganda', 'Kiswahili'], n = L[(L.indexOf(ST('wano.lang') || 'English') + 1) % 3]; ST('wano.lang', n); this.textContent = n; toast('Language: ' + n + '. Full translation arrives with the language pack.'); };
  }

  /* ---------- wiring ---------- */
  var nav = $$('.bottom-nav .nav-item');
  if (nav[0]) nav[0].addEventListener('click', function () { close(); window.scrollTo({ top: 0, behavior: 'smooth' }); });
  if (nav[1]) nav[1].addEventListener('click', favs); if (nav[2]) nav[2].addEventListener('click', chats); if (nav[3]) nav[3].addEventListener('click', profile);
  nav.forEach(function (n) { n.style.cursor = 'pointer'; n.setAttribute('role', 'button'); });
  var mb = $('#menuBtn'), nb = $('#notifBtn'); if (mb) { mb.addEventListener('click', menu); mb.setAttribute('role', 'button'); mb.setAttribute('aria-label', 'Menu'); } if (nb) { nb.addEventListener('click', bell); nb.setAttribute('role', 'button'); nb.setAttribute('aria-label', 'Notifications'); }
  badge();
  window.WanoPanels = { menu: menu, bell: bell, chats: chats, favs: favs, profile: profile, close: close };
})();
