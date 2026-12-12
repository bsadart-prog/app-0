/* WANO Rent: a business owner pays the daily rent for their business. Every figure (the rate for the owner's tier, the longest stretch, what is already paid) comes from the server;
   this sheet only chooses days and a mobile-money number, then shows what happened. WanoRent.open({id,name}) */
(function (W, D) {
  if (W.WanoRent) return;
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c] }) }
  function ugx(n) { return 'UGX ' + String(Math.round(n)).replace(/\B(?=(\d{3})+(?!\d))/g, ',') }
  function api(m, p, b) { return W.WanoAccount.api(m, p, b) }
  var ERR = { rent_not_set: 'WANO has not set the rent for your business tier yet. Nothing is due until it is.', payment_pending: 'A payment is already on its way. Wait for it to finish.', bad_phone: 'Type a mobile-money number like 0772123456.', bad_days: 'Pick a number of days within the limit.', rate_limited: 'Too many tries. Wait a little and try again.', forbidden: 'Only the owner of this business can pay its rent.', not_found: 'This business is not on WANO yet. Register it first.', sign_in: 'Sign in first.' };
  function css() {
    if (D.getElementById('wrnCss')) return; var s = D.createElement('style'); s.id = 'wrnCss';
    s.textContent = '.wrn{position:fixed;inset:0;z-index:410;display:flex;align-items:flex-end;justify-content:center;background:rgba(3,7,5,.6);font-family:Figtree,system-ui,sans-serif;color:var(--ink,#eef7f4)}' +
      '.wrn-p{position:relative;width:100%;max-width:430px;max-height:92vh;overflow:auto;border-radius:30px 30px 0 0;padding:22px 18px calc(26px + env(safe-area-inset-bottom,0px));background:var(--bg-mid,#0b1712);box-shadow:0 -20px 60px -20px rgba(0,0,0,.7)}' +
      '.wrn h3{margin:0 44px 4px 0;font-size:21px;font-weight:600}.wrn p{margin:0 0 14px;font-size:14px;line-height:1.5;opacity:.8}.wrn h4{margin:16px 0 8px;font-size:12.5px;font-weight:600;letter-spacing:.05em;text-transform:uppercase;opacity:.7}' +
      '.wrn-x{position:absolute;right:14px;top:14px;width:36px;height:36px;border:0;border-radius:50%;font:inherit;font-size:20px;color:inherit;cursor:pointer;background:rgba(60,220,190,.2)}' +
      '.wrn-ch{display:flex;flex-wrap:wrap;gap:8px}.wrn-ch button{border:0;border-radius:99px;padding:11px 16px;font:inherit;font-size:14.5px;font-weight:600;color:inherit;cursor:pointer;background:rgba(60,220,190,.12)}.wrn-ch button.on{background:#2dd6c1;color:#06110d}' +
      '.wrn input{display:block;width:100%;box-sizing:border-box;margin:0 0 10px;min-height:48px;padding:12px 14px;border:0;border-radius:16px;font:inherit;font-size:16px;color:inherit;background:rgba(60,220,190,.12)}' +
      '.wrn-tot{display:flex;justify-content:space-between;align-items:baseline;margin:14px 0 4px;font-size:14px}.wrn-tot b{font-size:24px;font-weight:600}.wrn-ln{display:flex;justify-content:space-between;font-size:13px;opacity:.75;margin:3px 0}' +
      '.wrn-go{display:block;width:100%;min-height:52px;margin-top:12px;border:0;border-radius:99px;font:inherit;font-size:15.5px;font-weight:600;color:#06110d;cursor:pointer;background:linear-gradient(180deg,#34e0cb,#1fb8a5)}.wrn-go[disabled]{opacity:.5}' +
      '.wrn-st{min-height:20px;font-size:13.5px;margin:10px 0 0}.wrn-st.bad{color:#ff8a78}.wrn-ok{padding:14px 16px;border-radius:18px;background:rgba(60,220,190,.14);font-size:14.5px;margin:0 0 12px}';
    D.head.appendChild(s);
  }
  W.WanoRent = {
    open: function (o) {
      css(); var el = D.createElement('div'); el.className = 'wrn'; el.setAttribute('role', 'dialog'); el.setAttribute('aria-label', 'Pay business rent');
      var id = String((o && o.id) || '').replace(/[^\w-]/g, '').slice(0, 64), days = 7, timer = 0, S = null, busy = false;
      function close() { clearInterval(timer); el.remove() } el.addEventListener('click', function (e) { if (e.target === el || e.target.closest('.wrn-x')) close() });
      function dateOf(t) { var d = new Date(t + 3 * 36e5); return d.toISOString().slice(0, 10) }
      function draw(msg, bad) {
        if (!S) { el.innerHTML = '<div class="wrn-p"><button class="wrn-x" aria-label="Close">×</button><h3>Business rent</h3><p>' + esc(msg || 'Loading...') + '</p></div>'; return }
        var phone = (el.querySelector('#wrnP') || {}).value || '', total = (S.rentPerDay || 0) * days, opts = [7, 14, 30, 60, 90].filter(function (n) { return n <= S.maxDays });
        if (opts.indexOf(days) < 0) days = opts[0] || 1;
        el.innerHTML = '<div class="wrn-p"><button class="wrn-x" aria-label="Close">×</button><h3>' + esc((o && o.name) || 'Business') + ' rent</h3><p>Pay for the days ahead from your phone. Rent keeps your business listed and visible.</p>' +
          (S.paidUntil > Date.now() ? '<div class="wrn-ok">Paid until <b>' + dateOf(S.paidUntil) + '</b>.</div>' : '') +
          (S.pending ? '<div class="wrn-ok">A payment is in progress. Approve it on your phone.</div>' :
            S.set ? '<h4>How many days</h4><div class="wrn-ch">' + opts.map(function (n) { return '<button type="button" data-d="' + n + '" class="' + (n === days ? 'on' : '') + '">' + n + '</button>' }).join('') + '</div>' +
              '<h4>Mobile-money number</h4><input id="wrnP" inputmode="tel" placeholder="0772123456" value="' + esc(phone) + '" autocomplete="tel">' +
              '<div class="wrn-ln"><span>Your tier</span><span>' + esc(S.tier) + '</span></div><div class="wrn-ln"><span>Rent per day</span><span>' + ugx(S.rentPerDay) + '</span></div>' +
              '<div class="wrn-tot"><span>Total for ' + days + ' days</span><b>' + ugx(total) + '</b></div><button class="wrn-go" type="button" id="wrnGo"' + (busy ? ' disabled' : '') + '>' + (busy ? 'Waiting for approval...' : 'Pay ' + ugx(total)) + '</button>'
            : '<div class="wrn-ok">WANO has not set the rent for your tier (' + esc(S.tier) + ') yet. Nothing is due until it is.</div>') +
          '<div class="wrn-st' + (bad ? ' bad' : '') + '" id="wrnSt">' + esc(msg || '') + '</div></div>';
        Array.prototype.forEach.call(el.querySelectorAll('[data-d]'), function (b) { b.onclick = function () { days = +b.getAttribute('data-d'); draw() } });
        var go = el.querySelector('#wrnGo'); if (go) go.onclick = pay;
      }
      function load(msg, bad) { return api('GET', '/v1/biz/' + id + '/rent').then(function (r) { if (r && r.ok) { S = r.data; if (S.pending && !timer) timer = setInterval(function () { load() }, 4000); if (!S.pending && timer) { clearInterval(timer); timer = 0 } draw(msg, bad) } else draw(ERR[(r && r.data && r.data.error) || (r && r.status === 401 ? 'sign_in' : '')] || 'Could not load your rent. Try again.', true) }) }
      function pay() {
        var ph = (el.querySelector('#wrnP') || {}).value || ''; busy = true; draw('Sending the request to your phone...');
        api('POST', '/v1/biz/' + id + '/rent', { days: days, phone: ph.replace(/[\s-]/g, '') }).then(function (r) { busy = false; if (r && r.ok) { S = r.data; draw(S.pending ? 'Approve the payment on your phone.' : 'Paid. Thank you.'); if (S.pending && !timer) timer = setInterval(function () { load() }, 4000) } else draw(ERR[(r && r.data && r.data.error) || ''] || 'The payment did not go through. Nothing was taken.', true) });
      }
      D.body.appendChild(el); draw(); load();
    }
  };
})(window, document);
