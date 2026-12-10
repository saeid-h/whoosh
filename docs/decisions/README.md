# Decision records

Each design decision gets one short, numbered file (an ADR). Never rewrite an
accepted decision; supersede it with a new one and link both ways.

| ADR | Decision | Status |
| --- | --- | --- |
| [0001](0001-agent-instructions.md) | One `AGENTS.md` is the single source of rules for every coding agent | accepted |
| [0002](0002-rebuild-as-a-game-family.md) | Rebuild from scratch as one app with a module per game | accepted |
| [0003](0003-native-kotlin-own-renderer.md) | Native Kotlin with a small own OpenGL ES renderer | accepted |
| [0004](0004-offline-and-content-rules.md) | Fully offline; original content; music approved track by track | accepted |
| [0005](0005-one-tracker-per-player.md) | Camera2, and one single-person tracker per player | superseded by 0012 |
| [0006](0006-tv-picture-and-heat.md) | Own picture on the TV, and tracking paced by need and heat | accepted |
| [0007](0007-beat-judging-and-songs.md) | Beats found on the phone; hits judged by when the player moved | accepted |
| [0008](0008-cape-behind-the-player.md) | A cape behind the player, for one player | accepted |
| [0009](0009-dance-by-movement.md) | Dancing judged by movement, not by poses | accepted |
| [0010](0010-boxing-beside-and-above.md) | Boxing: balloons beside and above, and balls to dodge | accepted |
| [0011](0011-phone-remote.md) | A remote on the phone while the TV plays | accepted |
| [0012](0012-follow-each-player.md) | Follow each player; search the whole picture only for who is missing | accepted |
| [0013](0013-party-mode.md) | Party mode: up to four, who come and go | accepted |
| [0014](0014-running-by-height-and-place.md) | Running: judged by height and place against how the player stands | accepted |
| [0015](0015-freeze-dance.md) | Freeze dance: poses struck, never held | accepted |
| [0016](0016-party-pace-and-severe-heat.md) | A party tracks at half speed, and severe heat slows tracking further | accepted |
| [0017](0017-release-built-on-github.md) | Releases are built, signed and published on GitHub from a tag | accepted |
| [0018](0018-open-licence.md) | Whoosh is open source under the MIT licence | accepted |

Number the next file `NNNN-short-title.md` and add its row here in the same change.

## Template

```markdown
# NNNN. Title

- Status: proposed | accepted | superseded by NNNN
- Date: YYYY-MM-DD

## Context
What forces the decision.

## Decision
What we decided.

## Consequences
What becomes easier, harder, or required.
```
