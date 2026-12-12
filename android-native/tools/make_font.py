"""Turns the Figtree web font already in the repo (landing/home/fonts.css, woff2) into a .ttf the Android app can use. Run in CI (needs fonttools + brotli)."""
import re, base64, io, os, sys
from fontTools.ttLib import TTFont
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
s = open(os.path.join(root, 'landing/home/fonts.css')).read()
b = re.search(r'base64,([A-Za-z0-9+/=]+)', s).group(1)
f = TTFont(io.BytesIO(base64.b64decode(b))); f.flavor = None
out = os.path.join(root, 'android-native/app/src/main/res/font'); os.makedirs(out, exist_ok=True)
f.save(os.path.join(out, 'figtree.ttf'))
# one static file per weight: the app never depends on variable-font support, so every weight renders as drawn on the web
from fontTools.varLib import instancer
for w in (300, 400, 500, 600, 700, 800, 900):
    g = instancer.instantiateVariableFont(TTFont(os.path.join(out, 'figtree.ttf')), {'wght': w}, inplace=False)
    g.save(os.path.join(out, 'figtree_w%d.ttf' % w))
os.remove(os.path.join(out, 'figtree.ttf'))
print('figtree.ttf axes', [(a.axisTag, a.minValue, a.maxValue) for a in f['fvar'].axes])
