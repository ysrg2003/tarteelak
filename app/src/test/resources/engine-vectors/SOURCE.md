# Quran Lab engine vectors

Published by Quran Lab to prove an implementation of the documented feedback engine
(https://sdk.quranlab.ai/docs/engine, section "Prove it: the vectors"). One file per model
calibration; the file that applies to a device is the one whose `calibration_sha256` equals the
sha256 of that device's `model.calibration`.

Fetched from the index at https://sdk.quranlab.ai/engine-vectors/index.json on 2026-12-17 and
verified against the sha256 the index publishes for each file (see SHA256SUMS.txt). They are kept
here rather than fetched by the test, because a test that needs the network fails when it matters.

- `747b7b4c…991c.json` — model v4.0, version 4.0.0, calibration 747b7b4c…991c, 89 cases.
- `aa1680f3…f1b1.json` — model v4.1, version 4.1.5, calibration aa1680f3…f1b1, 109 cases.

Only the cases in a model's default context carry heads (8 inline, 21 more through `heads_from`),
so these files prove the engine offline on 29 cases each; the rest are the live check, which needs
a device and the model's own sample clips.
