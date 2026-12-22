#!/usr/bin/env python3
"""Compare the app's per-ayah word count with Quran Lab's phonetic words.

Usage: python3 scripts/check_quranlab_word_alignment.py <quran-g2p checkout>
Exits 1 if any difference is not the expected opening-letters (muqattaat) split at ayah start.
"""
import json
import re
import sys
from pathlib import Path

g2p = Path(sys.argv[1])
sys.path.insert(0, str(g2p / "src"))
from quran_g2p.phonemize import phonemize
from quran_g2p.textbank import AyahRef
from quran_g2p import tokenlayer_tj3 as tj3

root = Path(__file__).resolve().parents[1]
app = json.loads((root / "app/src/main/assets/quran/word_reference_ayahs.json").read_text(encoding="utf-8"))
rows = app if isinstance(app, list) else app.get("ayahs") or app.get("rows")
words = {(a["surah"], a["ayah"]): len(a["words"]) for a in rows}
data = json.loads((g2p / "data/kfgqpc-hafsData_v18.json").read_text(encoding="utf-8"))

diff = []
for r in data:
    key = (r["sora"], r["aya_no"])
    text = re.sub(r"[\s\u00a0]*[\u0660-\u0669]+\s*$", "", r["aya_text"]).replace("\u00a0", " ").strip()
    result = phonemize(text, "kfgqpc", ref=AyahRef(*key))
    units, _ = tj3.phones_to_tj3_units([[p] for s in result.segments for p in s.phones])
    n = units.count("|") + 1
    if n != words[key]:
        diff.append((key, words[key], n))

for key, mine, theirs in diff:
    print(f"{key[0]}:{key[1]} app={mine} quranlab={theirs}")
print(f"ayat={len(data)} differing={len(diff)}")
ok = len(diff) == 27 and all(t > m and k[1] in (1, 2) for k, m, t in diff)
sys.exit(0 if ok else 1)
