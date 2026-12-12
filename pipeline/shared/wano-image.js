/* WanoImage: one place that prepares a photo on the phone before it is uploaded. Used by the admin now and by owner upload later.
   It re-draws the picture (so the location and camera details hidden in a phone photo are dropped), shrinks it, saves it as WebP
   (JPEG only on a phone that cannot make WebP), and also makes a small thumbnail so cards and strips do not download the big one.
   Honest note: WebP at this quality looks the same to the eye but is not bit-for-bit lossless. */
(function (W, D) {
  'use strict';
  function enc(im, side, q, cap, floor) {
    var out, k, c;
    for (;;) {
      k = Math.min(1, side / Math.max(im.width, im.height)); c = D.createElement('canvas'); c.width = Math.max(1, Math.round(im.width * k)); c.height = Math.max(1, Math.round(im.height * k));
      c.getContext('2d').drawImage(im, 0, 0, c.width, c.height);
      var url = c.toDataURL('image/webp', q); if (url.indexOf('data:image/webp') !== 0) url = c.toDataURL('image/jpeg', q);
      out = { mime: url.slice(5, url.indexOf(';')), data: url.slice(url.indexOf(',') + 1) };
      if (out.data.length * .75 <= cap || side <= floor) return out;
      side = Math.round(side * .82); q = Math.max(.58, q - .05);
    }
  }
  function load(file) {
    return new Promise(function (ok, no) {
      var u = URL.createObjectURL(file), im = new Image();
      im.onload = function () { URL.revokeObjectURL(u); ok(im) };
      im.onerror = function () { URL.revokeObjectURL(u); no('type') };
      im.src = u;
    });
  }
  function prepare(file) {
    return load(file).then(function (im) { return { full: enc(im, 1080, .8, 170 * 1024, 480), thumb: enc(im, 360, .78, 40 * 1024, 160) } });
  }
  /* a document (licence, ID, logbook): bigger so the small print stays readable; a PDF goes up as it is if it is small enough */
  function prepareDoc(file) {
    if (file.type === 'application/pdf') return new Promise(function (ok, no) {
      if (file.size > 800 * 1024) return no('big');
      var r = new FileReader(); r.onload = function () { var u = String(r.result); ok({ mime: 'application/pdf', data: u.slice(u.indexOf(',') + 1) }) }; r.onerror = function () { no('type') }; r.readAsDataURL(file);
    });
    return load(file).then(function (im) { return enc(im, 1800, .86, 800 * 1024, 900) });
  }
  function pickMany(onp, max) {   // choose several photos in one go; each is compressed one after the other, onp(index, total, fraction)
    return new Promise(function (res, rej) {
      var f = D.createElement('input'); f.type = 'file'; f.accept = 'image/*'; f.multiple = true;
      f.onchange = function () { var files = [].slice.call(f.files || [], 0, max || 30); if (!files.length) return rej('none'); var out = [], i = 0;
        (function next() { if (i >= files.length) return res(out); var n = i; if (onp) onp(n, files.length, 0); prepare(files[n]).then(function (o) { out.push(o); i++; if (onp) onp(n, files.length, 1); next() }, function () { i++; next() }) })() };
      f.click()
    })
  }
  function pick(onp) {
    return new Promise(function (res, rej) {
      var f = D.createElement('input'); f.type = 'file'; f.accept = 'image/*';
      f.onchange = function () { var file = f.files && f.files[0]; if (!file) return rej('none'); if (onp) onp(.2); prepare(file).then(function (o) { if (onp) onp(1); res(o) }, rej) };
      f.click();
    });
  }
  /* the small copy of an uploaded picture lives next to it: m:M-ABC... -> /v1/media/M-ABC...T */
  function thumbUrl(ref, base) { return /^m:M-\w+$/.test(ref) ? base + '/v1/media/' + ref.slice(2) + 'T' : null }
  W.WanoImage = { pick: pick, pickMany: pickMany, prepare: prepare, prepareDoc: prepareDoc, thumbUrl: thumbUrl };
})(window, document);
