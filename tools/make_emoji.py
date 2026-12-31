#!/usr/bin/env python3
"""emoji.txt from unicode-emoji-json (MIT): make_emoji.py <data-by-group.json> <out>"""
import json, sys
data = json.load(open(sys.argv[1], encoding='utf-8'))
groups = data if isinstance(data, list) else [{'name': k, 'emojis': v} for k, v in data.items()]
with open(sys.argv[2], 'w', encoding='utf-8') as out:
    for i, g in enumerate(groups):
        for e in g['emojis']:
            out.write(f"{i}\t{e['emoji']}\t{1 if e.get('skin_tone_support') else 0}\n")
    print([g['name'] for g in groups])
