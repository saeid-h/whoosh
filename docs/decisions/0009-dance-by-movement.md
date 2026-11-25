# 0009. Dancing judged by movement, not by poses

- Status: accepted
- Date: 2026-11-25

## Context

The first app was "hold a pose, get a star" and was hated. The owner asked for a dance game in version 1.
At 1.5 m the feet are often out of the picture, a five-year-old copies late, and a TV adds delay.

## Decision

- One round of about 90 s has four sections: dance freely, copy the hero four beats at a time, dance along,
  dance freely. Two players also take turns to lead, and the other copies the leader.
- For each beat, how both hands moved from beat to beat is compared with the wanted movement in direction,
  size and height. Poses, hips and feet are not judged.
- Kid accepts up to a whole beat late and a third of the size and cannot be lost. Hero accepts 0.45 beats,
  wants direction and size, and has three hearts. Watching is never judged.
- Times are the song times of the pictures less the measured delay, as in [0007](0007-beat-judging-and-songs.md).

## Consequences

- Simulated at 115 bpm, at 60 % size and wobbling: in Kid up to 0.5 s late fills 95 to 100 %, 0.6 s 92 %; in
  Hero 0.2 s fills 91 %, 0.3 s 66 %, 0.4 s 10 %. So Hero needs the delay test on a TV. Wild swinging fills
  66 % in Kid, two stars, and 14 % in Hero. Nobody real has danced it yet.
- A beat is known to be good only after its lateness has passed. The splash for it therefore comes up to a
  beat later; only the hand's trail answers at once.
- Moves that differ only in how wide the arms are count as the same.
