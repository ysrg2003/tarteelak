#!/usr/bin/env python3
"""Download Quran Lab's engine vectors into a directory and verify their checksums."""
import hashlib, json, sys, urllib.request
from pathlib import Path

def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "tarteelak-ci"})
    return urllib.request.urlopen(req, timeout=120).read()

out = Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
index = json.loads(get("https://sdk.quranlab.ai/engine-vectors/index.json"))
for f in index["files"]:
    data = get(f["url"])
    assert hashlib.sha256(data).hexdigest() == f["sha256"], f["url"]
    (out / (f["version"] + ".json")).write_bytes(data)
    print("fetched", f["version"], len(data))
if "--shape" in sys.argv:
    def shape(v, d=0):
        if isinstance(v, dict):
            return {k: shape(x, d + 1) for k, x in list(v.items())[:12]} if d < 7 else ".."
        if isinstance(v, list):
            return [shape(v[0], d + 1), len(v)] if v else []
        return v if not isinstance(v, str) or len(v) < 40 else "str%d" % len(v)
    d = json.loads(data)
    case = next(c for c in d["cases"] if c.get("heads") and c["must_flag"])
    cal = json.loads(d["calibration"])
    def note(title, obj):
        print("::notice title=%s::%s" % (title, json.dumps(obj, ensure_ascii=False, separators=(",", ":"))[:3900]))
    note("case", {k: shape(v) for k, v in case.items() if k not in ("sites", "words", "madd")})
    note("sites", shape(case["sites"]))
    note("madd", shape(case["madd"]))
    note("cal", {"top": list(cal), "classes": cal.get("classes"), "ctx": shape(cal["contexts"][case["context"]])})
