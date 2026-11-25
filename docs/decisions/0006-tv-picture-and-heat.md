# 0006. Own picture on the TV, and tracking paced by need and heat

- Status: accepted
- Date: 2026-11-25

## Context

The phone's screen is 19.5:9, so a mirrored picture leaves bars on a TV. Android lets an app draw its
own picture on a connected display. Sending a picture over Wi-Fi while tracking at 60 a second, on USB
power, took the S25 Ultra to thermal level 1 and, about six minutes later, level 2. Without a TV it stayed
at 0 for 15 minutes.

## Decision

- Use Android's `Presentation` on the first connected display. A TCL Roku TV over Smart View accepted
  it at 1920x1080, 60 Hz. If the system refuses, the phone keeps the picture and is mirrored.
- Track at full speed only in step-in, a round and the mirror test, and only below thermal level 2.
  Menus and a hot phone get 30 pictures a second, an empty room 10. Drawing stays at 60.

## Consequences

- Starting hot with the TV connected, 14 minutes at 30 a second held 60 fps drawing while the battery
  cooled from 39.0 to 38.3 C. The phone stayed at level 2 but did not get worse. The run was meant to
  be 15 minutes; the app left the foreground without a crash and the TV was gone. The cause is not
  known, and a run from cold with the TV is still to do.
- 30 a second is exactly the milestone 1 target for one player, with no margin.
- Not decided yet: the default connection. The delay over Smart View and HDMI is not measured, and
  HDMI has not been tried.
