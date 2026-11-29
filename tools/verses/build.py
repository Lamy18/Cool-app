import json, re, sys, random
refs_path, web_dir, kjv_path, out = sys.argv[1:5]
refs = [r.strip() for r in open(refs_path).read().replace('\n', ' ').split(';') if r.strip()]
assert len(refs) == len(set(refs)), [r for r in refs if refs.count(r) > 1]
kjv = json.load(open(kjv_path))
web_cache = {}
def web_book(book):
    f = book.lower().replace(' ', '')
    if f not in web_cache:
        verses = {}
        for it in json.load(open(f'{web_dir}/{f}.json')):
            if 'verseNumber' in it and 'value' in it:
                k = (it['chapterNumber'], it['verseNumber'])
                verses[k] = verses.get(k, '') + it['value']
        web_cache[f] = verses
    return web_cache[f]
def clean(s):
    s = re.sub(r'[\[\]]', '', s)          # KJV marks supplied words with brackets
    s = s.replace('#', '')                # KJV paragraph marks
    return re.sub(r'\s+', ' ', s).strip()
KJV_BOOK = {'Song of Solomon': "Solomon's Song"}
res, bad = [], []
for r in refs:
    m = re.match(r'^(.+) (\d+):(\d+)(?:-(\d+))?$', r)
    book, ch, v1, v2 = m.group(1), int(m.group(2)), int(m.group(3)), int(m.group(4) or m.group(3))
    w, k = [], []
    for v in range(v1, v2 + 1):
        wt = web_book(book).get((ch, v)); kt = kjv.get(f'{KJV_BOOK.get(book, book)} {ch}:{v}')
        if not wt or not kt: bad.append(f'{r} (v{v}: web={bool(wt)} kjv={bool(kt)})'); break
        w.append(clean(wt)); k.append(clean(kt))
    else:
        name = 'Psalm' if book == 'Psalms' else book
        if book in ('3 John', 'Jude'): ref = f'{name} {v1}' + (f'–{v2}' if v2 != v1 else '')
        else: ref = f'{name} {ch}:{v1}' + (f'–{v2}' if v2 != v1 else '')
        def balance(t):
            # a verse can open a quotation that closes in a later verse (or the reverse): close it so it reads cleanly alone
            o, c = t.count('“'), t.count('”')
            if o > c: t = t + '”' * (o - c)
            elif c > o: t = '“' * (c - o) + t
            return t
        res.append({'ref': ref, 'web': balance(' '.join(w)), 'kjv': ' '.join(k)})
print('refs', len(refs), 'ok', len(res), 'bad', bad)
if bad: sys.exit(1)
random.Random(2026).shuffle(res)              # mix books so consecutive days differ
json.dump(res, open(out, 'w'), ensure_ascii=False, separators=(',', ':'))
lens = sorted(len(x['web']) for x in res); print('longest', lens[-3:], 'median', lens[len(lens)//2])
