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
