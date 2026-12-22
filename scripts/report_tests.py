#!/usr/bin/env python3
"""Turn test results into workflow annotations."""
import glob, xml.etree.ElementTree as ET
from pathlib import Path

esc = lambda s: s.replace("%", "%25").replace("\r", "").replace("\n", "%0A")
tests = skipped = 0
for f in glob.glob("app/build/test-results/testOnlineDebugUnitTest/*.xml"):
    root = ET.parse(f).getroot()
    tests += int(root.get("tests", 0)); skipped += int(root.get("skipped", 0))
    for case in root.iter("testcase"):
        for failure in case.findall("failure"):
            print(f"::error title={case.get('name')}::{esc(failure.get('message', '')[:3500])}")
vectors = Path("app/build/engine-vectors.txt")
print(f"::notice title=tests::{tests} run, {skipped} skipped; {vectors.read_text().strip() if vectors.exists() else 'vectors not run'}")
