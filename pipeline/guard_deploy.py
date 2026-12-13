#!/usr/bin/env python3
"""guard_deploy.py WORKER_NAME -- fail-closed pre-deploy guard. Exit 0 only if deploying WORKER_NAME cannot touch a live domain.
Rules: the name must not be on the denylist; if the Worker already exists it must have NO custom domains and NO zone routes
(a Worker serving wano.africa or any other hostname is never overwritten); if existence or attachments cannot be checked, abort."""
import os, sys, json, urllib.request, urllib.error
name = sys.argv[1]
tok, acct = os.environ.get('CLOUDFLARE_API_TOKEN'), os.environ.get('CLOUDFLARE_ACCOUNT_ID')
DENY = {'launch-timer', 'launch_timer', 'w', 'wano', 'landing', 'wano-landing', 'wano-africa', 'wano_africa', 'countdown'}
if name.lower() in DENY or 'africa' in name.lower() or 'launch' in name.lower():
    sys.exit('GUARD: refusing worker name %r (denylist)' % name)
if not tok or not acct:
    sys.exit('GUARD: credentials missing')
def api(path):
    r = urllib.request.Request('https://api.cloudflare.com/client/v4' + path, headers={'Authorization': 'Bearer ' + tok})
    try:
        raw = urllib.request.urlopen(r, timeout=30).read()
        try: return json.loads(raw), 200
        except Exception: return {}, 200
    except urllib.error.HTTPError as e:
        try: return json.load(e), e.code
        except Exception: return {}, e.code
body, code = api('/accounts/%s/workers/services/%s' % (acct, name))
if code == 404 or (code == 200 and False):
    print('GUARD ok: Worker %r does not exist yet; it will be created fresh, with no domains.' % name); sys.exit(0)
if code in (401, 403):
    sys.exit('GUARD: token cannot read Workers (HTTP %d); aborting' % code)
# exists: it must carry no hostnames
dom, c2 = api('/accounts/%s/workers/domains?service=%s' % (acct, name))
if c2 != 200:
    sys.exit('GUARD: cannot list custom domains (HTTP %d); aborting' % c2)
hosts = [d.get('hostname') for d in dom.get('result', []) if d.get('service') == name]
if hosts:
    sys.exit('GUARD: Worker %r is attached to %s. Refusing to overwrite a live site.' % (name, hosts))
zones, c3 = api('/zones?per_page=50')
routes = []
if c3 == 200:
    for z in zones.get('result', []):
        rr, c4 = api('/zones/%s/workers/routes' % z['id'])
        if c4 != 200:
            sys.exit('GUARD: cannot read routes for zone %s (HTTP %d); aborting' % (z.get('name'), c4))
        routes += [(z['name'], r.get('pattern')) for r in rr.get('result', []) if r.get('script') == name]
else:
    sys.exit('GUARD: cannot list zones (HTTP %d) to check routes; aborting' % c3)
if routes:
    sys.exit('GUARD: Worker %r has zone routes %s. Refusing.' % (name, routes))
print('GUARD ok: Worker %r exists but has no custom domains and no routes (workers.dev only).' % name)
