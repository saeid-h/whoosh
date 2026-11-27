# 0016. A party tracks at half speed, and severe heat slows tracking further

- Status: accepted
- Date: 2026-11-27

## Context

ADR 0006 tracks at 60 pictures a second during a round below thermal level 2 and at 30 above it, with
nothing more. A party follows up to four people (ADR 0013), each with a model of their own. In the
first party on the phone, Juice Storm with two to four people over Smart View, the S25 Ultra went
from level 1 to level 2 in about five minutes and to level 3, "severe", in about ten; the battery went
from 33 to 42 C. At level 3 the phone slowed itself down: tracking came unevenly at 13 to 20 a second,
the slowest searches took 150 ms, and up to a quarter of the drawn frames were late. On the TV this
was lag, stops, and the stream rushing to catch up.

## Decision

- A party never tracks faster than 30 a second, even in a cool phone's round: half the work of four
  players at 60, and still above the 25 a second per player of milestone 1.
- At level 3 every mode tracks 15 a second, every second picture of the camera at 30, and the whole
  picture is searched for someone missing once a second instead of three times. Drawing stays at 60.
- The rest of ADR 0006 is unchanged. The owner chose both steps; the owner asked for 20 a second at
  level 3, and 15 was taken because the camera runs at 30 and 20 would skip pictures unevenly.

## Consequences

- Not yet measured with people: how much later a party reaches level 2 and 3, and whether 15 a second
  is still good enough to cut fruit and to box.
- The picture on the TV was already drawn at 1920x1080 and scaled up by the system, also on the
  Samsung TV that asks for 2560x1440, so the TV adds no drawing work at a higher resolution.
