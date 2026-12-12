/* Self-hosted app download prompt (zero-cost until the Play Store). Shown on Android browsers only, never inside the app. */
(function () {
  try {
    var R2 = 'https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/';
    var inApp = (window.Capacitor && Capacitor.isNativePlatform && Capacitor.isNativePlatform()) || location.hostname === 'localhost' || /; wv\)/.test(navigator.userAgent);
    if (inApp || !/Android/i.test(navigator.userAgent)) return;
    if (window.matchMedia && matchMedia('(display-mode: standalone)').matches) return;
    try { var t = +localStorage.getItem('wano_getapp_off') || 0; if (Date.now() < t) return; } catch (e) {}
    var css = document.createElement('style');
    css.textContent = '#wgetapp{position:fixed;left:10px;right:10px;top:10px;z-index:2147483000;background:#0c1117;color:#fff;border:1px solid #2ee59d55;border-radius:16px;padding:12px 14px;font:600 14px Figtree,system-ui,sans-serif;box-shadow:0 8px 30px #0008;animation:wga .5s cubic-bezier(.2,1.2,.4,1)}'
      + '#wgetapp small{display:block;font-weight:400;color:#9ab;margin-top:2px;font-size:12px}#wgetapp .r{display:flex;gap:10px;align-items:center}#wgetapp img{width:44px;height:44px;border-radius:11px}'
      + '#wgetapp a.b{background:#2ee59d;color:#04110b;text-decoration:none;font-weight:800;border-radius:12px;padding:10px 14px;white-space:nowrap}#wgetapp button{background:none;border:0;color:#9ab;font-size:20px;padding:4px 6px}'
      + '#wgetapp .h{display:none;margin-top:8px;font-weight:400;font-size:12px;color:#cde;line-height:1.45}@keyframes wga{from{transform:translateY(-120%);opacity:0}}';
    document.head.appendChild(css);
    var d = document.createElement('div'); d.id = 'wgetapp';
    d.innerHTML = '<div class="r"><img src="' + R2 + 'wano-icon.png" onerror="this.remove()" alt=""><div style="flex:1">Get the WANO app<small id="wgv">Faster, works with weak data</small></div><a class="b" id="wgd" href="' + R2 + 'wano.apk" download>Install</a><button aria-label="Close" id="wgx">×</button></div>'
      + '<div class="h" id="wgh">After it downloads, open it. If Android asks, allow installs from this browser once (Settings → Install unknown apps). WANO is signed by CnB; updates arrive inside the app.</div>';
    function mount() { document.body.appendChild(d); }
    if (document.body) mount(); else addEventListener('DOMContentLoaded', mount);
    d.addEventListener('click', function (e) {
      if (e.target.id === 'wgx') { try { localStorage.setItem('wano_getapp_off', String(Date.now() + 7 * 864e5)); } catch (x) {} d.remove(); }
      if (e.target.id === 'wgd') document.getElementById('wgh').style.display = 'block';
    });
    fetch(R2 + 'wano-apk.json', { cache: 'no-store' }).then(function (r) { return r.json(); }).then(function (j) {
      document.getElementById('wgv').textContent = 'Version ' + j.versionName + ' · ' + Math.round(j.bytes / 1048576) + ' MB';
    }).catch(function () {});
  } catch (e) {}
})();
