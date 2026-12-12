/* WANO live favicon: draws the pin with a breathing dot and ground ripples onto a canvas
   and swaps it into the tab icon about 10 times a second.
   Load it with a script tag that points at /favicon-live.js and has the defer attribute.
   Chrome, Edge and Firefox update the tab icon live. Safari and phone browsers mostly keep a still icon. */
(function () {
  var S = 64, c = document.createElement("canvas");
  c.width = c.height = S;
  var x = c.getContext("2d");
  if (!x || !document.head) return;
  var BG = "#0B1F18", CO = "#F27D6B", u = S / 100, PERIOD = 2.6;
  var reduce = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  function roundRect(x0, y0, w, h, r) {
    x.beginPath(); x.moveTo(x0 + r, y0);
    x.arcTo(x0 + w, y0, x0 + w, y0 + h, r); x.arcTo(x0 + w, y0 + h, x0, y0 + h, r);
    x.arcTo(x0, y0 + h, x0, y0, r); x.arcTo(x0, y0, x0 + w, y0, r); x.closePath();
  }

  function frame(t) {
    var cy = 41, R = 22, D = 34;
    var tx = R * Math.sqrt(D * D - R * R) / D, ty = R * R / D, a0 = Math.atan2(ty, tx);
    x.clearRect(0, 0, S, S);
    x.fillStyle = BG; roundRect(0, 0, S, S, S * 0.22); x.fill();

    [0, 0.5].forEach(function (off) {
      var p = ((t / PERIOD) + off) % 1, sc = 0.12 + 0.88 * p;
      x.globalAlpha = 0.9 * (1 - p); x.strokeStyle = CO; x.lineWidth = 2.4 * u;
      x.beginPath(); x.ellipse(50 * u, (cy + D + 2) * u, 26 * sc * u, 7.5 * sc * u, 0, 0, Math.PI * 2); x.stroke();
    });
    x.globalAlpha = 1;

    x.strokeStyle = CO; x.lineWidth = 7 * u; x.lineJoin = "round";
    x.beginPath();
    x.moveTo(50 * u, (cy + D) * u);
    x.lineTo((50 + tx) * u, (cy + ty) * u);
    x.arc(50 * u, cy * u, R * u, a0, -Math.PI - a0, true);
    x.lineTo((50 - tx) * u, (cy + ty) * u);
    x.closePath(); x.stroke();

    var b = 1 + 0.3 * (0.5 - 0.5 * Math.cos((t / PERIOD) * 2 * Math.PI));
    x.fillStyle = CO; x.beginPath(); x.arc(50 * u, cy * u, 6.5 * u * b, 0, Math.PI * 2); x.fill();
  }

  function apply() {
    var old = document.getElementById("live-favicon");
    if (old && old.parentNode) old.parentNode.removeChild(old);
    var l = document.createElement("link");
    l.id = "live-favicon"; l.rel = "icon"; l.type = "image/png"; l.href = c.toDataURL("image/png");
    document.head.appendChild(l);
  }

  /* drop the static icon links so the live one wins */
  var olds = document.querySelectorAll('link[rel~="icon"]');
  for (var i = 0; i < olds.length; i++) olds[i].parentNode.removeChild(olds[i]);

  if (reduce) { frame(1.1); apply(); return; }
  var t0 = Date.now();
  frame(0); apply();
  setInterval(function () { frame((Date.now() - t0) / 1000); apply(); }, 100);
})();
