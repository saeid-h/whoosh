# 0005. Camera2, and one single-person tracker per player

- Status: superseded by [0012](0012-follow-each-player.md) in how players are found
- Date: 2026-11-25

## Context

Two players stand side by side, 1.5 m away. Tracking must give at least 25 bodies a second for two
players with 95 % of pictures done within 33 ms. The plan named CameraX, and MediaPipe's several-person
mode or MoveNet.

Measured on the S25 Ultra (GPU, camera at 60 fps), milliseconds as median / 95 %:

| Setup | Nobody found | One found | Two found |
| --- | --- | --- | --- |
| One-person mode, Full | 13 / 18 | 15 / 18 | |
| One-person mode, Lite | | 15 / 19 | |
| Two-person mode, Full | 17 / 32 | **37 / 50** | not measured |
| Two-person mode, Lite | | **32 / 45** | 62 (one sample) |
| One tracker per side, Full | 17 / 22 | 15 / 26 to 24 / 30 live | **16 / 16** from a photo, 15 / 28 live |

The "two found" photo benchmark is `PoseCostTest`; it found 600 of 600. It leaves out the copy from
the camera, which the live numbers include. Live "two found" was one person seen by both sides.

## Decision

- Each player has their own half of the picture, overlapping a little, and their own one-person
  tracker. The two run at the same time. Full model only; Lite is not faster here.
- Camera2 directly. The app needs one stream at a locked frame rate with sensor time stamps, and
  nothing CameraX adds. At 60 fps when there is light, 30 when the sensor gain stays high.
- The rear camera is the widest lens, the front camera the first.

## Consequences

- One player leaving does not slow the other down: two-person mode searched the whole picture for the
  missing one.
- Trackers cannot swap players, and each player gets more of the model's resolution.
- Players must stay on their own side during a round. Games never ask them to swap.
- More than two players would need a different design.
