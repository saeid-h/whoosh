# 0007. Beats found on the phone; hits judged by when the player moved

- Status: accepted
- Date: 2026-11-25

## Context

The beat game must work with bundled tracks and with files a parent picks. Over a TV the player hears
and sees a beat some hundred milliseconds after the phone played it, and the camera sees the answer
later still.

## Decision

- One beat tracker in plain Kotlin for every song: onset strength, tempo, dynamic programming. The
  tempo must also repeat over a bar of four. Results are kept in the app's own folder.
- A hit is judged at the song time of the camera picture's sensor time, less the delay that the delay
  test measured for the current output. Until it is measured a guess is used: 120 ms on the phone, 300
  ms on a TV.
- Songs come through the system's file picker, so no storage permission is needed.

## Consequences

- Checked against 14 real tracks: 11 match the tempo their author states, Derp Nugget is 110 and not
  the stated 100, and two with swing are not offered. Before the bar rule six were wrong, while every
  synthetic test passed.
- On the phone a song takes 1 to 4 s, once.
- Files locked to a streaming app cannot be used.
- The guesses are unverified; Kid's 250 ms window forgives some error, Hero's 120 ms does not.
