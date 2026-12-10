# 0015. Freeze dance: poses struck, never held

- Status: accepted
- Date: 2026-11-26

## Context

The owner asked for a copy-the-pose game in 1.0.0. The first app's "hold a pose, get a star" was hated
(ADR 0009), so the owner chose freeze dance: dance while a song plays, and when it stops, strike the
hero's pose. At 1.5 m the feet are often out of the picture, a child and a parent differ in size, and a
five-year-old copies late. The hero figure draws its legs in one fixed stance.

## Decision

- **Dancing:** while the song plays, players dance freely. Moving hands leave paint and bring 25 % of
  the colour; moving at least 60 % of the time earns all of it. Dancing cannot go wrong.
- **Freezing:** after 4 s, then every 5 to 8 s in Kid and 4 to 7 s in Hero, the song stops and the hero
  strikes a pose, never the same one twice in a row. A pose counts the moment it has been struck for
  0.2 s, so passing through it does not count, and nobody has to hold it. The song goes on as soon as
  everybody there has frozen, or the time is up: 5 s in Kid, 3 s in Hero. Freezing brings 75 % of the
  colour.
- **Poses:** only the arms are judged, by the angle of each upper arm and forearm: within 40° in Kid
  and 28° in Hero, forearms 30 % more. At least three of the four parts must be seen. Hero also asks
  for a lean where the pose has one.
  - Kid poses: star, rocket, strong, a tipped plane, scarecrow, and pointing at the sky with a hand
    on the hip.
  - Hero adds the teapot, hands on the head and a zigzag.
  - Lopsided poses also come the other way round.
  - No two poses of a level can be mistaken for each other.
- **Hearts:** Kid never fails. In Hero a player who does not freeze in time costs a heart, out of
  three. Someone who stepped out is not blamed.
- **Music:** the player's chosen song, the loudest stretch as long as the dancing. A new voice line,
  `freeze`, is said at each freeze; it is silent until it is recorded.
- **Hub:** six games no longer fit one row at shoulder height, so the hub shows four games a page,
  with an arrow above the head beside the book to turn the page (the owner's choice).

## Consequences

- Simulated: dancing and freezing every time gives 3 stars in Kid and Hero. A Kid who only dances
  gets 1 star and the round ends. A Hero who never freezes is out after three freezes. Freezing
  3.5 s late is fine in Kid and costs hearts in Hero.
- Nobody real has played it. Whether the tolerances feel right, and how a child copies a pose seen
  as a mirror image, need a play-test.
- Choosing a game may now take a page turn.
