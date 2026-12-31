#!/usr/bin/env python3
"""Regenerates app/src/main/assets/cat from a LittleCat checkout: extract_cat.py <repo> <assets>"""
import re, sys, pathlib
repo, out = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
src = (repo/'src/renderer/cat.ts').read_text()
const = dict(re.findall(r"^const (EAR_\w+|BODY_D) =\s*'([^']+)'", src, re.M))
tpl = src.split('const TEMPLATE = `',1)[1].split('</svg>`',1)[0]
for k,v in {**const,'EYE_X[0]':'172','EYE_X[1]':'248','EYE_Y':'107','EYE_R':'21'}.items():
    tpl = tpl.replace('${%s}'%k, v)
def group(gid):
    start = tpl.index('<g id="%s"'%gid); depth = 0
    for m in re.finditer(r'<g\b[^>]*?(/?)>|</g>', tpl[start:]):
        if m.group(0) == '</g>': depth -= 1
        elif not m.group(1): depth += 1
        if depth == 0: return tpl[start:start+m.end()]
for gid in ['earLg','earRg','headShape','bodyG','feet','lieG']:
    (out/('cat/%s.svg'%gid)).write_text(group(gid).replace(' style="display:none"','') if gid=='lieG' else group(gid))
face = group('face')
(out/'cat/muzzle.svg').write_text(re.search(r'<ellipse id="muzzle"[^>]*/>', face).group(0))
(out/'cat/nose.svg').write_text(re.search(r'<path d="M204.5[^>]*/>', face).group(0) + group('whisk'))
