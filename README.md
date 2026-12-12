# Whoosh

An offline Android app holding a family of camera motion games for a five-year-old and a second
player. The phone's camera watches the players, the TV shows them inside a comic, and their bodies
are the controllers.

![Juice Storm in scripted mode: two drawn players slice flying fruit](docs/images/juice-storm.gif)

**[Download the APK (1.0.0)](https://github.com/saeid-h/whoosh/releases/download/v1.0.0/whoosh-1.0.0.apk)**: Android, offline, no ads.

> **Status:** 1.0.0 is [released](https://github.com/saeid-h/whoosh/releases); the games still wait for
> their living-room play-tests. Milestones and what is done: [`docs/roadmap.md`](docs/roadmap.md).

| | |
| --- | --- |
| ![Choosing how many play: one, two or a party, by reaching for a circle](docs/images/hub.jpg) | ![Juice Storm: a hero with toy swords slices flying fruit](docs/images/fruit.jpg) |
| ![Bop Blot: two heroes box balloons and dodge ink](docs/images/bop.jpg) | ![Splash Dash: a party of four runs in place, past hurdles and ink](docs/images/run.jpg) |

Pictures from scripted mode: drawn players instead of the camera, so no real person is shown.

## What is in it

| Game | What you do | Status |
| --- | --- | --- |
| Juice Storm (working title) | Slash flying fruit; its juice paints a black-and-white comic world back to colour | playable, not yet play-tested |
| Boom Beat (working title) | Hit drums that pop up around you on the beat of a bundled song or your own | playable, not yet play-tested |
| Colour Groove (working title) | Copy the hero's dance moves, dance along and dance freely | playable, not yet play-tested |
| Bop Blot (working title) | Box Blot's balloons beside and above you, duck and lean away from his ink balls | playable, not yet play-tested |
| Splash Dash (working title) | Run in place down a painted path: jump hurdles, duck bars, step round ink puddles, catch paint drops | playable, not yet play-tested |
| Freeze Party (working title) | Dance while your song plays; when it stops, freeze in the hero's silly pose | playable, not yet play-tested |

Every game has a Kid level that never fails and a Hero level with hearts. Nothing is streamed, there
are no ads or purchases, and the app asks for the camera only.

## Repository layout

| Path | What |
| --- | --- |
| `AGENTS.md` | Rules for every coding agent; `CLAUDE.md`, `GEMINI.md` and `.clinerules` point to it |
| `app/` | The installable app: hub, parent panel, TV output, list of games |
| `core/` | Shared modules: tracking, rendering, audio, the game contract, shared screens |
| `games/` | One module per game |
| `assets-src/` | Scripts that build the 3D models |
| `tools/` | Helper scripts |
| `docs/` | Architecture, decision records, roadmap, progress |
| `DESIGN.md` | The comic look and the rules for screens a child uses |
| `local-assets/` | Ignored: voice and skeleton recordings |
| `my-docs/` | Ignored local agent knowledge base; not every checkout has one |

## Quick start

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties      # ignored; machine-specific
export JAVA_HOME=$(/usr/libexec/java_home -v 21)      # macOS
./gradlew assembleDebug lint testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

A release is built on GitHub: pushing a tag `vX.Y.Z` builds, checks and signs the app and publishes
`whoosh-X.Y.Z.apk` with that version's changelog entry ([ADR 0017](docs/decisions/0017-release-built-on-github.md)).

## Documentation

- [Architecture](docs/architecture.md): the system and how a camera picture becomes a game.
- [Decision records](docs/decisions/README.md): one ADR per design decision.
- [Design](DESIGN.md): the look, and the rules for hands, text and safety.
- [Roadmap](docs/roadmap.md) and [progress](docs/progress.md): what is planned and what landed.
- [Changelog](CHANGELOG.md): one entry per release.

## License

MIT, copyright Saeed Hoss: use it freely and keep the notice. See [`LICENSE`](LICENSE) and
[ADR 0018](docs/decisions/0018-open-licence.md). Third-party material is listed in
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) and stays under its owners' terms.

## Contributing

Work happens on topic branches and lands on `main` through a reviewed pull request, with
Conventional Commits messages. Coding agents follow [`AGENTS.md`](AGENTS.md).
