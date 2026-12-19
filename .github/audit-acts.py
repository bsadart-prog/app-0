#!/usr/bin/env python3
"""Fetch compiled screens and list every tappable node whose action the app does not handle (the 'dead buttons')."""
import json, re, sys, urllib.request, urllib.parse, collections
SITE = "https://wano-preview.wanoapp.workers.dev"; BASE = "https://pub-8243243eb88b405e888bf03fed715ff9.r2.dev/pages/"
def get(u):
    try: return urllib.request.urlopen(urllib.request.Request(u, headers={"User-Agent": "wano-audit"}), timeout=30).read().decode()
    except Exception as e:
        print("  GET fail", u[-70:], e); return None
def key(url):
    u = urllib.parse.urlparse(url); p = u.path.lstrip("/")
    if not p: return None
    k = p.replace("/", "__")
    if u.query: k += "@" + u.query
    if re.match(r"^/H\d+-", u.fragment): k += "~" + u.fragment[1:]
    return k
hm = get(SITE + "/home/hubmap.js"); a = hm.index("{"); b = hm.find(";window", a)
m = json.loads(hm[a:b if b > a else hm.rindex("}") + 1])
urls = {}
for lab, rel in m.items():
    if isinstance(rel, str): urls[urllib.parse.urljoin(SITE + "/home/", rel)] = lab
print("hubmap entries:", len(urls))
seen_hub = collections.Counter(); sample = []
for u, lab in urls.items():
    mm = re.search(r"hub-([a-z0-9-]+)/", u); h = mm.group(1) if mm else "other"
    if seen_hub[h] < 6: seen_hub[h] += 1; sample.append((u, lab))
def walk(n, out, depth=0):
    a = n.get("a")
    if a:
        out.append(a)
        if a.get("sheet"): walk(a["sheet"], out, depth + 1)
    for c in n.get("ch", []): walk(c, out, depth + 1)
def kind(a):
    i, h = a.get("id"), a.get("h")
    if a.get("sheet"): return "ok:sheet"
    if i and (i.startswith("a:") or i.startswith("x:") or i in ("close", "back", "theme")): return "ok:" + i.split(":")[0]
    if h and (not h.startswith("#") or h.startswith("#/H")) and not h.startswith("javascript"): return "ok:href"
    if h and (h.startswith("tel:") or h.startswith("mailto:")): return "ok:tel"
    if i: return "DEAD:id=" + re.sub(r"\d+", "N", i)[:40]
    return "DEAD:href=" + (h or "none")[:40]
tot = collections.Counter(); dead = collections.defaultdict(collections.Counter); pages = 0
for u, lab in sample:
    k = key(u)
    if not k: continue
    t = get(BASE + urllib.parse.quote(k) + ".dark.json")
    if not t: print("MISSING", lab, u); continue
    pages += 1
    try: j = json.loads(t)
    except Exception: print("BAD JSON", u); continue
    acts = []; walk(j["root"], acts)
    for a in acts:
        kd = kind(a); tot[kd] += 1
        if kd.startswith("DEAD"): dead[kd][(lab, a.get("tx", ""))] += 1
print("pages read:", pages)
for kd, n in tot.most_common(): print(f"{n:6d}  {kd}")
print("\n--- dead actions (page label, button text) ---")
for kd, c in dead.items():
    print(kd, sum(c.values()))
    for (lab, tx), n in c.most_common(12): print("    ", lab, "|", tx[:50], "x", n)

# --- where does the Go chooser sheet ("MOVE ME") live in the compiled screen? ---
def find(n, txt, path, out):
    t = (n.get("tx") or {}); s = t.get("t") if isinstance(t, dict) else None
    here = path + [n]
    if s and txt in s: out.append(here)
    for c in n.get("ch", []): find(c, txt, here, out)
print("\n--- go chooser sheet ancestry ---")
for k in ["go__Go__go-sheet.html@m=boda", "go__Go__go-sheet.html@m=charter-water", "go__Go__go-sheet.html@m=cab", "go__Go__go-sheet.html"]:
    t = get(BASE + urllib.parse.quote(k) + ".dark.json")
    if not t: continue
    j = json.loads(t); out = []; find(j["root"], "MOVE ME", [], out)
    print(k, "found", len(out), "page h", j.get("h"), "vh", j.get("vh"))
    for p in out[:1]:
        for n in p: print("   ", {q: n.get(q) for q in ("x", "y", "w", "h", "fx", "fb", "cl", "hs", "vs", "eid")})
