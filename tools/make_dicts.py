#!/usr/bin/env python3
"""Word lists from wordfreq (CC BY-SA 4.0 data): make_dicts.py <assets>"""
import sys, re
from wordfreq import top_n_list, zipf_frequency
def build(lang, lst, pat, n):
    seen = []
    for w in top_n_list(lang, n*2, wordlist=lst):
        if re.fullmatch(pat, w): seen.append((w, int(zipf_frequency(w, lang, wordlist=lst)*100)))
        if len(seen) >= n: break
    open(f'{sys.argv[1]}/dict/{lang}.txt','w').write(''.join(f'{w}\t{f}\n' for w,f in seen))
    print(lang, len(seen))
build('en','large',r"[a-z]+(?:'[a-z]+)?",50000)
build('fa','small',r"[\u0621-\u063a\u0641-\u064a\u067e\u0686\u0698\u06a9\u06af\u06cc\u200c]{2,}|[\u0648\u0628]",40000)
