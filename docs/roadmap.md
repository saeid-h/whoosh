# Whoosh roadmap

What is planned, in order, and what is still undecided. Update this file when scope or milestones
change; the history of what landed is in [`progress.md`](progress.md).

| # | Milestone | Done when | Status |
| --- | --- | --- | --- |
| 0 | Clean slate | Rules, docs and modules exist; a title screen launches; the app asks for the camera only | in progress |
| 1 | See yourself | Camera, tracking for one and two players, comic camera look, TV output and lag test meet the targets below | planned |
| 2 | Fruit game | A child plays Kid alone and with a parent on the TV; 15 minutes without a crash | planned |
| 3 | Beat game | Beats land on time on the TV; a song from the phone works | planned |
| 4 | Heroes, comic, voice | Four heroes, comic pages, recorded voice, English and Persian, credits; release 1.0.0 | planned |
| later | More games | Hero defence, goalkeeper, balloon volley | idea |

## Milestone 1 targets

Work stops and the owner is told if one of these cannot be met.

| What | Target |
| --- | --- |
| Skeletons per second | at least 30 for one player, 25 for two |
| Tracking time | 95 % within 33 ms |
| Drawing | 60 fps, under 1 % of frames over 20 ms |
| Heat | no drop below these in a 15-minute run |
| Slashes | at least 19 of 20 deliberate slashes detected per hand |
| Delay | measured and reported for phone, HDMI and Smart View |

## Undecided

- Tracking model for two players: decided by the milestone 1 benchmark.
- Default TV connection: decided after the living-room measurement.
- Hero names, game titles and story details: placeholders until the owner and his son pick.
