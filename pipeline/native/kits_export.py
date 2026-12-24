"""Exports every category's roulette cards (the sample cards under each category's banner) as data for the native app.
The web builds them as HTML from helper functions in pipeline/hubs/kits.py; here the same helpers are recorded instead, so the app draws the very same cards natively.
Output: android-native/app/src/main/assets/kits.json  { "H1-C04": [ {"k": "steps", "a": [...]}, ... ] }"""
import json, os, sys, glob, re, inspect
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
sys.path.insert(0, os.path.join(ROOT, 'pipeline', 'hubs'))
import kits, kits2, kitfill, faithkits
LOG = []
names = [n for n, f in vars(kits).items() if inspect.isfunction(f) and f.__module__ == 'kits' and n not in ('kit', 'esc_', '_f')]
def mk(name, f):
    def g(*a):
        r = f(*a); LOG.append({'k': name, 'a': json.loads(json.dumps(a, default=list))}); return r
    return g
for n in names:
    g = mk(n, getattr(kits, n))
    for m in (kits, kits2, kitfill, faithkits): setattr(m, n, g)
_fw = faithkits.fw
faithkits.fw = mk('fw', _fw)
out = {}
for f in sorted(glob.glob(os.path.join(ROOT, 'pipeline', 'hubs', 'h*.hub.json'))):
    h = json.load(open(f, encoding='utf-8')); hid = h['id']
    for i, c in enumerate(h['categories']):
        rid = '%s-C%02d' % (hid, i + 1); del LOG[:]
        try:
            if c['slug'] in kits2.D: kits2.D[c['slug']]()
            elif hid in kitfill.SETS:
                w = kitfill.SETS[hid](); j = (i + 1) % len(w); del LOG[:]; kitfill.SETS[hid]()
                cards = list(LOG); del LOG[:]; LOG.extend([cards[(j + k) % len(cards)] for k in range(3)])
            else: kits.kit(c['slug'], c['name'])
        except Exception as e:
            print('skip', rid, e); continue
        if LOG: out[rid] = list(LOG)
dst = os.path.join(ROOT, 'android-native', 'app', 'src', 'main', 'assets', 'kits.json')
json.dump(out, open(dst, 'w', encoding='utf-8'), separators=(',', ':'), ensure_ascii=False)
from collections import Counter
cnt = Counter(c['k'] for v in out.values() for c in v)
print(len(out), 'categories;', sum(cnt.values()), 'cards'); print(dict(cnt.most_common()))
