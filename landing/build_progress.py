"""Generate landing/progress.html from PROGRESS.json. Run: python3 landing/build_progress.py"""
import html, json, os
here = os.path.dirname(os.path.abspath(__file__))
d = json.load(open(os.path.join(here, "PROGRESS.json")))
LABEL = {"done": "Done", "next": "Next", "todo": "To do", "blocked": "Blocked"}
e = html.escape
def track(t):
    n = len(t["items"]); done = sum(1 for i in t["items"] if i[1] == "done")
    rows = "".join(
        f'<li class="s-{i[1]}"><span class="pill">{LABEL[i[1]]}</span><span class="txt">{e(i[0])}'
        + (f'<em>{e(i[2])}</em>' if len(i) > 2 else "") + "</span></li>" for i in t["items"])
    return (f'<section><div class="head"><h2>{e(t["name"])}</h2><span class="count">{done} of {n} done</span></div>'
            f'<div class="bar" role="img" aria-label="{done} of {n} done"><i style="width:{100*done//n}%"></i></div>'
            f'<p class="note">{e(t["note"])}</p><ul>{rows}</ul></section>')
page = f'''<title>{e(d["title"])}</title>
<meta name="claude:viewport-fit-sides" content="cover">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Figtree:wght@400;600;800&display=swap">
<style>
/* layout: one narrow column, a section per track, status pill leads each row */
:root{{--bg:#f3f4f1;--fg:#1d2420;--mute:#5b655f;--line:#d6dad3;--card:#fbfbf9;--accent:#0b6b4f;
--done:#0b6b4f;--next:#a35a00;--todo:#5b655f;--blocked:#a33a2a;--track:#dfe3dc;
--sans:"Figtree",system-ui,-apple-system,"Segoe UI",sans-serif;--mono:"Figtree",system-ui,sans-serif}}
@media (prefers-color-scheme:dark){{:root:not([data-theme="light"]){{--bg:#121714;--fg:#e6ebe6;--mute:#9aa59d;--line:#2a332d;--card:#1a211d;--accent:#4cc79b;--done:#4cc79b;--next:#e0a44a;--todo:#9aa59d;--blocked:#ec8b7a;--track:#27302a;color-scheme:dark}}}}
:root[data-theme="dark"]{{--bg:#121714;--fg:#e6ebe6;--mute:#9aa59d;--line:#2a332d;--card:#1a211d;--accent:#4cc79b;--done:#4cc79b;--next:#e0a44a;--todo:#9aa59d;--blocked:#ec8b7a;--track:#27302a;color-scheme:dark}}
body{{background:var(--bg);color:var(--fg);font:15px/1.5 var(--sans);padding-block:28px;padding-left:max(16px,env(safe-area-inset-left,0px));padding-right:max(16px,env(safe-area-inset-right,0px))}}
main{{max-width:760px;margin:0 auto;display:grid;gap:28px}}
h1{{font-size:clamp(26px,5vw,36px);font-weight:700;letter-spacing:-.02em;margin:0;text-wrap:balance}}
.meta{{font:500 12px var(--mono);color:var(--mute);letter-spacing:.04em;text-transform:uppercase}}
.rule{{margin:6px 0 0;color:var(--mute)}}
section{{background:var(--card);border:1px solid var(--line);border-radius:10px;padding:18px;min-width:0}}
.head{{display:flex;justify-content:space-between;align-items:baseline;gap:12px;flex-wrap:wrap}}
h2{{margin:0;font-size:18px;font-weight:700}}
.count{{font:500 12px var(--mono);color:var(--mute)}}
.bar{{height:6px;background:var(--track);border-radius:3px;margin:10px 0 12px;overflow:hidden}}
.bar i{{display:block;height:100%;background:var(--accent)}}
.note{{margin:0 0 12px;color:var(--mute);max-width:65ch}}
ul{{list-style:none;margin:0;padding:0;display:grid}}
li{{display:grid;grid-template-columns:5.2rem 1fr;gap:10px;padding:8px 0;border-top:1px solid var(--line);align-items:baseline}}
.pill{{font:500 11px var(--mono);letter-spacing:.05em;text-transform:uppercase}}
.s-done .pill{{color:var(--done)}}.s-next .pill{{color:var(--next)}}.s-todo .pill{{color:var(--todo)}}.s-blocked .pill{{color:var(--blocked)}}
.s-done .txt{{color:var(--mute)}}
.txt{{min-width:0;overflow-wrap:anywhere}}
em{{display:block;font-style:normal;font-size:13px;color:var(--mute)}}
</style>
<main>
<header><div class="meta">Updated {e(d["updated"])}</div><h1>{e(d["title"])}</h1><p class="rule">{e(d["rule"])}</p></header>
{"".join(track(t) for t in d["tracks"])}
</main>
'''
open(os.path.join(here, "progress.html"), "w").write(page)
print("wrote progress.html", len(page), "bytes")
