# Whoosh architecture

## The system

One Android app on a Galaxy S25 Ultra. The camera sees one or two players, or a party of up to four,
about 1.5 m away, MediaPipe
finds their bodies on the phone, and a small OpenGL ES 3 renderer draws them inside a comic together
with the game. The picture goes to a TV over USB-C to HDMI or Smart View. There is no backend, no
network permission and no second device.

```
camera 1920x1440 at 60 fps, one stream, frames with sensor timestamps
  |-- small copy around each player --> MediaPipe, one follower each --> slots --> smoothing --> players
  |-- while someone is missing: 3 squares, up to 3x a second --> MediaPipe, several people --'
  '-- short frame queue ------------------------.
                                                v
60 Hz game step <- newest skeleton + the exact picture it came from -> GL passes -> TV or phone
```

Each picture is drawn with the skeleton, and for one player the cut-out, that was computed from it. A hit therefore happens where the
player sees their hand, whatever the total delay to the TV is.

## Roles

| Who | Owns |
| --- | --- |
| Saeed Hoss | this repository: its code, documentation and releases; merging; play-tests |
| Parent | phone placement, TV connection, music choice, voice recordings, the parent panel |
| Players | move; choose games and heroes by hand |

## The players' path

1. A parent places the phone by the TV and connects it.
2. Hub: choose a game, and one or two players or a party, by holding a hand over a picture.
3. For two players or a party the phone is turned around so the rear ultrawide camera sees them.
4. Step in: the app checks distance and locks on to the players. Hero pick, level, countdown.
5. Round, stars, and the comic panel they colour in.

## Software structure

| Module | Responsibility |
| --- | --- |
| `app` | Screens from hub to result, the comic book, progress, parent panel (Compose), the phone remote, choice of TV or phone output, game registry |
| `core:tracking` | Camera, pose model, a follower per player and a search for who is missing (ADR 0012), smoothing, replay and scripted sources |
| `core:render` | GL stage, comic camera look, meshes, paint, particles, text |
| `core:audio` | Background music, effects, the family's voice, beat tracking, songs from the phone and the clock they play by |
| `core:game-api` | Plain Kotlin contract between games and the app; levels and stars; who is present and where each player's part of the picture is (ADR 0013) |
| `core:ui` | Heroes, what they wear and what their hands leave behind, the drawing contract of a game (`Game`, `GameRound`, `Kit`), the song of a round, hold-to-choose, ribbons, comic shapes, tokens |
| `games:*` | One game each |

Design decisions behind this structure are recorded in [`decisions/`](decisions/README.md).
