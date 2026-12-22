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
            return {k: shape(x, d + 1) for k, x in list(v.items())[:14]} if d < 6 else "{..}"
        if isinstance(v, list):
            return [shape(v[0], d + 1)] if v else []
        return v if not isinstance(v, str) or len(v) < 60 else v[:30] + "..."
    d = json.loads(data)
    case = next(c for c in d["cases"] if c.get("heads"))
    print("TOP", list(d), "TOL", d["tolerance"])
    for k, v in case.items():
        print(k, json.dumps(shape(v), ensure_ascii=False)[:1500])
    cal = json.loads(d["calibration"]); print("CAL", list(cal), cal.get("classes"), list(cal["contexts"]))
    c = cal["contexts"][case["context"]]
    print("CTX", json.dumps(shape(c), ensure_ascii=False)[:2500])
