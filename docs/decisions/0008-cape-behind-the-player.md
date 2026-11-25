# 0008. A cape behind the player, for one player

- Status: accepted
- Date: 2026-11-25

## Context

A cape must lie behind the player, so the picture has to be told apart from the person in it. The plan
allowed a cape only if such a cut-out fits the frame budget. MediaPipe's pose model can give one.

Measured on the S25 Ultra in the running app: live camera, drawing at 60 fps, no TV. "Photo" is a photo of a
person, moved a little in every picture, given to the trackers in place of the camera's picture.

| Who | Speed asked for | Without | With |
| --- | --- | --- | --- |
| one person | 60 | 60/s, 95 % within 18 ms | 57 to 58/s, 95 % within 19 ms |
| one person | 30: menus, hot phone | 30/s, 95 % within 29 to 30 ms | 30/s, 95 % within 35 to 38 ms |
| photo, one tracker | 60 | 60/s, 95 % within 17 ms | 60/s, 95 % within 18 ms |
| photo, two trackers | 60 | 60/s, 95 % within 17 ms | 42 to 45/s, 95 % within 25 ms |

Two trackers following a moving person earlier took 26 to 30 ms without a cut-out, close to the 33 ms
target. A photo is easier than people.

## Decision

- One player wears a cape. Two players do not, until it is measured with two people. Test builds force it
  with `--ez capes true`.
- From thermal level 2 on the cape comes off for good until the camera starts again: at 30 a second it
  would break the target in a round. In menus nothing depends on it.
- The mask travels with its picture, like the skeleton. Where it is missing no cape is drawn.
- The cape is two hanging edges that follow the shoulders, filled flat with folds.

## Consequences

- On the GPU MediaPipe 1.2.3 labels the mask as floats but delivers four bytes for each pixel, the mask
  first. `PoseCostTest` checks this on a phone; run it when MediaPipe is updated. On the CPU there is no cape.
- The extra work also warms the phone. A run with the TV is still to do (ADR 0006). Coming off when hot was
  tried by calling level 0 hot, not on a hot phone.
- How the edge looks around real hair and arms has not been seen.
