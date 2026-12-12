/* wano-update.js: inside the installed Android app only. On start it tells the updater the page loaded fine (so a broken update rolls itself back), then, on Wi-Fi, asks the server whether a newer site bundle exists, downloads it in the background and tells the app to use it at its NEXT start (never in the middle of what the person is doing). Does nothing in a browser. */
(function (W) {
  var C = W.Capacitor; if (!C || !C.isNativePlatform || !C.isNativePlatform()) return;
  var U = C.Plugins && C.Plugins.CapacitorUpdater; if (!U || W.__wanoUpd) return; W.__wanoUpd = 1;
  var M = 'https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/wano-bundle.json';
  try { U.notifyAppReady() } catch (e) { }
  var cn = W.navigator && W.navigator.connection; if (cn && (cn.type === 'cellular' || cn.saveData)) return;   // ~35 MB: never on mobile data
  setTimeout(function () {
    fetch(M + '?t=' + Date.now(), { cache: 'no-store' }).then(function (r) { return r.json() }).then(function (m) {
      if (!m || !m.version || !m.url) return;
      return U.current().then(function (c) {
        var have = c && c.bundle && c.bundle.version; if (have === m.version) return;
        var tried = ''; try { tried = localStorage.getItem('wano.ota.tried') || '' } catch (e) { } if (tried === m.version) return;
        try { localStorage.setItem('wano.ota.tried', m.version) } catch (e) { }
        return U.download({ url: m.url, version: m.version }).then(function (b) { return U.next({ id: b.id }) });
      });
    }).catch(function () { });
  }, 8000);
})(window);
