# 0012. Follow each player, and search the whole picture only for who is missing

- Status: accepted
- Date: 2026-11-26
- Supersedes [0005](0005-one-tracker-per-player.md) in how players are found. Camera2, the locked frame
  rate and the choice of lens stay as 0005 decided.

## Context

In the living room a person who walked in could take over the player. A player who stepped across
the middle changed hero. Under 0005 each half of the picture had a one-person tracker. A player who
left their half was lost to the other half's tracker, and a slot was matched only by place and size.
The owner also wants a party mode for up to four people who come and go (milestone 10), and fixed
halves cannot serve that.

Measured on the S25 Ultra with a photo, `FollowCostTest`, phone cool, milliseconds:

| Search | 95 % within | Found |
| --- | --- | --- |
| One follower per player, 256 by 256 around them, side by side: 1 / 2 / 4 players | 14 / 16 / 19 | 99 % |
| The same, with the whole-picture search running beside it: 1 / 2 / 4 | 13 / 12 / 16 | 99 % |
| Whole picture, up to four people, in three overlapping squares | 72 a search | 1 and 2 people: all |
| Whole 16:9 picture given to the model as it is | 7 | nobody |

## Decision

- Every player has a follower: a one-person search in a square around where that player was last,
  1.3 times the body with its arms, inside the camera's picture. What a follower finds belongs to
  its player only if it moved no further than a person can between pictures. When two followers find
  one person, the one it moved least for keeps them.
- While anybody is missing or lost, the whole view is searched at most three times a second, in
  three overlapping squares, for up to one more person than there are players. Given the whole wide
  view, the model squeezes it square and finds nobody. The search runs on its own thread.
- The search seats the players, the largest and most central first. It takes a lost player back only
  near where they were (the reach grows with the time lost) and only at their size. It lets a late
  player join if they are not much smaller than the others. A slot is forgotten after 2 s.
- The hero belongs to the slot, so it stays with the person wherever they walk.
- During a round, a player gone for more than 0.6 s is shown a faint figure in their colour where
  they stood.

## Consequences

- A newcomer is never seen by a player's follower unless they come right beside the player. Even
  then they are taken only if they stand where the player was. Players may cross sides.
- The search needs three more models; for two players that is five on the GPU.
- With four followers at full speed the phone grew hot within ten minutes of benchmarks. The heat
  limits of ADR 0006 apply as before. A session with real people is not measured yet.
- Not known until people play: whether someone walking right in front of a player confuses the
  follower, and whether the search finds four real people. With four copies of the photo, each person
  was a third of the picture's height and none was found. When the photo was cut down to the person
  alone, nobody was found at any size; why is not known.
- The games' fixed halves for two players stay until milestone 10.
