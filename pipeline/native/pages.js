/* Compiles WANO screens for the native app: crawls the live site from the seeds, runs each screen through the same DOM->spec compiler as the landing, dark and light, and writes
   one JSON per screen and theme. Key = path with "/" as "__" (+ "@query"). Usage: node pages.js <siteBase> <outDir> <seedsFile> [maxPages] [width] */
const fs = require('fs'), path = require('path'); const { chromium } = require('playwright'); const { extractInPage } = require('./dom2spec.js');
const [base, out, seedsFile, maxArg, wArg] = process.argv.slice(2); const MAX = +(maxArg || 400), W = +(wArg || 412);
const keyOf = u => { const x = new URL(u); return x.pathname.replace(/^\//, '').replace(/\//g, '__') + (x.search ? '@' + x.search.slice(1) : '') + (/^#\/H\d+-/.test(x.hash) ? '~' + x.hash.slice(2) : '') };
const seeds = fs.readFileSync(seedsFile, 'utf8').split('\n').map(s => s.trim()).filter(s => s && !s.startsWith('#')).map(s => new URL(s, base + '/').toString());
fs.mkdirSync(out, { recursive: true });
(async () => {
  const b = await chromium.launch(); const seen = new Set(), queue = seeds.slice(), done = [], bad = [];
  async function one(url) {
    for (const theme of ['dark', 'light']) {
      const ctx = await b.newContext({ viewport: { width: W, height: 900 }, colorScheme: theme }); const p = await ctx.newPage();
      try {
        await p.route('**/v1/**', r => /\/v1\/businesses/.test(r.request().url()) ? r.continue() : r.abort());   // real listings are read at compile time; everything else stays out
        await p.addInitScript(t => { try { localStorage.setItem('wano-theme', t) } catch (e) { } }, theme);
        await p.goto(url, { waitUntil: 'load', timeout: 25000 }); await p.waitForTimeout(1500);
        const H = await p.evaluate(() => document.documentElement.scrollHeight); for (let y = 0; y < H; y += 600) { await p.evaluate(y => window.scrollTo(0, y), y); await p.waitForTimeout(60) }
        await p.evaluate(() => { document.getAnimations().forEach(a => { try { const t = a.effect && a.effect.getComputedTiming(); if (!(t && t.iterations === Infinity)) a.finish() } catch (e) { } }); window.scrollTo(0, 0) }); await p.waitForTimeout(250);
        if (theme === 'dark') { // links found on this screen join the crawl (same site only, no query pages unless seeded)
          const hs = await p.evaluate(() => [...document.querySelectorAll('a[href]')].map(a => a.href));
          for (const h of hs) { try { const x = new URL(h); x.hash = ''; if (x.origin === new URL(base).origin && /(\.html|\/)$/.test(x.pathname) && !x.search && !seen.has(x.toString())) { seen.add(x.toString()); queue.push(x.toString()) } } catch (e) { } }
        }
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
      const ok = id => MODE === 'all' || (MODE === 'r' ? /-R(-\d+)?$/.test(id) : (/^H\d+-(001|C\d+(-B-\d+)?)$/.test(id) || (MODE === 'cbr' && /-R(-\d+)?$/.test(id))));
      ids.filter(ok).forEach(id => { const u = base + '/' + m[1] + '/#/' + id; if (!seen.has(u)) { seen.add(u); queue.push(u) } }) } catch (e) { bad.push(s + ' module.json ' + String(e.message).slice(0, 40)) } }
  let active = 0;
  const workers = Array.from({ length: 4 }, async () => { while (done.length + bad.length < MAX) { const u = queue.shift(); if (!u) { if (!active) return; await new Promise(r => setTimeout(r, 300)); continue } active++; try { await one(u) } finally { active-- } } });
  await Promise.all(workers);
  fs.writeFileSync(path.join(out, 'index.json'), JSON.stringify({ n: done.length, pages: done.sort(), failed: bad }));
  console.log('compiled', done.length, 'failed', bad.length); bad.slice(0, 20).forEach(x => console.log(' ', x)); await b.close();
})();
