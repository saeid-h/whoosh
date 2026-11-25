# Third-party notices

Whoosh is proprietary to Saeed Hoss (see [`LICENSE`](LICENSE)). The third-party material below is
not covered by that licence; each item stays under its owner's terms.

A unit test fails when a file under `src/main/assets` or `src/main/res/font` has no entry here.

## Included in this repository

| Path | What | Source | Licence |
| --- | --- | --- | --- |
| `core/ui/src/main/res/font/bangers.ttf` | Bangers, by The Bangers Project Authors | <https://github.com/googlefonts/bangers> | SIL OFL 1.1, [text](licenses/bangers-OFL.txt) |
| `core/ui/src/main/res/font/lalezar.ttf` | Lalezar, by The Lalezar Project Authors | <https://github.com/BornaIz/Lalezar> | SIL OFL 1.1, [text](licenses/lalezar-OFL.txt) |
| `core/tracking/src/main/assets/pose_landmarker_full.task` | MediaPipe Pose Landmarker, Full, by Google | <https://developers.google.com/edge/mediapipe/solutions/vision/pose_landmarker> | Apache-2.0 |

## Made for Whoosh

Not third-party; listed so that every bundled file has an entry.

| Path | Made by |
| --- | --- |
| `core/audio/src/main/assets/sfx/` | `assets-src/sfx.py` |

## Downloaded at build time, not included

These are fetched from their public sources by the build tools on the machine that builds, under
their owners' licences. This repository does not contain or redistribute them.

| Component | Used by | Licence |
| --- | --- | --- |
| AndroidX (Activity, Core, Compose, Graphics) | app, core | Apache-2.0 |
| MediaPipe Tasks Vision and its dependencies | core:tracking | Apache-2.0 |
| Kotlin standard library | every module | Apache-2.0 |
| JUnit 4 | tests | EPL-1.0 |
