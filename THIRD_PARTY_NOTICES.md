# Third-party notices

Whoosh is licensed under the MIT licence (see [`LICENSE`](LICENSE)). The third-party material below is
not covered by that licence; each item stays under its owner's terms.

A unit test fails when a file under `src/main/assets` or `src/main/res/font` has no entry here.

## Included in this repository

| Path | What | Source | Licence |
| --- | --- | --- | --- |
| `core/ui/src/main/res/font/bangers.ttf` | Bangers, by The Bangers Project Authors | <https://github.com/googlefonts/bangers> | SIL OFL 1.1, [text](licenses/bangers-OFL.txt) |
| `core/ui/src/main/res/font/lalezar.ttf` | Lalezar, by The Lalezar Project Authors | <https://github.com/BornaIz/Lalezar> | SIL OFL 1.1, [text](licenses/lalezar-OFL.txt) |
| `core/tracking/src/main/assets/pose_landmarker_full.task` | MediaPipe Pose Landmarker, Full, by Google | <https://developers.google.com/edge/mediapipe/solutions/vision/pose_landmarker> | Apache-2.0 |
| `core/audio/src/main/assets/music/adventures_in_adventureland.opus` | "Adventures in Adventureland" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/at_launch.opus` | "At Launch" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/blue_ska.opus` | "Blue Ska" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/derp_nugget.opus` | "Derp Nugget" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/funky_chunk.opus` | "Funky Chunk" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/getting_it_done.opus` | "Getting it Done" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/newer_wave.opus` | "Newer Wave" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/paradise_found.opus` | "Paradise Found" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/quirky_dog.opus` | "Quirky Dog" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/realizer.opus` | "Realizer" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/rocket_power.opus` | "Rocket Power" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/street_party.opus` | "Street Party" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |
| `core/audio/src/main/assets/music/voxel_revolution.opus` | "Voxel Revolution" by Kevin MacLeod, re-encoded at even loudness | <https://incompetech.com> | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) |

## Made for Whoosh

Not third-party; listed so that every bundled file has an entry.

| Path | Made by |
| --- | --- |
| `core/audio/src/main/assets/sfx/` | `assets-src/sfx.py` |
| `core/audio/src/main/assets/music/reng_e_shadi.opus` | `assets-src/persian_groove.py`, then `tools/encode-music.sh` |

## Downloaded at build time, not included

These are fetched from their public sources by the build tools on the machine that builds, under
their owners' licences. This repository does not contain or redistribute them.

| Component | Used by | Licence |
| --- | --- | --- |
| AndroidX (Activity, Core, Compose, Graphics) | app, core | Apache-2.0 |
| MediaPipe Tasks Vision and its dependencies | core:tracking | Apache-2.0 |
| Kotlin standard library | every module | Apache-2.0 |
| JUnit 4 | tests | EPL-1.0 |
