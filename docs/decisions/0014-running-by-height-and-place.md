# 0014. Running: judged by height and place against how the player stands

- Status: accepted
- Date: 2026-11-26

## Context

The owner asked for a runner game in 1.0.0, with one to four players, after seeing camera console games.
It is original: no names, characters or look from those. The camera sees no depth and only one picture
at a time. A five-year-old and a parent differ in size, and both drift about while playing. A late TV
delays everything. Nothing may stay in front of a child's face (ADR 0010).

## Decision

- Each runner's path comes down from above their head to their feet. The path's edges run beside the
  body. Things come down the edges and reach the feet when they must be passed: a hurdle to jump, a
  bar at forehead height to duck under, an ink puddle where the runner stands to step aside from, and
  a paint drop in a lane to catch. A hurdle's bar shows only below the hips, and a bar's pole only
  above the head. Arrows on the edges say up, down or aside, without words.
- Moves are measured in the runner's own shoulder widths against how they stand still. This is learnt
  at the start, and slowly after, so that nobody is stuck in a lane after drifting.
  - A jump is the hips 0.35 above standing.
  - A duck is the shoulders 0.7 below.
  - A lane is entered 1.0 aside and left only within 0.6, so it does not flicker.
  - Knees taking turns, or arms when the knees are not seen, are steps; two steps in a second is
    running in place.
- A thing counts if it was done at any moment around its arrival: from 0.5 s before to 0.4 s after in
  Kid, 0.3 s and 0.25 s in Hero. A late TV moves this later and makes it longer. Nothing reaches a
  runner's feet within 0.9 s of something else.
- Colour comes 60 % from things passed, 10 % from drops, 15 % from running in place and 15 % from the
  last 12 s. In those 12 s a paint pot fills with steps and bursts when full; in Kid it also fills
  slowly by itself. Stars at 35, 60 and 85 %, as in the other games. Kid never fails; Hero has 3
  hearts.
- The round's music is the approved Kid and Hero music; there is no new track.

## Consequences

- Simulated: doing everything gives 3 stars in Kid and Hero. A child doing half gets 2 or more. A
  child standing still gets 1 and the round still ends. A Hero standing still loses their hearts
  within 30 s.
- Nobody real has played it. The jump, duck and lane thresholds, and whether knees are seen at play
  distance, need a play-test.
- The hub now shows five cards across, smaller, with smaller titles. A sixth game does not fit in that
  row.
