# Dayflow verse of the day

`journal/verses.json` is built from `refs.txt` (one reference per entry, separated by `;`).

Text comes from two public-domain sources, downloaded as data only:

- World English Bible: npm package `world-english-bible`
- King James Version (1769): npm package `kjv`

To rebuild after editing `refs.txt`:

```sh
mkdir -p /tmp/bible && cd /tmp/bible && npm pack world-english-bible kjv
for f in *.tgz; do mkdir -p "${f%.tgz}" && tar -xzf "$f" -C "${f%.tgz}"; done
python3 -I path/to/tools/verses/build.py path/to/tools/verses/refs.txt \
  /tmp/bible/world-english-bible-1.0.1/package/json /tmp/bible/kjv-1.0.0/package/json/verses-1769.json \
  path/to/journal/verses.json
```

The script stops if any reference is missing from either translation. Then bump `VERSION` in `journal/sw.js` so phones fetch the new file.
