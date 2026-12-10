# Whoosh roadmap

What is planned, in order, and what is still undecided. Update this file when scope or milestones
change; the history of what landed is in [`progress.md`](progress.md).

| # | Milestone | Done when | Status |
| --- | --- | --- | --- |
| 0 | Clean slate | Rules, docs and modules exist; a title screen launches; the app asks for the camera only | done |
| 1 | See yourself | Camera, tracking for one and two players, comic camera look, TV output and lag test meet the targets below | merged; slash count, two people and the delay still need a play-test |
| 2 | Fruit game | A child plays Kid alone and with a parent on the TV; 15 minutes without a crash | merged; needs a play-test |
| 3 | Beat game | Beats land on time on the TV; a song from the phone works | merged; needs the delay measurement and a play-test |
| 4 | Heroes, comic, voice | Four heroes, comic pages, recorded voice, English and Persian, credits; release 1.0.0 | merged; needs the recordings and a play-test before 1.0.0, which also waits for milestones 5 and 6 |
| 5 | Dance game | A child copies, dances along and dances freely, alone and with a parent; part of 1.0.0 at the owner's wish | merged; needs a play-test |
| 6 | Boxing game | Bop a silly balloon sideways and upwards, dodge, combos; alone and with a parent; part of 1.0.0 at the owner's wish | built; needs a play-test |
| 7 | Menus and defaults | Menus stand still in fixed places at shoulder height and above; the rear camera stays after two players; defaults take themselves after 10 s | built; needs a play-test |
| 8 | Phone remote | A parent setting, off by default, shows the menu's choices on the phone while the TV plays | built; needs a play-test |
| 9 | Tracking follows people | A newcomer never takes over a player; a hero stays with its player across sides; measured before it is built | built; needs a test with real people |
| 10 | Party mode | Up to four players join and leave during a round, in every game | built; needs a test with four people; not yet seen on the phone |
| 11 | Runner game | Run in place; jump, duck and lean past things; one to four players | built; needs a play-test |
| 12 | Freeze dance | Dance to a song; when it stops, strike the hero's silly pose, never hold it; one to four players; the hub turns pages | built; needs a play-test; not yet seen on the phone |
| later | More games | Hero defence, goalkeeper, balloon volley | idea |

Release 1.0.0 was to wait for milestones 4 to 12 and a play-test after each (2026-11-26). On 2026-12-09
the owner froze the work at milestone 12 and released 1.0.0; the play-tests and checks in the table
above are still open and land in later releases.

## Milestone 1 targets

Work stops and the owner is told if one of these cannot be met.

| What | Target | Measured on the S25 Ultra, 2026-11-25 |
| --- | --- | --- |
| Skeletons per second | at least 30 for one player, 25 for two | one: 59 to 60. Two: 40 to 54 with one person seen by both trackers; two people not yet |
| Tracking time | 95 % within 33 ms | one: 18 ms. Two: 26 to 30 ms live with one person; 16 ms with a photo per side |
| Drawing | 60 fps, under 1 % of frames over 20 ms | 60 fps, 0 to 0.9 % |
| Heat | no drop below these in a 15-minute run | none: 59 to 60 a second throughout, no thermal warning, battery 37 C, on USB power |
| Slashes | at least 19 of 20 deliberate slashes detected per hand | not yet: needs a person |
| Delay | measured and reported for phone, HDMI and Smart View | not yet: needs the TV |

## Undecided

- Default TV connection: decided after the living-room measurement. The owner found Smart View fine on the
  Roku TV and late on a Samsung Frame; no number was measured.
- Hero names, game titles and story details: placeholders until the owner and his son pick.
