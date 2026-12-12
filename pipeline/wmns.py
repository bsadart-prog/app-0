"""wmns.py -- namespace the brand-kit wordmark's embedded CSS (classes rp/dr/bd, keyframes rip/dr/br) so inlining it can never collide
with a host page's own classes (Go screens use .dr for drawers)."""
import re
def ns(svg):
    for a, b in (('rp', 'wmrp'), ('dr', 'wmdr'), ('bd', 'wmbd')):
        svg = re.sub(r'\.%s(?![\w-])' % a, '.' + b, svg)
        svg = re.sub(r'class="%s(?=[ "])' % a, 'class="' + b, svg)
    svg = svg.replace('animation:rip ', 'animation:wmrip ').replace('@keyframes rip{', '@keyframes wmrip{')
    svg = svg.replace('animation:dr ', 'animation:wmdr ').replace('@keyframes dr{', '@keyframes wmdr{')
    svg = svg.replace('animation:br ', 'animation:wmbr ').replace('@keyframes br{', '@keyframes wmbr{')
    return svg
