/* Compiles WANO screens for the native app: crawls the live site from the seeds, runs each screen through the same DOM->spec compiler as the landing, dark and light, and writes
   one JSON per screen and theme. Key = path with "/" as "__" (+ "@query"). Usage: node pages.js <siteBase> <outDir> <seedsFile> [maxPages] [width] */
const fs = require('fs'), path = require('path'); const { chromium } = require('playwright'); const { extractInPage } = require('./dom2spec.js');
const [base, out, seedsFile, maxArg, wArg] = process.argv.slice(2); const MAX = +(maxArg || 400), W = +(wArg || 412);
const keyOf = u => { const x = new URL(u); return x.pathname.replace(/^\//, '').replace(/\//g, '__') + (x.search ? '@' + x.search.slice(1) : '') + (/^#\/H\d+-/.test(x.hash) ? '~' + x.hash.slice(2) : '') };
const seeds = fs.readFileSync(seedsFile, 'utf8').split('\n').map(s => s.trim()).filter(s => s && !s.startsWith('#')).map(s => new URL(s, base + '/').toString());
fs.mkdirSync(out, { recursive: true });

// Buttons that open a sheet in the web (tools, rooms, my places...) have no link to follow. Each one is clicked here, the sheet it opens is read like any other screen, then closed, and the native app shows that picture when the button is tapped.
const TAG = () => { let n = 0; const LIM = /#\/H\d+-C\d+$/.test(location.hash) ? 40 : 14;   // category screens carry a dozen business cards: every one opens a sheet
   document.querySelectorAll('*').forEach(el => { el.removeAttribute('data-wn-cap') });
  const hd = document.querySelector('.mx-hd'); if (hd) { hd.setAttribute('data-wn-cap', String(n)); n++ }
  if (/\/go\//.test(location.pathname)) return n;   // Go screens: only the module switcher is opened (every other tap there navigates)   // the top category switcher lives in the fixed header, so it is tagged here on purpose

  const bad = 'a[href],[data-a],[data-route],[data-href],[data-go],[data-fabgo],[data-x],.hb-ex,.hb-exf,.hb-exgo,.chip,input,textarea,select,label';
  const out = []; document.querySelectorAll('*').forEach(el => { if (n >= LIM) return; const r = el.getBoundingClientRect(); if (r.width < 24 || r.height < 20) return; const cs = getComputedStyle(el); if (cs.display === 'none' || cs.visibility === 'hidden') return;
    if (cs.cursor !== 'pointer' && !el.matches('button,[role=button]')) return; if (el.matches(bad) || el.closest(bad.replace(/,\.chip/, ''))) return;
    for (let a = el; a && a !== document.documentElement; a = a.parentElement) { const ps = getComputedStyle(a).position; if (ps === 'fixed' || ps === 'sticky') return }
    if (el.parentElement && getComputedStyle(el.parentElement).cursor === 'pointer' && !el.matches('button')) return; if (el.querySelector('[data-wn-cap]')) return;
    el.setAttribute('data-wn-cap', String(n)); n++ }); return n };
async function captureSheets(p, url) {
  try {
    let n = await p.evaluate(TAG); const caps = {};
    for (let i = 0; i < n; i++) {
      const got = await p.evaluate(async (i) => { const el = document.querySelector('[data-wn-cap="' + i + '"]'); if (!el) return 'gone'; const h0 = location.hash; const b0 = new Set([...document.body.children]); el.scrollIntoView({ block: 'center' }); el.click(); await new Promise(r => setTimeout(r, 450));
        const ov = [...document.body.children].filter(c => !b0.has(c) && getComputedStyle(c).position === 'fixed' && c.getBoundingClientRect().height > 80).pop(); if (!ov) return location.hash !== h0 ? 'nav' : 'none'; ov.id = 'wn-ov'; return 'ov' }, i);
      if (got === 'ov') { await p.evaluate(() => window.scrollTo(0, 0)); const node = await p.evaluate(extractInPage, { target: 'wn-ov', anim: false }); if (node && JSON.stringify(node).length < 400000) caps[i] = node;
        await p.evaluate(() => { const o = document.getElementById('wn-ov'); if (o) o.remove(); document.body.style.overflow = ''; document.documentElement.style.overflow = '' }); }
      else if (got === 'nav') { await p.goto(url, { waitUntil: 'load', timeout: 25000 }); await p.waitForTimeout(1500); await p.evaluate(TAG) }
    }
    await p.evaluate(c => { window.__caps = c }, caps); await p.evaluate(() => window.scrollTo(0, 0)); await p.waitForTimeout(200);
    if (Object.keys(caps).length) global.__capCount = (global.__capCount || 0) + Object.keys(caps).length;
  } catch (e) { /* a page that cannot be captured still compiles as before */ }
}
(async () => {
  const b = await chromium.launch(); const seen = new Set(), queue = seeds.slice(), done = [], bad = [];
  async function one(url) {
    for (const theme of ['dark', 'light']) {
      const ctx = await b.newContext({ viewport: { width: W, height: 900 }, colorScheme: theme }); const p = await ctx.newPage();
      try {
        await p.route('**/v1/**', r => /\/v1\/businesses/.test(r.request().url()) ? r.continue() : r.abort());   // real listings are read at compile time; everything else stays out
        await p.addInitScript(t => { try { localStorage.setItem('wano-theme', t) } catch (e) { } }, theme);
        await p.goto(url, { waitUntil: 'load', timeout: 25000 }); try { const fb = require('fs').readFileSync(require('path').join(__dirname, 'BlackOpsOne.ttf')).toString('base64'); await p.addStyleTag({ content: "@font-face{font-family:'Black Ops One';src:url(data:font/ttf;base64," + fb + ")}" }); await p.evaluate(() => document.fonts.load("20px 'Black Ops One'")) } catch (e) { } await p.waitForTimeout(1500);
        if (/[?&]open=1/.test(url)) { await p.evaluate(() => { const b = document.querySelector('.lk-cta'); if (b) b.click() }); await p.waitForTimeout(900) }   // the screen as it is after "Find a seat" opened its gate
        const H = await p.evaluate(() => document.documentElement.scrollHeight); for (let y = 0; y < H; y += 600) { await p.evaluate(y => window.scrollTo(0, y), y); await p.waitForTimeout(60) }
        await p.evaluate(async () => { const hw = document.querySelector('.lk-how'); if (hw) { hw.scrollIntoView({ block: 'center' }); for (let i = 0; i < 80 && hw.classList.contains('lk-typing') || (i < 8 && hw); i++) await new Promise(r => setTimeout(r, 120)) } });   // "How it works" types itself line by line: wait until every line is written
        await p.evaluate(() => { document.getAnimations().forEach(a => { try { if (a.timeline && a.timeline !== document.timeline) { a.cancel(); return }   /* scroll-driven fades (hb-away) must not be pushed to their end state: that left every section at 30% opacity */ const t = a.effect && a.effect.getComputedTiming(); if (!(t && t.iterations === Infinity)) a.finish() } catch (e) { } }); window.scrollTo(0, 0) }); await p.waitForTimeout(250);
        if (theme === 'dark') { const op = await p.evaluate(() => !!document.querySelector('.lk-cta')); if (op && !/[?&]open=1/.test(url)) { const u2 = url + (url.includes('?') ? '&' : '?') + 'open=1'; if (!seen.has(u2)) { seen.add(u2); queue.push(u2) } }   // every gated Go screen also compiles in its opened state
          // links found on this screen join the crawl (same site only, no query pages unless seeded)
          const hs = await p.evaluate(() => [...document.querySelectorAll('a[href]')].map(a => a.href));
          for (const h of hs) { try { const x = new URL(h); x.hash = ''; if (x.origin === new URL(base).origin && /(\.html|\/)$/.test(x.pathname) && !x.search && !seen.has(x.toString())) { seen.add(x.toString()); queue.push(x.toString()) } } catch (e) { } }
        }
        await captureSheets(p, url);
        const spec = await p.evaluate(extractInPage, { anim: false });
        fs.writeFileSync(path.join(out, keyOf(url) + '.' + theme + '.json'), JSON.stringify(spec));
        if (theme === 'light') done.push(keyOf(url));
      } catch (e) { bad.push(url + ' ' + String(e.message).slice(0, 80)) } finally { await ctx.close() }
    }
  }
  seeds.forEach(s => seen.add(s));
  // every hub is a one-page app: its category and business-profile screens are routes (#/H4-C06, #/H4-C06-B-1). They are read from the hub's module.json and compiled like any screen.
  // WANO_HUB_ROUTES: "cbr" (default) = home + categories + business profiles + cockpit; "cb" = without the cockpit; "r" = the cockpit screens (-R, -R-n); "all" = everything
  const MODE = process.env.WANO_HUB_ROUTES || 'cbr';
  for (const s of seeds.slice()) { const m = new URL(s).pathname.match(/^\/(hub-[a-z0-9-]+)\/$/); if (!m) continue;
    try { const mod = await (await fetch(base + '/' + m[1] + '/module.json')).json(); const ids = Object.keys(mod.routes || {});
      const ok = id => MODE === 'all' || (MODE === 'k' ? /^H\d+-(001|C\d+)$/.test(id) : MODE === 'r' ? /-R(-\d+)?$/.test(id) : (/^H\d+-(001|C\d+(-B-\d+)?)$/.test(id) || (MODE === 'cbr' && /-R(-\d+)?$/.test(id))));
      ids.filter(ok).forEach(id => { const u = base + '/' + m[1] + '/#/' + id; if (!seen.has(u)) { seen.add(u); queue.push(u) } }) } catch (e) { bad.push(s + ' module.json ' + String(e.message).slice(0, 40)) } }
  let active = 0;
  const workers = Array.from({ length: 4 }, async () => { while (done.length + bad.length < MAX) { const u = queue.shift(); if (!u) { if (!active) return; await new Promise(r => setTimeout(r, 300)); continue } active++; try { await one(u) } finally { active-- } } });
  await Promise.all(workers);
  fs.writeFileSync(path.join(out, 'index.json'), JSON.stringify({ n: done.length, pages: done.sort(), failed: bad }));
  console.log('compiled', done.length, 'failed', bad.length); bad.slice(0, 20).forEach(x => console.log(' ', x)); await b.close();
})();
